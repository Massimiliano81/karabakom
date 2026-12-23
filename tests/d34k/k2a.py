# SPDX-License-Identifier: Apache-2.0
"""Offline K.2.A qualification from tests/d34k. Supply the compiled Java classpath."""
import csv
from pathlib import Path
import subprocess
import sys
import tempfile

if len(sys.argv) != 2 or '--authorized-live' in sys.argv or not __debug__:
    raise SystemExit('python -B k2a.py <absolute classpath> (assertions required)')
sys.path.insert(0, 'k2')
from compare import r, independent, assign
from review import infer, baseline


def probe(source):
    # Reuse the exact K.2 typed fixture builder in a detached directory.
    with tempfile.TemporaryDirectory() as work:
        root = Path(work) / 'd34k'
        root.mkdir()
        (root.parent / 'd34i').mkdir()
        (root.parent / 'd34i/English.java').write_bytes(Path('../d34i/English.java').read_bytes())
        for file in ('cases.tsv', 'catalog.tsv'):
            (root/file).write_bytes((source/file).read_bytes())
        (root/'Probe.java').write_text(Path('Probe.java').read_text().replace(
            '+ d.outcome();', '+ d.outcome() + ":" + d.reason();'))
        script = Path('probe.py').read_text()
        script = script[:script.index('lib =')] + 'lib = sys.argv[1]\n' + script[script.index('for typed in'):]
        (root/'probe.py').write_text(script.replace('[False, True]', '[True]'))
        subprocess.run([sys.executable, '-B', root/'probe.py', sys.argv[1]], check=True)
        with (root/'typed.tsv').open() as stream:
            return list(csv.DictReader(stream, delimiter='\t'))


def run(name, source, cases, original, b2):
    rows = probe(source)
    n = len(cases)
    starts = range(0, n, 3)
    gold = [c['expected'] for c in cases]
    def report(label, values, subset=starts):
        complete = [j for j in subset if '-' not in values[j:j+3]]
        good = sum(values[j:j+3] == gold[j:j+3] for j in complete)
        links = [i for j in subset for i in range(j,j+3) if values[i] != '-']
        right = sum(values[i] == gold[i] for i in links)
        print(name, label, good, len(complete)-good, len(subset)-len(complete),
              right, len(links)-right, 3*len(subset)-len(links))
    for label, data in [('original',original), ('current',rows)]:
        print(name, label, 'ms, MB per pass',
              [(round(sum(int(d[k]) for d in data[j:j+n])/1e6, 2)) for j in range(0,3*n,n)
               for k in ('ns','bytes')])
        report(label, [d['selected'] for d in data[:n]])
    changed = [i for i in range(n) if any(original[i][k] != rows[i][k] for k in ('selected','pool'))]
    veto = {i for i in range(n) if rows[i]['outcome'].endswith(':COMPETING_SEMANTIC_LABELS')}
    print('veto', sorted(veto), 'false', sorted(i for i in veto if gold[i]!='-'))
    print('changed', [(i,cases[i]['reg'],rows[i]['pool']) for i in changed])
    stable = [j for j in starts if all(i not in changed for i in range(j,j+3))]
    report('B2', b2)
    guarded = ['-' if i in veto else v for i,v in enumerate(b2)]
    report('identical inputs only', guarded, stable)
    report('historical output filter', guarded)
    reference = [d['selected'] for d in r.lab.prior.read('k2/details') if d['arm']=='B' and d['set']==name]
    print('reference differences', [i for i in range(n) if guarded[i]!=reference[i]])
    report('reference B', reference)
    assert guarded == reference
    assert len(veto) == (5 if name == 'frozen' else 6)
    assert set(changed) == veto
    assert all(gold[i] == '-' and not rows[i]['pool'] and rows[i]['selected'] == '-' for i in veto)
    assert all(rows[i]['selected'] == original[i]['selected'] for i in range(n))
    # Every changed request has a vetoed target. No possible sibling answer can complete it.
    assert len(stable) + len(veto) == len(starts)
    assert [(d['proposal']) for d in r.lab.prior.read('k2/details')
            if d['arm']=='B' and d['set']==name and int(d['i'])%3==0].count('correct') == (
                76 if name=='frozen' else 12)
    complete = [j for j in stable if '-' not in guarded[j:j+3]]
    right = sum(guarded[j:j+3] == gold[j:j+3] for j in complete)
    assert (right,len(complete)-right) == ((76,4) if name=='frozen' else (12,6))


r.campaign(False)
run('frozen', Path('.'), r.cases, r.pools[1], [r.original.get(k,'-') for k in baseline])
fields, cat, cases, aliases, decisions = independent()
calls = [infer(fields,cat,[i for i in range(j,j+3) if fields[i]['pool']],'A')
         for j in range(0,len(fields),3)]
inverse = {v:k for k,v in aliases.items()}
run('pairs', Path('k2'), cases, decisions, [inverse.get(k,'-') for k in assign(fields,calls)])
