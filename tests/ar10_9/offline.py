# SPDX-License-Identifier: Apache-2.0
"""Run after the server AiProvidersTest on Java 27. No model or credentials."""
import ast
import csv
import hashlib
import json
import os
from pathlib import Path
import subprocess
import tempfile
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[2]
TESTS = ROOT / 'tests'


def typed_source():
    # Reuse only the three literal fixture edits from the historical typed probe.
    # No evaluation of the old harness and no rewriting production sources.
    source = (TESTS / 'd34i/English.java').read_text(encoding='utf8')
    tree = ast.parse((TESTS / 'd34k/probe.py').read_text(encoding='utf8'))
    changes = {node.args[0].value: node.args[1].value for node in ast.walk(tree)
               if isinstance(node, ast.Call) and isinstance(node.func, ast.Attribute)
               and node.func.attr == 'replace' and len(node.args) == 2
               and all(isinstance(arg, ast.Constant) for arg in node.args)}
    for old in ['NS+"catalog"', 'if (property) {', 'return new VocabularyAccess.Identity("synthetic",null);']:
        if source.count(old) != 1:
            raise ValueError('fixture drift: ' + old)
        source = source.replace(old, changes[old])
    return 'package org.karabakom.registry;\n' + source


def prepare(folder):
    data = (TESTS / 'd34k2b/benchmark.json').read_bytes().replace(b'\r\n', b'\n')
    if hashlib.sha256(data).hexdigest() != '943d7f66f8f61de8db0434abd3d4268a857a5c460010421c7fc071f5727581c6':
        raise ValueError('unreviewed fixture')
    fixture = json.loads(data)
    cases = fixture['scenarios']
    if len(cases) != 126 or len({case['id'] for case in cases}) != 126:
        raise ValueError('incomplete panel')

    def write(name, columns, rows):
        with (folder / name).open('w', encoding='utf8', newline='') as stream:
            stream.write(columns.replace(' ', '\t') + '\n')
            for row in rows:
                if any(set(value) & set('\r\n\t') for value in row):
                    raise ValueError('invalid fixture cell')
                stream.write('\t'.join(row) + '\n')

    write('catalog.tsv', 'id role label type description domain',
          ([c['id'], 'CAPABILITY' if c['kind'] == 'capability' else 'PARAMETER',
            c['label'], c['type'], c['description'], c['domain']] for c in fixture['catalog']))
    write('cases.tsv', 'dataset reg role name type description domain',
          ([s['protocol'], s['id'], role, a['name'], a['type'], a['description'], s['domain']]
           for s in cases for role, a in zip(('CAPABILITY', 'PARAMETER', 'OUTPUT'),
                                             s['associations'], strict=True)))
    return cases


def runtime():
    reports = ROOT / 'libraries/karabakom-server/target/surefire-reports'
    report, = reports.glob('TEST-*AiProvidersTest.xml')
    props = {p.get('name'): p.get('value') for p in ET.parse(report).iter('property')}
    java = Path(props['java.home']) / 'bin'
    cp = props['java.class.path']
    return java, cp


def replay(folder):
    java, cp = runtime()
    (folder / 'English.java').write_text(typed_source(), encoding='utf8')
    subprocess.run([java / 'javac', '-cp', cp, '-d', folder, 'English.java',
                    TESTS / 'd34k/Probe.java'], cwd=folder, check=True)
    subprocess.run([java / 'java', '-cp', str(folder) + os.pathsep + cp,
                    'org.karabakom.registry.Probe'], cwd=folder, check=True)
    with (folder / 'decisions.tsv').open(encoding='utf8') as stream:
        rows = list(csv.DictReader(stream, delimiter='\t'))
    if [(int(r['pass']), int(r['i'])) for r in rows] != [(p, i) for p in range(3) for i in range(378)]:
        raise ValueError('incomplete replay')
    return rows[:378]


def summarize(cases, rows, holdout):
    total = complete = reachable = matched = wrong = controls = unsafe = 0
    for i, case in enumerate(cases):
        if case['holdout'] != holdout:
            continue
        triple = rows[3*i:3*i+3]
        if case['control']:
            controls += 1
            unsafe += all(r['selected'] != '-' for r in triple)
            continue
        total += 1
        exact, possible = [], []
        for field, row in zip(case['associations'], triple, strict=True):
            hit = field['expected'] == row['selected']
            matched += hit
            wrong += not hit and row['selected'] != '-'
            exact.append(hit)
            possible.append(hit or (row['selected'] == '-' and field['expected'] in row['pool'].split(',')))
        complete += all(exact)
        reachable += all(possible)
    return dict(holdout=holdout, positives=total, correct_fields=matched, wrong_fields=wrong,
                complete=complete, shortlist_ceiling=reachable, controls=controls, controls_fully_selected=unsafe)


if __name__ == '__main__':
    with tempfile.TemporaryDirectory() as work:
        panel = prepare(Path(work))
        selections = replay(Path(work))
        for held in (False, True):
            print('K9_OFFLINE', json.dumps(summarize(panel, selections, held), sort_keys=True))
