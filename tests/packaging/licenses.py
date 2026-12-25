"""Verify packaged resources offline and assemble the distribution's notice directory."""
import argparse
import csv
import hashlib
import json
from pathlib import Path
import re
import shutil
from zipfile import ZipFile

from reactor_artifacts import library_artifacts, ontology_modules

ROOT = Path(__file__).resolve().parents[2]
LICENSES = ROOT / "licenses"
SERVER = ROOT / "libraries/karabakom-server/target/lib"
RDF = {".rdf", ".ttl", ".nt", ".nq", ".owl", ".trig", ".jsonld", ".n3"}
RESOURCE = "/src/main/resources/"


def require(condition, detail):
    if not condition:
        raise ValueError(f"Licensing review required: {detail}")


def digest(data):
    return hashlib.sha256(data).hexdigest()


def notices():
    shared, kit = {}, {}
    for line in (ROOT / "licenses/SHA256SUMS").read_text().splitlines():
        expected, path = line.split("  ")
        data = (ROOT / path).read_bytes()
        require(digest(data) == expected, path)
        if RESOURCE not in path and not path.startswith("licenses/alpine/") and path not in (
                "licenses/DISTRIBUTION.md", "licenses/source-lock.json"):
            shared["META-INF/" + path] = data
        key = path.split(RESOURCE)[-1]
        require(key not in kit, key)
        kit[key] = data
    require({"LICENSE", "NOTICE", "THIRD-PARTY-NOTICES"} <= kit.keys(), "project notices")
    require(len(shared) == 10 and len(kit) == 53, "notice manifest coverage")
    lock = json.loads(kit["licenses/source-lock.json"])
    for name in ("licenses/alpine/packages.tsv", "licenses/runtime.json", "infrastructure/docker/Dockerfile"):
        require(digest((ROOT / name).read_bytes()) == lock[name], name)
    return shared, kit


def review_metadata(data, omg=False):
    """Literal references guide human review. They do not prove data extraction."""
    numbers = re.findall(rb"\bISO[ /_-]*(\d{3,5})\b", data, re.I)
    result = {"isoReferences": sorted({int(n) for n in numbers})}
    if omg:
        versions = re.findall(rb"owl:versionIRI\s*<([^>]+)>", data)
        require(len(versions) == 1 and versions[0].startswith(b"https://www.omg.org/spec/"),
                "OMG version")
        require(b"Copyright (c)" in data and
                (b"opensource.org/licenses/MIT" in data or b"Permission is hereby granted" in data),
                "OMG attribution")
        result["versionIRI"] = versions[0].decode()
    return result


def inventory():
    with (LICENSES / "ontology-inventory.csv").open(encoding="utf-8-sig", newline="") as stream:
        rows = [r for r in csv.DictReader(stream) if not r["Artifact or download"].startswith("http")]
    by_path = {}
    for row in rows:
        path = row["Artifact or download"]
        require(path not in by_path, path)
        by_path[path] = row
        if "!" in path:
            jar, entry = path.split("!")
            row["entry"] = Path(jar).name + "!" + entry
            with ZipFile(SERVER / Path(jar).name) as archive:
                data = archive.read(entry)
        else:
            data = (ROOT / path).read_bytes()
        require(digest(data) == row["SHA256"] and len(data) == int(row["Bytes"]), path)
        row.update(review_metadata(data, "/external/omg/" in path))
        if row["License"] in ("Unknown", "") or row["Distribution classification"] == "LEGAL REVIEW REQUIRED":
            print("HOLD detached redistribution:", path)
            require(row["Ontology"] == "Matching evidence", path)
    require(len(rows) == 292, "local inventory coverage")
    return by_path


def resources(module):
    base = module / "src/main/resources"
    return {p.relative_to(base).as_posix(): p for p in base.rglob("*") if p.is_file()}


def verify_bian(archive, kit):
    """The pinned admission covers one exact export, including non-RDF material."""
    prefix = "external/bian/"
    index = prefix + "SHA256SUMS"
    require(archive.read(index) == kit[index], index)
    listed = set()
    for line in kit[index].decode().splitlines():
        expected, relative = line.split("  ")
        name = prefix + relative
        require(name not in listed and digest(archive.read(name)) == expected, name)
        listed.add(name)
    actual = {n for n in archive.namelist() if n.startswith(prefix) and not n.endswith("/")}
    require(actual == listed | {index}, "BIAN export scope")
    decision = json.loads(kit[prefix + "distribution-admission.json"])
    require(decision["status"] == "PUBLIC_DISTRIBUTION_APPROVED" and decision["audience"] == "public",
            "BIAN admission")
    evidence = archive.read(prefix + "data/evidence.ttl").decode()
    require(decision["revision"] in evidence, "BIAN revision")
    for source in decision["sources"]:
        require(source["path"] in evidence and source["sha256"] in evidence, source["path"])


def verify_jars(shared, kit, rows):
    modules = ontology_modules(ROOT)
    require(len(modules) == len(set(modules)) == 15, "all 15 ontology modules required")
    projects = library_artifacts(ROOT)
    jars = {p.name: p for p in projects if p.name.startswith("karabakom-server-")}
    covered = set()
    for jar in projects:
        with ZipFile(jar) as archive:
            require(not any(Path(n).suffix.lower() in RDF for n in archive.namelist()), jar.name)
            if jar.name.startswith("karabakom-integration-"):
                name = "semantic-mapping-v1.schema.json"
                row = rows["libraries/karabakom-integration" + RESOURCE + name]
                require(digest(archive.read(name)) == row["SHA256"], name)
                row["entry"] = jar.name + "!" + name
    for module in modules + [ROOT / "ontology/edition-0.2", ROOT / "ontology/banking-edition-0.2"]:
        jar, = (module / "target").glob("*.jar")
        projects.append(jar)
        files = resources(module)
        if module in modules:
            jars[jar.name] = jar
        else:
            parent = "karabakom-ontology" + ("-banking-alignments" if module.name.startswith("banking") else "")
            base = resources(ROOT / "ontology" / parent)
            if parent == "karabakom-ontology":
                for key in ("ontologies/metamodel/karabakom-data.ttl", "ontologies/karabakom-native.ttl"):
                    base["history/0.1.0-SNAPSHOT/" + key] = base[key]
            files = base | files
        with ZipFile(jar) as archive:
            entries = {n for n in archive.namelist() if not n.endswith("/") and not n.startswith("META-INF/maven/")}
            expected = files.keys() | shared.keys() | {"META-INF/MANIFEST.MF"}
            require(entries == expected, (jar.name, entries ^ expected))
            if module.name == "karabakom-ontology-bian":
                verify_bian(archive, kit)
            for name, source in files.items():
                data = archive.read(name)
                require(data == source.read_bytes(), name)
                if source.suffix.lower() in RDF:
                    path = source.relative_to(ROOT).as_posix()
                    require(path in rows, path)
                    covered.add(path)
                    if module in modules:
                        rows[path]["entry"] = jar.name + "!" + name
                    if name.startswith(("external/fibo/", "external/omg/")):
                        credits = kit["licenses/FIBO.txt"] if "/fibo/" in name else (
                            kit["external/omg/LICENSES.txt"] + kit["THIRD-PARTY-NOTICES"])
                        for owner in re.findall(rb'Copyright \(c\)[^"\r\n]+', data):
                            require(owner.strip() in credits.splitlines(), owner)
    require(covered == {p for p in rows if p.startswith("ontology/")}, "ontology inventory")
    for jar in projects:
        with ZipFile(jar) as archive:
            require(len(archive.namelist()) == len(set(archive.namelist())), jar.name)
            for name, data in shared.items():
                require(archive.read(name) == data, (jar.name, name))
    print(f"{len(projects)} project JARs, {len(covered)} ontology sources")
    return jars


def notice_files(name, declared, kit):
    embedded = sorted(k for k in kit if k.startswith(f"dependencies/{name}/"))
    if any("license" in Path(k).name.lower() and kit[k].strip() for k in embedded):
        return embedded
    # Shared texts for the pinned artifacts that omit their own license file.
    texts = {
        "collection-0.7.jar": "licenses/dexx.txt",
        "mcp-core-2.2.0.jar": "licenses/mcp.txt",
        "mcp-json-jackson3-2.2.0.jar": "licenses/mcp.txt",
        "protobuf-java-4.36.2.jar": "licenses/protobuf.txt",
        "reactive-streams-1.0.4.jar": "licenses/reactive-streams.txt",
    }
    apache = {"Apache-2.0", "Apache 2", "Apache 2.0", "Apache License Version 2.0",
              "Apache License, Version 2.0", "The Apache License, Version 2.0",
              "The Apache Software License, Version 2.0"}
    text = texts.get(name)
    if name in {"logback-classic-1.6.10.jar", "logback-core-1.6.10.jar"}:
        text = "dependencies/jakarta.servlet-api-6.1.0.jar/META-INF/LICENSE.md"
        require("EPL-2.0" in declared and kit.get(text, b"").startswith(b"# Eclipse Public License - v 2.0"), name)
    elif declared and (set(declared) <= apache
                       or name.startswith("jetty-") and set(declared) == {"Apache-2.0", "EPL-2.0"}):
        text = "LICENSE"
    require(text and kit.get(text, b"").strip() and kit.get("THIRD-PARTY-NOTICES"), name)
    return embedded + [text, "THIRD-PARTY-NOTICES"]


def dependencies(jars, kit, rows):
    runtime = json.loads((LICENSES / "runtime.json").read_bytes())
    third = {r["jar"]: r for r in runtime}
    require(len(third) == len(runtime), "duplicate runtime JAR")
    verified = {p.name: p for p in library_artifacts(ROOT)}
    verified.update(jars)
    for path in SERVER.glob("*.jar"):
        if path.name.startswith("karabakom-"):
            require(path.name in verified and path.read_bytes() == verified[path.name].read_bytes(), path.name)
        jars[path.name] = path
    actual = {name for name in jars if not name.startswith("karabakom-")}
    require(actual == third.keys(), actual ^ third.keys())
    for name in sorted(actual):
        require(digest(jars[name].read_bytes()) == third[name]["sha256"], name)
        with ZipFile(jars[name]) as archive:
            for entry in archive.namelist():
                if Path(entry).suffix.lower() in RDF:
                    require(f"infrastructure/docker/payload/lib/{name}!{entry}" in rows, entry)
                if re.search(r"(?i)(license|notice|copyright)", entry) and not entry.endswith(("/", ".class")):
                    kit[f"dependencies/{name}/{entry}"] = archive.read(entry)
    for name, record in third.items():
        require(record["declared_licenses"], name)
        record["noticeFiles"] = notice_files(name, record["declared_licenses"], kit)
    kit["runtime.json"] = json.dumps(third, indent=2, sort_keys=True).encode()
    print(f"{len(actual)} pinned runtime dependencies")


def semantic_manifest(rows, kit):
    """Project the assessment onto the installed media, retaining its original path keys."""
    sources = json.loads(kit["licenses/source-lock.json"])["evidence"]
    catalog = {}
    for path in (ROOT / "ontology").glob("*/src/main/resources/catalog/*-sources.json"):
        for source in json.loads(path.read_bytes())["sources"]:
            for item in source.get("artifacts", []):
                if "sha256" in item and "location" in item:
                    catalog[item["location"]] = item
    manifest = {}
    for path, row in rows.items():
        if "entry" not in row:
            continue
        entry = row["entry"].split("!")[1]
        family = entry.split("/")[1] if entry.startswith("external/") else ""
        files = ["LICENSE", "NOTICE", "THIRD-PARTY-NOTICES"]
        files.extend(k for k in kit if k.startswith(f"external/{family}/"))
        if family == "fibo":
            files.append("licenses/FIBO.txt")
        if row["License"] == "CC-BY-4.0":
            files.append("licenses/CC-BY-4.0.txt")
        if family == "ssn" or entry.startswith("std/"):
            files.append("licenses/W3C-OGC.txt")
        require(all(f in kit for f in files), path)
        item = catalog.get(entry, {})
        if item:
            require(item["sha256"] == row["SHA256"], path)
        original = item.get("originalSha256", row["SHA256"] if family else None)
        change = "as packaged from source"
        if family == "omg":
            # Official document metadata was checked. Raw upstream bytes were unavailable.
            original = None
        elif "originalLocation" in item:
            change = "RDF/XML to Turtle"
            require(rows[path.split(RESOURCE)[0] + RESOURCE + item["originalLocation"]]["SHA256"] == original, path)
        elif family == "fhir":
            change = "Karabakom R5 schema projection 1, see external/fhir/NOTICE.txt"
            require(original != row["SHA256"] and original in kit["external/fhir/NOTICE.txt"].decode(), path)
        elif row["Ontology"] == "BIAN derived graphs":
            change, original = "BOM extraction, see external/bian/data/evidence.ttl", None
        elif family == "bian":
            original = None
        elif family == "ssn":
            source = sources[Path(entry).name]
            require(source["sha256"] == row["SHA256"], entry)
            row["Upstream source URL if catalogued locally"] = source["url"]
            files.append("licenses/source-lock.json")
        elif family == "fibo" or entry.startswith("std/shacl"):
            source = sources["prod.ttl.zip" if family == "fibo" else "jena-shacl-6.3.0-sources.jar"]
            row["Upstream source URL if catalogued locally"] = source["url"]
            original = row["SHA256"]
            files.append("licenses/source-lock.json")
        fields = ("Ontology", "Publisher", "Edition", "Official URL", "License", "Attribution",
                  "Upstream source URL if catalogued locally", "SHA256", "entry", "isoReferences")
        manifest[path] = {**{k: row[k] for k in fields}, "notices": files, "change": change,
                          "originalSha256": original, "distribution": "bundled, bytes verified",
                          "moduleDependencies": {"fibo": ["omg"], "iof": ["bfo"],
                                                 "saref4ener": ["saref"], "saref4grid": ["saref"]}.get(family, []),
                          "catalogDependencies": item.get("dependencies", [])}
        if family == "omg":
            manifest[path]["versionIRI"] = row["versionIRI"]
        if "banking-alignments" in path:
            manifest[path]["moduleDependencies"] = ["fibo", "omg", "bian"]
    require(len(manifest) == 247, "physical semantic coverage")
    return json.dumps(manifest, indent=2, sort_keys=True).encode()


def check_web(web, original=None):
    require(web.is_dir() and not web.is_symlink()
            and not any(p.is_symlink() for p in web.rglob("*")), "Studio directory or symlink")
    for filename in ("index.html", "flutter_bootstrap.js", "main.dart.js", "auth.html", "auth.js"):
        entry = web / filename
        require(entry.is_file() and entry.stat().st_size, filename)
        if original:
            require(entry.read_bytes() == (original / filename).read_bytes(), filename)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--write", type=Path, help="create a new offline notice directory")
    parser.add_argument("--payload", type=Path, help="check staged or extracted /opt/karabakom")
    parser.add_argument("--stage", type=Path, help="assemble and verify a fresh image payload")
    parser.add_argument("--studio", action="store_true")
    args = parser.parse_args()
    if args.stage and (args.write or args.payload):
        parser.error("--stage cannot be combined with --write or --payload")
    shared, kit = notices()
    rows = inventory()
    jars = verify_jars(shared, kit, rows)
    dependencies(jars, kit, rows)
    kit["semantic.json"] = semantic_manifest(rows, kit)
    if args.studio:
        web = ROOT / "frontend/build/web"
        check_web(web)
        kit["Studio-NOTICES"] = (web / "assets/NOTICES").read_bytes()
        require(b"Flutter" in kit["Studio-NOTICES"], "Flutter credits")
    if args.stage:
        # Use the same artifact set as offline verification. Never merge with old builds.
        args.stage.mkdir()
        lib = args.stage / "lib"
        lib.mkdir()
        for name, source in jars.items():
            shutil.copyfile(source, lib / name)
        if args.studio:
            shutil.copytree(web, args.stage / "studio")
        args.write = args.stage / "notices"
        args.payload = args.stage
    if args.write:
        args.write.mkdir(parents=True)
        for key, data in kit.items():
            dest = args.write / key
            require(dest.resolve().is_relative_to(args.write.resolve()), key)
            dest.parent.mkdir(parents=True, exist_ok=True)
            dest.write_bytes(data)
    if args.payload:
        payload = args.payload
        require((payload / "studio").exists() == args.studio, "Studio inclusion")
        if args.studio:
            check_web(payload / "studio", web)
            require((payload / "studio/assets/NOTICES").read_bytes() == kit["Studio-NOTICES"], "Studio notices")
        actual = {p.relative_to(payload).as_posix() for p in payload.rglob("*.jar") if p.is_file()}
        expected = {"lib/" + name for name in jars}
        require(actual == expected, actual ^ expected)
        for name, source in jars.items():
            require((payload / "lib" / name).read_bytes() == source.read_bytes(), name)
        for key, data in kit.items():
            require((payload / "notices" / key).read_bytes() == data, key)
        print(f"Verified {len(jars)} JARs and {len(kit)} notice files in {payload}")


if __name__ == "__main__":
    main()
