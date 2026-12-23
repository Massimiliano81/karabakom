# SPDX-License-Identifier: Apache-2.0
"""From repository root after AiProvidersTest. Explicit opt-in only."""
import hashlib
import json
import os
from pathlib import Path
import subprocess
import sys
import tempfile
import xml.etree.ElementTree as ET

here = Path(__file__).resolve().parent
server = Path('libraries/karabakom-server')
props = {p.get('name'): p.get('value') for p in ET.parse(next(
    (server/'target/surefire-reports').glob('*AiProvidersTest.xml'))).iter('property')}
jdk = Path(props['java.home'])/'bin'
cp = props['java.class.path']
data = Path('tests/d34k2b/benchmark.json').read_bytes()
if hashlib.sha256(data).hexdigest() != '943d7f66f8f61de8db0434abd3d4268a857a5c460010421c7fc071f5727581c6':
    raise ValueError('unreviewed data')
fixture = json.loads(data)
# Reuse the typed graph construction and the administrator workflow without editing either suite.
source = Path('tests/d34i/English.java').read_text()
probe = Path('tests/d34k/probe.py').read_text()
typed = True
exec(probe[probe.index('    source = source.replace'):probe.index('    with tempfile')].replace(
    '    source = source.replace','source = source.replace',1).replace('    if typed:', 'if typed:'))
tls = next((server/'src/test').rglob('AiTlsTest.java')).read_text()
setup = tls[tls.index('        var prior ='):tls.index('        return new Configured')]
setup = setup.replace('"test"', '"qwen4"').replace(
    'defaults.addProperty("seconds",10);','defaults.addProperty("concurrency",1);')
setup = 'private static void configure(AiProviders providers, String base, Runnable admin) {\n        String pin = null;\n'+setup+'    }'
with tempfile.TemporaryDirectory() as work:
    root = Path(work)
    (root/'English.java').write_text('package org.karabakom.registry;\n'+source)
    (root/'Luna.java').write_text((here/'Luna.java').read_text().replace('// CONFIGURE',setup))
    (root/'reference.tsv').write_bytes(Path('tests/d34k2b/new.tsv').read_bytes())
    def table(name, header, rows):
        (root/name).write_text(header.replace(' ','\t')+'\n'+''.join('\t'.join(row)+'\n' for row in rows),encoding='utf8')
    table('catalog.tsv','id role label type description domain',
          ([c['id'],'CAPABILITY' if c['kind']=='capability' else 'PARAMETER',c['label'],c['type'],
            c['description'],c['domain']] for c in fixture['catalog']))
    table('cases.tsv','dataset reg role name type description domain',
          ([s['protocol'],s['id'],role,a['name'],a['type'],a['description'],s['domain']]
           for s in fixture['scenarios'] for role,a in zip(('CAPABILITY','PARAMETER','OUTPUT'),s['associations'],strict=True)))
    # Compile a detached codec with K.1.B structured decoding and H.1 null-only
    # placeholders. All other envelope, transport and registry checks stay intact.
    codec = next((server/'src/main').rglob('AiCodec.java')).read_text()
    codec = codec.replace('g.cap(),request.maxTokens()', '''g.cap(),request.maxTokens(),
                "temperature",0,"chat_template_kwargs",Map.of("enable_thinking",false),
                "response_format",Map.of("type","json_schema","json_schema",Map.of(
                    "name","review","strict",true,"schema",Map.of("type","array","items",Map.of(
                    "type","object","additionalProperties",false,
                    "required",List.of("target","candidate","outcome","explanation"),
                    "properties",Map.of("target",Map.of("type","string"),"candidate",Map.of("type","string"),
                    "outcome",Map.of("type","string"),"explanation",Map.of("type","string"))))))''')
    for obj, keys in [('response','metrics prompt_logprobs prompt_token_ids prompt_text kv_transfer_params ec_transfer_params service_tier'),
                      ('choice','routed_experts weight_versions stop_reason token_ids'),
                      ('message','refusal annotations reasoning_content thinking function_call tool_calls audio reasoning images')]:
        marker = 'fields('+obj+','
        codec = codec.replace(marker,'discardNulls('+obj+', '+', '.join(map(json.dumps,keys.split()))+');\n            '+marker,1)
    (root/'AiCodec.java').write_text(codec)
    test = next((server/'src/test').rglob('AiTransportTest.java')).read_text()
    (root/'AiTransportTest.java').write_text(test[:test.rindex('}')] + r'''
    static void main() throws Exception {
        var tests = new AiTransportTest();
        tests.semanticEnvelopeRequiresCompleteSingleAnswerAndExactUsage();
        tests.chatAllowsOnlyNullTelemetryAndRejectsTruncation();
        String valid = """
                {"model":"fixture","usage":{"prompt_tokens":42,"completion_tokens":12},"metrics":null,
                 "choices":[{"finish_reason":"stop","weight_versions":null,
                 "message":{"role":"assistant","content":"[]","reasoning":null}}]}
                """;
        assertEquals("[]",AiCodec.semanticReply(grant("custom"),valid.getBytes(StandardCharsets.UTF_8),512).json());
        for (String key : List.of("reasoning","metrics","weight_versions")) {
            var bad = valid.replace(key+"\""+":null",key+"\""+":1");
            assertThrows(IOException.class,()->AiCodec.semanticReply(grant("custom"),bad.getBytes(StandardCharsets.UTF_8),512));
        }
    }
}
''')
    subprocess.run([jdk/'javac','-cp',cp,'-d',work,*root.glob('*.java'),here/'Trial.java',here/'Controls.java'],check=True)
    subprocess.run([jdk/'java','-cp',work+os.pathsep+cp,'org.karabakom.registration.AiTransportTest'],cwd=root,check=True)
    offline = root/'offline'
    offline.mkdir()
    subprocess.run([jdk/'java','-cp',work+os.pathsep+cp,'org.karabakom.registry.Controls'],cwd=offline,check=True)
    (here/'controls.tsv').write_bytes((offline/'controls.tsv').read_bytes())
    if sys.argv[1:] == ['--live']:
        subprocess.run([jdk/'java','-Dorg.slf4j.simpleLogger.defaultLogLevel=warn','-cp',work+os.pathsep+cp,
                        'org.karabakom.registration.Luna'],cwd=root,check=True)
        (here/'runs.tsv').write_bytes((root/'runs.tsv').read_bytes())
