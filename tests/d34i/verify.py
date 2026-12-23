# SPDX-License-Identifier: Apache-2.0
"""Offline replay and contract checks. Never dispatch on a cache miss."""
from unittest.mock import patch
from pathlib import Path
from tempfile import TemporaryDirectory
import campaign as c

if not __debug__:
    raise SystemExit('enable assertions')
with patch.object(c.socket,'getaddrinfo',side_effect=AssertionError):
    for bad in ['{','{"answers":[]}', '{"answers":[{"id":"x","why":"z"}]}',
                '{"answers":[{"id":"a","id":"a","why":"z"}]}',
                '{"answers":[{"id":"a","why":"z","confidence":1}]}',
                '{"answers":[{"id":"a","why":""}]}']:
        try:
            c.check(bad,[['a']],False)
        except (ValueError,LookupError):
            continue
        raise AssertionError('unsafe acceptance')
    try:
        c.ask('no-cache',[],[])
    except SystemExit as exc:
        assert str(exc)=='offline cache miss'
    else:
        raise AssertionError('unexpected cache hit')
    c.frozen()
    print('Offline contract checks PASS')

if c.sys.argv[1:] != ['--contracts-only']:
    with patch.object(c.socket,'getaddrinfo',side_effect=AssertionError):
        before=c.digest('aliases.tsv')
        c.pilot()
        c.prepare()
        assert c.digest('aliases.tsv')==before
        c.experiment()
        import score
        for i,t in enumerate(score.cases):
            for arm,base in [('D','A'),('F','F')]:
                assert ((arm,i) in score.choices)==(score.engine[base,i]['selected']=='-')
            assert score.validate(t,'-',score.engine['A',i]['selected'])=='-'
        rows=c.read('detail')
        assert [r['selected'] for r in rows if r['arm']=='outage']==[r['selected'] for r in rows if r['arm']=='A']
        assert all(r['accepted']=='-' for r in rows if r['arm']=='C')
        assert all(r['accepted']=='-' or r['accepted']==r['proposed'] for r in rows)
        print('Offline contract and replay PASS')

# Simulate failure before HTTP dispatch with networking replaced by mocks.
with TemporaryDirectory() as tmp, patch.object(c,'LOG',Path(tmp)/'offline.jsonl'), \
        patch.object(c,'__name__','__main__'), patch.object(c.sys,'argv',['campaign.py','pilot']), \
        patch.object(c.socket,'getaddrinfo',return_value=[(0,0,0,0,(c.IP,8000))]), \
        patch.object(c.http.client,'HTTPConnection') as transport:
    transport.return_value.request.side_effect=TimeoutError()
    for attempt in range(2):
        try:
            c.pilot()
        except SystemExit as exc:
            assert str(exc)=='transport'
        else:
            raise AssertionError('transport failure ignored')
    assert transport.return_value.request.call_count==1
    assert c.history()[-1]['answers']==[]
    print('Mock timeout and no retry PASS')
