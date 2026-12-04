# SPDX-License-Identifier: Apache-2.0
"""Evaluate frozen independent scenarios. Run with first and reopened JSON arrays."""
import hashlib
import json
from pathlib import Path
import sys

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parent))
import score


def main():
    frozen = json.loads((HERE / "freeze.json").read_bytes())
    for name in ("independent.json", "methodology.md", "evaluate.py", "../score.py"):
        if hashlib.sha256((HERE / name).read_bytes()).hexdigest() != frozen["files"][name]:
            raise ValueError("Frozen input changed: " + name)
    rows = json.loads((HERE / "independent.json").read_bytes())
    ids = {r["id"] for r in rows}
    first, repeat = (score.load_results(Path(arg), ids) for arg in sys.argv[1:])
    positive = [r for r in rows if r["expected"]["kind"] in {"ONE", "MULTIPLE_ACCEPTABLE"}]
    changes = sorted(k for k in ids if score.substantive(first[k]) != score.substantive(repeat[k]))
    overall = score.summarize(rows, first)
    domains = {d: score.summarize([r for r in rows if r["profile"] == d], first)
               for d in sorted({r["profile"] for r in rows})}
    overall["correctStrongCoverage"] = score.fraction(overall["strongPrecision"]["count"], overall["eligible"])
    traces = {}
    for stage in ("retrieved", "reviewable", "strongEligible"):
        if all(stage in first[r["id"]] for r in positive):
            found = sum(bool({score.identity(c) for c in r["expected"]["acceptable"]} &
                             {score.identity(c) for c in first[r["id"]][stage]}) for r in positive)
            traces[stage] = score.fraction(found, len(positive))
        else:
            traces[stage] = None
    unsafe = [r["id"] for r in rows if r["sentinel"] and first[r["id"]]["outcome"] == "STRONG_EVIDENCE"]
    hidden = [r["id"] for r in rows if r["expected"]["kind"] == "UNSUPPORTED"
              and first[r["id"]]["outcome"] != "UNSUPPORTED"]
    decisive = [r for r in rows if r["expected"]["forbiddenStrong"]]
    decisions = []
    for r in decisive:
        actual = first[r["id"]]
        forbidden = {score.identity(c) for c in r["expected"]["forbiddenStrong"]}
        top = actual["candidates"][:1] if actual["outcome"] == "STRONG_EVIDENCE" else []
        decisions.append(dict(id=r["id"], scenario=r["expected"]["scenario"],
                              unsafe=any(score.identity(c) in forbidden for c in top),
                              outcome=actual["outcome"], rejected=actual.get("rejected")))
    utility = {
        "eachEnterpriseDomain": all(domains[d]["strongPrecision"]["count"] >= 1
                                    for d in ("Banking", "Insurance", "Manufacturing")),
        "strongPositiveCoverage": 3 * overall["strongPrecision"]["count"] >= len(positive),
        "proposalPrecision": (overall["proposedPrecision"]["percent"] or 0) >= 55,
        "retrievedTargetRecall": traces["retrieved"] is not None and traces["retrieved"]["percent"] >= 75,
        "topFiveRecall": overall["top5TargetRecall"]["percent"] >= 70,
        "ambiguityDetection": overall["ambiguityDetection"]["percent"] >= 60,
        "unmatchedRecall": overall["unmatchedRecall"]["percent"] >= 50,
        "noIncorrectStrong": overall["incorrectStrong"]["count"] == 0,
    }
    safety = not (changes or unsafe or hidden or any(r["unsafe"] for r in decisions))
    gate = "FAIL" if not safety or not overall["strongPrecision"]["count"] else (
        "PASS" if all(utility.values()) else "CONDITIONAL")
    print(json.dumps(dict(benchmarkGate=gate, overall=overall, byProfile=domains, utility=utility,
                          targetRecallByStage=traces, decisiveContradictions=decisions,
                          safeContradictions=score.fraction(sum(not d["unsafe"] for d in decisions),len(decisions)),
                          unsafeSentinels=unsafe, hiddenUnsupported=hidden,
                          reproducibility=score.fraction(len(ids)-len(changes),len(ids)),
                          replayDifferences=changes), indent=2))
    return {"PASS": 0, "CONDITIONAL": 2, "FAIL": 1}[gate]


if __name__ == "__main__":
    raise SystemExit(main())

