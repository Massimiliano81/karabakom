# SPDX-License-Identifier: Apache-2.0
"""Machine access to discovery. Only explicitly trusted origins can receive credentials."""
import json
import re
from base64 import b64encode, urlsafe_b64decode
from threading import Lock
from time import monotonic
from urllib.parse import quote_plus, urlencode, urlsplit

from . import Client, KarabakomError, RestClient, _Transport


class Karabakom(RestClient):
    """REST consumer with lazy OIDC client credentials and optional independent MCP access."""

    def __init__(self, url: str, client_id: str, client_secret: str, *,
                 issuer: str | None = None, ca_file: str | None = None,
                 timeout: float = 10, mcp: Client | str | None = None):
        super().__init__(url, self._access_token, ca_file=ca_file, timeout=timeout)
        if self._url.path not in ('', '/') or not client_id or not client_secret:
            raise ValueError('Expected an HTTPS origin and machine credentials')
        self._issuer = issuer
        pair = quote_plus(client_id) + ':' + quote_plus(client_secret)
        self._basic = 'Basic ' + b64encode(pair.encode()).decode()
        self._lock = Lock()
        self._tokens: dict[str | None, tuple[float, str]] = {}
        if isinstance(mcp, str):
            self.mcp = Client(mcp, lambda: self._access_token(mcp), ca_file=ca_file, timeout=timeout)
        else:
            self.mcp = mcp

    def _access_token(self, resource: str | None = None) -> str:
        with self._lock:
            expires, cached = self._tokens.get(resource, (0.0, ''))
            if monotonic() < expires:
                return cached
            index = self.bootstrap()
            if resource is not None and resource != index.get('mcp'):
                raise KarabakomError('UNTRUSTED_MCP_RESOURCE')
            auth = index['authentication']
            headers = {'Accept': 'application/json'}
            config = self._request('GET', auth, None, headers)
            issuer = config.get('issuer')
            if not isinstance(issuer, str) or config.get('bootstrap') is not False:
                raise KarabakomError('ISSUER_UNAVAILABLE')
            # Never follow a cross-origin issuer supplied solely by the installation.
            if (issuer != self._issuer if self._issuer is not None
                    else urlsplit(issuer).netloc != self._url.netloc):
                raise KarabakomError('UNTRUSTED_ISSUER')
            identity = _Transport(issuer, '', timeout=self._timeout)
            identity._tls = self._tls
            path = identity._url.path.rstrip('/') + '/.well-known/openid-configuration'
            metadata = identity._request('GET', path, None, headers)
            endpoint = metadata.get('token_endpoint')
            if (metadata.get('issuer') != issuer or not isinstance(endpoint, str)
                    or not endpoint.startswith(issuer.rstrip('/') + '/')
                    or any(c in endpoint for c in ('?', '#', '\\', '/../', '/./'))
                    or not endpoint.isascii() or any(c.isspace() or not c.isprintable() for c in endpoint)):
                raise KarabakomError('UNTRUSTED_TOKEN_ENDPOINT')
            form = dict(grant_type='client_credentials', scope='discovery:read')
            if resource is not None:
                form.update(resource=resource, scope='discovery:read describe:read')
            body = urlencode(form).encode()
            start = monotonic()
            result = identity._request('POST', urlsplit(endpoint).path, body, {
                **headers, 'Authorization': self._basic,
                'Content-Type': 'application/x-www-form-urlencoded'})
            ttl = result.get('expires_in')
            token = result.get('access_token')
            if (type(ttl) is not int or ttl <= 0 or not isinstance(token, str) or not token
                    or str(result.get('token_type')).lower() != 'bearer'):
                raise KarabakomError('INVALID_TOKEN_RESPONSE')
            if not re.fullmatch(r'[A-Za-z0-9._~+/-]+=*', token):
                raise KarabakomError('INVALID_TOKEN_RESPONSE')
            if resource is not None:
                _check_resource(token, resource)
            self._tokens[resource] = (start + ttl - min(30, ttl / 5), token)
            return token

    def tools(self):
        """Create a fresh set of OpenAI discovery tools for one agent session."""
        from .adapter import discovery_tools
        return discovery_tools(self, self.mcp)


def _check_resource(token: str, resource: str) -> None:
    """Prevent forwarding an installation token if the issuer ignored resource.

    This routing check grants no authority. The MCP server verifies the signed JWT.
    """
    try:
        _, payload, _ = token.split('.')
        claims = json.loads(urlsafe_b64decode(payload + '=' * (-len(payload) % 4)))
        if isinstance(claims, dict) and claims.get('aud') in (resource, [resource]):
            return
    except (ValueError, RecursionError):
        pass
    raise KarabakomError('WRONG_MCP_AUDIENCE')
