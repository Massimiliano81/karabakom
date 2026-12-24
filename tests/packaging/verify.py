"""Run after the offline reactor verify, using the same JDK and its resolved libraries."""
import argparse
import hashlib
import re
import sys
import shutil
import os
import json
from pathlib import Path
import subprocess
import tempfile
import time
import xml.etree.ElementTree as ET
from reactor_artifacts import library_artifacts, ontology_modules
import zipfile

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
ENGINE = ROOT / "libraries/karabakom-engine"
REPORT = next((ENGINE / "target/surefire-reports").glob("TEST-*.xml"))
classpath = ET.parse(REPORT).find(".//property[@name='java.class.path']").get("value")
libraries = [Path(p) for p in classpath.split(os.pathsep)
             if Path(p).suffix == ".jar" and not Path(p).name.startswith("karabakom-")]
runtime = [p for p in libraries if not p.name.startswith(("junit-", "opentest4j-", "apiguardian-"))]
REGISTRY = ROOT / "libraries/karabakom-registry"
SERVER = ROOT / "libraries/karabakom-server"
registry_report = next((REGISTRY / "target/surefire-reports").glob("TEST-*.xml"))
registry_classpath = ET.parse(registry_report).find(".//property[@name='java.class.path']").get("value")
registry_runtime = [Path(p) for p in registry_classpath.split(os.pathsep)
                    if Path(p).suffix == ".jar" and not Path(p).name.startswith(
                        ("karabakom-", "junit-", "opentest4j-", "apiguardian-"))]
java = Path(os.environ["JAVA_HOME"]) / "bin/java"


def artifact(module):
    return next((module / "target").glob(module.name + "-*.jar"))


def with_server(base):
    """Add the Server artifact and only runtime dependencies absent from this classpath."""
    names = {path.name for path in base}
    extra = [path for path in (SERVER / "target/lib").glob("*.jar")
             if not path.name.startswith("karabakom-") and path.name not in names]
    return [*base, artifact(SERVER), *extra]


def run(paths, main, *args):
    subprocess.run([java, "-Xmx3g", "-cp", os.pathsep.join(map(str, paths)), main, *args], check=True)


parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument("--retain-stores", type=Path, help="copy the five closed synthetic installations to a new directory")
parser.add_argument("--sdk-native-only", action="store_true", help="run just the standalone native onboarding rehearsal")
parser.add_argument("--setup-persistence-only", action="store_true",
                    help="qualify all packaged setup and persistence profiles without the superseded Native publication fixture")
parser.add_argument("--sector-contracts-only", action="store_true",
                    help="run the packaged registry and sector contract checks for insurance and manufacturing")
parser.add_argument("--discovery-scenario", help="run one governed discovery scenario against the packaged artifacts")
parser.add_argument("--native-qualification-probe", action="store_true",
                    help="inspect first disposable Native registration before the full registry rehearsal")
options = parser.parse_args()
if options.discovery_scenario:
    if options.sdk_native_only or options.setup_persistence_only or options.sector_contracts_only or options.retain_stores is not None:
        parser.error("--discovery-scenario cannot be combined with other scenario options")
    subprocess.run([sys.executable, HERE / "discovery/qualify.py", "--scenario", options.discovery_scenario],
                   cwd=ROOT, check=True)
    raise SystemExit(0)
if options.retain_stores is not None:
    options.retain_stores.mkdir()
if options.setup_persistence_only and (options.sdk_native_only or options.native_qualification_probe or options.retain_stores is not None):
    parser.error("--setup-persistence-only cannot be combined with other options")
if options.sector_contracts_only and (options.sdk_native_only or options.native_qualification_probe or options.setup_persistence_only):
    parser.error("--sector-contracts-only cannot be combined with other options")


def runtime_grant(grant):
    return grant.replace('"registration:context:read"]',
                         '"registration:context:read", "runtime:register", "runtime:heartbeat", "runtime:deregister", "runtime:read"]')


def native_sdk_scenario(directory, registry_cp):
    installation = directory / "sdk-onboarding"
    installation.mkdir()
    config = installation / "karabakom.yaml"
    config.write_text("karabakom:\n  setup: {version: 1}\n  persistence: {version: 1, type: tdb2, directory: db}\n")
    operator = HERE / "RegistryCheck.java"
    registration = HERE / "RegistrationCheck.java"
    run(registry_cp, operator, installation, "initialize-sdk")
    composition = json.loads((installation / "karabakom.lock.json").read_text())["compositionIdentity"]
    security = (ROOT / "config/security.example.yaml").read_text().split("  security:", 1)[1]
    prefix, grant = security.split("        native:", 1)
    providers = ["auto", "one", "two", "three", "four"]
    owners = {}
    for domain in providers:
        resources = ["app", "app1"]
        if domain != "auto":
            resources += ["cap", "contract", "contract1", "offer", "offer1", "role", "slot"]
        owners.update({f"urn:fixture:{domain}:{name}": domain for name in resources})
        run(os.environ["SDK_CHECK_CP"].split(os.pathsep), ROOT / "examples/provider-sdk/RegisterProvider.java",
            "--write-native", domain, str(domain != "auto").lower(), composition, installation / (domain + ".nq"))
    prefix = prefix.replace("    authorization:", "      web-public-client-id: studio-review\n"
                            "      required-scopes: [openid]\n    authorization:")
    grant = runtime_grant(grant)
    grants = "  security:" + prefix + "".join("        " + d + ":" + grant.replace("native", d) for d in providers)
    grants += "        reader:" + grant.replace("native", "reader").replace('"registration:submit", ', '')
    grants += "      operators:\n        reviewer:\n          permissions: ['registry:validate','registry:approve','registry:publish','registry:reject']\n"
    grants += "          resources: " + json.dumps(list(owners)) + "\n"
    grants += "        application-publisher:\n          permissions: ['registry:publish']\n"
    grants += "          resources: " + json.dumps(list(owners)) + "\n"
    grants += "      human-operators:\n        independent-reviewer:\n"
    grants += "          permissions: ['registry:read','registry:approve']\n"
    grants += "          resources: " + json.dumps(list(owners)) + "\n"
    grants += ("      automatic-application-v1: {enabled: true, provider: auto, composition: '" + composition +
               "', resources: ['urn:fixture:auto:app','urn:fixture:auto:app1']}\n")
    with config.open("a") as out:
        out.write("  runtime: {version: 1, enabled: true, registrations-per-minute: 30, heartbeats-per-minute: 60}\n")
        out.write(grants + "  registration:\n    version: 1\n    max-pending: 5\n    assignments:\n")
        for resource, domain in owners.items():
            out.write(f"      '{resource}': {domain}\n")
    run(registry_cp, registration, "--stage", installation, "auto")
    run(registry_cp, operator, installation, "stage-validate", "auto")
    run(registry_cp, registration, "--sdk-approved", installation, "auto")
    for group in [providers[1:4], providers[4:]]:
        run(registry_cp, registration, "--stage", installation, *group)
        run(registry_cp, operator, installation, "stage-publish", *group)
        run(registry_cp, registration, "--sdk-published", installation, *group)
    run(registry_cp, operator, installation, "inspect-sdk")
    run(registry_cp, registration, "--sdk-stale", installation, "auto")
    run(registry_cp, operator, installation, "stage-reject", "auto")
    run(registry_cp, registration, "--sdk-rejected", installation, "auto")
    config.write_text(config.read_text().replace("principal: one-client\n          enabled: true",
                                                "principal: one-client\n          enabled: false"))
    run(registry_cp, registration, "--disabled-replay", installation, "one")

with tempfile.TemporaryDirectory() as work:
    directory = Path(work)
    # Disposable listener identity and a separate public trust store for the SDK consumer.
    password = directory / "tls-password"
    password.write_text(os.urandom(24).hex())
    store = directory / "listener.p12"
    trust = directory / "trust.jks"
    cert = directory / "listener.cer"
    keytool = java.with_name("keytool")
    for args, target in [
        (["-genkeypair", "-keyalg", "RSA", "-dname", "CN=localhost",
          "-ext", "SAN=ip:127.0.0.1", "-validity", "2"], store),
        (["-exportcert", "-file", cert], store),
        (["-importcert", "-noprompt", "-file", cert], trust),
    ]:
        subprocess.run([keytool, *args, "-alias", "listener", "-keystore", target,
                        "-storetype", "JKS" if target == trust else "PKCS12", "-storepass:file", password], check=True)
    sdk = ROOT / "libraries/karabakom-provider-sdk"
    gson = next(p for p in runtime if p.name.startswith("gson-"))
    os.environ.update(KARABAKOM_TLS_KEYSTORE=str(store), KARABAKOM_TLS_PASSWORD_FILE=str(password),
                      SDK_CHECK_TRUST=str(trust), SDK_CHECK_CP=os.pathsep.join(map(str, [artifact(sdk), artifact(ROOT / "libraries/karabakom-duration"), gson])))
    native = ROOT / "ontology/karabakom-ontology"
    base = [artifact(ENGINE), artifact(native), artifact(ROOT / "libraries/karabakom-duration")]
    if options.sdk_native_only:
        native_sdk_scenario(directory, [*library_artifacts(ROOT), artifact(native), *registry_runtime])
        raise SystemExit(0)
    packaged = {}
    duration_edition = next((ROOT/"ontology/edition-0.2/target").glob("*.jar"))
    run([base[0], duration_edition, base[2], *runtime], HERE/"DurationEditionCheck.java")
    for module in ontology_modules(ROOT):
        source = module / "src/main/resources"
        with zipfile.ZipFile(artifact(module)) as jar:
            for path in source.rglob("*"):
                if path.is_file():
                    name = path.relative_to(source).as_posix()
                    if name != "META-INF/karabakom/distributions":
                        assert name not in packaged, (name, packaged.get(name), module)
                    assert jar.read(name) == path.read_bytes(), (module, name)
                    packaged[name] = module
    for mode, families in {"native": [], "bian": ["bian"], "fibo": ["omg", "fibo"],
                           "banking": ["bian", "omg", "fibo", "banking-alignments"]}.items():
        selected = base + [artifact(native.with_name(native.name + "-" + f)) for f in families]
        for jar in selected:
            with zipfile.ZipFile(jar) as archive:
                for path in archive.namelist():
                    if path.startswith("external/") and not path.endswith("/"):
                        assert path.split("/")[1] in families, (jar, path)
        snapshot = directory / mode
        snapshot.mkdir()
        for order in [selected, selected[::-1]]:
            run([*order, *runtime], HERE / "CompositionCheck.java", mode, snapshot)

    corrupt = directory / "changed-native.jar"
    with zipfile.ZipFile(base[1]) as source, zipfile.ZipFile(corrupt, "w") as modified:
        for entry in source.infolist():
            data = source.read(entry)
            if entry.filename == "shapes/karabakom-governance-shapes.ttl":
                data += b" "
            modified.writestr(entry, data)
    run([base[0], corrupt, *runtime], HERE / "CompositionCheck.java", "corrupt", directory)

    # Reuse the accepted executable scenario and alias assertions in an isolated JVM.
    runner = directory / "NativeScenario.java"
    runner.write_text("""package org.karabakom.engine.ontology;
class NativeScenario {
    public static void main(String[] args) throws Exception {
        var test = new ValidationCompositionIntegrationTest();
        test.nativeRecipesMatchBothCatalogAliasesAndExcludeEnterpriseInstances();
        test.machineTemperatureDescriptionsSurviveAnIndependentFourthProviderAddition();
    }
}
""")
    fixtures = directory / "manufacturing-test.jar"
    test_classes = ENGINE / "target/test-classes"
    with zipfile.ZipFile(fixtures, "w") as archive:
        for path in ["org/karabakom/engine/ontology/ValidationCompositionIntegrationTest.class",
                     "org/karabakom/engine/ontology/PackagedReferenceChecks.class",
                     "integration/machine-temperature.ttl", "integration/fourth-provider.ttl",
                     "integration/provider-slots.rq"]:
            archive.write(test_classes / path, path)
    scenario_cp = [*base, *libraries, fixtures]
    subprocess.run([java.with_name("javac"), "-cp", os.pathsep.join(map(str, scenario_cp)),
                    "-d", directory, runner], check=True)
    run([directory, *scenario_cp], "org.karabakom.engine.ontology.NativeScenario")

    setup = ROOT / "libraries/karabakom-setup"
    setup_report = next((setup / "target/surefire-reports").glob("TEST-*.xml"))
    setup_cp = ET.parse(setup_report).find(".//property[@name='java.class.path']").get("value")
    yaml = next(Path(p) for p in setup_cp.split(os.pathsep) if Path(p).name.startswith("snakeyaml-"))
    cases = {"karabakom.example": ([], 8, 8, 863), "financial": (["fibo", "omg"], 194, 12, 155518),
             "bian": (["bian"], 16, 12, 10300), "omg-classifiers": (["omg"], 13, 9, 1398),
             "manufacturing": (["iof", "bfo", "saref", "ssn"], 17, 14, 13777),
             "insurance": (["fibo", "omg", "insurance"], 195, 13, 155629),
             "bfo": (["bfo"], 9, 9, 2243),
             "ssn": (["ssn"], 10, 9, 1676),
             "saref": (["saref"], 11, 11, 4767),
             "iof": (["iof", "bfo"], 12, 10, 9060),
             "iro": (["insurance"], 9, 9, 974),
             "cross-domain": (["iof", "bfo", "saref", "ssn", "insurance", "fibo", "omg"], 204, 19, 168543),
             "banking": (["fibo", "bian", "omg", "banking-alignments"], 202, 17, 165019)}
    subprocess.run([java.with_name("javac"), "-cp", os.pathsep.join(map(str, [*base, *runtime])),
                    "-d", directory, HERE / "CompositionCheck.java",
                    ENGINE / "src/test/java/org/karabakom/example/LoanExample.java"], check=True)
    for mode, (families, documents, graphs, quads) in cases.items():
        installation = directory / ("setup-" + mode)
        installation.mkdir()
        config = ROOT / "config" / (mode + ".yaml")
        desired = installation / "karabakom.yaml"
        if config.exists():
            desired.write_bytes(config.read_bytes())
        else:
            roots = (["iof", "saref", "ssn", "insurance", "fibo"] if mode == "cross-domain"
                     else ["insurance" if mode == "iro" else mode])
            desired.write_text("karabakom:\n  setup:\n    version: 1\n    ontologies:\n"
                               + "".join("      " + root + ": {}\n" for root in roots))
        jars = [artifact(setup), *base,
                *(artifact(native.with_name(native.name + "-" + family)) for family in families)]
        for order, action in [(jars, "apply"), (jars[::-1], "verify")]:
            run([directory, *order, yaml, *runtime], HERE / "SetupCheck.java", installation, action,
                str(documents), str(graphs), str(quads), ENGINE / "src/test/resources", mode)
        # Apply the same desired sector selection to a separate edition and verify its lock
        # in a fresh JVM. Original installation files remain available for the recovery cases.
        upgraded=directory/("duration-"+mode)
        upgraded.mkdir()
        (upgraded/"karabakom.yaml").write_text(desired.read_text().replace('native: {vocabulary-version: "0.1',
                                                                          'native: {vocabulary-version: "0.2'))
        replacements={artifact(native):duration_edition,artifact(native.with_name(native.name+"-banking-alignments")):
                      next((ROOT/"ontology/banking-edition-0.2/target").glob("*.jar"))}
        edition_jars=[replacements.get(jar,jar) for jar in jars]
        setup_command=[java,"-cp",os.pathsep.join(map(str,[*edition_jars,yaml,*runtime])),"org.karabakom.setup.Setup"]
        subprocess.run([*setup_command,"apply","--config-dir",upgraded],check=True,stdout=subprocess.DEVNULL)
        identity=subprocess.check_output([*setup_command,"verify","--config-dir",upgraded],text=True).strip()
        previous=json.loads((installation/"karabakom.lock.json").read_bytes())["compositionIdentity"]
        with zipfile.ZipFile(duration_edition) as archive:
            retained=archive.read("META-INF/karabakom/aggregation-duration-upgrades.properties").decode().splitlines()
            transitions=archive.read("META-INF/karabakom/aggregation-duration-current-upgrades.properties").decode().splitlines()
        assert len([line for line in retained if line and not line.startswith("#")])==13
        assert len([line for line in transitions if line and not line.startswith("#")])==39
        assert previous+"="+identity in transitions
        print("DURATION_COMPOSITION",mode,previous,identity,flush=True)
        if mode == "banking":
            lock = json.loads((installation / "karabakom.lock.json").read_bytes())
            assert set(lock["profiles"]) == {"banking-alignment", "core", "governance", "mapping"}
            assert lock["required"] == ["omg"]


    def cli(jars, command, folder, diagnostic=None):
        cp = [artifact(setup), base[0], *jars, yaml, *runtime]
        result = subprocess.run([java, "-cp", os.pathsep.join(map(str, cp)), "org.karabakom.setup.Setup",
                                 command, "--config-dir", folder], capture_output=True, text=True)
        if diagnostic is None:
            assert result.returncode == 0, result.stderr
        else:
            assert result.returncode != 0 and diagnostic in result.stderr, result.stderr
        return result.stdout

    # Retail starts on the current Native edition and has no historical duration transition.
    retail = directory / "setup-retail"
    retail.mkdir()
    (retail / "karabakom.yaml").write_bytes((ROOT / "config/retail.yaml").read_bytes())
    retail_packs = {family: artifact(native.with_name(native.name + "-" + family))
                    for family in ("gs1", "goodrelations")}
    retail_jars = [artifact(setup), *base, *retail_packs.values()]
    for order, action in [(retail_jars, "apply"), (retail_jars[::-1], "verify")]:
        run([directory, *order, yaml, *runtime], HERE / "SetupCheck.java", retail, action,
            "10", "10", "21493", ENGINE / "src/test/resources", "retail")
    for family, missing in retail_packs.items():
        cli([*base[1:], *(jar for jar in retail_packs.values() if jar != missing)],
            "verify", retail, "Missing local distribution " + family)

    common = ("fibo", "omg", "bian", "banking-alignments", "insurance", "gs1", "goodrelations",
              "saref4ener", "saref4grid", "saref", "ssn")
    # Current-edition sector recipes. Check the shared Core exactly once in the combined graph.
    for mode, families, counts in [
            ("connected", (*common, "fhir"), (213, 27, 203398)),
            ("industrial", (*common, "iof", "bfo"), (216, 28, 201696)),
            ("healthcare", ("fhir",), (10, 10, 11139)),
            ("energy", ("saref4ener", "saref4grid", "saref"), (11, 11, 5209)),
            ("iot", ("ssn",), (10, 9, 1676)),
            ("smart-buildings", ("saref",), (10, 10, 4390)),
            ("energy-iot-buildings", ("saref4ener", "saref4grid", "saref", "ssn"), (14, 13, 8225))]:
        folder = directory / ("setup-" + mode)
        folder.mkdir()
        recipes = HERE if mode in ("connected", "industrial") else ROOT / "config"
        (folder / "karabakom.yaml").write_bytes((recipes / (mode + ".yaml")).read_bytes())
        packs = [artifact(native.with_name(native.name + "-" + family)) for family in families]
        jars = [artifact(setup), *base, *packs]
        for order, action in [(jars, "apply"), (jars[::-1], "verify")]:
            run([directory, *order, yaml, *runtime], HERE / "SetupCheck.java", folder, action,
                *map(str, counts), ENGINE / "src/test/resources", mode)
        if mode == "connected":
            cli([*base[1:], *packs[:-1]], "verify", folder, "Missing local distribution fhir")
        if mode == "industrial":
            # Adding FHIR exceeds the SHACL data budget. Preserve the accepted installation.
            lock_path = folder / "karabakom.lock.json"
            original = lock_path.read_bytes()
            config = folder / "karabakom.yaml"
            desired = config.read_text()
            expanded = desired.replace("    alignments:", '      fhir: {release: "5.0.0"}\n    alignments:')
            config.write_text(expanded)
            cli([*base[1:], *packs, artifact(native.with_name(native.name + "-fhir"))],
                "apply", folder, "INPUT_LIMIT/UNDETERMINED")
            assert lock_path.read_bytes() == original
            config.write_text(desired)
            cli([*base[1:], *packs], "verify", folder)
            # The same selection can be accepted with an explicit installation budget.
            expanded_folder = directory / "setup-industrial-fhir"
            expanded_folder.mkdir()
            (expanded_folder / "karabakom.yaml").write_text(expanded.replace(
                "    version: 1", "    version: 1\n    max-data-triples: 250000"))
            expanded_jars = [*jars, artifact(native.with_name(native.name + "-fhir"))]
            for order, action in [(expanded_jars, "apply"), (expanded_jars[::-1], "verify")]:
                run([directory, *order, yaml, *runtime], HERE / "SetupCheck.java", expanded_folder, action,
                    "218", "30", "211972", ENGINE / "src/test/resources", "industrial-fhir")
        if mode == "energy":
            cli([*base[1:], *packs[:-1]], "verify", folder, "Missing local distribution saref")

    sector_insurance_jar = None
    if options.sector_contracts_only:
        sys.path.insert(0, str(HERE / "discovery"))
        from qualify import banking_fixture_distribution
        sector_insurance_jar = banking_fixture_distribution(directory, "sector-insurance")
        insurance_config = directory / "setup-insurance/karabakom.yaml"
        insurance_config.write_text(insurance_config.read_text().replace(
            "    profiles: [core]", "      sector-insurance-fixture: {}\n    profiles: [core]", 1))
        cli([base[1], *(artifact(native.with_name(native.name + "-" + family))
                        for family in ("fibo", "omg", "insurance")), sector_insurance_jar],
            "apply", directory / "setup-insurance")

    first = directory / "setup-karabakom.example"
    for command in ["list", "plan", "validate", "apply", "show", "verify"]:
        cli([base[1]], command, first)
    original = (first / "karabakom.lock.json").read_bytes()
    all_distributions = [artifact(module) for module in ontology_modules(ROOT)]
    cli(all_distributions, "verify", first)
    banking = directory / "setup-banking"
    cli(all_distributions, "verify", banking)
    recommended = json.loads((banking / "karabakom.lock.json").read_bytes())
    # Omitting redundant coordinate pins changes intent, while resolving the same installed releases.
    equivalent = directory / "equivalent-banking"
    equivalent.mkdir()
    (equivalent / "karabakom.yaml").write_text(
        "karabakom: {setup: {version: 1, profiles: [banking-alignment], alignments: {banking: {}}, "
        "ontologies: {bian: {}, fibo: {}}}}")
    alternate = json.loads(cli(all_distributions, "plan", equivalent))
    assert alternate["compositionIdentity"] == recommended["compositionIdentity"]
    assert alternate["configurationDigest"] != recommended["configurationDigest"]
    mixed = directory / "mixed"
    mixed.mkdir()
    desired = mixed / "karabakom.yaml"
    desired.write_text("karabakom: {setup: {version: 1, ontologies: {bian: {}, fibo: {}}}}")
    proposed = json.loads(cli(all_distributions, "plan", mixed))
    assert not proposed["alignmentEditions"] and proposed["required"] == ["omg"]
    desired.write_text("karabakom: {setup: {version: 1, ontologies: {fibo: {entry: loans}}}}")
    proposed = json.loads(cli(all_distributions, "plan", mixed))
    assert 8 < len(proposed["documents"]) < 194 and "bian" not in proposed["distributions"]
    desired.write_text('karabakom: {setup: {version: 1, ontologies: {bian: {release: "0.3.0"}}}}')
    cli(all_distributions, "apply", mixed, "available 14.0.0")
    desired.write_text('karabakom: {setup: {version: 1, ontologies: {fibo: {}, omg: {enabled: false}}}}')
    cli(all_distributions, "apply", mixed, "Disabled dependency omg")
    desired.write_text("karabakom: {setup: {version: 1, ontologies: {ssn: {entry: absent}}}}")
    cli(all_distributions, "plan", mixed, "Unsupported entry ssn.absent")
    desired.write_text("karabakom: {setup: {version: 1, ontologies: {iof: {}}}}")
    cli([jar for jar in all_distributions if "-bfo-" not in jar.name], "plan", mixed, "Missing local distribution bfo")
    # IOF imports the BFO version IRI, so a different edition with the same stable
    # IRI must fail even when its resource JAR and stable catalog entry are present.
    bfo = artifact(native.with_name(native.name + "-bfo"))
    version_iri = b"http://purl.obolibrary.org/obo/bfo/2020/bfo.owl"
    for label, target, transform, diagnostic in [
        ("other-edition", "catalog/bfo.xml", lambda b: b.replace(version_iri, version_iri + b"-other"),
         "No local catalog mapping"),
        ("broken-target", "catalog/bfo.xml", lambda b: b.replace(b"/bfo.ttl", b"/missing.ttl"), "missing.ttl"),
        ("changed-payload", "external/bfo/bfo.ttl", lambda b: b + b" ", "SHA-256 mismatch"),
        ("unclassified", "catalog/bfo-sources.json", lambda b: b.replace(b'external/bfo/', b'external/other/'),
         "Expected one source family")
    ]:
        broken = directory / (label + ".jar")
        with zipfile.ZipFile(bfo) as source, zipfile.ZipFile(broken, "w") as archive:
            for entry in source.infolist():
                data = source.read(entry)
                archive.writestr(entry, transform(data) if entry.filename == target else data)
        cli([broken if jar == bfo else jar for jar in all_distributions], "plan", mixed, diagnostic)
    root_path = "ontologies/karabakom-native.ttl"
    for label, path, change, error in [
        ("edited", root_path, lambda b: b + b"\n", "differs from accepted"),
        ("identity", root_path, lambda b: b.replace(b"ontology/native/", b"ontology/other/"), "Wrong ontology identity"),
        ("duplicate-identity", root_path, lambda b: b + b"\n<https://karabakom.org/karabakom/ontology/core/> "
         b"a <http://www.w3.org/2002/07/owl#Ontology> .\n", "Conflicting ontology identity"),
        ("metadata", "catalog/native-sources.json", lambda _: None, "native-sources.json"),
        ("catalog", "catalog/native.xml", lambda b: b.replace(b"</catalog>",
         b'<uri name="https://karabakom.org/karabakom/ontology/native/" uri="metamodel.xml"/></catalog>'),
         "Conflicting catalog declarations")
    ]:
        changed = directory / (label + ".jar")
        with zipfile.ZipFile(base[1]) as source, zipfile.ZipFile(changed, "w") as archive:
            for entry in source.infolist():
                data = source.read(entry)
                if entry.filename == path:
                    data = change(data)
                if data is not None:
                    archive.writestr(entry, data)
        cli([changed], "verify", first, error)
    with (first / "karabakom.yaml").open("a") as out:
        out.write("    profiles: [complete-native]\n")
    cli([base[1]], "verify", first, "YAML differs from accepted intent")
    cli([corrupt], "apply", first, "SHA-256 mismatch")
    assert (first / "karabakom.lock.json").read_bytes() == original
    fibo = artifact(native.with_name(native.name + "-fibo"))
    cli([base[1], fibo], "verify", directory / "setup-financial", "Missing local distribution omg")
    cli([base[1]], "verify", directory / "setup-financial", "Missing local distribution fibo")
    align = artifact(native.with_name(native.name + "-banking-alignments"))
    (first / "karabakom.yaml").write_text("karabakom: {setup: {version: 1, alignments: {banking: {}}}}")
    cli([base[1], align], "apply", first, "requires explicit selections")
    assert (first / "karabakom.lock.json").read_bytes() == original

    (first / "karabakom.yaml").write_bytes((ROOT / "config/karabakom.example.yaml").read_bytes())
    persistence = ROOT / "libraries/karabakom-persistence"
    report = next((persistence / "target/surefire-reports").glob("TEST-*.xml"))
    resolved = ET.parse(report).find(".//property[@name='java.class.path']").get("value")
    backend = [Path(p) for p in resolved.split(os.pathsep)
               if Path(p).name.startswith(("jena-tdb2-", "jena-dboe-"))]
    for mode in (["manufacturing", "insurance"] if options.sector_contracts_only else
                 ["karabakom.example", "manufacturing", "insurance", "cross-domain", "banking"]):
        installation = directory / ("setup-" + mode)
        config = installation / "karabakom.yaml"
        with config.open("a") as out:
            out.write("\n  persistence: {version: 1, type: tdb2, directory: db}\n")
        jars = [artifact(persistence), artifact(setup), *base, *backend, yaml, *runtime,
                *(artifact(native.with_name(native.name + "-" + family)) for family in cases[mode][0]),
                *([sector_insurance_jar] if options.sector_contracts_only and mode == "insurance" else [])]
        consumer = HERE / "PersistenceCheck.java"
        args = [mode, ENGINE / "src/test/resources"]
        run(jars, consumer, installation, "create", *args)
        mismatch = directory / ("mismatch-" + mode)
        mismatch.mkdir()
        (mismatch / "karabakom.yaml").write_text(
            "karabakom:\n  setup: {version: 1, profiles: [core]}\n"
            f"  persistence: {{version: 1, type: tdb2, directory: ../{installation.name}/db}}\n")
        cli([base[1]], "apply", mismatch)
        run(jars, consumer, mismatch, "mismatch", *args)
        # Activate provider policy after committing, then reopen the same pinned snapshots.
        example = (ROOT / "config/security.example.yaml").read_text().split("  security:", 1)[1]
        prefix, grant = example.split("        native:", 1)
        domains = {"karabakom.example": ["native"], "cross-domain": ["manufacturing", "insurance"]}.get(mode, [mode])
        lock = installation / "karabakom.lock.json"
        accepted = lock.read_bytes()
        with config.open("a") as out:
            out.write("  security:" + prefix)
            for domain in domains:
                out.write("        " + domain + ":" + grant.replace("native", domain))
        security = ROOT / "libraries/karabakom-security"
        security_report = next((security / "target/surefire-reports").glob("TEST-*.xml"))
        tested = ET.parse(security_report).find(".//property[@name='java.class.path']").get("value")
        nimbus = next(Path(p) for p in tested.split(os.pathsep) if Path(p).name.startswith("nimbus-jose-jwt-"))
        slf4j = next(p for p in runtime if p.name.startswith("slf4j-api-"))
        run([artifact(security), artifact(setup), yaml, slf4j, nimbus], HERE / "SecurityCheck.java", config, *domains)
        cli([base[1], *(artifact(native.with_name(native.name + "-" + family)) for family in cases[mode][0]),
             *([sector_insurance_jar] if options.sector_contracts_only and mode == "insurance" else [])],
            "verify", installation)
        assert lock.read_bytes() == accepted
        if options.sector_contracts_only:
            namespace = f"urn:fixture:{mode}:qualification:"
            catalog_grant = "urn:karabakom:catalog:namespace:" + hashlib.sha256(namespace.encode()).hexdigest()
            steward = "        steward: " + json.dumps({"permissions": ["registry:read", "registry:declaration"],
                "resources": [catalog_grant, "urn:karabakom:catalog:standard-read"]}) + "\n"
            config.write_text(config.read_text().replace("      providers:", "      operators:\n" + steward + "      providers:", 1))
            catalog_cp = with_server([artifact(REGISTRY), artifact(security), nimbus, *jars])
            credential = subprocess.check_output([java, "-Dqualification.issuer=https://identity.example.org/machines",
                "-Dqualification.audience=karabakom", "-cp", os.pathsep.join(map(str, catalog_cp)),
                HERE / "discovery/ProofCredentials.java", installation / "public-keys.json",
                "steward", "registry:read registry:declaration"], text=True).strip()
            subprocess.run([java, "-cp", os.pathsep.join(map(str, catalog_cp)),
                HERE / "discovery/QualificationStore.java", installation, "sector-catalog:" + mode],
                input=credential + "\n", text=True, check=True)
        registration = REGISTRY
        submitters = list(domains)
        if mode == "karabakom.example":
            with config.open("a") as out:
                for domain in ["second", "third", "fourth"]:
                    out.write("        " + domain + ":" + grant.replace("native", domain))
                    submitters.append(domain)
        if options.sector_contracts_only:
            config.write_text(runtime_grant(config.read_text()))
        run(with_server([artifact(registration), artifact(ROOT / "libraries/karabakom-integration"),
                         artifact(security), nimbus, *jars]),
            HERE / "RegistrationCheck.java", *(["--sector-contracts"] if options.sector_contracts_only else []),
            installation, *submitters)
        assert lock.read_bytes() == accepted
        restart = time.perf_counter()
        run(jars[::-1], consumer, installation, "reopen", *args,
            *(["catalog"] if options.sector_contracts_only else []))
        print("PERSIST", mode, "reopenProcessMs", round(1000 * (time.perf_counter() - restart)), flush=True)
        print("PERSIST", mode, "storeBytes", sum(p.stat().st_size for p in
              (installation / "db").rglob("*") if p.is_file()), flush=True)
        if options.retain_stores is not None:
            shutil.copytree(installation, options.retain_stores / mode)
        if options.setup_persistence_only:
            continue
        registry_copy = directory / ("registry-" + mode)
        shutil.copytree(installation, registry_copy)
        registry_cp = with_server([artifact(REGISTRY), artifact(ROOT / "libraries/karabakom-integration"),
                                   artifact(security), nimbus, *jars, *registry_runtime])
        if options.native_qualification_probe:
            run(registry_cp, HERE / "RegistryCheck.java", registry_copy, "probe", *submitters)
            raise SystemExit(0)
        if mode == "karabakom.example":
            native_sdk_scenario(directory, registry_cp)
            run(registry_cp, HERE / "DiscoveryCatalogCheck.java", directory / "discovery-catalog")
        if mode == "banking":
            # Extend only the registry rehearsal copy. Preserve the accepted nine original receipts.
            extra = ["closing", "operational"]
            yaml_file = registry_copy / "karabakom.yaml"
            text = yaml_file.read_text().replace("  registration:", "".join(
                "        " + client + ":" + grant.replace("native", client) for client in extra) + "  registration:")
            yaml_file.write_text(text)
            run(registry_cp, HERE / "RegistrationCheck.java", "--extend", registry_copy, *extra)
            submitters.extend(extra)
        yaml_file = registry_copy / "karabakom.yaml"
        yaml_file.write_text(runtime_grant(yaml_file.read_text()).replace(
            "  registration:", "  runtime: {version: 1, enabled: true, registrations-per-minute: 30, heartbeats-per-minute: 60}\n  registration:"))
        # Exact projections are configured independently of the provider namespace grants.
        domain = {"karabakom.example": "native", "cross-domain": "insurance"}.get(mode, mode)
        segment = "factory" if domain == "native" else domain
        names = {
            "banking": ["principal", "service1", "role", "offering1", "contract1", "binding1", "read",
                        "field", "endpoint", "value", "key", "loanKeys", "loanCurrency", "asOf"],
            "insurance": ["policy", "service1", "role", "policyOffer1", "policyContract1", "policyBinding1"],
            "manufacturing": ["machine", "service1", "role", "machineOffer1", "machineContract1", "machineBinding1"],
            "native": ["temperature", "sampleContract1", "meanContract1"] +
                      [actor + suffix for actor in ["panel", "historian", "observer"]
                       for suffix in ["1", "Role", "Offer1", "Binding1"]]
        }[domain]
        resources = [f"urn:fixture:{domain}:intake:{segment}:{name}" for name in names]
        consumer_acl = ("      consumers:\n        investigator:\n          enabled: true\n"
                        "          permissions: ['discovery:read']\n          resources: " + json.dumps(resources) + "\n")
        for sector in set(domains) & {"native","manufacturing","insurance"}:
            segment = "factory" if sector == "native" else sector
            prefix = f"urn:fixture:{sector}:intake:{segment}:"
            scope = sorted(set(re.findall(r"^      '(urn:[^']+)': "+sector+r"$", yaml_file.read_text(), re.M)))
            scope = [identity for identity in scope if identity.startswith(prefix)]
            assert scope
            if options.sector_contracts_only:
                names = ["machine", "batch"] if sector == "manufacturing" else [
                    "policy", "coverage", "claimStatus", "undertaking"]
                scope.extend(prefix + name + suffix + ":published:meaning"
                             for name in names for suffix in ("Offer1", "Key", "Result"))
                scope.extend(f"urn:fixture:{sector}:qualification:read-{name}" for name in names)
                if sector == "manufacturing":
                    scope.append(prefix + "cargoResult:published:meaning")
                    scope.extend("urn:fixture:manufacturing:intake:factory:" + name
                                 for name in ("machine", "oneMachineAtInstant"))
                scope = sorted(set(scope))
            consumer_acl += (f"        {sector}-catalog:\n          enabled: true\n          allow-unavailable: true\n"
                             "          permissions: ['discovery:read']\n          resources: "+json.dumps(scope)+"\n")
        yaml_file.write_text(yaml_file.read_text().replace("      providers:", consumer_acl + "      providers:")
                             .replace("  runtime:", "  discovery: {version: 1, enabled: true}\n  runtime:"))
        run(registry_cp, HERE / "RegistryCheck.java", registry_copy,
            "sector-publish" if options.sector_contracts_only else "publish", *submitters)
        transfer = [java, "-Xmx3g", "-cp", os.pathsep.join(map(str, registry_cp)),
                    ROOT / "tools/storage/org/karabakom/tools/StoreTransfer.java"]
        db = registry_copy / "db"
        archive = directory / (mode + "-registry.nq")
        digest = subprocess.check_output([*transfer, "export", db, archive], text=True).strip()
        db.rename(registry_copy / "cold-original")
        subprocess.run([*transfer, "restore", db, archive, digest], check=True)
        subprocess.run([*transfer, "verify", db, archive, digest], check=True)
        run(registry_cp, HERE / "RegistryCheck.java", registry_copy,
            "sector-reopen" if options.sector_contracts_only else "reopen", *submitters)
        if options.retain_stores is not None and options.sector_contracts_only:
            shutil.copytree(registry_copy, options.retain_stores / (mode + "-published"),
                            ignore=shutil.ignore_patterns("cold-original"))
        if not options.sector_contracts_only:
            run(registry_cp, HERE / "RegistrationCheck.java", "--sdk-published", registry_copy, *submitters)
        for sector in sorted(set(domains) & {"insurance", "manufacturing"}):
            subprocess.run([sys.executable, HERE / "discovery/sector_contracts.py", registry_copy, archive, sector,
                            *(["--qualified"] if options.sector_contracts_only else []),
                            *(["--fixture-jar", sector_insurance_jar]
                              if options.sector_contracts_only and sector == "insurance" else [])],
                           cwd=ROOT, check=True)
        if options.sector_contracts_only:
            run(registry_cp, HERE / "RegistrationCheck.java", "--sector-published", registry_copy, *submitters)
        if mode == "karabakom.example":
            pins = directory / "runtime-pins"
            shutil.copytree(registry_copy, pins, ignore=shutil.ignore_patterns("cold-original"))
            run(registry_cp, HERE / "RuntimePinsCheck.java", pins)
        assert (registry_copy / "karabakom.lock.json").read_bytes() == accepted

if not options.setup_persistence_only and not options.sector_contracts_only:
    subprocess.run([sys.executable, HERE / "discovery/qualify.py"], cwd=ROOT, check=True)
