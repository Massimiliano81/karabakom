# SPDX-License-Identifier: Apache-2.0
"""Opt-in packaged AI round trip. Supply a local, isolated RFC1918 interface."""
from contextlib import closing
import hashlib
import http.client
import http.server
import ipaddress
import json
import os
from pathlib import Path
import secrets
import shutil
import ssl
import subprocess
import sys
import tempfile
import threading
import uuid

import qualify


class Simulator(http.server.BaseHTTPRequestHandler):
    protocol_version = 'HTTP/1.1'

    def log_message(self, *args):
        pass

    def handle_one_request(self):
        self.connection.settimeout(10)
        super().handle_one_request()

    def respond(self, expected, payload):
        if (self.client_address[0] != self.server.server_address[0] or self.path != expected
                or self.headers.get("Authorization") != "Bearer " + self.server.token):
            self.send_error(401)
            return
        data = json.dumps(payload).encode()
        self.send_response(200)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(data)))
        self.end_headers()
        self.wfile.write(data)

    def do_GET(self):
        if getattr(self.server, "invalid_catalog", False):
            self.respond("/v1/models", {"data": [{"id": "../untrusted"}]})
            return
        self.respond("/v1/models", {"data": [{"id": "small", "name": "display"},
                                             {"id": "hidden/other", "name": "small"}]})

    def do_POST(self):
        body = json.loads(self.rfile.read(int(self.headers["Content-Length"])))
        assert body["model"] == "small" and body["max_tokens"] <= 8
        self.respond("/v1/chat/completions", {"choices": [{"message": {"content": "OK"}}]})


class Lab:
    def __init__(self, work, server):
        self.work = work
        self.server = server
        self.endpoint = f"https://lab.example:{server.server_port}/v1"
        server.token = secrets.token_hex(24)
        self.token = server.token

    def prepare(self, java, cp, installation):
        root = self.work / "private"
        root.mkdir(mode=0o777 if os.name == 'nt' else 0o700)
        if os.name == "nt":
            user = subprocess.check_output(["whoami"], text=True).strip()
            subprocess.run(["icacls", root, "/inheritance:r", "/grant:r", user + ":(OI)(CI)F"],
                           check=True, stdout=subprocess.DEVNULL)
        keys, checkpoints, escrow = [root / name for name in ("keys", "checkpoints", "escrow")]
        for folder in (keys, checkpoints, escrow):
            folder.mkdir(mode=0o777 if os.name == 'nt' else 0o700)
        options = [f"-Dkarabakom.ai.keys={keys}", f"-Dkarabakom.ai.checkpoints={checkpoints}",
                   f"-Dkarabakom.ai.grants={root / 'grants'}"]
        launcher = [java, *options, "-cp", cp]
        epoch = subprocess.check_output([*launcher, "org.karabakom.setup.Setup", "prepare-ai",
                                         "--config-dir", installation], text=True).strip()
        uuid.UUID(epoch)
        shutil.copy(keys / epoch, escrow / epoch)
        subprocess.run([*launcher, "org.karabakom.persistence.AiCustody", "initialize",
                        installation, epoch, escrow / epoch], check=True)

        def openssl(*args):
            subprocess.run(["openssl", *args], cwd=root, check=True, capture_output=True)

        openssl("req", "-x509", "-newkey", "rsa:2048", "-nodes", "-days", "1",
                "-keyout", "ca.key", "-out", "ca.pem", "-subj", "/CN=Lab Root",
                "-addext", "basicConstraints=critical,CA:TRUE")
        openssl("req", "-new", "-newkey", "rsa:2048", "-nodes", "-keyout", "server.key",
                "-out", "server.csr", "-subj", "/CN=lab.example")
        (root / "extensions").write_text("subjectAltName=DNS:lab.example\nbasicConstraints=CA:FALSE\n")
        openssl("x509", "-req", "-in", "server.csr", "-CA", "ca.pem", "-CAkey", "ca.key",
                "-days", "1", "-out", "server.pem", "-extfile", "extensions")
        digest = hashlib.sha256(ssl.PEM_cert_to_DER_cert((root / "ca.pem").read_text())).hexdigest()
        shutil.copy(root / "ca.pem", root / (digest + ".pem"))
        (root / "grants").write_text(
            "custom http://local.example:8000/v1 small local 127.0.0.1 - small none max_tokens deny\n"
            f"custom {self.endpoint} small private {self.server.server_address[0]} {digest} small bearer max_tokens allow\n")
        tls = ssl.SSLContext(ssl.PROTOCOL_TLS_SERVER)
        tls.load_cert_chain(root / "server.pem", root / "server.key")
        self.server.socket = tls.wrap_socket(self.server.socket, server_side=True)
        return options

    def exercise(self, port, context, password):
        threading.Thread(target=self.server.serve_forever, daemon=True).start()
        try:
            self.lifecycle(port, context, password)
        finally:
            self.server.shutdown()

    def lifecycle(self, port, context, password):
        base = "/api/v1/admin/ai-providers"
        headers = {"Host": "admin.example", "Origin": "https://admin.example"}
        with closing(http.client.HTTPSConnection("127.0.0.1", port, context=context, timeout=30)) as conn:
            conn.request("POST", "/api/v1/admin/login", password, {**headers, "Content-Type": "text/plain"})
            login = conn.getresponse()
            assert login.status == 204
            login.read()
            headers.update({"Cookie": login.headers["Set-Cookie"].split(";")[0],
                            "X-CSRF-Token": login.headers["X-CSRF-Token"]})

        def call(method="GET", path="", body=None, status=200):
            with closing(http.client.HTTPSConnection("127.0.0.1", port, context=context, timeout=30)) as conn:
                conn.request(method, base + path, json.dumps(body) if body is not None else None,
                             {**headers, "Content-Type": "application/json"})
                result = conn.getresponse()
                data = result.read()
                assert self.token.encode() not in data and "no-store" in result.headers["Cache-Control"]
                assert result.status == status, (method, path, result.status, status, json.loads(data).get('code') if data else None)
                if result.status < 300:
                    headers["If-Match"] = result.headers["ETag"]
                return json.loads(data) if data else {}

        assert call()["total"] == 0
        settings = dict(name="Lab", description="Isolated gateway", preset="custom",
                        endpoint=self.endpoint, model="small", zone="private")
        call("POST", "", dict(settings, description="x" * 241), 400)
        first = call("POST", "", settings, 201)["item"]
        assert first["description"] == settings["description"]
        a = "/" + first["id"]
        call("PATCH", a, dict(settings, name="Lab A"))

        def authorize(path):
            intent = call("POST", path + "/credential-intent", {})["intent"]
            call("PUT", path + "/credential", dict(intent=intent, secret=self.token), 204)
            assert call("GET", path)["item"]["credentialPresent"]

        def test(path, operation):
            result = call("POST", path + "/" + operation, dict(requestId=str(uuid.uuid4()), confirm=True))
            assert result["outcome"] == "OK"
            if operation == "models":
                assert result["models"] == ["small"]
            if operation == "connection":
                assert result["models"] == []

        def select(path, generation, status=200):
            state = call()
            old = state.get("activeItem") or {}
            new = call("GET", path)["item"] if path else {}
            command = dict(generation=generation, oldId=old.get("id", ""), oldVersion=old.get("version", 0),
                           newId=new.get("id", ""), newVersion=new.get("version", 0))
            call("PUT", "/activation", command, status)
            assert call().get("active") == (new if status == 200 else old).get("id")

        self.server.token = secrets.token_hex(24)
        authorize(a)
        denied = call("POST", a + "/connection", dict(requestId=str(uuid.uuid4()), confirm=True), 502)
        assert denied["code"] == "AUTHENTICATION"
        self.server.token = self.token
        authorize(a)
        self.server.invalid_catalog = True
        invalid = call("POST", a + "/connection", dict(requestId=str(uuid.uuid4()), confirm=True), 502)
        assert invalid["code"] == "CATALOG_INVALID" and "untrusted" not in json.dumps(invalid)
        self.server.invalid_catalog = False
        for action in ("connection", "models", "inference"):
            test(a, action)
        select(a, 0)
        call("PATCH", a, settings, 409)
        test(a, "connection")
        second = call("POST", a + "/duplicate", dict(name="Lab B"), 201)["item"]
        assert second["description"] == settings["description"]
        assert not second["credentialPresent"] and not second["active"]
        b = "/" + second["id"]
        select(b, 1, 409)
        authorize(b)
        test(b, "inference")
        select(b, 0, 412)
        select(b, 1)
        select("", 2)
        anonymous = dict(settings, endpoint="http://local.example:8000/v1", zone="local",
                         authentication="none", name="Anonymous")
        assert call("PATCH", a, anonymous, 400)["code"] == "http_authorization_required"
        assert call("GET", a)["item"]["credentialPresent"]
        updated = call("PATCH", a, dict(anonymous, allowInsecureHttp=True))["item"]
        assert updated["allowInsecureHttp"] and not updated["credentialPresent"] and not updated["verified"]
        call("DELETE", a, status=204)
        for path in (b,):
            call("DELETE", path + "/credential", status=204)
            call("DELETE", path, status=204)
        assert call()["total"] == 0
        assert call("GET", "/audit?limit=10")["items"]
        print("AI_LIFECYCLE_PASS", flush=True)


def run(address, lab=Lab):
    if not any(ipaddress.ip_address(address) in ipaddress.ip_network(net)
               for net in ("10.0.0.0/8", "172.16.0.0/12", "192.168.0.0/16")):
        raise ValueError("Provide a local private interface")
    with tempfile.TemporaryDirectory(prefix="karabakom-lab-") as directory:
        work = Path(directory)
        with http.server.HTTPServer((address, 0), Simulator) as server:
            qualify.run(work, native_review=True, administrator=True, ai_only=True, ai_lab=lab(work, server))


if __name__ == "__main__":
    run(sys.argv[1])
