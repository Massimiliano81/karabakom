# SPDX-License-Identifier: Apache-2.0
"""Offline context sensitivity. Run python -B context.py from tests/d34i3."""
from collections import defaultdict, Counter
import sys
sys.path.insert(0, '../d34i2')
from rank import load, save, prepare, infer, rank, prior
from score import gate

cases, catalog, engine = load('../d34i2/data')
assert len(cases) == 365 and len(catalog) == 360
# Broad idealized declarations by capability block in the service specification.
phrases = [
    'Banking and financial services', 'Insurance and protection',
    'Manufacturing and industrial automation', 'Retail stores',
    'Online commerce', 'Healthcare facilities', 'Transport and logistics',
    'Energy utilities', 'Enterprise administration']
groups = {c['domain'] for c in catalog.values()}
assert all(len(prior.tokens(p) & groups) == 1 for p in phrases)

# Separate micro-providers with their own contract and synthetic oracle.
for n, (action, field, key, prop) in enumerate([
        ('reviewBorrowing', 'creditReference', 'k66994', 'k23774'),
        ('resolveClaim', 'claimNumber', 'k52468', 'k20854'),
        ('launchWorkOrder', 'jobReference', 'k13700', 'k15707'),
        ('authorizeExpense', 'employeeNumber', 'k25780', 'k99000'),
        ('takeInventory','storeNumber','k56109','k99422'),
        ('locateOrder','purchaseReference','k10560','k92696'),
        ('scheduleVisit','clinicianCode','k29450','k57870'),
        ('sendParcel','packageNumber','k34816','k38874')]):
    for name, role, kind, expected in [(action,'CAPABILITY','operation',key),
                                       (field,'PARAMETER','string',prop),
                                       ('clientNonce','PARAMETER','string','-' if n%2 else None)]:
        if expected:
            cases.append(dict(name=name, role=role, type=kind, description='',
                              registration=f'h{n}', reg=f'op{[0,4,8,32,12,18,20,24][n]}',
                              expected=expected, split='probe' if n<4 else 'external'))
            engine.append(dict(selected='-',retrieved='-'))


def experiment(label, active, arms):
    concepts = {k:v for k,v in catalog.items() if v['domain'] in active}
    if label=='skew':
        concepts = {k:v for k,v in concepts.items() if v['domain']=='banking' or any(
            x in v['description'] for x in ('approve expense','settle claim','release work order'))}
        assert len(concepts)==70
    index = prepare(concepts)
    totals = defaultdict(Counter)
    regs = defaultdict(dict)
    for i, t in enumerate(cases):
        if label != 'all' and t['split'] in ('probe','external'):
            continue
        peers = [j for j,s in enumerate(cases) if j!=i and s['registration']==t['registration']
                 and s['reg']==t['reg']]
        anchors = {engine[j]['selected'] for j in peers} & concepts.keys()
        auto = infer([cases[j] for j in peers], [concepts[a]['domain'] for a in anchors], index)
        for j in peers:
            pool = set(engine[j]['retrieved'].split(',')) - {'-'}
            if len(pool)==1:
                anchors.update(pool & concepts.keys())
        b = int(t['reg'][2:])//4
        p, q = phrases[b], phrases[(b+1)%len(phrases)]
        def context(text):
            return dict.fromkeys(prior.tokens(text) & active, 1)
        declared = context(p)
        # Relative prevalence of candidate groups. Never remove by guessed sector.
        freq = Counter(c['domain'] for c in concepts.values())
        composition = {g:n/max(freq.values()) for g,n in freq.items()}
        signals = dict(A={}, B=auto, C=composition, D=declared, E=auto | declared,
                       F=context(q), G=context(p+' and '+q), H=context('Business services'))
        strong = engine[i]['selected']
        for arm in arms:
            order, weak = rank(t,set(),concepts,index,signals[arm],anchors,'F')
            pick = strong if strong in concepts else '-' if weak else order[0]
            assert pick == '-' or pick in concepts
            gold = t['expected']
            position = order.index(gold)+1 if gold in order else 0
            for split in ([t['split'],'pooled'] if t['split'] not in ('probe','external') and label=='all'
                          else [t['split'] if t['split'] in ('probe','external') else 'pooled']):
                m = totals[split,arm]
                if gold!='-' and strong=='-':
                    m['n'] += 1
                    m['available'] += int(gold in concepts)
                    if 0 < position <= 10:
                        m['hits'] += 1
                        m['rr'] += 1/position
                m['negative' if pick=='-' and gold=='-' else 'abstain' if pick=='-'
                  else 'correct' if pick==gold else 'wrong'] += 1
                regs[split,arm,t['registration']][i] = pick
            details.append(dict(catalog=label,arm=arm,i=i,reg=t['registration'],rank=position,
                                answer=pick,gold=gold))
    for (split,arm,reg), choices in regs.items():
        targets = {i:cases[i] for i in choices}
        passes = gate(targets,choices,concepts)
        exact = all(choices[i]==t['expected'] for i,t in targets.items())
        negative = any(t['expected']=='-' for t in targets.values())
        m = totals[split,arm]
        m['complete' if passes and exact else 'unsafe' if passes else
          'triage' if negative else 'otherTriage'] += 1
        if not passes and any(t['expected'] not in concepts for t in targets.values()):
            m['requiredTriage'] += 1
    for (split,arm),m in totals.items():
        assert sum(m[k] for k in ('negative','abstain','correct','wrong')) == sum(
            t['split']==split or split=='pooled' and t['split'] not in ('probe','external') for t in cases)
        results.append(dict(catalog=label,arm=arm,split=split,concepts=len(concepts),
            recall=round(m['hits']/m['n'],4),mrr=round(m['rr']/m['n'],4),
            **{k:m[k] for k in ('n available hits correct wrong negative abstain complete '
                                'unsafe triage otherTriage requiredTriage').split()}))


results, details = [], []
experiment('all',groups,'ABCDEFGH')
for name in ['native','enterprise','banking','manufacturing','insurance','combined','skew']:
    scope = set() if name=='native' else {'enterprise'}
    scope.update({'banking','manufacturing','insurance'} if name in ('combined','skew') else {name} & groups)
    experiment(name,scope,'AC')
assert [r | dict(arm='A') for r in details if r['arm']=='H'] == [
    r for r in details if r['arm']=='A' and r['catalog']=='all']
baseline = {int(r['i']):int(r['position']) for r in prior.read('../d34i2/new-rank') if r['arm']=='F'}
assert all(r['rank']==baseline[r['i']] for r in details
           if r['arm']=='B' and r['i']<365)
save('context-summary',results)
save('context-detail',details)
