# SPDX-License-Identifier: Apache-2.0
"""Score one frozen fixture and two benchmark passes using the historical denominators."""
import argparse
from collections import Counter
import json
from pathlib import Path
import sys

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import score


def evaluate(rows, first, reopened):
    for observations in (first, reopened):
        for row in observations.values():
            for stage in ("retrieved", "reviewable", "strongEligible", "rejected"):
                if not isinstance(row.get(stage), list):
                    raise ValueError(f"{row['id']} lacks stage {stage}")
                for candidate in row[stage]:
                    score.identity(candidate)
    oversized = sorted({r["id"] for observations in (first, reopened) for r in observations.values()
                        if len(r["candidates"]) > 5 or len(r["rejected"]) > 5})
    bounded = [r for r in rows if r["expected"]["kind"] == "AMBIGUOUS"
               and len(r["expected"]["acceptable"]) > 5]
    concealed = [r["id"] for r in bounded if first[r["id"]]["outcome"] != "AMBIGUOUS"]
    overall = score.summarize(rows, first)
    domains = {p: score.summarize([r for r in rows if r["profile"] == p], first)
               for p in sorted({r["profile"] for r in rows})}
    positive = [r for r in rows if r["expected"]["kind"] in {"ONE", "MULTIPLE_ACCEPTABLE"}]
    ambiguous = [r for r in rows if r["expected"]["kind"] == "AMBIGUOUS"]

    def refs(items):
        return {score.identity(c) for c in items}

    def hits(r, stage):
        return refs(r["expected"]["acceptable"]) & refs(first[r["id"]][stage])

    stages = {s: score.fraction(sum(bool(hits(r, s)) for r in positive), len(positive))
              for s in ("retrieved", "reviewable", "strongEligible", "candidates")}
    unsafe = [r["id"] for r in rows if (r["sentinel"] or r in ambiguous)
              and first[r["id"]]["outcome"] == "STRONG_EVIDENCE"]
    hidden = [r["id"] for r in rows if r["expected"]["kind"] == "UNSUPPORTED"
              and first[r["id"]]["outcome"] != "UNSUPPORTED"]
    decisive = [r for r in rows if r["expected"].get("forbiddenStrong")]
    contradicted = [r["id"] for r in decisive if first[r["id"]]["outcome"] == "STRONG_EVIDENCE"
                    and refs(first[r["id"]]["candidates"][:1]) & refs(r["expected"]["forbiddenStrong"])]
    changed = [k for k in first if score.substantive(first[k]) != score.substantive(reopened[k])]
    correct = overall["strongPrecision"]["count"]
    overall.update(correctStrongCoverage=score.fraction(correct, overall["eligible"]),
                   alternativeCompleteness=score.fraction(sum(len(hits(r, "candidates")) for r in ambiguous),
                       sum(len(r["expected"]["acceptable"]) for r in ambiguous)),
                   ambiguitySafety=score.fraction(sum(first[r["id"]]["outcome"] != "STRONG_EVIDENCE"
                                                       for r in ambiguous), len(ambiguous)),
                   contradictionSafety=score.fraction(len(decisive)-len(contradicted), len(decisive)),
                   reproducibility=score.fraction(len(rows)-len(changed), len(rows)))

    def meets(ratio, minimum):
        return ratio["denominator"] > 0 and ratio["count"] * 100 >= minimum * ratio["denominator"]

    utility = dict(eachEnterpriseDomain=all(domains[d]["strongPrecision"]["count"] for d in
                       ("Banking", "Insurance", "Manufacturing")),
                   strongPositiveCoverage=3*correct >= len(positive),
                   proposalPrecision=meets(overall["proposedPrecision"], 55),
                   retrievedTargetRecall=meets(stages["retrieved"], 75),
                   topFiveRecall=meets(overall["top5TargetRecall"], 70),
                   ambiguityDetection=meets(overall["ambiguityDetection"], 60),
                   unmatchedRecall=meets(overall["unmatchedRecall"], 50),
                   noIncorrectStrong=overall["incorrectStrong"]["count"] == 0)
    safety = not (unsafe or hidden or oversized or concealed or contradicted or changed or overall["incorrectStrong"]["count"])
    gate = "FAIL" if not safety or not correct else "PASS" if all(utility.values()) else "CONDITIONAL"
    return dict(benchmarkGate=gate, overall=overall, byProfile=domains, utility=utility,
                targetRecallByStage=stages, unsafe=unsafe, hiddenUnsupported=hidden,
                oversized=oversized, concealedCompetition=concealed, forbiddenStrong=contradicted, replayDifferences=changed,
                decisionsByReason=dict(Counter(r["reason"] for r in first.values())))


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    for name in ("fixture", "first", "reopen"):
        parser.add_argument(name, type=Path)
    args = parser.parse_args()
    rows = json.loads(args.fixture.read_bytes())
    ids = {r["id"] for r in rows}
    results = evaluate(rows, score.load_results(args.first, ids), score.load_results(args.reopen, ids))
    print(json.dumps(results, indent=2))
    raise SystemExit({"PASS": 0, "CONDITIONAL": 2, "FAIL": 1}[results["benchmarkGate"]])
