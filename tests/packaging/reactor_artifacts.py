"""Resolve packaged library artifacts from the active root Maven reactor."""

from pathlib import Path
import xml.etree.ElementTree as ET


def library_artifacts(root: Path) -> list[Path]:
    """Return every active library JAR, failing if a required build is absent."""
    pom = ET.parse(root / "pom.xml")
    modules = [element.text for element in pom.findall("./{*}modules/{*}module")]
    artifacts = []
    for name in modules:
        if not name.startswith("libraries/"):
            continue
        module = root / name
        jars = sorted((module / "target").glob(module.name + "-*.jar"))
        if len(jars) != 1:
            raise RuntimeError(f"Expected one packaged JAR for active module {name}; found {len(jars)}")
        artifacts.append(jars[0])
    return artifacts


def sector_modules(root: Path) -> list[Path]:
    """Return active optional ontology modules from the ontology reactor."""
    return [module for module in ontology_modules(root)
            if module.name != "karabakom-ontology"]


def ontology_modules(root: Path) -> list[Path]:
    """Return active ontology artifact modules, including the native distribution."""
    pom = ET.parse(root / "ontology" / "pom.xml")
    names = [element.text for element in pom.findall("./{*}modules/{*}module")]
    return [root / "ontology" / name for name in names
            if name.startswith("karabakom-ontology")]
