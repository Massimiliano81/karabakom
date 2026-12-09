# SPDX-License-Identifier: Apache-2.0
"""Measure the Engine index with the Integration test classpath that supplies synthetic stores."""
import os
from pathlib import Path
import subprocess
import tempfile
import xml.etree.ElementTree as ET

root = Path(__file__).resolve().parents[2]
report = root / "libraries/karabakom-integration/target/surefire-reports/TEST-org.karabakom.integration.MatchingProfileTest.xml"
classpath = ET.parse(report).find(".//property[@name='java.class.path']").attrib["value"]
jdk = Path(os.environ["JAVA_HOME"]) / "bin"
with tempfile.TemporaryDirectory(prefix="matching-footprint-") as directory:
    work = Path(directory)
    source = Path(__file__).with_name("IndexFootprint.java")
    subprocess.run([jdk / "javac", "-cp", classpath, "-d", work, source], check=True)
    manifest = work / "manifest.mf"
    manifest.write_bytes(b"Premain-Class: org.karabakom.integration.IndexFootprint\n\n")
    agent = work / "index-probe.jar"
    subprocess.run([jdk / "jar", "cfm", agent, manifest, "-C", work, "org"], check=True)
    subprocess.run([jdk / "java", "--add-opens", "java.base/java.util=ALL-UNNAMED",
                    "--add-opens", "java.base/java.lang=ALL-UNNAMED", "-javaagent:" + str(agent),
                    "-cp", str(agent) + os.pathsep + classpath, "org.karabakom.integration.IndexFootprint",
                    root / "config", work], check=True)
