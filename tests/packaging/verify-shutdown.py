# SPDX-License-Identifier: Apache-2.0
"""Focused packaged REST/MCP JVM-hook drain on a disposable installation."""
import importlib.util
from concurrent.futures import ThreadPoolExecutor
import http.client
import json
import os
from pathlib import Path
import queue
import secrets
import shutil
import socket
import ssl
import subprocess
import sys
import tempfile
import threading
import time

from cryptography.hazmat.primitives import serialization
from cryptography.hazmat.primitives.serialization.pkcs12 import load_key_and_certificates

sys.dont_write_bytecode = True
SPEC = importlib.util.spec_from_file_location("mcp_packaging", Path(__file__).with_name("verify-mcp.py"))
api = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(api)


def partial(tls, port, path, headers, body):
    raw = socket.create_connection(("127.0.0.1", port), timeout=10)
    connection = tls.wrap_socket(raw, server_hostname="127.0.0.1")
    connection.settimeout(20)
    fields = {"Host": f"127.0.0.1:{port}", "Content-Length": str(len(body)), "Connection": "close", **headers}
    header = "POST " + path + " HTTP/1.1\r\n" + "".join(f"{key}: {value}\r\n" for key, value in fields.items()) + "\r\n"
    connection.sendall(header.encode() + body[:1])
    return connection, body[1:]


def response(connection, rest):
    connection.sendall(rest)
    result = http.client.HTTPResponse(connection)
    result.begin()
    status = result.status
    data = result.read()
    connection.close()
    if not data:
        raise AssertionError(f"Protected response had status {status} and an empty body")
    return status, json.loads(data)


def accepted(process, rest_handlers=1, mcp_handlers=1):
    for _ in range(50):
        process.stdin.write(b"?")
        process.stdin.flush()
        result = queue.Queue()
        threading.Thread(target=lambda: result.put(process.stdout.readline()), daemon=True).start()
        rest, mcp = map(int, result.get(timeout=5).split())
        if rest >= rest_handlers and mcp >= mcp_handlers:
            return
        time.sleep(0.1)
    raise AssertionError("Expected HTTP handlers did not reach their body-read barriers")


def native_request(tls, url, token):
    target = api.urlsplit(url)
    connection = http.client.HTTPSConnection(target.hostname, target.port, context=tls, timeout=150)
    try:
        connection.request("GET", target.path, headers={"Authorization": "Bearer " + token})
        reply = connection.getresponse()
        reply.read()
        return reply.status
    finally:
        connection.close()


def run():
    with tempfile.TemporaryDirectory(prefix="karabakom-shutdown-") as work:
        directory = Path(work)
        secret = directory / "password"
        secret.write_text(secrets.token_hex(24))
        store = directory / "listener.p12"
        cert = directory / "cert.pem"
        common = ["-alias", "listener", "-keystore", store, "-storepass:file", secret]
        subprocess.run([api.KEYTOOL, "-genkeypair", "-keyalg", "RSA", "-storetype", "PKCS12",
                        "-dname", "CN=localhost", "-ext", "SAN=ip:127.0.0.1", *common],
                       env=api.PROCESS_ENV, check=True, capture_output=True, timeout=30)
        subprocess.run([api.KEYTOOL, "-exportcert", "-rfc", "-file", cert, *common],
                       env=api.PROCESS_ENV, check=True, capture_output=True, timeout=30)
        tls = ssl.create_default_context(cafile=str(cert))
        key, _, _ = load_key_and_certificates(store.read_bytes(), secret.read_bytes())
        pem = directory / "issuer-tls.key"
        pem.write_bytes(key.private_bytes(serialization.Encoding.PEM, serialization.PrivateFormat.PKCS8,
                                          serialization.BestAvailableEncryption(secret.read_bytes())))
        issuer_tls = ssl.SSLContext(ssl.PROTOCOL_TLS_SERVER)
        issuer_tls.load_cert_chain(cert, pem, password=secret.read_text())
        rest, mcp = api.port(), api.port()
        resource = f"https://127.0.0.1:{mcp}/catalog/mcp"
        clients = {name: secrets.token_urlsafe(32) for name in ("first", "reader")}
        env = dict(api.PROCESS_ENV, KARABAKOM_TLS_KEYSTORE=str(store), KARABAKOM_TLS_PASSWORD_FILE=str(secret),
                   KARABAKOM_TLS_BIND="127.0.0.1")
        with api.test_issuer(directory, issuer_tls, resource, clients) as issuer:
            base = (api.ROOT / "config/security.example.yaml").read_text().replace(
                "https://identity.example.org/machines", issuer).replace("principal: native-client", "principal: first")
            base += f'''\n      consumers:\n        reader:\n          enabled: true\n          permissions: ["discovery:read"]\n          resources: ["urn:fixture:native:x"]\n  persistence: {{version: 1, type: tdb2, directory: db}}\n  runtime: {{version: 1, enabled: true}}\n  discovery: {{version: 1, enabled: true}}\n  registration:\n    version: 1\n    assignments: {{'urn:fixture:native:asset': native, 'urn:fixture:native:asset:v1': native}}\n  mcp: {{version: 1, enabled: true, port: {mcp}, endpoint: /catalog/mcp, resource-uri: "{resource}"}}\n'''
            (directory / "karabakom.yaml").write_text(base)
            subprocess.run([*api.COMMAND, directory], env=api.PROCESS_ENV, check=True, timeout=90,
                           capture_output=True)
            with socket.socket() as occupied:
                occupied.bind(("127.0.0.1", rest))
                occupied.listen()
                failed = subprocess.run([*api.COMMAND, directory, str(rest), "https"],
                                        env=env, stdin=subprocess.DEVNULL, capture_output=True, timeout=90)
                assert failed.returncode != 0, "Primary bind failure was accepted"
            api.closed(rest)
            api.closed(mcp)
            subprocess.run([*api.COMMAND, directory, "open"], env=api.PROCESS_ENV,
                           check=True, capture_output=True, timeout=90)
            with socket.socket() as occupied:
                occupied.bind(("127.0.0.1", rest))
                occupied.listen()
                with subprocess.Popen([*api.COMMAND, directory, str(rest), "https", "rest-conflict"],
                                      env=env, stdin=subprocess.PIPE, stdout=subprocess.PIPE,
                                      stderr=subprocess.PIPE) as survivor:
                    try:
                        ready = queue.Queue()
                        threading.Thread(target=lambda: ready.put(survivor.stdout.readline()), daemon=True).start()
                        assert ready.get(timeout=90).strip() == b"REST_BIND_CLEANUP_VERIFIED"
                        assert survivor.poll() is None
                        api.closed(mcp)
                        survivor.stdin.close()
                        assert survivor.wait(timeout=30) == 0
                    finally:
                        if survivor.poll() is None:
                            survivor.kill()
                            survivor.wait()
            print("Surviving startup process verified REST bind cleanup", flush=True)
            composition = json.loads((directory / "karabakom.lock.json").read_text())["compositionIdentity"]
            rest_token = api.acquire(tls, issuer + "/token", clients, "first", None, "registration:submit")
            mcp_token = api.acquire(tls, issuer + "/token", clients, "reader", resource, "discovery:read")
            root = "https://karabakom.org/karabakom/ontology/"
            graph = "<urn:registration:assertions> .\n"
            asset = "urn:fixture:native:asset"
            revision = asset + ":v1"
            quad = lambda s, p, o: f"<{s}> <{p}> {o} {graph}"
            packet = (quad(asset, "http://www.w3.org/1999/02/22-rdf-syntax-ns#type", f"<{root}asset/Application>")
                      + quad(revision, "http://www.w3.org/1999/02/22-rdf-syntax-ns#type", f"<{root}core/ResourceVersion>")
                      + quad(revision, root + "core/isVersionOf", f"<{asset}>")
                      + quad(revision, root + "core/versionIdentifier", '"1"')).encode()
            mcp_body = json.dumps(api.rpc_body("tools/call", "semantic_search", {"composition": composition,
                                      "capability": "urn:fixture:native:x"})).encode()
            command = [*api.COMMAND, directory, str(rest), "https"]
            with (directory / "runtime.log").open("wb") as log, subprocess.Popen(
                    command, env=env, stdin=subprocess.PIPE, stdout=subprocess.PIPE, stderr=log) as process:
                try:
                    ready = queue.Queue()
                    threading.Thread(target=lambda: ready.put(process.stdout.readline()), daemon=True).start()
                    assert ready.get(timeout=90).strip() == b"READY"
                    assert api.request(tls, f"https://127.0.0.1:{rest}/api/v1/registration-context")[0] == 401
                    assert api.protocol(tls, resource, "server/discover")[0] == 401
                    probe_url = f"https://127.0.0.1:{rest}/api/v1/registrations"
                    probe_headers = {"Authorization": "Bearer " + rest_token, "Content-Type": "application/n-quads"}
                    assert api.request(tls, probe_url, "POST", probe_headers, "")[0] not in (404, 503)
                    rest_socket, rest_tail = partial(tls, rest, "/api/v1/registrations", {
                        "Authorization": "Bearer " + rest_token, "Content-Type": "application/n-quads",
                        "Registration-Version": "1", "Ontology-Composition": composition,
                        "Idempotency-Key": "shutdown"}, packet)
                    foreign = packet.replace(b"urn:fixture:native:asset", b"urn:fixture:foreign:asset")
                    denied_socket, denied_tail = partial(tls, rest, "/api/v1/registrations", {
                        "Authorization": "Bearer " + rest_token, "Content-Type": "application/n-quads",
                        "Registration-Version": "1", "Ontology-Composition": composition,
                        "Idempotency-Key": "foreign"}, foreign)
                    mcp_socket, mcp_tail = partial(tls, mcp, "/catalog/mcp", {
                        "Authorization": "Bearer " + mcp_token, "Content-Type": "application/json",
                        "Accept": "application/json", "Mcp-Method": "tools/call", "Mcp-Name": "semantic_search",
                        "MCP-Protocol-Version": api.VERSION}, mcp_body)
                    accepted(process, rest_handlers=2)
                    process.stdin.close()  # McpFoundationCheck calls System.exit; the real JVM hook runs.
                    for _ in range(50):
                        try:
                            rejected_mcp = api.request(tls, resource)[0]
                            rejected_rest = api.request(tls, probe_url, "POST", probe_headers, "")[0]
                            if rejected_mcp == 503 and rejected_rest in (404, 503):
                                break
                        except OSError:
                            pass
                        time.sleep(0.1)
                    else:
                        raise AssertionError("Both admissions did not close")
                    assert process.poll() is None, "Hook exited with accepted work still active"
                    mcp_status, mcp_result = response(mcp_socket, mcp_tail)
                    assert mcp_status == 200, mcp_status
                    assert not mcp_result["result"]["isError"], mcp_result
                    assert process.poll() is None, "Store closed before REST continuation"
                    denied_status, denied_body = response(denied_socket, denied_tail)
                    assert denied_status == 403 and denied_body["code"] in ("UNKNOWN_OWNERSHIP", "RESOURCE_DENIED")
                    rest_status, receipt = response(rest_socket, rest_tail)
                    assert rest_status == 202, (rest_status, receipt)
                    assert process.wait(timeout=45) == 0
                    subprocess.run([*api.COMMAND, directory, "reopen", issuer, "shutdown",
                                    receipt["registrationId"]], env=api.PROCESS_ENV, check=True,
                                   timeout=90, capture_output=True)
                    print("Packaged JVM shutdown drained REST and MCP and reopened the receipt", flush=True)
                finally:
                    if process.poll() is None:
                        process.kill()
                        process.wait()
            with (directory / "runtime.log").open("wb") as log, subprocess.Popen(
                    [*api.COMMAND, directory, str(rest), "https", "double-exit"], env=env,
                    stdin=subprocess.PIPE, stdout=subprocess.PIPE, stderr=log) as process:
                try:
                    ready = queue.Queue()
                    threading.Thread(target=lambda: ready.put(process.stdout.readline()), daemon=True).start()
                    assert ready.get(timeout=90).strip() == b"READY"
                    process.stdin.close()
                    assert process.wait(timeout=45) == 0
                    api.closed(rest)
                    api.closed(mcp)
                    subprocess.run([*api.COMMAND, directory, "reopen", issuer, "shutdown",
                                    receipt["registrationId"]], env=api.PROCESS_ENV, check=True,
                                   timeout=90, capture_output=True)
                    print("Packaged concurrent JVM shutdown requests released one installation", flush=True)
                finally:
                    if process.poll() is None:
                        process.kill()
                        process.wait()
            native_source = api.ROOT / "tests/packaging/org/karabakom/mcp/ShutdownNativeCheck.java"
            classes = directory / "classes"
            classes.mkdir()
            subprocess.run([api.JAVA.with_name("javac"), "-cp", api.CP, "-d", classes, native_source],
                           env=api.PROCESS_ENV, check=True, timeout=30, capture_output=True)
            native_cp = os.pathsep.join((str(classes), api.CP))
            for mode, marker, expected in (("attach", "attach-failure-check", b"ATTACH_FAILURE_CLEANUP_VERIFIED"),
                                           ("release", "startup-failure-check", b"STARTUP_FAILURE_READY")):
                startup = directory / ("startup-" + mode)
                startup.mkdir()
                (startup / "karabakom.yaml").write_text(base)
                shutil.copyfile(directory / "public-keys.json", startup / "public-keys.json")
                subprocess.run([*api.COMMAND, startup], env=api.PROCESS_ENV, check=True,
                               capture_output=True, timeout=90)
                (startup / marker).write_text("check")
                if mode == "release":
                    (startup / "inject-release-failure").write_text("inject")
                with socket.socket() as occupied:
                    if mode == "release":
                        occupied.bind(("127.0.0.1", rest))
                        occupied.listen()
                    with (startup / "startup.log").open("wb") as log, subprocess.Popen(
                            [api.JAVA, "-cp", native_cp, "org.karabakom.mcp.ShutdownNativeCheck",
                             startup, str(rest), "https"], env=env, stdin=subprocess.PIPE,
                            stdout=subprocess.PIPE, stderr=log) as survivor:
                        try:
                            ready = queue.Queue()
                            threading.Thread(target=lambda: ready.put(survivor.stdout.readline()), daemon=True).start()
                            observed = ready.get(timeout=90).strip()
                            assert observed == expected, ((startup / "startup.log").read_text(errors="replace"), observed)
                            assert survivor.poll() is None
                            api.closed(mcp)
                            if mode == "release":
                                assert (startup / "startup-observed").read_text() == "primary-and-secondary"
                                held = subprocess.run([*api.COMMAND, startup, "open"], env=api.PROCESS_ENV,
                                                      capture_output=True, timeout=30)
                                assert held.returncode != 0, "Failed native release discarded ownership"
                            if mode == "attach":
                                survivor.stdin.close()
                                assert survivor.wait(timeout=30) == 0
                            # Injected terminal release deliberately retains native ownership;
                            # containment kills this disposable process after the live assertions.
                        finally:
                            if survivor.poll() is None:
                                survivor.kill()
                                survivor.wait()
                if mode == "attach":
                    subprocess.run([*api.COMMAND, startup, "open"], env=api.PROCESS_ENV,
                                   check=True, capture_output=True, timeout=90)
            print("Surviving startup processes verified attach and suppressed release failures", flush=True)
            explicit = directory / "explicit-close"
            explicit.mkdir()
            (explicit / "karabakom.yaml").write_text(base)
            shutil.copyfile(directory / "public-keys.json", explicit / "public-keys.json")
            subprocess.run([*api.COMMAND, explicit], env=api.PROCESS_ENV, check=True,
                           capture_output=True, timeout=90)
            (explicit / "explicit-close-check").write_text("check")
            with (explicit / "explicit.log").open("wb") as log, subprocess.Popen(
                    [api.JAVA, "-cp", native_cp, "org.karabakom.mcp.ShutdownNativeCheck",
                     explicit, str(rest), "https"], env=env, stdin=subprocess.PIPE,
                    stdout=subprocess.PIPE, stderr=log) as survivor:
                try:
                    ready = queue.Queue()
                    threading.Thread(target=lambda: ready.put(survivor.stdout.readline()), daemon=True).start()
                    observed = ready.get(timeout=90).strip()
                    assert observed == b"EXPLICIT_CLOSE_FAILURE_VERIFIED", (
                        (explicit / "explicit.log").read_text(errors="replace"), observed)
                    assert survivor.poll() is None
                    held = subprocess.run([*api.COMMAND, explicit, "open"], env=api.PROCESS_ENV,
                                          capture_output=True, timeout=30)
                    assert held.returncode != 0
                finally:
                    if survivor.poll() is None:
                        survivor.kill()
                        survivor.wait()
            print("Surviving explicit service close propagated terminal release failure", flush=True)
            modes = () if "--terminal-only" in sys.argv else ("read", "write") if "--quick" in sys.argv else (
                "read", "write", "deadline")
            for mode in modes:
                for name in ("native-entered", "native-release", "native-interrupted", "release-observed-before-exit"):
                    (directory / name).unlink(missing_ok=True)
                command = [api.JAVA, "-cp", native_cp, "org.karabakom.mcp.ShutdownNativeCheck",
                           directory, str(rest), "https"]
                with (directory / "native.log").open("wb") as log, subprocess.Popen(
                        command, env=env, stdin=subprocess.PIPE, stdout=subprocess.PIPE, stderr=log) as process:
                    try:
                        ready = queue.Queue()
                        threading.Thread(target=lambda: ready.put(process.stdout.readline()), daemon=True).start()
                        if ready.get(timeout=90).strip() != b"READY":
                            log.flush()
                            lines = (directory / "native.log").read_text(errors="replace").splitlines()
                            errors = [line for line in lines if "Exception" in line or "Error" in line]
                            raise AssertionError("Native fixture startup failed: " + " | ".join(errors[-4:]))
                        route = f"https://127.0.0.1:{rest}/api/v1/runtime/native-{'read' if mode == 'deadline' else mode}"
                        with ThreadPoolExecutor(max_workers=1) as callers:
                            accepted_call = callers.submit(native_request, tls, route, rest_token)
                            for _ in range(100):
                                if (directory / "native-entered").exists():
                                    break
                                time.sleep(0.1)
                            else:
                                raise AssertionError("Protected native fixture did not enter")
                            process.stdin.close()
                            for _ in range(50):
                                try:
                                    if api.request(tls, resource)[0] == 503:
                                        break
                                except OSError:
                                    break
                                time.sleep(0.1)
                            else:
                                raise AssertionError("MCP admission stayed open during protected native work")
                            assert process.poll() is None
                            if mode == "deadline":
                                time.sleep(123)
                                assert process.poll() is None, "Hook exited after its operational deadline"
                                assert not (directory / "native-interrupted").exists()
                                assert "Application shutdown exceeded 120 seconds" in (
                                    directory / "native.log").read_text(errors="replace")
                                held = subprocess.run([*api.COMMAND, directory, "reopen", issuer, "shutdown",
                                                       receipt["registrationId"]], env=api.PROCESS_ENV,
                                                      timeout=30, capture_output=True)
                                assert held.returncode != 0, "Dataset ownership released before native drain"
                            (directory / "native-release").write_text("release")
                            if mode == "deadline":
                                try:
                                    assert accepted_call.result(timeout=30) == 503
                                except (TimeoutError, OSError):
                                    pass  # The HTTP caller may expire before the protected worker.
                            else:
                                assert accepted_call.result(timeout=30) == 200
                        assert process.wait(timeout=45) == 0
                        assert not (directory / "native-interrupted").exists()
                        assert (directory / "release-observed-before-exit").exists()
                        subprocess.run([*api.COMMAND, directory, "reopen", issuer, "shutdown",
                                        receipt["registrationId"]], env=api.PROCESS_ENV, check=True,
                                       timeout=90, capture_output=True)
                        print(f"Packaged JVM shutdown drained protected native {mode}", flush=True)
                    finally:
                        (directory / "native-release").write_text("release")
                        if process.poll() is None:
                            process.kill()
                            process.wait()
            if "--terminal-only" not in sys.argv:
                for name in ("native-release", "native-interrupted", "native-queued", "queue-observer-failed",
                             "release-observed-before-exit"):
                    (directory / name).unlink(missing_ok=True)
                (directory / "queue-mode").write_text("queue")
                command = [api.JAVA, "-cp", native_cp, "org.karabakom.mcp.ShutdownNativeCheck",
                           directory, str(rest), "https"]
                with (directory / "native.log").open("wb") as log, subprocess.Popen(
                        command, env=env, stdin=subprocess.PIPE, stdout=subprocess.PIPE, stderr=log) as process:
                    try:
                        ready = queue.Queue()
                        threading.Thread(target=lambda: ready.put(process.stdout.readline()), daemon=True).start()
                        assert ready.get(timeout=90).strip() == b"READY"
                        for _ in range(100):
                            if (directory / "native-queued").exists() and len(list(directory.glob("queue-entered-*"))) == 4:
                                break
                            time.sleep(0.1)
                        else:
                            raise AssertionError("Four active native reads and one queued operation not observed")
                        process.stdin.close()
                        assert process.poll() is None
                        assert not (directory / "native-interrupted").exists()
                        (directory / "native-release").write_text("release")
                        assert process.wait(timeout=45) == 0
                        assert not (directory / "native-interrupted").exists()
                        assert (directory / "release-observed-before-exit").exists()
                        assert not (directory / "queue-observer-failed").exists()
                        subprocess.run([*api.COMMAND, directory, "reopen", issuer, "shutdown",
                                        receipt["registrationId"]], env=api.PROCESS_ENV, check=True,
                                       timeout=90, capture_output=True)
                        print("Packaged JVM shutdown drained admitted queued native work", flush=True)
                    finally:
                        (directory / "native-release").write_text("release")
                        if process.poll() is None:
                            process.kill()
                            process.wait()
                (directory / "queue-mode").unlink()
            (directory / "native-interrupted").unlink(missing_ok=True)
            (directory / "inject-release-failure").write_text("inject")
            command = [api.JAVA, "-cp", native_cp, "org.karabakom.mcp.ShutdownNativeCheck",
                       directory, str(rest), "https"]
            with (directory / "native.log").open("wb") as log, subprocess.Popen(
                    command, env=env, stdin=subprocess.PIPE, stdout=subprocess.PIPE, stderr=log) as process:
                try:
                    ready = queue.Queue()
                    threading.Thread(target=lambda: ready.put(process.stdout.readline()), daemon=True).start()
                    assert ready.get(timeout=90).strip() == b"READY"
                    process.stdin.close()
                    assert process.wait(timeout=45) == 0  # SD05 permits zero after JVM shutdown begins.
                    diagnostic = (directory / "native.log").read_text(errors="replace")
                    assert any("Store close failed" in line and "java.io.IOException" in line
                               for line in diagnostic.splitlines())
                    assert "INJECTED_RELEASE_FAILURE" not in diagnostic
                    assert not (directory / "native-interrupted").exists()
                    print("Packaged JVM shutdown reported injected terminal native release failure", flush=True)
                finally:
                    if process.poll() is None:
                        process.kill()
                        process.wait()


if __name__ == "__main__":
    run()
