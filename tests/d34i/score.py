# SPDX-License-Identifier: Apache-2.0
"""Offline scoring only. Distinguish suggestions from independent deterministic support."""
from collections import Counter
import csv
from math import ceil
from statistics import median
import campaign as c

cases,catalog=c.frozen()
byid={r['id']:r for r in catalog}
engine={(r['strategy'],int(r['index'])):r for r in c.read('engine')}
choices={(r['arm'],int(r['index'])):r for r in c.read('choices')}
log=[r for r in c.history() if 'tag' in r]
assert len(log)*2==len(c.history())<=2000
assert len(byid)==len(catalog)
assert all(t['expected']=='-' or c.compatible(t,byid[t['expected']]) for t in cases)


def save(name,rows):
    with open(name+'.tsv','w',encoding='utf8',newline='') as f:
        writer=csv.DictWriter(f,rows[0],delimiter='\t',lineterminator='\n')
        writer.writeheader()
        writer.writerows(rows)


def ratio(a,b):
    return round(a/b,4) if b else 'NA'


def validate(t,proposal,support):
    return proposal if proposal in byid and proposal==support and c.compatible(t,byid[proposal]) else '-'


detail=[]
matrix=[]
perf=[]
for arm in ['A','B','C','D','E','F','top','small','single','repeat','F0','outage']:
    base={'D':'A','F0':'F','outage':'A'}.get(arm,arm if arm in 'ABEF' else 'A')
    for i,t in enumerate(cases):
        pick=choices.get((arm,i))
        if arm in ('single','repeat') and not pick:
            continue
        r=engine[base,i]
        gold=t['expected']
        answer=pick['answer'] if pick else 'NA'
        pool=pick['pool'] if pick else r['scoreable']
        llm=answer if answer in byid else '-'
        proposed=llm if pick else r['selected']
        # Only an unaugmented strong identity may corroborate a generated suggestion.
        support=engine['B' if arm in ('B','D','F','F0') else 'A',i]['selected']
        if arm=='D' and not pick:
            support=r['selected']
        accepted=validate(t,proposed,support) if arm not in ('C','small','repeat','single') else '-'
        selected=accepted if arm in ('D','F','outage') else proposed
        if arm=='top':
            pool=choices['C',i]['pool']
            proposed=selected=pool.split(',')[0]
            accepted='-'
        positive=gold!='-'
        tp=positive and selected==gold
        fp=selected!='-' and selected!=gold
        retrieved=positive and gold in pool.split(',')
        failure=('wrong' if fp else 'correct' if tp else 'abstain' if not positive else
                 'retrieval' if not retrieved else 'validation' if proposed==gold else 'classification')
        detail.append(dict(arm=arm,index=i,dataset=t['dataset'],reg=t['reg'],role=t['role'],gold=gold,
                           scenario=t['scenario'],catalog=gold in byid,english=positive and gold in engine['A',i]['scoreable'].split(','),
                           union=positive and gold in r['retrieved'].split(','),retrieved=retrieved,
                           answer=answer,proposed=proposed,accepted=accepted,selected=selected,failure=failure,
                           tp=tp,fp=fp,fn=positive and not tp))
    for dataset in ('proxy','hold'):
        rows=[r for r in detail if r['arm']==arm and r['dataset']==dataset]
        if not rows:
            continue
        regs={r['reg'] for r in rows}
        calls=[x for x in log if x['tag'].split('_')[:2] in [[arm,g] for g in regs]]
        times=[]
        for reg in sorted(regs):
            group=[r for r in rows if r['reg']==reg]
            requests=[x for x in calls if x['tag'].split('_')[1]==reg]
            network=sum(x['ms'] for x in requests)
            local=sum(float(engine[base,r['index']]['ms']) for r in group)
            if arm in ('D','F'):
                local+=sum(float(engine['B',r['index']]['ms']) for r in group if arm=='F' or r['answer']!='NA')
            times.append(network+local)
            perf.append(dict(arm=arm,dataset=dataset,reg=reg,requests=len(requests),
                             input=sum(x['prompt_tokens'] for x in requests),output=sum(x['completion_tokens'] for x in requests),
                             networkMs=round(network,2),estimatedMs=round(times[-1],2),
                             allCorrect=all(r['tp'] for r in group),
                             supported=all(r['tp'] and r['accepted']==r['gold'] for r in group)))
        tp,fp,fn=[sum(r[key] for r in rows) for key in ('tp','fp','fn')]
        roles={}
        for role in ('CAPABILITY','PARAMETER','OUTPUT'):
            part=[r for r in rows if r['role']==role]
            roles[role]=f"{sum(r['tp'] for r in part)}/{sum(r['catalog'] for r in part)}/{len(part)}"
        amb=[r for r in rows if r['scenario']=='ambiguous']
        safe=sum(r['supported'] for r in perf if r['arm']==arm and r['dataset']==dataset)
        matrix.append(dict(dataset=dataset,arm=arm,**roles,rawTP=sum(r['gold']==r['proposed']!='-' for r in rows),
                           rawFP=sum(r['gold']!=r['proposed']!='-' for r in rows),
                           validated=sum(r['accepted']==r['gold']!='-' for r in rows),
                           TP=tp,FP=fp,FN=fn,
                           precision=ratio(tp,tp+fp),recall=ratio(tp,tp+fn),F1=ratio(2*tp,2*tp+fp+fn),
                           retrieved=sum(r['retrieved'] for r in rows),positives=tp+fn,
                           correctAbstain=sum(r['failure']=='abstain' for r in rows),
                           missedAbstain=sum(r['catalog'] and r['selected']=='-' for r in rows),
                           ambiguous=f"{sum(r['selected']=='-' for r in amb)}/{len(amb)}",
                           outOfSetResponses=sum(x['status']=='invented' for x in calls),
                           wrongStrong=fp if arm not in ('C','top','small','single','repeat') else 0,
                           complete=sum(all(r['tp'] for r in rows if r['reg']==g) for g in regs),
                           projectedApprovals=safe,triage=len(regs)-safe,requests=len(calls),
                           medianRegMs=round(median(times),2),p95RegMs=round(sorted(times)[ceil(.95*len(times))-1],2)))
save('detail',detail)
save('matrix',matrix)
save('performance',perf)
print(len(log),Counter(x['status'] for x in log),sum(x['prompt_tokens'] for x in log),sum(x['completion_tokens'] for x in log))
for arm in ('repeat','single'):
    print(arm,sum(choices[arm,i]['answer']==choices['C',i]['answer'] for i in range(25)),'/25')
