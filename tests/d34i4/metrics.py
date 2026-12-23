# SPDX-License-Identifier: Apache-2.0
"""Offline scoring. Run from tests/d34i4 after lab replay with assertions enabled."""
from collections import Counter, defaultdict
from itertools import combinations
from pathlib import Path
from statistics import median
import csv
import json
import math
import re

import lab


def write(name, rows):
    with open(name + '.tsv', 'w', newline='', encoding='utf8') as f:
        writer = csv.DictWriter(f, fieldnames=list(rows[0]), delimiter='\t', lineterminator='\n')
        writer.writeheader()
        writer.writerows(rows)


def historical():
    tags = defaultdict(list)
    with open('../d34i2/new-decisions.tsv', encoding='utf8') as f:
        for d in csv.DictReader(f, delimiter='\t'):
            if d['arm'] == 'F' and d['tag'] != 'english':
                tags[d['tag']].append(int(d['i']))
    calls = []
    for line in Path('../d34i2/new.jsonl').read_text(encoding='ascii').splitlines():
        c = json.loads(line)
        if c.get('tag') in tags:
            for a in c['answers']:
                if a['id'] in ('-', 'ambiguous', 'insufficient'):
                    a['status'], a['id'] = a['id'], '-'
            calls.append(dict(c, indices=tags.pop(c['tag'])))
    assert not tags and len(calls) == 69
    return calls


def performance(calls):
    times = sorted(c['ms'] for c in calls)
    tokens = [sum(c.get(k, 0) or 0 for c in calls) for k in ('prompt_tokens', 'completion_tokens')]
    return dict(requests=len(calls), successful=sum(c['status']=='ok' for c in calls),
                timeout=sum(c['status']=='timeout' for c in calls),
                invalid=sum(c['status'] in ('invalid','truncated') for c in calls),
                second=sum(c.get('arm')=='R' for c in calls),
                prompt=tokens[0], generated=tokens[1], tokens=sum(tokens),
                unmetered=sum(not c.get('prompt_tokens') for c in calls),
                attempted=sum(len(c['indices']) for c in calls),
                returned=sum(len(c['answers']) for c in calls if c['status']=='ok'),
                medianMs=round(median(times),2) if times else 0,
                p95Ms=times[math.ceil(.95*len(times))-1] if times else 0,
                maxMs=max(times,default=0), serialMs=round(sum(times),2))


def classify(t, catalog, answer):
    gold = t['expected']
    if t['strong'] != '-':
        assert answer is None and t['strong'] == gold and lab.compatible(t, catalog[gold])
        return 'det'
    if answer is None:
        return 'failed'
    k = answer['id']
    if k == '-':
        return 'abstainCorrect' if gold == '-' else 'abstainMiss'
    if k not in t['pool'] or k not in catalog or not lab.compatible(t, catalog[k]):
        return 'rejected'
    return 'ai' if k == gold else 'wrong'


def scalar(t):
    return t['role']=='OUTPUT' and t['type']!='object'


def facets(t):
    yield t['role']
    if scalar(t):
        yield 'scalar'
        yield 'scalar-' + t['type']
        yield 'leaf' if '.' in t['name'] else 'primitive'
    if re.search(r'(?:Id|ID|_id|^id)$', t['name']):
        yield 'idSpelling'


def signal(t, selected, expected):
    if selected is None or not lab.compatible(t, selected):
        return 'technical conflict'
    if expected is None:
        return 'negative, inspect conflict, ambiguity or absence'
    if selected['label'] == expected['label']:
        return 'same label, inspect operation'
    return 'compare definition against operation and field'


def agree(left, right):
    if not left or not right:
        return None
    if left['id'] == right['id']:
        return dict(left,why=left['why']+' / '+right['why'])
    return dict(id='-',why='No agreement')


def score(split, arm, fields, catalog, calls, reference, tables):
    header = dict(split=split, arm=arm)
    groups = defaultdict(list)
    requests = defaultdict(list)
    by_index = {}
    seen = defaultdict(set)
    for i,t in enumerate(fields):
        groups[t['registration']].append(i)
    for c in calls:
        ids = c['indices']
        op, = {fields[i]['reg'] for i in ids}
        reg, = {fields[i]['registration'] for i in ids}
        requests[reg].append(c)
        answers = c['answers'] if c['status']=='ok' else [None]*len(ids)
        for i,a in zip(ids,answers,strict=True):
            assert fields[i]['strong']=='-'
            source = c.get('arm',arm)
            assert source not in seen[i]
            seen[i].add(source)
            if source=='R':
                assert seen[i]=={'B','R'} and by_index[i] and by_index[i]['id']=='-'
            if arm=='G' and source=='E':
                a = agree(by_index.get(i),a)
            by_index[i] = a
    registers, details, included = [], defaultdict(Counter), []
    for reg, indices in groups.items():
        if any(fields[i]['strong']=='-' and i not in by_index for i in indices):
            continue
        if arm=='G' and any(seen[i]!={'B','E'} for i in indices if fields[i]['strong']=='-'):
            continue
        if arm=='F' and any(seen[i]=={'B'} and by_index[i] and by_index[i]['id']=='-' for i in indices):
            continue
        included.extend(requests[reg])
        state = {i:classify(fields[i],catalog,by_index.get(i)) for i in indices}
        counts = Counter(state.values())
        correct = {i for i in indices if state[i] in ('det','ai')}
        assigned = correct | {i for i in indices if state[i]=='wrong'}
        unresolved = set(indices)-assigned
        intended = all(fields[i]['expected']!='-' for i in indices)
        route = 'Triage' if unresolved else 'Approvals'
        bad = set(indices)-correct
        properties = sum(fields[i]['role']!='CAPABILITY' for i in unresolved)
        ops = sorted({fields[i]['reg'] for i in indices})
        result = dict(**header, reg=reg, targets=len(indices), capabilities=len(ops),
                      **{k:counts[k] for k in 'det ai wrong abstainCorrect abstainMiss failed rejected'.split()},
                      unresolved=len(unresolved), intended=int(intended), route=route,
                      correctComplete=int(not bad), wrongComplete=int(not unresolved and bool(bad)),
                      correctTriage=int(bool(unresolved) and not intended),
                      falseTriage=int(bool(unresolved) and intended),
                      oneProperty=int(properties==1 and len(unresolved)==1),
                      multipleProperties=int(properties>1),
                      onePlusCapability=int(properties==1 and len(unresolved)>1),
                      oneRepair=int(sum(fields[i]['role']!='CAPABILITY' for i in bad)==1),
                      multiRepair=int(sum(fields[i]['role']!='CAPABILITY' for i in bad)>1),
                      capabilityOnly=int(bool(unresolved) and properties==0),
                      gaps=','.join(map(str,sorted(unresolved))), **performance(requests[reg]))
        registers.append(result)
        tables['registrations'].append(result)
        for op in ops:
            subset = [i for i in indices if fields[i]['reg']==op]
            used = Counter(by_index[i]['id'] if fields[i]['strong']=='-' else fields[i]['strong']
                           for i in subset if i in assigned)
            tables['operations'].append(dict(**header,reg=reg,op=op,targets=len(subset),
                correct=sum(i in correct for i in subset), duplicateIds=sum(n>1 for n in used.values()),
                **performance([c for c in requests[reg] if fields[c['indices'][0]]['reg']==op])))
        for i in indices:
            t = fields[i]
            a = by_index.get(i) or {}
            tables['assignments'].append(dict(**header,reg=reg,op=t['reg'],i=i,
                role=t['role'],name=t['name'],type=t['type'],expected=t['expected'],
                assigned=a.get('id',t['strong']),state=state[i]))
            for facet in facets(t):
                d = details[facet]
                d['targets'] += 1
                d['positive'] += t['expected']!='-'
                d[state[i]] += 1
                if i in reference:
                    d['paired'] += 1
                    d['recovered'] += i in correct and not reference[i]
                    d['lost'] += i not in correct and reference[i]
            if arm=='A':
                reference[i] = i in correct
            if state[i] in ('wrong','rejected'):
                selected = catalog.get(a['id'])
                expected = catalog.get(t['expected'])
                operation, = [fields[j] for j in indices if fields[j]['reg']==t['reg']
                              and fields[j]['role']=='CAPABILITY']
                repeated = [str(j) for j in assigned if j!=i and fields[j]['reg']==t['reg']
                            and (by_index.get(j) or {}).get('id',fields[j]['strong'])==a['id']]
                tables['errors'].append(dict(**header,reg=reg,i=i,op=t['reg'],
                    purpose=operation['name']+' / '+operation['description'],
                    name=t['name'],description=t['description'],expected=t['expected'],
                    intended=(expected or {}).get('description','-'),choice=a['id'],
                    selected=(selected or {}).get('description','-'),integrity=state[i]!='rejected',
                    route=route,reusedAt=','.join(sorted(repeated)),
                    visible='technical contradiction' if state[i]=='rejected' else
                            'repeated ID, verify both roles' if repeated else 'manual scope check required',
                    review=signal(t,selected,expected),
                    evidence=json.dumps(a['why'],ensure_ascii=True)))
    if not registers:
        return
    totals = {k:sum(r[k] for r in registers) for k in registers[0]
              if type(registers[0][k])==int and k not in performance([])}
    assert totals['targets']==sum(totals[k] for k in ('det','ai','wrong','unresolved'))
    assert len(registers)==sum(totals[k] for k in ('correctComplete','wrongComplete','correctTriage','falseTriage'))
    if split=='original' and arm=='A':
        assert [totals[k] for k in 'targets det ai wrong unresolved intended correctComplete correctTriage'.split()]==[365,60,199,4,102,27,3,5]
    tables['summary'].append(dict(**header,regs=len(registers),**totals,**performance(included),
        requestsPerReg=round(len(included)/len(registers),2),
        requestsPerOp=round(len(included)/totals['capabilities'],2),
        medianRegMs=round(median(r['serialMs'] for r in registers),2)))
    for facet,d in sorted(details.items()):
        keys = 'targets positive det ai wrong abstainCorrect abstainMiss failed rejected paired recovered lost'
        tables['facets'].append(dict(**header,facet=facet,**{k:d[k] for k in keys.split()}))


def paired(tables):
    states = defaultdict(lambda: defaultdict(dict))
    for r in tables['assignments']:
        states[r['split']][r['arm']][r['i']] = r
    for split,arms in sorted(states.items()):
        fields,_ = lab.data(split)
        for left,right in combinations(sorted(arms),2):
            before,after = arms[left],arms[right]
            both = before.keys() & after.keys()
            if not both:
                continue
            good = {'det','ai'}
            gained = {i for i in both if before[i]['state'] not in good and after[i]['state'] in good}
            lost = {i for i in both if before[i]['state'] in good and after[i]['state'] not in good}
            offered = {i for i in gained if before[i]['state']=='abstainMiss'
                       and fields[i]['expected'] in fields[i]['pool']}
            regs = {before[i]['reg'] for i in both}
            def qualified(rows):
                return regs - {rows[i]['reg'] for i in both if rows[i]['state'] not in good}
            def wrong(rows):
                return {i for i in both if rows[i]['state']=='wrong'}
            tables['paired'].append(dict(split=split,before=left,after=right,
                registrations=len(regs),targets=len(both),gained=len(gained),lost=len(lost),
                scalarGained=sum(scalar(fields[i]) for i in gained),
                scalarLost=sum(scalar(fields[i]) for i in lost),
                declinedRecovered=len(offered),
                firstRecovered=sum(fields[i]['pool'][0]==fields[i]['expected'] for i in offered),
                scalarDeclinedRecovered=sum(scalar(fields[i]) for i in offered),
                newErrors=len(wrong(after)-wrong(before)),removedErrors=len(wrong(before)-wrong(after)),
                gainedRegs=','.join(sorted(qualified(after)-qualified(before))) or '-',
                lostRegs=','.join(sorted(qualified(before)-qualified(after))) or '-'))


def main():
    if not __debug__:
        raise RuntimeError('Assertions required')
    tables = defaultdict(list)
    experiments = defaultdict(list)
    experiments['original','A'] = historical()
    live = lab.rows()
    tables['consumption'].append(dict(split='all',arm='live',**performance(live)))
    for c in live:
        experiments[c['split'],c['arm']].append(c)
    for (split,arm),calls in sorted(experiments.items()):
        if (split,arm)!=('original','A'):
            tables['consumption'].append(dict(split=split,arm=arm,**performance(calls)))
    for split in {c['split'] for c in live}:
        if (split,'B') in experiments:
            experiments[split,'F'] = experiments[split,'B'] + experiments.pop((split,'R'),[])
            experiments[split,'G'] = experiments[split,'B'] + experiments.get((split,'E'),[])
    reference = defaultdict(dict)
    for (split,arm),calls in sorted(experiments.items()):
        score(split,arm,*lab.data(split),calls,reference[split],tables)
    paired(tables)
    for name,rows in tables.items():
        write(name,rows)


if __name__ == '__main__':
    main()
