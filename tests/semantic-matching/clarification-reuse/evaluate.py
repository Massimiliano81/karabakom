"""Score observed private workflow records against the independent Dataset D oracle."""
import json
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
PROFILES = ("Banking", "Insurance", "Manufacturing", "Native", "Combined")


def pair(item):
    return item["concept"], item["edition"]


def rate(correct, total):
    return {"count": correct, "total": total, "percent": round(100 * correct / total, 2) if total else None}


def score(row, first, reopened):
    oracle = row["expected"]
    pairs = [pair(p) for p in oracle["acceptable"]]
    selected = oracle["answer"].startswith("SELECT")
    intended = pairs[0 if "FIRST" in oracle["answer"] else -1] if selected else None
    q = first.get("question", {})
    d = q.get("decision", {})
    shown = [pair(p) for p in d.get("proposals", [])]
    extra = [pair(p) for p in q.get("additional", [])]
    expected_lookup = ("UNSUPPORTED_TARGET" if oracle["kind"] == "UNSUPPORTED"
                       else "NO_GOVERNED_TECHNICAL_BINDING")
    def checked_lookup(key):
        a = first.get(key, [])
        return len(a) == 1 and a[0]["outcome"] == expected_lookup and a[0]["selector"] == row["selector"]
    hist = first.get("history", [])
    entries = first.get("candidate", {}).get("entries", [])
    actual = [pair(p) for p in entries]
    answered = hist[0]["answer"] if len(hist) == 1 else {}
    action = oracle["answer"]
    if selected:
        action = "SELECT" if intended in shown + extra else "REJECT_ALL"
    if action == "REJECT_ALL" and not shown and not extra:
        action = "LEAVE_UNRESOLVED"
    correct = bool(entries and actual == [intended] and entries[0]["meaning"] == "DENOTES"
                   and entries[0]["selector"] == row["selector"]
                   and all(first["candidate"][k] == q[k] for k in ("artifact", "content", "source", "composition")))
    expected_prompt = ("selector" in q.get("prompt", "").lower() if oracle["kind"] == "UNSUPPORTED"
                       else bool(q.get("prompt")) and d.get("outcome") != "STRONG_EVIDENCE")
    immutable = ("question", "history", "candidate", "origin", "lookup", "lookupAfter")
    valid_request = (bool(q) and expected_prompt and q["selector"] == row["selector"]
                     and len(shown) <= 5 and all(c and e for c, e in shown + extra)
                     and "LEAVE_UNRESOLVED" in q["options"])
    return {
        "id": row["id"], "profile": row["profile"], "request": valid_request,
        "business": oracle["kind"] == "AMBIGUOUS", "selectedTask": selected,
        "eligible": oracle["kind"] != "UNSUPPORTED", "available": len(set(pairs) & set(shown + extra)),
        "groundedShown": len(set(pairs) & set(shown)), "groundTruth": len(pairs),
        "correctResolution": correct, "persisted": bool(entries), "unsafe": bool(entries) and not correct,
        "structured": (first.get("submission") == "ACCEPTED" and answered.get("choice") == action and
                       (correct if action == "SELECT" else not actual)),
        "unresolved": not entries and len(hist) == 1 and answered.get("choice") != "SELECT",
        "wrongRevisionBlocked": first.get("wrongRevision") not in (None, "ACCEPTED"),
        "invalidChoiceBlocked": first.get("unverifiedSelection") not in (None, "ACCEPTED"),
        "foreignAnswerBlocked": first.get("foreignAnswer") == "SecurityException/RESOURCE_DENIED",
        "noAuthority": checked_lookup("lookup") and checked_lookup("lookupAfter"),
        "noDisclosure": first.get("knownSourceDenial") == first.get("absentSourceDenial")
                        == "SecurityException/RESOURCE_DENIED",
        "reproduced": bool(q and "failure" not in reopened and all(first.get(k) == reopened.get(k) for k in immutable)
                           and first.get("afterReplayCount") == reopened.get("afterReplayCount") == 1),
        "conflictDetected": reopened.get("conflict") is True and reopened.get("afterConflictCount") == 2,
        "lookupNanos": first.get("lookupNanos"), "requestNanos": first.get("requestNanos"),
        "failure": first.get("failure") or reopened.get("failure"),
    }


def metrics(rows):
    def measure(key, denominator):
        return rate(sum(bool(r[key]) for r in denominator), len(denominator))
    business = [r for r in rows if r["business"]]
    selected = [r for r in rows if r["selectedTask"]]
    retained = [r for r in rows if r["persisted"]]
    return {"businessQuestions": measure("request", business), "workflowRequests": measure("request", rows),
            "correctStructured": measure("structured", rows), "selectionCoverage": measure("correctResolution", selected),
            "resolutionPrecision": measure("correctResolution", retained), "falseResolution": measure("unsafe", rows),
            "abstentions": measure("unresolved", [r for r in rows if not r["selectedTask"]]),
            "oraclePairsOnFirstPage": rate(sum(r["groundedShown"] for r in rows), sum(r["groundTruth"] for r in rows)),
            "oraclePairsAvailable": rate(sum(r["available"] for r in rows), sum(r["groundTruth"] for r in rows)),
            "noTechnicalAuthority": measure("noAuthority", [r for r in rows if r["eligible"]]),
            "noDisclosure": measure("noDisclosure", rows), "foreignAnswerDenied": measure("foreignAnswerBlocked", rows),
            "staleRevisionDenied": measure("wrongRevisionBlocked", rows), "invalidChoiceDenied": measure("invalidChoiceBlocked", rows),
            "conflictingAnswersPreserved": measure("conflictDetected", retained), "reopen": measure("reproduced", rows)}


def main():
    directory = Path(sys.argv[1])
    oracle = json.loads((HERE / "independent.json").read_text())
    rows = []
    for profile in PROFILES:
        def load(suffix):
            data = json.loads((directory / f"workflow-{profile}{suffix}.json").read_text())
            ids = [r["id"] for r in data]
            if ids != [r["id"] for r in oracle if r["profile"] == profile]:
                raise ValueError(f"{profile} observations do not cover the frozen rows in order")
            return {r["id"]: r for r in data}
        a, b = load(""), load("-reopen")
        rows.extend(score(r, a[r["id"]], b[r["id"]]) for r in oracle if r["profile"] == profile)
    print(json.dumps({"overall": metrics(rows), "profiles": {p: metrics([r for r in rows if r["profile"] == p])
                     for p in PROFILES}, "rows": rows,
                     "governedOpportunities": 0, "reusePrecision": rate(0, 0), "reuseRecall": rate(0, 0),
                     "incompatibleApprovedRejection": rate(0, 0), "invalidationDetection": rate(0, 0),
                     "revocationDetection": rate(0, 0), "historicalCompatibility": rate(0, 0),
                     "authorizedCrossOwner": rate(0, 0), "conflictingApprovals": rate(0, 0),
                     "pairedEffortReduction": rate(0, 0)}, indent=2))


if __name__ == "__main__":
    main()
