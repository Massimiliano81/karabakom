# SPDX-License-Identifier: Apache-2.0
"""Run from tests/d34k with Python -B. Replay is offline by default."""
import csv
from compare import r, independent, compare
from review import cache


def score(name,data):
    fields,cat,cases,alias,decisions=data
    arms=compare(fields,cat,name=='frozen')
    gold=[alias.get(c['expected'],'-') for c in cases]
    inverse={v:k for k,v in alias.items()}
    base=arms[0][0]
    conflicts={i for i,c in enumerate(cases) if gold[i]=='-' and
               (name=='pairs' or c['scenario'] in ('conflict','incorrect description'))}
    print(name,'conflicts',sorted(conflicts))
    for arm,(pred,calls) in zip('ABCDE',arms,strict=True):
        invalid={i for row in calls for i,s in zip(row['ids'],row['status'],strict=True) if s=='invalid'}
        for split in (['all','main','holdout'] if name=='frozen' else ['all']):
            ids={i for i,c in enumerate(cases) if split=='all' or c['split']==split}
            starts=sorted(i for i in ids if i%3==0)
            rows=[row for row in calls if row['ids'][0] in ids]
            complete=[j for j in starts if '-' not in pred[j:j+3]]
            good=[j for j in complete if pred[j:j+3]==gold[j:j+3]]
            positives=sum('-' not in gold[j:j+3] for j in starts)
            links={i for i in ids if pred[i]!='-'}
            right={i for i in links if pred[i]==gold[i]}
            wrong={i for i in ids if base[i]!='-' and base[i]!=gold[i]}
            lost={i for i in ids if base[i]!='-' and base[i]==gold[i]!=pred[i]}
            detected=(conflicts&ids)-links-invalid
            false={i for i in lost-invalid if pred[i]=='-'}
            triage=len(starts)-len(complete)
            def pct(a,b):
                return round(100*a/b,2) if b else '-'
            metrics.writerow([name,split,arm,len(good),len(complete)-len(good),triage,
                len(right),len(links-right),len(ids-links),len(wrong&right),len(wrong-links-invalid),
                len((wrong-links)&invalid),len(lost),
                sum(fields[i]['strong']!='-' for i in lost),len(detected),len(ids&conflicts)-len(detected),
                len(false),pct(len(good),positives),pct(len(complete),len(starts)),pct(len(right),len(links)),
                pct(len(good),len(complete)),pct(triage,len(starts)),len(rows),len(rows)-len(starts),
                sum(x['prompt'] for x in rows),sum(x['completion'] for x in rows),
                sum('invalid' in x['status'] for x in rows),
                round(sum(x['ms'] for x in rows)/1000+sum(int(decisions[i]['ns']) for i in ids)/1e9,3)])
            if split=='all':
                for i in sorted(ids):
                    j=i//3*3
                    details.writerow([name,arm,cases[i]['reg'],i,cases[i]['expected'],inverse.get(pred[i],'-'),
                        'correct' if j in good else 'wrong' if j in complete else 'triage',
                        'invalid' if i in invalid else 'detected' if i in detected else 'missed' if i in conflicts
                        else 'false' if i in false else '-'])


with open('k2/metrics.tsv','w',newline='') as m,open('k2/details.tsv','w',newline='') as d:
    metrics=csv.writer(m,delimiter='\t',lineterminator='\n')
    details=csv.writer(d,delimiter='\t',lineterminator='\n')
    metrics.writerow('set split arm correct wrong triage rightLinks wrongLinks gaps fixed held failed degraded strongLost detected missed falseHolds correctPct completePct linkPrecision proposalPrecision triagePct calls extra prompt output invalid seconds'.split())
    details.writerow('set arm reg i expected selected proposal signal'.split())
    score('frozen',(r.fixture(2),r.catalog,r.cases,r.alias,r.pools[1]))
    score('pairs',independent())
    print('unique calls',len(cache),'tokens',sum(x['prompt']+x['completion'] for x in cache.values()))
