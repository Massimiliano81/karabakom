# SPDX-License-Identifier: Apache-2.0
"""Exercise the installed SDK without contacting a model, issuer or registry."""
from base64 import urlsafe_b64encode
import importlib.util
import json
import os
import unittest
from unittest.mock import patch, Mock

from karabakom_consumer import Client, Karabakom, KarabakomError
from test_client import BASE, EMPTY, row

ISSUER = 'https://id.test/realms/agent'
AUTH = {'issuer': ISSUER, 'bootstrap': False}
META = {'issuer': ISSUER, 'token_endpoint': ISSUER + '/token'}
TOKEN = dict(access_token='fixture', expires_in=60, token_type='Bearer')
CHOICES = dict(composition=BASE['composition'], snapshot='s', maxResults=10,
               inputs={}, outputs={'urn:temperature': 'Temperature'})


class MachineTests(unittest.TestCase):
    def setUp(self):
        self.kb = Karabakom('https://kb.test', 'agent', 'test-only', issuer=ISSUER)
        self.kb.bootstrap = Mock(return_value={'authentication': '/configuration'})

    @patch('karabakom_consumer.machine.monotonic')
    @patch('karabakom_consumer._Transport._request')
    def test_acquire_reuse_and_renew(self, request, clock):
        request.side_effect = [AUTH, META, TOKEN, EMPTY, EMPTY, AUTH, META, TOKEN, EMPTY]
        clock.return_value = 10
        self.kb.search(BASE)
        self.kb.search(BASE)
        self.assertEqual(request.call_count, 5)
        calls = request.call_args_list
        self.assertEqual(calls[1].args[1], '/realms/agent/.well-known/openid-configuration')
        self.assertEqual(calls[2].args[:3], ('POST', '/realms/agent/token',
                                            b'grant_type=client_credentials&scope=discovery%3Aread'))
        self.assertTrue(calls[2].args[3]['Authorization'].startswith('Basic '))
        self.assertEqual(calls[3].args[3]['Authorization'], 'Bearer fixture')
        clock.return_value = 61
        self.kb.search(BASE)
        self.assertEqual(request.call_count, 9)

    @patch('karabakom_consumer._Transport._request')
    def test_credentials_stay_on_trusted_route(self, request):
        for replies in ([dict(AUTH, issuer='https://other.test')],
                        [AUTH, dict(META, token_endpoint='https://other.test/token')],
                        [AUTH, dict(META, issuer='https://other.test')]):
            request.reset_mock()
            request.side_effect = replies
            with self.assertRaises(KarabakomError):
                self.kb.search(BASE)
            for call in request.call_args_list:
                self.assertNotIn('Authorization', call.args[3])

    @patch('karabakom_consumer._Transport._request')
    def test_invalid_token_fails_closed(self, request):
        request.side_effect = [AUTH, META, dict(TOKEN, expires_in=0)]
        with self.assertRaises(KarabakomError):
            self.kb.search(BASE)
        self.assertEqual(request.call_count, 3)


    @patch('karabakom_consumer._Transport._request')
    def test_separate_resource_and_audience(self, request):
        resource = 'https://mcp.test/api'
        kb = Karabakom('https://kb.test', 'agent', 'test-only', issuer=ISSUER, mcp=resource)
        kb.bootstrap = Mock(return_value={'authentication': '/configuration'})
        with self.assertRaisesRegex(KarabakomError, 'UNTRUSTED_MCP_RESOURCE'):
            kb.mcp.describe({'kind': 'CONTRACT', 'iri': 'urn:contract'})
        request.assert_not_called()
        kb.bootstrap.return_value['mcp'] = resource
        payload = urlsafe_b64encode(json.dumps({'aud': [resource]}).encode()).decode().rstrip('=')
        separate = 'x.' + payload + '.y'
        request.side_effect = [AUTH, META, TOKEN, EMPTY, AUTH, META, TOKEN,
                               AUTH, META, dict(TOKEN, access_token=separate)]
        kb.search(BASE)
        with self.assertRaisesRegex(KarabakomError, 'WRONG_MCP_AUDIENCE'):
            kb.mcp.describe({'kind': 'CONTRACT', 'iri': 'urn:contract'})
        self.assertEqual(kb.mcp._token(), separate)
        self.assertIn(b'resource=https%3A%2F%2Fmcp.test%2Fapi', request.call_args.args[2])
        self.assertEqual(kb._access_token(), 'fixture')


@unittest.skipUnless(importlib.util.find_spec('agents'), 'Install the openai extra')
class AgentTests(unittest.IsolatedAsyncioTestCase):
    async def test_contract_visibility_and_snapshot(self):
        from agents.tool_context import ToolContext
        ctx = ToolContext(context=None, tool_name="discover", tool_call_id="1", tool_arguments="{}")
        mcp = Mock(spec=Client)
        kb = Karabakom('https://kb.test', 'agent', 'test-only', mcp=mcp)
        kb.choices = Mock(return_value=CHOICES)
        kb.search = Mock(return_value=dict(EMPTY, compatible=[row('one')], rejected=[row('two')]))
        explore, discover, describe = kb.tools()
        self.assertEqual([t.name for t in (explore, discover, describe)], ['explore', 'discover', 'describe'])
        await discover.on_invoke_tool(ctx, '{"output_iri":"unknown","input_iris":[]}')
        kb.search.assert_not_called()
        await discover.on_invoke_tool(ctx, '{"output_iri":"urn:temperature","input_iris":[]}')
        await describe.on_invoke_tool(ctx, '{"contract":"contract-two"}')
        mcp.describe.assert_not_called()
        mcp.describe.return_value = dict(composition=BASE['composition'], snapshot='old', parameters=['sensor'])
        args = '{"contract":"contract-one"}'
        self.assertNotIn('sensor', str(await describe.on_invoke_tool(ctx, args)))
        mcp.describe.return_value['snapshot'] = 's'
        self.assertIn('sensor', str(await describe.on_invoke_tool(ctx, args)))

    async def test_luna_chat_completions_loop(self):
        import httpx2 as httpx
        from luna_agent import ask

        requests = []

        async def respond(client, request, **kwargs):
            requests.append(json.loads(request.content))
            index = len(requests)
            message = dict(role='assistant', content='Found service p')
            if index < 3:
                name, args = ('explore', {'offset': 0}) if index == 1 else (
                    'discover', {'output_iri': 'urn:temperature', 'input_iris': []})
                message = dict(role='assistant', content=None, tool_calls=[
                    dict(id=str(index), type='function', function=dict(name=name, arguments=json.dumps(args)))])
            return httpx.Response(200, request=request, json=dict(
                id='fixture', object='chat.completion', model='local', created=1,
                choices=[dict(index=0, message=message, finish_reason='tool_calls' if index < 3 else 'stop')]))

        env = dict(KB_URL='https://kb.test', KB_CLIENT_ID='agent', KB_CLIENT_SECRET='fixture-private',
                   LUNA_URL='http://luna.test/v1', LUNA_ALLOW_HTTP='1', LUNA_MODEL='local')
        with (patch.dict(os.environ, env, clear=True), patch.object(httpx.AsyncClient, 'send', respond),
              patch.object(Karabakom, 'choices', return_value=CHOICES),
              patch.object(Karabakom, 'search', return_value=dict(EMPTY, compatible=[row('one')])) as search):
            self.assertEqual(await ask('Temperature?'), 'Found service p')
        search.assert_called_once_with({'composition': BASE['composition'], 'maxResults': 10,
                                        'outputs': [{'meaning': 'urn:temperature'}]})
        self.assertIn('contract-one', str(requests[2]))
        self.assertNotIn('fixture-private', str(requests))
