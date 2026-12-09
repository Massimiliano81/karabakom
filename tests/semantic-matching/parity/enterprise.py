# SPDX-License-Identifier: Apache-2.0
"""Capture original and final governed catalog assessments in isolated installations."""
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

from replay import ROOT, HERE, SERVICE_DESCRIPTOR, ORIGINAL_PRODUCTION_SHA256, differences, sha

ORIGINAL = "e32332490c10786e3c007845960af010067aa58e"
ASSESSMENT = Path("libraries/karabakom-integration/src/main/java/org/karabakom/integration/EnglishCatalogAssessment.java")
ORIGINAL_BOUNDARIES = {
    "libraries/karabakom-registry/src/main/java/org/karabakom/registry/EnterpriseSemanticCatalog.java":
        "d1e0d371ceb61081cadc0ad0f1bdb09b000cd458f616581de399f843238daf45",
    "libraries/karabakom-persistence/src/main/java/org/karabakom/persistence/Tdb2KnowledgeStore.java":
        "a72e4d189515d3311972b9158c13974a53324d0fe58c690aca3cc531a036b81c",
}


def capture(reference):
    reference = reference.resolve(strict=True)
    root = ROOT.resolve(strict=True)
    if reference == root or root in reference.parents or reference in root.parents:
        raise ValueError("Reference must be an isolated extracted source")
    if any((parent / ".git").exists() for parent in (reference, *reference.parents)):
        raise ValueError("Reference must not be a working directory")
    if sha(reference / ASSESSMENT).upper() != "9A0BC7852C3BA4442ECCD3692B3B364516314D08EA9EFB17B024F78C0507F513":
        raise ValueError("Original assessment fingerprint differs")
    for filename, expected in ORIGINAL_PRODUCTION_SHA256.items():
        path = reference / "libraries/karabakom-integration/src/main/java/org/karabakom/integration" / filename
        if sha(path) != expected:
            raise ValueError("Original matching source differs: " + filename)
    for path, expected in ORIGINAL_BOUNDARIES.items():
        if sha(reference / path) != expected:
            raise ValueError("Original governance or persistence source differs: " + path)
    if not (reference / SERVICE_DESCRIPTOR).is_file():
        raise ValueError("Original assessment provider descriptor missing")
    fingerprints = {"original-assessment": sha(reference / ASSESSMENT),
                    "fixture": sha(HERE / "EnterpriseCapture.java")}
    for path in ORIGINAL_BOUNDARIES:
        fingerprints["original-" + path] = sha(reference / path)
        fingerprints["final-" + path] = sha(ROOT / path)
    fingerprints["original-service-descriptor"] = sha(reference / SERVICE_DESCRIPTOR)
    # Ontology compositions are shared; retain every original implementation-owned resource.
    for current in (ROOT / "ontology").rglob("src/main/resources"):
        destination = reference / current.relative_to(ROOT)
        if destination.exists():
            shutil.rmtree(destination)
        shutil.copytree(current, destination)
    env = os.environ.copy()
    env["JAVA_HOME"] = os.environ.get("PARITY_JAVA_HOME", str(Path.home() / ".jdks/temurin-27.0.1.0.2"))
    env["PATH"] = str(Path(env["JAVA_HOME"]) / "bin") + os.pathsep + env["PATH"]
    env["GIT_OPTIONAL_LOCKS"] = "0"
    for name, checkout, module in (("original", reference, "karabakom-integration"),
                                   ("final", ROOT, "karabakom-registry")):
        source = checkout / "libraries" / module / "src/test/java/org/karabakom/registry/EnterpriseCaptureTest.java"
        adapter = (HERE / "EnterpriseCapture.java").read_text(encoding="utf-8")
        if name == "original":
            adapter = adapter.replace("import com.google.gson.Gson;",
                                      "import org.karabakom.integration.EnglishCatalogAssessment;\nimport com.google.gson.Gson;")
        if source.exists():
            raise RuntimeError("Refusing to overwrite test source " + str(source))
        source.parent.mkdir(parents=True, exist_ok=True)
        source.write_text(adapter, encoding="utf-8")
        try:
            output = HERE / ("enterprise-" + name + "-results.json")
            output.unlink(missing_ok=True)
            command = ["mvn.cmd" if os.name == "nt" else "mvn", "-B", "-q", "-pl", "libraries/" + module,
                       "-am", "-Dtest=EnterpriseCaptureTest", "-Dsurefire.failIfNoSpecifiedTests=false",
                       "-Dparity.output=" + str(output), *(["clean"] if name == "original" else []), "test"]
            subprocess.run(command, cwd=checkout, env=env, check=True)
            fingerprints[name + "-adapter"] = hashlib.sha256(adapter.encode()).hexdigest()
            fingerprints[name + "-result"] = sha(output)
        finally:
            source.unlink()
    before = json.loads((HERE / "enterprise-original-results.json").read_text(encoding="utf-8"))
    after = json.loads((HERE / "enterprise-final-results.json").read_text(encoding="utf-8"))
    ids = [kind + "-" + str(length) for kind in ("OWL_CLASS", "SKOS_CONCEPT", "CAPABILITY")
           for length in (511, 512, 513, 1024)] + ["missing-standard-read",
                                                "unavailable-relationship-target", "stale-expected-snapshot"]
    (HERE / "enterprise-fixture-inventory.json").write_text(json.dumps(ids, indent=2) + "\n", encoding="utf-8")
    for name, rows in (("original", before), ("final", after)):
        actual = [row["id"] for row in rows]
        if len(actual) != len(ids) or set(actual) != set(ids) or len(actual) != len(set(actual)):
            raise ValueError(name + " fixture inventory incomplete or duplicated")
        snapshots = {row["localSnapshot"] for row in rows}
        if len(snapshots) != 1 or any(row.get("assessment", {}).get("snapshot", row["localSnapshot"])
                                    != row["localSnapshot"] for row in rows):
            raise ValueError(name + " local assessment snapshot mismatch")
    # Each installation independently generates its one baseline snapshot. The
    # output inventories retain the raw UUID; compare only after binding checks.
    for rows in (before, after):
        for row in rows:
            snapshot = row["localSnapshot"]
            row["localSnapshot"] = "baseline"
            if "assessment" in row:
                row["assessment"]["snapshot"] = "baseline"
                # The JWT expiry is generated at capture time. Preserve and compare
                # principal identity, audience, scopes and subject.
                row["assessment"]["actor"].pop("expires", None)
    mismatch = differences(before, after)
    report = {"cases": len(ids), "fixtureIds": ids, "originalCount": len(before),
              "finalCount": len(after), "fingerprints": fingerprints,
              "snapshotCorrespondence": "one validated initial store snapshot per installation",
              "mismatchCount": len(mismatch), "mismatches": mismatch}
    (HERE / "enterprise-comparison.json").write_text(json.dumps(report, indent=2) + "\n", encoding="utf-8")
    print("enterprise cases", len(ids), "mismatches", len(mismatch))
    return bool(mismatch)


if __name__ == "__main__":
    if len(sys.argv) > 2:
        sys.exit("usage: enterprise.py [ISOLATED_ORIGINAL_SOURCE]")
    if len(sys.argv) == 2:
        sys.exit(capture(Path(sys.argv[1])))
    with tempfile.TemporaryDirectory(prefix="karabakom-ar2-enterprise-") as temporary:
        archive = subprocess.run(["git", "--no-optional-locks", "archive", ORIGINAL], cwd=ROOT,
                                 check=True, stdout=subprocess.PIPE).stdout
        with tarfile.open(fileobj=io.BytesIO(archive)) as tar:
            tar.extractall(temporary, filter="data")
        sys.exit(capture(Path(temporary)))
