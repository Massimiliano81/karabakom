# SPDX-License-Identifier: Apache-2.0
"""Compare frozen D34.K fixtures after probe.py. Never reuse answers across catalogs."""
import csv
from pathlib import Path
import subprocess
import sys
import tempfile

root = Path(__file__).resolve().parent


def read(name):
    with (root / name).open(encoding='utf8') as stream:
        return list(csv.DictReader(stream, delimiter='\t'))


cases = read('cases.tsv')
assert len(cases) == 300
for catalog, file, ledger in [('standard', 'decisions.tsv', 'calls.tsv'),
                              ('combined', 'typed.tsv', 'combined-calls.tsv')]:
    rows = read(file)
    assert len(rows) == 900
    for split in ['all', 'main', 'holdout', 'Native', 'REST', 'MCP', 'A2A']:
        targets = [(c['expected'], d['selected'], d['pool'].split(','))
                   for c, d in zip(cases, rows[:300], strict=True)
                   if split in ('all', c['split'], c['dataset'])]
        correct = sum(g == a != '-' for g, a, pool in targets)
        wrong = sum(g != a != '-' for g, a, pool in targets)
        available = sum(g != '-' and g in pool for g, a, pool in targets)
        groups = [targets[i:i+3] for i in range(0, len(targets), 3)]
        ceiling = sum(all(g != '-' and (g == a or g in pool) for g, a, pool in group)
                      for group in groups)
        print(catalog, split, 'correct/wrong/unresolved', correct, wrong, len(targets)-correct-wrong,
              'gold in pool', available, 'reachable tasks', ceiling)
    if not (root / ledger).exists():
        print(catalog, 'B/F NOT_RUN (no matching call ledger)')
        continue
    with tempfile.TemporaryDirectory() as work:
        folder = Path(work)
        for src, dst in [('cases.tsv', 'cases.tsv'), (file, 'decisions.tsv'), (ledger, 'calls.tsv')]:
            (folder / dst).write_bytes((root / src).read_bytes())
        subprocess.run([sys.executable, root / 'score.py'], cwd=folder, check=True)
        if catalog == 'standard':
            for name in ['results.tsv', 'summary.tsv']:
                assert (folder / name).read_text() == (root / name).read_text()
        print(catalog, (folder / 'summary.tsv').read_text())
