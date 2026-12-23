# SPDX-License-Identifier: Apache-2.0
"""Time the D34.1.C service fixture in a new disposable reactor, never the checkout."""
from pathlib import Path
import subprocess
import sys

root=Path(sys.argv[1]).resolve()
source=Path(__file__).resolve().parents[2]
if source==root or source in root.parents or (root/'.git').exists() or not (root/'pom.xml').exists():
    raise ValueError('use a fresh external copy')
test=root/'libraries/karabakom-server/src/test/java/org/karabakom/registry/RoutesTest.java'
if test.exists():
    raise ValueError('already prepared')
subprocess.run([sys.executable,source/'tests/d34i/panel/prepare.py',root],check=True)
s=test.read_text()
for pos,marker in enumerate(('System.out.println("ROUTE "+scenario+" NATIVE");',
                             'System.out.println("ROUTE "+scenario+" "+origin);')):
    s=s.replace(marker,marker+f' long begin{pos}=System.nanoTime();')
    state='System.out.println("STATE "+states.get('+('ext' if pos else 'id')+'));'
    s=s.replace(state,f'System.out.println("DURATION "+(System.nanoTime()-begin{pos}));'+state)
if s.count('DURATION ')!=2:
    raise ValueError('fixture changed')
test.write_text(s)
