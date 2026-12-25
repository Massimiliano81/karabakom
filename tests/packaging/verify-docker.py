# SPDX-License-Identifier: Apache-2.0
"""Check two local images from the same checkout with disposable Compose projects."""
import hashlib
import http.client
import json
import os
from pathlib import Path
import secrets
import shutil
import ssl
import subprocess
import sys
import tempfile
import time

ROOT = Path(__file__).resolve().parents[2]
HOME = '/var/lib/karabakom'
APP = '/opt/karabakom'
JAVA = ['java', '-cp', APP + '/lib/*']


def certificate(root):
    tls = root / 'tls'
    tls.mkdir()
    password = tls / 'password'
    password.write_text(secrets.token_hex(24))
    keys = ['-alias', 'server', '-keystore', tls / 'server.p12', '-storepass:file', password]
    cert = root / 'cert.pem'
    subprocess.run(['keytool', '-genkeypair', '-keyalg', 'RSA', '-keysize', '2048',
                    '-storetype', 'PKCS12', '-dname', 'CN=localhost', '-ext', 'SAN=dns:localhost',
                    '-validity', '2', *keys], check=True, timeout=30)
    subprocess.run(['keytool', '-exportcert', '-rfc', '-file', cert, *keys], check=True, timeout=30)
    # Private 0700 parent. Only the child directory is mounted read-only for UID 10001.
    tls.chmod(0o755)
    for path in tls.iterdir():
        path.chmod(0o444)
    return ssl.create_default_context(cafile=str(cert))


def inventory(payload):
    files = sorted((payload / 'lib').glob('karabakom-ontology-*.jar'))
    assert len(files) == 15, 'Expected 15 ontology modules'
    return {p.name: hashlib.sha256(p.read_bytes()).hexdigest() for p in files}


def exercise(ctx, studio, start, take):
    secret = previous = None
    for attempt in range(2):
        port = start()

        def request(path, expected, headers=None, body=None):
            conn = http.client.HTTPSConnection('localhost', port, context=ctx, timeout=8)
            try:
                conn.request('POST' if body else 'GET', path, body,
                             {'Host': 'localhost:8443', **(headers or {})})
                response = conn.getresponse()
                data = response.read()
                assert response.status == expected, (path, response.status, expected)
                return data, response.headers
            finally:
                conn.close()

        deadline = time.monotonic() + 100
        while True:
            try:
                request('/health/live', 200)
                break
            except (ConnectionError, http.client.RemoteDisconnected, TimeoutError):
                if time.monotonic() >= deadline:
                    raise
                time.sleep(.5)
        request('/health/ready', 503)
        request('/api/v1/discovery/search', 404)
        for name in ('', 'main.dart.js', 'auth.html', 'auth.js', 'flutter_bootstrap.js'):
            content, _ = request('/studio/' + name, 200 if studio else 404)
            if studio:
                assert content
        status = '/api/v1/admin/status'
        if previous:
            request(status, 401, previous)
        else:
            secret = take()
            assert secret
        headers = {'Content-Type': 'text/plain'}
        if studio:
            headers['Origin'] = 'https://localhost:8443'
        data, reply = request('/api/v1/admin/login', 204 if studio else 200, headers, secret)
        if studio:
            previous = {'Cookie': reply['Set-Cookie'].split(';')[0], 'Origin': headers['Origin']}
        else:
            previous = {'Authorization': 'Bearer ' + json.loads(data)['session']}
        state = json.loads(request(status, 200, previous)[0])
        assert state['authenticated'] and state['bootstrap']
        assert state['navigationPermissions'] == ['installation']
        print('Studio' if studio else 'Server', 'recreated' if attempt else 'initial', 'HTTPS checks passed', flush=True)


def verify(root, studio):
    project = 'kbcheck' + secrets.token_hex(10)
    image = 'karabakom:' + project
    opts = ['--with-studio'] if studio else []
    subprocess.run(['sh', 'infrastructure/docker/build.sh', *opts, image], cwd=ROOT, check=True)
    ctx = certificate(root)
    env = {k: v for k, v in os.environ.items() if not k.startswith(('KARABAKOM_', 'COMPOSE_'))}
    env.update(COMPOSE_DISABLE_ENV_FILE='1', KARABAKOM_IMAGE=image,
               KARABAKOM_INSTALLATION_TYPE='volume', KARABAKOM_INSTALLATION_DIR='karabakom-installation',
               KARABAKOM_TLS_DIR=str(root / 'tls'), KARABAKOM_REST_PORT='0', KARABAKOM_MCP_HOST_PORT='0',
               KARABAKOM_STUDIO_ASSETS=APP + '/studio' if studio else '')

    def compose(*args, expected=True):
        result = subprocess.run(['docker', 'compose', '-p', project, '-f', 'docker-compose.yml', *args],
                                cwd=ROOT, env=env, stdout=subprocess.PIPE, timeout=180)
        if (result.returncode == 0) != expected:
            raise RuntimeError(f'Unexpected compose {args[0]} result for {project}')
        return result.stdout.strip()

    containers = []

    def start():
        compose('up', '-d', '--no-deps', '--pull', 'never', '--force-recreate', 'karabakom')
        container = compose('ps', '-q', 'karabakom').decode()
        assert container and container not in containers, 'Server container was not recreated'
        containers.append(container)
        return int(compose('port', 'karabakom', '8443').rsplit(b':', 1)[1])

    def take():
        command = ['exec', '-T', 'karabakom', *JAVA, 'org.karabakom.setup.Setup',
                   'take-admin-secret', '--config-dir', HOME]
        secret = compose(*command)
        compose(*command, expected=False)
        return secret

    print('Disposable project', project, 'local image', image, flush=True)
    compose('config', '--quiet')
    try:
        init = ['run', '--rm', '--no-deps', '--pull', 'never', '-T', '--entrypoint', 'java']
        args = ['karabakom', *JAVA[1:], 'org.karabakom.registration.FirstStart', HOME, 'native']
        if not studio:
            compose(*init, '-e', 'KARABAKOM_STUDIO_ASSETS=' + APP + '/studio', *args, expected=False)
        compose(*init, *args)
        exercise(ctx, studio, start, take)
        compose('exec', '-T', 'karabakom', 'test', '-s', '/var/log/karabakom/application.log')
        container = containers[-1]
        subprocess.run(['docker', 'inspect', '--format', '{{.Image}}', container], check=True)
        extracted = root / 'extracted'
        extracted.mkdir()
        subprocess.run(['docker', 'cp', container + ':' + APP + '/.', extracted], check=True, timeout=120)
        assert (extracted / 'entrypoint.sh').read_bytes() == (ROOT / 'infrastructure/docker/entrypoint.sh').read_bytes()
        subprocess.run([sys.executable, 'tests/packaging/licenses.py', '--payload', extracted,
                        *(['--studio'] if studio else [])], cwd=ROOT, check=True)
        return inventory(extracted)
    finally:
        compose('down', '--volumes', '--timeout', '60')


if __name__ == '__main__':
    if not __debug__:
        raise RuntimeError('Assertions required')
    missing = [tool for tool in ('docker', 'mvn', 'flutter', 'keytool') if not shutil.which(tool)]
    if missing:
        sys.exit('Missing tools: ' + ', '.join(missing))
    # Keep JAR entry timestamps constant across the two clean Maven 3.9 builds.
    stamp = str(int(time.time()))
    os.environ['MAVEN_ARGS'] = os.environ.get('MAVEN_ARGS', '') + ' -Dproject.build.outputTimestamp=' + stamp
    print('Maven output timestamp', stamp, flush=True)
    subprocess.run(['docker', 'version'], check=True, timeout=30)
    subprocess.run(['docker', 'compose', 'version'], check=True, timeout=30)
    modules = []
    for enabled in (False, True):
        with tempfile.TemporaryDirectory(prefix='karabakom-docker-') as tmp:
            modules.append(verify(Path(tmp), enabled))
    assert modules[0] == modules[1], 'Ontology JAR names or bytes differ between images'
    print('Both Docker variants passed with identical ontology JARs', json.dumps(modules[0], sort_keys=True))
