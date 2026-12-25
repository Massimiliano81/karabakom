# SPDX-License-Identifier: Apache-2.0
"""Manage one local, isolated Compose installation."""
import argparse
import os
from pathlib import Path
import subprocess
import sys

ROOT = Path(__file__).resolve().parents[2]
HOME = '/var/lib/karabakom'
JAVA = ['java', '-cp', '/opt/karabakom/lib/*']


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__)
    commands = parser.add_subparsers(dest='action', required=True)
    init = commands.add_parser('init', help='prepare an empty installation and launch it')
    default_tls = Path.home() / '.karabakom' / 'tls'
    init.add_argument('--tls', type=Path, default=default_tls, help='directory with server.p12 and password')
    init.add_argument('--domain', choices=['native', 'banking', 'insurance', 'manufacturing'], default='native')
    init.add_argument('--headless', action='store_true', help='start without Studio')
    init.add_argument('--image', default='karabakom:local')
    for action in ('start', 'stop', 'status', 'secret'):
        commands.add_parser(action)
    args = parser.parse_args(argv)
    tls = getattr(args, 'tls', default_tls).expanduser()
    env = {k: v for k, v in os.environ.items() if not k.startswith(('KARABAKOM_', 'COMPOSE_'))}
    env.update(COMPOSE_DISABLE_ENV_FILE='1', KARABAKOM_INSTALLATION_TYPE='volume',
               KARABAKOM_INSTALLATION_DIR='karabakom-installation', KARABAKOM_TLS_DIR=str(tls.absolute()),
               KARABAKOM_IMAGE=getattr(args, 'image', 'karabakom:local'),
               KARABAKOM_STUDIO_ASSETS='' if getattr(args, 'headless', False) else '/opt/karabakom/studio')

    def compose(*params, capture=False):
        command = ['docker', 'compose', '--project-name', 'karabakom-local',
                   '--file', str(ROOT / 'docker-compose.yml'), *params]
        return subprocess.run(command, cwd=ROOT, env=env, check=True, stdout=subprocess.PIPE if capture else None)

    if args.action == 'secret':
        if not (sys.stdin.isatty() and sys.stdout.isatty()):
            raise SystemExit('Use a private interactive terminal for one-time delivery.')
        compose('exec', '-T', 'karabakom', *JAVA, 'org.karabakom.setup.Setup',
                'take-admin-secret', '--config-dir', HOME)
    elif args.action == 'init':
        for file in (tls / 'server.p12', tls / 'password'):
            if tls.is_symlink() or file.is_symlink() or not file.is_file() or not file.stat().st_size:
                raise SystemExit(f'Provide a protected regular file at {file}')
        if compose('ps', '--all', '-q', 'karabakom', capture=True).stdout.strip():
            raise SystemExit('Installation already exists. Use status or start.')
        compose('run', '--rm', '--no-deps', '--pull', 'never', '-T', '--entrypoint', 'java',
                'karabakom', *JAVA[1:], 'org.karabakom.registration.FirstStart', HOME, args.domain)
        compose('up', '-d', '--no-deps', '--no-recreate', '--pull', 'never', 'karabakom')
        print('Starting in administration mode. Use secret once in a private terminal.')
        if not args.headless:
            print('Open https://localhost:8443/studio/')
    elif args.action == 'status':
        compose('ps', '--all', 'karabakom')
    else:
        compose(args.action, 'karabakom')


if __name__ == '__main__':
    try:
        main()
    except (OSError, subprocess.CalledProcessError) as error:
        sys.exit(f'Local command failed ({type(error).__name__}). Check Docker, TLS and installation state.')
