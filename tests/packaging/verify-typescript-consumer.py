# SPDX-License-Identifier: Apache-2.0
"""Install a local npm tarball and exercise it against the packaged HTTPS fixture."""
import json
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile
from consumer_scenarios import fixture, check


class Failure(Exception):
    def __init__(self, code):
        super().__init__(code)
        self.code = code


def verify(api):
    class Client:
        rest = False

        def __init__(self, url, token, *, ca_file):
            self.url = url
            self.token = token
            self.ca = ca_file

        def call(self, operation, query):
            request = dict(url=self.url, token=self.token, rest=self.rest, operation=operation, input=query)
            process = subprocess.run(['node', 'probe.mjs'], cwd=consumer,
                                     env=dict(fixture.PROCESS_ENV, NODE_EXTRA_CA_CERTS=self.ca),
                                     input=json.dumps(request).encode(), capture_output=True,
                                     check=True, timeout=30)
            result = json.loads(process.stdout)
            if 'error' in result:
                raise Failure(result['error'])
            return result

        def search(self, query):
            return self.call('search', query)

        def describe(self, query):
            return self.call('describe', query)

        def concepts(self, query):
            return self.call('concepts', query)

    class RestClient(Client):
        rest = True

    check(api, Client, RestClient, Failure)


if __name__ == '__main__':
    if not __debug__:
        raise RuntimeError('Assertions required')
    with tempfile.TemporaryDirectory() as consumer:
        package = Path(sys.argv[1]).resolve(strict=True)
        shutil.copyfile(Path(__file__).with_name('typescript-consumer-probe.mjs'), Path(consumer) / 'probe.mjs')
        subprocess.run([shutil.which('npm'), 'install', '--offline', '--ignore-scripts', '--no-fund',
                        '--no-audit', str(package)], cwd=consumer, check=True, timeout=60)
        fixture.run('native', verification=verify)
