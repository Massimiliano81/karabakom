# SPDX-License-Identifier: Apache-2.0
"""Paired alternatives. No expected values in detection or requests."""
import re
from review import r, infer, audit, baseline, json, time, Path


def independent():
    cases=r.load('k2/cases','3023583143454045f613272319e6144247f7dabbf4a8013876c17398be1d60c8')
    rows=r.load('k2/catalog','113c12c6d97d4844616646147a12a97633e5a82f9e26bb7fbcbe0130d5f93efa')
    decisions=r.load('k2/typed','7a2459b63cf7344c2cf531f09117d9a62571673d81ec76b9a9d5bc629ba8f20c')
    alias={x['id']:'c'+r.digest('K2/'+x['id'])[:8] for x in rows}
    cat={alias[x['id']]:x for x in rows}
    fields=[]
    for c,d in zip(cases,decisions[:len(cases)],strict=True):
        f={k:c[k] for k in ('dataset','reg','role','type','name','description')}
        fields.append(dict(f,provider='Synthetic',strong=alias.get(d['selected'],'-'),
                           pool=[alias[k] for k in d['pool'].split(',') if k]))
    return fields,cat,cases,alias,decisions


def words(s):
    return re.findall('[a-z0-9]+',re.sub('([a-z])([A-Z])',r'\1 \2',s).lower())


def compatible(f,c):
    return (f['role']=='CAPABILITY')==(c['role']=='CAPABILITY') and f['type']==c['type']


def signals(fields,cat):
    hard=set()
    watch={}
    for i,f in enumerate(fields):
        name,desc=words(f['name']),words(f['description'])
        if not desc:
            continue
        peers={k:c for k,c in cat.items() if compatible(f,c)}
        own=[k for k,c in peers.items() if words(c['label'])==name]
        if len(own)!=1:
            continue
        for k,c in peers.items():
            label=words(c['label'])
            if k in own:
                continue
            if desc==label:
                hard.add(i)
            if (desc in [label,words(c['description'])] or
                (set(name)&set(label) and (set(label)-set(name))&set(desc))):
                watch.setdefault(i,[own[0]]).append(k)
    return hard,watch


def assign(fields,calls):
    result=[f['strong'] for f in fields]
    for row in calls:
        for i,k in zip(row['ids'],row['keys'],strict=True):
            result[i]=k
    return result


def compare(fields,cat,frozen):
    if frozen:
        calls=[dict(x,keys=[r.alias.get(k,'-') for k in x['keys']])
               for x in map(json.loads,Path('k1b/calls.jsonl').read_text().splitlines())
               if x['mode']=='base' and x['n']==2 and x['arm']=='B']
    else:
        calls=[infer(fields,cat,[i for i in range(j,j+3) if fields[i]['pool']],'A')
               for j in range(0,len(fields),3)]
    base=assign(fields,calls)
    assert not frozen or base==baseline
    start=time.perf_counter()
    hard,watch=signals(fields,cat)
    def veto(values):
        return ['-' if i in hard or (k!='-' and not compatible(fields[i],cat[k])) else k
                for i,k in enumerate(values)]
    b=veto(base)
    local=time.perf_counter()-start
    changed=[dict(f,pool=watch[i][:10]) if i in watch and f['strong']!='-' else f
             for i,f in enumerate(fields)]
    selective=[]
    for row in calls:
        j=row['ids'][0]//3*3
        ids=[i for i in range(j,j+3) if changed[i]['pool']]
        selective.append(infer(changed,cat,ids,'C') if watch.keys()&set(ids) else row)
    c=assign(fields,selective)
    extra=list(audit(fields,cat,base))
    d=assign([dict(f,strong=k) for f,k in zip(fields,base)],extra)
    print('signal + veto seconds',local,'hard',sorted(hard),'watch',sorted(watch))
    return [(base,calls),(b,calls),(c,selective),(d,calls+extra),(veto(c),selective)]


if __name__=='__main__':
    for fields,cat,frozen in [(r.fixture(2),r.catalog,True),(*independent()[:2],False)]:
        print(len(signals(fields,cat)[1]))
