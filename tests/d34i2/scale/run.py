# SPDX-License-Identifier: Apache-2.0
"""From scale/, JDK 27 JAVA_HOME and locally built server Surefire classpath."""
import os
import subprocess
import tempfile
import xml.etree.ElementTree as ET
from pathlib import Path

report = next(Path('../../../libraries/karabakom-server/target/surefire-reports').glob('TEST*.xml'))
cp = ET.parse(report).find("./properties/property[@name='java.class.path']").get("value")
paths = [Path(p) for p in cp.split(os.pathsep) if Path(p).name != "test-classes"]
with tempfile.TemporaryDirectory() as tmp:
    args = Path(tmp) / 'java.args'
    args.write_text('-Xmx2200m -cp "' + os.pathsep.join(p.as_posix() for p in paths) + '"\nScale.java\n')
    subprocess.run([Path(os.environ["JAVA_HOME"]) / 'bin/java', '@'+str(args)],check=True)
