"""Run after the offline reactor verify, using the same JDK and its resolved libraries."""
import os
import json
from pathlib import Path
import subprocess
import tempfile
import xml.etree.ElementTree as ET
import zipfile

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
ENGINE = ROOT / "libraries/karabakom-engine"
REPORT = next((ENGINE / "target/surefire-reports").glob("TEST-*.xml"))
classpath = ET.parse(REPORT).find(".//property[@name='java.class.path']").get("value")
libraries = [Path(p) for p in classpath.split(os.pathsep)
             if Path(p).suffix == ".jar" and not Path(p).name.startswith("karabakom-")]
runtime = [p for p in libraries if not p.name.startswith(("junit-", "opentest4j-", "apiguardian-"))]
java = Path(os.environ["JAVA_HOME"]) / "bin/java"


def artifact(module):
    return next((module / "target").glob(module.name + "-*.jar"))


def run(paths, main, *args):
    subprocess.run([java, "-Xmx3g", "-cp", os.pathsep.join(map(str, paths)), main, *args], check=True)


with tempfile.TemporaryDirectory() as work:
    directory = Path(work)
    native = ROOT / "ontology/karabakom-ontology"
    base = [artifact(ENGINE), artifact(native)]
    packaged = {}
    for module in native.parent.glob("karabakom-ontology*"):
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
    cases = {"karabakom.example": ([], 8, 8, 829), "financial": (["fibo", "omg"], 194, 12, 155484),
             "bian": (["bian"], 16, 12, 10266), "manufacturing": (["omg"], 13, 9, 1364),
             "banking": (["fibo", "bian", "omg", "banking-alignments"], 202, 17, 164985)}
    subprocess.run([java.with_name("javac"), "-cp", os.pathsep.join(map(str, [*base, *runtime])),
                    "-d", directory, HERE / "CompositionCheck.java",
                    ENGINE / "src/test/java/org/karabakom/example/LoanExample.java"], check=True)
    for mode, (families, documents, graphs, quads) in cases.items():
        installation = directory / ("setup-" + mode)
        installation.mkdir()
        (installation / "karabakom.yaml").write_bytes((ROOT / "config" / (mode + ".yaml")).read_bytes())
        jars = [artifact(setup), *base,
                *(artifact(native.with_name(native.name + "-" + family)) for family in families)]
        for order, action in [(jars, "apply"), (jars[::-1], "verify")]:
            run([directory, *order, yaml, *runtime], HERE / "SetupCheck.java", installation, action,
                str(documents), str(graphs), str(quads))

    def cli(jars, command, folder, diagnostic=None):
        cp = [artifact(setup), base[0], *jars, yaml, *runtime]
        result = subprocess.run([java, "-cp", os.pathsep.join(map(str, cp)), "org.karabakom.setup.Setup",
                                 command, "--config-dir", folder], capture_output=True, text=True)
        if diagnostic is None:
            assert result.returncode == 0, result.stderr
        else:
            assert result.returncode != 0 and diagnostic in result.stderr, result.stderr
        return result.stdout

    first = directory / "setup-karabakom.example"
    for command in ["list", "plan", "validate", "apply", "show", "verify"]:
        cli([base[1]], command, first)
    original = (first / "karabakom.lock.json").read_bytes()
    all_distributions = [artifact(module) for module in native.parent.glob("karabakom-ontology*")]
    cli(all_distributions, "verify", first)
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
    root_path = "ontologies/karabakom-native.ttl"
    for label, path, change, error in [
        ("edited", root_path, lambda b: b + b"\n", "differs from accepted"),
        ("identity", root_path, lambda b: b.replace(b"ontology/native/", b"ontology/other/"), "Wrong ontology identity"),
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
    cli([corrupt], "apply", first, "SHA-256 mismatch")
    assert (first / "karabakom.lock.json").read_bytes() == original
    fibo = artifact(native.with_name(native.name + "-fibo"))
    cli([base[1], fibo], "verify", directory / "setup-financial", "Missing local distribution omg")
    cli([base[1]], "verify", directory / "setup-financial", "Missing local distribution fibo")
    align = artifact(native.with_name(native.name + "-banking-alignments"))
    (first / "karabakom.yaml").write_text("karabakom: {setup: {version: 1, alignments: {banking: {}}}}")
    cli([base[1], align], "apply", first, "requires explicit selections")
    assert (first / "karabakom.lock.json").read_bytes() == original
