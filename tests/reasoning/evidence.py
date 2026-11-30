"""Export completed worker observations as portable TSV evidence for the reports."""
from pathlib import Path
from shutil import copyfile
from prepare import WORK, ROOT
from run import profiles

providers = ["transitive","rdfs","micro","mini","owl","hermit","elk","openllet"]
scopes = ["fixture","fixtureConflict","fixtureRestricted","ontology","semantic"]
OUT = ROOT / "docs/analysis/reasoning-data"
def lines(name,scope):
    return [s.split("\t") for s in (WORK/f"{name}-{scope}.log").read_text(encoding="utf-8",errors="replace").splitlines()]
def write(name,header,rows):
    (OUT/name).write_text("\n".join("\t".join(map(str,r)) for r in [header,*rows])+"\n",encoding="utf-8")
def collect():
    OUT.mkdir(exist_ok=True)
    parser_rows = []
    for scope in ("ontology", "semantic"):
        records = lines("metadata", scope)
        parsed = [fields for key,*fields in records if key=="rdf-parser"]
        missing = sum(row[0]=="metadata-unavailable" for row in records)
        parser_rows.append([scope,len(parsed),missing,sum(int(row[1]) for row in parsed)])
    write("parser.tsv", ["scope","documentsIncludingWrapper","metadataUnavailable","unparsedTriples"], parser_rows)
    import os
    artifacts = []
    for provider in ("jena","hermit","elk","openllet"):
        jars = (WORK/provider/"cp").read_text().strip().split(os.pathsep)
        artifacts.extend([provider,Path(jar).name] for jar in jars)
    write("classpaths.tsv", ["classpath","resolvedJar"], artifacts)
    categories,checks,structural = [],[],[]
    for scope in profiles:
        for key,*fields in lines("profiles",scope):
            if key=="structural": structural.append([scope,int(fields[0])-1,*fields[1:]])
            if key=="profile":
                profile,count=fields
                checks.append([scope,profile,count])
            if key=="category": categories.append([scope,profile,*fields])
    write("violations.tsv",["closure","profile","category","occurrences","ontologyIRIs","exampleAxiomOrExpression"],categories)
    write("profiles.tsv",["closure","profile","violations"],checks)
    write("axioms.tsv",["closure","documents","TBox","ABox","RBox","anonymousExpressions"],structural)
    copyfile(WORK/"document-statistics.tsv",OUT/"documents.tsv")
    write("real-probes.tsv",["probe","subject","predicateOrQueryForm","object"],[s.split("\t") for s in (WORK/"real.tsv").read_text().splitlines()])
    processes,answers,phases,observations = [],[],[],[]
    for name in [*providers,"microDiscovery"]:
        for scope in scopes if name!="microDiscovery" else scopes[-2:]:
            data=lines(name,scope)
            if data[-1][0]!="process": raise ValueError(f"Unfinished worker {name} {scope}")
            err=(WORK/f"{name}-{scope}.err").read_text(errors="replace")
            outcome="TIMEOUT" if ["TIMEOUT"] in data else "HEAP_EXHAUSTED" if "OutOfMemoryError" in err else "OK" if data[-1][1]=="0" else "FAILED"
            processes.append([name,scope,outcome,*data[-1][1:]])
            for k,*f in data[:-1]:
                if k=="phase": phases.append([name,scope,f[0],f[1].replace(",",".")])
                elif k=="answer": answers.append([name,scope,*f,*([""]*(5-len(f)))])
                elif k!="TIMEOUT": observations.append([name,scope,k," ".join(f)])
    write("processes.tsv",["provider","scope","outcome","exit","wallSeconds","peakSampledRssMiB","cpuSeconds"],processes)
    write("operations.tsv",["provider","scope","operation","milliseconds"],phases)
    write("entailments.tsv",["provider","scope","probe","answer","asserted","firstNs","warmMedianNs"],answers)
    write("observations.tsv",["provider","scope","observation","value"],observations)

if __name__=="__main__":
    collect()

