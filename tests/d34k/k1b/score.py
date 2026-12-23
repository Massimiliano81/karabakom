# SPDX-License-Identifier: Apache-2.0
"""Offline paired scoring. Run from tests/d34k with assertions enabled."""
import csv
import json
import math
from run import cases, pools, campaign, root

campaign(False)
calls = list(map(json.loads,(root/'calls.jsonl').read_text().splitlines()))
gold = [c['expected'] for c in cases]
strong = [d['selected'] for d in pools[0][:300]]
assert strong==[d['selected'] for d in pools[1][:300]]
assert all(d['selected']=='-' or not d['pool'] for rows in pools for d in rows)
assert len(gold)==300 and gold.count('-')==30
metrics, details, checks = [], [], []


def write(name,rows):
    with (root/(name+'.tsv')).open('w',newline='') as stream:
        writer = csv.DictWriter(stream,fieldnames=rows[0],delimiter='\t',lineterminator='\n')
        writer.writeheader()
        writer.writerows(rows)


def pct(a,b):
    return round(100*a/b,2) if b else '-'


for split in ('main','holdout','all'):
    targets = [i for i,c in enumerate(cases) if split in ('all',c['split'])]
    regs = targets[::3]
    for arm in ('A','B1','B2','F1','F2'):
        n = 1 if arm=='A' else int(arm[1])
        decisions = pools[n-1]
        stages = {'A':[],'B':['B'],'F':['B','R']}[arm[0]]
        def score(mode):
            pred = strong.copy()
            status = ['strong' if k!='-' else 'gap' for k in strong]
            used = [r for r in calls if r['n']==n and r['mode']==mode and
                    r['arm'] in stages and r['ids'][0] in targets]
            for r in used:
                for i,k,s in zip(r['ids'],r['keys'],r['status'],strict=True):
                    assert (s=='MATCH')==(k!='-') and pred[i]=='-'
                    pred[i],status[i] = k,s
            return pred,status,used
        pred,status,used = score('base')
        correct = wrong = possible = 0
        for i in regs:
            g,p = gold[i:i+3],pred[i:i+3]
            possible += '-' not in g
            correct += '-' not in p and g==p
            wrong += '-' not in p and g!=p
            if split!='all':
                for j in range(i,i+3):
                    c = cases[j]
                    pool = decisions[j]['pool'].split(',')
                    rank = pool.index(gold[j])+1 if gold[j] in pool else 0
                    if gold[j]==pred[j]:
                        cause = 'safe gap' if pred[j]=='-' else 'correct'
                    elif strong[j]!='-':
                        cause = 'English-3 conflict'
                    elif arm=='A':
                        cause = 'English-3 unresolved'
                    elif status[j]=='invalid':
                        cause = 'invalid batch'
                    elif pred[j]!='-':
                        cause = 'AI selection'
                    elif not rank:
                        cause = 'missing candidate'
                    else:
                        cause = 'AI abstention'
                    details.append(dict(split=split,arm=arm,reg=c['reg'],i=j,scenario=c['scenario'],
                        role=c['role'],gold=gold[j],prediction=pred[j],rank=rank,status=status[j],cause=cause,
                        proposal='triage' if '-' in p else 'correct' if g==p else 'wrong'))
        answered = [i for i in targets if pred[i]!='-']
        hits = sum(pred[i]==gold[i] for i in answered)
        positives = sum(gold[i]!='-' for i in targets)
        safe = sum(pred[i]==gold[i]=='-' for i in targets)
        chosen = [i for i in answered if strong[i]=='-']
        assisted = sum(pred[i]==gold[i] for i in chosen)
        available = [i for i in targets if gold[i] in decisions[i]['pool'].split(',')]
        abstain = [i for i in targets if status[i] in ('NO_MATCH','AMBIGUOUS','INSUFFICIENT_EVIDENCE')]
        times = sorted(r['ms'] for r in used)
        det = sum(int(decisions[i]['ns']) for i in targets)/1e6
        ms = sum(times)
        def quantile(q):
            return times[math.ceil(q*len(times))-1] if times else '-'
        metrics.append(dict(split=split,arm=arm,positive=possible,complete=correct,wrong=wrong,
            triage=len(regs)-correct-wrong,hits=hits,errors=len(answered)-hits,gaps=len(targets)-len(answered),
            safe=safe,missed=positives-hits-sum(gold[i]!=pred[i] and gold[i]!='-' for i in answered),
            validSafe=sum(gold[i]=='-' for i in abstain),validMiss=sum(i in available for i in abstain),
            unavailable=sum(gold[i]!='-' and i not in available for i in abstain),
            precision=pct(hits,len(answered)),recall=pct(hits,positives),
            aiHits=assisted,aiChoices=len(chosen),inPool=len(available) if stages else '-',
            calls=len(used),invalid=sum('invalid' in r['status'] for r in used),
            prompt=sum(r['prompt'] for r in used),completion=sum(r['completion'] for r in used),
            mean=round(ms/len(times),2) if times else '-',p50=quantile(.5),p95=quantile(.95),p99=quantile(.99),
            inferenceMs=round(ms,2),detMs=round(det,2),totalMs=round(ms+det,2)))
        for mode in ('repeat','reverse'):
            alt,states,extra = score(mode)
            samples = sorted({r['ids'][0]//3*3 for r in extra})
            if samples:
                checks.append(dict(split=split,arm=arm,mode=mode,n=len(samples),
                    identical=sum(pred[i:i+3]==alt[i:i+3] for i in samples),
                    sameStatus=sum(status[i:i+3]==states[i:i+3] for i in samples),
                    changed=','.join(cases[i]['reg'] for i in samples if pred[i:i+3]!=alt[i:i+3]) or '-',
                    calls=len(extra),tokens=sum(r['prompt']+r['completion'] for r in extra),
                    ms=round(sum(r['ms'] for r in extra),2)))
write('metrics',metrics)
write('details',details)
write('sensitivity',checks)
