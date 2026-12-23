# SPDX-License-Identifier: Apache-2.0
"""Offline local cost sample. One pass in each arm after warmup. No live calls."""
import csv
from statistics import median
import time
import tracemalloc
from experiment import load, out, plan, table

rows = []
for name in ('frozen','pairs','new','stress'):
    fields,cat,cases,alias,meta,decisions = load(name)
    timings = []
    for arm in ('B2','E1','E2','E3'):
        def construct():
            for j in range(0,len(fields),3):
                plan(fields,cat,j,arm)
        construct()
        samples = []
        for _ in range(5):
            start = time.perf_counter_ns()
            construct()
            samples.append(time.perf_counter_ns()-start)
        tracemalloc.start()
        construct()
        peak = tracemalloc.get_traced_memory()[1]
        tracemalloc.stop()
        hybrid = arm!='B2'
        def total(key,shadow):
            return sum(int(d[key]) for d in decisions if (d['selected']!='-')==shadow)
        ns = total('retrieveNs',True)
        alloc = total('retrieveBytes',True)
        wall = sum(int(d['ns']) for d in decisions)
        allocated = sum(int(d['bytes']) for d in decisions)
        rows.append(dict(dataset=name,arm=arm,n=len(fields)//3,
             gapRetrievalMs=total('retrieveNs',False)/1e6,
             shadowMs=ns/1e6 if hybrid else 0,shadowAllocated=alloc if hybrid else 0,
             javaMs=(wall if hybrid else wall-ns)/1e6,
             javaAllocated=allocated if hybrid else allocated-alloc,
             plannerMs=median(samples)/1e6,pythonPeakBytes=peak))
with (out/'cost.csv').open('w',newline='') as stream:
    writer = csv.DictWriter(stream,fieldnames=rows[0])
    writer.writeheader()
    writer.writerows(rows)
