# SPDX-License-Identifier: Apache-2.0
"""Isolated K.9 panel. Default mode sends nothing. No codec or matcher rewrites."""
import argparse
import csv
from collections import Counter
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
    # Rejected carries only internal diagnostic constants. Never export provider text.
    trial = once(trial, 'fields[j] = proof.outcome().name();', '''
                                fields[j] = proof.outcome().name();
                                if (proof.outcome() == Outcome.INVALID
                                        || proof.outcome() == Outcome.MATCH && proof.confidence() == null) {
                                    status = "INVALID";
                                    String code = proof.outcome() == Outcome.INVALID
                                            ? proof.explanation() : "CONFIDENCE_UNAVAILABLE";
                                    fields[j] = "REJECT:" + code;
                                    rejection = rejection.equals("-") ? code : rejection + "," + code;
                                    continue;
                                }''')
    trial = once(trial, r'status\tcap', r'status\trejection\tcap')
    trial = once(trial, 'String status = "SKIP";', 'String status = "SKIP", rejection = "-";')
    trial = once(trial, 'for (var gap : gaps) fields', '''if (failure instanceof Rejected rejected) rejection = rejected.getMessage();
                            else for (var frame : failure.getStackTrace()) {
                                String owner = frame.getClassName();
                                if (owner.equals(SemanticClassification.class.getName())
                                        || owner.equals(SemanticCandidates.class.getName())) {
                                    rejection = owner.substring(owner.lastIndexOf('.')+1) + "."
                                            + frame.getMethodName() + ":" + frame.getLineNumber();
                                    break;
                                }
                            }
                            for (var gap : gaps) fields''')
    trial = once(trial, r'+status+"\t"+String.join', r'+status+"\t"+rejection+"\t"+String.join')
    trial = once(trial, 'row[1]+" "+status);', 'row[1]+" "+status+" "+rejection);')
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


def save_diagnostic(rows, expected):
    counts = Counter(r['status'] for r in rows)
    sites = Counter(r['rejection'] for r in rows if r['status'] not in ('OK', 'SKIP'))
    with Path('luna-diagnostic.json').open('x', encoding='utf8') as out:
        json.dump(dict(template="contextual-4", qualified=False, calibrated=False, expected=len(expected),
                       counts=counts, rejection_sites=sites, observations=rows), out, indent=2)
    print('Saved luna-diagnostic.json', dict(counts), dict(sites))


def run(folder, live):
    cases = prepare(folder)
    replay(folder)
    lines = (folder / 'decisions.tsv').read_text(encoding='utf8').splitlines()
    (folder / 'reference.tsv').write_text('\n'.join(lines[:379]) + '\n', encoding='utf8')
    command = compile_trial(folder)
    main = 'org.karabakom.registration.Luna' if live else 'org.karabakom.registry.Rehearse'
    try:
        process = subprocess.run(command + [main], cwd=folder, timeout=5400)
        failed = process.returncode != 0
    except subprocess.TimeoutExpired:
        failed = True
    if not (folder / 'runs.tsv').exists():
        raise SystemExit('Trial stopped before producing observations. See the Java error above.')
    with (folder / 'runs.tsv').open(encoding='utf8') as stream:
        rows = list(csv.DictReader(stream, delimiter='\t'))
    expected = [(str(p), c['id']) for p in range(3) for i, c in enumerate(cases) if p == 0 or i % 42 < 3]
    complete = [(r['pass'], r['reg']) for r in rows] == expected
    valid = all(r['status'] in ('OK', 'SKIP') for r in rows) and any(r['status'] == 'OK' for r in rows)
    if failed or not complete or not valid:
        if live:
            save_diagnostic(rows, expected)
        raise SystemExit('Incomplete or rejected inference. No qualification.')
    summary = [measure(cases, rows[:126], held, Decimal(t))
               for held in (False, True) for t in ('0.95', '0.97', '0.99', '1')]
    if not live:
        print('OFFLINE rehearsal passed, 144 rows, synthetic scores discarded')
        return
    with Path('luna-panel.json').open('x', encoding='utf8') as out:
        json.dump(dict(template='contextual-4', model='RadixArk/Qwen4-35B-A3B-NVFP4',
                       calibrated=False, comparisons=summary, observations=rows), out, indent=2)
    print('Saved luna-panel.json. Raw confidence only. No approval or calibration.')


if __name__ == '__main__':
    parser = argparse.ArgumentParser(allow_abbrev=False)
    parser.add_argument('--live', action='store_true')
    args = parser.parse_args()
    if args.live and (os.environ.get('CI') or Path('luna-panel.json').exists()
                      or Path('luna-diagnostic.json').exists()):
        parser.error('Use a private workstation and a fresh output directory')
    with tempfile.TemporaryDirectory() as work:
        run(Path(work), args.live)
