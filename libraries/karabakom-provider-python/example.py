# SPDX-License-Identifier: Apache-2.0
"""Run once at startup, or maintain a previously published instance until shutdown."""
import argparse
from dataclasses import asdict
import json
import os
from pathlib import Path
import signal
import sys
import threading
from karabakom_provider import Client, Instance, ProviderError


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    commands = parser.add_subparsers(dest='operation', required=True)
    native = commands.add_parser('native')
    native.add_argument('document', type=Path)
    native.add_argument('key')
    native.add_argument('receipt', type=Path)
    online = commands.add_parser('online')
    online.add_argument('instance')
    online.add_argument('asset')
    online.add_argument('--offering', action='append', default=[])
    online.add_argument('--binding', action='append', default=[])
    args = parser.parse_args()
    client = Client(os.environ['KB_ORIGIN'], os.environ['KB_COMPOSITION'],
                    lambda: os.environ['KB_TOKEN'], ca_file=os.getenv('KB_CA_FILE'))
    if args.operation == 'native':
        receipt = client.native(args.key, args.document.read_bytes())
        # Use a fresh private destination. Never overwrite another registration's receipt.
        with os.fdopen(
                os.open(args.receipt, os.O_CREAT | os.O_EXCL | os.O_WRONLY, 0o600), 'w', encoding='utf-8') as file:
            json.dump(asdict(receipt), file, default=str)
        print('Saved registration receipt')
        return
    stop = threading.Event()
    for event in (signal.SIGTERM, signal.SIGINT):
        signal.signal(event, lambda *_: stop.set())
    pins = Instance(args.instance, args.asset, tuple(args.offering), tuple(args.binding))
    with client.online(pins) as session:
        while not stop.wait(1):
            session.check()


if __name__ == '__main__':
    try:
        main()
    except ProviderError as failure:
        sys.exit(str(failure))
