"""Packaged, independent HTTPS MCP and OAuth qualification using a disposable test issuer."""
import base64
from concurrent.futures import ThreadPoolExecutor
from contextlib import contextmanager
import http.client
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
import json
import os
from pathlib import Path
import queue
import secrets
import socket
import ssl
import subprocess
import tempfile
import threading
import time
from urllib.parse import parse_qs, urlencode, urlsplit
from urllib.request import parse_http_list, parse_keqv_list

from cryptography.hazmat.primitives import hashes, serialization
from cryptography.hazmat.primitives.asymmetric import padding, rsa
from cryptography.hazmat.primitives.serialization.pkcs12 import load_key_and_certificates

ROOT = Path(__file__).resolve().parents[2]
TARGET = ROOT / "libraries/karabakom-mcp-server/target"
JAVA = Path(os.environ["JAVA_HOME"]) / "bin/java"
KEYTOOL = JAVA.with_name("keytool")
CP = os.pathsep.join(map(str, [next(TARGET.glob("karabakom-mcp-server-*.jar")), TARGET / "lib/*"]))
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
def test_issuer(directory, server_tls, resource, clients):
    """Loopback AS with fixed clients, per-client resource/scope grants and RSA signing."""
    signing = rsa.generate_private_key(public_exponent=65537, key_size=2048)
    numbers = signing.public_key().public_numbers()
    jwk = {"kid": "test-key", "kty": "RSA", "use": "sig", "alg": "RS256"}
    for field in ("e", "n"):
        value = getattr(numbers, field)
        jwk[field] = b64(value.to_bytes((value.bit_length() + 7) // 8, "big"))
    (directory / "public-keys.json").write_text(json.dumps({"keys": [jwk]}))
    grants = {"reader": {resource: {"discovery:read", "discovery:read:all"}},
              "native-client": {resource: {"discovery:read"}, "karabakom": {"registration:context:read"}}}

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
            params = parse_qs(self.rfile.read(size).decode())
            required = {"grant_type", "scope"}
            if set(params) not in (required, required | {"resource"}) or any(len(v) != 1 for v in params.values()):
                return self.reply({"error": "invalid_request"}, 400)
            if params["grant_type"] != ["client_credentials"]:
                return self.reply({"error": "unsupported_grant_type"}, 400)
            # REST retains its installation-wide default audience. Only MCP uses a resource indicator.
            if "resource" in params and params["resource"] != [resource]:
                return self.reply({"error": "invalid_target"}, 400)
            audience, scope = params.get("resource", ["karabakom"])[0], params["scope"][0]
            if audience not in grants[client]:
                return self.reply({"error": "invalid_target"}, 400)
            if scope not in grants[client][audience]:
                return self.reply({"error": "invalid_scope"}, 400)
            now = int(time.time())
            claims = {"iss": issuer, "aud": audience, "sub": client, "client_id": client, "scope": scope,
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
    fields = {"grant_type": "client_credentials", "scope": scope}
    if resource is not None:
        fields["resource"] = resource
    form = urlencode(fields)
    code, _, data = request(tls, endpoint, "POST", headers, form)
    assert code == 200 and json.loads(data)["token_type"] == "Bearer"
    return json.loads(data)["access_token"]


def protocol(tls, resource, method, token=None, tool=None):
    headers = {"Accept": "application/json, text/event-stream", "Content-Type": "application/json",
               "Mcp-Method": method, "MCP-Protocol-Version": VERSION}
    if token:
        headers["Authorization"] = "Bearer " + token
    meta = {"io.modelcontextprotocol/protocolVersion": VERSION,
            "io.modelcontextprotocol/clientInfo": {"name": "independent-python", "version": "1"},
            "io.modelcontextprotocol/clientCapabilities": {}}
    body = {"jsonrpc": "2.0", "id": 1, "method": method, "params": {"_meta": meta}}
    if tool is not None:
        headers["Mcp-Name"] = tool
        body["params"].update(name=tool, arguments={})
    return request(tls, resource, "POST", headers, json.dumps(body))


def challenge(headers):
    scheme, parameters = headers["WWW-Authenticate"].split(" ", 1)
    assert scheme.lower() == "bearer"
    return parse_keqv_list(parse_http_list(parameters))


def protected_client(tls, resource, issuer, clients, provider_token, rest_url, jwks):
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
    assert document["scopes_supported"] == ["discovery:read"]
    assert document["bearer_methods_supported"] == ["header"]
    code, _, data = request(tls, document["authorization_servers"][0] + "/.well-known/oauth-authorization-server")
    assert code == 200
    authorization = json.loads(data)
    assert authorization["issuer"] == issuer
    endpoint = authorization["token_endpoint"]
    scope = initial.get("scope", " ".join(document["scopes_supported"]))
    token = acquire(tls, endpoint, clients, "reader", document["resource"], scope)
    for method in ("server/discover", "tools/list"):
        code, headers, data = protocol(tls, resource, method, token)
        assert code == 200, (method, code)
        result = json.loads(data)["result"]
        assert "no-store" in headers["Cache-Control"]
        if method == "tools/list":
            assert result["tools"] == []
        else:
            assert VERSION in data.decode() and "karabakom" in data.decode()
    code, _, data = protocol(tls, resource, "tools/call", token, tool="semantic_search")
    assert code in (200, 400) and json.loads(data)["error"]["code"] == -32602
    assert protocol(tls, resource, "tools/call", tool="semantic_search")[0] == 401
    code, headers, _ = protocol(tls, resource, "server/discover", provider_token)
    assert code == 401 and challenge(headers)["error"] == "invalid_token"
    assert request(tls, rest_url, headers={"Authorization": "Bearer " + token})[0] == 401
    wrong_scope = acquire(tls, endpoint, clients, "reader", resource, "discovery:read:all")
    code, headers, _ = protocol(tls, resource, "server/discover", wrong_scope)
    assert code == 403
    params = challenge(headers)
    assert params["scope"] == "discovery:read" and params["error"] == "insufficient_scope"
    provider = acquire(tls, endpoint, clients, "native-client", resource, "discovery:read")
    code, headers, _ = protocol(tls, resource, "tools/list", provider)
    assert code == 403 and "insufficient_scope" not in headers.get("WWW-Authenticate", "")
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
  persistence: {version: 1, type: tdb2, directory: db}
  runtime: {version: 1, enabled: true}
  discovery: {version: 1, enabled: true}
"""
    config.write_text(base)
    subprocess.run([*COMMAND, directory], check=True, timeout=90)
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
        log = directory / "runtime.log"
        with log.open("wb") as stream, subprocess.Popen(args, env=env, stdin=subprocess.PIPE,
                                                         stdout=subprocess.PIPE, stderr=stream) as process:
            try:
                ready = queue.Queue()
                threading.Thread(target=lambda: ready.put(process.stdout.readline()), daemon=True).start()
                assert ready.get(timeout=90).strip() == b"READY"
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
            finally:
                process.stdin.close()
                try:
                    code = process.wait(timeout=45)
                except subprocess.TimeoutExpired:
                    process.kill()
                    process.wait()
                    raise
            assert code == 0
        if enabled:
            audit = log.read_text(errors="replace")
            for event in ("AUTHENTICATED", "INVALID_AUDIENCE", "DISCOVERY_AUTHORIZED", "DISCOVERY_DENIED", "SCOPE_DENIED", "RATE_LIMITED"):
                assert event in audit, event
            for value in [*clients.values(), *private_values]:
                assert value not in audit, "credential present in process log"
        closed(rest)
        closed(mcp)


with tempfile.TemporaryDirectory() as work:
    directory = Path(work)
    secret = directory / "password"
    secret.write_text(secrets.token_hex(24))
    store = directory / "listener.p12"
    cert = directory / "cert.pem"
    common = ["-alias", "listener", "-keystore", store, "-storepass:file", secret]
    subprocess.run([KEYTOOL, "-genkeypair", "-keyalg", "RSA", "-storetype", "PKCS12",
                    "-dname", "CN=localhost", "-ext", "SAN=ip:127.0.0.1", *common], check=True)
    subprocess.run([KEYTOOL, "-exportcert", "-rfc", "-file", cert, *common], check=True)
    tls = ssl.create_default_context(cafile=str(cert))
    env = dict(os.environ, KARABAKOM_TLS_KEYSTORE=str(store), KARABAKOM_TLS_PASSWORD_FILE=str(secret),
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
    clients = {name: secrets.token_urlsafe(32) for name in ("reader", "native-client")}
    with test_issuer(directory, server_tls, resource, clients) as issuer:
        verify(directory, tls, issuer, clients, rest, mcp, resource, env)
print("Packaged OAuth acquisition, MCP discovery, empty tools, denial paths, REST and lifecycle passed.")
