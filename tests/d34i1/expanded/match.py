# SPDX-License-Identifier: Apache-2.0
"""Run the unchanged detached English adapter, retaining this working directory."""
from pathlib import Path
import tempfile
import os
import subprocess
import xml.etree.ElementTree as ET

reports = Path('../../../libraries/karabakom-server/target/surefire-reports')
report = next(reports.glob('TEST*.xml'))
cp = ET.parse(report).find("./properties/property[@name='java.class.path']").get("value")
paths = [Path(p) for p in cp.split(os.pathsep) if Path(p).name != "test-classes"]
with tempfile.TemporaryDirectory() as tmp:
    args = Path(tmp) / 'java.args'
    args.write_text('-cp "' + os.pathsep.join(p.as_posix() for p in paths) + '"\n../../d34i/English.java\n')
    subprocess.run([Path(os.environ["JAVA_HOME"]) / 'bin/java', '@'+str(args)],check=True)
