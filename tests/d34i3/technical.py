# SPDX-License-Identifier: Apache-2.0
"""I.3 synthetic batch diagnostics. Run from tests/d34i2 with assertions."""
import hashlib
import http.client
import json
from pathlib import Path
import socket
import sys
import time

sys.path.insert(0, '.')
from rank import OLD, load, prior

pins = {
    'F-0-149': '028e1c3b1865aed4207dae3fb7548e48181e3a7d910facf03f2698a9dcbe4398',
    'F-0-341': '24c230cfccfc795687a4603dc328ac724c3e9f77cb47525bf919d5aad222dda7',
    'E-50-57': '024c97dd7f7635fc2c10e7e230f2e88df2d0dfc9dac8967b4f4b6a969dd2ceb6',
    'E-16-4': 'c16a20b0cf6955b1122d08f78ae83fbb00c64d206256fc6cdb6fe53f8a79a82f',
    'E-16-41': 'b30223dfedf877a710f491cc3e00f54c01fd0f1c6f0f5682b8858e69861a665a',
}


def body(ts, compact):
    data = json.dumps(ts, sort_keys=True, separators=(',', ':') if compact else None)
    return json.dumps(dict(model='qwen4', temperature=0, max_tokens=1024, stream=False,
        messages=[dict(role='user', content=prior.RULE+data)], response_format=dict(type='json_object')))


def digest(s):
    return hashlib.sha256(s.encode()).hexdigest()


def batches():
    for prefix, folder in [('new','data'), ('old', OLD)]:
        cases, concepts, _ = load(folder)
        ranks = {(r['arm'],r['i']): r for r in prior.read(prefix+'-rank')}
        decisions = prior.read(prefix+'-decisions')
        for rec in map(json.loads, Path(prefix+'.jsonl').read_text().splitlines()):
            if 'status' not in rec or rec['status']=='ok':
                continue
            tag = rec['tag']
            ds = [d for d in decisions if d['tag']==tag]
            ts = []
            for d in ds:
                case = cases[int(d['i'])]
                t = {k: case[k] for k in ('name','description','role','type','dataset')}
                pool = ranks[d['arm'],d['i']]['pool'].split(',')[:int(d['size'])]
                t['candidates'] = [concepts[x] for x in pool if x]
                ts.append(t)
            assert digest(body(ts,False)) == rec['hash'] == pins[tag], tag
            yield tag, ds, ts


def collect(payload, ids):
    if {a[4][0] for a in socket.getaddrinfo(prior.HOST,8000)} != {prior.IP}:
        raise SystemExit('destination mismatch')
    conn = http.client.HTTPConnection(prior.IP,8000,timeout=45)
    start = time.perf_counter()
    try:
        conn.request('POST','/v1/chat/completions',payload,
            {'Host':prior.HOST+':8000','Content-Type':'application/json','Connection':'close'})
        response = conn.getresponse()
        raw = response.read(65537)
        assert response.status==200 and len(raw)<=65536
        obj = json.loads(raw,object_pairs_hook=prior.unique)
    finally:
        conn.close()
    assert obj['model']==prior.MODEL
    choice, = obj['choices']
    msg = choice['message']
    row = dict(model=obj['model'], ms=round(1000*(time.perf_counter()-start)),
               prompt=obj['usage']['prompt_tokens'], generated=obj['usage']['completion_tokens'],
               reasoning=bool(msg.get('reasoning') or msg.get('reasoning_content')), answers=[])
    if choice['finish_reason']!='stop':
        return dict(row,status='nonstop')
    try:
        answers = prior.check(msg.get('content'),ids,False)
        return dict(row,status='ok', answers=[a['id'] for a in answers])
    except json.JSONDecodeError:
        return dict(row,status='json')
    except LookupError:
        return dict(row,status='membership')
    except (TypeError, ValueError):
        return dict(row,status='schema')


def jobs():
    for tag, ds, ts in batches():
        for arm in ('repeat','adaptive','single'):
            i = 0
            while i<len(ts):
                n = len(ts) if arm=='repeat' else 1
                if arm=='adaptive' and i+1<len(ts) and sum(len(t['candidates']) for t in ts[i:i+2])<=32:
                    n = 2
                yield tag, arm, ds[i:i+n], ts[i:i+n]
                i += n


if not __debug__:
    raise SystemExit('assertions required')
plan = list(jobs())
assert len(plan)<=50 and {x[0] for x in plan}==set(pins)
log = Path('../d34i3/technical.jsonl')
live = sys.argv[1:]==['collect']
if live:
    log.touch(exist_ok=False)
cache = iter(map(json.loads,log.read_text().splitlines()))
for tag, arm, ds, ts in plan:
    ids = [[c['id'] for c in t['candidates']] for t in ts]
    payload = body(ts,arm=='adaptive')
    meta = dict(tag=tag,arm=arm,indices=[int(d['i']) for d in ds],hash=digest(payload))
    if live:
        with log.open('a') as f:
            print(json.dumps(meta),file=f,flush=True)
            row = collect(payload,ids)
            print(json.dumps(row),file=f)
    else:
        assert meta==next(cache)
        row = next(cache)
    assert row['model']==prior.MODEL and 0<=row['generated']<=1024 and row['prompt']>0
    if row['status']=='ok':
        prior.check(json.dumps(dict(answers=[dict(id=x,why='redacted') for x in row['answers']])),ids,False)
    else:
        assert not row['answers']
    print(tag,arm,row['status'],row['answers'],[d['gold'] for d in ds],flush=True)
assert next(cache,None) is None
