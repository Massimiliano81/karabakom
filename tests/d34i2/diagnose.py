# SPDX-License-Identifier: Apache-2.0
"""Paired displacement, retrieval ceilings and technical negative controls."""
from collections import defaultdict
from rank import OLD, KS, ARMS, load, prior, save
from score import gate


def check():
    cases, concepts, _ = load('data')
    targets = {i:t for i,t in enumerate(cases) if t['registration']=='p0'}
    proposed = {i:t['expected'] for i,t in targets.items()}
    assert gate(targets,proposed,concepts)
    assert not gate(targets,{},concepts)
    for replacement in ['missing',proposed[1],proposed[4]]:
        assert not gate(targets,{**proposed,0:replacement},concepts)
    assert not gate(targets,{**proposed,1:proposed[2]},concepts)
    assert not gate({**targets,5:dict(targets[5],name='absent.value')},proposed,concepts)
    assert gate(targets,{**proposed,1:proposed[3]},concepts)  # admissible semantic error


def analyze(prefix,folder):
    cases, concepts, eng = load(folder)
    ranks = {(r['arm'],int(r['i'])):r for r in prior.read(prefix+'-rank')}
    losses = []
    summary = []
    for arm in ARMS:
        for k in (*KS,0):
            if k==0 and arm!='F':
                continue
            groups = defaultdict(list)
            for i,t in enumerate(cases):
                r = ranks[arm,i]
                if r['strong']!='-':
                    assert r['strong']==t['expected']
                    continue
                limit = k or (20 if int(r['expanded']) else 5)
                position = int(r['position'])
                gold = t['expected']
                hit = 0<position<=limit
                lexical = int(ranks['C',i]['position'])
                displaced = 0<lexical<=limit and not hit
                if gold!='-' and not hit:
                    losses.append(dict(arm=arm,k=k,i=i,reg=r['reg'],target=t['name'],
                        meaning=concepts[gold]['description'],position=position,lexical=lexical,
                        displaced=int(displaced),inference=r['context'],sector=t['domain'],
                        cause='not retrieved' if not position else 'below cutoff'))
                groups[r['split']].append((r['reg'],gold!='-',hit,displaced,
                                          limit==20 and not k,r['signal'],r['context']))
            for split,rows in groups.items():
                blocked = {x[0] for x in rows if not x[2]}
                regs = {t['registration'] for t in cases if t.get('split','legacy')==split}
                summary.append(dict(arm=arm,k=k,split=split,n=len(rows),
                    available=sum(x[1] for x in rows),hits=sum(x[2] for x in rows),
                    displaced=sum(x[3] for x in rows),expanded=sum(x[4] for x in rows),
                    contextMiss=sum(x[5]=='miss' for x in rows),
                    contextNone=sum(x[5]=='none' for x in rows),
                    multi=sum(',' in x[6] for x in rows),ceiling=len(regs-blocked)))
    save(prefix+'-losses',losses)
    save(prefix+'-ceilings',summary)


if __name__=='__main__':
    check()
    analyze('old',OLD)
    analyze('new','data')
