# SPDX-License-Identifier: Apache-2.0
"""Exercise the showcase SDKs against a disposable HTTPS installation."""
import json
from pathlib import Path
import ssl
import sys

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "demo/manufacturing"))
sys.path.insert(0, str(ROOT / "libraries/karabakom-consumer-python/src"))
import providers
from karabakom_consumer import RestClient


def main():
    work = Path(sys.argv[1])
    origin = sys.argv[2]
    tokens = json.load(sys.stdin)
    pins = json.loads((work / "showcase-pins.json").read_text())
    ca = work / "showcase-ca.pem"
    ca.write_text(ssl.DER_cert_to_PEM_cert((work / "listener.cer").read_bytes()), encoding="ascii")
    if "studio" in tokens:
        from check_studio import verify
        verify(origin, ca, tokens["studio"], pins, active=False)
        with providers.online(origin, pins, tokens.__getitem__, str(ca)):
            verify(origin, ca, tokens["studio"], pins, active=True)
        return
    consumer = RestClient(origin, tokens["search"], ca_file=str(ca))

    def search(active):
        for provider, rows in pins["providers"].items():
            for row in rows:
                # One lifecycle witness plus eight live lookups fits the ten-request window.
                if not active and not row["capability"].endswith(":GetEquipmentDetails"):
                    continue
                result = consumer.search(dict(composition=pins["composition"],
                                              capability=row["capability"], includeUnavailable=False))
                matches = result["compatible"] + result["conditional"]
                if len(matches) != int(active):
                    raise AssertionError((provider, row["capability"], active, len(matches)))
                if active:
                    item, = matches
                    if (item["availability"] != "ACTIVE" or item["provider"] != provider
                            or any(row[k] != item[k] for k in row)):
                        raise AssertionError("Wrong published revision")
                print("SHOWCASE_SEARCH", row["capability"].split(":")[-1],len(matches),flush=True)

    search(False)
    with providers.online(origin, pins, tokens.__getitem__, str(ca)) as sessions:
        for client, session in sessions:
            lease = session.check()
            if client.heartbeat(lease).generation != lease.generation:
                raise AssertionError("Heartbeat changed generation")
        search(True)
    search(False)
    print("SHOWCASE_RUNTIME providers=4 capabilities=8 leases="+str(len(sessions))+" PASS")


if __name__ == "__main__":
    main()
