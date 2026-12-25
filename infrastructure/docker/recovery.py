# SPDX-License-Identifier: Apache-2.0
"""Cold backup and isolated restore for a stopped local installation."""
import argparse
from pathlib import Path
import re
import subprocess
import sys

LIVE = 'karabakom-local_karabakom-installation'
HOME = '/var/lib/karabakom'


def docker(*args):
    return subprocess.run(['docker', *args], check=True, stdout=subprocess.PIPE, text=True).stdout.splitlines()


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--image', default='karabakom:local')
    commands = parser.add_subparsers(dest='action', required=True)
    backup = commands.add_parser('backup')
    backup.add_argument('folder', type=Path)
    restore = commands.add_parser('restore')
    restore.add_argument('folder', type=Path)
    restore.add_argument('digest')
    restore.add_argument('volume', help='new volume name starting with karabakom-recovered-')
    args = parser.parse_args(argv)
    saving = args.action == 'backup'
    folder = args.folder.resolve(strict=True)
    if not folder.is_dir() or args.folder.is_symlink() or any(c in str(folder) for c in ',"\n\r'):
        parser.error('Use a dedicated local directory without links or CSV delimiters.')
    if args.image.startswith('-') or not args.image:
        parser.error('Invalid local image')
    volume = LIVE if saving else args.volume
    if not saving and (not re.fullmatch('karabakom-recovered-[a-zA-Z0-9_-]+', volume)
                       or not re.fullmatch('[a-f0-9]{64}', args.digest)):
        parser.error('Use a fresh recovery volume and the original SHA-256 digest.')
    volumes = docker('volume', 'ls', '--format', '{{.Name}}')
    if saving and volume not in volumes:
        sys.exit('Local installation volume not found.')
    if not saving and volume in volumes:
        sys.exit('Recovery volume already exists. Choose a new name.')
    if docker('ps', '--filter', 'volume=' + LIVE, '--quiet'):
        sys.exit('Stop Karabakom and all writers before proceeding.')
    installation = f'type=volume,source={volume},target={HOME}'
    external = f'type=bind,source={folder},target=/backup'
    mounts = [installation + ',readonly', external] if saving else [external + ',readonly', installation]
    paths = [HOME, '/backup'] if saving else ['/backup', HOME, args.digest]
    result = docker('run', '--rm', '--pull=never', '--network=none', '--read-only',
                    '--user=10001:10001', '--cap-drop=ALL', '--security-opt=no-new-privileges',
                    '--tmpfs', '/tmp:rw,noexec,nosuid,size=64m', '--mount', mounts[0], '--mount', mounts[1],
                    '--entrypoint', 'java', args.image, '-cp', '/opt/karabakom/lib/*',
                    'org.karabakom.setup.ColdCopy', args.action, *paths)
    if len(result) != 1 or not re.fullmatch('[a-f0-9]{64}', result[0]) or (not saving and result[0] != args.digest):
        sys.exit('No verified result. Quarantine the destination.')
    if saving:
        print('Keep this SHA-256 digest separately:', result[0])
    else:
        print('Verified offline copy in', volume, '(not activated).')


if __name__ == '__main__':
    try:
        main()
    except (OSError, subprocess.CalledProcessError):
        sys.exit('Recovery command failed. Preserve the source and quarantine any partial output.')
