# SPDX-License-Identifier: Apache-2.0
"""Run the retained corpus through isolated original and current test adapters."""
import hashlib
import io
import json
import os
from pathlib import Path
import shutil
import subprocess
import sys
import tarfile
import tempfile

ROOT = Path(__file__).resolve().parents[3]
HERE = Path(__file__).resolve().parent
OUTPUT = Path(os.environ.get("PARITY_OUTPUT_DIR", HERE))
SOURCES = [ROOT / "tests/semantic-matching/development.json",
           ROOT / "tests/semantic-matching/held-out.json",
           ROOT / "tests/semantic-matching/comparative/independent.json"]
PRODUCTION = ["DeterministicMatching.java", "MatchingEvidence.java", "InstalledConceptIndex.java"]
ORIGINAL_PRODUCTION_SHA256 = {
    "DeterministicMatching.java": "8448772bc8cafd813a1ceeaf66d51b366c892b207c93a73ee18fd95cd4655781",
    "MatchingEvidence.java": "4327b61b0ae8db2c1f890490169d8db5e9f9b44104750b8d9d94971b21d6f17e",
    "InstalledConceptIndex.java": "fe8d88c76c640c24d94d525d91c61b6d46c63cc6be2ee18022bddcc78a113341",
}
SERVICE_DESCRIPTOR = Path("libraries/karabakom-integration/src/main/resources/META-INF/services/org.karabakom.registry.CatalogSemanticAssessment")


def sha(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def differences(left, right, path=""):
    if type(left) is not type(right):
        return [{"path": path, "original": left, "final": right}]
    if isinstance(left, dict):
        return sum(([{"path": path + "/" + k,
                      "original": left[k] if k in left else "<missing>",
                      "final": right[k] if k in right else "<missing>"}]
                    if k not in left or k not in right else differences(left[k], right[k], path + "/" + k)
                    for k in sorted(left.keys() | right.keys())), [])
    if isinstance(left, list):
        if len(left) != len(right):
            return [{"path": path + "/length", "original": len(left), "final": len(right)}]
        return sum((differences(a, b, path + "/" + str(i))
                    for i, (a, b) in enumerate(zip(left, right))), [])
    return [] if left == right else [{"path": path, "original": left, "final": right}]


def main(reference, technical=False):
    reference = reference.resolve(strict=True)
    root = ROOT.resolve(strict=True)
    if reference == root or root in reference.parents or reference in root.parents:
        raise ValueError("Reference must be an isolated directory outside the primary checkout")
    if any((parent / ".git").exists() for parent in (reference, *reference.parents)):
        raise ValueError("Reference must be an extracted source, not a working directory")
    original_source = reference / "libraries/karabakom-integration/src/main/java/org/karabakom/integration"
    for filename, expected in ORIGINAL_PRODUCTION_SHA256.items():
        if sha(original_source / filename) != expected:
            raise ValueError("Reference production source does not match e323324: " + filename)
    descriptor = reference / SERVICE_DESCRIPTOR
    if not descriptor.is_file():
        raise ValueError("Reference CatalogSemanticAssessment service descriptor is missing")
    fixtures = []
    fingerprints = {}
    sources = [Path(os.environ.get("PARITY_TECHNICAL_FIXTURE", HERE / "technical-input.json"))] if technical else SOURCES
    prefix = "technical-" if technical else ""
    for path in sources:
        rows = json.loads(path.read_text(encoding="utf-8"))
        fingerprints[str(path.relative_to(ROOT))] = sha(path)
        fixtures += rows if technical else [{k: row[k] for k in ("id", "profile", "schemas", "selector")} for row in rows]
    ids = [row["id"] for row in fixtures]
    assert len(ids) == len(set(ids)) and len(ids) == (int(os.environ.get("PARITY_TECHNICAL_COUNT", "6")) if technical else 63)
    if not technical:
        assert {row["profile"] for row in fixtures} == {"Native", "Banking", "Insurance", "Manufacturing", "Combined"}
    OUTPUT.mkdir(parents=True, exist_ok=True)
    OUTPUT.joinpath(prefix + "fixture-inventory.json").write_text(json.dumps(
        [{k: row[k] for k in ("id", "profile", "selector")} for row in fixtures], indent=2) + "\n", encoding="utf-8")
    inputs = OUTPUT / (prefix + "input.json")
    inputs.write_text(json.dumps(fixtures, separators=(",", ":")), encoding="utf-8")
    fingerprints["input"] = sha(inputs)
    # The archived production source predates packaged resource updates. Keep the
    # original Java implementation while installing the exact current resources.
    for current in list((ROOT / "libraries").rglob("src/main/resources")) + list((ROOT / "ontology").rglob("src/main/resources")):
        relative = current.relative_to(ROOT)
        destination = reference / relative
        original_services = ({p.relative_to(destination): p.read_bytes()
                              for p in (destination / "META-INF/services").rglob("*") if p.is_file()}
                             if destination.exists() else {})
        if destination.exists():
            shutil.rmtree(destination)
        shutil.copytree(current, destination)
        for service, contents in original_services.items():
            restored = destination / service
            restored.parent.mkdir(parents=True, exist_ok=True)
            restored.write_bytes(contents)
        for resource in current.rglob("*"):
            if resource.is_file():
                fingerprints["shared-resource-" + str(resource.relative_to(ROOT))] = sha(resource)
    env = os.environ.copy()
    env["JAVA_HOME"] = os.environ.get("PARITY_JAVA_HOME", str(Path.home() / ".jdks/temurin-27.0.1.0.2"))
    env["PATH"] = str(Path(env["JAVA_HOME"]) / "bin") + os.pathsep + env["PATH"]
    env["GIT_OPTIONAL_LOCKS"] = "0"
    template = (HERE / "FinalCorpusCapture.java").read_text(encoding="utf-8")
    for name, checkout, module in (("original", reference, "karabakom-integration"),
                                   ("final", ROOT, "karabakom-registry")):
        source = checkout / "libraries" / module / "src/test/java/org/karabakom/integration/CorpusCaptureTest.java"
        if name == "original":
            adapter = template.replace("import org.karabakom.engine.matching.DeterministicMatching.Trace;\n", "")
            adapter = adapter.replace("import org.karabakom.engine.matching.InstalledConceptIndex;\n", "")
            adapter = adapter.replace("import org.karabakom.persistence.*;", "import org.karabakom.persistence.*;")
            adapter = adapter.replace("new InstalledConceptIndex(new MatchingVocabularyAccess((ImportStorage) store, ignored -> true), end)",
                                      "new InstalledConceptIndex((ImportStorage) store, end, ignored -> true)")
            adapter = adapter.replace("MatchingSelectorAdapter.decide(index, contract, selector,", "DeterministicMatching.decide(index, contract, selector,")
            adapter = adapter.replace("TechnicalMatchingInput.extract(contract, node, selector).technical()",
                                      "new MatchingEvidence.Technical(contract, node, selector)")
            adapter = adapter.replace("var matchingInput = TechnicalMatchingInput.extract(contract, node.getAsJsonObject(), selector);",
                                      "var matchingInput = new MatchingEvidence.Technical(contract, node.getAsJsonObject(), selector);")
            adapter = adapter.replace("matchingInput.technical()", "matchingInput")
            adapter = adapter.replace("matchingInput.scalarOutputProperty()",
                                      "selector.target() == SemanticMappingManifest.Target.OUTPUT && path.size() == 5 && path.get(2).equals(\"outputSchema\") && path.get(3).equals(\"properties\")")
            for field in ("retrieved", "reviewable", "strongEligible", "additional", "omitted", "omittedContradictory", "evaluationLimited"):
                adapter = adapter.replace("trace." + field + "()", "trace." + field)
            adapter = adapter.replace("var trace = new Trace();", "var trace = new DeterministicMatching.Trace();")
        else:
            adapter = template
        if source.exists() and source.read_text(encoding="utf-8") != adapter:
            raise RuntimeError("Refusing to overwrite an unrelated test source: " + str(source))
        source.write_text(adapter, encoding="utf-8")
        try:
            output = OUTPUT / (prefix + name + "-results.json")
            cmd = ["mvn.cmd" if os.name == "nt" else "mvn", "-B", "-q", "-pl", "libraries/" + module, "-am",
                   "-Dtest=CorpusCaptureTest", "-Dsurefire.failIfNoSpecifiedTests=false",
                   "-Dparity.input=" + str(inputs), "-Dparity.output=" + str(output),
                   "-Dparity.config=" + str(ROOT / "config"), *( ["clean"] if name == "original" else [] ), "test"]
            subprocess.run(cmd, cwd=checkout, env=env, check=True)
            fingerprints[name + "-adapter"] = hashlib.sha256(adapter.encode()).hexdigest()
            fingerprints[name + "-result"] = sha(output)
        finally:
            source.unlink()
    original = json.loads((OUTPUT / (prefix + "original-results.json")).read_text())
    final = json.loads((OUTPUT / (prefix + "final-results.json")).read_text())
    locks = {}
    for profile in ("Native", "Banking", "Insurance", "Manufacturing", "Combined"):
        paths = [OUTPUT / (prefix + name + "-results.json-" + profile + ".lock.json") for name in ("original", "final")]
        before, after = [json.loads(path.read_text(encoding="utf-8")) for path in paths]
        assert before["resources"] == after["resources"], profile + " resource mismatch"
        assert before["compositionIdentity"] == after["compositionIdentity"], profile + " composition mismatch"
        locks[profile] = {"composition": before["compositionIdentity"], "resources": len(before["resources"])}
        for path in paths:
            path.unlink()
    original.sort(key=lambda row: ids.index(row["id"]))
    final.sort(key=lambda row: ids.index(row["id"]))
    for name, checkout in (("original", reference), ("final", ROOT)):
        for filename in PRODUCTION:
            paths = list((checkout / "libraries").rglob(filename))
            for path in paths:
                if "/src/main/" in path.as_posix():
                    fingerprints[name + "-" + str(path.relative_to(checkout))] = sha(path)
    report = {"fixtureIds": ids, "cases": len(ids), "profiles": sorted({r["profile"] for r in fixtures}),
              "profileCounts": {profile: sum(r["profile"] == profile for r in fixtures) for profile in locks},
              "installations": locks,
              "originalCount": len(original), "finalCount": len(final), "fingerprints": fingerprints,
              "mismatches": differences(original, final)}
    report["mismatchCount"] = len(report["mismatches"])
    (OUTPUT / (prefix + "comparison.json")).write_text(json.dumps(report, indent=2) + "\n", encoding="utf-8")
    print("cases", len(ids), "original", len(original), "final", len(final), "mismatches", report["mismatchCount"])
    return bool(report["mismatchCount"] or len(original) != len(ids) or len(final) != len(ids))


if __name__ == "__main__":
    technical = "--technical" in sys.argv[1:]
    args = [arg for arg in sys.argv[1:] if arg != "--technical"]
    if len(args) > 1:
        sys.exit("usage: python -B tests/semantic-matching/parity/replay.py [--technical] [ISOLATED_ORIGINAL_SOURCE]")
    if args:
        sys.exit(main(Path(args[0]), technical))
    with tempfile.TemporaryDirectory(prefix="karabakom-ar2-reference-") as temporary:
        archive = subprocess.run(["git", "--no-optional-locks", "archive", "e32332490c10786e3c007845960af010067aa58e"],
                                 cwd=ROOT, check=True, stdout=subprocess.PIPE).stdout
        with tarfile.open(fileobj=io.BytesIO(archive)) as tar:
            tar.extractall(temporary, filter="data")
        sys.exit(main(Path(temporary), technical))
