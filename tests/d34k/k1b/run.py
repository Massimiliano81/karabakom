# SPDX-License-Identifier: Apache-2.0
"""Run from tests/d34k. Offline by default. Live use requires separate authorization."""
import csv
import hashlib
import http.client
import json
from pathlib import Path
import socket
import sys
import time

sys.path.insert(0, '../d34i4')
import lab

root = Path('k1b')
host, ip, model = 'luna.valuecube.com', '192.168.31.91', 'RadixArk/Qwen4-35B-A3B-NVFP4'
prefix = f'custom http://{host}:8000/v1 qwen4 private '
grant = prefix + f'dns:{ip}/32 - qwen4 none max_tokens allow={model}'


def request(body=None):
    lines = (Path.home()/'Karabakom-G1-Policy/grants').read_text().splitlines()
    if [x for x in lines if x.startswith(prefix)] != [grant] or {
            a[4][0] for a in socket.getaddrinfo(host,8000)} != {ip}:
        raise RuntimeError('grant or DNS mismatch')
    conn = http.client.HTTPConnection(ip,8000,timeout=180)
    try:
        conn.connect()
        if conn.sock.getpeername() != (ip,8000):
            raise RuntimeError('peer mismatch')
        headers = {'Host':host+':8000','Connection':'close','Content-Type':'application/json'}
        if body is None:
            conn.request('GET','/v1/models',headers=headers)
        else:
            conn.request('POST','/v1/chat/completions',body,headers)
        response = conn.getresponse()
        raw = response.read(65537)
        if response.status != 200 or len(raw)>65536:
            raise RuntimeError('response rejected')
        obj = json.loads(raw,object_pairs_hook=lab.prior.unique)
        if body is None:
            if sum(m['id']=='qwen4' for m in obj['data'])!=1:
                raise RuntimeError('model missing')
        elif obj['model'] != model:
            raise RuntimeError('model mismatch')
        return obj
    finally:
        conn.close()


def load(name, pin):
    path = Path(name+'.tsv')
    if lab.prior.digest(str(path))!=pin:
        raise RuntimeError('input drift')
    return lab.prior.read(name)


cases = load('cases','56e0a6d8cab654097986ace1dd65dcfa0d194688a5d4b272ae058b15034d8fda')
cat = load('catalog','8c12415256a959d5f961113f9ce8c81fca565e42c615119b7c7e178e145d73fb')
pools = [load('decisions','bcc4f9dadbf35fa37e5c3cc72aa593e5d988af9f31a4b5ab97147801a6c053a7'),
         load('typed','05d6ba1a134e34d6b3ace583d92b2a48a5988a5b5bf908be29f21a9fc9d850aa')]
digest = lambda x: hashlib.sha256(x.encode()).hexdigest()
original = {'c'+digest('K1B/'+r['id'])[:8]:r.pop('id') for r in cat}
alias = {v:k for k,v in original.items()}
catalog = dict(zip(original,cat,strict=True))


def fixture(n, reverse=False):
    fields = []
    for c,d in zip(cases,pools[n-1][:300],strict=True):
        pool = [alias[k] for k in d['pool'].split(',') if k]
        field = {k:c[k] for k in ('dataset','reg','role','type','name','description')}
        fields.append(dict(field,provider='Synthetic',strong=alias.get(d['selected'],'-'),
                           pool=pool[::-1] if reverse else pool))
    return fields


def campaign(live):
    start = time.perf_counter()
    path = root/'calls.jsonl'
    if live:
        request()
        log = path.open('x')
    else:
        saved = iter(map(json.loads,path.read_text().splitlines()))
    count = 0

    def call(n,arm,ids,mode):
        nonlocal count
        fields = fixture(n,mode=='reverse')
        body = lab.request_body(arm,fields,catalog,ids)
        row = dict(n=n,arm=arm,ids=ids,mode=mode,sha=digest(body))
        count += 1
        if count>400:
            raise RuntimeError('budget')
        if not live:
            record = next(saved)
            assert row.items() <= record.items()
            assert record['model']==model
            for i,k in zip(ids,record['keys'],strict=True):
                assert k=='-' or alias[k] in fields[i]['pool']
            return record
        tick = time.perf_counter()
        obj = request(body)
        usage = obj['usage']
        row.update(model=obj['model'],ms=round(1000*(time.perf_counter()-tick),2),
                   prompt=usage['prompt_tokens'],completion=usage['completion_tokens'])
        if not 0<=row['completion']<=1024 or row['prompt']<0:
            raise ValueError('usage')
        try:
            choice, = obj['choices']
            if choice['finish_reason']!='stop':
                raise ValueError()
            answers = lab.parse(choice['message']['content'],arm,fields,ids)
            row.update(status=[a['status'] for a in answers],keys=[original.get(a['id'],'-') for a in answers])
        except (TypeError,LookupError,ValueError):
            row.update(status=['invalid']*len(ids),keys=['-']*len(ids))
        row['elapsed'] = round(time.perf_counter()-start,3)
        print(json.dumps(row),file=log,flush=True)
        return row

    for mode in ('base','repeat','reverse'):
        for j in range(100):
            if mode!='base' and j not in (1,3,7,9,12,22,47,68,81,99):
                continue
            for n in (1,2) if j%2==0 else (2,1):
                ids = [i for i in range(3*j,3*j+3) if pools[n-1][i]['pool']]
                for arm in 'BR':
                    if ids:
                        r = call(n,arm,ids,mode)
                        ids = [i for i,s in zip(ids,r['status'],strict=True) if s not in ('MATCH','invalid')]
    if live:
        log.close()
    else:
        assert next(saved,None) is None
    print(count)


if __name__=='__main__':
    campaign(sys.argv[1:]==['--authorized-live'])
