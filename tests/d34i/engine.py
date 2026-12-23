# SPDX-License-Identifier: Apache-2.0
"""Run the detached adapter against production classes from the D34.1.C replay."""
import os
from pathlib import Path
import subprocess
import sys
import tempfile
import xml.etree.ElementTree as ET

root = Path(sys.argv[1]).resolve()
report = root / "libraries/karabakom-server/target/surefire-reports/TEST-org.karabakom.registry.RoutesTest.xml"
cp = ET.parse(report).find("./properties/property[@name='java.class.path']").get("value")
# Keep production classes and libraries. Drop any C test-class substitutions.
paths = [Path(p) for p in cp.split(os.pathsep) if Path(p).name != "test-classes"]
with tempfile.TemporaryDirectory() as tmp:
    args = Path(tmp) / "java.args"
    args.write_text('-cp "' + os.pathsep.join(p.as_posix() for p in paths) + '"\nEnglish.java\n')
    subprocess.run([Path(os.environ["JAVA_HOME"]) / "bin/java", "@" + str(args)],
                   check=True, cwd=Path(__file__).parent)
