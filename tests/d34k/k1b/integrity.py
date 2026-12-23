# SPDX-License-Identifier: Apache-2.0
"""Regenerate the freeze and test catalog order and gold independence offline."""
from pathlib import Path
import tempfile
import subprocess
import sys
import shutil

here = Path.cwd()
with tempfile.TemporaryDirectory() as work:
    folder = Path(work)/'d34k'
    folder.mkdir()
    subprocess.run([sys.executable,here/'freeze.py'],cwd=folder,check=True)
    for name in ('cases.tsv','catalog.tsv'):
        assert (folder/name).read_text()==Path(name).read_text()
    for name in ('decisions.tsv','typed.tsv','Probe.java','probe.py'):
        shutil.copy(name,folder)
    probe = folder/'probe.py'
    probe.write_text(probe.read_text().replace("root.parent.parent/'libraries'","Path("+repr(str(here.parent.parent/'libraries'))+")"))
    (folder.parent/'d34i').mkdir()
    shutil.copy('../d34i/English.java',folder.parent/'d34i')
    catalog = (folder/'catalog.tsv').read_text().splitlines()
    (folder/'catalog.tsv').write_text('\n'.join([catalog[0],*catalog[:0:-1]])+'\n')
    cases = (folder/'cases.tsv').read_text().splitlines()
    (folder/'cases.tsv').write_text('\n'.join(['\t'.join(x.split('\t')[:7]+['-']*4) for x in cases])+'\n')
    subprocess.run([sys.executable,'probe.py',here/'../../libraries/karabakom-server/target/lib'],
                   cwd=folder,check=True)
    print('Freeze equality and blinded reverse catalog probe passed')
    # Separate diagnostic only. Never project or send the larger pool.
    java = folder/'Probe.java'
    java.write_text(java.read_text().replace('pool = gap.pool().stream()', '''
                            if (pass == 0 && i+j == 233) {
                                var full = SemanticCandidates.retrieve("fixture", d, operation, index, 54, deadline);
                                System.out.println("k043 rank " + (1+full.pool().stream()
                                    .map(c -> c.iri().substring(English.NS.length())).toList().indexOf("k043")));
                            }
                            pool = gap.pool().stream()'''))
    subprocess.run([sys.executable,'probe.py',here/'../../libraries/karabakom-server/target/lib'],
                   cwd=folder,check=True)
