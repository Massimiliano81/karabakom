# SPDX-License-Identifier: Apache-2.0
"""Exercise the installed Python provider wheel against the packaged HTTPS server."""
import hashlib
import json
import os
from pathlib import Path
import subprocess
import time
from uuid import uuid4

from consumer_scenarios import fixture
from karabakom_provider import Client, Instance, ProviderError

ORIGINS = {'OpenApi': '1', 'Mcp': '2026-07-28', 'A2a': '7'}
SCOPES = 'registration:submit registration:read integration:write integration:read'


def configure(policy, directory):
    # Reuse the repository's exact supplied-document fixtures and source pins.
    provider, = (fixture.ROOT / 'libraries/karabakom-provider-sdk/target').glob('karabakom-provider-sdk-*.jar')
    cp = os.pathsep.join([fixture.CP, str(provider), str(directory)])
    files = ['RegistrationCheck', 'RegistryCheck', 'PackagedNativeCheck']
    files += ['Packaged' + name + 'Check' for name in ORIGINS]
    subprocess.run([fixture.JAVA.with_name('javac'), '-proc:none', '-cp', cp, '-d', directory,
                    *(Path(__file__).with_name(f + '.java') for f in files)], check=True, timeout=90)
    sources, pins = {}, {}
    assignments = {'urn:fixture:native:asset': 'native', 'urn:fixture:native:asset:v1': 'native'}
    for name in ORIGINS:
        subprocess.run([fixture.JAVA, '-cp', cp, 'Packaged' + name + 'Check', 'prepare-source', directory],
                       check=True, timeout=30)
        raw = (directory / (name.lower() + '-source.json')).read_bytes()
        resource = f'urn:fixture:{name.lower()}:source'
        sources[resource] = json.loads(raw)['id']
        pins[sources[resource]] = hashlib.sha256(raw).hexdigest()
        assignments[resource] = 'native'
    policy = policy.replace('    assignments:\n',
                            f'    import-sources: {json.dumps(sources)}\n'
                            f'    import-configurations: {json.dumps(pins)}\n    assignments:\n'
                            + ''.join(f"      '{iri}': native\n" for iri in assignments))
    policy = policy.replace("panel: {principal: panel, enabled: true, permissions: ['runtime:register']",
                            "panel: {principal: panel, enabled: true, permissions: ['runtime:register', 'runtime:heartbeat', 'runtime:deregister']")
    catalog = ['urn:karabakom:catalog:standard-read',
               'urn:karabakom:catalog:namespace:' + hashlib.sha256(b'urn:fixture:work:').hexdigest()]
    operators = {
        'application-assessor': dict(permissions=['registry:read', 'registry:validate'],
                                     resources=list(sources) + catalog),
        'application-uniqueness': dict(permissions=['registry:read'], resources=catalog),
    }
    policy = policy.replace('      providers:\n', '      operators: ' + json.dumps(operators) + '\n      providers:\n')
    grant = dict(principal='first', enabled=True, permissions=SCOPES.split(),
                 **{'allowed-resource-namespaces': [f'urn:fixture:{p}:' for p in ('native','mcp','a2a','openapi')]})
    return policy.replace('      consumers:\n', '        native: ' + json.dumps(grant) + '\n      consumers:\n')


def packet():
    root = "https://karabakom.org/karabakom/ontology/"
    asset = "urn:fixture:native:asset"
    revision = asset + ":v1"
    kind = "http://www.w3.org/1999/02/22-rdf-syntax-ns#type"
    rows = [(asset, kind, f"<{root}asset/Application>"),
            (revision, kind, f"<{root}core/ResourceVersion>"),
            (revision, root + "core/isVersionOf", f"<{asset}>"),
            (revision, root + "core/versionIdentifier", '"1"')]
    return ''.join(f'<{s}> <{p}> {o} <urn:registration:assertions> .\n' for s, p, o in rows).encode()


def check(api):
    origin = api.rest.removesuffix('/api/v1/')
    ca = str(api.work / 'cert.pem')
    client = Client(origin, api.composition, api.token('first', scope=SCOPES), ca_file=ca, timeout=35)
    first = client.native('first', packet())
    again = client.native('first', packet())
    fresh = client.native('second', packet())
    assert again.replayed and first.registration_id == again.registration_id
    assert not first.replayed and not fresh.replayed and fresh.registration_id != first.registration_id
    for key, data, status in [('first', packet() + b'\n', 409),
                              ('foreign', packet().replace(b'fixture:native:', b'fixture:foreign:'), 403)]:
        try:
            client.native(key, data)
        except ProviderError as error:
            assert error.status == status, error.code
        else:
            raise AssertionError('Expected refusal')
    print('Native replay, fresh receipt, conflict and ownership passed', flush=True)
    for name, revision in ORIGINS.items():
        adapter = name.lower()
        source = json.loads((api.work / f'{adapter}-source.json').read_bytes())
        data = (api.work / f'{adapter}.json').read_bytes()
        if adapter == 'mcp':
            catalog = json.loads(data)
            page = json.loads(catalog['page0'])
            tool = page['result']['tools'][0]
            evidence = json.dumps(dict(skillId=tool['name'], schemaDialect='json-schema-2020-12',
                                       inputSchema=tool['inputSchema'], outputSchema=tool.pop('outputSchema'))).encode()
            catalog['page0'] = json.dumps(page)
            data = json.dumps(catalog).encode()
        args = (adapter, source, adapter, uuid4(), revision, data)
        receipt = client.technical(*args)
        retry = client.technical(*args)
        assert not receipt.replayed and retry.replayed and retry.registration_id == receipt.registration_id
        another = client.technical(adapter, source, adapter + '-new', uuid4(), revision, data)
        assert not another.replayed and another.registration_id != receipt.registration_id
        print(adapter, 'intake, exact replay and fresh receipt passed', flush=True)
        if adapter == 'a2a':
            evidence = (api.work / 'a2a-supplement.json').read_bytes()
        if adapter in ('mcp', 'a2a'):
            args = (adapter, receipt.registration_id, 'OrchestrateInternalWork', uuid4(), evidence)
            state = client.supplement(*args)
            assert client.supplement(*args) == state
            assert client.supplement(*args[:3], uuid4(), evidence) == state
            print(adapter, 'supplement replay and fresh identical assertion passed', flush=True)
    token = api.token('panel', scope='runtime:register runtime:heartbeat runtime:deregister')
    runtime = Client(origin, api.composition, token, ca_file=ca)
    ns = 'urn:fixture:factory:panel:'
    instance = Instance('python-one', ns + '1', (ns + 'Offer1',), (ns + 'Binding1',))
    with runtime.online(instance) as session:
        lease = session.check()
        assert runtime.register(instance).generation == lease.generation
        time.sleep(8)
        updated = session.check()
        assert updated.expires > lease.expires and updated.generation == lease.generation
        runtime.deregister(updated)
        for _ in range(60):
            if session.check().generation != updated.generation:
                break
            time.sleep(0.1)
        else:
            raise AssertionError('Lost session was not re-registered')
        current = session.check()
    replacement = runtime.register(instance)
    assert replacement.generation != current.generation
    try:
        runtime.heartbeat(lease)
    except ProviderError as error:
        assert error.status == 409 and error.code == 'STALE_GENERATION'
    else:
        raise AssertionError('Stale generation accepted')
    runtime.deregister(replacement)
    print('Automatic heartbeat, removal and stale generation protection passed')


if __name__ == '__main__':
    if not __debug__:
        raise RuntimeError('Assertions required')
    fixture.run('native', verification=check, provider_test=configure)
