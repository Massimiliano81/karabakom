# SPDX-License-Identifier: Apache-2.0
"""Read-only Karabakom discovery over authenticated HTTPS."""
from collections.abc import Callable
import http.client
import json
import math
import re
import ssl
from typing import Literal, NotRequired, TypedDict, get_args, get_origin, is_typeddict
from urllib.parse import urlsplit
from uuid import uuid4

from .models import Candidate, ConceptInput, ConceptOutput, DetailInput, DetailOutput, Field, Response, Search

__all__ = ['Client', 'RestClient', 'Choices', 'KarabakomError', 'Search', 'Field', 'Response', 'Candidate',
           'ConceptInput', 'ConceptOutput', 'DetailInput', 'DetailOutput']
_VERSION = '2026-07-28'
_LIMIT = 4 * 1024 * 1024


class KarabakomError(Exception):
    """Stable error code and optional HTTP status. Never includes request or response bodies."""

    def __init__(self, code: str, status: int | None = None):
        self.code = code
        self.status = status
        super().__init__(f'HTTP {status} {code}' if status else code)


def _matches(value, model):
    origin = get_origin(model)
    if origin is NotRequired:
        return _matches(value, get_args(model)[0])
    if origin is Literal:
        return value in get_args(model)
    if origin is list:
        return isinstance(value, list) and all(_matches(item, get_args(model)[0]) for item in value)
    if is_typeddict(model):
        return (isinstance(value, dict) and model.__required_keys__ <= value.keys()
                and all(_matches(value[k], t) for k, t in model.__annotations__.items() if k in value))
    return type(value) is (origin or model)


def _error_code(value, fallback):
    return value if isinstance(value, str) and re.fullmatch('[A-Z][A-Z0-9_]{0,80}', value) else fallback


class _Transport:
    def __init__(self, endpoint: str, token: str | Callable[[], str], *,
                 ca_file: str | None = None, timeout: float = 10):
        url = urlsplit(endpoint)
        if (url.scheme != 'https' or not url.hostname or url.username is not None or url.port == 0
                or '?' in endpoint or '#' in endpoint or '\\' in endpoint or not endpoint.isascii()
                or any(c.isspace() or not c.isprintable() for c in endpoint)):
            raise ValueError('Expected an HTTPS endpoint without credentials, query or fragment')
        if not math.isfinite(timeout) or timeout <= 0:
            raise ValueError('Expected a positive finite timeout')
        self._url, self._token, self._timeout = url, token, timeout
        self._tls = ssl.create_default_context(cafile=ca_file)

    def _post(self, path, body, headers):
        data = json.dumps(body, allow_nan=False).encode()
        token = self._token() if callable(self._token) else self._token
        if not isinstance(token, str) or not re.fullmatch(r'[A-Za-z0-9._~+/-]+=*', token):
            raise ValueError('Expected a bearer token')
        return self._request('POST', path, data, {'Authorization': 'Bearer ' + token,
                                                  'Content-Type': 'application/json', **headers})

    def _request(self, method, path, data, headers):
        conn = http.client.HTTPSConnection(self._url.hostname, self._url.port,
                                           context=self._tls, timeout=self._timeout)
        try:
            conn.request(method, path, data, headers)
            reply = conn.getresponse()
            raw = reply.read(_LIMIT + 1)
            if reply.status != 200:
                try:
                    error = json.loads(raw)
                except (ValueError, RecursionError):
                    error = {}
                code = error.get('code') if isinstance(error, dict) else None
                raise KarabakomError(_error_code(code, 'HTTP_ERROR'), reply.status)
            if len(raw) > _LIMIT:
                raise KarabakomError('RESPONSE_TOO_LARGE')
            if reply.length or reply.headers.get_content_type() != 'application/json':
                raise KarabakomError('INVALID_RESPONSE')
            result = json.loads(raw)
            if not isinstance(result, dict):
                raise KarabakomError('INVALID_RESPONSE')
            return result
        except TimeoutError:
            raise KarabakomError('TIMEOUT') from None
        except ssl.SSLError:
            raise KarabakomError('TLS_ERROR') from None
        except (OSError, http.client.HTTPException):
            raise KarabakomError('TRANSPORT_ERROR') from None
        except (ValueError, RecursionError):
            raise KarabakomError('INVALID_RESPONSE') from None
        finally:
            conn.close()

    def _call(self, tool, request):
        raise NotImplementedError

    def search(self, request: Search) -> Response:
        """Return the server's ordered compatible, conditional and rejected groups."""
        if not _matches(request, Search):
            raise ValueError('Invalid search request')
        result = self._call('semantic_search', request)
        if not _matches(result, Response) or result['composition'] != request['composition']:
            raise KarabakomError('INVALID_RESPONSE')
        return result


class Choices(TypedDict):
    composition: str
    snapshot: str
    maxResults: int
    inputs: dict[str, str]
    outputs: dict[str, str]


class RestClient(_Transport):
    """Search using a REST origin and a token for the installation audience."""

    def bootstrap(self) -> dict:
        """Read the public v1 index without invoking the token supplier."""
        if self._url.path not in ('', '/'):
            raise ValueError('Supply the REST origin without a path')
        index = self._request('GET', '/.well-known/karabakom', None, {'Accept': 'application/json'})
        rest = index.get('rest')
        if (index.get('version') != '1' or index.get('authentication') != '/api/v1/auth/configuration'
                or ('instructions' in index and not isinstance(index['instructions'], str))
                or ('mcp' in index and not isinstance(index['mcp'], str))
                or not isinstance(rest, dict) or rest.get('method') != 'POST'
                or rest.get('scope') != 'discovery:read'
                or rest.get('choices') != '/api/v1/discovery/choices'
                or rest.get('search') != '/api/v1/discovery/search'):
            raise KarabakomError('INVALID_RESPONSE')
        return index

    def choices(self) -> Choices:
        """Bootstrap and read authorized input/output meanings from the same origin."""
        path = self.bootstrap()['rest']['choices']
        result = self._post(path, {}, {'Accept': 'application/json'})
        if (not isinstance(result.get('composition'), str)
                or not re.fullmatch('[a-f0-9]{64}', result['composition'])
                or not isinstance(result.get('snapshot'), str) or not result['snapshot']
                or type(result.get('maxResults')) is not int or not 1 <= result['maxResults'] <= 10
                or any(not isinstance(result.get(k), dict)
                       or not all(isinstance(v, str) for v in result[k].values()) for k in ('inputs', 'outputs'))):
            raise KarabakomError('INVALID_RESPONSE')
        return result

    def _call(self, tool, request):
        if self._url.path not in ('', '/'):
            raise ValueError('Supply the REST origin without a path')
        return self._post('/api/v1/discovery/search', request, {'Accept': 'application/json'})


class Client(_Transport):
    """Use the exact MCP resource URL and a bearer token issued for that resource."""

    def _call(self, tool, request):
        identity = str(uuid4())
        meta = {'io.modelcontextprotocol/protocolVersion': _VERSION,
                'io.modelcontextprotocol/clientInfo': {'name': 'karabakom-consumer', 'version': '0.1.0.dev1'},
                'io.modelcontextprotocol/clientCapabilities': {}}
        body = {'jsonrpc': '2.0', 'id': identity, 'method': 'tools/call',
                'params': {'name': tool, 'arguments': request, '_meta': meta}}
        reply = self._post(self._url.path or '/', body, {'Mcp-Method': 'tools/call', 'Mcp-Name': tool,
                           'MCP-Protocol-Version': _VERSION, 'Accept': 'application/json, text/event-stream'})
        if reply.get('id') != identity or reply.get('jsonrpc') != '2.0':
            raise KarabakomError('INVALID_RESPONSE')
        if 'error' in reply:
            raise KarabakomError('RPC_ERROR')
        result = reply.get('result')
        if not isinstance(result, dict):
            raise KarabakomError('INVALID_RESPONSE')
        if result.get('isError'):
            try:
                code = result['content'][0]['text']
            except (TypeError, KeyError, IndexError):
                code = None
            raise KarabakomError(_error_code(code, 'TOOL_ERROR'))
        return result.get('structuredContent')

    def describe(self, request: DetailInput) -> DetailOutput:
        """Read an authorized offering, contract or binding by exact revision."""
        if not _matches(request, DetailInput):
            raise ValueError('Invalid description request')
        result = self._call('semantic_describe', request)
        if not _matches(result, DetailOutput) or any(result[k] != request[k] for k in ('kind', 'iri')):
            raise KarabakomError('INVALID_RESPONSE')
        return result

    def concepts(self, request: ConceptInput) -> ConceptOutput:
        """Look up installed concepts and the composition identity."""
        if not _matches(request, ConceptInput):
            raise ValueError('Invalid concept request')
        result = self._call('semantic_concepts', request)
        if not _matches(result, ConceptOutput):
            raise KarabakomError('INVALID_RESPONSE')
        return result


from .machine import Karabakom

__all__.append('Karabakom')
