"""Resolve assessment classpaths separately, outside the production reactor."""
from pathlib import Path

import shutil
import subprocess
import tempfile

WORK = Path(tempfile.gettempdir()) / "karabakom-step8"
HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
RES = WORK / "resources"
DEPENDENCIES = {
    "jena": ("org.apache.jena", "jena-arq", "5.5.0"),
    "hermit": ("net.sourceforge.owlapi", "org.semanticweb.hermit", "1.4.5.519"),
    "elk": ("io.github.liveontologies", "elk-owlapi", "0.6.0"),
    "openllet": ("com.github.galigator.openllet", "openllet-owlapi", "2.6.5"),
}


def resolve(name, coordinates):
    dest = WORK / name
    dest.mkdir(parents=True, exist_ok=True)
    group, artifact, version = coordinates
    dependency = f"<dependency><groupId>{group}</groupId><artifactId>{artifact}</artifactId><version>{version}</version></dependency>"
    pins = "" if name == "jena" else "<dependencyManagement><dependencies><dependency><groupId>net.sourceforge.owlapi</groupId><artifactId>owlapi-distribution</artifactId><version>5.1.20</version></dependency></dependencies></dependencyManagement>"
    (dest / "pom.xml").write_text(f'<project xmlns="http://maven.apache.org/POM/4.0.0"><modelVersion>4.0.0</modelVersion><groupId>org.karabakom.assessment</groupId><artifactId>{name}</artifactId><version>1</version>{pins}<dependencies>{dependency}</dependencies></project>')
    with (dest / "resolve.log").open("w") as log:
        subprocess.run([shutil.which("mvn"), "-B", "org.apache.maven.plugins:maven-dependency-plugin:3.7.0:build-classpath", "-Dmdep.outputFile=cp"], cwd=dest, stdout=log, stderr=subprocess.STDOUT, check=True)


if __name__ == "__main__":
    for module in sorted((ROOT / "ontology").glob("karabakom-ontology*")):
        resources = module / "src/main/resources"
        for path in resources.rglob("*"):
            if path.is_file():
                dest = RES / path.relative_to(resources)
                dest.parent.mkdir(parents=True, exist_ok=True)
                shutil.copyfile(path, dest)
    for name, coordinates in DEPENDENCIES.items():
        resolve(name, coordinates)

