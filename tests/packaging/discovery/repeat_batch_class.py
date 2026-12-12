# SPDX-License-Identifier: Apache-2.0
"""Exercise the published manufacturing ItemBatch request through both packaged listeners.

The two fixture directories contain registry-<profile>/karabakom.yaml, its lock,
and <profile>-registry.nq from the sector packaging qualification. Only new
temporary stores are restored or opened. Each JVM receives its own synthetic issuer
and the original resource-level client permissions. The ledger contains request
outcomes and artifact hashes. Only disposable fixture directories contain TLS material.
"""
import argparse
from concurrent.futures import ThreadPoolExecutor
from contextlib import contextmanager
from datetime import datetime, timezone
import hashlib
import importlib.util
import json
import os
from pathlib import Path
import queue
import secrets
import ssl
import subprocess
import sys
import tempfile
import threading
import time

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parent))
from reactor_artifacts import sector_modules
PREFIX = "urn:fixture:manufacturing:intake:manufacturing:"
# Digest of the sorted JSON candidate categories, in their original array order,
# from the passing manufacturing-only, pre-correction run of the identical query.
ORACLE = "d638bf986beae74e744ee6f04edf17d08c4ffd8061424e8605567d3b23816f18"
SAFE_ERRORS = {"DISCOVERY_TIMEOUT", "DISCOVERY_UNAVAILABLE", "RATE_LIMITED", "PERSISTENCE_FAILURE"}
ARCHIVES = {
    "cross-domain": "60f6ddf457324d0be28f7735a40df300d3212c6759b1b8816d728ce120ccdb21",
    "manufacturing": "206c955cc3fb9dfb60d6915bdba064cb5c0206808e14bed1cf7beeb51caab035",
}


def digest(data):
    return hashlib.sha256(data).hexdigest()


class Ledger:
    def __init__(self, path):
        self.path = path
        self.lock = threading.Lock()
        path.touch(exist_ok=False)

    def write(self, **fields):
        with self.lock, self.path.open("a", encoding="utf-8") as stream:
            print(json.dumps({"utc": datetime.now(timezone.utc).isoformat(), **fields}), file=stream)


@contextmanager
def server(command, env):
    with subprocess.Popen(command, env=env, stdin=subprocess.PIPE, stdout=subprocess.PIPE,
                          stderr=subprocess.DEVNULL) as process:
        try:
            ready = queue.Queue()
            threading.Thread(target=lambda: ready.put(process.stdout.readline()), daemon=True).start()
            assert ready.get(timeout=90).strip() == b"READY"
            yield process.pid
        finally:
            process.stdin.close()
            try:
                process.wait(timeout=45)
            except subprocess.TimeoutExpired:
                process.kill()
                process.wait()
                raise
            assert process.returncode == 0


def check_response(doc, query, profile):
    stamp = datetime.fromisoformat(doc.pop("evaluatedAt").replace("Z", "+00:00"))
    assert stamp.utcoffset() is not None and abs((datetime.now(timezone.utc) - stamp).total_seconds()) < 60
    snapshots = {"manufacturing": "bbd7321f-4022-4862-8344-e7e92102e732",
                 "cross-domain": "58350b79-076d-47eb-9a34-6818ed1fc39e"}
    assert doc["composition"] == query["composition"] and doc["snapshot"] == snapshots[profile]
    row, = doc["compatible"]
    assert row["offering"] == PREFIX + "batchOffer1" and row["contract"] == PREFIX + "batchContract1"
    assert row["binding"] == PREFIX + "batchBinding1" and row["availability"] == "ACTIVE"
    assert row["ontology"]["relation"] == "EQUIVALENT" and row["ontology"]["required"] == query["requiredOutputClass"]
    categories = {key: doc[key] for key in ("compatible", "conditional", "rejected", "truncated")}
    assert digest(json.dumps(categories, sort_keys=True).encode()) == ORACLE
    return stamp


# Ordered category digests from the Step 23.6.2.1 authoritative five-second run.
HISTORICAL_CATEGORIES = (
    "cfcad89d988ecced87b6aa44418cd25a600df17e52bc84a6aac469defe6d906f",
    "031d194c84e53f90b56b2bb0c07a629f824aebd283e5f4262c15a31f83e112d1",
    "16ce8be07d235136de2930a53af2cf9a5584e5db3689c77bb7d6fc45f5d734bc",
    "80ed9aa8489cfc59646f9cb1c5c047094017adb8b398be64053baa46c30695f6",
    "d638bf986beae74e744ee6f04edf17d08c4ffd8061424e8605567d3b23816f18",
    "8cb60d9ccf3dffc90c2a6e9f29d5c2dbb90ca7cde8ca9ac3527664a86b5c856d",
    "7dfe7b2a85c9c7152d4b7748176c278c6752ed1a90de4ad9f8993c3f3038ae07",
    "7dfe7b2a85c9c7152d4b7748176c278c6752ed1a90de4ad9f8993c3f3038ae07",
)


def historical_requests(original):
    batch = {key: value for key, value in original.items() if key != "requiredOutputClass"}
    machine = dict(batch, capability=PREFIX + "machine", inputs=[{"identifierScheme": PREFIX + "plantMachineKey"}],
                   outputs=[{"meaning": PREFIX + "machineReference"}])
    queries = [machine, batch, dict(batch, inputs=[{"identifierScheme": PREFIX + "lotNumber"}]),
               dict(batch, outputs=[{"meaning": PREFIX + "cargoReference"}])]
    for term in ("ItemBatch", "Batch", "Item", "belongsToItemBatch"):
        queries.append(dict(original, requiredOutputClass="https://saref.etsi.org/saref4inma/" + term))
    return list(zip(queries, HISTORICAL_CATEGORIES, strict=True))


def exercise(api, context, rest, resource, tokens, query, start, profile, ledger, concurrent_only, workflow=False, inferred=False):
    consumer, mcp_token, provider, *restricted = tokens
    origin = f"https://127.0.0.1:{rest}/api/v1/"
    provider_headers = {"Content-Type": "application/json", "Authorization": "Bearer " + provider}
    instance = {"instanceId": "acceptance", "composition": query["composition"], "asset": PREFIX + "service1",
                "offerings": [PREFIX + name + "Offer1" for name in ("machine", "batch")],
                "bindings": [PREFIX + name + "Binding1" for name in ("machine", "batch")]}
    status, _, raw = api.request(context, origin + "runtime/instances", "POST", provider_headers, json.dumps(instance))
    assert status == 200
    generation = json.loads(raw)["generation"]

    def advance_window():
        # Ten discovery admissions per minute are shared by both listeners.
        time.sleep(61)
        status, _, _ = api.request(context, origin + "runtime/instances/acceptance/heartbeat", "PUT",
                                   {**provider_headers, "Runtime-Lease": generation})
        assert status == 200

    def call(transport, ordinal, phase, isolated=False, overload=False):
        begin = time.monotonic()
        entry = {"start": start, "phase": phase, "ordinal": ordinal, "transport": transport}
        try:
            if transport == "rest":
                headers = {"Content-Type": "application/json", "Authorization": "Bearer " + consumer}
                status, _, raw = api.request(context, origin + "discovery/search", "POST", headers, json.dumps(query))
                entry["status"] = status
                doc = json.loads(raw)
                if overload:
                    entry["expected_rejection"] = status == 429 and doc.get("code") == "RATE_LIMITED"
                    assert entry["expected_rejection"]
                    return True, None
                if status != 200:
                    code = doc.get("code")
                    entry["error"] = code if code in SAFE_ERRORS else "REST_ERROR"
                    raise AssertionError
            else:
                status, _, raw = api.protocol(context, resource, "tools/call", restricted[1] if isolated else mcp_token, "semantic_search", query)
                entry["status"] = status
                assert status == 200
                rpc = json.loads(raw)["result"]
                if rpc.get("isError"):
                    code = rpc["content"][0]["text"]
                    entry["error"] = code if code in SAFE_ERRORS else "MCP_ERROR"
                    raise AssertionError
                doc = rpc["structuredContent"]
                assert len(rpc["content"]) == 1 and json.loads(rpc["content"][0]["text"]) == doc
            if workflow or inferred:
                stamp = datetime.fromisoformat(doc.pop("evaluatedAt").replace("Z", "+00:00"))
                assert doc["composition"] == query["composition"]
                assert doc["snapshot"] == "58350b79-076d-47eb-9a34-6818ed1fc39e"
                categories = {key: doc[key] for key in ("compatible", "conditional", "rejected", "truncated")}
                entry["categories"] = digest(json.dumps(categories, sort_keys=True).encode())
                assert entry["categories"] == (HISTORICAL_CATEGORIES[6] if isolated else expected)
            else:
                stamp = check_response(doc, query, profile)
            entry["digest"] = digest(json.dumps(doc, sort_keys=True).encode())
            return doc, stamp
        except Exception as exc:
            entry.setdefault("error", type(exc).__name__)
            return None, None
        finally:
            ledger.write(**entry, ms=round(1000 * (time.monotonic() - begin), 2))

    if workflow:
        # Keep the original sector sequence and check its five-second control on each transport.
        steps = historical_requests(query)
        ok = True
        for transport in ("rest", "mcp"):
            if transport == "mcp":
                advance_window()
            for ordinal, (query, expected) in enumerate(steps):
                doc, _ = call(transport, ordinal, "historical")
                ok = ok and doc is not None
        return ok

    results = []
    if inferred:
        query["requiredOutputClass"] = "https://saref.etsi.org/saref4inma/Item"
        expected = HISTORICAL_CATEGORIES[6]
    if concurrent_only:
        for i in range(5):
            if inferred and i == 4:
                query["requiredOutputClass"] = "https://saref.etsi.org/saref4inma/Batch"
                expected = HISTORICAL_CATEGORIES[5]
            rendezvous = threading.Barrier(2)
            def simultaneous(transport, ordinal):
                rendezvous.wait(timeout=8)
                return call(transport, ordinal, "concurrent", isolated=inferred and i == 4 and transport == "mcp")
            with ThreadPoolExecutor(2) as pool:
                pair = [pool.submit(simultaneous, transport, 2 * i + j)
                        for j, transport in enumerate(("rest", "mcp"))]
                results.extend(future.result() for future in pair)
        if inferred:
            admitted = all(doc is not None for doc, _ in results)
            isolated = admitted and results[-2][0] != results[-1][0]
            overload, _ = call("rest", 10, "rate", overload=True)
            ledger.write(start=start, isolated=bool(isolated), expected_rejection=bool(overload))
            return isolated and overload
        same = all(doc is not None and doc == results[0][0] for doc, _ in results)
        ledger.write(start=start, same=same)
        return same
    count = 20 if profile == "cross-domain" else 2
    for ordinal in range(count):
        if ordinal == 10:
            advance_window()
        results.append(call(("rest", "mcp")[ordinal % 2], ordinal, "sequential"))
    same = all(doc is not None and doc == results[0][0] for doc, _ in results)
    chronology = all(results[i][1] and results[i+1][1] and results[i][1] <= results[i+1][1]
                     for i in range(0, count, 2))
    ledger.write(start=start, same=same, chronology=bool(chronology))
    return same and chronology


def run(options, ledger):
    # Reuse the packaged client's pinned headers, envelope, timeout and TLS helper.
    path = options.root / "tests/packaging/verify-mcp.py"
    spec = importlib.util.spec_from_file_location("verify_mcp", path)
    api = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(api)
    from qualify import tls

    root = options.root
    target = root / "libraries/karabakom-server/target"
    jars = [next(target.glob("karabakom-server-*.jar")), *sorted((target / "lib").glob("*.jar"))]
    sectors = [next(module.glob("target/*.jar")) for module in sector_modules(root)]
    cp = os.pathsep.join(map(str, [*jars, *sectors]))
    ledger.write(jars={jar.name: digest(jar.read_bytes()) for jar in [*jars, *sectors]})
    transfer = [api.JAVA, "-cp", cp, root / "tools/storage/org/karabakom/tools/StoreTransfer.java"]
    success = True
    starts = [("cross-domain", 1), ("cross-domain", 1), ("cross-domain", 2),
              ("manufacturing", 0), ("cross-domain", 3), ("cross-domain", 4)]
    if options.concurrent_only or options.inferred_contention:
        starts = [("cross-domain", 1)]
    if options.historical:
        starts = [("cross-domain", 1), ("cross-domain", 1)]
    with tempfile.TemporaryDirectory() as work:
        for start, (profile, slot) in enumerate(starts, 1):
            folder = Path(work) / str(slot)
            reopening = folder.exists()
            folder.mkdir(exist_ok=True)
            fixture = options.cross_fixture if profile == "cross-domain" else options.manufacturing_fixture
            archive = fixture / (profile + "-registry.nq")
            assert digest(archive.read_bytes()) == ARCHIVES[profile]
            store = [folder / "db", archive, ARCHIVES[profile]]
            actions = ["verify"] if reopening else ["restore", "verify"]
            for action in actions:
                subprocess.run([*transfer, action, *store], check=True, timeout=120)
            install = fixture / ("registry-" + profile)
            config = (install / "karabakom.yaml").read_text()
            config = config.replace("https://identity.example.org/machines", "https://issuer.example")
            config = config.replace("audience: karabakom", "audience: discovery")
            if options.concurrent_only or options.inferred_contention:
                old = "  discovery: {version: 1, enabled: true}"
                assert config.count(old) == 1
                config = config.replace(old, "  discovery: {version: 1, enabled: true, concurrency: 2}")
            rest, mcp = api.port(), api.port()
            resource = f"https://127.0.0.1:{mcp}/catalog/mcp"
            config += f'  mcp: {{version: 1, enabled: true, port: {mcp}, endpoint: /catalog/mcp, resource-uri: "{resource}"}}\n'
            (folder / "karabakom.yaml").write_text(config)
            lock = (install / "karabakom.lock.json").read_bytes()
            (folder / "karabakom.lock.json").write_bytes(lock)
            query = json.loads((HERE / "cross-domain-item-batch.json").read_bytes())
            if profile == "manufacturing":
                query["composition"] = "43a4dac595a4dbe39252c97c5b174f4cb1e773b319634f02e17ca436e7650c8a"
            assert query["composition"] == json.loads(lock)["compositionIdentity"]
            password = folder / "password"
            if not reopening:
                password.write_text(secrets.token_hex(24))
                tls(folder, "listener", password)
            context = ssl.create_default_context(cafile=str(folder / "listener.pem"))
            tokens = subprocess.check_output([
                api.JAVA, "-Dqualification.mcpResource=" + resource, "-cp", cp,
                HERE / "ProofCredentials.java", folder / "public-keys.json", "manufacturing-catalog",
                "discovery:read", "manufacturing-client", "runtime:register runtime:heartbeat",
                *(["insurance-catalog", "discovery:read"] if options.inferred_contention else [])
            ], text=True).splitlines()
            env = dict(api.PROCESS_ENV, KARABAKOM_TLS_KEYSTORE=str(folder / "listener.p12"),
                       KARABAKOM_TLS_PASSWORD_FILE=str(password), KARABAKOM_TLS_BIND="127.0.0.1")
            command = [api.JAVA, "-cp", cp, HERE.parent / "McpFoundationCheck.java", folder, str(rest), "https"]
            with server(command, env) as pid:
                ledger.write(start=start, pid=pid, profile=profile, reopening=reopening)
                if not exercise(api, context, rest, resource, tokens, query, start, profile, ledger, options.concurrent_only or options.inferred_contention,
                                options.historical, options.inferred_contention):
                    success = False
            subprocess.run([*transfer, "verify", *store], check=True, timeout=120)
            ledger.write(start=start, integrity=True)
    return success


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--root", required=True, type=Path, help="built reactor with packaged JARs")
    parser.add_argument("--cross-fixture", required=True, type=Path)
    parser.add_argument("--manufacturing-fixture", required=True, type=Path)
    parser.add_argument("--ledger", required=True, type=Path, help="new sanitized JSONL file")
    modes = parser.add_mutually_exclusive_group()
    modes.add_argument("--historical", action="store_true", help="replay all eight sector requests on each adapter before and after reopen")
    modes.add_argument("--inferred-contention", action="store_true", help="five concurrent REST/MCP Item pairs")
    modes.add_argument("--concurrent-only", action="store_true",
                        help="five simultaneous REST/MCP pairs on a fresh two-slot cross-domain installation")
    parser.add_argument("--worker", action="store_true", help=argparse.SUPPRESS)
    options = parser.parse_args()
    if options.worker:
        ledger = Ledger(options.ledger)
        try:
            return 0 if run(options, ledger) else 1
        except Exception as exc:
            ledger.write(fatal=type(exc).__name__)
            return 1
    allowed = ("JAVA_HOME", "PATH", "SystemRoot", "WINDIR", "TEMP", "TMP", "USERPROFILE", "LOCALAPPDATA", "HOME")
    env = {key: os.environ[key] for key in allowed if key in os.environ}
    env.update(PYTHONUTF8="1", PYTHONDONTWRITEBYTECODE="1")
    return subprocess.run([sys.executable, "-B", __file__, *sys.argv[1:], "--worker"], env=env,
                          stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL).returncode


if __name__ == "__main__":
    sys.exit(main())
