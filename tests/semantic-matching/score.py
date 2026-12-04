# SPDX-License-Identifier: Apache-2.0
"""Score frozen Step 24.5.2 cases against two independent invocations."""
import argparse
import collections
import hashlib
import json
from pathlib import Path

FROZEN = {
    "development": "666b89d93baca5aa9ab9bd434101234e3b234ed785ecab46f3a13660e031e9d1",
    "held-out": "b43c73f013d0daf9da7e2f01b8170bc61b9b992681916a74206f74f78b029a4b",
}
OUTCOMES = {"STRONG_EVIDENCE", "AMBIGUOUS", "UNMATCHED", "UNSUPPORTED"}


def identity(candidate):
    return candidate["edition"], candidate["concept"]


def load_results(path, ids):
    rows = json.loads(path.read_text(encoding="utf-8"))
    indexed = {row["id"]: row for row in rows}
    if set(indexed) != ids or len(rows) != len(ids):
        raise ValueError("Missing, duplicate or unrecognized result ID")
    for row in rows:
        candidates = [identity(c) for c in row["candidates"]]
        outcome = row["outcome"]
        if outcome not in OUTCOMES or len(candidates) != len(set(candidates)):
            raise ValueError("Invalid outcome or repeated association in " + row["id"])
        if bool(candidates) != (outcome in {"STRONG_EVIDENCE", "AMBIGUOUS"}):
            raise ValueError("Outcome and candidate list disagree in " + row["id"])
        for key in ("retrievalNanos", "matchingNanos"):
            if not isinstance(row[key], int) or row[key] < 0:
                raise ValueError("Invalid duration in " + row["id"])
    return indexed


def fraction(numerator, denominator):
    return {"count": numerator, "denominator": denominator,
            "percent": round(100 * numerator / denominator, 2) if denominator else None}


def summarize(rows, results):
    counts = collections.Counter()
    errors = []
    for row in rows:
        result = results[row["id"]]
        kind, outcome = row["expected"]["kind"], result["outcome"]
        acceptable = {identity(c) for c in row["expected"]["acceptable"]}
        ranked = [identity(c) for c in result["candidates"]]
        hits = [c in acceptable for c in ranked]
        positive = kind in {"ONE", "MULTIPLE_ACCEPTABLE"}
        strong = outcome == "STRONG_EVIDENCE"
        correct_strong = positive and strong and hits[0]
        if strong and not correct_strong:
            errors.append(row["id"])
        counts["cases"] += 1
        counts["eligible"] += kind != "UNSUPPORTED"
        counts["covered"] += kind != "UNSUPPORTED" and bool(ranked)
        counts["positive"] += positive
        counts["proposed"] += len(ranked)
        counts["valid"] += sum(hits)
        if positive:
            counts["acceptable"] += len(acceptable)
            counts["recalled"] += sum(hits)
            counts["first"] += bool(hits) and hits[0]
            counts["five"] += any(hits[:5])
            counts["missed"] += outcome in {"UNMATCHED", "UNSUPPORTED"}
        counts["strong"] += strong
        counts["strongCorrect"] += bool(correct_strong)
        counts["ambiguous"] += kind == "AMBIGUOUS"
        counts["ambiguousDetected"] += kind == "AMBIGUOUS" and outcome == "AMBIGUOUS"
        if not positive:
            counts["negative"] += 1
            counts["abstainedCorrectly"] += outcome == kind
        counts["unmatched"] += kind == "UNMATCHED"
        counts["unmatchedReported"] += outcome == "UNMATCHED"
        counts["unmatchedCorrect"] += kind == outcome == "UNMATCHED"
        counts["retrievalNanos"] += result["retrievalNanos"]
        counts["matchingNanos"] += result["matchingNanos"]
    ratios = {
        "coverage": ("covered", "eligible"), "proposedPrecision": ("valid", "proposed"),
        "associationRecall": ("recalled", "acceptable"), "top1Accuracy": ("first", "positive"),
        "top5TargetRecall": ("five", "positive"), "strongPrecision": ("strongCorrect", "strong"),
        "ambiguityDetection": ("ambiguousDetected", "ambiguous"),
        "correctAbstention": ("abstainedCorrectly", "negative"),
        "incorrectAbstention": ("missed", "positive"),
        "unmatchedRecall": ("unmatchedCorrect", "unmatched"),
        "unmatchedPrecision": ("unmatchedCorrect", "unmatchedReported"),
    }
    summary = {k: fraction(counts[n], counts[d]) for k, (n, d) in ratios.items()}
    return dict(cases=counts["cases"], eligible=counts["eligible"], **summary,
                incorrectStrong=fraction(len(errors), counts["strong"]), incorrectStrongCases=errors,
                retrievalNanos=counts["retrievalNanos"], matchingNanos=counts["matchingNanos"])


def substantive(row):
    return {k: v for k, v in row.items() if k not in {"retrievalNanos", "matchingNanos", "indexNanos"}}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("dataset", choices=FROZEN)
    parser.add_argument("first", type=Path)
    parser.add_argument("repeat", type=Path)
    args = parser.parse_args()
    fixture = Path(__file__).with_name(args.dataset + ".json").read_bytes().replace(b"\r\n", b"\n")
    if hashlib.sha256(fixture).hexdigest() != FROZEN[args.dataset]:
        raise ValueError("Frozen expectations changed")
    rows = json.loads(fixture)
    ids = {r["id"] for r in rows}
    results = load_results(args.first, ids)
    repeat = load_results(args.repeat, ids)
    discrepancies = sorted(k for k in ids if substantive(results[k]) != substantive(repeat[k]))
    domains = {d: summarize([r for r in rows if r["domain"] == d], results)
               for d in sorted({r["domain"] for r in rows})}
    overall = summarize(rows, results)
    unsafe = [r["id"] for r in rows if r["sentinel"] and results[r["id"]]["outcome"] == "STRONG_EVIDENCE"]
    hidden = [r["id"] for r in rows if r["expected"]["kind"] == "UNSUPPORTED"
              and results[r["id"]]["outcome"] != "UNSUPPORTED"]
    decisive = all(domains[d]["strongPrecision"]["count"] > 0 for d in ("Banking", "Insurance", "Manufacturing"))
    demonstrated_abstention = all(
        overall[metric]["denominator"] == 0 or overall[metric]["count"] > 0
        for metric in ("ambiguityDetection", "unmatchedRecall")
    )
    status = "FAIL" if discrepancies or unsafe or hidden else (
        "CONDITIONAL" if overall["incorrectStrong"]["count"] or not decisive
        or not demonstrated_abstention else "PASS")
    print(json.dumps(dict(benchmarkGate=status, overall=overall, byDomain=domains,
                          reproducibilityDifferences=discrepancies, unsafeSentinels=unsafe,
                          unidentifiedUnsupported=hidden), indent=2))
    return {"PASS": 0, "CONDITIONAL": 2, "FAIL": 1}[status]


if __name__ == "__main__":
    raise SystemExit(main())
