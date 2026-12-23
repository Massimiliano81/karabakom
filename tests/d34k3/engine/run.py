# SPDX-License-Identifier: Apache-2.0
"""Run from repository root with JDK 27 server suite classes available."""
import csv
import json
import os
import sys
import subprocess
import tempfile
import xml.etree.ElementTree as ET
from pathlib import Path
from concurrent.futures import ThreadPoolExecutor

here = Path(__file__).resolve().parent
server = Path("libraries/karabakom-server")
report = next((server/"target/surefire-reports").glob("*AiProvidersTest.xml"))
props = {p.get("name"): p.get("value") for p in ET.parse(report).iter("property")}
jdk = Path(props["java.home"])/"bin"
cp = props["java.class.path"]
# Adapt the existing test fixture in a temporary directory, as in tests/d34k/discovery.py.
source = next((server/"src/test").rglob("RegistryTest.java")).read_text(encoding="utf8")
fixture = source[source.index("    private void nativeAndOpenApi("):]
setup = fixture[fixture.index("        var names"):fixture.index("        var allNames")]
setup += """
        var allNames = rows.stream().flatMap(r -> names.stream().map(n -> r[0]+":"+n)).toList();
"""
setup += fixture[fixture.index("        String resources ="):fixture.index("        UUID openApiSource")]
setup = setup.replace('resources + ",\'" + namespace + "OrchestrateInternalWork\']', 'resources + "," + grants + "]')
setup += fixture[fixture.index("        var key ="):fixture.index("        UUID catalogHead;")]
builder = fixture[fixture.index("        var g = SemanticDescriptionBuilder"):fixture.index("        byte[] bytes = (new String(builder")]
builder = builder.replace('prefix+', 'local+').replace('"minimum cardinality"', 'in[1]').replace('"work receipt"', 'out[1]')
builder = builder.replace('"OrchestrateInternalWork"', 'cap[3]').replace('"Coordinate a governed internal work sequence."', 'cap[2]')
builder = builder[:builder.index('                .literal(g,local+"in","capability/valueDatatype')] + builder[builder.index('                .type(g,local+"out"'):]
builder = builder[:builder.index('                .technicalSchema')] + """
                .technicalSchema(local+"binding1",true,"json-schema-2020-12",schema(in))
                .technicalSchema(local+"binding1",false,"json-schema-2020-12",schema(out))
                .technicalCorrespondence(local+"binding1",local+"inputSelector",local+"in","ARGUMENT","/"+in[3],"JSON Pointer")
                .technicalCorrespondence(local+"binding1",local+"outputSelector",local+"out","RESULT","/"+out[3],"JSON Pointer");
"""
partial = "--partial" in sys.argv
if not partial:
    builder = builder.replace('.type(g,local+"endpoint"', """
                .literal(g,local+"op","interface/httpMethod","POST","string")
                .literal(g,local+"op","interface/routeTemplate","/assessment/"+r[0],"string")
                .type(g,local+"endpoint" """)
body = (here/"Body.java.txt").read_text().replace("// SETUP",setup).replace("// BUILDER",builder)
src = source[:source.rindex("}")]+body+"}"
catalog = json.loads(Path("tests/d34k2b/benchmark.json").read_text())["catalog"]
with (here.parent/"metrics/items.tsv").open(encoding="utf8") as f:
    groups = {}
    for r in csv.DictReader(f,delimiter="\t"):
        if r["dataset"] == "new":
            groups.setdefault(r["reg"],[]).append(r)
assert not any(all(t["strong"] == t["expected"] != "-" for t in rows) for rows in groups.values())

def run(domain):
    root = Path(work)/domain
    root.mkdir()
    rows = [[k]+[t["selected"] for t in v] for k,v in groups.items()
            if k.startswith(domain[0]) and (ord(v[2]["expected"][-1])-97)%({"B":4,"I":3,"M":2}[domain[0]]) == int(domain[1]) and all(t["selected"] == t["expected"] != "-" for t in v)]
    terms = [[x["id"],"qz"+x["id"].lower(),"D34K2B meaning "+x["id"]+" in "+x["domain"],"qz"+x["id"].lower(),"number" if x["type"]=="number" else "string"]
             for x in catalog if x["id"].startswith(domain[0])]
    for name,data in [("rows",rows),("terms",terms)]:
        (root/name).write_text("".join("\t".join(row)+"\n" for row in data),encoding="utf8")
    subprocess.run([jdk/"java","-Dpartial="+str(partial).lower(),"-Dorg.slf4j.simpleLogger.defaultLogLevel=warn","-Xmx1500m","-cp",work+os.pathsep+cp,
                    "org.karabakom.registry.RegistryTest",root,here,domain],check=True,cwd=server)

    return (root/"results").read_text()

with tempfile.TemporaryDirectory() as work:
    p = Path(work)/"RegistryTest.java"
    # Shorten fixture resource IRIs to keep the explicit grant list within the YAML budget.
    for i, n in enumerate("asset asset1 role cap offer policy policy1 contract in out inputSelector outputSelector iface iface1 op endpoint spec spec1 binding binding1".split()):
        src = src.replace(chr(34)+n+chr(34),chr(34)+chr(97+i)+chr(34))
    p.write_text(src.replace("urn:fixture:native:", "urn:nn:"),encoding="utf8")
    subprocess.run([jdk/"javac","-cp",cp,"-d",work,p],check=True)
    with ThreadPoolExecutor(4) as pool:
        parts = list(pool.map(run,["I0","I1","I2","B3","B1","M1","B0","B2","M0"]))
        header = "arm qid pass ms ids conditional rejected established truncated".replace(" ","\t")+"\n"
        (here/("conditional.tsv" if partial else "rankings.tsv")).write_text(header+"".join(parts), encoding="utf8")
