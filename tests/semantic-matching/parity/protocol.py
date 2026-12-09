# SPDX-License-Identifier: Apache-2.0
"""Paired production protocol normalization and downstream matching capture."""
import hashlib
import io
import json
import os
from pathlib import Path
import shutil
import subprocess
import tarfile
import tempfile
import sys

from replay import ROOT, HERE, SERVICE_DESCRIPTOR, ORIGINAL_PRODUCTION_SHA256, differences, sha

REFERENCE = "e32332490c10786e3c007845960af010067aa58e"
ADAPTERS = ("IntegrationAdapter.java", "OpenApiAdapter.java", "McpCatalogAdapter.java",
            "A2aCardAdapter.java", "TechnicalMetadata.java", "MappingTarget.java")
TESTS = ("OpenApiAdapterTest.java", "McpCatalogAdapterTest.java", "A2aCardAdapterTest.java")
MAIN = Path("libraries/karabakom-integration/src/main/java/org/karabakom/integration")
TEST = Path("libraries/karabakom-integration/src/test/java/org/karabakom/integration")


def run(reference, operational=False):
    default_dir = HERE / ("e2b-operational" if operational else "e2b-protocol")
    output_dir = Path(os.environ.get("PARITY_OUTPUT_DIR", default_dir)).resolve()
    output_dir.mkdir(exist_ok=True)
    reference = reference.resolve(strict=True)
    if reference == ROOT or ROOT in reference.parents or reference in ROOT.parents:
        raise ValueError("Original source must be isolated")
    fingerprints = {}
    for filename, expected in ORIGINAL_PRODUCTION_SHA256.items():
        if sha(reference / MAIN / filename) != expected:
            raise ValueError("Wrong original matcher source: " + filename)
    for filename in ADAPTERS:
        original, final = reference / MAIN / filename, ROOT / MAIN / filename
        fingerprints["original-" + filename] = sha(original)
        fingerprints["final-" + filename] = sha(final)
        # AR.3 extends Integration's technical projection. Retain both source
        # fingerprints; the captured observable results are compared below.
    if not (reference / SERVICE_DESCRIPTOR).is_file():
        raise ValueError("Original service descriptor missing")
    for current in list((ROOT / "libraries").rglob("src/main/resources")) + list((ROOT / "ontology").rglob("src/main/resources")):
        destination = reference / current.relative_to(ROOT)
        services = ({p.relative_to(destination): p.read_bytes()
                     for p in (destination / "META-INF/services").rglob("*") if p.is_file()}
                    if destination.exists() else {})
        if destination.exists():
            shutil.rmtree(destination)
        shutil.copytree(current, destination)
        for path, content in services.items():
            target = destination / path
            target.parent.mkdir(parents=True, exist_ok=True)
            target.write_bytes(content)
    env = os.environ.copy()
    env["JAVA_HOME"] = os.environ.get("PARITY_JAVA_HOME", str(Path.home() / ".jdks/temurin-27.0.1.0.2"))
    env["PATH"] = str(Path(env["JAVA_HOME"]) / "bin") + os.pathsep + env["PATH"]
    env["GIT_OPTIONAL_LOCKS"] = "0"
    template = (HERE / ("OperationalCapture.java" if operational else "ProtocolCapture.java")).read_text(encoding="utf-8")
    for name, checkout, module in (("original", reference, "karabakom-integration"),
                                   ("final", ROOT, "karabakom-registry")):
        test_dir = TEST if name == "original" else Path("libraries/karabakom-registry/src/test/java/org/karabakom/integration")
        source = checkout / test_dir / ("OperationalCaptureTest.java" if operational else "ProtocolCaptureTest.java")
        if source.exists():
            raise ValueError("Capture source already exists: " + str(source))
        temporary_helpers = []
        adapter = template
        if name == "original":
            adapter = adapter.replace("import org.karabakom.engine.matching.DeterministicMatching.Trace;\n", "")
            adapter = adapter.replace("import org.karabakom.engine.matching.InstalledConceptIndex;\n", "")
            adapter = adapter.replace("new InstalledConceptIndex(new MatchingVocabularyAccess((ImportStorage) store, ignored -> true), end)",
                                      "new InstalledConceptIndex((ImportStorage) store, end, ignored -> true)")
            adapter = adapter.replace("MatchingSelectorAdapter.decide(index, contract, selector,",
                                      "DeterministicMatching.decide(index, contract, selector,")
            if operational:
                adapter = adapter.replace("new InstalledConceptIndex(\n                        new MatchingVocabularyAccess((ImportStorage) store, ignored -> true), System.nanoTime() - 1)",
                                          "new InstalledConceptIndex((ImportStorage) store, System.nanoTime() - 1, ignored -> true)")
                adapter = adapter.replace("var inputs = selectors.stream().map(s -> TechnicalMatchingInput.extract(contract,\n                MappingTarget.resolve(contract, s).getAsJsonObject(), s)).toList();\n        var evaluated = org.karabakom.engine.matching.DeterministicMatching.evaluate(index, inputs, end);",
                                          "var evaluated = DeterministicMatching.evaluate(store, contract, selectors, ignored -> true);")
                adapter = adapter.replace("return TechnicalMatchingInput.extract(contract, node, selector).technical();",
                                          "return new MatchingEvidence.Technical(contract, node, selector);")
                adapter = adapter.replace("MatchingSelectorAdapter.decide(index, contract, selector, end, new long[1]);",
                                          "DeterministicMatching.decide(index, contract, selector, end, new long[1]);")
            else:
                for field in ("retrieved", "reviewable", "strongEligible", "additional", "omitted", "omittedContradictory", "evaluationLimited"):
                    adapter = adapter.replace("trace." + field + "()", "trace." + field)
                adapter = adapter.replace("new Trace()", "new DeterministicMatching.Trace()")
                for filename in TESTS:
                    target = checkout / TEST / filename
                    target.write_bytes((ROOT / TEST / filename).read_bytes())
        if name == "final" and not operational:
            helpers = [checkout / test_dir / filename
                       for filename in (*TESTS, "AcquisitionTest.java", "SyntheticAdapter.java")]
            if any(target.exists() for target in helpers):
                raise ValueError("Temporary helper already exists")
            for filename in (*TESTS, "AcquisitionTest.java", "SyntheticAdapter.java"):
                target = checkout / test_dir / filename
                target.write_bytes((ROOT / TEST / filename).read_bytes())
                temporary_helpers.append(target)
        source.write_text(adapter, encoding="utf-8")
        fingerprints[name + "-capture"] = hashlib.sha256(adapter.encode()).hexdigest()
        try:
            result = output_dir / (name + "-results.json")
            cmd = ["mvn.cmd" if os.name == "nt" else "mvn", "-B", "-q", "-pl", "libraries/" + module, "-am",
                   "-Dtest=" + ("OperationalCaptureTest" if operational else "ProtocolCaptureTest"), "-Dsurefire.failIfNoSpecifiedTests=false",
                   "-Dparity.output=" + str(result), "-Dparity.config=" + str(ROOT / "config"),
                   *(["clean"] if name == "original" else []), "test"]
            subprocess.run(cmd, cwd=checkout, env=env, check=True)
            fingerprints[name + "-result"] = sha(result)
        finally:
            source.unlink()
            for helper in temporary_helpers:
                helper.unlink()
    original = json.loads((output_dir / "original-results.json").read_text(encoding="utf-8"))
    final = json.loads((output_dir / "final-results.json").read_text(encoding="utf-8"))
    report = {"cases": len(original), "originalCount": len(original), "finalCount": len(final),
              "fingerprints": fingerprints, "mismatches": differences(original, final)}
    if not operational:
        report["matchingDecisions"] = sum(len(x["matching"]) for x in original)
    report["mismatchCount"] = len(report["mismatches"])
    (output_dir / "comparison.json").write_text(json.dumps(report, indent=2) + "\n", encoding="utf-8")
    print("operational" if operational else "protocol", "cases", len(original), "mismatches", report["mismatchCount"])
    return report["mismatchCount"] != 0


if __name__ == "__main__":
    with tempfile.TemporaryDirectory(prefix="karabakom-ar2-protocol-") as temporary:
        archive = subprocess.run(["git", "--no-optional-locks", "archive", REFERENCE],
                                 cwd=ROOT, check=True, stdout=subprocess.PIPE).stdout
        with tarfile.open(fileobj=io.BytesIO(archive)) as tar:
            tar.extractall(temporary, filter="data")
        raise SystemExit(run(Path(temporary), "--operational" in sys.argv[1:]))
