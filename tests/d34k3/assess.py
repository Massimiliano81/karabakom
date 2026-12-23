# SPDX-License-Identifier: Apache-2.0
"""Score discovery partitions separately against the independent catalog."""
import csv
from collections import defaultdict
from math import ceil
from statistics import median

from demands import ROOT, gold, tickets


def read(name):
    with (ROOT / name).open(encoding='utf8', newline='') as f:
        return list(csv.DictReader(f, delimiter='\t'))


def write(name, rows):
    with (ROOT / name).open('w', encoding='utf8', newline='') as f:
        writer = csv.DictWriter(f, fieldnames=rows[0], delimiter='\t', lineterminator='\n')
        writer.writeheader()
        writer.writerows(rows)


arms = ('English3', 'B2')
ops = {(r['arm'], r['reg']): r for r in read('metrics/operations.tsv') if r['dataset'] == 'new'}
queries = {r['qid']: r for r in read('queries.tsv')}
assert len(queries) == 342
groups = ['Manufacturing', 'Banking', 'Insurance', 'combined', 'holdout']


def member(reg, group):
    return group in ('combined', tickets[reg]['domain']) or (group == 'holdout' and tickets[reg]['holdout'])


def potential():
    # Keep a known key distinct from an unknown one. Wrong links never earn credit.
    for arm in arms:
        clean = {k for k in gold if ops[arm, k]['category'] in 'AB'}
        ready = {k for k in clean if ops[arm, k]['category'] == 'A'}
        for group in groups:
            targets = [k for k in gold if member(k, group)]
            for label, pool in [('complete', ready), ('withGaps', clean)]:
                exact = {gold[k] for k in pool if k in ready}
                measures = {gold[k][::2] for k in pool if ops[arm, k]['output'] == 'right'}
                families = {gold[k][0] for k in pool}
                yield dict(arm=arm, group=group, pool=label, n=len(targets),
                           own=sum(k in pool for k in targets),
                           exact=sum(gold[k] in exact for k in targets),
                           ownMeasure=sum(k in pool and ops[arm, k]['output'] == 'right' for k in targets),
                           anyMeasure=sum(gold[k][::2] in measures for k in targets),
                           anyFamily=sum(gold[k][0] in families for k in targets))


def evaluate(level, source):
    runs = defaultdict(list)
    observed = defaultdict(set)
    for row in read('engine/' + source):
        assert row['truncated'] == 'false'
        assert set(row['established'].split(',')) - {''} <= set(row['conditional'].split(','))
        returned = [k for field in ('ids', 'conditional', 'rejected') for k in row[field].split(',') if k]
        assert len(set(returned)) == len(returned)
        assert all(ops[row['arm'], k]['category'] == 'A' for k in returned)
        if row['qid'].startswith('e'):
            observed[row['arm'], row['pass']].update(returned)
        runs[row['arm'], row['qid']].append(row)
    assert set(runs) == {(a, q) for a in arms for q in queries}
    for (arm, _), seen in observed.items():
        assert seen == {k for k in gold if ops[arm, k]['category'] == 'A'}
    for (arm, qid), records in sorted(runs.items()):
        assert [r['pass'] for r in records] == ['0', '1']
        q = queries[qid]
        kind = qid[0]
        reg = list(gold)[int(qid[1:])] if kind != 'n' else q['outputs'][0] + '01'
        applicable = {k for k, (_, key, answer) in gold.items() if answer == q['outputs']
                      and (not q['inputs'] or key in q['inputs'].split(','))}
        assert bool(applicable) == (kind != 'n')
        eligible = {k for k in applicable if ops[arm, k]['category'] == 'A'}
        result = records[0]
        fields = ['ids']
        if level != 'compatible':
            fields.append(level)
        ids = [k for field in fields for k in result[field].split(',') if k]
        assert len(set(ids)) == len(ids) and all(ops[arm, k]['category'] == 'A' for k in ids)
        repeat = len({(r['ids'], r['conditional'], r['rejected'], r['established']) for r in records}) == 1
        wrong_key = kind == 'w' and bool(ids) and gold[ids[0]][1] != gold[reg][1]
        yield dict(source=source, level=level, arm=arm, qid=qid, reg=reg if kind != 'n' else '', domain=tickets[reg]['domain'],
                   expected=','.join(sorted(applicable)), published=','.join(sorted(eligible)),
                   hits=','.join(ids), relevant=len(applicable), visible=len(eligible),
                   tp=len(applicable.intersection(ids)), fp=len(set(ids)-applicable),
                   fn=len(applicable-set(ids)), empty=int(not ids), available=int(bool(eligible)),
                   own=int(reg in ids and kind != 'n'), repeat=int(repeat),
                   conditional=int(bool(result['conditional'])), wrongKeyIfNarrow=int(wrong_key),
                   **{'top'+str(k): int(bool(applicable.intersection(ids[:k]))) for k in (1, 3, 5)},
                   times=[float(r['ms']) for r in records])


def aggregate(details):
    for arm in arms:
        for kind in 'ewbn':
            for group in groups:
                rows = [r for r in details if r['arm'] == arm and r['qid'][0] == kind
                        and (group in ('combined', r['domain']) or
                             (group == 'holdout' and r['reg'] and tickets[r['reg']]['holdout']))]
                if not rows:
                    continue
                times = sorted(t for r in rows for t in r['times'])
                totals = {k: sum(r[k] for r in rows) for k in
                          'top1 top3 top5 own available empty conditional tp fp fn relevant visible repeat wrongKeyIfNarrow'.split()}
                def ratio(n, d):
                    return round(n / d, 4) if d else 'NA'
                yield dict(source=rows[0]['source'], level=rows[0]['level'], arm=arm, kind=kind,
                           group=group, n=len(rows), **totals,
                           precision=ratio(totals['tp'], totals['tp']+totals['fp']),
                           recall=ratio(totals['tp'], totals['relevant']),
                           calls=len(times), medianMs=round(median(times), 3),
                           p95Ms=round(times[ceil(len(times)*.95)-1], 3))


if __name__ == '__main__':
    write('potential.tsv', list(potential()))
    partitions = [list(evaluate(level, source)) for source in ('rankings.tsv', 'conditional.tsv')
                  for level in ('compatible', 'established', 'conditional')]
    write('discovery.tsv', [r for part in partitions for r in aggregate(part)])
    details = [r for part in partitions for r in part]
    for row in details:
        del row['times']
    write('answers.tsv', details)
