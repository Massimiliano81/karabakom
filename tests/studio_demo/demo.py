# SPDX-License-Identifier: Apache-2.0
"""Local Studio controls and isolated Manufacturing rehearsals."""
import argparse
import functools
import http.client
import re
import ssl
import datetime
import json
import os
from pathlib import Path
import subprocess
import sys
import tempfile
import urllib.request

ROOT = Path(__file__).resolve().parents[2]
PROFILE = os.getenv("KARABAKOM_DEMO_PROFILE", "")
if PROFILE not in ("", "showcase"):
    raise ValueError("Unknown KARABAKOM_DEMO_PROFILE")
SHOWCASE = PROFILE == "showcase"
if SHOWCASE and os.getenv("AR1012_WALKTHROUGH") == "1":
    raise ValueError("Choose either showcase or the historical walkthrough")
NAME = "karabakom-ar1010"
VOL = "karabakom-ar1010-installation"
BASE = "https://localhost:8443"
TEST = "RegistryTest#mixedOfferingQualification+independentOfferingPublication+automaticOfferingApproval"


def docker(*args):
    return subprocess.check_output(["docker", *args], text=True).strip()


def inspect_server():
    server = json.loads(docker("inspect", "--type", "container", NAME))[0]
    mounts = [m for m in server["Mounts"] if m["Destination"] == "/var/lib/karabakom"]
    if len(mounts) != 1 or mounts[0].get("Name") != VOL or server["Config"]["Image"] != "karabakom:ar-10-10":
        raise RuntimeError("Unexpected installation or image")
    return server


TLS = "karabakom_karabakom-demo-tls"


@functools.lru_cache(maxsize=1)
def local_leaf():
    image = inspect_server()["Image"]
    docker("volume", "inspect", TLS)
    listing = docker("run", "--rm", "--network", "none", "--read-only",
                     "-v", TLS + ":/tls:ro", "--entrypoint", "keytool", image,
                     "-J-Duser.language=en", "-J-Duser.country=US", "-list", "-rfc",
                     "-keystore", "/tls/server.p12", "-storetype", "PKCS12",
                     "-storepass:file", "/tls/password")
    entries = listing.split("Entry type: PrivateKeyEntry")
    if len(entries) != 2:
        raise ValueError("Expected one server private-key entry in demo TLS volume")
    pem = re.search(r"-----BEGIN CERTIFICATE-----.*?-----END CERTIFICATE-----", entries[1], re.S)
    if not pem:
        raise ValueError("Missing server certificate in demo keystore")
    return pem.group()


def local_opener():
    # Trust only the leaf from the operator-owned volume. Never learn trust from the network.
    pem = local_leaf()
    expected = ssl.PEM_cert_to_DER_cert(pem)
    context = ssl.SSLContext(ssl.PROTOCOL_TLS_CLIENT)
    context.load_verify_locations(cadata=pem)
    context.verify_flags |= ssl.VERIFY_X509_PARTIAL_CHAIN

    class Connection(http.client.HTTPSConnection):
        def connect(self):
            if self.host != "localhost" or self.port != 8443:
                raise ValueError("Unexpected demo endpoint")
            super().connect()
            if self.sock.getpeercert(binary_form=True) != expected:
                self.close()
                raise ssl.SSLCertVerificationError("Unexpected Studio certificate")

    class Handler(urllib.request.HTTPSHandler):
        def https_open(self, req):
            return self.do_open(Connection, req, context=context)

    class NoRedirect(urllib.request.HTTPRedirectHandler):
        def redirect_request(self, *args):
            raise ValueError("Unexpected redirect")

    return urllib.request.build_opener(urllib.request.ProxyHandler({}), NoRedirect(), Handler())


def copy_volume(server, source, target):
    if server["State"]["Status"] != "exited" or docker("ps", "-q", "--filter", "volume=" + source):
        raise RuntimeError("Stop the installation before a cold copy")
    docker("volume", "inspect", source)
    if target in docker("volume", "ls", "-q").splitlines():
        raise RuntimeError("Destination exists")
    docker("volume", "create", target)
    docker("run", "--rm", "--network", "none", "--user", "0",
           "-v", source + ":/src:ro", "-v", target + ":/dst", "--entrypoint", "sh",
           server["Image"], "-ec", "test -f /src/karabakom.yaml; test -z \"$(ls -A /dst)\"; "
           "cp -a /src/. /dst/; chown 10001:10001 /dst; chmod 700 /dst; diff -r /src /dst")
    print("Verified cold copy:", target)


def scenarios(equipment=None):
    options = ["--equipment", equipment] if equipment is not None else []
    subprocess.run([sys.executable, "-B", ROOT / "demo/manufacturing/scenarios.py", *options],
                   check=True)


def rehearse(retain=False, offerings_only=False, queues=False):
    env = {k: v for k, v in os.environ.items() if not k.startswith(
        ("D40_", "D46_", "D36B_", "R13B_", "AR72_", "CP6_"))}
    if SHOWCASE:
        if queues:
            raise ValueError("Historical queues are test data")
        env.pop("AR1012_SCALE", None)
        if not offerings_only:
            if sys.version_info < (3, 11):
                raise RuntimeError("The live showcase requires Python 3.11 or later for the SDKs")
            scenarios()
    mvn = "mvn.cmd" if os.name == "nt" else "mvn"
    subprocess.run([mvn, "-B", "-ntp", "-pl", "libraries/karabakom-server,libraries/karabakom-consumer-sdk", "-am",
                    "package", "-Dtest=" + TEST, "-Dsurefire.failIfNoSpecifiedTests=false"],
                   env=env, cwd=ROOT, check=True)
    import xml.etree.ElementTree as ET
    reports = ROOT / "libraries/karabakom-server/target/surefire-reports"
    cases = {c.get("name") for f in reports.glob("TEST-*.RegistryTest.xml")
             for c in ET.parse(f).iter("testcase") if not len(list(c.iter("skipped")))}
    if not set(TEST.split("#")[1].split("+")) <= cases:
        raise RuntimeError("Incomplete offering tests")
    if offerings_only:
        print("Three offering scenarios passed. Live Registry unchanged.")
        return
    from contextlib import nullcontext
    base = Path.home() / ".karabakom-demo"
    if retain:
        base.mkdir(mode=0o700, exist_ok=True)
    workspace = (nullcontext(tempfile.mkdtemp(prefix="industrial-", dir=base)) if retain
                 else tempfile.TemporaryDirectory(prefix="studio-manufacturing-"))
    with workspace as work:
        env["STUDIO_DEMO_QUEUES"] = "1" if queues else "0"
        env.update(D40_INDUSTRIAL_CHECK="1", D40_INDUSTRIAL_DIR=str(Path(work) / "fixture"),
                   D40_INDUSTRIAL_SKIP_SUCCESSOR="1")
        options = ["--showcase"] if SHOWCASE else []
        subprocess.run([sys.executable, "-B", "tests/packaging/verify-four-origin-canonical.py", *options],
                       env=env, cwd=ROOT, check=True)
        if retain:
            installation = Path(work) / "fixture" / "shared"
            if not (installation / "karabakom.yaml").is_file():
                raise RuntimeError("Missing retained installation")
            if SHOWCASE:
                print("Showcase provider pins:", installation.parent / "showcase-pins.json")
            print("Isolated installation (private data):", installation)
            return installation
    print("Isolated rehearsal complete. Live Registry unchanged.")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("action", choices="status start stop verify snapshot restore rehearse populate offerings scenarios".split())
    parser.add_argument("--snapshot")
    parser.add_argument("--equipment")
    args = parser.parse_args()
    if args.action == "scenarios":
        return scenarios(args.equipment)
    if args.equipment is not None:
        parser.error("--equipment requires scenarios")
    if args.action in ("rehearse", "populate", "offerings"):
        return rehearse(args.action == "populate", args.action == "offerings")
    server = inspect_server()
    action = args.action
    if action == "status":
        print(NAME, server["State"]["Status"], server["Image"], VOL)
    elif action == "start":
        print(docker("start", NAME))
    elif action == "stop":
        print(docker("stop", "-t", "60", NAME))
    elif action == "verify":
        if not server["State"]["Running"]:
            raise RuntimeError("Server stopped")
        for path in ("/api/v1/auth/configuration", "/studio/"):
            with local_opener().open(BASE + path, timeout=10) as response:
                if response.status != 200 or response.url != BASE + path:
                    raise RuntimeError("Unexpected HTTP response")
                if path.startswith("/api") and json.load(response).get("bootstrap") is not False:
                    raise RuntimeError("Expected active OIDC configuration")
            print("HTTPS OK", path)
    else:
        stamp = datetime.datetime.now(datetime.timezone.utc).strftime("%Y%m%d%H%M%S")
        prefix = VOL + "-snapshot-"
        if action == "snapshot":
            copy_volume(server, VOL, prefix + stamp)
        else:
            import re
            if not re.fullmatch(prefix + r"[0-9]{14}", args.snapshot or ""):
                parser.error("Provide --snapshot with the full snapshot volume name")
            copy_volume(server, args.snapshot, VOL + "-restored-" + stamp)


if __name__ == "__main__":
    main()
