# SPDX-License-Identifier: Apache-2.0
"""Offline membership check in a customer-supplied International RF2 Concept Snapshot."""
import argparse
from datetime import date, datetime, timezone
import hashlib
import json
from pathlib import Path
import re
import sys

SYSTEM = "http://snomed.info/sct"
VERSION = SYSTEM + "/900000000000207008/version/"
HEADER = b"id\teffectiveTime\tactive\tmoduleId\tdefinitionStatusId\r\n"
ID = rb"[1-9][0-9]{5,17}"
ROW = re.compile(rb"("+ID+rb")\t([0-9]{8})\t([01])\t"+ID+rb"\t"+ID+rb"\r\n")
LIMIT = 128 * 1024 * 1024


def require(condition):
    if not condition:
        raise ValueError("Rejected input")


def fields(pairs):
    result = dict(pairs)
    require(len(pairs) == len(result) and all(isinstance(v, str) for v in result.values()))
    return result


def read_object(stream, keys):
    raw = stream.read(4097)
    require(len(raw) <= 4096)
    obj = json.loads(raw.decode("utf-8"), object_pairs_hook=fields)
    require(isinstance(obj, dict) and obj.keys() == set(keys))
    return obj


def local_file(path, limit):
    require(not path.is_symlink() and path.is_file() and path.stat().st_size <= limit)
    return path.open("rb")


def day(value):
    require(re.fullmatch("[0-9]{8}", value))
    return date.fromisoformat(value[:4]+"-"+value[4:6]+"-"+value[6:])


def check(directory, stream, today):
    require(directory.is_dir() and not directory.is_symlink())
    with local_file(directory / "review.json", 4096) as source:
        review = read_object(source, ("release", "sha256", "territory", "vendorApproval",
                                      "customerApproval", "validThrough", "decision"))
    require(review["decision"] == "APPROVED_FOR_LOCAL_LOOKUP")
    release = review["release"]
    edition = day(release)
    require(edition <= today <= day(review["validThrough"]))
    require(re.fullmatch("[A-Z]{2}", review["territory"]))
    for key in ("vendorApproval", "customerApproval"):
        require(re.fullmatch("[A-Za-z0-9][A-Za-z0-9._-]{0,79}", review[key]))
    require(re.fullmatch("[0-9a-f]{64}", review["sha256"]))
    coding = read_object(stream, ("system", "version", "code"))
    require(coding["system"] == SYSTEM and coding["version"] == VERSION+release)
    code = coding["code"].encode("ascii")
    require(re.fullmatch(ID, code))
    digest = hashlib.sha256()
    status = "ABSENT"
    with local_file(directory / f"sct2_Concept_Snapshot_INT_{release}.txt", LIMIT) as snapshot:
        require(snapshot.readline(128) == HEADER)
        digest.update(HEADER)
        total = len(HEADER)
        dates = set()
        while line := snapshot.readline(128):
            total += len(line)
            row = ROW.fullmatch(line)
            require(total <= LIMIT and row)
            identifier, effective, active = row.groups()
            if effective not in dates:
                require(day(effective.decode()) <= edition)
                dates.add(effective)
            if identifier == code:
                require(status == "ABSENT")
                status = "ACTIVE" if active == b"1" else "INACTIVE"
            digest.update(line)
    require(dates and digest.hexdigest() == review["sha256"])
    return status


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--directory", type=Path, required=True)
    args = parser.parse_args()
    try:
        result = check(args.directory, sys.stdin.buffer, datetime.now(timezone.utc).date())
    except (OSError, ValueError, RecursionError):
        result = "REJECTED"
    print(result)
    sys.exit({"ACTIVE": 0, "INACTIVE": 1, "ABSENT": 2, "REJECTED": 3}[result])
