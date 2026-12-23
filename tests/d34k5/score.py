# SPDX-License-Identifier: Apache-2.0
"""Offline scoring and normalized K.3 discovery replay. No provider binding."""
import csv
import json
from collections import Counter
from math import ceil
from pathlib import Path
import shutil
import statistics
import subprocess
import sys
import tempfile

here = Path(__file__).resolve().parent
prior = here.parent/'d34k3'
sys.path.insert(0,str(prior/'metrics'))
import score as original


def read(path):
    with path.open(encoding='utf8') as stream:
        return list(csv.DictReader(stream,delimiter='\t'))


def write(path, rows):
    with path.open('w',encoding='utf8',newline='') as stream:
        writer = csv.DictWriter(stream,fieldnames=rows[0],delimiter='\t',lineterminator='\n')
        writer.writeheader()
        writer.writerows(rows)


def selections(row):
    return tuple(row[k].partition(':')[2] or '-' for k in ('cap','arg','result'))


def discovery(items, operations):
    # Preserve the frozen scripts and their internal arm names in temporary storage.
    with tempfile.TemporaryDirectory() as work:
        root = Path(work)/'d34k3'
        shutil.copytree(prior,root,ignore=shutil.ignore_patterns('*.tsv','__pycache__'))
        shutil.copyfile(prior/'queries.tsv',root/'queries.tsv')
        (root.parent/'d34k2b').mkdir()
        shutil.copyfile(prior.parent/'d34k2b/benchmark.json',root.parent/'d34k2b/benchmark.json')
        write(root/'metrics/items.tsv',items)
        write(root/'metrics/operations.tsv',operations)
        subprocess.run([sys.executable,'-B',root/'engine/run.py'],check=True)
        subprocess.run([sys.executable,'-B','-c',
                        "import assess as a; a.write('discovery.tsv',list(a.aggregate(list(a.evaluate('compatible','rankings.tsv')))))"],
                       cwd=root,check=True)
        measured = [dict(r,arm='C') for r in read(root/'discovery.tsv')
                    if r['source']=='rankings.tsv' and r['level']=='compatible' and r['arm']=='B2']
        assert all(r['repeat']==r['n'] for r in measured)
        baseline = [r for r in read(prior/'discovery.tsv')
                    if r['source']=='rankings.tsv' and r['level']=='compatible']
        write(here/'discovery.tsv',baseline+measured)
        write(here/'rankings.tsv',[dict(r,arm='C') for r in read(root/'engine/rankings.tsv') if r['arm']=='B2'])


def main():
    if not __debug__:
        raise RuntimeError('Assertions required')
    rows = read(here/'runs.tsv')
    first = {r['reg']:r for r in rows if r['pass']=='0'}
    items = [r for r in read(prior/'metrics/items.tsv') if r['dataset']=='new']
    assert len(items)==378 and len(first)==126 and len(rows)==144
    expected = [('0',k) for k in first]+[(p,d+'0'+i) for p in '12' for d in 'MBI' for i in '123']
    assert [(r['pass'],r['reg']) for r in rows]==expected
    fixture = json.loads((prior.parent/'d34k2b/benchmark.json').read_text(encoding='utf8'))
    tickets = {s['id']:s for s in fixture['scenarios']}
    assert list(first)==list(tickets) and set(first)=={r['reg'] for r in items}
    labels = {c['id']:c['label'] for c in fixture['catalog']} | {'-':'abstain'}
    pools = read(prior.parent/'d34k2b/new.tsv')
    index = {k:i for i,k in enumerate(tickets)}
    for row in rows:
        for j,key in enumerate(('cap','arg','result')):
            ref = pools[3*index[row['reg']]+j]
            if ref['selected']!='-':
                assert row[key]=='CORE:'+ref['selected']
            elif ':' in row[key]:
                assert row[key].startswith('MATCH:') and selections(row)[j] in ref['pool'].split(',')
    mistakes = []
    controls = []
    archived = {(r['reg'],r['role']):r['status'] for source in ('new','holdout')
                for r in original.read(source+'-results') if r['arm']=='B2' and not r['variant']}
    scores = []
    for arm in ('English3','B2','C'):
        if arm=='C':
            for i, item in enumerate(items):
                item['selected'] = selections(first[item['reg']])[i%3]
        operations = list(original.operations(items))
        for i,item in enumerate(items):
            reg = item['reg']
            pool = pools[3*index[reg]+i%3]
            assert pool['selected']==item['strong']
            selected = item['strong' if arm=='English3' else 'selected']
            if item['expected']=='-':
                controls.append(dict(arm=arm,reg=reg,kind=tickets[reg]['control'],selected=selected,
                                     status={'English3':pool['outcome'],'B2':archived[reg,item['role']],
                                             'C':first[reg]['result']}[arm]))
            if selected not in ('-',item['expected']):
                mistakes.append(dict(arm=arm,reg=reg,control=tickets[reg]['control'],role=item['role'],
                                     expected=labels[item['expected']],observed=labels[selected],
                                     reachable=item['expected'] in pool['pool'].split(',')))
        for domain in ('new','Manufacturing','Banking','Insurance','holdout'):
            group = [op for tags,op in operations if domain in tags and op['arm']==('English3' if arm=='English3' else 'B2')]
            for negative in (False,True):
                part = [r for r in group if (r['category']=='F')==negative]
                result = original.summarize(domain,arm,part)
                scores.append({k:v for k,v in result.items() if not k.endswith('Pct')} |
                              dict(population='control' if negative else 'positive'))
    write(here/'scores.tsv',scores)
    write(here/'mistakes.tsv',mistakes)
    write(here/'negative.tsv',controls)
    write(here/'operations.tsv',[dict(op,arm='C') for _,op in operations if op['arm']=='B2'])
    report = {}
    domains = [(d,[r for k,r in first.items() if tickets[k]['domain']==d])
               for d in ('Manufacturing','Banking','Insurance')]
    for name,run in [('primary',list(first.values())),('repeats',rows[126:]),('combined',rows),*domains]:
        calls = [r for r in run if r['status']!='SKIP']
        summary = dict(attempts=len(calls),status=Counter(r['status'] for r in run),
                       changedTriples=sum(selections(r)!=selections(first[r['reg']]) for r in run),
                       changedSlots=sum(a!=b for r in run for a,b in zip(selections(r),selections(first[r['reg']]))))
        for key in ('input','output'):
            summary[key] = sum(max(0,int(r[key])) for r in calls)
        for key in ('coreNs','adapterNs','totalNs'):
            sample = sorted(int(r[key])/1e6 for r in (calls if key=='adapterNs' else run))
            summary[key[:-2]+'Ms'] = dict(mean=statistics.mean(sample),median=statistics.median(sample),
                                          p95=sample[ceil(.95*len(sample))-1],maximum=max(sample),sum=sum(sample))
        report[name] = summary
    (here/'performance.json').write_text(json.dumps(report,indent=2)+'\n')
    if '--discover' in sys.argv:
        discovery(items,[op for _,op in operations])


if __name__=='__main__':
    main()
