# SPDX-License-Identifier: Apache-2.0
"""Run with python -B tests/d34i1/replay.py. No network or edits to D34.1.I."""
import csv
import hashlib
import json
import os
from pathlib import Path
import runpy
import shutil
import sys
import tempfile

HERE = Path(__file__).resolve().parent
OLD = HERE.parent / 'd34i'


def digest(data):
    return hashlib.sha256(data).hexdigest()


def write(name, rows):
    with (HERE / (name + '.tsv')).open('w', encoding='utf8', newline='') as stream:
        writer = csv.DictWriter(stream, rows[0], delimiter='\t', lineterminator='\n')
        writer.writeheader()
        writer.writerows(rows)


def integrity(target, key, catalog, pool, authoritative='-'):
    if key == '-':
        return 'open'
    if key not in catalog or key not in pool:
        return 'outside'
    if authoritative not in ('-', key):
        return 'conflict'
    return 'pass' if campaign.compatible(target, catalog[key]) else 'shape'


def answers(tag, count):
    row = captures[tag]
    if row['status'] != 'ok' and count > 1:
        mid = count // 2
        return answers(tag+'a', mid) + answers(tag+'b', count-mid)
    return [(tag, a['why'], a['id']) for a in row['answers']] or [(tag, 'invalid response', '-')]


def evaluate(arm):
    source = {'E': 'D'}.get(arm, arm)
    rows = []
    for i, t in enumerate(score.cases):
        record = originals[source, i]
        pick = score.choices.get((source, i))
        key = record['proposed']
        tag, why = '', ''
        if pick:
            pool = pick['pool'].split(',')
            tag, why, answer = next(batches[pick['tag']])
            assert answer == pick['answer']
        else:
            engine = score.engine['A' if source == 'D' else source, i]
            pool = engine['scoreable'].split(',')
            why = engine['reason']
        check = integrity(t, key, score.byid, pool)
        chosen = key if check == 'pass' else '-'
        if arm == 'D':
            chosen = record['selected']
            assert chosen in ('-', key)
        # Gold is read only after the decision. C reports raw advice.
        gold = t['expected']
        rows.append(dict(arm=arm, index=i, reg=t['reg'], field=t['name'], gold=gold,
                         source='AI' if pick else 'English', pool=','.join(pool), tag=tag,
                         evidence=why, proposed=key, check=check, kept=chosen,
                         scored=key if arm == 'C' else chosen))
    return rows


def summarize(arm, rows, dataset):
    groups = {r['reg']: [s for s in rows if s['reg'] == r['reg']] for r in rows}
    full = [g for g in groups.values() if all(r['kept'] != '-' for r in g)]
    partial = sum(any(r['kept'] != '-' for r in g) for g in groups.values()) - len(full)
    routed = full if arm != 'C' else []
    for reg, group in sorted(groups.items()):
        identity = digest(json.dumps([edition, arm, group[0]['reg'], 'rev1', 'policy1', 'qwen4', campaign.MODEL, digest(campaign.RULE.encode()),
                          [(r['index'], r['kept'], r['source'], r['tag'], r['pool'], r['evidence'])
                           for r in group]], separators=(',', ':')).encode())
        for r in group:
            r.update(binding=identity, eligible=group in routed)
    return dict(arm=arm, dataset=dataset,
                correct=sum(r['scored'] == r['gold'] != '-' for r in rows),
                wrong=sum(r['scored'] not in ('-', r['gold']) for r in rows),
                invalid=sum(r['check'] not in ('pass', 'open') for r in rows),
                admissibleWrong=sum(r['check']=='pass' and r['proposed']!=r['gold'] for r in rows),
                abstain=sum(r['proposed']==r['gold']=='-' for r in rows),
                unresolved=sum(r['kept']=='-' for r in rows),
                complete=len(full), partial=partial, empty=len(groups)-partial-len(full),
                approvals=len(routed), triage=len(groups)-len(routed) if arm!='C' else 'NA',
                reviewFields=sum(map(len, routed)),
                wrongReviews=sum(any(r['kept']!=r['gold'] for r in g) for g in routed))


if __name__ == '__main__':
    if not __debug__:
        raise SystemExit('enable assertions')
    start = Path.cwd()
    with tempfile.TemporaryDirectory() as tmp:
        clone = shutil.copytree(OLD, Path(tmp)/'old')
        sys.path.insert(0, str(clone))
        os.chdir(clone)
        try:
            runpy.run_path('verify.py')
            import campaign
            import score
            for file in ('detail.tsv', 'choices.tsv', 'matrix.tsv'):
                assert Path(file).read_bytes() == (OLD/file).read_bytes()
        finally:
            os.chdir(start)
    edition = digest((OLD/'catalog.tsv').read_bytes() + json.dumps([
        [t[k] for k in ('reg','name','type','role','domain','description')]
        for t in score.cases]).encode())
    captures = {r['tag']: r for r in score.log}
    originals = {(r['arm'], r['index']): r for r in score.detail}
    results, matrix = [], []
    for arm in 'ABCDEF':
        tags = [r['tag'] for r in score.choices.values()]
        batches = {tag: iter(answers(tag, tags.count(tag))) for tag in set(tags)}
        rows = evaluate(arm)
        for name in ('proxy', 'hold', 'all'):
            matrix.append(summarize(arm, [r for r in rows if name=='all' or
                                          score.cases[r['index']]['dataset']==name], name))
        results.extend(rows)
    write('matrix', matrix)
    write('decisions', results)
    # Sensitivity only, assuming independent evidence that the declaration
    # remains ambiguous. No such flag is available to primary scoring.
    for arm, expected in [('E', {'h3'}), ('F', {'h7'})]:
        eligible = {r['reg'] for r in results if r['arm']==arm and r['eligible']}
        assert eligible.difference({'h9'}) == expected
    assert {r['index'] for r in results if r['arm']=='C' and
            r['proposed'] not in ('-', r['gold'])} == {5, 7, 13, 21}
    t = score.cases[0]
    assert integrity(t, 'k446', score.byid, []) == 'outside'
    assert integrity(t, 'unknown', score.byid, ['unknown']) == 'outside'
    assert integrity(t, 'k446', score.byid, ['k446'], 'k826') == 'conflict'
    assert integrity(t, 'k446', score.byid, ['k446']) == 'pass'
    assert all(r['kept']==score.engine['A', r['index']]['selected']
               for r in results if r['arm']=='E' and r['source']=='English')
