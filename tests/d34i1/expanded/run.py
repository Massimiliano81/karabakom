# SPDX-License-Identifier: Apache-2.0
"""One-shot diagnostic. Replay by default."""
import hashlib
import http.client
import json
from pathlib import Path
import socket
import sys
import time

sys.path.insert(0,str(Path('../../d34i').resolve()))
import campaign as prior

if (prior.digest('cases.tsv')!='f0e307b35cc0d8a81e63469e300b437db95323a01a605d7544f8acf4e140b9e3'
    or prior.digest('catalog.tsv')!='0a992d9bdd369bdc4c342b492f476c6ef07760617e5edd28b281b8e5e741b482'):
    raise ValueError('fixture drift')
cases = prior.read('cases')
catalog = prior.read('catalog')
engine = {int(r['index']):r for r in prior.read('engine') if r['strategy']=='A'}
structured = 'structured' in sys.argv[1:]
log = Path('structured.jsonl' if structured else 'live.jsonl')
live = sys.argv[1:] in (['collect'],['collect','structured'])
if live:
    log.touch(exist_ok=False)
cache = [json.loads(line) for line in log.read_text(encoding='ascii').splitlines()]


def ask(tag, targets):
    ids = [[c['id'] for c in t['candidates']] for t in targets]
    body = json.dumps(dict(model='qwen4',temperature=0,max_tokens=1024,stream=False,
        messages=[dict(role='user',content=prior.RULE+json.dumps(targets,sort_keys=True))],
        response_format=dict(type='json_object')))
    key = hashlib.sha256(body.encode()).hexdigest()
    if not live:
        row, = [r for r in cache if r.get('tag')==tag]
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


responses = {}
tags = []
for op in sorted({t['reg'] for t in cases}):
    targets = []
    for i,t in enumerate(cases):
        if t['reg']!=op or engine[i]['selected']!='-':
            continue
        target = {k:t[k] for k in ('role','type','domain','name','description','dataset')}
        words = prior.tokens(t['name']+' '+t['description'])
        def rank(c):
            overlap = words & prior.tokens(c['label']+' '+c['description'])
            return (structured and prior.compatible(t,c),c['id'] in engine[i]['retrieved'].split(','),len(overlap))
        target['candidates'] = sorted(catalog,key=rank,reverse=True)[:16]
        targets.append(target)
    if targets:
        row = ask(op,targets)
        tags.append(op)
        answers = iter(row["answers"])
        unresolved = iter(targets)
        for i,t in enumerate(cases):
            if t["reg"]==op and engine[i]["selected"]=="-":
                responses[i] = (next(unresolved)["candidates"],next(answers,{}).get("id","-"))
        print(op,row['status'],row['ms'],flush=True)


if not live:
    import csv
    from collections import Counter, defaultdict
    from statistics import median

    rows = cache[1::2]
    assert cache[::2]==[dict(start=tag) for tag in tags]
    assert [r['tag'] for r in rows]==tags
    assert all(r['model']==prior.MODEL and 0<=r['completion_tokens']<=1024
               and r['prompt_tokens']>0 and r['status']=='ok' for r in rows)
    print(sum(r['prompt_tokens'] for r in rows),sum(r['completion_tokens'] for r in rows),
          sum(r['ms'] for r in rows),median(r['ms'] for r in rows),max(r['ms'] for r in rows))
    lookup = {c['id']:c for c in catalog}
    assert len(lookup)==len(catalog)
    counts = Counter()
    groups = defaultdict(list)
    with log.with_suffix('.tsv').open('w',encoding='ascii',newline='') as f:
        writer=csv.writer(f,delimiter='\t',lineterminator='\n')
        writer.writerow(['index','registration','operation','pool','answer','expected','state','miss'])
        for i,t in enumerate(cases):
            pool,answer = responses.get(i,([],engine[i]['selected']))
            keys = [c['id'] for c in pool]
            expected = t['expected']
            missing = i in responses and expected!='-' and expected not in keys
            if missing:
                counts['retrieval']+=1
            if answer not in lookup:
                state = 'abstain' if expected=='-' else 'unresolved'
            elif not prior.compatible(t,lookup[answer]):
                state = 'invalid'
            else:
                state = 'correct' if answer==expected else 'wrong'
            if expected!='-' and not missing and state!='correct':
                counts['classification']+=1
            counts[state]+=1
            groups[t['registration']].append(state)
            writer.writerow([i,t['registration'],t['reg'],','.join(keys),answer,expected,state,missing])
    for reg,states in groups.items():
        valid = sum(s in ('correct','wrong') for s in states)
        counts['complete' if valid==len(states) else 'partial' if valid else 'empty']+=1
        if valid==len(states):
            print(reg,states)
    print(counts)
