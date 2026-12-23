# SPDX-License-Identifier: Apache-2.0
"""From tests/d34k. Offline replay by default. Only synthetic reviewed fixtures."""
import csv
import json
from pathlib import Path
import sys
import tempfile
import time

sys.path.insert(0,'k2')
from compare import r, independent, words, compatible
from prepare import project, out

if not __debug__:
    raise SystemExit('assertions required')
live = '--live-k2b' in sys.argv
pins = dict(stress='9047b4b186ecfb27913a549d904a7ceff92ca302524dd4c8612aff23d7752df0',
            frozen='1bc28195032a7ba463dae23efeb5a0e5d5b33bdd8d497036b36b40c7c78c416c',
            pairs='a1957de910de8a640359a0ba5db06bf913ff4428b5b516b7c7f2ebc908019c36',
            new='5757f7f34b9cee4c8ff7bffc488ba41eec005f06c04cb73f76ff5ef490aac8a5')
assert r.digest((out/'benchmark.json').read_text(encoding='utf8')) == '943d7f66f8f61de8db0434abd3d4268a857a5c460010421c7fc071f5727581c6'
log = out/'calls.jsonl'


def read(path):
    return list(map(json.loads,path.read_text().splitlines())) if path.exists() else []


def table(path):
    with path.open(encoding='utf8') as stream:
        return list(csv.DictReader(stream,delimiter='\t'))


history = {x['sha']:x for x in read(Path('k2/reviews.jsonl')) if x['mode']=='A'}
for x in read(Path('k1b/calls.jsonl')):
    if x['mode']=='base' and x['arm']=='B' and x['n']==2:
        history[x['sha']] = dict(x,keys=[r.alias.get(k,'-') for k in x['keys']])
history.update({x['sha']:x for x in read(out/'baseline.jsonl')})
extra = out/'supplement.jsonl'
ledger = read(log)+read(extra)
saved = {x['key']:x for x in ledger if 'keys' in x}
attempts = sum('start' in x for x in ledger)


def load(dataset):
    meta = {}
    if dataset=='frozen':
        cases,cat,alias = r.cases,r.catalog,r.alias
    elif dataset in ('pairs','stress'):
        _,cat,cases,alias,_ = independent()
        if dataset=='stress':
            assert r.digest((out/'stress.py').read_text())=='9d6db36e968e6fc3790d29ee6b43d09d77328e47bd0d971294591b0aea0e3293'
            from stress import project_stress
            with tempfile.TemporaryDirectory() as work:
                project_stress(Path(work))
                cases = table(Path(work)/'cases.tsv')
    else:
        with tempfile.TemporaryDirectory() as work:
            project(Path(work))
            cases,rows = (table(Path(work)/f) for f in ('cases.tsv','catalog.tsv'))
        alias = {x['id']:'c'+r.digest('independent/'+x['id'])[:8] for x in rows}
        cat = {alias[x['id']]:x for x in rows}
        meta = {s['id']:s for s in json.loads((out/'benchmark.json').read_text(encoding='utf8'))['scenarios']}
    assert len(set(alias.values()))==len(alias)
    path = out/(dataset+'.tsv')
    assert r.digest(str([l.split()[:5] for l in path.read_text().splitlines()])) == pins[dataset]
    decisions = table(path)[-len(cases):]
    fields = []
    for c,d in zip(cases,decisions,strict=True):
        f = {k:c[k] for k in ('dataset','reg','role','type','name','description')}
        pool = [alias[k] for k in d['pool'].split(',') if k]
        strong = alias.get(d['selected'],'-')
        fields.append(dict(f,provider='Synthetic',strong=strong,pool=pool if strong=='-' else [],shadow=pool))
    return fields,cat,cases,alias,meta,decisions


def questionable(f,cat):
    # Rival evidence screens only. Never assert a conflict from a token.
    name,desc = set(words(f['name'])),set(words(f['description']))
    if not desc:
        return False
    for k in f['shadow']:
        c = cat[k]
        label = set(words(c['label']))
        if k!=f['strong'] and compatible(f,c) and label!=name and (
                (name & label and (label-name) & desc) or
                words(f['description']) in (words(c['label']),words(c['description']))):
            return True
    return False


warning = 'Check for conflict between name and description even if one exactly matches. Abstain on inconsistent evidence. '
context = ('For the listed targets only, compare what is measured with the definition. '
           'Consider scope, exceptions, time and conditions. An excluded item is not what is measured. '
           'Confirm compatible exclusions. Abstain if there is a real contradiction or insufficient evidence. '
           'Choose another allowed meaning only when unambiguously supported. Review targets: ')


def plan(fields,cat,j,arm,variant=''):
    batch = fields.copy()
    watch = []
    for i in range(j,j+3):
        f = fields[i]
        if arm!='B2' and questionable(f,cat):
            if f['strong']!='-':
                if f['strong'] not in f['shadow']:
                    continue
                pool = [f['strong']] if arm=='E1' else [k for k in f['shadow'] if compatible(f,cat[k])]
                batch[i] = dict(f,pool=pool)
            if batch[i]['pool']:
                watch.append(i)
    ids = [i for i in range(j,j+3) if batch[i]['pool']]
    if not ids:
        return batch,ids,watch,''
    if variant=='fields':
        ids.reverse()
    if variant in ('reverse','short'):
        for i in ids:
            pool = batch[i]['pool']
            batch[i] = dict(batch[i],pool=pool[::-1] if variant=='reverse' else pool[:3])
    body = json.loads(r.lab.request_body('B',batch,cat,ids))
    msg = body['messages'][0]
    if watch and variant!='neutral':
        prefix = context+','.join('t'+str(i) for i in watch)+'. ' if arm=='E3' else warning
        msg['content'] = prefix+msg['content']
    if variant=='noise':
        msg['content'] += ' The synthetic form is printed on white paper.'
    if variant=='synonym':
        msg['content'] = msg['content'].replace('Read a measured value','Fetch a measurement')
    return batch,ids,watch,json.dumps(body)


def call(dataset,reg,arm,batch,ids,body,variant=''):
    global attempts
    sha = r.digest(body)
    key = sha+('/repeat' if variant=='repeat' else '')
    row = history.get(key) or saved.get(key)
    if not row:
        if not live or attempts>=600 or (dataset in ('pairs','frozen') and arm=='B2'):
            raise RuntimeError((dataset,reg,arm,variant,'missing or budget'))
        with extra.open('a') as stream:
            print(json.dumps(dict(start=key)),file=stream,flush=True)
            attempts += 1
            start = time.perf_counter()
            obj = r.request(body)
            row = dict(key=key,reg=reg,arm=arm,variant=variant,ids=ids,model=obj['model'],
                       ms=round(1000*(time.perf_counter()-start),2),
                       prompt=obj['usage']['prompt_tokens'],completion=obj['usage']['completion_tokens'])
            try:
                choice, = obj['choices']
                if choice['finish_reason']!='stop':
                    raise ValueError()
                answers = r.lab.parse(choice['message']['content'],'B',batch,ids)
                row.update(keys=[a['id'] for a in answers],status=[a['status'] for a in answers])
            except (TypeError,LookupError,ValueError):
                row.update(keys=['-']*len(ids),status=['invalid']*len(ids))
            print(json.dumps(row),file=stream,flush=True)
            saved[key] = row
    assert row['ids']==ids and row['model']==r.model and 0<=row['completion']<=1024
    for i,k,status in zip(ids,row['keys'],row['status'],strict=True):
        assert k in batch[i]['pool'] if status=='MATCH' else k=='-'
    return row


def execute(dataset,split):
    fields,cat,cases,alias,meta,decisions = load(dataset)
    original = {v:k for k,v in alias.items()}
    for j in range(0,len(fields),3):
        reg = fields[j]['reg']
        info = meta.get(reg,{})
        if bool(info.get('holdout')) != (split=='holdout'):
            continue
        for arm in ('B2','E1','E2','E3'):
            variants = ['']
            if (arm,reg) in {('E1','r013'),('E2','x13'),('E1','z01'),
                             ('B2','M01'),('B2','B01'),('B2','I01')}:
                variants += ['repeat','reverse','fields']
            if dataset=='pairs' and arm=='E3' and reg in ('x1','x12','x13','x20'):
                variants += ['repeat','reverse','short','fields','noise','synonym','neutral']
            if dataset=='stress' and arm=='E3' and reg in ('z01','z12','z23'):
                variants += ['repeat','reverse','fields']
            for variant in variants:
                batch,ids,watch,body = plan(fields,cat,j,arm,variant)
                row = call(dataset,reg,arm,batch,ids,body,variant) if ids else {}
                selections = dict(zip(ids,row.get('keys',[])))
                for i in range(j,j+3):
                    c,d = cases[i],decisions[i]
                    k = selections.get(i,fields[i]['strong'])
                    if k!='-' and not compatible(fields[i],cat[k]):
                        k='-'
                    truth = c['expected']
                    conflict = (c.get('scenario') in ('conflict','incorrect description') and truth=='-'
                                if dataset=='frozen' else truth=='-' if dataset in ('pairs','stress')
                                else info['associations'][i-j].get('contradiction',False))
                    yield dict(dataset=dataset,split=split,domain=c['domain'],reg=reg,arm=arm,variant=variant,
                        protocol=c['dataset'],role=c['role'],name=c['name'],expected=truth,
                        selected=original.get(k,'-'),strong=d['selected'],conflict=conflict,
                        veto=d['outcome'].endswith('COMPETING_SEMANTIC_LABELS'),watch=i in watch,
                        pool=','.join(original[a] for a in batch[i]['pool']),
                        status=row['status'][ids.index(i)] if i in ids else 'local',
                        size=len(body),ms=row.get('ms',0),prompt=row.get('prompt',0),completion=row.get('completion',0))


if __name__=='__main__':
    assert len(set(sys.argv[1:]))==len(sys.argv)-1
    assert set(sys.argv[1:]) <= {*pins,'holdout','--live-k2b'}
    if live:
        r.request()
    for part in sys.argv[1:]:
        if part.startswith('--'):
            continue
        dataset = 'new' if part=='holdout' else part
        rows = list(execute(dataset,'holdout' if part=='holdout' else 'development'))
        with (out/(part+'-results.csv')).open('w',newline='',encoding='utf8') as stream:
            writer = csv.DictWriter(stream,fieldnames=rows[0])
            writer.writeheader()
            writer.writerows(rows)
        print(part,len(rows),attempts,flush=True)
