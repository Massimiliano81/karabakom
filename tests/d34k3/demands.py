# SPDX-License-Identifier: Apache-2.0
"""Derive demands from editorial expectations alone. Keep scoring keys local."""
import csv
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parent
data = json.loads((ROOT.parent / 'd34k2b/benchmark.json').read_text(encoding='utf8'))
tickets = {s['id']: s for s in data['scenarios']}
gold = {k: tuple(a['expected'] for a in s['associations'])
        for k, s in tickets.items() if not s['control']}
assert len(gold) == 108

if __name__ == '__main__':
    with (ROOT / 'queries.tsv').open('w', newline='', encoding='utf8') as f:
        writer = csv.writer(f, delimiter='\t', lineterminator='\n')
        writer.writerow(['qid', 'inputs', 'outputs'])
        for i, (_, key, answer) in enumerate(gold.values()):
            writer.writerow([f'e{i}', key, answer])
            writer.writerow([f'b{i}', '', answer])
            writer.writerow([f'w{i}', ','.join(key[0] + c for c in 'abcdef'), answer])
        # Known business field, but no such key/measure pairing in this domain.
        for i, answer in enumerate('Mh Mo Mg Mp Ml Mi Bg Bm Bs Bt Bh Bo Il Ik Iy Io Ip Iq'.split()):
            keys = {k for _, k, o in gold.values() if o == answer}
            assert keys
            other = next(answer[0] + c for c in 'abcdef' if answer[0] + c not in keys)
            writer.writerow([f'n{i}', other, answer])
