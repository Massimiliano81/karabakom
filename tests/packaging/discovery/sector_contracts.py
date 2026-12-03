# SPDX-License-Identifier: Apache-2.0
"""Check live sector contracts and class variance on a fresh restore of a published fixture."""
import argparse
import hashlib
import json
import os
from pathlib import Path
import secrets
import socket
import subprocess
import tempfile
import time

from qualify import HERE, JAVA, ROOT, classpaths, exchange, tls


def qualify(installation, archive, sector, work):
    cp, _ = classpaths()
    config = (installation / "karabakom.yaml").read_text()
    # Only the disposable restore trusts the one-use qualification issuer.
    config = config.replace("https://identity.example.org/machines", "https://issuer.example")
    config = config.replace("audience: karabakom", "audience: discovery")
    (work / "karabakom.yaml").write_text(config)
    lock = (installation / "karabakom.lock.json").read_bytes()
    (work / "karabakom.lock.json").write_bytes(lock)
    digest = hashlib.sha256(archive.read_bytes()).hexdigest()
    transfer = [JAVA, "-cp", cp, ROOT / "tools/storage/org/karabakom/tools/StoreTransfer.java"]
    for action in ("restore", "verify"):
        subprocess.run([*transfer, action, work / "db", archive, digest], check=True)

    consumer, provider = subprocess.check_output([JAVA, "-cp", cp, HERE / "ProofCredentials.java",
                                     work / "public-keys.json", sector + "-catalog",
                                     "discovery:read", sector + "-client", "runtime:register"], text=True).splitlines()
    password = work / "password"
    password.write_text(secrets.token_hex(20))
    store, ca, _ = tls(work, "listener", password)
    with socket.socket() as sock:
        sock.bind(("127.0.0.1", 0))
        port = sock.getsockname()[1]
    server = subprocess.Popen([JAVA, "-cp", cp, HERE / "MappingRaceServer.java", work,
                               str(port), "https"], stdin=subprocess.PIPE, env=dict(
        os.environ, KARABAKOM_TLS_KEYSTORE=str(store), KARABAKOM_TLS_PASSWORD_FILE=str(password)))
    try:
        deadline = time.monotonic() + 60
        while time.monotonic() < deadline and server.poll() is None:
            try:
                with socket.create_connection(("127.0.0.1", port), timeout=1):
                    break
            except OSError:
                time.sleep(0.1)
        else:
            raise RuntimeError("Discovery listener did not start")

        origin = f"https://127.0.0.1:{port}"
        prefix = f"urn:fixture:{sector}:intake:{sector}:"
        composition = json.loads(lock)["compositionIdentity"]
        contracts = ({"policy": "policyNumber", "coverage": "coverageCode", "claimStatus": "claimNumber",
                      "undertaking": "registerIdentifier"} if sector == "insurance" else
                     {"machine": "plantMachineKey", "batch": "lotNumber"})
        instance = {"instanceId": "acceptance", "composition": composition, "asset": prefix + "service1",
                    "offerings": [prefix + name + "Offer1" for name in contracts],
                    "bindings": [prefix + name + "Binding1" for name in contracts]}
        status, response = exchange(origin, "/api/v1/runtime/instances", str(ca), provider,
                                    json.dumps(instance).encode())
        assert status == 200, (status, response)

        def search(name, meaning, expected, term=None, supply_meaning=True):
            field = {"identifierScheme": prefix + contracts[name]}
            if name == "batch" and supply_meaning:
                field["meaning"] = prefix + "identifierReference"
            query = {"composition": composition, "capability": prefix + name, "inputs": [field],
                     "outputs": [{"meaning": prefix + meaning}]}
            if term:
                query["requiredOutputClass"] = "https://saref.etsi.org/saref4inma/" + term
            if term == "ItemBatch":
                original = json.loads(Path(__file__).with_name("cross-domain-item-batch.json").read_text())
                if composition == original["composition"]:
                    assert query == original
                    query = original
            status, body = exchange(origin, "/api/v1/discovery/search", str(ca), consumer,
                                    json.dumps(query).encode())
            assert status == 200, (status, body)
            rows = json.loads(body)["compatible"]
            assert len(rows) == expected, (query, body)
            if rows:
                assert rows[0]["availability"] == "ACTIVE" and rows[0]["binding"] == prefix + name + "Binding1"
            print("DOMAIN_CONTRACT", sector, name, meaning, term, supply_meaning, len(rows), digest, flush=True)

        for name in contracts:
            search(name, name + "Reference", 1)
        if sector == "manufacturing":
            search("batch", "batchReference", 0, supply_meaning=False)
            search("batch", "cargoReference", 0)
            for term, expected in [("ItemBatch", 1), ("Batch", 1), ("Item", 0), ("belongsToItemBatch", 0)]:
                search("batch", "batchReference", expected, term)
    finally:
        server.stdin.close()
        if server.wait(timeout=60):
            raise RuntimeError("Discovery listener exited abnormally")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("installation", type=Path, help="published registry configuration and lock")
    parser.add_argument("archive", type=Path, help="verified registry N-Quads export from the packaged fixture")
    parser.add_argument("sector", choices=["manufacturing", "insurance"])
    args = parser.parse_args()
    with tempfile.TemporaryDirectory() as directory:
        qualify(args.installation, args.archive, args.sector, Path(directory))
