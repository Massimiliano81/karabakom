# SPDX-License-Identifier: Apache-2.0
"""Run the public examples with disposable identities and a packaged HTTPS server."""
import json
from pathlib import Path
import runpy
import subprocess
import sys
from uuid import uuid4

from consumer_scenarios import fixture
from karabakom_provider import Client, Instance

provider = runpy.run_path(str(Path(__file__).with_name('verify-python-provider.py')))
examples = fixture.ROOT / 'examples/integration'


def check(api):
    origin = api.rest.removesuffix('/api/v1/')
    ca = str(api.work / 'cert.pem')
    env = dict(fixture.PROCESS_ENV, KB_COMPOSITION=api.composition, KB_CA_FILE=ca)
    register = fixture.ROOT / 'libraries/karabakom-provider-python/example.py'
    search = fixture.ROOT / 'libraries/karabakom-consumer-python/example.py'
    token = api.token('first', scope=provider['SCOPES'])
    for name, revision in [('native', None), ('openapi', '1'), ('mcp', '2026-07-28'), ('a2a', '7')]:
        document = examples / (name + ('.nq' if name == 'native' else '.json'))
        options = []
        if revision:
            source = examples / f'{name}-source.json'
            assert source.read_bytes() == (api.work / source.name).read_bytes(), name
            options = ['--source', source, '--revision', revision, '--attempt', str(uuid4())]
        receipts = []
        for index in range(2):
            path = api.work / f'{name}-{index}.receipt'
            subprocess.run([sys.executable, register, name, document, name + '-1', path, *options],
                           env=dict(env, KB_ORIGIN=origin, KB_TOKEN=token), check=True, timeout=40)
            receipts.append(json.loads(path.read_bytes()))
        first, replay = receipts
        assert first['registration_id'] == replay['registration_id']
        assert not first['replayed'] and replay['replayed']
        print(name, 'accepted and replayed once', flush=True)

    # Publication is independent. Use an existing published temperature sensor.
    ns = 'urn:fixture:factory:'
    runtime = Client(origin, api.composition, api.token('panel',
                     scope='runtime:register runtime:heartbeat runtime:deregister'), ca_file=ca)
    instance = Instance('example-panel', ns + 'panel:1', (ns + 'panel:Offer1',), (ns + 'panel:Binding1',))
    reader = api.token('catalog', api.resource, 'concepts:read describe:read discovery:read')

    def visible(count):
        result = subprocess.run([sys.executable, search], check=True, timeout=30, stdout=subprocess.PIPE,
                                text=True, env=dict(env, KB_MCP_URL=api.resource, KB_TOKEN=reader,
                                                    KB_CAPABILITY=ns + 'temperature'))
        assert f'Compatible 0 Conditional {count} Rejected 0 Truncated False' in result.stdout, result.stdout
        if count:
            assert f'Check requirements {ns}panel:Offer1 ACTIVE' in result.stdout
        print(result.stdout.strip(), flush=True)

    visible(0)
    with runtime.online(instance):
        visible(1)
    visible(0)
    print('Published sensor visible only while online', flush=True)


if __name__ == '__main__':
    if not __debug__:
        raise RuntimeError('Assertions required')
    fixture.run('native', verification=check, provider_test=provider['configure'])
