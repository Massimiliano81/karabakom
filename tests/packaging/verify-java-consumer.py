# SPDX-License-Identifier: Apache-2.0
"""Compile a consumer with only the packaged SDK and Gson on its classpath."""
import json
import os
from pathlib import Path
import subprocess
from consumer_scenarios import fixture, check


class Failure(Exception):
    def __init__(self, code):
        super().__init__(code)
        self.code = code


def verify(api):
    target = fixture.ROOT / 'libraries/karabakom-consumer-sdk/target'
    jar, = target.glob('karabakom-consumer-sdk-*.jar')
    gson, = (fixture.TARGET / 'lib').glob('gson-*.jar')
    cp = os.pathsep.join(map(str, [api.work, jar, gson]))
    trust = api.work / 'trust.p12'
    subprocess.run([fixture.KEYTOOL, '-importcert', '-noprompt', '-alias', 'fixture',
                    '-file', api.work / 'cert.pem', '-keystore', trust, '-storepass', 'changeit'],
                   env=fixture.PROCESS_ENV, check=True, timeout=30, capture_output=True)
    subprocess.run([fixture.JAVA.with_name('javac'), '-proc:none', '-cp', cp, '-d', api.work,
                    Path(__file__).with_name('JavaConsumerProbe.java')], env=fixture.PROCESS_ENV,
                   check=True, timeout=45)

    class Client:
        rest = False

        def __init__(self, url, token, *, ca_file):
            assert Path(ca_file) == api.work / 'cert.pem'
            self.url = url
            self.token = token

        def call(self, operation, request):
            body = dict(operation=operation, request=request, url=self.url, token=self.token, rest=self.rest)
            process = subprocess.run([fixture.JAVA, '-cp', cp, '-Djavax.net.ssl.trustStore=' + str(trust),
                                      '-Djavax.net.ssl.trustStorePassword=changeit', 'JavaConsumerProbe'],
                                     env=fixture.PROCESS_ENV, check=True, capture_output=True,
                                     input=json.dumps(body).encode(), timeout=30)
            result = json.loads(process.stdout)
            if 'error' in result:
                raise Failure(result['error'])
            return result

        def search(self, request):
            return self.call('search', request)

        def describe(self, request):
            return self.call('describe', request)

        def concepts(self, request):
            return self.call('concepts', request)

    class RestClient(Client):
        rest = True

    check(api, Client, RestClient, Failure)


if __name__ == '__main__':
    if not __debug__:
        raise RuntimeError('Assertions required')
    fixture.run('native', verification=verify)
