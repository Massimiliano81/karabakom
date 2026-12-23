# SPDX-License-Identifier: Apache-2.0
"""Offline scoring, from tests/d34k. Counts are per operation or per target as labeled."""
from collections import defaultdict
import csv
from math import ceil, comb
from statistics import median, mean
from experiment import out, read, log, extra


def save(name,rows):
    with (out/(name+'.csv')).open('w',newline='',encoding='utf8') as stream:
        writer = csv.DictWriter(stream,fieldnames=rows[0])
        writer.writeheader()
        writer.writerows(rows)


def ratio(num,den):
    return round(num/den,4) if den else ''


def interval(k,n):
    if not n:
        return ''
    z = 1.96
    center = k+z*z/2
    radius = z*(k*(1-k/n)+z*z/4)**.5
    return ' to '.join(f'{v/(n+z*z):.3f}' for v in (center-radius,center+radius))


def exact(w,l):
    n = w+l
    return round(min(1,2*sum(comb(n,k) for k in range(min(w,l)+1))/2**n),5)


def link(a):
    if a['selected']=='-':
        return 'gap'
    return 'right' if a['selected']==a['expected'] else 'wrong'


def outcome(op):
    states = list(map(link,op))
    return 'triage' if 'gap' in states else 'wrong' if 'wrong' in states else 'correct'


def score(group,arm,pairs):
    ops = [op for _,op in pairs]
    rows = [a for op in ops for a in op]
    transitions = [(b,a) for base,op in pairs for b,a in zip(base,op,strict=True)]
    outcomes = list(map(outcome,ops))
    positives = [op for op in ops if all(a['expected']!='-' for a in op)]
    complete = outcomes.count('correct')
    wrong = outcomes.count('wrong')
    correct = sum(link(a)=='right' for a in rows)
    incorrect = sum(link(a)=='wrong' for a in rows)
    conflicts = [a for a in rows if a['conflict']=='True']
    def detected(a):
        return a['veto']=='True' or (a['watch']=='True' and a['status'] in
                ('AMBIGUOUS','NO_MATCH','INSUFFICIENT_EVIDENCE'))
    def reviewed(a):
        return a['status']!='local' and a['strong']!='-'
    def declined(a):
        return a['status'] in ('AMBIGUOUS','NO_MATCH','INSUFFICIENT_EVIDENCE')
    eligible = [a for a in rows if a['expected']!='-' and a['pool']]
    needed = [a for a in rows if a['expected']!='-' and (a['strong']=='-' or reviewed(a))]
    covered = sum(a['expected'] in a['pool'].split(',') for a in eligible)
    calls = [op[0] for op in ops if int(op[0]['size'])]
    times = sorted(float(a['ms']) for a in calls)
    tokens = sum(int(a['prompt']) for a in calls)
    output = sum(int(a['completion']) for a in calls)
    wins = sum(outcome(b)!='correct' and outcome(a)=='correct' for b,a in pairs)
    losses = sum(outcome(b)=='correct' and outcome(a)!='correct' for b,a in pairs)
    prevented = sum(outcome(b)=='wrong' and outcome(a)!='wrong' for b,a in pairs)
    introduced = sum(outcome(b)!='wrong' and outcome(a)=='wrong' for b,a in pairs)
    def additional(op):
        return int(op[0]['size'])>0
    return dict(group=group,arm=arm,n=len(ops),positive=len(positives),complete=complete,
        wrongComplete=wrong,triage=outcomes.count('triage'),completion=ratio(complete,len(positives)),
        wilson95=interval(complete,len(positives)),proposalPrecision=ratio(complete,complete+wrong),
        triageRate=ratio(outcomes.count('triage'),len(ops)),right=correct,wrong=incorrect,
        gaps=len(rows)-correct-incorrect,precision=ratio(correct,correct+incorrect),
        appropriateGap=sum(link(a)=='gap' and a['expected']=='-' for a in rows),
        unnecessaryGap=sum(link(a)=='gap' and a['expected']!='-' for a in rows),
        invalidTargets=sum(a['status']=='invalid' for a in rows),
        appropriateAbstentions=sum(declined(a) and a['expected']=='-' for a in rows),
        unnecessaryAbstentions=sum(declined(a) and a['expected']!='-' for a in rows),
        watchHits=sum(a['watch']=='True' for a in conflicts),
        vetoes=sum(a['veto']=='True' for a in rows),
        watchOnlyBatches=sum(any(a['watch']=='True' for a in op) and not any(map(reviewed,op)) for op in ops),
        conflicts=len(conflicts),detected=sum(map(detected,conflicts)),missed=sum(not detected(a) for a in conflicts),
        falseDetection=sum(detected(a) and a['expected']!='-' for a in rows),
        falseWatch=sum(a['watch']=='True' and a['expected']!='-' for a in rows),
        lost=sum(link(b)=='right' and link(a)!='right' for b,a in transitions),
        strongLost=sum(link(b)=='right' and link(a)!='right' and reviewed(a) for b,a in transitions),
        siblingLost=sum(link(b)=='right' and link(a)!='right' and a['watch']=='False' for b,a in transitions),
        fixed=sum(link(b)=='wrong' and link(a)=='right' for b,a in transitions),
        suppressed=sum(link(b)=='wrong' and link(a)=='gap' for b,a in transitions),
        viaInvalid=sum(link(b)=='wrong' and a['status']=='invalid' for b,a in transitions),
        wrongLinksToTriage=sum(link(b)=='wrong' and link(a)=='gap' and outcome(op)=='triage'
             and outcome(base)=='wrong' for base,op in pairs for b,a in zip(base,op)),
        retrieved=covered,retrievalTargets=len(needed),coverage=ratio(covered,len(needed)),
        nonemptyTargets=len(eligible),conditionalCoverage=ratio(covered,len(eligible)),
        wins=wins,losses=losses,pairedP=exact(wins,losses),prevented=prevented,introduced=introduced,
        errorP=exact(prevented,introduced),requests=len(times),perRegistration=ratio(len(times),len(ops)),
        firstRequests=sum(not additional(b) and additional(a) for b,a in pairs),
        extraTargetsInExisting=sum(sum(map(reviewed,a)) for b,a in pairs if additional(b)),
        multiWatch=sum(sum(a['watch']=='True' for a in op)>1 for op in ops),
        inputTokens=tokens,outputTokens=output,totalTokens=tokens+output,
        bytes=sum(int(a['size']) for a in calls),
        growthBytes=sum(int(a[0]['size'])-int(b[0]['size']) for b,a in pairs),
        meanMs=round(mean(times),2) if times else '',medianMs=median(times) if times else '',
        p95Ms=times[ceil(.95*len(times))-1] if times else '',sumMs=round(sum(times),2))


def main():
    groups = defaultdict(list)
    failures,variants = [],[]
    for name in ('frozen','pairs','new','holdout','stress'):
        with (out/(name+'-results.csv')).open(encoding='utf8') as stream:
            rows = list(csv.DictReader(stream))
        for j in range(0,len(rows),3):
            op = rows[j:j+3]
            head = op[0]
            arm,reg,ds = (head[k] for k in ('arm','reg','dataset'))
            if head['variant']:
                variants.append(dict(reg=reg,arm=arm,variant=head['variant'],original=sequence,
                    selected=' '.join(a['selected'] for a in op),status=' '.join(a['status'] for a in op),
                    proposal=outcome(op),bytes=head['size']))
                continue
            sequence = ' '.join(a['selected'] for a in op)
            if arm=='B2':
                base = op
            assert base[0]['reg']==reg
            positive = all(a['expected']!='-' for a in op)
            match = [ds,ds+('/positive' if positive else '/negative')]
            if ds=='new':
                match += [head['domain'],head['split'],head['domain']+('/positive' if positive else '/negative'),
                          head['split']+('/positive' if positive else '/negative'),head['protocol']]
            for group in match:
                groups[group,arm].append((base,op))
            for a,b in zip(op,base):
                if link(a)=='right' and a['selected']==b['selected']:
                    continue
                reason = ('hard veto' if a['veto']=='True' else 'invalid batch' if a['status']=='invalid'
                          else 'wrong strong' if link(a)=='wrong' and a['status']=='local'
                          else 'wrong assisted' if link(a)=='wrong' else 'control held' if a['expected']=='-'
                          else 'missing from pool' if a['expected'] not in a['pool'].split(',')
                          else 'declined' if link(a)=='gap' else 'recovered')
                failures.append(dict(dataset=ds,reg=reg,arm=arm,role=a['role'],expected=a['expected'],
                     baseline=b['selected'],actual=a['selected'],reason=reason,proposal=outcome(op)))
    save('metrics',[score(group,arm,pairs) for (group,arm),pairs in groups.items()])
    save('failures',failures)
    save('variants',variants)
    ledger = read(log)+read(extra)
    assert sorted(x['start'] for x in ledger if 'start' in x)==sorted(x['key'] for x in ledger if 'key' in x)
    calls = [x for x in ledger if 'key' in x]+read(out/'baseline.jsonl')
    print(len(calls),*[sum(x[k] for x in calls) for k in ('prompt','completion','ms')])


if __name__=='__main__':
    main()
