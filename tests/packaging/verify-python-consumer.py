# SPDX-License-Identifier: Apache-2.0
"""Run the installed wheel against the existing protected four-provider fixture."""
import importlib.util
import json
import time
from pathlib import Path
from karabakom_consumer import Client, RestClient, KarabakomError

spec = importlib.util.spec_from_file_location('fixture', Path(__file__).with_name('verify-mcp.py'))
fixture = importlib.util.module_from_spec(spec)
spec.loader.exec_module(fixture)


def check(api):
    ca = str(api.work / 'cert.pem')
    origin = api.rest.removesuffix('/api/v1/')
    ns = 'urn:fixture:factory:'
    base = dict(composition=api.composition, capability=ns + 'temperature')
    catalog = dict(base, includeUnavailable=True)
    full = Client(api.resource, api.token('catalog', api.resource, 'concepts:read describe:read discovery:read'),
                  ca_file=ca)
    limited = Client(api.resource, api.token('limited', api.resource), ca_file=ca)
    for name, client, count in [('catalog', full, 4), ('limited', limited, 3)]:
        token = api.token(name)
        code, _, raw = fixture.request(api.tls, api.rest + 'discovery/search', 'POST',
                                      {'Authorization': 'Bearer ' + token, 'Content-Type': 'application/json'},
                                      json.dumps(catalog))
        assert code == 200
        reference = json.loads(raw)
        assert len(reference['conditional']) == count
        for result in (client.search(catalog), RestClient(origin, token, ca_file=ca).search(catalog)):
            for key in ('snapshot', 'composition', 'truncated', 'compatible', 'conditional', 'rejected'):
                assert result[key] == reference[key], (name, key)
        print(name, 'REST and MCP projections match', flush=True)
    def activate(instance_id):
        instance = dict(instanceId=instance_id, composition=api.composition, asset=ns + 'panel:1',
                        offerings=[ns + 'panel:Offer1'], bindings=[ns + 'panel:Binding1'])
        headers = {'Authorization': 'Bearer ' + api.token('panel', scope='runtime:register'),
                   'Content-Type': 'application/json'}
        status, _, _ = fixture.request(api.tls, api.rest + 'runtime/instances', 'POST', headers, json.dumps(instance))
        assert status == 200
        active = full.search(base)['conditional']
        assert [(r['offering'], r['binding'], r['availability']) for r in active] == [
            (ns + 'panel:Offer1', ns + 'panel:Binding1', 'ACTIVE')]

    def empty(query):
        result = full.search(query)
        assert not any(result[group] for group in ('compatible', 'conditional', 'rejected'))

    empty(base)
    activate('python-first')
    time.sleep(8)
    empty(dict(base, includeUnavailable=False))
    activate('python-second')
    print('Registration, final lease expiry and return passed', flush=True)
    # Both identities share the packaged ten-admission window. Wait in the test only.
    time.sleep(61)
    for i, o in ((False, False), (True, False), (False, True), (True, True)):
        query = dict(catalog, requireInputSchema=i, requireOutputSchema=o)
        result = full.search(query)
        if not (i or o):
            assert len(result['conditional']) == 4
        else:
            assert not any(result[k] for k in ('conditional', 'compatible', 'rejected'))
    print('operational and schema filters passed', flush=True)
    page = full.concepts({'mode': 'LABEL', 'value': 'software system', 'language': 'en', 'type': 'OWL_CLASS'})
    result = full.search(dict(fixture.pinned_contract(ns), composition=page['composition'],
                              requiredOutputClass=page['concepts'][0]['iri'], includeUnavailable=True))
    candidate = result['compatible'][0]
    for key in ('offering', 'contract', 'binding'):
        detail = full.describe({'kind': key.upper(), 'iri': candidate[key]})
        assert detail['snapshot'] == result['snapshot']
    try:
        Client(api.resource, api.token('limited', api.resource, 'describe:read'), ca_file=ca).describe(
            {'kind': 'BINDING', 'iri': ns + 'backup:Binding1'})
    except KarabakomError as error:
        assert error.code == 'RESOURCE_NOT_AVAILABLE', error.code
    else:
        raise AssertionError('Hidden binding disclosed')
    print('Concepts, description and restrictions passed')


if __name__ == '__main__':
    if not __debug__:
        raise RuntimeError('Assertions required')
    fixture.run('native', verification=check)
