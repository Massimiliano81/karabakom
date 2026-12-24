# SPDX-License-Identifier: Apache-2.0
"""Disposable synthetic records only. No SNOMED CT release required."""
from datetime import date
import hashlib
from io import BytesIO
import json
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest

from check_snomed import check

HEADER = b"id\teffectiveTime\tactive\tmoduleId\tdefinitionStatusId\r\n"
FIRST = b"123001\t20260101\t1\t555001\t666001\r\n"
SECOND = b"234001\t20251201\t0\t555001\t666001\r\n"


class LocalSnapshotTest(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.root = Path(temp.name)
        self.snapshot = self.root / "sct2_Concept_Snapshot_INT_20260101.txt"
        self.review = self.root / "review.json"
        self.coding = dict(system="http://snomed.info/sct", code="123001",
                           version="http://snomed.info/sct/900000000000207008/version/20260101")
        self.prepare()

    def prepare(self, data=HEADER+FIRST+SECOND, **changes):
        self.snapshot.write_bytes(data)
        review = dict(release="20260101", sha256=hashlib.sha256(data).hexdigest(),
                      territory="IT", vendorApproval="test-v", customerApproval="test-c",
                      decision="APPROVED_FOR_LOCAL_LOOKUP", validThrough="20261231")
        self.review.write_text(json.dumps(review | changes))

    def lookup(self, **changes):
        return check(self.root, BytesIO(json.dumps(self.coding | changes).encode()), date(2026, 12, 24))

    def test_local_membership(self):
        self.assertEqual(self.lookup(), "ACTIVE")
        self.assertEqual(self.lookup(code="234001"), "INACTIVE")
        self.assertEqual(self.lookup(code="345001"), "ABSENT")

    def test_review(self):
        for change in (dict(vendorApproval=""), dict(customerApproval=""), dict(decision="PENDING"),
                       dict(validThrough="20261223"), dict(release="20270101"), dict(territory="")):
            with self.subTest(change=change), self.assertRaises(ValueError):
                self.prepare(**change)
                self.lookup()

    def test_exact_coding(self):
        for change in (dict(version="20260101"), dict(system="other"), dict(display="text"),
                       dict(code=123001), dict(code="001234"), dict(code="1"*19)):
            with self.subTest(change=change), self.assertRaises(ValueError):
                self.lookup(**change)
        with self.assertRaises(ValueError):
            check(self.root, BytesIO(b'{"code":"123001",'+json.dumps(self.coding).encode()[1:]), date.today())

    def test_scan_to_end_before_answering(self):
        for data in (HEADER, HEADER+FIRST*2, HEADER+FIRST+b"x"*512, FIRST,
                     HEADER+FIRST+SECOND.replace(b"20251201", b"20260201")):
            with self.subTest(), self.assertRaises(ValueError):
                self.prepare(data)
                self.lookup()
        self.prepare()
        self.snapshot.write_bytes(HEADER+FIRST)
        with self.assertRaises(ValueError):
            self.lookup()

    def test_symlink(self):
        original = self.snapshot.rename(self.root / "other")
        self.snapshot.symlink_to(original)
        with self.assertRaises(ValueError):
            self.lookup()

    def test_missing_review_cli_redacts_input(self):
        self.review.unlink()
        result = subprocess.run([sys.executable, Path(__file__).with_name("check_snomed.py"),
                                 "--directory", self.root], input=json.dumps(self.coding),
                                text=True, capture_output=True)
        self.assertEqual((result.returncode, result.stdout, result.stderr), (3, "REJECTED\n", ""))
