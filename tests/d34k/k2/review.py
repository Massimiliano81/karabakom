# SPDX-License-Identifier: Apache-2.0
"""Offline replay from tests/d34k unless explicitly authorized."""
import json, sys, time
from pathlib import Path
sys.path.insert(0,'k1b')
import run as r

log = Path('k2/reviews.jsonl')
live = '--authorized-live' in sys.argv
cache = {x['sha']:x for x in map(json.loads,log.read_text().splitlines())} if log.exists() else {}
if live:
    r.request()


def infer(fields, cat, ids, mode):
    request = json.loads(r.lab.request_body('B',fields,cat,ids))
    msg = request['messages'][0]
    if mode != 'A':
        msg['content'] = ('Check for conflict between name and description even if one exactly matches. '
                          'Abstain on inconsistent evidence. '+msg['content'])
    if mode == 'D':
        msg['content'] = ('Audit all proposed links together. Each sole option is provisional. '
                          'Confirm only supported meanings. '+msg['content'])
    body = json.dumps(request)
    sha = r.digest(body)
    if sha not in cache:
        if not live or len(cache)>=220:
            raise RuntimeError('missing evidence or budget exhausted')
        t = time.perf_counter()
        obj = r.request(body)
        row = dict(sha=sha,mode=mode,reg=fields[ids[0]]['reg'],ids=ids,
                   ms=round(1000*(time.perf_counter()-t),2),model=obj['model'],
                   prompt=obj['usage']['prompt_tokens'],completion=obj['usage']['completion_tokens'])
        try:
            choice, = obj['choices']
            if choice['finish_reason']!='stop':
                raise ValueError()
            answers = r.lab.parse(choice['message']['content'],'B',fields,ids)
            row.update(keys=[a['id'] for a in answers],status=[a['status'] for a in answers])
        except (ValueError,TypeError,LookupError):
            row.update(keys=['-']*len(ids),status=['invalid']*len(ids))
        with log.open('a') as out:
            print(json.dumps(row),file=out)
        cache[sha]=row
    row=cache[sha]
    assert row['model']==r.model and row['ids']==ids and row['mode']==mode
    for i,k in zip(ids,row['keys'],strict=True):
        assert k=='-' or k in fields[i]['pool']
    return row


def audit(fields,cat,base):
    review=[dict(f,pool=[k] if k!='-' else []) for f,k in zip(fields,base,strict=True)]
    for j in range(0,len(fields),3):
        ids=[i for i in range(j,j+3) if review[i]['pool']]
        if ids:
            yield infer(review,cat,ids,'D')


baseline=[r.alias.get(x['prediction'],'-') for x in r.lab.prior.read('k1b/details') if x['arm']=='B2']
if __name__=='__main__':
    print(len(list(audit(r.fixture(2),r.catalog,baseline))))
