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
import zipfile

ROOT = Path(__file__).resolve().parents[2]
parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument("phase", choices=["seed-evidence", "export", "qualify", "ontology-upgrade"])
parser.add_argument("reactor", type=Path)
parser.add_argument("originals", type=Path)
parser.add_argument("archives", type=Path)
parser.add_argument("--source-reactor", type=Path,
                    help="trusted original reactor required for ontology-upgrade")
parser.add_argument("--acquisition-evidence", action="store_true",
                    help="verify the seeded AR.4 immutable acquisition fixture")
parser.add_argument("--profiles", nargs="+", choices=["karabakom.example", "banking", "manufacturing",
                    "insurance", "cross-domain"], help="limit a focused diagnostic; omit for full qualification")
args = parser.parse_args()
java = Path(os.environ["JAVA_HOME"]) / "bin/java"
args.archives.mkdir(exist_ok=True)


def runtime(reactor, lock):
    reactor_modules = {item.text for item in ET.parse(reactor / "pom.xml").findall(".//{*}modules/{*}module")}
    registry = next((name for name in ("karabakom-registration", "karabakom-registry")
                     if f"libraries/{name}" in reactor_modules), None)
    if registry is None:
        raise ValueError(f"No registry or registration module in {reactor / 'pom.xml'}")
    modules = [reactor / "libraries" / name for name in
               [registry, "karabakom-security", "karabakom-setup", "karabakom-persistence", "karabakom-engine"]]
    if "libraries/karabakom-server" in reactor_modules:
        modules.append(reactor / "libraries/karabakom-server")
    if "libraries/karabakom-integration" in reactor_modules:
        modules.append(reactor / "libraries/karabakom-integration")
    if "libraries/karabakom-duration" in reactor_modules:
        modules.append(reactor / "libraries/karabakom-duration")
    report = next((modules[0] / "target/surefire-reports").glob("TEST-*.xml"))
    tested = ET.parse(report).find(".//property[@name='java.class.path']").get("value")
    external = [p for p in tested.split(os.pathsep) if Path(p).suffix == ".jar" and
                not Path(p).name.startswith(("karabakom-", "junit-", "opentest4j-", "apiguardian-"))]
    if "libraries/karabakom-server" in reactor_modules:
        external.extend(p for p in (reactor / "libraries/karabakom-server/target/lib").glob("*.jar")
                        if not p.name.startswith("karabakom-") and p.name not in {Path(e).name for e in external})
    modules.extend(reactor / "ontology" / d["artifact"] for d in lock["distributions"].values())
    jars = []
    for module in modules:
        artifact = ET.parse(module / "pom.xml").findtext("./{*}artifactId")
        version = ET.parse(module / "pom.xml").findtext("./{*}version")
        if version is None:
            version = ET.parse(reactor / "pom.xml").findtext("./{*}version")
        jar = module / "target" / f"{artifact}-{version}.jar"
        if not jar.is_file():
            raise FileNotFoundError(f"Expected reactor artifact is missing: {jar}")
        jars.append(jar)
    return [java, "-Xmx3g", "-cp", os.pathsep.join(map(str, [*jars, *external]))], jars


def resource_bytes(jars, name):
    for jar in jars:
        with zipfile.ZipFile(jar) as archive:
            try:
                return archive.read(name)
            except KeyError:
                pass
    raise ValueError(f"Missing packaged resource {name}")


def resource_digest(jars, name):
    return hashlib.sha256(resource_bytes(jars, name)).hexdigest()


TRUSTED_RESOURCES = {
    "ontologies/metamodel/karabakom-interface.ttl": (
        "ab7307dd5196ea509e8c953cb1edd907f42d4f1279d813d09e46a79697c7ee1a",
        "8251f0698da9d566df2c2788872075d91d2e73beca49a89e5f77c3a37bf9dcb6"),
    "shapes/validation-profiles.json": (
        "1cdc18b51ae12c5b6e800cb84681eda8711388b904bccb849c47e9d9ceef31c7",
        "cc6153127876d8bc742ce23a89a3aa8bc9371d57035dcce98baf055db9411a52"),
    "shapes/karabakom-interface-shapes.ttl": (
        "27ae7d2bf0d4372367f9bd904a3871d8beda99142520886f540fd24f361695f5",
        "0393fbd1f41ac8ab106234975f3c0572e6df22a488b6460aef2fc9ad7dba4d38"),
}


def check_application(command, copy, mode):
    if args.acquisition_evidence and mode == "karabakom.example":
        subprocess.run([*command, ROOT / "tests/packaging/AcquisitionCompatibilityCheck.java",
                        "verify", copy], cwd=ROOT, check=True)
    subprocess.run([*command, ROOT / "tests/packaging/PersistenceCheck.java", copy, "reopen", mode,
                    ROOT / "libraries/karabakom-engine/src/test/resources"], cwd=ROOT, check=True)
    domains = {"karabakom.example": ["native", "second", "third", "fourth"],
               "cross-domain": ["manufacturing", "insurance"]}.get(mode, [mode])
    subprocess.run([*command, ROOT / "tests/packaging/RegistrationCheck.java", "--replay", copy, *domains],
                   cwd=ROOT, check=True)
    write = [*command, ROOT / "tests/packaging/org/karabakom/verification/UpgradeWriteCheck.java", copy, domains[0]]
    subprocess.run(write, cwd=ROOT, check=True)
    subprocess.run([*write, "reopen"], cwd=ROOT, check=True)


for mode in (args.profiles or ["karabakom.example", "banking", "manufacturing", "insurance", "cross-domain"]):
    source = args.originals / mode
    lock = json.loads((source / "karabakom.lock.json").read_bytes())
    command, jars = runtime(args.reactor, lock)
    if args.phase == "seed-evidence":
        if mode != "karabakom.example":
            raise ValueError("Immutable acquisition fixture is seeded only for karabakom.example")
        subprocess.run([*command, ROOT / "tests/packaging/AcquisitionCompatibilityCheck.java",
                        "seed", source], cwd=ROOT, check=True)
        continue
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
        if args.phase == "ontology-upgrade":
            if args.source_reactor is None:
                raise ValueError("ontology-upgrade requires --source-reactor")
            original_command, original_jars = runtime(args.source_reactor, lock)
            setup_old = [*original_command, "org.karabakom.setup.Setup"]
            setup_new = [*command, "org.karabakom.setup.Setup"]
            verified = subprocess.check_output([*setup_old, "verify", "--config-dir", copy], text=True).strip()
            if verified != lock["compositionIdentity"]:
                raise ValueError(f"{mode} original composition differs from trusted lock")
            subprocess.run([*original_command, ROOT / "tools/storage/org/karabakom/tools/StoreTransfer.java",
                            "verify", copy / "db", archive, digest], check=True)
            proposed = json.loads(subprocess.check_output([*setup_new, "plan", "--config-dir", copy], text=True))
            changes = {name for name in lock["resources"].keys() | proposed["resources"].keys()
                       if lock["resources"].get(name) != proposed["resources"].get(name)}
            if changes != {"ontologies/metamodel/karabakom-interface.ttl", "shapes/validation-profiles.json"}:
                raise ValueError(f"{mode} unexpected composition resource changes: {changes}")
            for name, (old, new) in TRUSTED_RESOURCES.items():
                if resource_digest(original_jars, name) != old or resource_digest(jars, name) != new:
                    raise ValueError(f"{mode} untrusted packaged resource: {name}")
                if name in lock["resources"] and (lock["resources"][name] != old or proposed["resources"][name] != new):
                    raise ValueError(f"{mode} untrusted locked resource: {name}")
            pairs = dict(line.split("=", 1) for line in resource_bytes(jars,
                "META-INF/karabakom/interface-extension-upgrades.properties").decode().splitlines()
                if line and not line.startswith("#"))
            if len(pairs) != 5 or pairs.get(verified) != proposed["compositionIdentity"]:
                raise ValueError(f"{mode} has no authorized exact transition")
            stage = Path(work) / "validated-upgrade"
            shutil.copytree(source, stage, ignore=shutil.ignore_patterns("db", "karabakom.lock.json"))
            applied = json.loads(subprocess.check_output([*setup_new, "apply", "--config-dir", stage], text=True))
            if applied != proposed or subprocess.check_output([*setup_new, "verify", "--config-dir", stage],
                    text=True).strip() != proposed["compositionIdentity"]:
                raise ValueError(f"{mode} destination lock differs from approved plan")
            subprocess.run([*command, ROOT / "tools/storage/org/karabakom/tools/DurationEditionTransfer.java",
                            stage, archive, digest], check=True)
            successor = Path(work) / "successor.nq"
            subprocess.run([*transfer, "export", stage / "db", successor], check=True)
            subprocess.run([*command, ROOT / "tests/packaging/DurationEditionCheck.java", archive, successor], check=True)
            domains = {"karabakom.example": ["native", "second", "third", "fourth"],
                       "cross-domain": ["manufacturing", "insurance"]}.get(mode, [mode])
            subprocess.run([*command, ROOT / "tests/packaging/org/karabakom/verification/OntologyUpgradeCheck.java",
                            stage, domains[0], verified, proposed["compositionIdentity"],
                            ROOT / "libraries/karabakom-engine/src/test/resources"], check=True)
            print("ONTOLOGY_UPGRADE", mode, verified, proposed["compositionIdentity"], digest, flush=True)
            if mode == "karabakom.example":
                marker = stage / "db/karabakom.store"
                accepted_marker = marker.read_bytes()
                repeated = subprocess.run([*command,
                    ROOT / "tools/storage/org/karabakom/tools/DurationEditionTransfer.java", stage, archive, digest],
                    capture_output=True)
                if repeated.returncode == 0 or marker.read_bytes() != accepted_marker:
                    raise AssertionError("Existing destination changed on rejected transfer")
                if subprocess.run([*setup_new, "verify", "--config-dir", copy], capture_output=True).returncode == 0:
                    raise AssertionError("Ordinary startup accepted the historical lock")
                bad_source = Path(work) / "bad-source"
                bad_source.mkdir()
                shutil.copy2(source / "karabakom.yaml", bad_source / "karabakom.yaml")
                changed = json.loads((source / "karabakom.lock.json").read_text())
                changed["resources"]["ontologies/metamodel/karabakom-interface.ttl"] = "0" * 64
                (bad_source / "karabakom.lock.json").write_text(json.dumps(changed))
                if subprocess.run([*setup_old, "verify", "--config-dir", bad_source], capture_output=True).returncode == 0:
                    raise AssertionError("Unexpected source fingerprint accepted")
                bad_target = Path(work) / "bad-target"
                bad_target.mkdir()
                shutil.copy2(stage / "karabakom.yaml", bad_target / "karabakom.yaml")
                changed = json.loads((stage / "karabakom.lock.json").read_text())
                changed["resources"]["shapes/validation-profiles.json"] = "0" * 64
                (bad_target / "karabakom.lock.json").write_text(json.dumps(changed))
                if subprocess.run([*setup_new, "verify", "--config-dir", bad_target], capture_output=True).returncode == 0:
                    raise AssertionError("Unexpected target fingerprint accepted")
                edition = next((ROOT / "ontology/edition-0.2/target").glob("karabakom-ontology-0.2*.jar"))
                unsupported_command = [*command]
                unsupported_command[3] = os.pathsep.join(str(edition) if Path(item) == next(
                    jar for jar in jars if jar.name == "karabakom-ontology-0.1.0-SNAPSHOT.jar") else item
                    for item in command[3].split(os.pathsep))
                unsupported = Path(work) / "unsupported"
                shutil.copytree(source, unsupported, ignore=shutil.ignore_patterns("db", "karabakom.lock.json"))
                config = unsupported / "karabakom.yaml"
                config.write_text(config.read_text().replace("native: {}", 'native: {vocabulary-version: "0.2.0-SNAPSHOT"}'))
                subprocess.run([*unsupported_command, "org.karabakom.setup.Setup", "apply", "--config-dir", unsupported],
                               check=True, stdout=subprocess.DEVNULL)
                rejected = subprocess.run([*unsupported_command,
                    ROOT / "tools/storage/org/karabakom/tools/DurationEditionTransfer.java", unsupported, archive, digest],
                    capture_output=True)
                if rejected.returncode == 0 or (unsupported / "db/karabakom.store").exists():
                    raise AssertionError("Unsupported transition established a trusted destination")
                invalid_archive = Path(work) / "invalid-format.nq"
                original_line = ('<urn:karabakom:storage:store> <urn:karabakom:storage:format> '
                                 '"1"^^<http://www.w3.org/2001/XMLSchema#long> <urn:karabakom:storage:index> .')
                changed_line = original_line.replace('"1"', '"9"')
                content = archive.read_bytes()
                if content.count(original_line.encode()) != 1:
                    raise AssertionError("Expected one historical format assertion")
                invalid_archive.write_bytes(content.replace(original_line.encode(), changed_line.encode()))
                invalid_digest = hashlib.sha256(invalid_archive.read_bytes()).hexdigest()
                invalid_destination = Path(work) / "invalid-destination"
                shutil.copytree(source, invalid_destination, ignore=shutil.ignore_patterns("db", "karabakom.lock.json"))
                subprocess.run([*setup_new, "apply", "--config-dir", invalid_destination],
                               check=True, stdout=subprocess.DEVNULL)
                failed_validation = subprocess.run([*command,
                    ROOT / "tools/storage/org/karabakom/tools/DurationEditionTransfer.java", invalid_destination,
                    invalid_archive, invalid_digest], capture_output=True)
                if failed_validation.returncode == 0 or (invalid_destination / "db/karabakom.store").exists():
                    raise AssertionError("Failed destination validation retained a trusted marker")
                print("ONTOLOGY_UPGRADE_NEGATIVE historical lock, source and target fingerprints, unsupported pair,"
                      " invalid store format and existing destination", flush=True)
                current = Path(work) / "duration-source"
                shutil.copytree(source, current, ignore=shutil.ignore_patterns("db", "karabakom.lock.json"))
                subprocess.run([*setup_new, "apply", "--config-dir", current], check=True,
                               stdout=subprocess.DEVNULL)
                subprocess.run([*command, ROOT / "tests/packaging/PersistenceCheck.java", current, "create",
                                mode, ROOT / "libraries/karabakom-engine/src/test/resources"], check=True)
                duration_archive = Path(work) / "duration-source.nq"
                duration_digest = subprocess.check_output([*transfer, "export", current / "db", duration_archive],
                                                          text=True).strip()
                duration_stage = Path(work) / "duration-target"
                shutil.copytree(current, duration_stage, ignore=shutil.ignore_patterns("db", "karabakom.lock.json"))
                duration_config = duration_stage / "karabakom.yaml"
                duration_config.write_text(duration_config.read_text().replace(
                    "native: {}", 'native: {vocabulary-version: "0.2.0-SNAPSHOT"}'))
                duration_setup = [*unsupported_command, "org.karabakom.setup.Setup"]
                duration_lock = json.loads(subprocess.check_output([*duration_setup, "apply", "--config-dir",
                                                                     duration_stage], text=True))
                if duration_lock["compositionIdentity"] != "a33afb55b63220aab5037a72e680402ed16634c94d3e9fbd42ee68dac64d1ee9":
                    raise AssertionError("Unexpected current duration target")
                subprocess.run([*unsupported_command,
                    ROOT / "tools/storage/org/karabakom/tools/DurationEditionTransfer.java", duration_stage,
                    duration_archive, duration_digest], check=True)
                duration_after = Path(work) / "duration-successor.nq"
                subprocess.run([*unsupported_command, ROOT / "tools/storage/org/karabakom/tools/StoreTransfer.java",
                                "export", duration_stage / "db", duration_after], check=True)
                subprocess.run([*unsupported_command, ROOT / "tests/packaging/DurationEditionCheck.java",
                                duration_archive, duration_after], check=True)
                print("DURATION_CURRENT_PASS", duration_lock["compositionIdentity"], flush=True)
            continue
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
