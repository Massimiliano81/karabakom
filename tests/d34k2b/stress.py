# SPDX-License-Identifier: Apache-2.0
"""Paired exact-name technical controls independent of the business denominators."""
import csv
from pathlib import Path


def project_stress(root):
    cat = Path('k2/catalog.tsv')
    (root/'catalog.tsv').write_bytes(cat.read_bytes())
    with cat.open() as stream:
        concepts = {c['id']:c for c in csv.DictReader(stream,delimiter='\t')}
    controls = [
        ('s2','Passed inspection excluding rejected volume','Rejected items only',
         's22','Covered items excluding excluded items','Uncovered items'),
        ('s8','Scheduled units regardless of actual production','Realized units',
         's14','Hours in use excluding idle time','Idle hours only'),
        ('s4','Pay before deductions excluding net amount','Pay after deductions',
         's6','Credit side only excluding debit entries','Posting to debit side'),
    ]
    with (root/'cases.tsv').open('w',newline='') as stream:
        writer = csv.writer(stream,delimiter='\t')
        writer.writerow('dataset reg role name type description domain expected'.split())
        for n,(a,ok,bad,b,positive,negative) in enumerate(controls):
            for mask in range(4):
                reg = f'z{n}{mask}'
                for role,k,desc,conflict in [
                        ('CAPABILITY','s0','Read a measured value for a record',False),
                        ('PARAMETER',a,bad if mask&1 else ok,mask&1),
                        ('OUTPUT',b,negative if mask&2 else positive,mask&2)]:
                    c = concepts[k]
                    writer.writerow(['Native',reg,role,c['label'],c['type'],desc,c['domain'],'-' if conflict else k])
