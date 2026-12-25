# SPDX-License-Identifier: Apache-2.0
"""Karabakom provider intake and runtime leases. No review or publication commands."""
import base64
from collections.abc import Callable, Iterator
from contextlib import contextmanager
from dataclasses import dataclass, field
from datetime import datetime
import hashlib
import http.client
import json
import math
import re
import ssl
import threading
import time
from typing import Literal
from urllib.parse import urlsplit
from uuid import UUID

_REG = '/api/v1/registrations'
_RUNTIME = '/api/v1/runtime/instances'
_HEX = r'[0-9a-f]{64}'
_KEY = r'[A-Za-z0-9_-]{1,96}'
_ID = r'[A-Za-z0-9_-]{1,128}'
Origin = Literal['openapi', 'mcp', 'a2a']


class ProviderError(Exception):
    """Sanitized failure. A missing status means no usable HTTP response."""

    def __init__(self, code: str, status: int | None = None):
        self.code, self.status = code, status
        super().__init__(f'HTTP {status} {code}' if status else code)


@dataclass(frozen=True)
class Receipt:
    registration_id: UUID
    status: str
    provider: str
    composition: str
    digest: str
    received: datetime
    location: str
    replayed: bool


@dataclass(frozen=True)
class Instance:
    instance_id: str
    asset: str
    offerings: tuple[str, ...] = ()
    bindings: tuple[str, ...] = ()

    def __post_init__(self):
        if not re.fullmatch(_ID, self.instance_id) or not isinstance(self.asset, str) or not self.asset.strip():
            raise ValueError('Invalid instance')
        for pins in (self.offerings, self.bindings):
            if (not isinstance(pins, tuple) or not all(isinstance(p, str) and p.strip() for p in pins)
                    or len(set(pins)) != len(pins)):
                raise ValueError('Use tuples of distinct revision identifiers')


@dataclass(frozen=True)
class Lease:
    instance: Instance
    provider: str
    composition: str
    generation: UUID = field(repr=False)
    heartbeat_seconds: int
    expires: datetime
    snapshot: UUID
    _owner: object = field(repr=False, compare=False)


def _json(value, limit=131072):
    data = json.dumps(value, separators=(',', ':'), sort_keys=True, allow_nan=False).encode()
    if len(data) > limit:
        raise ValueError('Request too large')
    return data


def _document(data: bytes, limit=65536):
    if not isinstance(data, bytes) or not 0 < len(data) <= limit:
        raise ValueError('Expected nonempty document bytes within server limits')
    return base64.b64encode(data).decode('ascii')


def _time(value):
    stamp = datetime.fromisoformat(value)
    if stamp.tzinfo is None:
        raise ValueError()
    return stamp


def _uuid(value):
    if not isinstance(value, UUID):
        raise ValueError('Use a saved UUID')
    return str(value)


class Client:
    """Fixed HTTPS origin, composition and provider identity. The application supplies tokens."""

    def __init__(self, origin: str, composition: str, token: str | Callable[[], str], *,
                 ca_file: str | None = None, timeout: float = 10, attempts: int = 2):
        url = urlsplit(origin)
        if (url.scheme != 'https' or not url.hostname or url.username is not None or url.port == 0
                or url.path not in ('', '/') or any(c in origin for c in '?#\\')
                or not origin.isascii() or any(c.isspace() or not c.isprintable() for c in origin)):
            raise ValueError('Expected HTTPS origin')
        if not re.fullmatch(_HEX, composition):
            raise ValueError('Invalid composition')
        if not math.isfinite(timeout) or timeout <= 0 or type(attempts) is not int or not 1 <= attempts <= 3:
            raise ValueError('Use a positive timeout and one to three attempts')
        self._owner = object()
        self._url, self._composition, self._token = url, composition, token
        self._timeout, self._attempts = timeout, attempts
        self._tls = ssl.create_default_context(cafile=ca_file)

    def _exchange(self, method, path, body=None, headers=None, accepted=(200,)):
        # Encode once before entering this loop. Never change identity, key or payload on retry.
        for attempt in range(self._attempts):
            try:
                return self._send(method, path, body, headers or {}, accepted)
            except ProviderError as error:
                if attempt + 1 == self._attempts or error.code not in ('TRANSPORT_ERROR', 'TIMEOUT') or error.status:
                    raise
                time.sleep(0.1 * (attempt + 1))

    def _send(self, method, path, body, headers, accepted):
        try:
            token = self._token() if callable(self._token) else self._token
        except Exception:
            raise ProviderError('TOKEN_UNAVAILABLE') from None
        if not isinstance(token, str) or not re.fullmatch(r'[A-Za-z0-9._~+/-]+=*', token):
            raise ProviderError('INVALID_TOKEN')
        conn = http.client.HTTPSConnection(self._url.hostname, self._url.port,
                                           context=self._tls, timeout=self._timeout)
        try:
            request_headers = {'Authorization': 'Bearer ' + token, 'Accept': 'application/json', **headers}
            if body is not None:
                request_headers.setdefault('Content-Type', 'application/json')
            conn.request(method, path, body, request_headers)
            reply = conn.getresponse()
            raw = reply.read(65537)
            try:
                obj = json.loads(raw) if len(raw) <= 65536 and not reply.length else None
            except (ValueError, RecursionError):
                obj = None
            if reply.status not in accepted:
                code = obj.get('code') if isinstance(obj, dict) else None
                if not isinstance(code, str) or not re.fullmatch('[A-Z][A-Z_0-9]{0,80}', code):
                    code = 'HTTP_ERROR'
                raise ProviderError(code, reply.status)
            if not isinstance(obj, dict) or reply.headers.get_content_type() != 'application/json':
                raise ProviderError('INVALID_RESPONSE', reply.status)
            return obj, reply.status, reply.getheader('Location')
        except TimeoutError:
            raise ProviderError('TIMEOUT') from None
        except ssl.SSLError:
            raise ProviderError('TLS_ERROR') from None
        except (OSError, http.client.HTTPException):
            raise ProviderError('TRANSPORT_ERROR') from None
        finally:
            conn.close()

    def _submit(self, path, data, headers, document):
        obj, status, location = self._exchange('POST', path, data, headers, (200, 202))
        try:
            rid = UUID(obj['registrationId'])
            if (location != f'{_REG}/{rid}' or obj['location'] != location
                    or obj['composition'] != self._composition or not re.fullmatch(_HEX, obj['digest'])
                    or not isinstance(obj['provider'], str) or not obj['provider'].strip()
                    or not re.fullmatch('[A-Z_]{1,64}', obj['status'])
                    or document is not None and hashlib.sha256(document).hexdigest() != obj['digest']):
                raise ValueError()
            return Receipt(rid, obj['status'], obj['provider'], self._composition, obj['digest'],
                           _time(obj['received']), location, status == 200)
        except (AttributeError, KeyError, TypeError, ValueError):
            raise ProviderError('INVALID_RECEIPT', status) from None

    def native(self, key: str, document: bytes) -> Receipt:
        """Submit the original UTF-8 registration N-Quads using a durable key."""
        if not re.fullmatch(_KEY, key) or not isinstance(document, bytes) or not 0 < len(document) <= 131072:
            raise ValueError('Invalid key or Native document')
        try:
            document.decode('utf-8')
        except UnicodeDecodeError:
            raise ValueError('Expected UTF-8 N-Quads') from None
        return self._submit(_REG, document, {'Registration-Version': '1', 'Idempotency-Key': key,
                            'Ontology-Composition': self._composition, 'Content-Type': 'application/n-quads'}, document)

    def technical(self, origin: Origin, source: dict, key: str, attempt: UUID, revision: str,
                  document: bytes | None = None) -> Receipt:
        """Submit a saved contract or request server acquisition using its installed source."""
        if origin not in ('openapi', 'mcp', 'a2a') or not re.fullmatch(_KEY, key) or not revision.strip():
            raise ValueError('Invalid origin, key or revision')
        if (not isinstance(source, dict) or not isinstance(source.get('format'), dict)
                or not {'id', 'configuration', 'format', 'adapter'} <= source.keys()
                or not isinstance(source['adapter'], dict)
                or set(source['adapter']) != {'id', 'version'}
                or set(source['format']) != {'sourceType', 'mediaType', 'version'}
                or source['format'].get('sourceType') != origin
                or set(source) - {'id', 'configuration', 'format', 'adapter', 'acquisitionPolicyDigest'}):
            raise ValueError('Expected the installed contract source')
        UUID(source['id'])
        body = dict(source=source, key=key, attempt=_uuid(attempt), revision=revision)
        path = f'{_REG}/{origin}'
        if document is None:
            path += '/acquire'
        else:
            body['documentBase64'] = _document(document)
        return self._submit(path, _json(body, 8192 if document is None else 131072), {}, document)

    def supplement(self, origin: Literal['mcp', 'a2a'], registration: UUID, skill_id: str,
                   attempt: UUID, document: bytes) -> str:
        """Submit authorized additional evidence for an existing skill or tool."""
        if origin not in ('mcp', 'a2a') or not skill_id.strip():
            raise ValueError('Expected a tool or skill')
        data = _json(dict(registration=_uuid(registration), skillId=skill_id, attempt=_uuid(attempt),
                          documentBase64=_document(document)))
        obj, status, _ = self._exchange('POST', f'{_REG}/{origin}/supplement', data, accepted=(202,))
        if obj.get('registrationId') != str(registration) or not isinstance(obj.get('state'), str) or not obj['state']:
            raise ProviderError('INVALID_RESPONSE', status)
        return obj['state']

    def register(self, instance: Instance) -> Lease:
        """Advertise exact published revisions. Replaying a live instance does not extend it."""
        body = dict(instanceId=instance.instance_id, composition=self._composition, asset=instance.asset,
                    offerings=instance.offerings, bindings=instance.bindings)
        obj, _, _ = self._exchange('POST', _RUNTIME, _json(body))
        return self._lease(obj, instance)

    def _lease(self, obj, instance, previous=None):
        try:
            item = obj['instance']
            generation = UUID(obj['generation'])
            interval = obj['heartbeatSeconds']
            expires = _time(obj['expires'])
            duration = (expires - _time(obj['heartbeat'])).total_seconds()
            _time(obj['registered'])
            if (item['instanceId'] != instance.instance_id or item['asset'] != instance.asset
                    or item['composition'] != self._composition or not re.fullmatch(_ID, obj['provider'])
                    or obj['state'] != 'ACTIVE' or generation.version != 4
                    or type(interval) is not int or not 1 <= interval < duration <= 3600
                    or previous and (previous.generation != generation or previous.provider != obj['provider'])):
                raise ValueError()
            for name in ('offerings', 'bindings'):
                if not isinstance(item[name], list) or sorted(item[name]) != sorted(getattr(instance, name)):
                    raise ValueError()
            return Lease(instance, obj['provider'], self._composition, generation, interval, expires, UUID(obj['snapshot']), self._owner)
        except (AttributeError, KeyError, TypeError, ValueError, OverflowError):
            raise ProviderError('INVALID_LEASE', 200) from None

    def _renew_or_remove(self, lease, method):
        if lease._owner is not self._owner or lease.composition != self._composition:
            raise ValueError('Use the client that registered this instance')
        path = f'{_RUNTIME}/{lease.instance.instance_id}'
        if method == 'PUT':
            path += '/heartbeat'
        obj, _, _ = self._exchange(method, path, headers={'Runtime-Lease': _uuid(lease.generation)})
        return obj

    def heartbeat(self, lease: Lease) -> Lease:
        """Renew one generation. A stale generation is never silently replaced."""
        return self._lease(self._renew_or_remove(lease, 'PUT'), lease.instance, lease)

    def deregister(self, lease: Lease) -> None:
        """Remove this runtime generation without withdrawing published capabilities."""
        obj = self._renew_or_remove(lease, 'DELETE')
        if obj.get('instanceId') != lease.instance.instance_id or obj.get('state') != 'DEREGISTERED':
            raise ProviderError('INVALID_RESPONSE', 200)

    @contextmanager
    def online(self, instance: Instance) -> Iterator['Session']:
        """Maintain an already published instance for the lifetime of the with block."""
        session = Session(self, self.register(instance))
        try:
            session._start()
            yield session
        except BaseException as error:
            try:
                session._close()
            except Exception:
                error.add_note('Runtime cleanup failed. The server lease deadline still applies.')
            raise
        else:
            session._close()
            session.check()


class Session:
    """Managed by Client.online. Call check() from the application health loop."""

    def __init__(self, client: Client, lease: Lease):
        self._client = client
        self._lease = lease
        self._stop = threading.Event()
        self._failure: ProviderError | None = None
        self._thread = threading.Thread(target=self._run, name='karabakom-heartbeat', daemon=True)

    def check(self) -> Lease:
        """Return the last server response or raise a background failure."""
        if self._failure:
            raise self._failure
        return self._lease

    def _start(self):
        self._thread.start()

    def _run(self):
        try:
            while not self._stop.wait(self._lease.heartbeat_seconds):
                try:
                    self._lease = self._client.heartbeat(self._lease)
                except ProviderError as error:
                    if (error.status, error.code) not in ((404, 'NOT_FOUND'), (409, 'EXPIRED_LEASE')):
                        raise
                    if self._stop.is_set():
                        return
                    renewed = self._client.register(self._lease.instance)
                    if renewed.provider != self._lease.provider:
                        raise ProviderError('INVALID_LEASE', 200)
                    self._lease = renewed
        except ProviderError as error:
            self._failure = ProviderError(error.code, error.status)
        except Exception:
            self._failure = ProviderError('HEARTBEAT_FAILED')

    def _close(self):
        self._stop.set()
        if self._thread.ident is not None:
            self._thread.join()
        self._client.deregister(self._lease)
