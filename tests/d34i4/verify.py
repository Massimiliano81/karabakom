# SPDX-License-Identifier: Apache-2.0
"""Offline verification of all experimental calls and decision inputs."""
from collections import defaultdict
import hashlib
import json
import sys

import lab


def verify(final):
    ledger = lab.ledger()
    if not final and len(ledger)%2:
        ledger.pop()
    assert len(ledger)%2 == 0 and len(ledger)<=1500
    fixtures = {s:lab.data(s) for s in ('original','dev','val','blind')}
    seen = defaultdict(set)
    keys = set()
    retry = defaultdict(set)
    for start,r in zip(ledger[::2],ledger[1::2]):
        s,a,ids = r['split'],r['arm'],r['indices']
        fields,cat = fixtures[s]
        op, = {fields[i]['reg'] for i in ids}
        assert a in list('ABCDEHSRUQ') and (a!='Q' or s=='dev')
        assert not (a=='A' and s=='original')
        assert len(ids)==len(set(ids)) and not seen[s,a].intersection(ids)
        seen[s,a].update(ids)
        pending = [i for i,t in enumerate(fields) if t['reg']==op and t['strong']=='-']
        if a=='R':
            pending = [i for i in pending if i in retry[s]]
        if a=='S':
            assert len(ids)==1 and ids[0] in pending
        else:
            assert ids==pending
        body = lab.request_body(a,fields,cat,ids)
        changed = [dict(t,expected='redacted',domain='redacted',split='redacted') for t in fields]
        assert body==lab.request_body(a,changed,cat,ids)
        key = hashlib.sha256(body.encode()).hexdigest()
        assert key==r['hash']==start['start'] and key not in keys
        keys.add(key)
        assert r['ms']>=0 and 0<=r['completion_tokens']<=1024
        if r['status'] in ('transport','timeout'):
            assert not r['answers']
            continue
        assert r['model']==lab.prior.MODEL and r['prompt_tokens']>0
        if r['status']=='truncated':
            assert not r['answers']
            continue
        try:
            answers = lab.parse(r.get('content'),a,fields,ids)
        except (ValueError,TypeError,LookupError):
            assert r['status']=='invalid' and not r['answers']
            continue
        assert answers==r['answers'] and r['status']=='ok'
        if a=='B':
            retry[s].update(i for i,x in zip(ids,answers) if x['id']=='-')
    if final:
        for s,(fields,cat) in fixtures.items():
            pending = {i for i,t in enumerate(fields) if t['strong']=='-'}
            for arm in ('BCDEHSU' if s=='original' else 'ABCDEHSU'):
                assert seen[s,arm]==pending,(s,arm)
            assert seen[s,'R']==retry[s]
    print('Verified',len(keys),'distinct attempts')


def negative():
    fields,_ = lab.data('dev')
    answers = [dict(target='t'+str(i),status='MATCH',id=t['pool'][0],why='fixture')
               for i,t in enumerate(fields[:2])]
    def parse(items):
        return lab.parse(json.dumps(dict(answers=items)),'B',fields,[0,1])
    assert parse(answers[::-1])==answers
    for patch in [dict(target='t1'),dict(id='outside'),dict(status='AMBIGUOUS'),
                  dict(status='unknown'),dict(extra='x'),dict(why='')]:
        try:
            parse([dict(answers[0],**patch),answers[1]])
        except (ValueError,LookupError):
            continue
        raise AssertionError(patch)


if __name__=='__main__':
    if not __debug__:
        raise RuntimeError('Assertions required')
    negative()
    if sys.argv[1:] != ['--contracts-only']:
        verify('--partial' not in sys.argv)
