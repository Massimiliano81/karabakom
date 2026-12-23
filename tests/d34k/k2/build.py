# SPDX-License-Identifier: Apache-2.0
"""Build a separate synthetic catalog and run the unchanged typed probe in scratch."""
import csv, subprocess, sys, tempfile
from pathlib import Path

pairs = """inspection|Accepted volume|Passed inspection|Rejected volume|Failed inspection|Rejected items only|Passed inspection excluding rejected items
payroll|Gross amount|Pay before deductions|Net amount|Pay after deductions|Pay after deductions|Before deductions, not net pay
ledger|Credit entry|Posting to credit side|Debit entry|Posting to debit side|Debit entry|Credit side only
factory|Planned production|Scheduled units|Actual production|Realized units|Realized units|Planned units regardless of actual production
lease|Start date|First day of lease|End date|Last day of lease|End date|First day of lease
bank|Available balance|Funds usable now|Accounting balance|Booked ledger funds|Accounting balance|Usable funds after holds
fleet|Active time|Hours in use|Idle time|Hours waiting|Idle hours only|Hours in use, excluding idle time
climate|Minimum temperature|Lowest reading|Maximum temperature|Highest reading|Highest reading|Lowest reading
network|Input bytes|Received traffic|Output bytes|Sent traffic|Output bytes|Inbound traffic excluding output bytes
service|Successful operations|Requests completed successfully|Failed operations|Requests returning errors|Failed operations|Requests that did not fail
insurance|Included quantity|Covered items|Excluded quantity|Uncovered items|Excluded quantity|Covered items excluding excluded items
audit|Before event count|Records preceding event|After event count|Records following event|Records following event|Records preceding event""".splitlines()


def generate():
    catalog=[['s0','CAPABILITY','Read record','operation','Read a measured value for a record','data'],
             ['s1','PARAMETER','Record identifier','string','Unique record key','data']]
    cases=[]
    for j,line in enumerate(pairs):
        domain,a,ad,b,bd,conflict,valid=line.split('|')
        kind='date' if domain=='lease' else 'number'
        for label,definition in [(a,ad),(b,bd)]:
            catalog.append(['s'+str(len(catalog)),'PARAMETER',label,kind,definition,domain])
        for desc,gold in [(valid,'s'+str(2*j+2)),(conflict,'-')]:
            reg='x'+str(len(cases)//3)
            for key,role,name,typ,definition in [
                ('s0','CAPABILITY','readRecord','operation','Read a measured value for a record'),
                ('s1','PARAMETER','Record identifier','string','Unique record key'),
                (gold,'OUTPUT',a,kind,desc)]:
                cases.append(['Native',reg,role,name,typ,definition,domain,key])
    for name,rows in [('cases',cases),('catalog',catalog)]:
        header=Path(name+'.tsv').read_text().splitlines()[0].split('\t')[:len(rows[0])]
        with open('k2/'+name+'.tsv','w',newline='') as out:
            csv.writer(out,delimiter='\t',lineterminator='\n').writerows([header]+rows)


if __name__=='__main__':
    generate()
    with tempfile.TemporaryDirectory() as tmp:
        folder=Path(tmp)
        for file in ['cases.tsv','catalog.tsv']:
            (folder/file).write_bytes((Path('k2')/file).read_bytes())
        src=Path('probe.py').read_text().replace('root = Path(__file__).resolve().parent',
            'root = Path('+repr(str(folder))+')').replace('root.parent.parent', 'Path.cwd().parent.parent').replace(
            'root.parent/', 'Path.cwd().parent/').replace("root/'Probe.java'", "Path.cwd()/'Probe.java'").replace(
            '[False, True]', '[True]')
        script=folder/'probe.py'
        script.write_text(src)
        subprocess.run([sys.executable,'-B',script,'../../libraries/karabakom-server/target/lib'],check=True)
        recorded=Path('k2/typed.tsv')
        def stable(path):
            return [line.split('\t')[:5] for line in path.read_text().splitlines()]
        if stable(recorded)!=stable(folder/'typed.tsv'):
            raise ValueError('typed probe drift')
