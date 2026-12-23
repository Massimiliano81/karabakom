# SPDX-License-Identifier: Apache-2.0
"""Run from tests/d34k with JDK 27 first on PATH and dependency folder as argument."""
import csv
import json
from pathlib import Path
import subprocess
import sys
import tempfile

out = Path('../d34k2b')


def project(root):
    data = json.loads((out/'benchmark.json').read_text(encoding='utf8'))
    with (root/'catalog.tsv').open('w', newline='', encoding='utf8') as stream:
        writer = csv.writer(stream, delimiter='\t')
        writer.writerow('id role label type description domain'.split())
        for c in data['catalog']:
            role = 'CAPABILITY' if c['kind']=='capability' else 'PARAMETER'
            writer.writerow([c['id'],role,c['label'],c['type'],c['description'],c['domain']])
    with (root/'cases.tsv').open('w', newline='', encoding='utf8') as stream:
        writer = csv.writer(stream, delimiter='\t')
        writer.writerow('dataset reg role name type description domain expected'.split())
        for s in data['scenarios']:
            for a,role in zip(s['associations'],('CAPABILITY','PARAMETER','OUTPUT'),strict=True):
                writer.writerow([s['protocol'],s['id'],role,a['name'],a['type'],a['description'],
                                 s['domain'],a['expected'] or '-'])


def probe(name):
    with tempfile.TemporaryDirectory() as work:
        root = Path(work)/'d34k'
        root.mkdir()
        (root.parent/'d34i').mkdir()
        (root.parent/'d34i/English.java').write_bytes(Path('../d34i/English.java').read_bytes())
        if name=='stress':
            from stress import project_stress
            project_stress(root)
        elif name=='new':
            project(root)
        else:
            for file in ('cases.tsv','catalog.tsv'):
                (root/file).write_bytes(((Path('.') if name=='frozen' else Path('k2'))/file).read_bytes())
        # Measure shadow retrieval separately. Never reopen a veto.
        src = Path('Probe.java').read_text().replace('if (SemanticCandidates.eligible(d)) {','''
                        long tick = System.nanoTime(), alloc = bean.getCurrentThreadAllocatedBytes();
                        if (SemanticCandidates.eligible(d) || SemanticCandidates.resolved(d)) {''')
        src = src.replace('outcome\\t','outcome\\tretrieveNs\\tretrieveBytes\\t').replace(
            '+ d.outcome();',r'''+ d.outcome() + ":" + d.reason()
                            + "\t" + (System.nanoTime()-tick) + "\t" + (bean.getCurrentThreadAllocatedBytes()-alloc);''')
        # Timings must not enter the stability comparison.
        src = src.replace('baseline.add(result)', 'baseline.add(selected+pool+d.outcome())').replace(
            '.equals(result)', '.equals(selected+pool+d.outcome())')
        if '--validate' in sys.argv:
            src = src.replace('pool = gap.pool().stream()', '''
                            for (var option : gap.pool()) {
                                var proof = new SemanticClassification.Evidence("fixture", d.selector().category(),
                                        d.selector().path(), option, gap.pool(), null, "qwen4", "fixture", 1,
                                        SemanticClassification.Outcome.MATCH, "validation probe");
                                try {
                                    SemanticCandidates.validate(index,d,proof);
                                } catch (IllegalStateException failure) {
                                    System.out.println("Rejected " + i + "+" + j + " " + option.iri());
                                    throw failure;
                                }
                            }
                            pool = gap.pool().stream()''')
        (root/'Probe.java').write_text(src)
        script = Path('probe.py').read_text().replace('[False, True]', '[True]').replace(
            "root.parent.parent/'libraries'",repr(str(Path('../../libraries').resolve()))).replace(
            '('+repr(str(Path('../../libraries').resolve()))+').glob', 'Path('+repr(str(Path('../../libraries').resolve()))+').glob')
        (root/'probe.py').write_text(script)
        subprocess.run([sys.executable,'-B',root/'probe.py',sys.argv[1]],check=True)
        target = out/(name+'.tsv')
        if '--validate' in sys.argv:
            def stable(path):
                return [line.split('\t')[:5] for line in path.read_text().splitlines()]
            if stable(target)!=stable(root/'typed.tsv'):
                raise ValueError('decision drift')
        else:
            target.write_bytes((root/'typed.tsv').read_bytes())


if __name__=='__main__':
    for dataset in sys.argv[2:]:
        if dataset=='--validate':
            continue
        if dataset not in ('frozen','pairs','new','stress'):
            raise ValueError(dataset)
        probe(dataset)
