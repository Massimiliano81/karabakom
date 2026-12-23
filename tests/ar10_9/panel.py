# SPDX-License-Identifier: Apache-2.0
"""Isolated K.9 panel. Default mode sends nothing. No codec or matcher rewrites."""
import argparse
import csv
from decimal import Decimal
import json
import os
from pathlib import Path
import subprocess
import tempfile

from offline import ROOT, TESTS, prepare, replay, runtime


def once(source, old, new):
    if source.count(old) != 1:
        raise ValueError('fixture drift at ' + old)
    return source.replace(old, new)


def compile_trial(folder):
    java, cp = runtime()
    tls = (ROOT / 'libraries/karabakom-server/src/test/java/org/karabakom/registration/AiTlsTest.java').read_text(encoding='utf8')
    setup = tls[tls.index('        var prior ='):tls.index('        return new Configured')]
    setup = once(setup, '"test"', '"qwen4"')
    setup = once(setup, 'defaults.addProperty("seconds",10);', 'defaults.addProperty("concurrency",1);')
    setup = 'private static void configure(AiProviders providers, String base, Runnable admin) {\n        String pin = null;\n' + setup + '    }'
    luna = (TESTS / 'ar10_9/Luna.java').read_text(encoding='utf8')
    (folder / 'Luna.java').write_text(once(luna, '// CONFIGURE', setup), encoding='utf8')
    trial = (TESTS / 'd34k5/Trial.java').read_text(encoding='utf8')
    trial = once(trial, 'proof.selected().iri().substring(English.NS.length());',
                 'proof.selected().iri().substring(English.NS.length()) + ":" + proof.confidence();')
    (folder / 'Trial.java').write_text(trial, encoding='utf8')
    subprocess.run([java / 'javac', '-cp', str(folder) + os.pathsep + cp, '-d', folder,
                    'Trial.java', 'Luna.java', TESTS / 'ar10_9/Rehearse.java'], cwd=folder, check=True)
    return [java / 'java', '-cp', str(folder) + os.pathsep + cp]


def measure(cases, results, held, threshold):
    considered = selected = wrong = complete = correct = 0
    for case, row in zip(cases, results, strict=True):
        if case['holdout'] != held:
            continue
        considered += 1
        ready, exact = True, not case['control']
        for field, column in zip(case['associations'], ('cap', 'arg', 'result'), strict=True):
            tag, _, value = row[column].partition(':')
            code, _, raw = value.partition(':')
            hit = code == field['expected'] and not field['contradiction']
            if tag == 'MATCH' and raw and raw != 'null' and Decimal(raw) >= threshold:
                selected += 1
                wrong += not hit
            elif tag != 'CORE':
                ready = False
            exact = exact and hit
        complete += ready
        correct += ready and exact
    return dict(holdout=held, raw_threshold=str(threshold), cases=considered, above=selected,
                incorrect_above=wrong, fully_selected=complete, correct_complete=correct)


def run(folder, live):
    cases = prepare(folder)
    replay(folder)
    lines = (folder / 'decisions.tsv').read_text(encoding='utf8').splitlines()
    (folder / 'reference.tsv').write_text('\n'.join(lines[:379]) + '\n', encoding='utf8')
    command = compile_trial(folder)
    main = 'org.karabakom.registration.Luna' if live else 'org.karabakom.registry.Rehearse'
    subprocess.run(command + [main], cwd=folder, check=True, timeout=5400)
    with (folder / 'runs.tsv').open(encoding='utf8') as stream:
        rows = list(csv.DictReader(stream, delimiter='\t'))
    expected = [(str(p), c['id']) for p in range(3) for i, c in enumerate(cases) if p == 0 or i % 42 < 3]
    if [(r['pass'], r['reg']) for r in rows] != expected:
        raise ValueError('incomplete panel')
    if any(r['status'] not in ('OK', 'SKIP') for r in rows) or not any(r['status'] == 'OK' for r in rows):
        raise ValueError('inference failed or absent, no qualification')
    summary = [measure(cases, rows[:126], held, Decimal(t))
               for held in (False, True) for t in ('0.95', '0.97', '0.99', '1')]
    if not live:
        print('OFFLINE rehearsal passed, 144 rows, synthetic scores discarded')
        return
    with Path('luna-panel.json').open('x', encoding='utf8') as out:
        json.dump(dict(template='contextual-3', model='RadixArk/Qwen4-35B-A3B-NVFP4',
                       calibrated=False, comparisons=summary, observations=rows), out, indent=2)
    print('Saved luna-panel.json. Raw confidence only. No approval or calibration.')


if __name__ == '__main__':
    parser = argparse.ArgumentParser(allow_abbrev=False)
    parser.add_argument('--live', action='store_true')
    args = parser.parse_args()
    if args.live and (os.environ.get('CI') or Path('luna-panel.json').exists()):
        parser.error('Use a private workstation and a fresh output directory')
    with tempfile.TemporaryDirectory() as work:
        run(Path(work), args.live)
