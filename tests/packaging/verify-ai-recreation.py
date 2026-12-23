# SPDX-License-Identifier: Apache-2.0
"""Isolated Compose custody check. Use a preloaded Karabakom runtime image and JDK 27."""
import json
import os
from pathlib import Path
import subprocess
import sys
import tempfile
import uuid

root = Path(__file__).resolve().parents[2]
image = sys.argv[1]
dependencies = root / "libraries/karabakom-server/target/lib"
server, = dependencies.parent.glob("karabakom-server-*.jar")
project = "aicheck" + uuid.uuid4().hex
with tempfile.TemporaryDirectory() as work:
    folder = Path(work) / "fixture"
    folder.mkdir()
    folder.chmod(0o755)
    subprocess.run(["javac", "-cp", os.pathsep.join([str(server), str(dependencies / "*")]),
                    "-d", str(folder), str(root / "tests/packaging/AiRecreationCheck.java")], check=True)
    names = ["keys", "checkpoints", "installation", "escrow"]
    mounts = [f"{name}:/{name}" for name in names]
    base = dict(image=image, pull_policy="never")
    service = dict(**base, user="10001:10001", entrypoint=[
        "java", "-Dkarabakom.ai.keys=/keys", "-Dkarabakom.ai.checkpoints=/checkpoints",
        "-Dkarabakom.ai.grants=/tmp/grants",
        "-cp", "/check:/server.jar:/runtime/*", "org.karabakom.registration.AiRecreationCheck"])
    subprocess.run(["keytool", "-genkeypair", "-alias", "fixture", "-keyalg", "RSA", "-keysize", "2048",
                    "-keystore", str(folder / "fixture.p12"), "-storetype", "PKCS12",
                    "-storepass", "disposable-fixture", "-dname", "CN=ai.example", "-validity", "1",
                    "-ext", "SAN=dns:ai.example", "-ext", "bc=ca:true"], check=True)
    (folder / "fixture.p12").chmod(0o644)
    fixtures = [f"{folder.as_posix()}:/check:ro", f"{server.as_posix()}:/server.jar:ro",
                f"{dependencies.as_posix()}:/runtime:ro"]
    services = {
        "permissions": dict(**base, user="0:0", volumes=mounts, entrypoint=["sh", "-ec",
            "chown 10001:10001 /keys /checkpoints /installation /escrow && "
            "chmod 700 /keys /checkpoints /installation /escrow"]),
        "prepare": dict(**service, volumes=mounts + fixtures, command=["prepare"]),
        "verify": dict(**service, volumes=["keys:/keys:ro", *mounts[1:3], *fixtures], command=["verify"]),
    }
    spec = folder / "compose.json"
    spec.write_text(json.dumps(dict(services=services, volumes={name: {} for name in names},
                                    networks={"default": {"internal": True}})))
    compose = ["docker", "compose", "-p", project, "-f", str(spec)]
    try:
        for stage in ("permissions", "prepare", "verify", "verify"):
            subprocess.run([*compose, "run", "--rm", "-T", stage], check=True)
    finally:
        subprocess.run([*compose, "down", "-v"], check=True)
