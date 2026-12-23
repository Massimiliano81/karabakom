# SPDX-License-Identifier: Apache-2.0
"""Only frozen synthetic diagnostics. Offline unless explicitly collecting."""
from rank import OLD, load, prior, compatible, save
from pathlib import Path
import hashlib
import http.client
import json
import socket
import sys
import time

PINS = {
    'new': ['2c60163df97863b330bb0cb1c3cb38dab358da65e82442355793320e72c53944',
            '3c156cf55e1bded71d741abdff8cbf54807012c467bb7903538119bb8fc7ef0f',
            '97ceab4b3e189e1bac7e69442f8cf07c177dc9f9e0566c4af75e4ccc389a29df'],
    'old': ['a8b58b66263fee6ae300b2b021dbb27789f4f1ad53050d8eeeafa4c6b51e0e05',
            'f0e307b35cc0d8a81e63469e300b437db95323a01a605d7544f8acf4e140b9e3',
            '0a992d9bdd369bdc4c342b492f476c6ef07760617e5edd28b281b8e5e741b482'],
}
prefix = sys.argv[1]
folder = OLD if prefix=='old' else 'data'
paths = [prefix+'-rank.tsv',folder+'/cases.tsv',folder+'/catalog.tsv']
if [prior.digest(p) for p in paths]!=PINS[prefix]:
    raise ValueError('input drift')
live = sys.argv[2:]==['collect']
log = Path(prefix+'.jsonl')
if live:
    # Worst case one request per field plus both ten-field grid probes.
    if len(prior.read(folder+'/cases'))+2*10*5>500:
        raise ValueError('unexpected benchmark')
    log.touch(exist_ok=False)
cache = [json.loads(line) for line in log.read_text(encoding='ascii').splitlines()]


sequence = iter(cache)


def ask(tag, targets):
    ids = [[c['id'] for c in t['candidates']] for t in targets]
    body = json.dumps(dict(model='qwen4',temperature=0,max_tokens=1024,stream=False,
        messages=[dict(role='user',content=prior.RULE+json.dumps(targets,sort_keys=True))],
        response_format=dict(type='json_object')))
    key = hashlib.sha256(body.encode()).hexdigest()
    if not live:
        if next(sequence)!={'start':tag}:
            raise ValueError('ledger order')
        row = next(sequence)
        if (row['tag']!=tag or row['model']!=prior.MODEL or
                row['status'] not in ('ok','invalid','truncated') or
                not 0<=row['completion_tokens']<=1024 or row['prompt_tokens']<1 or row['ms']<0):
            raise ValueError('ledger metadata')
        if row['hash']!=key:
            raise ValueError('prompt drift')
        if row['status']=='ok':
            prior.check(json.dumps({'answers':row['answers']}),ids,False)
        return row
    if {a[4][0] for a in socket.getaddrinfo(prior.HOST,8000)} != {prior.IP}:
        raise SystemExit('destination mismatch')
    conn = http.client.HTTPConnection(prior.IP,8000,timeout=45)
    row = dict(tag=tag,hash=key,status='transport',answers=[])
    with log.open('a',encoding='ascii') as f:
        print(json.dumps(dict(start=tag)),file=f,flush=True)
        start = time.perf_counter()
        try:
            conn.request('POST','/v1/chat/completions',body,
                {'Host':prior.HOST+':8000','Content-Type':'application/json','Connection':'close'})
            response = conn.getresponse()
            raw = response.read(65537)
            if response.status!=200 or len(raw)>65536:
                raise ValueError()
            obj = json.loads(raw,object_pairs_hook=prior.unique)
            if obj['model']!=prior.MODEL:
                raise SystemExit('model mismatch')
            row['model'] = prior.MODEL
            for field in ('prompt_tokens','completion_tokens'):
                n = obj['usage'][field]
                if type(n)!=int or n<0 or (field=='completion_tokens' and n>1024):
                    raise SystemExit('usage error')
                row[field]=n
            row['status']='invalid'
            choice,=obj['choices']
            if choice['finish_reason']=='stop':
                row['answers']=prior.check(choice['message']['content'],ids,False)
                row['status']='ok'
            else:
                row['status']='truncated'
        except (ValueError,TypeError,KeyError,IndexError,LookupError):
            if row['status']=='transport':
                raise
        finally:
            conn.close()
            row['ms']=round(1000*(time.perf_counter()-start),2)
            print(json.dumps(row),file=f)
    return row






def run(arm, k, registrations):
    cases, concepts, _ = load(folder)
    ranks = {int(r['i']):r for r in prior.read(prefix+'-rank') if r['arm']==arm}
    rows = []
    for reg in registrations:
        indices = [i for i,t in enumerate(cases) if t['registration']==reg]
        decisions = {}
        for op in sorted({cases[i]['reg'] for i in indices}):
            pending = [i for i in indices if cases[i]['reg']==op and ranks[i]['strong']=='-']
            for start in range(0,len(pending),6):
                batch = pending[start:start+6]
                targets = []
                for i in batch:
                    t = {field:cases[i][field] for field in ('name','description','role','type','dataset')}
                    limit = (20 if ranks[i]['expanded']=='1' else 5) if not k else k
                    t['candidates'] = [concepts[x] for x in ranks[i]['pool'].split(',')[:limit] if x]
                    targets.append(t)
                tag = f'{arm}-{k}-{batch[0]}'
                response = ask(tag,targets)
                print(tag,response['status'],flush=True)
                for j,i in enumerate(batch):
                    decisions[i] = (response['answers'][j]['id'] if response['status']=='ok'
                                    else response['status'],tag,len(targets[j]['candidates']))
        for i in indices:
            t = cases[i]
            a,tag,size = decisions.get(i,(ranks[i]['strong'],'english',0))
            gold = t['expected']
            pos = int(ranks[i]['position'])
            ok = a in concepts and compatible(t,concepts[a])
            state = ('correct' if a==gold else 'wrong') if ok else (
                'invalid' if a in concepts else 'negative' if gold=='-' else
                'excluded' if not 0<pos<=size else 'miss')
            if tag!='english' and a in ('invalid','truncated','transport'):
                state = 'failed'
            rows.append(dict(arm=arm,k=k,reg=reg,i=i,tag=tag,size=size,answer=a,
                             gold=gold,state=state))
    return rows


cases, _, _ = load(folder)
regs = list(dict.fromkeys(t['registration'] for t in cases))
if prefix=='old':
    result = run('E',16,regs)
else:
    result = run('F',0,regs)
    for size in (3,5,10,20,50):
        result.extend(run('E',size,['p5','p18']))
if next(sequence,None) is not None:
    raise ValueError('extra ledger rows')
save(prefix+'-decisions',result)


