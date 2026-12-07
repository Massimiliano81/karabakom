# SPDX-License-Identifier: Apache-2.0
"""Exercise governed imported registrations through packaged HTTPS REST and MCP discovery."""
import argparse
import base64
from concurrent.futures import ThreadPoolExecutor
import hashlib
import http.client
import json
import os
import ipaddress
from pathlib import Path
import secrets
import statistics
import shutil
import socket
import ssl
import subprocess
import sys
import tempfile
import threading
import time
import uuid
import xml.etree.ElementTree as ET

sys.dont_write_bytecode = True
import qualify
from mcp_parity import Parity, client
from scoped_agentic_interop import run_sdk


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


def private_address():
    return next(address[4][0] for address in socket.getaddrinfo(socket.gethostname(), None, family=socket.AF_INET)
                if ipaddress.ip_address(address[4][0]).is_private and not ipaddress.ip_address(address[4][0]).is_loopback)


def acquisition_tls(work, address, password):
    store = work / "acquisition.p12"
    trust = work / "acquisition-trust.p12"
    pem = work / "acquisition.pem"
    for args, target in [(["-genkeypair", "-keyalg", "RSA", "-dname", "CN=packaged-acquisition",
                          "-ext", "SAN=ip:" + address, "-validity", "2"], store),
                         (["-exportcert", "-rfc", "-file", str(pem)], store),
                         (["-importcert", "-noprompt", "-file", str(pem)], trust)]:
        subprocess.run([qualify.KEYTOOL, *args, "-alias", "acquisition", "-keystore", target,
                        "-storetype", "PKCS12", "-storepass:file", password], check=True, capture_output=True)
    return store, trust


def exercise(work, sector, source_type="mcp", cold_restore=False, gate_c=False, contention=False, sdk_probe=False):
    fixture = qualify.ROOT / "tests/governed-import-publication" / sector
    marker = "C_GATE_PRIVATE_ORIGINAL_BYTES_7f46" if gate_c else None
    if gate_c:
        assert source_type == "openapi"
        fixture = work / sector
        shutil.copytree(qualify.ROOT / "tests/governed-import-publication" / sector, fixture)
        document = json.loads((fixture / "openapi.json").read_text(encoding="utf-8"))
        document["info"]["description"] = marker
        (fixture / "openapi.json").write_text(json.dumps(document, ensure_ascii=False), encoding="utf-8")
    oracle = json.loads((fixture / "oracle.json").read_bytes())
    ids = oracle["assignments"]
    if source_type == "a2a":
        ids = dict(ids)
        ids.update({role:f"urn:fixture:import:{sector}:{role}" for role in
                    ("key2","key2Field","key2Ref","value2","value2Field","value2Ref")})
    input_name,date_name,output_name,unit_name = ({
        "banking": ("transactionDescription","recordStatus","transactionDescription","recordStatus"),
        "insurance": ("legalName","registrationStart","internationalName","registrationEnd"),
        "manufacturing": ("requestedQuantity","requestedAt","availableQuantity","measuredAt")
    } if source_type == "a2a" else {
        "banking": ("loanId","referenceDate","balance","currency"),
        "insurance": ("policyId","effectiveDate","premium","currency"),
        "manufacturing": ("orderId","asOfDate","quantity","unit")
    })[sector]
    input_fields=sorted((input_name,date_name))
    output_fields=sorted((output_name,unit_name))
    field_types = ({
        "banking": {input_name:"string", date_name:"string", output_name:"string", unit_name:"string"},
        "insurance": {input_name:"string", date_name:"date", output_name:"string", unit_name:"date"},
        "manufacturing": {input_name:"decimal", date_name:"dateTime", output_name:"decimal", unit_name:"dateTime"}
    }[sector] if source_type == "a2a" else {})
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
        "owner": "integration:read integration:write concepts:read registration:submit registration:read runtime:register runtime:read runtime:heartbeat",
        "reviewer": "registry:read registry:validate registry:approve registry:publish registry:reject registry:withdraw",
        "consumer": "discovery:read concepts:read describe:read" if gate_c else "discovery:read",
        "restricted": "discovery:read",
    }
    signed = subprocess.check_output([qualify.JAVA, "-Dqualification.mcpResource=" + parity.resource, "-cp", cp,
                                      qualify.HERE / "ProofCredentials.java", directory / "keys.json",
                                      *(v for pair in scopes.items() for v in pair)], text=True)
    stream = iter(signed.splitlines())
    tokens = {}
    for actor in scopes:
        tokens[actor] = next(stream)
        if actor in ("consumer", "restricted"):
            parity.tokens[actor] = next(stream)
    family_conf = f"{{version: 1, ontologies: {{{family}: {{}}}}}}"
    resources = sorted(ids.values())
    source = {"id":oracle["source"],"configuration":"parity",
              "format":{"sourceType":source_type,"mediaType":"application/json",
                        "version":"1.0.1" if source_type == "a2a" else "2026-07-28" if source_type == "mcp" else "3.2.0"},
              "adapter":{"id":source_type,"version":"1"}}
    configuration_digest = hashlib.sha256(json.dumps(source,separators=(",",":")).encode()).hexdigest()
    integration_profile = {"version":"1","sources":[{
        "id":oracle["source"],"configuration":"parity","type":source_type,
        "mediaType":"application/json","formatVersion":source["format"]["version"],
        "destination":"https://provider.example/" + (".well-known/agent-card.json" if source_type == "a2a" else "catalog"),
        "peers":["10.13.4.5"]}]}
    profile_bytes = json.dumps(integration_profile,separators=(",",":")).encode()
    (directory / "integration-sources.json").write_bytes(profile_bytes)
    profile_digest = hashlib.sha256(profile_bytes).hexdigest()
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
        consumer: {json.dumps(dict(enabled=True, permissions=scopes["consumer"].split(), resources=resources, **{"allow-unavailable": True}))}
        restricted: {json.dumps(dict(enabled=True, permissions=["discovery:read"], resources=[ids["cap"]], **{"allow-unavailable": True}))}
  registration:
    version: 1
    assignments: {json.dumps(dict.fromkeys(resources,"owner"))}
    import-sources: {json.dumps({ids[k]:oracle["source"] for k in ("binding","binding1","offer","offer1")})}
    import-configurations: {json.dumps({oracle["source"]:configuration_digest})}
    integration-profile-sha256: '{profile_digest}'
""" + parity.configuration()
    (directory / "karabakom.yaml").write_text(config)
    acquisition_args = []
    if source_type in ("mcp", "a2a"):
        address = private_address()
        acquisition_password = work / "acquisition-password"
        acquisition_password.write_text(secrets.token_hex(24))
        acquisition_store, acquisition_trust = acquisition_tls(work, address, acquisition_password)
        acquisition_args = [source_type, address, acquisition_store, acquisition_trust, acquisition_password]
    result = subprocess.run([qualify.JAVA, "-cp", cp, qualify.HERE / "ImportPublicationSeed.java", directory, fixture,
                             *map(str, acquisition_args)],
                            input=tokens["owner"] + "\n", text=True, stdout=subprocess.PIPE,
                            stderr=subprocess.PIPE if gate_c else None)
    if result.returncode:
        if not gate_c:
            raise subprocess.CalledProcessError(result.returncode, "ImportPublicationSeed")
        diagnostic = result.stderr.replace(marker or "C_GATE_PRIVATE_ORIGINAL_BYTES_7f46", "[payload]")
        for token in tokens.values():
            diagnostic = diagnostic.replace(token, "[token]")
        raise RuntimeError(diagnostic[-1400:])
    if gate_c:
        assert marker not in result.stdout + result.stderr
        assert all(token not in result.stdout + result.stderr for token in tokens.values())
    seed = json.loads(result.stdout.strip().splitlines()[-1])
    rejected, positive = seed["registrations"]
    assert seed["composition"] == oracle["composition"]
    if not acquisition_args:
        address = private_address()
        acquisition_password = work / "acquisition-password"
        acquisition_password.write_text(secrets.token_hex(24))
        acquisition_store, acquisition_trust = acquisition_tls(work, address, acquisition_password)
    else:
        _, address, acquisition_store, acquisition_trust, acquisition_password = acquisition_args
    mock = subprocess.Popen([qualify.JAVA,"-cp",cp,qualify.HERE / "ImportPublicationSeed.java",
                             directory,fixture,"serve",source_type,address,acquisition_store,acquisition_password],
                            stdout=subprocess.PIPE,stderr=subprocess.PIPE,text=True)
    mock_port = int(mock.stdout.readline().strip())
    configured = integration_profile["sources"][0]
    configured["destination"] = f"https://{address}:{mock_port}/" + (
        ".well-known/agent-card.json" if source_type == "a2a" else "mcp" if source_type == "mcp" else "openapi.json")
    configured["peers"] = [address]
    configured["trustStore"] = str(acquisition_trust)
    configured["trustPasswordFile"] = str(acquisition_password)
    if source_type == "mcp":
        configured["credentialMountRoot"] = str(directory)
        configured["credentialMountKey"] = "acquisition-token"
    live_profile = json.dumps(integration_profile,separators=(",",":")).encode()
    (directory / "integration-sources.json").write_bytes(live_profile)
    live_digest = hashlib.sha256(live_profile).hexdigest()
    (directory / "karabakom.yaml").write_text(config.replace(profile_digest,live_digest))
    port = client.port()
    launcher = parity.launcher(False)
    launcher[1] += os.pathsep + os.pathsep.join(str(qualify.artifact(m)) for m in (qualify.ROOT / "ontology").glob("karabakom-ontology-*"))
    server_logs = []
    def start_server(installation, e_failure=False):
        output = {}
        if gate_c:
            log = (work / f"listener-{len(server_logs)}.log").open("w", encoding="utf-8")
            server_logs.append(log)
            output = {"stdout":log, "stderr":subprocess.STDOUT}
        selected = [*launcher]
        if e_failure:
            classes = work / "e-launcher-classes"
            classes.mkdir(exist_ok=True)
            source = qualify.ROOT / "tests/packaging/discovery/org/karabakom/mcp/DiscoveryFailureCheck.java"
            javac = Path(qualify.JAVA).with_name("javac.exe" if os.name == "nt" else "javac")
            subprocess.run([javac,"-cp",selected[1],"-d",classes,source],check=True)
            selected = ["-cp",str(classes)+os.pathsep+selected[1],"org.karabakom.mcp.DiscoveryFailureCheck"]
        running = subprocess.Popen([qualify.JAVA,"-Xmx3g",*selected,installation,str(port),"https"],
                                   stdin=subprocess.PIPE,env={**os.environ,"KARABAKOM_TLS_KEYSTORE":str(store),
                                                               "KARABAKOM_TLS_PASSWORD_FILE":str(password)}, **output)
        for _ in range(600):
            if running.poll() is not None:
                diagnostic = ""
                if gate_c:
                    log.flush()
                    diagnostic = Path(log.name).read_text(encoding="utf-8", errors="replace")[-1600:]
                    diagnostic = diagnostic.replace(marker, "[payload]")
                    for token in tokens.values():
                        diagnostic = diagnostic.replace(token, "[token]")
                raise RuntimeError("Packaged listener stopped at startup: " + diagnostic)
            try:
                with socket.create_connection(("127.0.0.1",port),timeout=.5):
                    return running
            except OSError:
                time.sleep(.1)
        raise RuntimeError("Packaged listener startup timed out")

    def stop_server(running):
        if "DiscoveryFailureCheck" in " ".join(map(str, running.args)) and running.poll() is None:
            running.stdin.write(b"Q")
            running.stdin.flush()
        running.stdin.close()
        if running.wait(timeout=60) != 0:
            raise RuntimeError("Packaged listener failed")

    server = None if source_type == "a2a" else start_server(directory)
    management = "/api/v1/registry/registrations/"
    runtime = "/api/v1/runtime/instances"

    def qualify_lease():
        instance = {"composition":seed["composition"],"instanceId":"imported","asset":ids["app1"],
                    "offerings":[ids["offer1"]],"bindings":[ids["binding1"]]}
        request("reviewer","POST",runtime,403,body=instance)
        lease = request("owner","POST",runtime,200,body=instance)
        compare("active-lease","ACTIVE",False)
        request("reviewer","PUT",runtime+"/imported/heartbeat",403,
                headers={"Runtime-Lease":lease["generation"]})
        renewed = request("owner","PUT",runtime+"/imported/heartbeat",200,
                          headers={"Runtime-Lease":lease["generation"]})
        assert renewed["generation"] == lease["generation"] and renewed["expires"] > lease["expires"]
        compare("renewed-lease","ACTIVE",False)
        return instance

    def request(actor, method, path, status, headers=None, body=None, retry_budget=False):
        connection = http.client.HTTPSConnection("127.0.0.1",port,context=context,timeout=30)
        try:
            head = {"Authorization":"Bearer "+tokens[actor], **(headers or {})}
            if body is not None:
                head["Content-Type"] = "application/json"
            for attempt in range(35):
                connection.request(method,path,headers=head,body=None if body is None else json.dumps(body))
                response = connection.getresponse()
                raw = response.read()
                if gate_c:
                    assert marker.encode() not in raw
                    assert all(token.encode() not in raw for token in tokens.values())
                data = json.loads(raw)
                if retry_budget and response.status == 429 and data.get("code") == "RATE_LIMITED":
                    connection.close()
                    time.sleep(2)
                    continue
                assert response.status == status, (method,path,response.status,data.get("code"))
                return data
            raise AssertionError("Search budget did not reopen")
        finally:
            connection.close()

    def management_smoke():
        base = "/api/v1/integrations/sources"
        sources = request("owner","GET",base,200)
        assert len(sources) == 1 and sources[0]["id"] == oracle["source"]
        assert sources[0]["head"] == seed["sourceRevision"]
        assert sources[0]["acquisition"]["allowedPeerCount"] == 1
        assert all(secret not in str(sources) for secret in
                   ("destination","credentialEnvironment","credentialMountRoot","credentialMountKey","trustStore"))
        detail = request("owner","GET",base+"/"+oracle["source"],200)
        assert detail == sources[0]
        draft = request("owner","GET",base+"/"+oracle["source"]+"/drafts/"+seed["sourceRevision"],200)
        assert draft["revision"] == seed["sourceRevision"] and draft["metadata"]["operations"]
        receipt = request("owner","GET",base+"/"+oracle["source"]+"/receipts/"+seed["acquisitionAttempt"],200)
        assert receipt["revision"] == seed["sourceRevision"] and receipt["acquisitionAttempts"]
        proposal = request("owner","POST",base+"/"+oracle["source"]+"/mappings/proposals",200,
                           body={"revision":seed["sourceRevision"],"selectors":[{"target":"CAPABILITY",
                           "path":["operations",draft["metadata"]["operations"][0]["key"]]}]})
        assert proposal["policy"] == "english-3" and proposal["decisions"]
        invalid_proposal = request("owner","POST",base+"/"+oracle["source"]+"/mappings/proposals",422,
                                   body={"revision":seed["sourceRevision"],"selectors":[None]})
        assert invalid_proposal["code"] == "INVALID_SELECTOR"
        invalid_intent = request("owner","POST",base+"/"+oracle["source"]+"/intents",400,
                                 body={**seed["prepares"][1],"selections":[None]})
        assert invalid_intent["code"] == "MALFORMED_REQUEST"
        request("owner","GET",base+"/"+oracle["source"]+"/drafts/not-a-revision",400)
        request("reviewer","GET",base+"/"+oracle["source"],403)
        request("reviewer","POST",base+"/"+oracle["source"]+"/acquire",403,
                body={"expected":seed["sourceRevision"],"attempt":str(uuid.uuid4())})
        acquired = request("owner","POST",base+"/"+oracle["source"]+"/acquire",200,
                           body={"expected":seed["sourceRevision"],"attempt":str(uuid.uuid4())})
        assert acquired["revision"] == seed["sourceRevision"]
        assert mock.wait(timeout=20) == 0
        unavailable = request("owner","POST",base+"/"+oracle["source"]+"/acquire",503,
                              body={"expected":seed["sourceRevision"],"attempt":str(uuid.uuid4())})
        assert unavailable["code"] in ("ACQUISITION_FAILED","TLS_FAILURE","TIMEOUT"), unavailable
        assertion = request("owner","POST",base+"/"+oracle["source"]+"/mappings/assertions",200,
                            body={"version":"1","id":str(uuid.uuid4()),"revision":1,
                                  "source":oracle["source"],"artifact":seed["sourceRevision"],
                                  "content":seed["contentFingerprint"],"composition":seed["composition"],
                                  "entries":seed["entries"][:1] if source_type == "a2a" or
                                  (source_type == "mcp" and sector == "banking") else seed["entries"]})
        assert assertion["origin"] == "MANUAL" and assertion["manifest"]["artifact"] == seed["sourceRevision"]
        prepare = seed["prepares"][1]
        if source_type != "a2a" and not (source_type == "mcp" and sector == "banking"):
            prepare["selections"] = [{"citation":{**entry["citation"],"manifest":assertion["manifest"]["id"]},
                                      "fingerprint":assertion["fingerprint"]} for entry in prepare["selections"]]
        intent = request("owner","POST",base+"/"+oracle["source"]+"/intents",200,body=prepare)["intent"]
        submitted = request("owner","POST",base+"/"+oracle["source"]+"/intents/"+intent+"/submit",200,body={})
        linked_new = request("owner","GET",base+"/"+oracle["source"]+"/intents/"+intent,200)
        assert submitted["receipt"]["registrationId"] == linked_new["registrationId"]
        request("owner","POST",base+"/"+oracle["source"]+"/intents",409,
                body={**prepare,"base":str(uuid.uuid4())})
        for digest, registration in zip(seed["intents"], seed["registrations"], strict=True):
            linked = request("owner","GET",base+"/"+oracle["source"]+"/intents/"+digest,200)
            assert linked["registrationId"] == registration

    if server is not None:
        management_smoke()

    def sdk_published():
        query = {"composition":seed["composition"],"capability":ids["cap"],
                 "protocols":["A2A" if source_type == "a2a" else "MCP" if source_type == "mcp" else "REST"],
                 "inputs":[{"meaning":ids["keyRef"]}],"outputs":[{"meaning":ids["valueRef"]}],
                 "includeUnavailable":True}
        if source_type == "a2a":
            xsd="http://www.w3.org/2001/XMLSchema#"
            query["inputs"][0]["datatype"]=xsd+field_types[input_fields[0]]
            query["outputs"][0]["datatype"]=xsd+field_types[output_fields[0]]
            query["inputs"].append({"meaning":ids["key2Ref"],"datatype":xsd+field_types[input_fields[1]]})
            query["outputs"].append({"meaning":ids["value2Ref"],"datatype":xsd+field_types[output_fields[1]]})
        output=run_sdk(parity.resource,ca,parity.tokens["consumer"],client.CP,work,
                       [{"name":"semantic_search","arguments":query}])
        assert "2026-07-28" in output["versions"]
        assert any(tool["name"]=="semantic_search" for tool in output["tools"])
        sdk_result=output["results"][0]
        assert not sdk_result.get("isError") and sdk_result.get("structuredContent")
        sdk_projection=sdk_result["structuredContent"]
        rest_projection=request("consumer","POST","/api/v1/discovery/search",200,body=query,retry_budget=True)
        assert {key:value for key,value in sdk_projection.items() if key!="evaluatedAt"} == {
            key:value for key,value in rest_projection.items() if key!="evaluatedAt"}
        sdk_rows=[row for key in ("compatible","conditional","rejected")
                  for row in sdk_projection[key]]
        assert len(sdk_rows)==1 and sdk_rows[0]["offering"]==ids["offer1"]
        assert sdk_rows[0]["binding"]==ids["binding1"] and sdk_rows[0]["availability"]=="NO_ACTIVE_INSTANCE"
        print("SDK_IMPORTED",sector,source_type,sdk_rows[0]["technical"],flush=True)

    def compare(stage, expected, catalog=True, actor="consumer"):
        query = {"composition":seed["composition"],"capability":ids["cap"],"protocols":["A2A" if source_type == "a2a" else "MCP" if source_type == "mcp" else "REST"],
                 "inputs":[{"meaning":ids["keyRef"]}],"outputs":[{"meaning":ids["valueRef"]}],
                 "includeUnavailable":catalog}
        if source_type == "a2a":
            xsd="http://www.w3.org/2001/XMLSchema#"
            query["inputs"][0]["datatype"]=xsd+field_types[input_fields[0]]
            query["outputs"][0]["datatype"]=xsd+field_types[output_fields[0]]
            query["inputs"].append({"meaning":ids["key2Ref"],"datatype":xsd+field_types[input_fields[1]]})
            query["outputs"].append({"meaning":ids["value2Ref"],"datatype":xsd+field_types[output_fields[1]]})
        started = time.perf_counter_ns()
        answer = request(actor,"POST","/api/v1/discovery/search",200,body=query,retry_budget=True)
        rest_ms = (time.perf_counter_ns()-started)/1e6
        started = time.perf_counter_ns()
        parity.compare(context,actor,query,answer)
        mcp_ms = (time.perf_counter_ns()-started)/1e6
        if source_type == "a2a" and stage == "published":
            for transport, elapsed in (("REST",rest_ms),("MCP",mcp_ms)):
                assert elapsed <= 4000, (transport,stage,elapsed)
                print("A2A_DEADLINE",sector,transport,round(elapsed,3),
                      "WARNING" if elapsed > 2000 else "PASS",flush=True)
        rows = [r for key in ("compatible","conditional","rejected") for r in answer[key]]
        if expected is None:
            assert not rows, (stage, rows)
        else:
            assert len(rows)==1 and rows[0]["offering"]==ids["offer1"] and rows[0]["contract"]==ids["contract1"]
            assert rows[0]["binding"]==ids["binding1"] and rows[0]["availability"]==expected, rows[0]
            technical = rows[0]["technical"]
            if source_type == "a2a":
                assert (technical["operation"],technical["operationIdentifier"],technical["advertisedSkill"],technical["advertisedAgent"],
                        technical["endpoint"],technical["transport"],technical["declarationStatus"]) == (
                        ids["read"],"SendMessage","lookupEntity","Sector Agent","https://provider.example/a2a",
                        "HTTPS JSON-RPC","PUBLISHED_DECLARATION_UNVERIFIED"), technical
                assert json.loads(technical["securityMetadata"]) == {
                    "requirements":[{"schemes":{"bearer":{"list":[]}}}],
                    "schemes":{"bearer":{"httpAuthSecurityScheme":{"scheme":"Bearer"}}}}, technical
            elif source_type == "mcp":
                assert (technical["operation"],technical["operationIdentifier"],technical["endpoint"],
                        technical["protocol"]) == (ids["read"],"lookupEntity","https://provider.example/mcp",
                                                "https://karabakom.org/karabakom/ontology/interface/MCP"), technical
                assert technical.get("method") is None and technical.get("routeTemplate") is None, technical
            else:
                assert (technical["operation"],technical["method"],technical["routeTemplate"],technical["outputMediaType"]) == (
                        ids["read"],"GET","/lookup","application/json")
            fields = {(field["correspondence"],field["slot"],field["selector"]) for field in technical["fields"]}
            assert fields == ({(ids["keyField"],ids["key"],"value"),(ids["valueField"],ids["value"],"$")}
                              if source_type == "openapi" else
                              {(ids["keyField"],ids["key"],"/params/message/parts/0/data/"+input_fields[0]),
                               (ids["key2Field"],ids["key2"],"/params/message/parts/0/data/"+input_fields[1]),
                               (ids["valueField"],ids["value"],"/result/message/parts/0/data/"+output_fields[0]),
                               (ids["value2Field"],ids["value2"],"/result/message/parts/0/data/"+output_fields[1])}
                              if source_type == "a2a" else
                              {(ids["keyField"],ids["key"],"/value"),
                               (ids["valueField"],ids["value"],"/structuredContent/entity")}), fields
            conditions = rows[0]["contractAssessment"]["conditions"]
            expected_slots={ids["key"],ids["value"]}
            if source_type == "a2a":
                expected_slots={ids["key" if input_fields[0]==input_name else "key2"],ids["value"],ids["value2"]}
            assert expected_slots <= {c.get("slot") for c in conditions if c["outcome"]=="ESTABLISHED"}, conditions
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

    def measure_contention(published):
        query = {"composition":seed["composition"],"capability":ids["cap"],
                 "protocols":["MCP" if source_type == "mcp" else "REST"],
                 "inputs":[{"meaning":ids["keyRef"]}],"outputs":[{"meaning":ids["valueRef"]}],
                 "includeUnavailable":True}
        observations = {transport:{phase:[] for phase in ("uncontended","readers","writer","mixed")}
                        for transport in ("REST","MCP")}

        def discovery(transport, phase, barrier=None):
            if barrier: barrier.wait()
            start = time.perf_counter_ns()
            try:
                if transport == "REST":
                    status, raw = qualify.exchange(f"https://127.0.0.1:{port}", "/api/v1/discovery/search",
                                                   str(ca), tokens["consumer"], json.dumps(query).encode())
                    result = json.loads(raw)
                    code = result.get("code")
                    answer = result
                else:
                    status, _, raw = client.protocol(context, parity.resource, "tools/call",
                                                     parity.tokens["consumer"], "semantic_search", query)
                    result = json.loads(raw)
                    content = result.get("result", {})
                    code = content.get("content", [{}])[0].get("text") if content.get("isError") else None
                    answer = content.get("structuredContent", {})
                rows = [row for key in ("compatible","conditional","rejected") for row in answer.get(key, [])]
                success = (status == 200 and answer.get("snapshot") == published["snapshot"]
                           and len(rows) == 1 and rows[0].get("offering") == ids["offer1"]
                           and rows[0].get("binding") == ids["binding1"])
                outcome = "success" if success else ("deadline" if code in ("DISCOVERY_TIMEOUT", "PERSISTENCE_DEADLINE_CANCELLED")
                        else "rejection" if status == 429 or code in ("RATE_LIMITED", "MATCH_BUSY", "PERSISTENCE_ADMISSION_REJECTED")
                        else "unexpected")
            except Exception as failure:
                outcome = "unexpected"
                code = type(failure).__name__
            end = time.perf_counter_ns()
            observations[transport][phase].append(((end-start)/1e6, outcome, code, start, end))

        def writer(barrier):
            # A stale validation records its failure in a protected audit write.
            barrier.wait()
            start = time.perf_counter_ns()
            request("reviewer", "POST", management+rejected+"/validate", 409)
            return start, time.perf_counter_ns()

        for transport in observations:
            if transport == "MCP":
                # The packaged listener admits ten discovery requests per minute
                # across both transports. Start the second transport in a fresh window.
                time.sleep(61)
            for _ in range(2): discovery(transport, "uncontended")
            with ThreadPoolExecutor(2) as pool:
                list(pool.map(lambda _: discovery(transport, "readers"), range(2)))
            with ThreadPoolExecutor(4) as pool:
                barrier = threading.Barrier(4)
                writes = [pool.submit(writer, barrier) for _ in range(2)]
                list(pool.map(lambda _: discovery(transport, "writer", barrier), range(2)))
                intervals = [write.result() for write in writes]
                assert any(a < row[4] and row[3] < b for a,b in intervals
                           for row in observations[transport]["writer"]), "writer/search requests did not overlap"
            with ThreadPoolExecutor(5) as pool:
                barrier = threading.Barrier(4)
                writes = [pool.submit(writer, barrier) for _ in range(2)]
                reads = [pool.submit(lambda: request("owner", "GET", "/api/v1/registrations/"+positive, 200))]
                list(pool.map(lambda _: discovery(transport, "mixed", barrier), range(2)))
                intervals = [write.result() for write in writes]
                for task in reads: task.result()
                assert any(a < row[4] and row[3] < b for a,b in intervals
                           for row in observations[transport]["mixed"]), "mixed writer/search requests did not overlap"
            for phase, samples in observations[transport].items():
                ordered = sorted(row[0] for row in samples)
                counts = {kind:sum(row[1] == kind for row in samples)
                          for kind in ("success", "deadline", "rejection", "unexpected")}
                print("D_CONTENTION", json.dumps({"transport":transport,"phase":phase,"samples":len(samples),
                      "medianMs":round(statistics.median(ordered),3),
                      "p95Ms":round(ordered[max(0, (95*len(ordered)+99)//100-1)],3),
                      "maxMs":round(ordered[-1],3),"rejectionCodes":sorted({str(row[2]) for row in samples
                      if row[1] == "rejection"}),**counts},sort_keys=True),flush=True)
        assert all(row[1] != "unexpected" for phases in observations.values() for rows in phases.values() for row in rows)

    def private_probe(installation):
        result=subprocess.check_output([qualify.JAVA,"-cp",cp,qualify.HERE / "ImportPublicationSeed.java",
                                        installation,fixture,"inspect",seed["acquisitionAttempt"],source_type],
                                       input=tokens["owner"]+"\n"+tokens["restricted"]+"\n",text=True)
        return json.loads(result.strip().splitlines()[-1])

    transfer=[qualify.JAVA,"-cp",cp,qualify.ROOT / "tools/storage/org/karabakom/tools/StoreTransfer.java"]

    def fresh_restore(source_installation,label):
        archive=work/(label+".nq")
        digest=subprocess.check_output([*transfer,"export",source_installation/"db",archive],text=True).strip()
        target=work/label
        shutil.copytree(source_installation,target,ignore=shutil.ignore_patterns("db"))
        subprocess.run([*transfer,"restore",target/"db",archive,digest],check=True)
        subprocess.run([*transfer,"verify",target/"db",archive,digest],check=True)
        print("IMPORT_COLD_TRANSFER",sector,label,str(source_installation),str(target),digest,flush=True)
        return target,digest

    def verify_private(probe,original):
        assert probe == original, "Immutable private evidence changed during transfer"
        assert probe["composition"] == oracle["composition"]
        receipt=probe["receipt"]
        draft=probe["draft"]
        assert receipt["revision"] == seed["sourceRevision"] == draft["revision"]
        assert receipt["contentFingerprint"] == seed["contentFingerprint"] == draft["contentFingerprint"]
        expected_members = {"discover","page0","page1"} if source_type == "mcp" else {"root"}
        assert set(probe["acquisitions"]) == expected_members
        assert receipt["members"] == {name:part["contentFingerprint"] for name,part in probe["acquisitions"].items()}
        if source_type == "mcp":
            assert {part["acquisition"]["operation"] for part in probe["acquisitions"].values()} == {
                "MCP_server/discover","MCP_tools/list"}
            assert probe["acquisitions"]["page1"]["acquisition"]["requestFingerprint"] == hashlib.sha256(
                b"next-page").hexdigest()
        for part in probe["acquisitions"].values():
            assert part["contentFingerprint"] == part["acquisition"]["evidence"]["sha256"]
            if source_type == "mcp":
                assert part["acquisition"]["evidence"]["status"] == 200
            if source_type == "mcp":
                assert part["acquisition"]["evidence"]["media"] == "application/json"
        for name,part in probe["acquisitions"].items():
            raw = base64.b64decode(probe["originals"][name], validate=True)
            assert hashlib.sha256(raw).hexdigest() == part["acquisition"]["evidence"]["sha256"]
            assert part["attempt"] == receipt["acquisitionAttempts"][name]
            if source_type == "openapi":
                assert raw == (fixture / "openapi.json").read_bytes()
            else:
                tool = ('{"name":"lookupEntity","description":"Look up a sector entity",'
                        '"inputSchema":{"type":"object","properties":{"value":{"type":"string"}},'
                        '"required":["value"]}' + ('' if sector == "banking" else
                        ',"outputSchema":{"type":"object","properties":{"entity":{"type":"string"}},'
                        '"required":["entity"]}') + '}')
                results = {
                    "discover": '{"supportedVersions":["2026-07-28"],"capabilities":{"tools":{}},"ttlMs":0,"cacheScope":"private","resultType":"complete"}',
                    "page0": '{"tools":[],"nextCursor":"next-page","ttlMs":0,"cacheScope":"private","resultType":"complete"}',
                    "page1": '{"tools":[' + tool + '],"ttlMs":0,"cacheScope":"private","resultType":"complete"}',
                }
                assert raw == ('{"jsonrpc":"2.0","id":1,"result":' + results[name] + '}').encode("ascii")
            print("EXACT_RESTORED_EVIDENCE",sector,source_type,name,
                  part["acquisition"]["evidence"]["sha256"],flush=True)
        diagnostics={finding["code"] for finding in draft["result"]["diagnostics"]}
        if source_type == "mcp":
            assert ("MISSING_OUTPUT_SCHEMA" in diagnostics) == (sector == "banking"), diagnostics
        assert draft["source"]["id"] == oracle["source"]
        if source_type == "mcp":
            assert draft["result"]["candidate"]["operations"][0]["key"] == "lookupEntity"
        if source_type == "mcp" and sector == "banking":
            assert "outputSchema" not in draft["result"]["candidate"]["contractJson"]
        elif source_type == "mcp":
            assert "outputSchema" in draft["result"]["candidate"]["contractJson"]
        print("MCP_PRIVATE_RECOVERY",sector,seed["sourceRevision"],seed["contentFingerprint"],flush=True)

    try:
        if source_type == "a2a":
            private = private_probe(directory)
            assert set(private["originals"]) == {"card"}
            original = base64.b64decode(private["originals"]["card"], validate=True)
            card = json.loads(original)
            assert card["name"] == "Sector Agent" and card["skills"][0]["id"] == "lookupEntity"
            assert hashlib.sha256(original).hexdigest() == private["acquisitions"]["card"]["acquisition"]["evidence"]["sha256"]
            assert private["acquisitions"]["card"]["acquisition"]["operation"] == "METADATA_GET"
            source_url = private["acquisitions"]["card"]["acquisition"]["sourceUrl"]
            assert source_url.startswith("https://") and source_url.endswith("/.well-known/agent-card.json")
            assert not any(part in source_url for part in ("?", "#", "@", "token", "secret"))
            server = start_server(directory)
            management_smoke()
            assert compare("pending",None) == seed["base"]
            request("reviewer","POST",management+rejected+"/reject",200)
            validated = request("reviewer","POST",management+positive+"/validate",200)
            plan = {"Publication-Plan": validated["plan"]}
            request("reviewer","POST",management+positive+"/approve",200,plan)
            published = request("reviewer","POST",management+positive+"/publish",200,plan)
            assert compare("published","NO_ACTIVE_INSTANCE") == published["snapshot"]
            if sdk_probe:
                sdk_published()
            if cold_restore:
                source_history=request("reviewer","GET",management+positive,200)
                stop_server(server)
                original_private=private_probe(directory)
                server=start_server(directory)
                assert compare("ordinary-restart","NO_ACTIVE_INSTANCE")==published["snapshot"]
                assert request("reviewer","GET",management+positive,200)==source_history
                stop_server(server)
                restored,_=fresh_restore(directory,"a2a-published-restored")
                assert private_probe(restored)==original_private
                server=start_server(restored)
                assert compare("restored-published","NO_ACTIVE_INSTANCE") == published["snapshot"]
                assert request("reviewer","GET",management+positive,200)==source_history
            history = request("reviewer","GET",management+positive,200)
            evidence = history["importEvidence"]
            assert evidence["converter"] == "a2a-direct-message-1"
            assert evidence["supplement"]["source"] == oracle["source"]
            assert evidence["supplement"]["content"] == seed["contentFingerprint"]
            assert "requestSelectors" in evidence["supplement"]["schemaJson"]
            assert len(evidence["rows"]) == 5
            description=history["description"]
            expected_terms={
                "banking": ("hasTransactionRecordStatus","hasTransactionDescription",
                            "hasTransactionRecordStatus","hasTransactionDescription"),
                "insurance": ("legalName","registrationStart","internationalName","registrationEnd"),
                "manufacturing": ("hasDateTimeInstantValue","hasSimpleExpressionValue",
                                  "hasSimpleExpressionValue","hasDateTimeInstantValue")
            }[sector]
            expected_prefix={
                "banking": "https://spec.edmcouncil.org/fibo/ontology/FBC/ProductsAndServices/ClientsAndAccounts/",
                "insurance": "https://gov.tesseract.academy/def/insurance#",
                "manufacturing": "https://spec.industrialontologies.org/ontology/construct/"
            }[sector]
            expected_digest={
                "banking": "e77d10859802245981f0b2ca2d55cff26066f71f563314da050950d98f443f31",
                "insurance": "9ab7ca5c43667f305fe3fe4599b744f97455ed2e39c015ac1339bd95bed2975c",
                "manufacturing": "cda4601f472d7d73ce7e4d17540c126f742452ada09402b93987613688eba55d"
            }[sector]
            expected_ontology={
                "banking": "https://spec.edmcouncil.org/fibo/ontology/FBC/ProductsAndServices/ClientsAndAccounts/",
                "insurance": "https://gov.tesseract.academy/def/insurance",
                "manufacturing": "https://spec.industrialontologies.org/ontology/core/Core/"
            }[sector]
            capability_term={
                "banking": "https://spec.edmcouncil.org/fibo/ontology/FBC/ProductsAndServices/ClientsAndAccounts/TransactionRecord",
                "insurance": "https://gov.tesseract.academy/def/insurance#InsuranceUndertaking",
                "manufacturing": "https://spec.industrialontologies.org/ontology/construct/ValueExpression"
            }[sector]
            capability_row=next(row for row in evidence["rows"] if row["member"]==ids["cap"])
            assert capability_row["assertion"]["entry"]["concept"]==capability_term
            assert f'<{ids["capRef"]}> <https://karabakom.org/karabakom/ontology/core/referencedTermIRI> "{capability_term}"' in description
            assert f'<{ids["capRef"]}> <https://karabakom.org/karabakom/ontology/core/referencedTermKind> <https://karabakom.org/karabakom/ontology/core/CLASS>' in description
            assert f'<{ids["capRef"]}> <https://karabakom.org/karabakom/ontology/core/sourceDocumentDigest> "{expected_digest}"' in description
            for role,term in zip(("key","key2","value","value2"),expected_terms):
                member=ids[role]
                row=next(row for row in evidence["rows"] if row["member"]==member)
                assert row["assertion"]["entry"]["concept"]==expected_prefix+term
                direction,field=("inputSchema",input_fields[0 if role=="key" else 1]) if role.startswith("key") else (
                    "outputSchema",output_fields[0 if role=="value" else 1])
                assert row["assertion"]["entry"]["selector"]=={
                    "target":"PARAMETER" if role.startswith("key") else "OUTPUT",
                    "path":["operations", "skill-"+hashlib.sha256(b"lookupEntity").hexdigest(), direction, "properties", field]}
                assert row["correspondence"]==ids[role+"Field"] and row["reference"]==ids[role+"Ref"]
                ref=ids[role+"Ref"]
                assert f'<{ref}> <https://karabakom.org/karabakom/ontology/core/referencedTermIRI> "{expected_prefix+term}"' in description
                assert f'<{ref}> <https://karabakom.org/karabakom/ontology/core/referencedOntologyIRI> "{expected_ontology}"' in description
                assert f'<{ref}> <https://karabakom.org/karabakom/ontology/core/referencedTermKind> <https://karabakom.org/karabakom/ontology/core/DATATYPE_PROPERTY>' in description
                assert f'<{ref}> <https://karabakom.org/karabakom/ontology/core/sourceDocumentDigest> "{expected_digest}"' in description
            datatype="https://karabakom.org/karabakom/ontology/capability/valueDatatype"
            minimum="https://karabakom.org/karabakom/ontology/capability/minimumCardinality"
            assert description.count(f"<{datatype}>")==4
            for role,local,mandatory in (("key",field_types[input_fields[0]],input_fields[0]==input_name),
                                         ("key2",field_types[input_fields[1]],input_fields[1]==input_name),
                                         ("value",field_types[output_fields[0]],True),
                                         ("value2",field_types[output_fields[1]],True)):
                assert f'<{ids[role]}> <{datatype}> "http://www.w3.org/2001/XMLSchema#{local}"^^<http://www.w3.org/2001/XMLSchema#anyURI>' in description
                assert f'<{ids[role]}> <{minimum}> "{1 if mandatory else 0}"^^<http://www.w3.org/2001/XMLSchema#integer>' in description
            assert compare("before-lease",None,False) == published["snapshot"]
            instance = qualify_lease()
            withdrawal = {"Withdrawal-Base":published["snapshot"],"Withdrawal-Reason":"packaged proof",
                          "Withdrawal-Members":",".join(ids[k] for k in ("offer1","binding1","keyField","valueField","key2Field","value2Field"))}
            removed = request("reviewer","POST",management+positive+"/withdraw",200,withdrawal)
            assert compare("withdrawn",None) == removed["snapshot"]
            compare("withdrawn-lease",None,False)
            request("owner","POST",runtime,422,body={**instance,"instanceId":"withdrawn"})
            if cold_restore:
                stop_server(server)
                withdrawn_private=private_probe(restored)
                withdrawn_restore,_=fresh_restore(restored,"a2a-withdrawn-restored")
                assert private_probe(withdrawn_restore)==withdrawn_private
                server=start_server(withdrawn_restore)
                assert compare("restored-withdrawn",None)==removed["snapshot"]
            replay = request("reviewer","POST",management+positive+"/publish",200,plan)
            assert replay["state"] == "PUBLISHED" and compare("historical-replay",None) == removed["snapshot"]
            print("A2A_PACKAGED_PASS",sector,published["snapshot"],removed["snapshot"],flush=True)
            return
        assert compare("pending",None) == seed["base"]
        if sector == "banking" and not cold_restore and not gate_c and not contention:
            mixed()
        if contention:
            validations = request("reviewer","POST",management+positive+"/validate",200)
            plan = {"Publication-Plan":validations["plan"]}
            request("reviewer","POST",management+positive+"/approve",200,plan)
            published = request("reviewer","POST",management+positive+"/publish",200,plan)
            measure_contention(published)
            return
        request("reviewer","POST",management+rejected+"/reject",200)
        assert compare("rejected",None) == seed["base"]
        validations = request("reviewer","POST",management+positive+"/validate",200)
        plan = {"Publication-Plan":validations["plan"]}
        request("reviewer","POST",management+positive+"/approve",200,plan)
        published = request("reviewer","POST",management+positive+"/publish",200,plan)
        receipt = request("owner","GET","/api/v1/registrations/"+positive,200)
        assert receipt["registrationId"] == positive and receipt["composition"] == oracle["composition"]
        request("owner","POST","/api/v1/discovery/search",403,
                body={"composition":seed["composition"],"capability":ids["cap"],"includeUnavailable":True})
        denied, _, denied_body = client.protocol(context,parity.resource,"tools/call",None,"semantic_search",
                                       {"composition":seed["composition"],"capability":ids["cap"]})
        assert denied == 401, denied
        if gate_c:
            assert marker.encode() not in denied_body and b"metadata-only-fixture" not in denied_body
        assert compare("published","NO_ACTIVE_INSTANCE") == published["snapshot"]
        if sdk_probe:
            sdk_published()
        if gate_c:
            # Earlier publication and authorization probes share this listener's
            # ten-request discovery window; isolate the E observations from them.
            time.sleep(61)
            query = {"composition":seed["composition"],"capability":ids["cap"],"includeUnavailable":True}
            began = time.perf_counter_ns()
            rest = request("consumer","POST","/api/v1/discovery/search",200,body=query)
            elapsed = (time.perf_counter_ns()-began)/1e6
            rest_rows = [row for key in ("compatible","conditional","rejected") for row in rest[key]]
            assert (rest["snapshot"] == published["snapshot"] and len(rest_rows) == 1
                    and rest_rows[0]["offering"] == ids["offer1"]
                    and rest_rows[0]["binding"] == ids["binding1"] and elapsed <= 4000), (rest,elapsed)
            print("E_WIRE",json.dumps({"transport":"REST","request":"search","outcome":"success",
                  "milliseconds":round(elapsed,3),"qualification":"PASS" if elapsed <= 2000 else "WARNING"}),flush=True)
            for name, arguments in (("semantic_search", {"composition":seed["composition"],"capability":ids["cap"],"includeUnavailable":True}),
                                    ("semantic_describe", {"kind":"BINDING","iri":ids["binding1"]}),
                                    ("semantic_concepts", {"mode":"LABEL","value":"asset"})):
                began = time.perf_counter_ns()
                code, _, raw = client.protocol(context, parity.resource, "tools/call", parity.tokens["consumer"], name, arguments)
                elapsed = (time.perf_counter_ns()-began)/1e6
                assert code == 200 and marker.encode() not in raw and all(token.encode() not in raw for token in tokens.values()), (name, code)
                result = json.loads(raw).get("result", {})
                assert result.get("isError") is False and elapsed <= 4000, (name,result,elapsed)
                content = result["structuredContent"]
                if name == "semantic_search":
                    rows = [row for key in ("compatible","conditional","rejected") for row in content[key]]
                    assert (content["snapshot"] == published["snapshot"] and len(rows) == 1
                            and rows[0]["offering"] == ids["offer1"] and rows[0]["binding"] == ids["binding1"]), content
                elif name == "semantic_describe":
                    assert content["snapshot"] == published["snapshot"] and content["iri"] == ids["binding1"], content
                else:
                    assert content["concepts"] and content["composition"] == seed["composition"], content
                print("E_WIRE",json.dumps({"transport":"MCP","request":name,"outcome":"success",
                      "milliseconds":round(elapsed,3),"qualification":"PASS" if elapsed <= 2000 else "WARNING"}),flush=True)
            print("GATE_C_WIRE", sector, "REST and MCP search/describe/concepts isolated", flush=True)
            stop_server(server)
            server = start_server(directory, True)
            def wait_marker(marker):
                until = time.monotonic() + 10
                while time.monotonic() < until:
                    server_logs[-1].flush()
                    if marker in Path(server_logs[-1].name).read_text(encoding="utf-8", errors="replace"):
                        return
                    time.sleep(.02)
                raise AssertionError("Packaged failure barrier did not arrive: " + marker)
            def timed_rest():
                start = time.perf_counter_ns()
                status, raw = qualify.exchange(f"https://127.0.0.1:{port}", "/api/v1/discovery/search",
                                               str(ca), tokens["consumer"], json.dumps(query).encode())
                return f"{status}:{json.loads(raw).get('code')}", (time.perf_counter_ns()-start)/1e6
            def timed_mcp(name, args):
                start = time.perf_counter_ns()
                status, _, raw = client.protocol(context, parity.resource, "tools/call",
                                                 parity.tokens["consumer"], name, args)
                envelope = json.loads(raw)
                result = envelope.get("result", {})
                code = result.get("content", [{}])[0].get("text") if result.get("isError") else None
                return f"{status}:{code}", (time.perf_counter_ns()-start)/1e6
            def expired_probe(generation, action):
                server.stdin.write(b"H")
                server.stdin.flush()
                with ThreadPoolExecutor(1) as pool:
                    result = pool.submit(action)
                    try:
                        wait_marker("E_DISCOVERY_HELD_" + str(generation))
                        time.sleep(2.2)
                    finally:
                        server.stdin.write(b"U")
                        server.stdin.flush()
                    wait_marker("E_DISCOVERY_RELEASED_" + str(generation))
                    return result.result(timeout=10)
            timed = [("REST","search",*expired_probe(1,timed_rest)),
                     ("MCP","semantic_concepts",*expired_probe(2,
                        lambda: timed_mcp("semantic_concepts",{"mode":"LABEL","value":"asset"})))]
            for transport, name, code, elapsed in timed:
                print("E_WIRE",json.dumps({"transport":transport,"request":name,"outcome":code,
                      "milliseconds":round(elapsed,3),"qualification":"PASS" if elapsed <= 2000 else "WARNING"
                      if elapsed <= 4000 else "FAIL"}),flush=True)
                expected = "503:DISCOVERY_TIMEOUT" if transport == "REST" else "200:DISCOVERY_TIMEOUT"
                assert code == expected and elapsed <= 4000, (transport,name,code,elapsed)
            server.stdin.write(b"R")
            server.stdin.flush()
            wait_marker("E_STORE_RETIRED")
            for transport, name, outcome in (("REST","search",timed_rest()),
                    ("MCP","semantic_describe",timed_mcp("semantic_describe",{"kind":"BINDING","iri":ids["binding1"]}))):
                code, elapsed = outcome
                print("E_WIRE",json.dumps({"transport":transport,"request":name,"outcome":code,
                      "milliseconds":round(elapsed,3),"qualification":"PASS" if elapsed <= 2000 else "WARNING"
                      if elapsed <= 4000 else "FAIL"}),flush=True)
                expected = "503:PERSISTENCE_FAILURE" if transport == "REST" else "200:DISCOVERY_UNAVAILABLE"
                assert code == expected and elapsed <= 4000, (transport,name,code,elapsed)
            print("E_FAILURE_WIRE", sector, "deadline and retirement", flush=True)
            return
        compare("before-lease",None,False)
        compare("scope-exclusion",None,True,"restricted")
        if cold_restore:
            source_history=request("reviewer","GET",management+positive,200)
            assert len(source_history["importIntent"])==64 and source_history["approval"]
            source_receipt=receipt
            stop_server(server)
            server=None
            original_private=private_probe(directory)
            verify_private(original_private,original_private)
            restored,_=fresh_restore(directory,"published-restored")
            verify_private(private_probe(restored),original_private)
            server=start_server(restored)
            assert compare("restored-published","NO_ACTIVE_INSTANCE") == published["snapshot"]
            assert request("reviewer","GET",management+positive,200) == source_history
            assert request("owner","GET","/api/v1/registrations/"+positive,200) == source_receipt
            request("owner","POST","/api/v1/discovery/search",403,
                    body={"composition":seed["composition"],"capability":ids["cap"],"includeUnavailable":True})
            denied,_,_=client.protocol(context,parity.resource,"tools/call",None,"semantic_search",
                                       {"composition":seed["composition"],"capability":ids["cap"]})
            assert denied == 401,denied
            print("MCP_RESTORED_ACTIVE",sector,str(restored),published["snapshot"],flush=True)
        instance = qualify_lease()
        withdrawal = {"Withdrawal-Base":published["snapshot"],"Withdrawal-Reason":"packaged proof",
                      "Withdrawal-Members":",".join(ids[k] for k in ("offer1","binding1","keyField","valueField"))}
        removed = request("reviewer","POST",management+positive+"/withdraw",200,withdrawal)
        recovered = request("owner","GET","/api/v1/registrations/"+positive,200)
        assert recovered == receipt
        history = request("reviewer","GET",management+positive,200)
        if cold_restore:
            assert history["importIntent"] == source_history["importIntent"]
        assert history["source"]["draft"] == seed["sourceRevision"]
        assert history["source"]["content"] == seed["contentFingerprint"]
        assert history["importEvidence"]["converter"] == ("mcp-scalar-tool-1" if source_type == "mcp" else "openapi-scalar-get-1")
        assert history["importEvidence"]["identities"] == ids
        semantic_rows=history["importEvidence"]["rows"]
        assert len(semantic_rows)==3
        for row,position in zip(semantic_rows,oracle["positions"][:3]):
            assert {key:row.get(key) for key in ("member","enclosing","correspondence","reference")} == {
                key:position[key] for key in ("member","enclosing","correspondence","reference")}
            assertion=row["assertion"]["entry"]
            assert assertion["meaning"]==position["meaning"] and assertion["concept"]==position["concept"]
            assert assertion["edition"]==position["edition"]
        description = history["description"]
        for position in oracle["positions"][:3]:
            assert position["concept"] in description and position["sourceDocumentDigest"] in description
        root = "https://karabakom.org/karabakom/ontology/"
        for predicate, target in (("implementsContractRevision", "contract1"),
                                  ("exposesOfferingRevision", "offer1")):
            assert f'<{ids["binding1"]}> <{root}interface/{predicate}> <{ids[target]}>' in description
        for member in ("binding", "contract", "offer"):
            assert f'<{ids[member+"1"]}> <{root}core/isVersionOf> <{ids[member]}>' in description
        if source_type == "mcp":
            supplement = history["importEvidence"].get("supplement")
            assert (supplement is not None) == (sector == "banking"), supplement
            if supplement is not None:
                assert supplement["source"] == oracle["source"] and supplement["tool"] == "lookupEntity"
                assert supplement["draft"] == seed["sourceRevision"] and supplement["content"] == seed["contentFingerprint"]
                assert supplement["composition"] == oracle["composition"]
                assert supplement["schemaJson"] == '{"type":"object","properties":{"entity":{"type":"string"}},"required":["entity"]}'
                assert supplement["fingerprint"] == hashlib.sha256(json.dumps([
                    supplement[key] for key in ("id","source","draft","content","composition","tool","schemaJson")],
                    separators=(",",":")).encode()).hexdigest()
                assert [supplement[key] for key in ("issuer","client","subject")] == history["assertingActor"]
        assert any(item["state"] == "PUBLISHED" for item in history["decisions"]), history["state"]
        assert any(item["state"] == "WITHDRAWN" for item in history["decisions"]), history["state"]
        assert compare("withdrawn",None) == removed["snapshot"]
        compare("withdrawn-lease",None,False)
        if cold_restore:
            stop_server(server)
            server=None
            withdrawn_restore,_=fresh_restore(restored,"withdrawn-restored")
            verify_private(private_probe(withdrawn_restore),original_private)
            server=start_server(withdrawn_restore)
            assert compare("restored-withdrawn",None) == removed["snapshot"]
            assert request("reviewer","GET",management+positive,200) == history
            print("MCP_RESTORED_WITHDRAWN",sector,str(withdrawn_restore),removed["snapshot"],flush=True)
        request("owner","POST",runtime,422,body={**instance,"instanceId":"withdrawn"})
        replay = request("reviewer","POST",management+positive+"/publish",200,plan)
        assert replay == published
        assert compare("historical-replay",None) == removed["snapshot"]
        print("PASS",sector,"governed imported REST/MCP parity",flush=True)
    finally:
        if server is not None:
            stop_server(server)
        if mock.poll() is None:
            mock.terminate()
            mock.wait(timeout=10)
        for log in server_logs:
            log.close()
            if gate_c:
                data = Path(log.name).read_text(encoding="utf-8", errors="replace")
                assert marker not in data and "metadata-only-fixture" not in data
                assert all(token not in data for token in tokens.values())


if __name__ == "__main__":
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("sectors",nargs="*",default=["banking","insurance","manufacturing"])
    parser.add_argument("--source-type",choices=["mcp","openapi","a2a"],default="mcp")
    parser.add_argument("--cold-restore",action="store_true",help="fresh-store published and withdrawn MCP recovery")
    parser.add_argument("--gate-c-isolation",action="store_true",help="probe private original evidence on REST/MCP wires and logs")
    parser.add_argument("--contention",action="store_true",help="measure representative REST/MCP contention")
    parser.add_argument("--sdk-probe",action="store_true",help="exercise the official MCP SDK at publication")
    args=parser.parse_args()
    for sector in args.sectors:
        with tempfile.TemporaryDirectory(prefix="karabakom-import-parity-") as work:
            exercise(Path(work),sector,args.source_type,args.cold_restore,args.gate_c_isolation,args.contention,args.sdk_probe)
