# SPDX-License-Identifier: Apache-2.0
"""Retain only timings and check against C's frozen route decisions."""
import csv
from pathlib import Path
import sys
from statistics import median

if not __debug__:
    raise SystemExit('enable assertions')
original=Path('panel/registrations.csv')
with original.open() as f:
    reference=list(csv.DictReader(f))
rows=[]
seen=set()
with open(sys.argv[1],encoding='utf8',errors='replace') as f:
    for line in f:
        if line.startswith('ROUTE '):
            _,scenario,origin=line.split()
            targets=[]
            duration=None
        if line.startswith('TARGET '):
            targets.append(line.strip()[7:].split('|')[1:])
        if line.startswith('DURATION '):
            duration=int(line.split()[1])/1e6
        if line.startswith('STATE '):
            group=[r for r in reference if r['scenario']==scenario and r['origin']==origin]
            assert duration and group and all(r['state']==line.split()[1] for r in group)
            def stable(values):
                role,name,status,reason,top,graph,rejected=values
                return role,name if role!='CAPABILITY' else '',status,reason,top,graph.split(':v-')[0],rejected
            assert sorted(map(stable,targets))==sorted(stable(list(r.values())[3:10]) for r in group)
            assert (scenario,origin) not in seen
            seen.add((scenario,origin))
            rows.append((scenario,origin,duration,group[0]['state']))
        if '[INFO] BUILD SUCCESS' in line:
            break
    else:
        raise ValueError('incomplete')
assert len(rows)==20
with open('service.tsv','w',newline='') as f:
    w=csv.writer(f,delimiter='\t',lineterminator='\n')
    w.writerow(['scenario','origin','ms','state'])
    w.writerows(rows)
times=sorted(x[2] for x in rows if x[0]!='Control')
print(times[0],median(times),times[-1])
