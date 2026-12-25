# SPDX-License-Identifier: Apache-2.0
"""Check recovery command isolation without touching a Docker engine."""
import importlib.util
from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch

spec = importlib.util.spec_from_file_location('recovery', Path(__file__).resolve().parents[2]
                                              / 'infrastructure/docker/recovery.py')
recovery = importlib.util.module_from_spec(spec)
spec.loader.exec_module(recovery)
DIGEST = '1' * 64
TARGET = 'karabakom-recovered-test'


class RecoveryTests(unittest.TestCase):
    def setUp(self):
        folder = tempfile.TemporaryDirectory()
        self.addCleanup(folder.cleanup)
        self.backup = ['backup', folder.name]
        self.restore = ['restore', folder.name, DIGEST, TARGET]
        patcher = patch.object(recovery, 'docker')
        self.docker = patcher.start()
        self.addCleanup(patcher.stop)

    def test_backup(self):
        self.docker.side_effect = [[recovery.LIVE], [], [DIGEST]]
        recovery.main(self.backup)
        command = self.docker.call_args.args
        self.assertIn('--network=none', command)
        self.assertIn('--pull=never', command)
        self.assertIn(f'type=volume,source={recovery.LIVE},target={recovery.HOME},readonly', command)
        self.assertEqual(command[-3:], ('backup', recovery.HOME, '/backup'))

    def test_restore_separate_and_offline(self):
        self.docker.side_effect = [[], [], [DIGEST]]
        recovery.main(self.restore)
        command = self.docker.call_args.args
        self.assertIn(f'type=volume,source={TARGET},target={recovery.HOME}', command)
        self.assertNotIn(recovery.LIVE, ' '.join(command))
        self.assertTrue(command[command.index('--mount') + 1].endswith('target=/backup,readonly'))
        self.assertEqual(command[-4:], ('restore', '/backup', recovery.HOME, DIGEST))

    def test_busy(self):
        for args in (self.backup, self.restore):
            self.docker.side_effect = [[recovery.LIVE], ['running']]
            with self.assertRaises(SystemExit):
                recovery.main(args)
            self.assertEqual(self.docker.call_args.args[0], 'ps')

    def test_missing_source(self):
        self.docker.return_value = []
        with self.assertRaises(SystemExit):
            recovery.main(self.backup)
        self.docker.assert_called_once()

    def test_existing_volume(self):
        self.docker.return_value = [TARGET]
        with self.assertRaises(SystemExit):
            recovery.main(self.restore)
        self.docker.assert_called_once()

    def test_unverified_output(self):
        for output in ([], ['unknown'], ['2' * 64]):
            self.docker.side_effect = [[], [], output]
            with self.assertRaises(SystemExit):
                recovery.main(self.restore)


if __name__ == '__main__':
    unittest.main()
