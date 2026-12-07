# SPDX-License-Identifier: Apache-2.0
"""Qualify four publication origins in one packaged Banking installation."""
import hashlib
import json
import os
from pathlib import Path
import shutil
import socket
import ssl
import subprocess
import tempfile
import time
import uuid

import import_publication_parity as imported
from mcp_parity import Parity, client
from scoped_agentic_interop import run_sdk

ROOT = imported.qualify.ROOT
HERE = Path(__file__).resolve().parent
JAVA = imported.qualify.JAVA


def write_fixture(work, source_type):
    fixture = work / source_type / "banking"
    shutil.copytree(ROOT / "tests/governed-import-publication/banking", fixture)
    oracle_path = fixture / "oracle.json"
    oracle = json.loads(oracle_path.read_text(encoding="utf-8"))
    if source_type != "openapi":
        old = "urn:fixture:import:banking:"
        new = old + source_type + ":"
        oracle = json.loads(json.dumps(oracle).replace(old, new))
        oracle["source"] = str(uuid.uuid5(uuid.NAMESPACE_URL, "karabakom:24.12:" + source_type))
        oracle_path.write_text(json.dumps(oracle), encoding="utf-8")
    return fixture, oracle


def request(context, url, token, method="POST", body=None, headers=None):
    head = {"Authorization": "Bearer " + token, **(headers or {})}
    if body is not None:
        head["Content-Type"] = "application/json"
    status, _, raw = client.request(context, url, method, head,
                                    None if body is None else json.dumps(body))
    assert status == 200, (method, url.split("/api/", 1)[-1], status, raw[:200])
    return json.loads(raw)


def start_server(installation, work, rest_port, tls_store, password, classpath):
    with (work / "listener.log").open("a") as log:
        process = subprocess.Popen([JAVA, "-Xmx3g", "-cp", classpath,
                                    ROOT / "tests/packaging/McpFoundationCheck.java",
                                    installation, str(rest_port), "https"],
                                   stdin=subprocess.PIPE, stdout=log,
                                   stderr=subprocess.STDOUT,
                                   env={**os.environ, "KARABAKOM_TLS_KEYSTORE": str(tls_store),
                                        "KARABAKOM_TLS_PASSWORD_FILE": str(password)})
    for _ in range(600):
        if process.poll() is not None:
            raise RuntimeError("Packaged listener stopped: " +
                               (work / "listener.log").read_text(errors="replace")[-1200:])
        try:
            with socket.create_connection(("127.0.0.1", rest_port), timeout=.5):
                return process
        except OSError:
            time.sleep(.1)
    raise TimeoutError("Packaged listener startup")


def stop_server(process):
    process.stdin.close()
    assert process.wait(timeout=60) == 0


def main(work):
    parity = Parity()
    rest_port = client.port()
    resource = parity.resource
    installation = work / "installation"
    password = work / "tls-password"
    password.write_text(uuid.uuid4().hex)
    tls_store, certificate, _ = imported.qualify.tls(work, "listener", password)
    context = ssl.create_default_context(cafile=str(certificate))
    classpath = parity.launcher(False)[1] + os.pathsep + os.pathsep.join(
        str(imported.qualify.artifact(module)) for module in
        (ROOT / "ontology").glob("karabakom-ontology-*"))

    # The existing Java fixture installs the Banking composition and native published bindings.
    subprocess.run([JAVA, "-Xmx3g", "-cp", classpath,
                    ROOT / "tests/packaging/DiscoveryCatalogCheck.java",
                    installation, ROOT / "config/banking.yaml"], check=True, timeout=180)
    cp = imported.seed_classpath()
    native_packet = work / "native.nq"
    native_scope = subprocess.check_output([JAVA, "-cp", cp, HERE / "ProofDescription.java",
                                            "first", native_packet], text=True).splitlines()
    native_packet.write_text(native_packet.read_text(encoding="utf-8")
                             .replace("PUBLISHED_ORIGIN", "https://provider.example/native/")
                             .replace("PUBLISHED_ROUTE", "/read")
                             .replace("INPUT_SELECTOR", "loanId")
                             .replace("OUTPUT_SELECTOR", "principal"), encoding="utf-8")
    native_owned = sorted(iri for iri in native_scope if iri.startswith("urn:demo:first:"))
    fixtures = {kind: write_fixture(work, kind) for kind in ("openapi", "mcp", "a2a")}
    config_path = installation / "karabakom.yaml"
    config = config_path.read_text(encoding="utf-8")
    catalog_line = next(line for line in config.splitlines() if line.startswith("        catalog: "))
    native_grants = json.loads(catalog_line.split("resources: ", 1)[1].removesuffix("}"))
    imported_grants = sorted({value for _, oracle in fixtures.values()
                              for value in oracle["assignments"].values()} |
                             {"urn:fixture:import:banking:" + key for key in
                              ("key2", "key2Field", "key2Ref", "value2", "value2Field", "value2Ref")})
    grants = sorted(set(native_grants) | set(imported_grants) | set(native_scope))
    owner_scope = "integration:read integration:write registration:submit registration:read concepts:read"
    reviewer_scope = "registry:read registry:validate registry:approve registry:publish registry:reject registry:declaration"
    consumer_scope = "discovery:read concepts:read describe:read"
    provider = {"principal": "owner", "enabled": True,
                "permissions": [permission for permission in owner_scope.split() if permission != "concepts:read"],
                "allowed-resource-namespaces": ["urn:fixture:import:banking:"]}
    reviewer = {"permissions": reviewer_scope.split(), "resources": sorted(set(imported_grants) | set(native_scope))}
    consumer = {"enabled": True, "permissions": consumer_scope.split(),
                "resources": grants, "allow-unavailable": True}
    config = config.replace("audience: search", "audience: discovery")
    config = config.replace("deadline-millis: 5000", "deadline-millis: 2000")
    config = config.replace("      consumers:\n", "        first: " + json.dumps({
                                "principal": "first", "enabled": True,
                                "permissions": ["registration:submit"],
                                "allowed-resource-namespaces": ["urn:demo:first:"]}) +
                            "\n        owner: " + json.dumps(provider) + "\n" +
                            "      operators:\n        reviewer: " + json.dumps(reviewer) +
                            "\n      consumers:\n        owner: " + json.dumps({
                                "enabled": True, "permissions": ["concepts:read"],
                                "resources": imported_grants}) +
                            "\n        agentic: " + json.dumps(consumer) + "\n")

    sources = []
    configurations = {}
    import_sources = {}
    for kind, (_, oracle) in fixtures.items():
        source_id = oracle["source"]
        version = "1.0.1" if kind == "a2a" else "2026-07-28" if kind == "mcp" else "3.2.0"
        source = {"id": source_id, "configuration": "parity",
                  "format": {"sourceType": kind, "mediaType": "application/json", "version": version},
                  "adapter": {"id": kind, "version": "1"}}
        configurations[source_id] = hashlib.sha256(json.dumps(source, separators=(",", ":")).encode()).hexdigest()
        sources.append({"id": source_id, "configuration": "parity", "type": kind,
                        "mediaType": "application/json", "formatVersion": version,
                        "destination": "https://provider.example/catalog", "peers": ["10.13.4.5"]})
        import_sources.update({oracle["assignments"][key]: source_id
                               for key in ("binding", "binding1", "offer", "offer1")})
    profile = json.dumps({"version": "1", "sources": sources}, separators=(",", ":")).encode()
    (installation / "integration-sources.json").write_bytes(profile)
    config += "".join("      '" + iri + "': first\n" for iri in native_owned)
    config += "".join("      '" + iri + "': owner\n" for iri in imported_grants)
    config += "    import-sources: " + json.dumps(import_sources) + "\n"
    config += "    import-configurations: " + json.dumps(configurations) + "\n"
    config += "    integration-profile-sha256: '" + hashlib.sha256(profile).hexdigest() + "'\n"
    config += parity.configuration()
    config += "  runtime: {version: 1, enabled: true, lease-seconds: 600, heartbeat-seconds: 30}\n"
    config_path.write_text(config, encoding="utf-8")

    signed = subprocess.check_output([JAVA, "-Dqualification.mcpResource=" + resource, "-cp", cp,
                                      HERE / "ProofCredentials.java", installation / "keys.json",
                                      "first", "registration:submit", "owner", owner_scope, "reviewer", reviewer_scope,
                                      "agentic", consumer_scope], text=True).splitlines()
    native_token, owner_token, reviewer_token, rest_token, mcp_token = signed

    server = start_server(installation, work, rest_port, tls_store, password, classpath)
    try:
        composition = json.loads((installation / "karabakom.lock.json").read_text())["compositionIdentity"]
        status, _, raw = client.request(context, f"https://127.0.0.1:{rest_port}/api/v1/registrations",
                                        "POST", {"Authorization": "Bearer " + native_token,
                                                 "Registration-Version": "1", "Ontology-Composition": composition,
                                                 "Idempotency-Key": "common-native", "Content-Type": "application/n-quads"},
                                        native_packet.read_bytes())
        assert status == 202, (status, raw[:200])
        receipt = json.loads(raw)["registrationId"]
        base = f"https://127.0.0.1:{rest_port}/api/v1/registry/registrations/" + receipt
        plan = request(context, base + "/validate", reviewer_token)["plan"]
        request(context, base + "/approve", reviewer_token, headers={"Publication-Plan": plan})
        published = request(context, base + "/publish", reviewer_token,
                            headers={"Publication-Plan": plan})
        print("COMMON_PUBLISHED native-registration urn:demo:first:binding1",
              published["snapshot"], flush=True)
    finally:
        stop_server(server)

    for kind, (fixture, oracle) in fixtures.items():
        acquisition = []
        if kind in ("mcp", "a2a"):
            address = imported.private_address()
            secret = work / (kind + "-acquisition-password")
            secret.write_text(uuid.uuid4().hex)
            store, trust = imported.acquisition_tls(work / kind, address, secret)
            acquisition = [kind, address, store, trust, secret]
        seeded = subprocess.run([JAVA, "-cp", cp, HERE / "ImportPublicationSeed.java",
                                 installation, fixture, *map(str, acquisition), "--existing"],
                                input=owner_token + "\n", text=True, capture_output=True, timeout=180)
        if seeded.returncode:
            raise RuntimeError(kind + " seed failed: " + seeded.stderr[-1600:].replace(owner_token, "[token]"))
        result = json.loads(seeded.stdout.strip().splitlines()[-1])
        rejected, positive = result["registrations"]
        server = start_server(installation, work, rest_port, tls_store, password, classpath)
        try:
            base = f"https://127.0.0.1:{rest_port}/api/v1/registry/registrations/"
            request(context, base + rejected + "/reject", reviewer_token)
            plan = request(context, base + positive + "/validate", reviewer_token)["plan"]
            request(context, base + positive + "/approve", reviewer_token,
                    headers={"Publication-Plan": plan})
            published = request(context, base + positive + "/publish", reviewer_token,
                                headers={"Publication-Plan": plan})
            print("COMMON_PUBLISHED", kind, oracle["assignments"]["binding1"],
                  published["snapshot"], flush=True)
        finally:
            stop_server(server)

    final = start_server(installation, work, rest_port, tls_store, password, classpath)
    try:
        composition = json.loads((installation / "karabakom.lock.json").read_text())["compositionIdentity"]
        queries = [{"composition": composition, "capability": "urn:demo:first:principal",
                    "includeUnavailable": True}]
        queries.extend({"composition": composition, "capability": oracle["assignments"]["cap"],
                        "includeUnavailable": True} for _, oracle in fixtures.values())
        sdk = run_sdk(resource, certificate, mcp_token, client.CP, work,
                      [{"name": "semantic_search", "arguments": query} for query in queries])
        assert "2026-07-28" in sdk["versions"]
        snapshots = set()
        for label, query, result in zip(("native", "openapi", "mcp", "a2a"), queries, sdk["results"], strict=True):
            assert not result.get("isError"), (label, result)
            projection = result["structuredContent"]
            rest = request(context, f"https://127.0.0.1:{rest_port}/api/v1/discovery/search",
                           rest_token, body=query)
            assert {key: value for key, value in projection.items() if key != "evaluatedAt"} == {
                key: value for key, value in rest.items() if key != "evaluatedAt"}
            snapshots.add(projection["snapshot"])
            rows = [row for key in ("compatible", "conditional", "rejected") for row in projection[key]]
            assert len(rows) == 1 and rows[0]["availability"] == "NO_ACTIVE_INSTANCE", (label, rows)
            row = rows[0]
            assert row["provider"] and row["asset"] and row["technical"]["endpoint"], (label, row)
            if label == "native":
                assert (row["offering"], row["contract"], row["binding"]) == (
                    "urn:demo:first:offering1", "urn:demo:first:contract1", "urn:demo:first:binding1")
                technical = row["technical"]
                assert (technical["protocol"].endswith("/REST"), technical["endpoint"],
                        technical["method"], technical["routeTemplate"]) == (
                        True, "https://provider.example/native/", "GET", "/read")
            else:
                ids = fixtures[label][1]["assignments"]
                assert (row["offering"], row["contract"], row["binding"]) == (
                    ids["offer1"], ids["contract1"], ids["binding1"])
                technical = row["technical"]
                assert technical["operation"] == ids["read"]
                assert technical["protocol"].endswith("/" + label.upper().replace("OPENAPI", "REST"))
                if label == "openapi":
                    assert (technical["endpoint"], technical["method"], technical["routeTemplate"],
                            technical["outputMediaType"]) == (
                            "https://provider.example/banking/", "GET", "/lookup", "application/json")
                elif label == "mcp":
                    assert (technical["endpoint"], technical["operationIdentifier"]) == (
                        "https://provider.example/mcp", "lookupEntity")
                else:
                    assert (technical["endpoint"], technical["operationIdentifier"],
                            technical["advertisedSkill"], technical["advertisedAgent"],
                            technical["transport"], technical["declarationStatus"]) == (
                            "https://provider.example/a2a", "SendMessage", "lookupEntity", "Sector Agent",
                            "HTTPS JSON-RPC", "PUBLISHED_DECLARATION_UNVERIFIED")
                    assert json.loads(technical["securityMetadata"]) == {
                        "requirements": [{"schemes": {"bearer": {"list": []}}}],
                        "schemes": {"bearer": {"httpAuthSecurityScheme": {"scheme": "Bearer"}}}}
                assert technical["fields"], (label, technical)
            print("COMMON_SDK_REST", label, projection["snapshot"], len(rows), flush=True)
        assert len(snapshots) == 1, snapshots
        print("COMMON_INSTALLATION_PASS", composition, snapshots.pop(), flush=True)
    finally:
        stop_server(final)


if __name__ == "__main__":
    with tempfile.TemporaryDirectory(prefix="karabakom-common-interop-") as temporary:
        main(Path(temporary))
