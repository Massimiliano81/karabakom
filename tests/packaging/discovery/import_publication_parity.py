# SPDX-License-Identifier: Apache-2.0
"""Exercise governed imported registrations through packaged HTTPS REST and MCP discovery."""
import argparse
from concurrent.futures import ThreadPoolExecutor
import hashlib
import http.client
import json
import os
from pathlib import Path
import secrets
import socket
import ssl
import subprocess
import sys
import tempfile
import threading
import time
import xml.etree.ElementTree as ET

sys.dont_write_bytecode = True
import qualify
from mcp_parity import Parity, client


def seed_classpath():
    module = qualify.ROOT / "libraries/karabakom-integration"
    report = next((module / "target/surefire-reports").glob("TEST-*.xml"))
    tested = ET.parse(report).find(".//property[@name='java.class.path']").get("value")
    jars = []
    for item in tested.split(os.pathsep):
        path = Path(item)
        if path.name == "classes":
            jars.append(qualify.artifact(path.parent.parent))
        elif path.suffix == ".jar" and not path.name.startswith(("junit-", "opentest4j", "apiguardian")):
            jars.append(path)
    return os.pathsep.join(map(str, jars))


def exercise(work, sector):
    fixture = qualify.ROOT / "tests/governed-import-publication" / sector
    oracle = json.loads((fixture / "oracle.json").read_bytes())
    ids = oracle["assignments"]
    family = oracle["positions"][0]["edition"].rsplit(":", 1)[1]
    parity = Parity()
    directory = work / "installation"
    directory.mkdir()
    password = work / "tls-password"
    password.write_text(secrets.token_hex(24))
    store, ca, _ = qualify.tls(work, "listener", password)
    context = ssl.create_default_context(cafile=str(ca))
    cp = seed_classpath()
    scopes = {
        "owner": "integration:read integration:write concepts:read registration:submit registration:read runtime:register runtime:read",
        "reviewer": "registry:read registry:validate registry:approve registry:publish registry:reject registry:withdraw",
        "consumer": "discovery:read",
        "restricted": "discovery:read",
    }
    signed = subprocess.check_output([qualify.JAVA, "-Dqualification.mcpResource=" + parity.resource, "-cp", cp,
                                      qualify.HERE / "ProofCredentials.java", directory / "keys.json",
                                      *(v for pair in scopes.items() for v in pair)], text=True)
    stream = iter(signed.splitlines())
    tokens = {}
    for actor in scopes:
        tokens[actor] = next(stream)
        if scopes[actor] == "discovery:read":
            parity.tokens[actor] = next(stream)
    family_conf = f"{{version: 1, ontologies: {{{family}: {{}}}}}}"
    resources = sorted(ids.values())
    source = {"id":oracle["source"],"configuration":"parity",
              "format":{"sourceType":"openapi","mediaType":"application/json","version":"3.2.0"},
              "adapter":{"id":"openapi","version":"1"}}
    configuration_digest = hashlib.sha256(json.dumps(source,separators=(",",":")).encode()).hexdigest()
    config = f"""karabakom:
  setup: {family_conf}
  persistence: {{version: 1, type: tdb2, directory: db}}
  runtime: {{version: 1, enabled: true, lease-seconds: 600, heartbeat-seconds: 30}}
  discovery: {{version: 1, enabled: true, deadline-millis: 2000}}
  security:
    version: 1
    authentication: {{type: oauth2-jwt, issuer-uri: 'https://issuer.example', audience: discovery, principal-claim: client_id, jwks-file: keys.json}}
    authorization:
      providers:
        owner: {json.dumps(dict(principal="owner", enabled=True, permissions=[v for v in scopes["owner"].split() if v != "concepts:read"], **{"allowed-resource-namespaces":[ids["cap"].rsplit(":",1)[0]+":"]}))}
      operators:
        reviewer: {json.dumps(dict(permissions=scopes["reviewer"].split(), resources=resources))}
      consumers:
        owner: {json.dumps(dict(enabled=True, permissions=["concepts:read"], resources=resources))}
        consumer: {json.dumps(dict(enabled=True, permissions=["discovery:read"], resources=resources, **{"allow-unavailable": True}))}
        restricted: {json.dumps(dict(enabled=True, permissions=["discovery:read"], resources=[ids["cap"]], **{"allow-unavailable": True}))}
  registration:
    version: 1
    assignments: {json.dumps(dict.fromkeys(resources,"owner"))}
    import-sources: {json.dumps({ids[k]:oracle["source"] for k in ("binding","binding1","offer","offer1")})}
    import-configurations: {json.dumps({oracle["source"]:configuration_digest})}
""" + parity.configuration()
    (directory / "karabakom.yaml").write_text(config)
    result = subprocess.run([qualify.JAVA, "-cp", cp, qualify.HERE / "ImportPublicationSeed.java", directory, fixture],
                            input=tokens["owner"] + "\n", text=True, stdout=subprocess.PIPE, check=True)
    seed = json.loads(result.stdout.strip().splitlines()[-1])
    rejected, positive = seed["registrations"]
    assert seed["composition"] == oracle["composition"]
    port = client.port()
    launcher = parity.launcher(False)
    launcher[1] += os.pathsep + os.pathsep.join(str(qualify.artifact(m)) for m in (qualify.ROOT / "ontology").glob("karabakom-ontology-*"))
    server = subprocess.Popen([qualify.JAVA,"-Xmx3g",*launcher,directory,str(port),"https"], stdin=subprocess.PIPE,
                              env={**os.environ,"KARABAKOM_TLS_KEYSTORE":str(store),"KARABAKOM_TLS_PASSWORD_FILE":str(password)})
    management = "/api/v1/registry/registrations/"
    runtime = "/api/v1/runtime/instances"

    def request(actor, method, path, status, headers=None, body=None, retry_budget=False):
        connection = http.client.HTTPSConnection("127.0.0.1",port,context=context,timeout=30)
        try:
            head = {"Authorization":"Bearer "+tokens[actor], **(headers or {})}
            if body is not None:
                head["Content-Type"] = "application/json"
            for attempt in range(35):
                connection.request(method,path,headers=head,body=None if body is None else json.dumps(body))
                response = connection.getresponse()
                data = json.loads(response.read())
                if retry_budget and response.status == 429 and data.get("code") == "RATE_LIMITED":
                    connection.close()
                    time.sleep(2)
                    continue
                assert response.status == status, (method,path,response.status,data.get("code"))
                return data
            raise AssertionError("Search budget did not reopen")
        finally:
            connection.close()

    def compare(stage, expected, catalog=True, actor="consumer"):
        query = {"composition":seed["composition"],"capability":ids["cap"],"protocols":["REST"],
                 "inputs":[{"meaning":ids["keyRef"]}],"outputs":[{"meaning":ids["valueRef"]}],
                 "includeUnavailable":catalog}
        answer = request(actor,"POST","/api/v1/discovery/search",200,body=query,retry_budget=True)
        parity.compare(context,actor,query,answer)
        rows = [r for key in ("compatible","conditional","rejected") for r in answer[key]]
        if expected is None:
            assert not rows, (stage, rows)
        else:
            assert len(rows)==1 and rows[0]["offering"]==ids["offer1"] and rows[0]["contract"]==ids["contract1"]
            assert rows[0]["binding"]==ids["binding1"] and rows[0]["availability"]==expected, rows[0]
            technical = rows[0]["technical"]
            assert (technical["operation"],technical["method"],technical["routeTemplate"],technical["outputMediaType"]) == (
                    ids["read"],"GET","/lookup","application/json")
            fields = {(field["correspondence"],field["slot"],field["selector"]) for field in technical["fields"]}
            assert fields == {(ids["keyField"],ids["key"],"value"),(ids["valueField"],ids["value"],"$")}
            conditions = rows[0]["contractAssessment"]["conditions"]
            assert {ids["key"],ids["value"]} <= {c.get("slot") for c in conditions if c["outcome"]=="ESTABLISHED"}, conditions
        print("IMPORT_DISCOVERY",sector,stage,answer["snapshot"],len(rows),flush=True)
        return answer["snapshot"]

    def mixed():
        barrier = threading.Barrier(3)

        def validate_pending(receipt):
            barrier.wait()
            for _ in range(6):
                result = request("reviewer","POST",management+receipt+"/validate",200)
                assert result["base"] == seed["base"]

        def search():
            query = {"composition":seed["composition"],"capability":ids["cap"],"includeUnavailable":True}
            elapsed = []
            barrier.wait()
            for _ in range(8):
                started = time.perf_counter_ns()
                answer = request("consumer","POST","/api/v1/discovery/search",200,body=query)
                elapsed.append((time.perf_counter_ns()-started)/1e6)
                assert answer["snapshot"] == seed["base"] and not any(answer[k] for k in ("compatible","conditional","rejected"))
            return elapsed

        with ThreadPoolExecutor(3) as pool:
            writers = [pool.submit(validate_pending,id_) for id_ in (positive,rejected)]
            latencies = pool.submit(search).result()
            for writer in writers:
                writer.result()
        print("IMPORT_MIXED",sector,"writes=12 reads=8 maxMillis=",max(latencies),flush=True)
        assert max(latencies) < 2000, latencies

    try:
        for attempt in range(600):
            if server.poll() is not None:
                raise RuntimeError("Packaged listener stopped at startup")
            try:
                with socket.create_connection(("127.0.0.1",port),timeout=.5):
                    break
            except OSError:
                time.sleep(.1)
        assert compare("pending",None) == seed["base"]
        if sector == "banking":
            mixed()
        request("reviewer","POST",management+rejected+"/reject",200)
        assert compare("rejected",None) == seed["base"]
        validations = request("reviewer","POST",management+positive+"/validate",200)
        plan = {"Publication-Plan":validations["plan"]}
        request("reviewer","POST",management+positive+"/approve",200,plan)
        published = request("reviewer","POST",management+positive+"/publish",200,plan)
        assert compare("published","NO_ACTIVE_INSTANCE") == published["snapshot"]
        compare("before-lease",None,False)
        compare("scope-exclusion",None,True,"restricted")
        instance = {"composition":seed["composition"],"instanceId":"imported","asset":ids["app1"],
                    "offerings":[ids["offer1"]],"bindings":[ids["binding1"]]}
        request("owner","POST",runtime,200,body=instance)
        compare("active-lease","ACTIVE",False)
        withdrawal = {"Withdrawal-Base":published["snapshot"],"Withdrawal-Reason":"packaged proof",
                      "Withdrawal-Members":",".join(ids[k] for k in ("offer1","binding1","keyField","valueField"))}
        removed = request("reviewer","POST",management+positive+"/withdraw",200,withdrawal)
        assert compare("withdrawn",None) == removed["snapshot"]
        compare("withdrawn-lease",None,False)
        request("owner","POST",runtime,422,body={**instance,"instanceId":"withdrawn"})
        replay = request("reviewer","POST",management+positive+"/publish",200,plan)
        assert replay == published
        assert compare("historical-replay",None) == removed["snapshot"]
        print("PASS",sector,"governed imported REST/MCP parity",flush=True)
    finally:
        server.stdin.close()
        if server.wait(timeout=60) != 0:
            raise RuntimeError("Packaged listener failed")


if __name__ == "__main__":
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("sectors",nargs="*",default=["banking","insurance","manufacturing"])
    for sector in parser.parse_args().sectors:
        with tempfile.TemporaryDirectory(prefix="karabakom-import-parity-") as work:
            exercise(Path(work),sector)
