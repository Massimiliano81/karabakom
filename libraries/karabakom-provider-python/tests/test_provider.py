# SPDX-License-Identifier: Apache-2.0
import hashlib
import json
import ssl
import unittest
from unittest.mock import Mock, patch
from uuid import uuid4

from karabakom_provider import Client, Instance, ProviderError, Session

ORIGIN = 'https://example.test'
COMP = 'a' * 64
DATA = b'fixture'
INSTANCE = Instance('replica-1', 'urn:demo:app1', ('urn:demo:offer1',))
TIME = '2026-01-01T10:00:00Z'


def receipt():
    identity = str(uuid4())
    return dict(registrationId=identity, provider='example', composition=COMP, status='ADMITTED',
                digest=hashlib.sha256(DATA).hexdigest(), received=TIME, location='/api/v1/registrations/' + identity)


def runtime():
    return dict(provider='example', generation=str(uuid4()), state='ACTIVE', registered=TIME, heartbeat=TIME,
                expires='2026-01-01T10:00:07Z', snapshot=str(uuid4()), heartbeatSeconds=2,
                instance=dict(instanceId='replica-1', composition=COMP, asset=INSTANCE.asset,
                              offerings=list(INSTANCE.offerings), bindings=[]))


class ProviderTests(unittest.TestCase):
    def setUp(self):
        patcher = patch('http.client.HTTPSConnection')
        self.http = patcher.start()
        self.addCleanup(patcher.stop)
        self.conn = self.http.return_value
        self.reply = self.conn.getresponse.return_value
        self.reply.length = 0
        self.reply.headers.get_content_type.return_value = 'application/json'
        self.client = Client(ORIGIN, COMP, 'fixture')

    def respond(self, obj, status=200):
        self.reply.status = status
        self.reply.read.return_value = json.dumps(obj).encode()
        self.reply.getheader.return_value = obj.get('location')

    def test_https_only(self):
        for origin in ('http://a', 'https://x@y', 'https://a/?x', 'https://a#x', 'https://x/api'):
            with self.assertRaises(ValueError):
                Client(origin, COMP, 'fixture')
        self.respond(receipt(), 202)
        self.client.native('key', DATA)
        tls = self.http.call_args.kwargs['context']
        self.assertTrue(tls.check_hostname)
        self.assertEqual(tls.verify_mode, ssl.CERT_REQUIRED)

    def test_exact_delivery_after_timeout(self):
        self.respond(receipt())
        self.conn.request.side_effect = [TimeoutError, None]
        result = self.client.native('stable', DATA)
        self.assertTrue(result.replayed)
        first, retry = self.conn.request.call_args_list
        self.assertEqual(first, retry)
        self.assertEqual(first.args[3]['Idempotency-Key'], 'stable')
        self.assertEqual(first.args[2], DATA)

    def test_conflict_and_redirect_are_final(self):
        for code in (302, 401, 403, 409, 429, 503):
            self.respond({'code': 'REFUSED', 'message': 'sensitive'}, code)
            with self.assertRaises(ProviderError) as err:
                self.client.native('key', DATA)
            self.assertEqual(err.exception.status, code)
            self.assertNotIn('sensitive', str(err.exception))
        self.assertEqual(self.conn.request.call_count, 6)

    def test_mismatch_refused(self):
        for change in (dict(location='https://other.invalid'), dict(digest='b' * 64),
                       dict(composition='b' * 64), dict(received='yesterday'), dict(registrationId=None)):
            self.respond({**receipt(), **change})
            with self.assertRaisesRegex(ProviderError, 'INVALID_RECEIPT'):
                self.client.native('key', DATA)

    def test_technical_bodies(self):
        for origin in ('openapi', 'mcp', 'a2a'):
            attempt = uuid4()
            source = dict(id=str(uuid4()), format=dict(sourceType=origin, mediaType='application/json', version='1'),
                          adapter=dict(id=origin, version='1'), configuration='demo')
            for doc in (None, DATA):
                self.respond(receipt(), 202)
                self.client.technical(origin, source, 'key', attempt, 'v1', doc)
                _, path, body, _ = self.conn.request.call_args.args
                payload = json.loads(body)
                self.assertEqual(payload['attempt'], str(attempt))
                self.assertEqual('documentBase64' in payload, doc is not None)
                self.assertEqual(path.endswith('/acquire'), doc is None)
                self.assertEqual(payload['source'], source)

    def test_supplement(self):
        for origin in ('mcp', 'a2a'):
            registration, attempt = uuid4(), uuid4()
            self.respond(dict(registrationId=str(registration), state='PRIVATE_QUALIFICATION'), 202)
            self.client.supplement(origin, registration, 'example', attempt, DATA)
            self.assertEqual(json.loads(self.conn.request.call_args.args[2])['attempt'], str(attempt))

    def test_credentials(self):
        for token in ('bad\nheader', Mock(side_effect=RuntimeError('sensitive'))):
            with self.assertRaises(ProviderError) as err:
                Client(ORIGIN, COMP, token).native('key', DATA)
            self.assertNotIn('sensitive', str(err.exception))
        self.http.assert_not_called()

    def test_invalid_leases(self):
        for change in (dict(provider=''), dict(generation='bad'), dict(state='UNKNOWN'), dict(heartbeatSeconds=7)):
            self.respond({**runtime(), **change})
            with self.assertRaisesRegex(ProviderError, 'INVALID_LEASE'):
                self.client.register(INSTANCE)
        with self.assertRaises(ValueError):
            Instance('../x', 'urn:a')

    def test_generation_is_private_and_pinned(self):
        self.respond(runtime())
        lease = self.client.register(INSTANCE)
        self.assertNotIn(str(lease.generation), repr(lease))
        self.respond(runtime())
        with self.assertRaisesRegex(ProviderError, 'INVALID_LEASE'):
            self.client.heartbeat(lease)
        self.assertEqual(self.conn.request.call_args.args[3]['Runtime-Lease'], str(lease.generation))

    def test_lease_is_bound_to_client(self):
        self.respond(runtime())
        lease = self.client.register(INSTANCE)
        other = Client('https://other.invalid', COMP, 'fixture')
        with self.assertRaises(ValueError):
            other.heartbeat(lease)
        self.conn.request.assert_called_once()

    def test_renewal_rules(self):
        for status, code in ((404, 'NOT_FOUND'), (409, 'EXPIRED_LEASE'), (409, 'STALE_GENERATION'), (403, 'DENIED')):
            client = Mock()
            self.respond(runtime())
            lease = self.client.register(INSTANCE)
            session = Session(client, lease)
            client.heartbeat.side_effect = ProviderError(code, status)
            client.register.return_value = self.client.register(INSTANCE)
            with patch.object(session._stop, 'wait', side_effect=[False, True]):
                session._run()
            if code in ('NOT_FOUND', 'EXPIRED_LEASE'):
                client.register.assert_called_once_with(INSTANCE)
                self.assertEqual(session.check(), client.register.return_value)
            else:
                client.register.assert_not_called()
                with self.assertRaisesRegex(ProviderError, code):
                    session.check()

    def test_cleanup_on_application_error(self):
        self.respond(runtime())
        with patch.object(self.client, 'deregister') as remove:
            with self.assertRaisesRegex(RuntimeError, 'application'):
                with self.client.online(INSTANCE):
                    raise RuntimeError('application')
            remove.assert_called_once()
