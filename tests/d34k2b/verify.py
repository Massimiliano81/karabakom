# SPDX-License-Identifier: Apache-2.0
"""Offline ledger checks. Recompute every result and verify every new request has a consumer."""
import csv
import sys
import experiment as lab

assert len(sys.argv)==1 and not lab.live
used = set()
original = lab.call


def track(*args):
    row = original(*args)
    if 'key' in row:
        used.add(row['key'])
    return row


lab.call = track

for name in ('frozen','pairs','new','holdout','stress'):
    dataset = 'new' if name=='holdout' else name
    split = 'holdout' if name=='holdout' else 'development'
    rows = list(lab.execute(dataset,split))
    with (lab.out/(name+'-results.csv')).open(encoding='utf8') as stream:
        assert list(csv.DictReader(stream))==[{k:str(v) for k,v in a.items()} for a in rows]
    for a in rows:
        if a['veto']:
            assert not a['pool'] and a['selected']=='-'
        if a['status']=='local':
            assert a['strong']==a['selected']
        if a['strong']!='-' and a['status']!='local':
            assert a['watch'] and a['strong'] in a['pool'].split(',')
            if a['arm']=='E1':
                assert a['pool']==a['strong']
assert used==set(lab.saved) and len(used)==lab.attempts<=600
print('Verified',len(used),'comparison calls')
