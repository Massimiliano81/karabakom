# SPDX-License-Identifier: Apache-2.0
"""Score captured answers, independently of retrieval and the model."""
from collections import Counter, defaultdict
from statistics import median
from time import perf_counter_ns
from math import ceil
import json
from pathlib import Path
from rank import OLD, load, prior, compatible, save


def gate(targets, proposals, concepts):
    if set(targets)!=set(proposals):
        return False
    for i,t in targets.items():
        key = proposals[i]
        if key not in concepts or not compatible(t,concepts[key]):
            return False
        if '.' in t['name']:
            parent = t['name'].rsplit('.',1)[0]
            if not any((p['reg'],p['name'],p['type'],p['role'])==
                       (t['reg'],parent,'object',t['role']) for p in targets.values()):
                return False
    return True


def stats(values):
    seq = sorted(values)
    return dict(n=len(seq),median=round(median(seq),4),
                p95=round(seq[ceil(.95*len(seq))-1],4),maximum=round(max(seq),4))


def evaluate(prefix):
    cases, concepts, eng = load(OLD if prefix=='old' else 'data')
    ranks = {(r['arm'],int(r['i'])):r for r in prior.read(prefix+'-rank')}
    calls = {r['tag']:r for r in map(json.loads,Path(prefix+'.jsonl').read_text().splitlines())
             if 'tag' in r}
    groups = defaultdict(list)
    for r in prior.read(prefix+'-decisions'):
        i = int(r['i'])
        groups[r['arm'],r['k'],cases[i].get('split','legacy'),r['reg']].append(r)
    perf = []
    times = defaultdict(dict)
    for r in prior.read(prefix+'-time'):
        times[r['run'],r['stage']][int(r['i'])] = int(r['ns'])/1e6
    for (run,stage),v in times.items():
        perf.append(dict(run=run,stage=stage,**stats(v.values())))
    for arm in sorted({tag.split('-')[0] for tag in calls}):
        perf.append(dict(run='live',stage=arm,**stats([r['ms'] for tag,r in calls.items()
                          if tag.startswith(arm+'-')])))
    regs, failures, validations = [], [], []
    totals = defaultdict(Counter)
    for (arm,k,split,reg),rows in groups.items():
        ids = [int(r['i']) for r in rows]
        assert sorted(ids)==[i for i,t in enumerate(cases) if t['registration']==reg]
        targets = {i:cases[i] for i in ids}
        choices = {int(r['i']):r['answer'] for r in rows}
        start = perf_counter_ns()
        eligible = gate(targets, choices, concepts)
        elapsed = (perf_counter_ns()-start)/1e6
        validations.append(elapsed)
        states = Counter()
        requests = {}
        for r,i in zip(rows,ids):
            t = cases[i]
            a = choices[i]
            rank = ranks[arm,i]
            state = r['state']
            why = ''
            if r['tag']!='english':
                call = calls[r['tag']]
                requests[r['tag']] = call
                if call['status']!='ok':
                    state = 'failed'
                else:
                    j = i # locate by batch order, including gaps for English decisions
                    batch = [int(x['i']) for x in rows if x['tag']==r['tag']]
                    why = call['answers'][batch.index(j)]['why']
            states[state]+=1
            if state not in ('correct','negative') or rank['signal']=='miss':
                reason = []
                if rank['signal']=='miss':
                    reason.append('sibling context misses sector')
                if t['expected']=='-':
                    reason.append('absent concept')
                elif r['tag']!='english' and not 0<int(rank['position'])<=int(r['size']):
                    reason.append('ranking cutoff')
                if state=='wrong':
                    reason.append('admissible distractor' if r['tag']!='english' else 'strong error')
                if state in ('miss','failed','invalid'):
                    reason.append(state)
                failures.append(dict(reg=reg,i=i,arm=arm,k=k,target=t['name'],text=t['description'],
                    domain=t['domain'],inferred=rank['context'],rank=rank['position'],size=r['size'],
                    intended=concepts.get(t['expected'],{}).get('description','-'),
                    selected=concepts.get(a,{}).get('description',a),cause=' + '.join(reason),why=why))
        summary = dict(n=len(rows),strong=sum(r['tag']=='english' for r in rows),
                       **{s:states[s] for s in 'correct wrong negative excluded miss invalid failed'.split()},
                       eligible=int(eligible),unsafe=int(eligible and states['wrong']>0),
                       requests=len(requests),prompt=sum(c['prompt_tokens'] for c in requests.values()),
                       generated=sum(c['completion_tokens'] for c in requests.values()))
        totals[arm,k,split].update(summary)
        inference = sum(c['ms'] for c in requests.values())
        estimate = inference+elapsed+sum(float(eng[i]['ms']) for i in ids)
        estimate += sum(times['2',stage][i] for stage in (arm,'infer') for i in ids
                        if eng[i]['selected']=='-')
        regs.append(dict(reg=reg,arm=arm,k=k,split=split,**summary,
                         gate_ms=elapsed,luna_ms=round(inference,2),sum_ms=round(estimate,3)))
    perf.append(dict(run='replay',stage='integrity',**stats(validations)))
    perf.append(dict(run='estimate',stage='registration',**stats([r['sum_ms'] for r in regs
                     if prefix=='old' or r['arm']=='F'])))
    save(prefix+'-performance',perf)
    save(prefix+'-registrations',regs)
    save(prefix+'-exceptions',failures)
    save(prefix+'-results',[dict(arm=a,k=k,split=s,**v) for (a,k,s),v in totals.items()])


if __name__=='__main__':
    evaluate('old')
    if Path('new-decisions.tsv').exists():
        evaluate('new')
