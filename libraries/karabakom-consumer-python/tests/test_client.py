# SPDX-License-Identifier: Apache-2.0
import json
import ssl
import unittest
from unittest.mock import patch, Mock

from karabakom_consumer import Client, RestClient, KarabakomError

BASE = {'composition': 'a' * 64, 'capability': 'urn:test:temperature'}
EMPTY = dict(composition=BASE['composition'], snapshot='s', evaluatedAt='t', truncated=False,
             compatible=[], conditional=[], rejected=[])


def row(revision, availability='ACTIVE'):
    return dict(provider='p', asset='a', capability=BASE['capability'], offering=revision,
                contract='contract-' + revision, binding='binding-' + revision, availability=availability,
                evidence='direct', contractEvidence=[], outcome='ESTABLISHED', semanticOutcome='ESTABLISHED',
                bindingOutcome='ESTABLISHED', contractAssessment=dict(conditions=[], outcome='ESTABLISHED'),
                governance=dict(code='test', outcome='ESTABLISHED', evidence=[], providerAccess=[]))


class ClientTests(unittest.TestCase):
    def setUp(self):
        mock = patch('http.client.HTTPSConnection')
        self.http = mock.start()
        self.addCleanup(mock.stop)
        self.conn = self.http.return_value
        self.reply = self.conn.getresponse.return_value
        self.reply.status = 200
        self.reply.length = 0
        self.reply.headers.get_content_type.return_value = 'application/json'
        self.reply.read.return_value = json.dumps(EMPTY).encode()
        self.client = RestClient('https://example.test', 'fixture', timeout=7)

    def test_bootstrap_before_authenticated_choices(self):
        index = dict(version='1', authentication='/api/v1/auth/configuration',
                     rest=dict(method='POST', scope='discovery:read', choices='/api/v1/discovery/choices',
                               search='/api/v1/discovery/search'))
        choices = dict(composition='a' * 64, snapshot='s', maxResults=10, inputs={}, outputs={'urn:one': 'One'})
        token = Mock(return_value='fixture')
        client = RestClient('https://example.test', token)
        self.reply.read.side_effect = [json.dumps(item).encode() for item in (index, choices)]
        self.assertEqual(client.choices(), choices)
        get, post = self.conn.request.call_args_list
        self.assertEqual(get.args[:3], ('GET', '/.well-known/karabakom', None))
        self.assertNotIn('Authorization', get.args[3])
        self.assertEqual(post.args[:3], ('POST', '/api/v1/discovery/choices', b'{}'))
        self.assertEqual(post.args[3]['Authorization'], 'Bearer fixture')
        index['rest']['choices'] = 'https://other.invalid'
        self.reply.read.side_effect = [json.dumps(index).encode()]
        with self.assertRaises(KarabakomError):
            client.choices()
        token.assert_called_once()

    def test_https(self):
        for url in ('http://a', 'https://x@y', 'https://a/?x', 'https://a#x', 'https://a\\b'):
            with self.assertRaises(ValueError):
                Client(url, 'fixture')
        for timeout in (0, -1, float('nan'), float('inf')):
            with self.assertRaises(ValueError):
                Client('https://example.test', 'fixture', timeout=timeout)
        self.client.search(BASE)
        kwargs = self.http.call_args.kwargs
        self.assertTrue(kwargs['context'].check_hostname)
        self.assertEqual(kwargs['context'].verify_mode, ssl.CERT_REQUIRED)
        self.assertEqual(kwargs['timeout'], 7)

    def test_no_retry_or_redirect(self):
        for status in (301, 307, 401, 403, 429, 503):
            self.reply.status = status
            self.reply.read.return_value = b'{"code":"DENIED","details":"private"}'
            with self.assertRaises(KarabakomError) as error:
                self.client.search(BASE)
            self.assertEqual(error.exception.status, status)
            self.assertNotIn('private', str(error.exception))
        self.assertEqual(self.conn.request.call_count, 6)

    def test_token_supplier_and_scope(self):
        token = Mock(side_effect=['one', 'two'])
        client = RestClient('https://example.test', token)
        self.reply.read.side_effect = [json.dumps(dict(EMPTY, compatible=[row('visible')])).encode(), b'{}']
        self.assertEqual(client.search(BASE)['compatible'][0]['offering'], 'visible')
        self.reply.status = 403
        with self.assertRaises(KarabakomError):
            client.search(BASE)
        self.assertEqual([call.args[3]['Authorization'] for call in self.conn.request.call_args_list],
                         ['Bearer one', 'Bearer two'])

    def test_filters_unchanged(self):
        for extra in ({}, {'includeUnavailable': False}, {'requireInputSchema': True},
                      {'requireOutputSchema': True}, {'requireInputSchema': True, 'requireOutputSchema': True},
                      {'requireInputSchema': False, 'requireOutputSchema': False}):
            self.client.search({**BASE, **extra})
            self.assertEqual(json.loads(self.conn.request.call_args.args[2]), {**BASE, **extra})
        with self.assertRaises(ValueError):
            self.client.search(dict(BASE, includeUnavailable=1))

    def test_order_and_optional_evidence(self):
        first, second = row('z'), row('a', 'UNKNOWN')
        del second['binding']
        first['technical'] = dict(operation='op', fields=[], unsupportedSlots=[])
        result = dict(EMPTY, compatible=[first, second], conditional=[row('c', 'NO_ACTIVE_INSTANCE')],
                      rejected=[row('d')], truncated=True)
        self.reply.read.return_value = json.dumps(result).encode()
        self.assertEqual(self.client.search(dict(BASE, includeUnavailable=True)), result)

    def test_no_partial_success(self):
        for body in (b'{', b'{}', b'[]', b'x' * (4 * 1024 * 1024 + 1),
                     json.dumps(dict(EMPTY, composition='other')).encode(),
                     json.dumps(dict(EMPTY, rejected=[row('ok'), {}])).encode()):
            self.reply.read.return_value = body
            with self.assertRaises(KarabakomError):
                self.client.search(BASE)

    def test_transport(self):
        for error, code in ((TimeoutError, 'TIMEOUT'), (ssl.SSLError, 'TLS_ERROR'), (OSError, 'TRANSPORT_ERROR')):
            self.conn.request.side_effect = error
            with self.assertRaisesRegex(KarabakomError, code):
                self.client.search(BASE)
            self.conn.close.assert_called()

    def test_rpc_errors(self):
        client = Client('https://example.test/mcp', 'fixture')
        for reply, code in (({'id': 'wrong'}, 'INVALID_RESPONSE'), ({'error': {}}, 'RPC_ERROR'),
                            ({'result': {'isError': True, 'content': [{'text': 'RATE_LIMITED'}]}}, 'RATE_LIMITED')):
            with patch('karabakom_consumer.uuid4', return_value='id'):
                self.reply.read.return_value = json.dumps({'jsonrpc': '2.0', 'id': 'id', **reply}).encode()
                with self.assertRaisesRegex(KarabakomError, code):
                    client.search(BASE)

    def test_description_revision(self):
        client = Client('https://example.test/mcp', 'fixture')
        with patch.object(client, '_call', return_value=dict(composition='c', snapshot='s', kind='CONTRACT',
                                                             iri='wrong', parameters=[])):
            with self.assertRaises(KarabakomError):
                client.describe({'kind': 'CONTRACT', 'iri': 'expected'})

    def test_revision_membership_follows_each_response(self):
        old, replacement = row('old'), row('new')
        other = row('other')
        # Simulated server projections before and after publication and withdrawal.
        groups = [[old, other], [old], [old, other], [replacement, other], [other], []]
        self.reply.read.side_effect = [
            json.dumps(dict(EMPTY, snapshot=str(index), compatible=items)).encode()
            for index, items in enumerate(groups)]
        limited = RestClient('https://example.test', 'narrow')
        for index, client in enumerate((self.client, limited, self.client, self.client, self.client, limited)):
            result = client.search(BASE)
            self.assertEqual(result['snapshot'], str(index))
            self.assertEqual(result['compatible'], groups[index])

    def test_catalog_denial_does_not_fall_back(self):
        self.reply.status = 403
        self.reply.read.return_value = b'{"code":"FORBIDDEN"}'
        with self.assertRaisesRegex(KarabakomError, 'FORBIDDEN'):
            self.client.search(dict(BASE, includeUnavailable=True))
        self.conn.request.assert_called_once()
        self.assertIs(json.loads(self.conn.request.call_args.args[2])['includeUnavailable'], True)
