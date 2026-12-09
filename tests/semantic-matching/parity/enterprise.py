# SPDX-License-Identifier: Apache-2.0
"""Capture original and final governed catalog assessments in isolated installations."""
import hashlib
import io
import json
import os
import re
from pathlib import Path
import shutil
import subprocess
import sys
import tarfile
import tempfile

from replay import ROOT, HERE, SERVICE_DESCRIPTOR, ORIGINAL_PRODUCTION_SHA256, differences, sha
OUTPUT = Path(os.environ.get("PARITY_OUTPUT_DIR", HERE))

ORIGINAL = "e32332490c10786e3c007845960af010067aa58e"
ASSESSMENT = Path("libraries/karabakom-integration/src/main/java/org/karabakom/integration/EnglishCatalogAssessment.java")
ORIGINAL_BOUNDARIES = {
    "libraries/karabakom-registry/src/main/java/org/karabakom/registry/EnterpriseSemanticCatalog.java":
        "d1e0d371ceb61081cadc0ad0f1bdb09b000cd458f616581de399f843238daf45",
    "libraries/karabakom-persistence/src/main/java/org/karabakom/persistence/Tdb2KnowledgeStore.java":
        "a72e4d189515d3311972b9158c13974a53324d0fe58c690aca3cc531a036b81c",
}


def capture(reference, history=False):
    OUTPUT.mkdir(parents=True, exist_ok=True)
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
    for filename in ORIGINAL_PRODUCTION_SHA256:
        path = Path("libraries/karabakom-integration/src/main/java/org/karabakom/integration") / filename
        fingerprints["original-" + filename] = sha(reference / path)
    for path in ("libraries/karabakom-engine/src/main/java/org/karabakom/engine/matching/DeterministicMatching.java",
                 "libraries/karabakom-engine/src/main/java/org/karabakom/engine/matching/InstalledConceptIndex.java",
                 "libraries/karabakom-integration/src/main/java/org/karabakom/integration/TechnicalMatchingInput.java",
                 "libraries/karabakom-registry/src/main/java/org/karabakom/registry/EnglishCatalogAssessment.java"):
        fingerprints["final-" + path] = sha(ROOT / path)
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
            adapter = re.sub(r"\s*// FINAL_EVALUATION_BEGIN.*?// FINAL_EVALUATION_END",
                             "", adapter, flags=re.DOTALL)
        if source.exists():
            raise RuntimeError("Refusing to overwrite test source " + str(source))
        source.parent.mkdir(parents=True, exist_ok=True)
        source.write_text(adapter, encoding="utf-8")
        try:
            prefix = "enterprise-history-" if history else "enterprise-"
            output = OUTPUT / (prefix + name + "-results.json")
            output.unlink(missing_ok=True)
            command = ["mvn.cmd" if os.name == "nt" else "mvn", "-B", "-q", "-pl", "libraries/" + module,
                       "-am", "-Dtest=EnterpriseCaptureTest", "-Dsurefire.failIfNoSpecifiedTests=false",
                       "-Dparity.output=" + str(output),
                       *(["-Dparity.history=true"] if history else []),
                       *(["clean"] if name == "original" else []), "test"]
            subprocess.run(command, cwd=checkout, env=env, check=True)
            fingerprints[name + "-adapter"] = hashlib.sha256(adapter.encode()).hexdigest()
            fingerprints[name + "-result"] = sha(output)
        finally:
            source.unlink()
    prefix = "enterprise-history-" if history else "enterprise-"
    before = json.loads((OUTPUT / (prefix + "original-results.json")).read_text(encoding="utf-8"))
    after = json.loads((OUTPUT / (prefix + "final-results.json")).read_text(encoding="utf-8"))
    if history:
        return compare_history(before, after, fingerprints)
    ids = [kind + "-" + str(length) for kind in ("OWL_CLASS", "SKOS_CONCEPT", "CAPABILITY")
           for length in (511, 512, 513, 1024)] + ["missing-standard-read",
                                                "unavailable-relationship-target", "stale-expected-snapshot"]
    (OUTPUT / "enterprise-fixture-inventory.json").write_text(json.dumps(ids, indent=2) + "\n", encoding="utf-8")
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
                scopes = row["assessment"]["actor"]["scopes"]
                if len(scopes) != len(set(scopes)):
                    raise ValueError("Duplicate actor scope in assessment")
                row["assessment"]["actor"]["scopes"] = sorted(scopes)
    mismatch = differences(before, after)
    report = {"cases": len(ids), "fixtureIds": ids, "originalCount": len(before),
              "finalCount": len(after), "fingerprints": fingerprints,
              "snapshotCorrespondence": "one validated initial store snapshot per installation",
              "mismatchCount": len(mismatch), "mismatches": mismatch}
    (OUTPUT / "enterprise-comparison.json").write_text(json.dumps(report, indent=2) + "\n", encoding="utf-8")
    print("enterprise cases", len(ids), "mismatches", len(mismatch))
    return bool(mismatch)


def compare_history(before, after, fingerprints):
    ids = ["initial", "admitted", "rejected", "successor", "alternative",
           "restricted", "authorized-hidden", "unauthorized", "retired", "unmatched",
           "owl-active", "skos-active", "owl-retired", "withdrawn"]
    (OUTPUT / "enterprise-history-fixture-inventory.json").write_text(
        json.dumps(ids, indent=2) + "\n", encoding="utf-8")
    correspondence = {"snapshots": [], "revisions": []}
    neutral = after[7].pop("neutralEvaluation", None)
    if neutral is None or neutral["vocabularySnapshot"] != after[7]["snapshot"]:
        raise ValueError("Final neutral Evaluation did not retain the exact active snapshot")
    if (len(neutral["decisions"]) != 1 or neutral["decisions"][0]["proposals"]
            or neutral["decisions"][0]["rejected"]
            or neutral["decisions"][0]["outcome"] != "UNMATCHED"):
        raise ValueError("Final neutral unmatched Evaluation returned candidates")
    for name, rows in (("original", before), ("final", after)):
        if [row["id"] for row in rows] != ids:
            raise ValueError(name + " history fixture inventory differs")
        seen = set()
        for row in rows:
            snapshot = row["snapshot"]
            if row.get("previous") is not None and row["previous"] not in seen:
                raise ValueError(name + " snapshot parent is absent")
            if row.get("assessment", {}).get("snapshot", snapshot) != snapshot:
                raise ValueError(name + " assessment snapshot differs")
            if row["id"] in ("rejected", "alternative", "authorized-hidden", "unauthorized", "unmatched"):
                predecessor = rows[ids.index(row["id"]) - 1]
                if row["snapshot"] != predecessor["snapshot"]:
                    raise ValueError(name + " nonmutating transition changed catalog state")
            if set(row["active"]) & set(row["historical"]):
                raise ValueError(name + " overlapping active and historical graphs")
            if row.get("revision") and row["revision"] not in row["active"] + row["historical"]:
                raise ValueError(name + " revision absent from membership")
            seen.add(snapshot)
        if rows[3]["revision"] == rows[1]["revision"]:
            raise ValueError(name + " successor reused predecessor graph")
        if rows[1]["revision"] not in rows[3]["historical"]:
            raise ValueError(name + " predecessor is not historical")
        if rows[3]["revision"] not in rows[3]["active"]:
            raise ValueError(name + " successor is not active")
    for initial, final in zip(before, after):
        if initial["id"] != final["id"]:
            raise ValueError("history identity mismatch")
        correspondence["snapshots"].append({"state": initial["id"],
            "original": initial["snapshot"], "final": final["snapshot"]})
        if initial.get("revision") and final.get("revision"):
            if (initial.get("canonical"), initial.get("revisionContent")) != (
                    final.get("canonical"), final.get("revisionContent")):
                raise ValueError("revision semantic content differs at " + initial["id"])
            correspondence["revisions"].append({"state": initial["id"],
                "canonical": initial["canonical"], "content": initial["revisionContent"],
                "original": initial["revision"], "final": final["revision"]})
    if {row["composition"] for row in before} != {row["composition"] for row in after}:
        raise ValueError("ontology composition identities differ")
    snapshot_names = {row["snapshot"]: "snapshot:" + row["id"] for row in before}
    final_snapshots = {row["snapshot"]: "snapshot:" + row["id"] for row in after}
    revision_names = {row["revision"]: "revision:" + row["id"] for row in before if row.get("revision")}
    final_revisions = {row["revision"]: "revision:" + row["id"] for row in after if row.get("revision")}
    def normalized(value, mapping):
        if isinstance(value, dict):
            result = {key: normalized(item, mapping) for key, item in value.items() if key != "expires"}
            for key in ("scopes", "authorizedGrants"):
                if key in result:
                    result[key] = sorted(result[key])
            return result
        if isinstance(value, list):
            return [normalized(item, mapping) for item in value]
        return mapping.get(value, value) if isinstance(value, str) else value
    left = normalized(before, snapshot_names | revision_names)
    right = normalized(after, final_snapshots | final_revisions)
    mismatch = differences(left, right)
    report = {"cases": len(ids), "fixtureIds": ids, "fingerprints": fingerprints,
              "correspondence": correspondence,
              "neutralEvaluation": neutral,
              "originalCompositions": sorted({row["composition"] for row in before}),
              "finalCompositions": sorted({row["composition"] for row in after}),
              "mismatchCount": len(mismatch), "mismatches": mismatch}
    (OUTPUT / "enterprise-history-comparison.json").write_text(
        json.dumps(report, indent=2) + "\n", encoding="utf-8")
    print("enterprise history cases", len(ids), "mismatches", len(mismatch))
    return bool(mismatch)


if __name__ == "__main__":
    history = "--history" in sys.argv
    arguments = [arg for arg in sys.argv[1:] if arg != "--history"]
    if len(arguments) > 1:
        sys.exit("usage: enterprise.py [--history] [ISOLATED_ORIGINAL_SOURCE]")
    if arguments:
        sys.exit(capture(Path(arguments[0]), history))
    with tempfile.TemporaryDirectory(prefix="karabakom-ar2-enterprise-") as temporary:
        archive = subprocess.run(["git", "--no-optional-locks", "archive", ORIGINAL], cwd=ROOT,
                                 check=True, stdout=subprocess.PIPE).stdout
        with tarfile.open(fileobj=io.BytesIO(archive)) as tar:
            tar.extractall(temporary, filter="data")
        sys.exit(capture(Path(temporary), history))
