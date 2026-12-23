# SPDX-License-Identifier: Apache-2.0
"""Offline candidate experiment. Run in tests/d34i2 with assertions enabled."""
from collections import Counter, defaultdict
from pathlib import Path
from time import perf_counter_ns, process_time_ns
import csv
import math
import sys

sys.path.insert(1, str(Path(__file__).resolve().parents[1] / 'd34i'))
import campaign as prior

OLD = '../d34i1/expanded'
KS = (3, 5, 10, 20, 50)
ARMS = 'A B C D E F noGraph noContext noStructure noLex wrongContext'.split()


def save(path, rows):
    with open(path + '.tsv', 'w', newline='', encoding='utf8') as f:
        writer = csv.DictWriter(f, fieldnames=list(rows[0]), delimiter='\t', lineterminator='\n')
        writer.writeheader()
        writer.writerows(rows)


def compatible(t, c):
    return prior.compatible(dict(t, domain=c['domain']), c)


def load(folder):
    cases, catalog, engine = [prior.read(folder+'/'+x) for x in ('cases','catalog','engine')]
    english = [e for e in engine if e['strategy']=='A']
    assert [int(e['index']) for e in english] == list(range(len(cases)))
    concepts = {c['id']:c for c in catalog}
    assert len(concepts)==len(catalog)
    return cases, concepts, english


def prepare(concepts):
    terms = {k:prior.tokens(c['label']+' '+c['description']) for k,c in concepts.items()}
    freq = Counter(w for words in terms.values() for w in words)
    weights = {w:math.log((1+len(terms))/(1+n)) for w,n in freq.items()}
    parents = defaultdict(set)
    for k,c in concepts.items():
        parents[c['domain']].update(terms[k])
    return terms, weights, parents


def words(t):
    return prior.tokens(t['name']+' '+t['description'])


def infer(siblings, anchors, index):
    terms, weights, parents = index
    evidence = set().union(*map(words, siblings))
    # Split the credit of a term shared by several catalog groups.
    votes = Counter()
    for w in sorted(evidence & weights.keys()):
        groups = [g for g,v in parents.items() if w in v]
        for g in groups:
            votes[g] += weights[w]/len(groups)
    for g in set(anchors):
        votes[g] = max(votes[g], max(votes.values(), default=1))
    peak = max(votes.values(), default=0)
    return {g:s/peak for g,s in votes.items() if peak and s>=0.65*peak}


def rank(t, hits, concepts, index, context, anchors, arm, declared=None):
    terms, weights, parents = index
    if arm=='A':
        # Detached trace retains membership, not production ordering.
        return sorted(hits), False
    query = words(t)
    scores = {}
    local = {}
    for k,c in concepts.items():
        common = query & terms[k]
        ok = compatible(t,c)
        if arm=='B':
            scores[k] = (ok and declared==c['domain'], k in hits, len(common))
            continue
        if not ok and arm!='noStructure':
            continue
        base = sum(weights[w] for w in sorted(common))
        norm = sum(weights[w] for w in sorted(terms[k]))
        lexical = base/math.sqrt(norm or 1)
        if arm=='noLex':
            lexical = 0
        local[k] = lexical
        group = c['domain']
        signal = 0 if arm in ('C','noContext') else context.get(group,0)
        if arm=='wrongContext':
            signal = float(group==next((g for g in sorted(parents) if g not in context),None))
        # One hop through shared catalog parent, excluding this target's own terms.
        graph = 0
        if arm not in ('C','D','noGraph','wrongContext'):
            graph = max((len((terms[a]-query) & terms[k])/len(terms[a] or {0})
                         for a in anchors if concepts[a]['domain']==group), default=0)
        scores[k] = lexical + 0.6*max(signal,graph*2)
    order = sorted(scores,key=scores.get,reverse=True)
    if arm=='B':
        return order, False
    weak = len(order)<2 or scores[order[0]]-scores[order[1]]<0.25 or not local[order[0]]
    if arm=='F' and weak:
        # Keep two unboosted options in the first five on uncertain queries.
        order = list(dict.fromkeys(order[:3]+sorted(local,key=local.get,reverse=True)[:2]+order))
    return order, weak and arm=='F'


def experiment(folder, prefix):
    cases, concepts, english = load(folder)
    targets = [{k:t[k] for k in ('name','description','role','type')} for t in cases]
    rows = []
    times = []
    for run in range(3):
        def measure(stage, i, fn):
            cpu = process_time_ns()
            start = perf_counter_ns()
            value = fn()
            times.append(dict(run=run,stage=stage,i=i,ns=perf_counter_ns()-start,
                              cpu=process_time_ns()-cpu))
            return value
        index = measure('prepare',-1,lambda:prepare(concepts))
        for i,t in enumerate(targets):
            case = cases[i]
            sibling = [j for j,r in enumerate(cases) if j!=i and r['reg']==case['reg']
                       and r['registration']==case['registration']]
            anchors = {english[j]['selected'] for j in sibling} - {'-'}
            context = measure('infer',i,lambda:infer([targets[j] for j in sibling],
                              [concepts[a]['domain'] for a in anchors],index))
            # Include confident lexical neighbors as tentative graph seeds.
            for j in sibling:
                if english[j]['selected']=='-':
                    pool = set(english[j]['retrieved'].split(',')) - {'-'}
                    if len(pool)==1:
                        anchors.update(pool)
            hits = set(english[i]['retrieved'].split(',')) - {'-'}
            for arm in ARMS:
                order, expand = measure(arm,i,lambda:rank(t,hits,concepts,index,context,
                                         anchors,arm,case['domain'] if arm=='B' else None))
                if run:
                    continue
                gold = case['expected']
                pos = order.index(gold)+1 if gold in order else 0
                rows.append(dict(i=i,split=case.get('split','legacy'),reg=case['registration'],
                    arm=arm,gold=gold,strong=english[i]['selected'],position=pos,
                    expanded=int(expand),context=','.join(sorted(context)),
                    signal='none' if not context else 'hit' if case['domain'] in context else 'miss',
                    pool=','.join(order[:50])))
    save(prefix+'-rank',rows)
    save(prefix+'-time',times)
    matrix = []
    for split in sorted({r['split'] for r in rows}):
        for arm in ARMS:
            subset = [r for r in rows if r['split']==split and r['arm']==arm
                      and r['gold'] in concepts and r['strong']=='-']
            for k in KS:
                ranks = [r['position'] for r in subset if 0<r['position']<=k]
                matrix.append(dict(split=split,arm=arm,k=k,n=len(subset),found=len(ranks),
                    recall=round(len(ranks)/len(subset),4),
                    mrr=round(sum(1/x for x in ranks)/len(subset),4)))
    save(prefix+'-matrix',matrix)


if __name__=='__main__':
    experiment(OLD,'old')
    if Path('data/engine.tsv').exists():
        experiment('data','new')
