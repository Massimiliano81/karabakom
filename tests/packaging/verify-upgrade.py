# SPDX-License-Identifier: Apache-2.0
"""Qualify cold synthetic installations. Run export with the old verified reactor,
then qualify with the new verified reactor. Originals are never opened by TDB2."""
import argparse
import hashlib
import json
import os
from pathlib import Path
import shutil
import subprocess
import tempfile
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[2]
parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument("phase", choices=["export", "qualify"])
parser.add_argument("reactor", type=Path)
parser.add_argument("originals", type=Path)
parser.add_argument("archives", type=Path)
args = parser.parse_args()
java = Path(os.environ["JAVA_HOME"]) / "bin/java"
args.archives.mkdir(exist_ok=True)


def check_application(command, copy, mode):
    subprocess.run([*command, ROOT / "tests/packaging/PersistenceCheck.java", copy, "reopen", mode,
                    ROOT / "libraries/karabakom-engine/src/test/resources"], cwd=ROOT, check=True)
    domains = {"karabakom.example": ["native", "second", "third", "fourth"],
               "cross-domain": ["manufacturing", "insurance"]}.get(mode, [mode])
    subprocess.run([*command, ROOT / "tests/packaging/RegistrationCheck.java", "--replay", copy, *domains],
                   cwd=ROOT, check=True)
    write = [*command, ROOT / "tests/packaging/org/karabakom/verification/UpgradeWriteCheck.java", copy, domains[0]]
    subprocess.run(write, cwd=ROOT, check=True)
    subprocess.run([*write, "reopen"], cwd=ROOT, check=True)


for mode in ["karabakom.example", "banking", "manufacturing", "insurance", "cross-domain"]:
    source = args.originals / mode
    lock = json.loads((source / "karabakom.lock.json").read_bytes())
    modules = [args.reactor / "libraries" / ("karabakom-" + name)
               for name in ["registration", "security", "setup", "persistence", "engine"]]
    if (args.reactor / "libraries/karabakom-duration").is_dir():
        modules.append(args.reactor / "libraries/karabakom-duration")
    report = next((modules[0] / "target/surefire-reports").glob("TEST-*.xml"))
    tested = ET.parse(report).find(".//property[@name='java.class.path']").get("value")
    external = [p for p in tested.split(os.pathsep) if Path(p).suffix == ".jar" and
                not Path(p).name.startswith(("karabakom-", "junit-", "opentest4j-", "apiguardian-"))]
    modules.extend(args.reactor / "ontology" / d["artifact"] for d in lock["distributions"].values())
    jars = [next((m / "target").glob(m.name + "-*.jar")) for m in modules]
    command = [java, "-Xmx3g", "-cp", os.pathsep.join(map(str, [*jars, *external]))]
    transfer = [*command, ROOT / "tools/storage/org/karabakom/tools/StoreTransfer.java"]
    archive = args.archives / (mode + ".nq")
    with tempfile.TemporaryDirectory() as work:
        copy = Path(work) / mode
        shutil.copytree(source, copy)
        db = copy / "db"
        if args.phase == "export":
            exported = subprocess.check_output([*transfer, "export", db, archive], text=True).strip()
            with archive.with_suffix(".sha256").open("x", encoding="ascii") as manifest:
                manifest.write(exported + "\n")
        digest = archive.with_suffix(".sha256").read_text(encoding="ascii").strip()
        with archive.open("rb") as stream:
            if hashlib.file_digest(stream, "sha256").hexdigest() != digest:
                raise ValueError(f"{mode} archive differs from the original export")
        if args.phase == "qualify":
            # Direct reopen is a diagnostic on a disposable copy. The supported
            # procedure always reloads into a fresh store with the new RDF codec.
            direct = subprocess.run([*transfer, "verify", db, archive, digest])
            print(mode, "direct logical comparison exit", direct.returncode, flush=True)
            if direct.returncode == 0:
                check_application(command, copy, mode)
            db.rename(copy / "direct-test")
            subprocess.run([*transfer, "restore", db, archive, digest], check=True)
        subprocess.run([*transfer, "verify", db, archive, digest], check=True)
        print(mode, "archive", digest, "composition", lock["compositionIdentity"],
              "history", (copy / "snapshot-identities").read_text(), flush=True)
        if args.phase == "qualify":
            check_application(command, copy, mode)
