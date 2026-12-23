# SPDX-License-Identifier: Apache-2.0
"""From tests/d34k after k2a.py. Offline unless --fresh-eleven, which requires authorization."""
import json
from pathlib import Path
import sys
import time

sys.path.insert(0, 'k2')
if not __debug__ or sys.argv[1:] not in ([], ['--fresh-eleven']):
    raise SystemExit('Run with assertions enabled')
from compare import r, independent, signals, assign, infer

log = Path('../d34k2b/baseline.jsonl')
live = bool(sys.argv[1:])
r.campaign(False)
if live:
    r.request()
    log.touch(exist_ok=False)
else:
    saved = iter(map(json.loads, log.read_text().splitlines()))


def measure(fields, cat, ids):
    body = r.lab.request_body('B', fields, cat, ids)
    row = dict(sha=r.digest(body), mode='A', reg=fields[ids[0]]['reg'], ids=ids)
    if live:
        start = time.perf_counter()
        obj = r.request(body)
        row.update(ms=round(1000*(time.perf_counter()-start), 2), model=obj['model'],
                   prompt=obj['usage']['prompt_tokens'], completion=obj['usage']['completion_tokens'])
        try:
            choice, = obj['choices']
            if choice['finish_reason'] != 'stop':
                raise ValueError()
            answers = r.lab.parse(choice['message']['content'], 'B', fields, ids)
            row.update(keys=[a['id'] for a in answers], status=[a['status'] for a in answers])
        except (ValueError, TypeError, LookupError):
            row.update(keys=['-'], status=['invalid'])
        with log.open('a') as out:
            print(json.dumps(row), file=out)
    else:
        record = next(saved)
        assert row.items() <= record.items() and record['model'] == r.model
        row = record
    key, = row['keys']
    assert key == '-' or key in fields[ids[0]]['pool']
    return key


def reconcile(fields, cat, cases, aliases, veto, previous):
    assert signals(fields, cat)[0] == veto
    inverse = {v:k for k,v in aliases.items()}
    result = [inverse.get(k, '-') for k in previous]
    gold = [c['expected'] for c in cases]
    for i in sorted(veto):
        fields[i]['pool'] = []
        j = i//3*3
        ids = [k for k in range(j,j+3) if fields[k]['pool']]
        assert ids == [j] and fields[j]['role'] == 'CAPABILITY'
        sibling = 3*j+3-i-j
        assert inverse[fields[sibling]['strong']] == gold[sibling] == result[sibling]
        assert gold[i] == '-' and fields[i]['strong'] == '-'
        before = result[j:j+3]
        result[i] = '-'
        result[j] = inverse.get(measure(fields, cat, ids), '-')
        print(cases[j]['reg'], *(' '.join(t) for t in (gold[j:j+3], before, result[j:j+3])), sep=' | ')
    right = sum(a == b != '-' for a,b in zip(result, gold, strict=True))
    print(right, len(result)-right-result.count('-'), result.count('-'))


reconcile(r.fixture(2), r.catalog, r.cases, r.alias, {37,97,157,217,277},
          [r.alias.get(d['prediction'], '-') for d in r.lab.prior.read('k1b/details') if d['arm']=='B2'])
fields, cat, cases, aliases, _ = independent()
calls = [infer(fields, cat, [i for i in range(j,j+3) if fields[i]['pool']], 'A')
         for j in range(0,len(fields),3)]
reconcile(fields, cat, cases, aliases, {17,29,35,53,59,65}, assign(fields, calls))
if not live:
    assert next(saved, None) is None
