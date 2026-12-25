# SPDX-License-Identifier: Apache-2.0
"""Offline source companion failure checks."""
import json
from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch
from zipfile import ZipFile

import sources


class SourcesTest(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.root = Path(temp.name)
        self.lock = json.loads(sources.LOCK.read_bytes())

    def test_evidence_rechecks_jar_contents(self):
        with ZipFile(self.root / "sample.jar", "w") as jar:
            jar.writestr("source.ttl", b"sample")
        row = {"entry": "sample.jar!source.ttl", "SHA256": sources.digest(b"sample")}
        sources.check_entries(self.root, {"one": row})
        with self.assertRaises(ValueError):
            sources.check_entries(self.root, {"one": row, "two": row})
        for change in ({"SHA256": "0" * 64}, {"entry": "../sample.jar!source.ttl"}):
            with self.assertRaises(ValueError):
                sources.check_entries(self.root, {"one": row | change})

    def test_pins_match_distribution(self):
        _, kit = sources.notices()
        self.assertEqual(self.lock, json.loads(kit['licenses/source-lock.json']))
        names = {line.split('\t')[0][2:] for line in (sources.ROOT / sources.PACKAGES).read_text().splitlines()}
        self.assertEqual(names, set(self.lock['alpine']))
        self.assertEqual(31, len(set(self.lock['alpine'].values())))
        self.assertFalse(self.lock['sources'].keys() & self.lock['evidence'].keys())
        self.assertEqual(4, sum(n.endswith('-sources.jar') for n in self.lock['sources']))
        for kind in ('sources', 'recipes', 'evidence'):
            for name, row in self.lock[kind].items():
                self.assertEqual(Path(name).name, name)
                self.assertTrue(row['url'].startswith('https://'))
                self.assertRegex(row['sha256'], '^[a-f0-9]{64}$')

    def test_incomplete_cache_leaves_no_output(self):
        output = self.root / 'out'
        with self.assertRaises(ValueError):
            sources.stage(self.root, output, self.lock)
        self.assertFalse(output.exists())

    def test_no_overwrite(self):
        with self.assertRaises(ValueError):
            sources.stage(self.root, self.root, self.lock)

    def test_wrong_bytes_stop_before_use(self):
        name = next(iter(self.lock['sources']))
        (self.root / name).write_bytes(b'wrong')
        with patch('sources.subprocess.run') as fetch, self.assertRaises(ValueError):
            sources.acquire(self.root, self.lock['sources'])
        fetch.assert_not_called()

    def test_unlisted_input_blocks_delivery(self):
        (self.root / 'raw.yaml').write_bytes(b'private')
        with self.assertRaisesRegex(ValueError, 'source companion contents'):
            sources.verify(self.root, self.lock)
