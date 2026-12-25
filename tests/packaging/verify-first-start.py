# SPDX-License-Identifier: Apache-2.0
"""Run against a staged distribution, using disposable state and a private TLS context."""
import http.client
import json
import os
from pathlib import Path
import secrets
import socket
import ssl
import subprocess
import sys
import tempfile
import time


def verify(root, payload):
    java = ['java', '-cp', str(payload.resolve() / 'lib/*')]
    init = java + ['org.karabakom.registration.FirstStart']
    env = {k: os.environ[k] for k in ('PATH', 'HOME', 'SystemRoot', 'JAVA_HOME') if k in os.environ}
    password, store, cert = (root / f for f in ('password', 'server.p12', 'cert.pem'))
    env.update(KARABAKOM_TLS_KEYSTORE=str(store), KARABAKOM_TLS_PASSWORD_FILE=str(password),
               KARABAKOM_TLS_BIND='127.0.0.1')

    def run(args, success=True):
        result = subprocess.run(args, env=env, capture_output=True, timeout=120)
        if (result.returncode == 0) != success:
            raise RuntimeError('Unexpected command result')
        return result.stdout

    home = root / 'native'
    home.mkdir(mode=0o700)
    run(init + [home, 'native'], False)
    assert not list(home.iterdir())
    password.write_text(secrets.token_hex(24))
    keys = ['-alias', 'server', '-keystore', store, '-storepass:file', password]
    run(['keytool', '-genkeypair', '-keyalg', 'RSA', '-keysize', '2048', '-storetype', 'PKCS12',
         '-dname', 'CN=localhost', '-ext', 'SAN=dns:localhost', '-validity', '2'] + keys)
    run(['keytool', '-exportcert', '-rfc', '-file', cert] + keys)
    for profile in ('banking', 'insurance', 'manufacturing', 'native'):
        directory = root / profile
        if directory == home:
            studio = root / 'studio'
            env['KARABAKOM_STUDIO_ASSETS'] = str(studio)
            run(init + [directory, profile], False)
            assert not list(home.iterdir())
            studio.mkdir()
            for asset in ('index.html', 'main.dart.js', 'auth.html', 'auth.js'):
                (studio / asset).write_text('fixture')
        else:
            directory.mkdir(mode=0o700)
        output = run(init + [directory, profile])
        assert ('web-origin:' in (directory / 'karabakom.yaml').read_text()) == (directory == home)
        before = {p: p.read_bytes() for p in directory.rglob('*') if p.is_file()}
        run(init + [directory, profile], False)
        assert before == {p: p.read_bytes() for p in directory.rglob('*') if p.is_file()}
        print(profile, 'initialized and protected', flush=True)

    with socket.socket() as sock:
        sock.bind(('127.0.0.1', 0))
        port = sock.getsockname()[1]
    ctx = ssl.create_default_context(cafile=str(cert))

    def request(path, body=None):
        conn = http.client.HTTPSConnection('localhost', port, context=ctx, timeout=4)
        try:
            headers = {'Host': 'localhost:8443'}
            if body:
                headers.update({'Origin': 'https://localhost:8443', 'Content-Type': 'text/plain'})
            conn.request('POST' if body else 'GET', path, body, headers)
            response = conn.getresponse()
            return response.status, response.read()
        finally:
            conn.close()

    with tempfile.TemporaryFile() as logs:
        server = subprocess.Popen(java + ['org.karabakom.mcp.McpApplication', home, str(port), 'https'],
                                  env=env, stdout=logs, stderr=logs)
        try:
            for _ in range(120):
                if server.poll() is not None:
                    raise RuntimeError('Server exited')
                try:
                    if request('/health/live')[0] == 200:
                        break
                except ConnectionRefusedError:
                    pass
                time.sleep(.25)
            else:
                raise TimeoutError('No live Server')
            assert request('/health/ready')[0] == 503
            assert json.loads(request('/api/v1/auth/configuration')[1])['bootstrap']
            assert request('/studio/')[0] == 200
            assert request('/api/v1/discovery/search')[0] == 404
            take = java + ['org.karabakom.setup.Setup', 'take-admin-secret', '--config-dir', home]
            secret = run(take).strip()
            assert secret and secret not in output
            run(take, False)
            status = request('/api/v1/admin/login', secret)[0]
            assert status == 204, status
        finally:
            server.terminate()
            server.wait(timeout=20)
        logs.seek(0)
        assert secret not in logs.read()
    print('HTTPS bootstrap and administrator login passed')


if __name__ == '__main__':
    if not __debug__:
        raise RuntimeError('Assertions required')
    with tempfile.TemporaryDirectory() as tmp:
        verify(Path(tmp), Path(sys.argv[1]))
