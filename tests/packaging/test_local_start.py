# SPDX-License-Identifier: Apache-2.0
import importlib.util
import os
from pathlib import Path
import subprocess
import tempfile
import unittest
from unittest.mock import patch, Mock

spec = importlib.util.spec_from_file_location('local', Path(__file__).resolve().parents[2]
                                              / 'infrastructure/docker/local.py')
local = importlib.util.module_from_spec(spec)
spec.loader.exec_module(local)


class LocalTest(unittest.TestCase):
    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.tls = Path(tmp.name)
        for name in ('password', 'server.p12'):
            (self.tls / name).write_text('fixture')
        self.init = ['init', '--tls', tmp.name]
        runner = patch.object(subprocess, 'run')
        self.run_command = runner.start()
        self.addCleanup(runner.stop)
        self.run_command.return_value.stdout = b''

    def commands(self):
        return [call.args[0][6:] for call in self.run_command.call_args_list]

    @patch.dict(os.environ, KARABAKOM_REST_BIND='0.0.0.0', COMPOSE_PROFILES='demo')
    def test_isolated_init(self):
        local.main(self.init + ['--domain', 'insurance'])
        check, prepare, launch = self.commands()
        self.assertEqual(check, ['ps', '--all', '-q', 'karabakom'])
        self.assertEqual(prepare[-3:], ['org.karabakom.registration.FirstStart', local.HOME, 'insurance'])
        self.assertIn('--no-recreate', launch)
        for call in self.run_command.call_args_list:
            self.assertEqual(call.args[0][3], 'karabakom-local')
            env = call.kwargs['env']
            self.assertNotIn('KARABAKOM_REST_BIND', env)
            self.assertNotIn('COMPOSE_PROFILES', env)
            self.assertEqual(env['COMPOSE_DISABLE_ENV_FILE'], '1')
            self.assertEqual(env['KARABAKOM_INSTALLATION_TYPE'], 'volume')
            self.assertEqual(env['KARABAKOM_STUDIO_ASSETS'], '/opt/karabakom/studio')
            self.assertTrue(call.kwargs['check'])

    def test_headless(self):
        local.main(self.init + ['--headless'])
        self.assertEqual(self.commands()[1][-1], 'native')
        self.assertEqual(self.run_command.call_args.kwargs['env']['KARABAKOM_STUDIO_ASSETS'], '')

    def test_missing_tls(self):
        (self.tls / 'password').unlink()
        with self.assertRaises(SystemExit):
            local.main(self.init)
        self.run_command.assert_not_called()

    def test_existing(self):
        self.run_command.return_value.stdout = b'container'
        with self.assertRaises(SystemExit):
            local.main(self.init)
        self.assertEqual(len(self.commands()), 1)

    def test_failed_setup(self):
        self.run_command.side_effect = [Mock(stdout=b''), subprocess.CalledProcessError(1, 'docker')]
        with self.assertRaises(subprocess.CalledProcessError):
            local.main(self.init)
        self.assertEqual(len(self.commands()), 2)

    def test_delivery(self):
        with patch.object(local.sys, 'stdin') as inp, patch.object(local.sys, 'stdout') as out:
            inp.isatty.return_value = True
            out.isatty.return_value = False
            with self.assertRaises(SystemExit):
                local.main(['secret'])
            self.run_command.assert_not_called()
            out.isatty.return_value = True
            local.main(['secret'])
        self.assertEqual(self.commands()[0][:3], ['exec', '-T', 'karabakom'])
        self.assertIn('take-admin-secret', self.commands()[0])
        self.assertIsNone(self.run_command.call_args.kwargs['stdout'])

    def test_lifecycle(self):
        for action in ('start', 'stop', 'status'):
            local.main([action])
        self.assertEqual(self.commands(), [['start', 'karabakom'], ['stop', 'karabakom'],
                                           ['ps', '--all', 'karabakom']])


if __name__ == '__main__':
    unittest.main()
