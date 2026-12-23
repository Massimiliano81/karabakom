# SPDX-License-Identifier: Apache-2.0
"""Offline scoring only. Run from tests/d34k with Python 3."""
import csv
from collections import Counter


def read(name):
    with open(name+'.tsv', encoding='utf8') as stream:
        return list(csv.DictReader(stream, delimiter='\t'))


def write(name, rows):
    with open(name+'.tsv', 'w', newline='') as stream:
        out = csv.DictWriter(stream, fieldnames=rows[0], delimiter='\t', lineterminator='\n')
        out.writeheader()
        out.writerows({k:'-' if v=='' else v for k,v in row.items()} for row in rows)


cases = read('cases')
decisions = read('decisions')
calls = read('calls')
assert len(cases) == 300 and len(decisions) == 900
assert Counter(t['dataset'] for t in cases) == dict.fromkeys(['Native','REST','MCP','A2A'],75)
assert len({tuple(t['name'] for t in cases[i:i+3]) for i in range(0,300,3)}) == 100
for i,r in enumerate(decisions):
    assert int(r['i']) == i%300 and int(r['pass']) == i//300
    assert all(r[k]==decisions[i%300][k] for k in ('selected','pool','outcome'))
results = [dict(i=i,reg=t['reg'],split=t['split'],role=t['role'],expected=t['expected'],
                A=d['selected'],B=d['selected'],F=d['selected'],B_status='',R_status='')
           for i,(t,d) in enumerate(zip(cases,decisions))]
remaining = {i for i in range(300) if decisions[i]['pool']}
for arm in ['B','R']:
    seen = set()
    for c in calls:
        if c['arm'] != arm:
            continue
        ids = list(map(int,c['indices'].split(',')))
        assert len({cases[i]['reg'] for i in ids}) == 1
        for i,s,key in zip(ids,c['statuses'].split(','),c['keys'].split(','),strict=True):
            assert i in remaining and i not in seen
            seen.add(i)
            r = results[i]
            assert (key!='-') == (s=='MATCH')
            assert key=='-' or key in decisions[i]['pool'].split(',')
            assert (c['technical']=='ok') == (s in ['MATCH','AMBIGUOUS','NO_MATCH','INSUFFICIENT_EVIDENCE'])
            r[arm+'_status']=s
            if arm=='B':
                r['B']=key
            r['F']=key
    assert seen==remaining
    remaining={i for i in seen if results[i][arm+'_status'] in ['AMBIGUOUS','NO_MATCH','INSUFFICIENT_EVIDENCE']}
write('results',results)
summary=[]
for split in ['all','main','holdout']:
    rows=[r for r in results if split=='all' or r['split']==split]
    groups=[rows[i:i+3] for i in range(0,len(rows),3)]
    for arm in 'ABF':
        good=bad=possible=0
        for group in groups:
            possible+=all(r['expected']!='-' for r in group)
            if all(r[arm]!='-' for r in group):
                if all(r[arm]==r['expected'] for r in group):
                    good+=1
                else:
                    bad+=1
        used=[c for c in calls if c['arm'] in {'A':[],'B':['B'],'F':['B','R']}[arm]
              and (split=='all' or cases[int(c['indices'].split(',')[0])]['split']==split)]
        gaps=[r for r in rows if r[arm]=='-']
        answered=[r for r in rows if r[arm]!='-']
        correct=sum(r[arm]==r['expected'] for r in answered)
        status=lambda r: '' if arm=='A' else (r['R_status'] if arm=='F' and r['R_status'] else r['B_status'])
        abstain=[r for r in gaps if status(r) in ['AMBIGUOUS','NO_MATCH','INSUFFICIENT_EVIDENCE']]
        summary.append(dict(split=split,arm=arm,n=len(groups),possible=possible,complete=good,wrong=bad,
            incomplete=len(groups)-good-bad,correct=correct,incorrect=len(answered)-correct,
            unresolved=len(gaps),safe_gap=sum(r['expected']=='-' for r in gaps),
            appropriate=sum(r['expected']=='-' for r in abstain),inappropriate=sum(r['expected'] in decisions[r['i']]['pool'].split(',') for r in abstain),
            unavailable=sum(r['expected']!='-' and r['expected'] not in decisions[r['i']]['pool'].split(',') for r in abstain),
            calls=len(used),invalid=sum(c['technical']!='ok' for c in used),
            tokens=sum(int(c['tokens']) for c in used),ms=round(sum(float(c['ms']) for c in used),2)))
write('summary',summary)
