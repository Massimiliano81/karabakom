# SPDX-License-Identifier: Apache-2.0
"""Qualify packaged HTTPS OAuth admission and compare REST/MCP search with an independent Python client."""
import argparse
import base64
from concurrent.futures import ThreadPoolExecutor
from contextlib import contextmanager
from datetime import datetime, timedelta, timezone
import hashlib
import http.client
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
import json
import os
from pathlib import Path
from reactor_artifacts import sector_modules
import queue
import re
import secrets
import socket
import ssl
import subprocess
import tempfile
import threading
import time
from uuid import UUID
from urllib.parse import parse_qs, urlencode, urlsplit
from urllib.request import parse_http_list, parse_keqv_list

from jsonschema import Draft202012Validator
from cryptography.hazmat.primitives import hashes, serialization
from cryptography.hazmat.primitives.asymmetric import padding, rsa
from cryptography.hazmat.primitives.serialization.pkcs12 import load_key_and_certificates

ROOT = Path(__file__).resolve().parents[2]
TARGET = ROOT / "libraries/karabakom-server/target"
JAVA = Path(os.environ["JAVA_HOME"]) / "bin/java"
KEYTOOL = JAVA.with_name("keytool")
# Launch disposable fixture processes with the host paths they need to find the JVM and temporary files.
PROCESS_ENV = {key: os.environ[key] for key in ("JAVA_HOME", "PATH", "SystemRoot", "COMSPEC", "PATHEXT",
                                               "TEMP", "TMP", "TMPDIR", "HOME", "USERPROFILE", "LOCALAPPDATA")
               if key in os.environ}
CP = os.pathsep.join(map(str, [next(TARGET.glob("karabakom-server-*.jar")), TARGET / "lib/*"]))
COMMAND = [JAVA, "-cp", CP, ROOT / "tests/packaging/McpFoundationCheck.java"]
VERSION = "2026-07-28"


def port():
    with socket.socket() as listener:
        listener.bind(("127.0.0.1", 0))
        return listener.getsockname()[1]


def closed(number):
    with socket.socket() as probe:
        assert probe.connect_ex(("127.0.0.1", number)) != 0, number


def b64(value):
    return base64.urlsafe_b64encode(value).rstrip(b"=").decode()


def basic(client, secret):
    return "Basic " + base64.b64encode(f"{client}:{secret}".encode()).decode()


@contextmanager
def test_issuer(directory, server_tls, resource, clients, archived=False, provider_test=None):
    """Loopback AS with fixed clients, per-client resource/scope grants and RSA signing."""
    signing = rsa.generate_private_key(public_exponent=65537, key_size=2048)
    numbers = signing.public_key().public_numbers()
    jwk = {"kid": "test-key", "kty": "RSA", "use": "sig", "alg": "RS256"}
    for field in ("e", "n"):
        value = getattr(numbers, field)
        jwk[field] = b64(value.to_bytes((value.bit_length() + 7) // 8, "big"))
    (directory / "public-keys.json").write_text(json.dumps({"keys": [jwk]}))
    grants = {name: {resource: {"discovery:read"}, "karabakom": {"discovery:read"}}
              for name in ("catalog", "limited", "withoutSchema", "mapped", "concealed")}
    grants["catalog"][resource].add("concepts:read describe:read discovery:read")
    grants["limited"][resource].add("describe:read")
    grants["mapped"][resource].add("describe:read")
    grants["withoutBinding"] = {resource: {"describe:read"}}
    grants["withoutSchema"][resource].add("concepts:read")
    grants["independent"] = {"karabakom": {"mapping:review:read mapping:review:approve mapping:review:revoke"}}
    grants["steward"] = {"karabakom": {"registry:read registry:declaration"}}
    grants["private-outsider"] = {"karabakom": {"registry:read"}, resource: {"discovery:read"}}
    grants["reviewer"] = {"karabakom": {"registry:publish", "registry:validate registry:approve registry:publish registry:withdraw"}}
    grants["first"] = {"karabakom": {"registration:submit"}}
    grants["panel"] = {"karabakom": {"runtime:register"}}
    grants.update({"reader": {resource: {"discovery:read", "discovery:read:all"}},
              "native-client": {resource: {"discovery:read"}, "karabakom": {"registration:context:read"}}})

    if provider_test:
        grants["first"]["karabakom"].add("registration:submit registration:read integration:write integration:read")
        grants["panel"]["karabakom"].add("runtime:register runtime:heartbeat runtime:deregister")
    defaults = {"reader": "discovery:read", "catalog": "discovery:read", "limited": "discovery:read",
                "conceptReader": "concepts:read", "detailReader": "describe:read",
                "pairReader": "concepts:read describe:read", "allReader": "concepts:read describe:read discovery:read"}
    for name in ("conceptReader", "detailReader", "pairReader", "allReader"):
        grants[name] = {resource: {defaults[name]}}
    grants["pairReader"][resource].add("concepts:read")

    class Issuer(BaseHTTPRequestHandler):
        def log_message(self, fmt, *args):
            pass

        def reply(self, value, status=200):
            data = json.dumps(value).encode()
            self.send_response(status)
            self.send_header("Content-Type", "application/json")
            self.send_header("Cache-Control", "no-store")
            self.send_header("Content-Length", str(len(data)))
            self.end_headers()
            self.wfile.write(data)

        def do_GET(self):
            if self.path != "/.well-known/oauth-authorization-server":
                return self.reply({}, 404)
            self.reply({"issuer": issuer, "token_endpoint": issuer + "/token",
                        "grant_types_supported": ["client_credentials"],
                        "response_types_supported": [], "token_endpoint_auth_methods_supported": ["client_secret_basic"]})

        def do_POST(self):
            if self.path != "/token":
                return self.reply({}, 404)
            client = next((name for name, secret in clients.items()
                           if secrets.compare_digest(basic(name, secret), self.headers.get("Authorization", ""))), None)
            if client is None:
                return self.reply({"error": "invalid_client"}, 401)
            size = int(self.headers.get("Content-Length", "0"))
            if size > 1024 or self.headers.get_content_type() != "application/x-www-form-urlencoded":
                return self.reply({"error": "invalid_request"}, 400)
            params = parse_qs(self.rfile.read(size).decode(), keep_blank_values=True)
            required = {"grant_type"}
            if not required <= set(params) <= {"grant_type", "resource", "scope"} or any(len(v) != 1 for v in params.values()):
                return self.reply({"error": "invalid_request"}, 400)
            if params["grant_type"] != ["client_credentials"]:
                return self.reply({"error": "unsupported_grant_type"}, 400)
            # REST retains its installation-wide default audience. Only MCP uses a resource indicator.
            if "resource" in params and params["resource"] != [resource]:
                return self.reply({"error": "invalid_target"}, 400)
            audience, scope = params.get("resource", ["karabakom"])[0], params.get("scope", [defaults.get(client) if "resource" in params else None])[0]
            if audience not in grants[client]:
                return self.reply({"error": "invalid_target"}, 400)
            approved = grants[client][audience]
            if not scope or not any(set(scope.split(" ")) == set(allowed.split(" ")) for allowed in approved):
                return self.reply({"error": "invalid_scope"}, 400)
            now = int(time.time())
            if archived and "resource" not in params:
                audience = "discovery"
            claims = {"iss": "https://issuer.example" if archived else issuer, "aud": audience, "sub": client, "client_id": client, "scope": scope,
                      "gty": "client_credentials", "exp": now + 300, "iat": now, "jti": secrets.token_hex(16)}
            protected = {"typ": "at+jwt", "alg": "RS256", "kid": jwk["kid"]}
            payload = ".".join(b64(json.dumps(v).encode()) for v in (protected, claims)).encode()
            signature = signing.sign(payload, padding.PKCS1v15(), hashes.SHA256())
            self.reply({"access_token": payload.decode() + "." + b64(signature),
                        "token_type": "Bearer", "expires_in": 300, "scope": scope})

    with ThreadingHTTPServer(("127.0.0.1", 0), Issuer) as server:
        server.socket = server_tls.wrap_socket(server.socket, server_side=True)
        issuer = f"https://127.0.0.1:{server.server_port}"
        thread = threading.Thread(target=server.serve_forever)
        thread.start()
        try:
            yield issuer
        finally:
            server.shutdown()
            thread.join()


def request(tls, url, method="GET", headers=None, body=None):
    target = urlsplit(url)
    assert target.scheme == "https"
    connection = http.client.HTTPSConnection(target.hostname, target.port, timeout=8, context=tls)
    try:
        connection.request(method, target.path or "/", headers=headers or {}, body=body)
        response = connection.getresponse()
        return response.status, response.headers, response.read()
    finally:
        connection.close()


def acquire(tls, endpoint, clients, name, resource, scope):
    headers = {"Authorization": basic(name, clients[name]), "Content-Type": "application/x-www-form-urlencoded"}
    fields = {"grant_type": "client_credentials"}
    if scope is not None:
        fields["scope"] = scope
    if resource is not None:
        fields["resource"] = resource
    form = urlencode(fields)
    code, _, data = request(tls, endpoint, "POST", headers, form)
    assert code == 200 and json.loads(data)["token_type"] == "Bearer"
    return json.loads(data)["access_token"]


def rpc_body(method, tool=None, arguments=None):
    meta = {"io.modelcontextprotocol/protocolVersion": VERSION,
            "io.modelcontextprotocol/clientInfo": {"name": "independent-python", "version": "1"},
            "io.modelcontextprotocol/clientCapabilities": {}}
    body = {"jsonrpc": "2.0", "id": 1, "method": method, "params": {"_meta": meta}}
    if tool is not None:
        body["params"].update(name=tool, arguments=arguments if arguments is not None else {})
    return body


def protocol(tls, resource, method, token=None, tool=None, arguments=None, name_header=None):
    headers = {"Accept": "application/json, text/event-stream", "Content-Type": "application/json",
               "Mcp-Method": method, "MCP-Protocol-Version": VERSION}
    if token:
        headers["Authorization"] = "Bearer " + token
    if tool is not None:
        headers["Mcp-Name"] = name_header or tool
    body = rpc_body(method, tool, arguments)
    return request(tls, resource, "POST", headers, json.dumps(body))


def challenge(headers):
    scheme, parameters = headers["WWW-Authenticate"].split(" ", 1)
    assert scheme.lower() == "bearer"
    return parse_keqv_list(parse_http_list(parameters))


def authorization_endpoint(tls, resource, issuer):
    code, headers, _ = protocol(tls, resource, "server/discover")
    assert code == 401, code
    initial = challenge(headers)
    metadata = initial["resource_metadata"]
    target = urlsplit(resource)
    assert metadata == f"https://{target.netloc}/.well-known/oauth-protected-resource{target.path}"
    code, _, data = request(tls, metadata)
    assert code == 200
    document = json.loads(data)
    assert document["resource"] == resource and document["authorization_servers"] == [issuer]
    assert "scopes_supported" not in document and "scope" not in initial
    assert document["bearer_methods_supported"] == ["header"]
    code, _, data = request(tls, document["authorization_servers"][0] + "/.well-known/oauth-authorization-server")
    assert code == 200
    authorization = json.loads(data)
    assert authorization["issuer"] == issuer
    endpoint = authorization["token_endpoint"]
    scope = initial.get("scope") or " ".join(document.get("scopes_supported", [])) or None
    assert urlsplit(endpoint).netloc == urlsplit(issuer).netloc
    return endpoint, scope


def protected_client(tls, resource, issuer, clients, provider_token, rest_url, jwks):
    endpoint, scope = authorization_endpoint(tls, resource, issuer)
    def bootstrap(name, expected):
        url, requested = authorization_endpoint(tls, resource, issuer)
        bearer = acquire(tls, url, clients, name, resource, requested)
        assert protocol(tls, resource, "server/discover", bearer)[0] == 200
        code, _, data = protocol(tls, resource, "tools/list", bearer)
        assert code == 200 and {tool["name"] for tool in json.loads(data)["result"]["tools"]} == expected

    for name, visible in (("reader", {"semantic_search"}), ("conceptReader", {"semantic_concepts"}),
                          ("detailReader", {"semantic_describe"}), ("pairReader", {"semantic_concepts", "semantic_describe"}),
                          ("allReader", {"semantic_search", "semantic_concepts", "semantic_describe"})):
        bootstrap(name, visible)
    partial = acquire(tls, endpoint, clients, "pairReader", resource, "concepts:read")
    code, headers, _ = protocol(tls, resource, "tools/call", partial, "semantic_describe")
    needed = challenge(headers)
    assert code == 403 and needed["error"] == "insufficient_scope" and needed["scope"] == "describe:read"
    encoded = "=?base64?" + base64.b64encode(b"semantic_describe").decode() + "?="
    code, headers, _ = protocol(tls, resource, "tools/call", partial, "semantic_describe", name_header=encoded)
    assert code == 403 and challenge(headers)["scope"] == "describe:read"
    code, _, _ = protocol(tls, resource, "tools/call", partial, "semantic_concepts", name_header="semantic_describe")
    assert code == 400
    assert needed["resource_metadata"].endswith("/.well-known/oauth-protected-resource/catalog/mcp")
    code, headers, _ = protocol(tls, resource, "server/discover", "invalid")
    assert code == 401 and challenge(headers)["error"] == "invalid_token"
    form = urlencode({"grant_type": "client_credentials", "resource": resource, "scope": "concepts:read describe:read discovery:read"})
    code, _, reply = request(tls, endpoint, "POST", {"Authorization": basic("reader", clients["reader"]),
                             "Content-Type": "application/x-www-form-urlencoded"}, form)
    assert code == 400 and json.loads(reply)["error"] == "invalid_scope"
    token = acquire(tls, endpoint, clients, "reader", resource, scope)
    for method in ("server/discover", "tools/list"):
        code, headers, data = protocol(tls, resource, method, token)
        assert code == 200, (method, code)
        result = json.loads(data)["result"]
        assert "no-store" in headers["Cache-Control"]
        if method == "tools/list":
            assert [tool["name"] for tool in result["tools"]] == ["semantic_search"]
        else:
            assert VERSION in data.decode() and "karabakom" in data.decode()
    code, _, data = protocol(tls, resource, "tools/call", token, tool="semantic_describe")
    assert code in (200, 400) and json.loads(data)["error"]["code"] == -32602
    code, headers, _ = protocol(tls, resource, "tools/call", tool="semantic_search")
    assert code == 401 and challenge(headers)["scope"] == "discovery:read"
    code, headers, _ = protocol(tls, resource, "server/discover", provider_token)
    assert code == 401 and challenge(headers)["error"] == "invalid_token"
    assert request(tls, rest_url, headers={"Authorization": "Bearer " + token})[0] == 401
    wrong_scope = acquire(tls, endpoint, clients, "reader", resource, "discovery:read:all")
    code, headers, _ = protocol(tls, resource, "server/discover", wrong_scope)
    assert code == 403
    assert "WWW-Authenticate" not in headers
    code, headers, _ = protocol(tls, resource, "tools/call", wrong_scope, "semantic_search")
    assert code == 403 and challenge(headers)["scope"] == "discovery:read"
    disabled = acquire(tls, endpoint, clients, "concealed", resource, "discovery:read")
    code, headers, _ = protocol(tls, resource, "tools/list", disabled)
    assert code == 403 and "WWW-Authenticate" not in headers
    provider = acquire(tls, endpoint, clients, "native-client", resource, "discovery:read")
    code, headers, _ = protocol(tls, resource, "tools/list", provider)
    assert code == 403 and "insufficient_scope" not in headers.get("WWW-Authenticate", "")
    for args in ({"composition": "invalid"}, {"consumer": "credential-marker!", "capability": "urn:forged"},
                 {"composition": "0" * 64, "capability": "urn:forged", "maxResults": 33}):
        code, _, data = protocol(tls, resource, "tools/call", token, "semantic_search", args)
        response = json.loads(data)
        assert code in (200, 400) and ("error" in response or response["result"].get("isError"))
        assert b"credential-marker!" not in data and b"structuredContent" not in data
    assert protocol(tls, resource, "tools/call", provider, tool="semantic_search")[0] == 403
    with ThreadPoolExecutor(max_workers=2) as workers:
        # Simultaneously exercise two issuer-verified identities against the same entry point.
        reader = workers.submit(protocol, tls, resource, "tools/list", token)
        denied = workers.submit(protocol, tls, resource, "tools/list", provider)
        assert reader.result()[0] == 200 and denied.result()[0] == 403
    auth = {"Authorization": "Bearer " + token, "Content-Type": "application/json",
            "Accept": "application/json, text/event-stream"}
    assert request(tls, resource, "POST", {**auth, "Accept": "text/plain"}, "{}")[0] == 406
    assert request(tls, resource, "DELETE", auth)[0] == 405
    assert request(tls, resource, "POST", auth, "a" * 65537)[0] == 413
    code, _, data = request(tls, resource, "POST", auth, "{")
    assert code == 400 and json.loads(data)["error"]["code"] == -32700
    assert request(tls, resource, "POST", {**auth, "Origin": "https://other.invalid"}, "{}")[0] == 403
    assert request(tls, resource, "POST", {**auth, "Host": "other.invalid"}, "{}")[0] in (400, 421)
    code, _, _ = request(tls, resource, "POST", {"Authorization": "Bearer " + "x" * 8200}, "{}")
    assert code in (400, 431)
    conn = http.client.HTTPSConnection(urlsplit(resource).hostname, urlsplit(resource).port, timeout=5, context=tls)
    try:
        conn.putrequest("POST", urlsplit(resource).path)
        conn.putheader("Authorization", "Bearer " + token)
        conn.putheader("Authorization", "Bearer " + provider)
        conn.putheader("Content-Length", "0")
        conn.endheaders()
        assert conn.getresponse().status == 400
    finally:
        conn.close()
    self_assertion = {"Authorization": "Bearer " + provider, "X-Consumer-Id": "reader"}
    assert request(tls, resource, "POST", self_assertion, "{}")[0] == 403
    assert request(tls, resource + "/", "POST", body="{}")[0] >= 400
    assert request(tls, resource, "POST", {"X-Consumer-Id": "reader"}, "{}")[0] == 401
    assert request(tls, resource, "POST", {"Authorization": "Bearer credential-marker!"}, "{}")[0] in (400, 401)
    for _ in range(31):
        code, _, _ = protocol(tls, resource, "tools/list", token)
        if code == 429:
            break
        assert code == 200
    assert code == 429
    # Make the next scheduled key refresh fail, keeping the already authenticated client and token.
    jwks.write_text("{}")
    deadline = time.monotonic() + 40
    while time.monotonic() < deadline:
        code, _, data = protocol(tls, resource, "tools/list", token)
        if code == 503:
            assert not data
            break
        assert code in (200, 429)
        time.sleep(1)
    assert code == 503, "failed key refresh did not close the protected route"
    return [token, provider, wrong_scope, provider_token, "credential-marker!"]


def verify(directory, tls, issuer, clients, rest, mcp, resource, env):
    config = directory / "karabakom.yaml"
    base = (ROOT / "config/security.example.yaml").read_text().replace("https://identity.example.org/machines", issuer)
    base += """
      consumers:
        reader:
          enabled: true
          permissions: ["discovery:read"]
          resources: ["urn:fixture:native:x"]
        conceptReader: {enabled: true, permissions: ["concepts:read"], resources: ["urn:fixture:native:x"]}
        concealed: {enabled: false, permissions: ["discovery:read"], resources: ["urn:fixture:native:x"]}
        detailReader: {enabled: true, permissions: ["describe:read"], resources: ["urn:fixture:native:x"]}
        pairReader: {enabled: true, permissions: ["concepts:read","describe:read"], resources: ["urn:fixture:native:x"]}
        allReader: {enabled: true, permissions: ["concepts:read","describe:read","discovery:read"], resources: ["urn:fixture:native:x"]}
  persistence: {version: 1, type: tdb2, directory: db}
  runtime: {version: 1, enabled: true}
  discovery: {version: 1, enabled: true}
"""
    config.write_text(base)
    subprocess.run([*COMMAND, directory], env=PROCESS_ENV, check=True, timeout=90)
    args = [*COMMAND, directory, str(rest), "https"]
    for enabled in (False, True):
        closed(mcp if enabled else 8444)
        if enabled:
            section = f"  mcp: {{version: 1, enabled: true, port: {mcp}, endpoint: {urlsplit(resource).path}"
            config.write_text(base + section + "}\n")
            assert subprocess.run(args, env=env, stdin=subprocess.DEVNULL, timeout=90).returncode != 0
            closed(rest)
            closed(mcp)
            config.write_text(base + section + f', resource-uri: "{resource}"}}\n')
            with socket.socket() as occupied:
                occupied.bind(("127.0.0.1", mcp))
                occupied.listen()
                subprocess.run([*args, "conflict"], env=env, stdin=subprocess.DEVNULL, check=True, timeout=90)
            closed(rest)
        invalid = dict(env, KARABAKOM_TLS_KEYSTORE=str(directory / "absent"))
        assert subprocess.run(args, env=invalid, stdin=subprocess.DEVNULL, timeout=90).returncode != 0
        bad_password = directory / "incorrect-password"
        bad_password.write_text(secrets.token_hex(24))
        invalid = dict(env, KARABAKOM_TLS_PASSWORD_FILE=str(bad_password))
        assert subprocess.run(args, env=invalid, stdin=subprocess.DEVNULL, timeout=90).returncode != 0
        with packaged_server(directory, args, env):
            for route, expected in (("live", "UP"), ("ready", "READY")):
                status, headers, body = request(tls, f"https://127.0.0.1:{rest}/health/{route}")
                assert status == 200 and headers.get("Cache-Control") == "no-store"
                assert json.loads(body) == {"status": expected}
            subprocess.run([JAVA, "-Xmx48m", "-XX:ActiveProcessorCount=1", "-cp", CP,
                            "org.karabakom.registration.HealthProbe", str(rest)], env=env,
                           check=True, timeout=6)
            print(f"Readiness passed with MCP enabled={enabled}", flush=True)
            rest_base = f"https://127.0.0.1:{rest}/api/v1/"
            assert request(tls, rest_base + "discovery/search", "POST", body="{}")[0] == 401
            token = acquire(tls, issuer + "/token", clients, "native-client", None, "registration:context:read")
            rest_url = rest_base + "registration-context"
            assert request(tls, rest_url, headers={"Authorization": "Bearer " + token})[0] == 200
            if enabled:
                private_values = protected_client(tls, resource, issuer, clients, token, rest_url,
                                                  directory / "public-keys.json")
            else:
                closed(8444)
        if enabled:
            audit = (directory / "runtime.log").read_text(errors="replace")
            for event in ("AUTHENTICATED", "INVALID_AUDIENCE", "DISCOVERY_AUTHORIZED", "LOCAL_GRANT_DENIED", "SCOPE_DENIED", "RATE_LIMITED"):
                assert event in audit, event
            for value in [*clients.values(), *private_values]:
                assert value not in audit, "credential present in process log"
        closed(rest)
        closed(mcp)


@contextmanager
def packaged_server(directory, command, env):
    with (directory / "runtime.log").open("wb") as stream, subprocess.Popen(
            command, env=env, stdin=subprocess.PIPE, stdout=subprocess.PIPE, stderr=stream) as process:
        try:
            ready = queue.Queue()
            threading.Thread(target=lambda: ready.put(process.stdout.readline()), daemon=True).start()
            assert ready.get(timeout=90).strip() == b"READY", "combined server startup failed"
            yield
        finally:
            process.stdin.close()
            try:
                code = process.wait(timeout=45)
            except subprocess.TimeoutExpired:
                process.kill()
                process.wait()
                raise
            assert code == 0, "combined server terminated abnormally"


class SearchClient:
    """Compare complete search projections through independent HTTPS requests and locally validated schemas."""

    def __init__(self, tls, issuer, clients, rest, resource, composition, catalog_client="catalog", archived=False):
        self.tls = tls
        # Supplemental archived decisions bind the original issuer URI in their policy digest.
        self.endpoint, scope = ((issuer + "/token", "discovery:read") if archived else
                                authorization_endpoint(tls, resource, issuer))
        self.credentials = {}
        self.clients = clients
        self.rest = f"https://127.0.0.1:{rest}/api/v1/"
        self.resource = resource
        self.composition = composition
        self.windows = []
        bearer = self.token(catalog_client, resource, scope)
        code, _, data = protocol(tls, resource, "server/discover", bearer)
        assert code == 200 and VERSION in data.decode() and "karabakom" in data.decode()
        code, _, data = protocol(tls, resource, "tools/list", bearer)
        tools = json.loads(data)["result"]["tools"]
        assert code == 200 and [t["name"] for t in tools] == ["semantic_search"]
        self.input = Draft202012Validator(tools[0]["inputSchema"])
        self.output = Draft202012Validator(tools[0]["outputSchema"])
        for schema in (self.input.schema, self.output.schema):
            Draft202012Validator.check_schema(schema)
            assert all(ref.startswith("#/") for ref in self.references(schema))
        assert tools[0]["annotations"]["readOnlyHint"] is True
        print("CATALOG", json.dumps({"name": tools[0]["name"], "annotations": tools[0]["annotations"],
                                     "inputFields": sorted(self.input.schema["properties"]),
                                     "outputFields": sorted(self.output.schema["properties"])}), flush=True)

    @staticmethod
    def references(value):
        if isinstance(value, dict):
            for key, child in value.items():
                if key == "$ref":
                    yield child
                else:
                    yield from SearchClient.references(child)
        elif isinstance(value, list):
            for child in value:
                yield from SearchClient.references(child)

    def token(self, client, resource=None, scope="discovery:read"):
        key = (client, resource, scope)
        token, deadline = self.credentials.get(key, (None, 0))
        if time.monotonic() >= deadline:
            token = acquire(self.tls, self.endpoint, self.clients, client, resource, scope)
            self.credentials[key] = (token, time.monotonic() + 240)
        return token

    def compare(self, name, args, client="catalog"):
        # Production shares ten admissions per minute across transports. Reserve pairs locally.
        if len(self.windows) == 5:
            time.sleep(max(0, self.windows[0] + 61 - time.monotonic()))
            self.windows.clear()
        self.windows.append(time.monotonic())
        args = {"composition": self.composition, **args}
        self.input.validate(args)
        headers = {"Authorization": "Bearer " + self.token(client), "Content-Type": "application/json"}
        code, _, raw = request(self.tls, self.rest + "discovery/search", "POST", headers, json.dumps(args))
        assert code == 200, (name, code, raw[:200])
        expected = json.loads(raw)
        code, _, raw = protocol(self.tls, self.resource, "tools/call", self.token(client, self.resource),
                                "semantic_search", args)
        result = json.loads(raw).get("result", {})
        assert code == 200 and not result.get("isError") and "structuredContent" in result, (name, code, raw[:300])
        actual = result["structuredContent"]
        assert len(result["content"]) == 1 and json.loads(result["content"][0]["text"]) == actual
        if name in ("no-live-lease", "MCP"):
            # These synthetic fixture transcripts contain no HTTP credentials or authorization claims.
            print("RPC_EXAMPLE", name, json.dumps(rpc_body("tools/call", "semantic_search", args)),
                  raw.decode(), flush=True)
        self.output.validate(actual)
        self.output.validate(expected)
        stamps = []
        for response in (expected, actual):
            stamp = datetime.fromisoformat(response.pop("evaluatedAt").replace("Z", "+00:00"))
            stamps.append(stamp)
            assert stamp.utcoffset() is not None and abs((datetime.now(timezone.utc) - stamp).total_seconds()) < 60
        assert stamps[0] <= stamps[1] and actual == expected, name
        print("PARITY", name, actual["snapshot"], *(len(actual[k]) for k in ("compatible", "conditional", "rejected")),
              actual["truncated"], flush=True)
        return actual


def pinned_contract(ns):
    return {"protocols": ["REST"],
                "inputs": [{"meaning": ns + "systemRef", "identifierScheme": ns + "plantMachineKeys",
                            "subjectKind": ns + "machine"}],
                "outputs": [{"meaning": ns + "temperatureValue", "temporalBasis": ns + "sampleTime",
                             "datatype": "http://www.w3.org/2001/XMLSchema#decimal", "unit": ns + "degreeCelsius",
                             "dataset": ns + "panel:1", "schema": ns + "sampleSchema1",
                             "element": ns + "sampleField", "grain": ns + "oneMachineAtInstant"}]}


def fixture_cases(profile, api):
    ns = "urn:fixture:factory:"
    base = {"capability": ns + "temperature", "includeUnavailable": True}
    all_rows = api.compare(profile + "-ordered", base)
    assert len(all_rows["conditional"]) == 4
    if profile == "native":
        args = {"composition": api.composition, **base}
        code, headers, _ = protocol(api.tls, api.resource, "tools/call", api.token("catalog"), "semantic_search", args)
        assert code == 401 and challenge(headers)["error"] == "invalid_token"
        assert protocol(api.tls, api.resource, "tools/call", api.token("native-client", api.resource),
                        "semantic_search", args)[0] == 403
        code, _, data = protocol(api.tls, api.resource, "tools/call", api.token("catalog", api.resource),
                                 "semantic_search", {**args, "consumer": "forged"})
        bad = json.loads(data)
        assert code in (200, 400) and ("error" in bad or bad["result"]["isError"])
        print("INDEPENDENT_FLOW challenge, PRM, AS metadata, OAuth grant, discover/list/call, invalid and denied", flush=True)
        narrow = api.compare("limited-visible", base, "limited")
        assert len(narrow["conditional"]) == 3 and ns + "backup:" not in json.dumps(narrow)
        empty = api.compare("no-live-lease", {"capability": ns + "temperature"})
        assert not any(empty[k] for k in ("compatible", "conditional", "rejected"))
        for preference in ("REST", "MCP", "A2A"):
            if preference == "A2A":
                # The preceding ten searches alternated REST and MCP. The next MCP call sees that shared ceiling.
                code, _, data = protocol(api.tls, api.resource, "tools/call", api.token("catalog", api.resource),
                                         "semantic_search", {"composition": api.composition, **base})
                denied = json.loads(data)["result"]
                assert code == 200 and denied["isError"] and denied["content"][0]["text"] == "RATE_LIMITED"
                print("SHARED_RATE ten searches across two transports, eleventh denied", flush=True)
            first = api.compare(preference, {**base, "preferredProtocol": preference, "maxResults": 1})
            assert first["truncated"] and first["conditional"][0]["technical"]["protocol"].endswith("/" + preference)
    elif profile == "manufacturing":
        # The panel commits to a SoftwareSystem output. Its old schema is reference-only.
        asset = "https://karabakom.org/karabakom/ontology/asset/"
        for term, expected in (("SoftwareSystem", 1), ("DigitalAsset", 1), ("Application", 0)):
            result = api.compare("required-output-" + term, {**base, **pinned_contract(ns), "requiredOutputClass": asset + term})
            assert len(result["compatible"] + result["conditional"]) == expected
    elif profile == "banking":
        args = {**base, **pinned_contract(ns)}
        historical = api.compare("historical-pinned", args)
        assert ns + "sampleField" in json.dumps(historical["compatible"] + historical["conditional"])
        hidden = api.compare("hidden-schema", args, "withoutSchema")
        assert ns + "sampleField" not in json.dumps(hidden)
        args["outputs"][0]["grain"] = ns + "oneMachineHourlyMean"
        incompatible = api.compare("wrong-grain", args)
        assert not incompatible["compatible"]
        bad_composition = {"composition": "0" * 64, "capability": ns + "temperature"}
        code, _, data = protocol(api.tls, api.resource, "tools/call", api.token("catalog", api.resource),
                                 "semantic_search", bad_composition)
        failure = json.loads(data)["result"]
        assert code == 200 and failure["isError"] and failure["content"][0]["text"] == "COMPOSITION_MISMATCH"
    elif profile == "insurance":
        # Exercise admission and expiry of the current offering without contacting its endpoint.
        instance = {"instanceId": "catalog-proof", "composition": api.composition, "asset": ns + "panel:1",
                    "offerings": [ns + "panel:Offer1"], "bindings": [ns + "panel:Binding1"]}
        headers = {"Authorization": "Bearer " + api.token("panel", scope="runtime:register"), "Content-Type": "application/json"}
        code, _, data = request(api.tls, api.rest + "runtime/instances", "POST", headers, json.dumps(instance))
        assert code == 200, (code, data[:200])
        active = api.compare("live-registration", {"capability": ns + "temperature"})
        assert len(active["conditional"]) == 1 and active["conditional"][0]["availability"] == "ACTIVE"
        time.sleep(8)
        expired = api.compare("expired-registration", {"capability": ns + "temperature"})
        assert not expired["conditional"] and not expired["compatible"]
    else:
        none = api.compare("missing-capability", {**base, "capability": ns + "missing"})
        assert not any(none[k] for k in ("compatible", "conditional", "rejected"))
        with ThreadPoolExecutor(max_workers=2) as workers:
            calls = [workers.submit(protocol, api.tls, api.resource, "tools/call", api.token(name, api.resource),
                                    "semantic_search", {"composition": api.composition, **base}) for name in ("catalog", "limited")]
            projections = [json.loads(call.result()[2])["result"]["structuredContent"] for call in calls]
            assert [len(row["conditional"]) for row in projections] == [4, 3]
            assert ns + "backup:" not in json.dumps(projections[1])
            print("CONCURRENT_SEARCH catalog=4 limited=3", flush=True)
        bound = api.compare("unbound-catalog", {**base, "includeUnbound": True})
        assert any(c.get("binding") is None for c in bound["conditional"])


def exploration_cases(profile, api):
    scope = "concepts:read describe:read discovery:read"
    token = api.token("catalog", api.resource, scope)
    status, _, data = protocol(api.tls, api.resource, "tools/list", token)
    catalog = {tool["name"]: tool for tool in json.loads(data)["result"]["tools"]}
    assert status == 200 and set(catalog) == {"semantic_search", "semantic_describe", "semantic_concepts"}

    def call(name, args, bearer=token, error=None):
        for attempt in range(3):
            status, _, raw = protocol(api.tls, api.resource, "tools/call", bearer, name, args)
            if status == 429:
                time.sleep(61)
                continue
            assert status == 200, (status, raw[:200])
            result = json.loads(raw)["result"]
            text = result["content"][0]["text"]
            if result.get("isError") and text == "RATE_LIMITED":
                time.sleep(61)
                continue
            if error:
                assert result["isError"] and text == error, (name, text)
                return
            assert not result.get("isError"), (name, text)
            Draft202012Validator(catalog[name]["inputSchema"]).validate(args)
            value = result["structuredContent"]
            Draft202012Validator(catalog[name]["outputSchema"]).validate(value)
            assert json.loads(text) == value
            print("EXPLORATION", profile, name, json.dumps(args), json.dumps(value, ensure_ascii=True), flush=True)
            return value
        raise AssertionError("Exploration capacity did not reopen")

    concepts = "semantic_concepts"
    if profile == "native":
        schema = Draft202012Validator(catalog[concepts]["inputSchema"])
        for args in ({"value": ""}, {"value": " "}, {"value": "\u2003"}, {"language": "bad_tag"},
                     {"language": "en-0-abc"}, {"language": "en-"}, {"language": None}, {"limit": 0}, {"offset": 4097},
                     {"type": "CLASS"}, {"module": None}, {"unknown": True}, {"value": 42}):
            assert not schema.is_valid({"mode": "LABEL", "value": "term", **args})
        for language in ("sv", "zh-Hant-TW", "x-private", "i-klingon", "sgn-BE-FR"):
            assert schema.is_valid({"mode": "LABEL", "value": "\u00c5land", "language": language})
        for module in ({}, {"module": "urn:test:uninstalled"}):
            status, _, raw = protocol(api.tls, api.resource, "tools/call", token, concepts,
                                      {"mode": "LABEL", "value": "term", "language": "bad_tag", **module})
            assert status == 200 and json.loads(raw)["result"]["isError"]
        scope_only = api.token("withoutSchema", api.resource, "concepts:read")
        status, headers, _ = protocol(api.tls, api.resource, "tools/call", scope_only, concepts,
                                      {"mode": "LABEL", "value": "asset"})
        assert status == 403 and "insufficient_scope" not in headers.get("WWW-Authenticate", "")
        for name, args in ((concepts, {"mode": "EXACT", "value": "urn:test:unknown"}),
                           ("semantic_describe", {"kind": "CONTRACT", "iri": "urn:test:unknown"})):
            status, _, raw = protocol(api.tls, api.resource, "tools/call", token, name, {**args, "consumer": "forged"})
            assert status == 200 and "SCHEMA_MISMATCH" in json.loads(raw)["result"]["content"][0]["text"]
    found = call(concepts, {"mode": "LABEL", "value": "software system", "language": "en", "type": "OWL_CLASS"})
    iri = found["concepts"][0]["iri"]
    batch = call(concepts, {"mode": "EXACT", "value": "https://saref.etsi.org/saref4inma/ItemBatch",
                            "module": "urn:karabakom:graph:ontology:saref4inma"})
    assert bool(batch["concepts"]) == (profile in {"manufacturing", "cross-domain"})
    assert call(concepts, {"mode": "EXACT", "value": "urn:fixture:factory:panel:Offer1"})["concepts"] == []
    if profile == "banking":
        label = "\u00c5land"
        page = call(concepts, {"mode": "LABEL", "value": label, "language": "sv",
                               "module": "urn:karabakom:graph:ontology:omg-lcc", "limit": 1})
        assert any(a["value"] == label and a["language"] == "sv" for a in page["concepts"][0]["annotations"])
    result = call("semantic_search", {"composition": found["composition"], **pinned_contract("urn:fixture:factory:"),
                                     "requiredOutputClass": iri, "includeUnavailable": True})
    candidate = result["compatible"][0]
    for kind in ("offering", "contract", "binding"):
        detail = call("semantic_describe", {"kind": kind.upper(), "iri": candidate[kind]})
        assert detail["iri"] == candidate[kind] and detail["snapshot"] == result["snapshot"]
    if profile == "native":
        narrow = api.token("withoutBinding", api.resource, "describe:read")
        args = {"kind": "CONTRACT", "iri": candidate["contract"]}
        full = call("semantic_describe", args)
        restricted = call("semantic_describe", args, narrow)
        assert set(full["parameters"]) - set(restricted["parameters"]) == {"urn:fixture:factory:sourceSystem"}
        call("semantic_describe", {"kind": "BINDING", "iri": candidate["binding"]}, narrow, "RESOURCE_NOT_AVAILABLE")
    limited = api.token("limited", api.resource, "describe:read")
    for iri in ("urn:fixture:factory:backup:Binding1", "urn:fixture:factory:missing"):
        call("semantic_describe", {"kind": "BINDING", "iri": iri}, limited, "RESOURCE_NOT_AVAILABLE")


def verify_parity(profile, directory, tls, issuer, clients, rest, mcp, resource, env,
                  verification=None, provider_test=None, lifecycle=None):
    sector_jars = [next(p.glob("target/*.jar")) for p in sector_modules(ROOT)]
    cp = os.pathsep.join([CP, *map(str, sector_jars)]) if profile != "native" else CP
    installation = directory / "catalog"
    composition = (ROOT / "config" / ("karabakom.example.yaml" if profile in ("native", "cross-domain") else profile + ".yaml")).read_text()
    if profile == "cross-domain":
        composition = composition.replace("      native: {}", "      native: {}\n" +
                                          "".join(f"      {p}: {{}}\n" for p in ("iof", "saref", "ssn", "insurance", "fibo")))
    selection = directory / "composition.yaml"
    selection.write_text(composition)
    subprocess.run([JAVA, "-Xmx3g", "-cp", cp, ROOT / "tests/packaging/DiscoveryCatalogCheck.java",
                    installation, selection], env=PROCESS_ENV, check=True, timeout=100)
    config = installation / "karabakom.yaml"
    policy = config.read_text().replace("https://issuer.example", issuer).replace("audience: search", "audience: karabakom")
    if profile == "cross-domain":
        policy = policy.replace("deadline-millis: 5000", "deadline-millis: 5000, concurrency: 2")
    for client, permissions in (("catalog", "'concepts:read','describe:read','discovery:read'"),
                                ("limited", "'describe:read','discovery:read'")):
        old = client + ": {enabled: true, permissions: ['discovery:read']"
        assert old in policy
        policy = policy.replace(old, client + ": {enabled: true, permissions: [" + permissions + "]")
    if profile == "native":
        line = next(line for line in policy.splitlines() if line.startswith("        withoutBinding: "))
        prefix, resources = line.split("resources: ", 1)
        grants = json.loads(resources.removesuffix("}"))
        grants.remove("urn:fixture:factory:sourceSystem")
        policy = policy.replace(line, prefix.replace("'discovery:read'", "'describe:read'") +
                                "resources: " + json.dumps(grants) + "}")
    policy += f'  mcp: {{version: 1, enabled: true, port: {mcp}, endpoint: /catalog/mcp, resource-uri: "{resource}"}}\n'
    policy += "  runtime: {version: 1, enabled: true, lease-seconds: 7, heartbeat-seconds: 2}\n"
    if provider_test:
        policy = provider_test(policy, directory)
    config.write_text(policy)
    (installation / "keys.json").write_bytes((directory / "public-keys.json").read_bytes())
    command = [JAVA, "-Xmx3g", "-cp", cp, COMMAND[-1], installation, str(rest), "https"]
    def connect(root=installation):
        digest = json.loads((root / "karabakom.lock.json").read_text())["compositionIdentity"]
        api = SearchClient(tls, issuer, clients, rest, resource, digest)
        api.work = directory
        return api

    if lifecycle:
        lifecycle(directory, installation, command, env, connect)
    else:
        with packaged_server(directory, command, env):
            api = connect()
            if verification:
                verification(api)
            else:
                fixture_cases(profile, api)
                exploration_cases(profile, api)
    if profile == "banking":
        check_search_audit(directory / "runtime.log")
    closed(rest)
    closed(mcp)


def check_search_audit(log):
    lines = [line for line in log.read_text(errors="replace").splitlines() if "org.karabakom.security.audit" in line]
    grants = set()
    outcomes = set()
    for line in lines:
        fields = dict(re.findall(r"\b(correlation|operation|client|code)=([^\s]+)", line))
        operations = {"DISCOVERY_AUTHORIZED": "semantic_search", "CONCEPTS_AUTHORIZED": "semantic_concepts",
                      "DESCRIBE_AUTHORIZED": "semantic_describe"}
        if fields.get("code") in operations:
            grants.add((fields["client"], UUID(fields["correlation"]), operations[fields["code"]]))
        if line.endswith("MCP discovery decision"):
            assert (fields["client"], UUID(fields["correlation"]), fields["operation"]) in grants
            assert "urn:fixture:" not in line and "Bearer" not in line and "structuredContent" not in line
            outcomes.add((fields["client"], fields["operation"], fields["code"]))
    expected = {("catalog", "semantic_search", "DISCOVERY_SEARCH"), ("withoutSchema", "semantic_search", "DISCOVERY_SEARCH"),
                ("catalog", "semantic_search", "COMPOSITION_MISMATCH"), ("catalog", "semantic_concepts", "SUCCESS"),
                ("catalog", "semantic_describe", "SUCCESS"), ("limited", "semantic_describe", "RESOURCE_NOT_AVAILABLE")}
    assert {row for row in outcomes if row[2] != "RATE_LIMITED"} == expected, outcomes
    print("AUDIT application success and error linked to request-local consumer grants by UUID", flush=True)


def verify_governed(source, directory, tls, issuer, clients, rest, mcp, resource, env):
    """Restore a revoked Step 22 banking fixture and issue new time-bounded reviews on its disposable copy."""
    cp = os.pathsep.join([CP, *(str(next(p.glob("target/*.jar"))) for p in sector_modules(ROOT))])
    archive = source / "mapping-designationREVOKED.nq"
    fixture = source / "mapping-restore-designationREVOKED"
    digest = hashlib.sha256(archive.read_bytes()).hexdigest()
    prefix = "urn:demo:first:"
    sem = "urn:demo:sem:"
    # Inspect the test archive for its generated receipt. The running registry validates
    # the registration, mapping digest, grant and current head on every decision.
    predicate = "<urn:karabakom:storage:review> "
    reviews = [json.loads(json.JSONDecoder().raw_decode(line.split(predicate, 1)[1])[0])
               for line in archive.read_text().splitlines() if predicate in line and prefix + "ownedMap1" in line]
    receipt, = {r["registration"] for r in reviews if r["revision"] == prefix + "ownedMap1"}
    config = (fixture / "karabakom.yaml").read_text()
    config += f'  mcp: {{version: 1, enabled: true, port: {mcp}, endpoint: /catalog/mcp, resource-uri: "{resource}"}}\n'
    (directory / "karabakom.yaml").write_text(config)
    lock = (fixture / "karabakom.lock.json").read_bytes()
    (directory / "karabakom.lock.json").write_bytes(lock)
    (directory / "keys.json").write_bytes((directory / "public-keys.json").read_bytes())
    transfer = [JAVA, "-cp", cp, ROOT / "tools/storage/org/karabakom/tools/StoreTransfer.java"]
    for action in ("restore", "verify"):
        subprocess.run([*transfer, action, directory / "db", archive, digest], env=PROCESS_ENV, check=True, timeout=120)
    print("RESTORED governed banking fixture", digest, flush=True)
    command = [JAVA, "-Xmx3g", "-cp", cp, COMMAND[-1], directory, str(rest), "https"]
    with packaged_server(directory, command, env):
        api = SearchClient(tls, issuer, clients, rest, resource, json.loads(lock)["compositionIdentity"], "mapped", archived=True)
        mapped = json.loads((source / "request.json").read_bytes())
        mapped.update(capability=prefix + "principal", includeUnavailable=True, purpose=sem + "inspection")
        mapped["inputs"] = [{"identifierScheme": sem + "loanKey", "meaning": sem + "requestedMeasure"}]
        mapped["outputs"][0].update(meaning=sem + "requestedMeasure", mappingRevision=prefix + "ownedMap1",
                                    mappingSelector="designation", mappingContext=prefix + "context")
        grouped = {**mapped, "outputs": [dict(mapped["outputs"][0])]}
        for key in ("mappingRevision", "mappingSelector", "mappingContext"):
            del grouped["outputs"][0][key]
        location = {"dataset": prefix + "service1", "grain": sem + "oneLoan", "schema": prefix + "schema1",
                    "container": prefix + "rows", "collectionSlot": prefix + "collection"}
        grouped["outputs"][0].update(**location, meaning=sem + "offeredMeasure",
                                     element=prefix + "nominalAmount", relativeSelector="/record/nominalAmount")
        grouped["outputs"].append({**location, "element": prefix + "outstandingAmount", "meaning": sem + "outstandingPrincipal"})
        grouped["outputs"].extend({**location, "element": prefix + key} for key in ("loanId", "currency"))
        group = api.compare("historical-grouped", grouped, "mapped")["compatible"]
        assert len(group) == 1 and sum("member" in c for c in group[0]["contractAssessment"]["conditions"]) == 4
        wrong = {**grouped, "outputs": [dict(v, grain=sem + "unrelated") for v in grouped["outputs"]]}
        assert not api.compare("incompatible-group-grain", wrong, "mapped")["compatible"]
        assert not api.compare("archived-revocation", mapped, "mapped")["compatible"]
        exact = {"registration": receipt, "revision": prefix + "ownedMap1"}

        def review(actor, action, body):
            scope = "mapping:review:read mapping:review:approve mapping:review:revoke" if actor == "independent" else "registry:publish"
            token = api.token(actor, scope=scope)
            status, _, raw = request(tls, api.rest + "registry/mapping-reviews/" + action, "POST",
                                     {"Content-Type": "application/json", "Authorization": "Bearer " + token}, json.dumps(body))
            assert status == 200, (actor, action, status, raw[:200])
            return json.loads(raw)

        target = None
        for decision in ("APPROVED", "REVOKED"):
            state = review("independent", "inspect", exact)
            common = {**exact, "snapshot": state["snapshot"], "context": state["scope"]["context"],
                      "policy": state["scope"]["policy"], "composition": api.composition, "digest": state["digest"]}
            now = datetime.now(timezone.utc)
            issue = {**common, "key": "parity-issue-" + decision, "decision": decision,
                     "from": (now - timedelta(minutes=1)).isoformat(), "until": (now + timedelta(hours=1)).isoformat(),
                     "reason": "Independent parity qualification", "evidence": "urn:demo:evidence:inspection"}
            if target:
                issue["target"] = target
            record = review("independent", "issue", issue)["review"]
            if decision == "APPROVED":
                assert not api.compare("pending-approval", mapped, "mapped")["compatible"]
                target = record["id"]
            review("reviewer", "publish", {**common, "key": "parity-publish-" + decision, "review": record["id"]})
            checked = api.compare("published-" + decision.lower(), mapped, "mapped")
            rows = checked["compatible"]
            if decision == "APPROVED":
                assert len(rows) == 1 and target in json.dumps(rows[0]["contractAssessment"]["conditions"])
            else:
                assert not rows


    # Activate an independent withdrawal rehearsal only after the mapping proof.
    # Updating local operator jurisdiction changes the policy digest of past approvals.
    stable, revision = prefix + "temporaryCatalog", prefix + "temporaryCatalog1"
    lines = config.splitlines()
    for i, line in enumerate(lines):
        if line.startswith("        reviewer: ") or line.startswith("        mapped: "):
            name, raw = line.split(": ", 1)
            grant = json.loads(raw)
            grant["resources"].extend([stable, revision])
            if name.strip() == "reviewer":
                grant["permissions"].append("registry:withdraw")
            else:
                grant["permissions"].append("describe:read")
            lines[i] = name + ": " + json.dumps(grant)
    assignments = lines.index("    assignments:") + 1
    lines[assignments:assignments] = [f"      '{name}': first" for name in (stable, revision)]
    (directory / "karabakom.yaml").write_text("\n".join(lines) + "\n")
    with packaged_server(directory, command, env):
        api = SearchClient(tls, issuer, clients, rest, resource, json.loads(lock)["compositionIdentity"], "mapped", archived=True)
        scope = "registry:validate registry:approve registry:publish registry:withdraw"
        review_headers = {"Authorization": "Bearer " + api.token("reviewer", scope=scope)}
        reg_headers = {"Authorization": "Bearer " + api.token("first", scope="registration:submit"),
                       "Registration-Version": "1", "Ontology-Composition": api.composition,
                       "Content-Type": "application/n-quads", "Idempotency-Key": "parity-offering"}
        root = "https://karabakom.org/karabakom/ontology/"
        kind = "http://www.w3.org/1999/02/22-rdf-syntax-ns#type"
        triples = [(stable, kind, "<" + root + "capability/CapabilityOffering>"),
                   (revision, kind, "<" + root + "core/ResourceVersion>"),
                   (revision, root + "core/isVersionOf", "<" + stable + ">"),
                   (revision, root + "core/versionIdentifier", '"1"'),
                   (revision, root + "capability/providerDeclaration", "<" + prefix + "role>"),
                   (revision, root + "capability/realizesCapability", "<" + prefix + "principal>"),
                   (revision, root + "capability/commitsToContractRevision", "<" + prefix + "contract1>")]
        packet = "".join(f"<{s}> <{p}> {o} <urn:registration:assertions> .\n" for s, p, o in triples)
        status, _, raw = request(tls, api.rest + "registrations", "POST", reg_headers, packet)
        assert status == 202, (status, raw[:200])
        receipt = json.loads(raw)["registrationId"]
        route = api.rest + "registry/registrations/" + receipt + "/"
        criteria = {"capability": prefix + "principal", "includeUnbound": True, "includeUnavailable": True}
        def inspect_current(expected):
            for attempt in range(3):
                status, _, raw = protocol(tls, resource, "tools/call", api.token("mapped", resource, "describe:read"),
                                          "semantic_describe", {"kind": "OFFERING", "iri": revision})
                result = json.loads(raw)["result"]
                if result.get("isError") and result["content"][0]["text"] == "RATE_LIMITED":
                    time.sleep(61)
                    continue
                assert status == 200
                if expected:
                    assert result["structuredContent"]["iri"] == revision
                else:
                    assert result["isError"] and result["content"][0]["text"] == "RESOURCE_NOT_AVAILABLE"
                return
            raise AssertionError("Description budget did not reopen")

        inspect_current(False)
        before = api.compare("offering-before-publication", criteria, "mapped")
        assert revision not in json.dumps(before)
        for action in ("validate", "approve", "publish"):
            status, _, data = request(tls, route + action, "POST", review_headers)
            assert status == 200, (action, status, data[:200])
            review_headers["Publication-Plan"] = json.loads(data)["plan"]
        published = api.compare("published-offering", criteria, "mapped")
        assert revision in [row["offering"] for row in published["conditional"]]
        inspect_current(True)
        status, _, data = request(tls, route + "withdraw", "POST", {**review_headers, "Withdrawal-Offering": revision,
                                                                    "Withdrawal-Reason": "qualification completed"})
        assert status == 200 and json.loads(data)["state"] == "WITHDRAWN", (status, data[:200])
        inspect_current(False)
        withdrawn = api.compare("withdrawn-offering", criteria, "mapped")
        assert revision not in json.dumps(withdrawn) and withdrawn["snapshot"] != published["snapshot"]


def run(profile, archive=None, verification=None, *, provider_test=None, lifecycle=None):
    with tempfile.TemporaryDirectory() as work:
        directory = Path(work)
        secret = directory / "password"
        secret.write_text(secrets.token_hex(24))
        store = directory / "listener.p12"
        cert = directory / "cert.pem"
        common = ["-alias", "listener", "-keystore", store, "-storepass:file", secret]
        subprocess.run([KEYTOOL, "-genkeypair", "-keyalg", "RSA", "-storetype", "PKCS12",
                        "-dname", "CN=localhost", "-ext", "SAN=ip:127.0.0.1", *common], env=PROCESS_ENV, check=True)
        subprocess.run([KEYTOOL, "-exportcert", "-rfc", "-file", cert, *common], env=PROCESS_ENV, check=True)
        tls = ssl.create_default_context(cafile=str(cert))
        env = dict(PROCESS_ENV, KARABAKOM_TLS_KEYSTORE=str(store), KARABAKOM_TLS_PASSWORD_FILE=str(secret),
                   KARABAKOM_TLS_BIND="127.0.0.1")
        key, _, _ = load_key_and_certificates(store.read_bytes(), secret.read_bytes())
        # Only the test HTTPS socket uses this key. Token signing uses an independent RSA key.
        pem = directory / "issuer-tls.key"
        pem.write_bytes(key.private_bytes(serialization.Encoding.PEM, serialization.PrivateFormat.PKCS8,
                                          serialization.BestAvailableEncryption(secret.read_bytes())))
        server_tls = ssl.SSLContext(ssl.PROTOCOL_TLS_SERVER)
        server_tls.load_cert_chain(cert, pem, password=secret.read_text())
        rest, mcp = port(), port()
        resource = f"https://127.0.0.1:{mcp}/catalog/mcp"
        clients = {name: secrets.token_urlsafe(32) for name in
                   ("reader", "conceptReader", "detailReader", "pairReader", "allReader", "native-client", "catalog", "limited", "withoutSchema", "withoutBinding", "panel", "mapped", "concealed", "independent", "reviewer", "first", "steward", "private-outsider")}
        with test_issuer(directory, server_tls, resource, clients, archived=archive is not None, provider_test=provider_test) as issuer:
            if archive:
                verify_governed(archive, directory, tls, issuer, clients, rest, mcp, resource, env)
            elif profile == "security":
                verify(directory, tls, issuer, clients, rest, mcp, resource, env)
            else:
                verify_parity("banking" if profile == "private-proposal" else profile,
                              directory, tls, issuer, clients, rest, mcp, resource, env,
                              verification, provider_test=provider_test, lifecycle=lifecycle)
        print(f"Packaged HTTPS {profile} checks passed.", flush=True)


if __name__ == "__main__":
    profiles = ["security", "native", "banking", "insurance", "manufacturing", "cross-domain", "private-proposal"]
    parser = argparse.ArgumentParser(description=__doc__)
    selection = parser.add_mutually_exclusive_group()
    selection.add_argument("--profile", choices=profiles)
    selection.add_argument("--mapping-fixture", type=Path, help="retained Step 22 banking mapping qualification directory")
    args = parser.parse_args()
    for profile in (["governed"] if args.mapping_fixture else [args.profile] if args.profile else profiles):
        run(profile, args.mapping_fixture)
