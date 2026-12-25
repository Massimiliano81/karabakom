# SPDX-License-Identifier: Apache-2.0
"""Prepare a separate source companion. Only --fetch accesses the network."""
import argparse
import hashlib
import io
import json
from pathlib import Path
import re
import shutil
import subprocess
import tarfile
import tempfile
from zipfile import ZipFile

from licenses import ROOT, LICENSES, digest, notices, require

LOCK = LICENSES / "source-lock.json"
BUILD = "infrastructure/docker/Dockerfile"
PACKAGES = "licenses/alpine/packages.tsv"
RUNTIME = "licenses/runtime.json"
RECIPES = "aports-selected.tar"


def check(path, expected):
    require(not path.is_symlink() and path.is_file(), path)
    with path.open("rb") as stream:
        require(hashlib.file_digest(stream, "sha256").hexdigest() == expected, path)


def acquire(cache, records):
    cache.mkdir(parents=True, exist_ok=True)
    for name, item in records.items():
        path = cache / name
        if not path.exists():
            with tempfile.TemporaryDirectory(dir=cache) as tmp:
                part = Path(tmp) / "download"
                subprocess.run(["curl", "-q", "--fail", "--location", "--proto", "=https",
                                "--max-time", "300", "--retry", "2", "--output", part, item["url"]],
                               check=True)
                check(part, item["sha256"])
                part.replace(path)
        check(path, item["sha256"])


def select_recipes(cache, lock, output):
    # Read regular members only. No package scripts are executed or extracted.
    origins = set(lock["alpine"].values())
    overrides = set(lock["recipes"]["aports-update.tar.gz"]["origins"])
    entries = {}
    for name, source in lock["recipes"].items():
        check(cache / name, source["sha256"])
        selected = set(source.get("origins", origins - overrides))
        with tarfile.open(cache / name, "r|gz") as archive:
            for member in archive:
                parts = member.name.split("/")
                if len(parts) != 4 or parts[1] != "main" or parts[2] not in selected:
                    continue
                key = "/".join(parts[1:])
                require(parts[3] not in ("", ".", "..") and key not in entries, key)
                info = tarfile.TarInfo(key)
                info.mode = member.mode & 0o777
                data = b""
                if member.issym():
                    require(member.linkname == "alpine-baselayout.post-install", key)
                    info.type, info.linkname = tarfile.SYMTYPE, member.linkname
                else:
                    require(member.isfile(), key)
                    data = archive.extractfile(member).read()
                    info.size = len(data)
                entries[key] = info, data
    with tarfile.open(output, "x", format=tarfile.USTAR_FORMAT) as result:
        for key in sorted(entries):
            info, data = entries[key]
            result.addfile(info, io.BytesIO(data))


def verify_recipes(folder, lock):
    packages = {}
    for line in (ROOT / PACKAGES).read_text().splitlines():
        name, version, _ = line.split("\t")
        packages[name[2:]] = version[2:]
    require(len(packages) == 44 and packages.keys() == lock["alpine"].keys(), PACKAGES)
    versions = {}
    for name, origin in lock["alpine"].items():
        require(versions.setdefault(origin, packages[name]) == packages[name], name)
    used = set()
    with tarfile.open(folder / RECIPES) as archive:
        members = set(archive.getnames())
        for origin, version in versions.items():
            prefix = "main/" + origin + "/"
            recipe = archive.extractfile(prefix + "APKBUILD").read().decode()
            fields = dict(re.findall(r'^pkg(ver|rel)="?([\w.]+)"?$', recipe, re.M))
            require(fields["ver"] + "-r" + fields["rel"] == version, origin)
            for expected, name in re.findall(r"^([a-f0-9]{128})  (.+)$", recipe, re.M):
                if prefix + name in members:
                    data = archive.extractfile(prefix + name).read()
                else:
                    require(name in lock["sources"], name)
                    used.add(name)
                    data = (folder / name).read_bytes()
                require(hashlib.sha512(data).hexdigest() == expected, name)
    require(used == {k for k, v in lock["sources"].items()
                     if v["url"].startswith("https://distfiles.alpinelinux.org/")}, "Alpine inputs")
    print(f"{len(packages)} Alpine packages, {len(versions)} recipes, {len(used)} distfiles")


def companions():
    return [LOCK, ROOT / PACKAGES, ROOT / BUILD, ROOT / RUNTIME, LICENSES / "DISTRIBUTION.md",
            ROOT / "LICENSE", ROOT / "NOTICE", ROOT / "THIRD-PARTY-NOTICES"]


def verify(folder, lock):
    expected = {name: item["sha256"] for name, item in lock["sources"].items()}
    expected[RECIPES] = lock[RECIPES]
    expected.update({p.name: digest(p.read_bytes()) for p in companions()})
    require({p.name for p in folder.iterdir()} == expected.keys(), "source companion contents")
    for name, pin in expected.items():
        check(folder / name, pin)
    verify_recipes(folder, lock)
    print("Source companion verified against the checkout. Release review still required.")


def stage(cache, output, lock):
    require(not output.exists(), output)
    with tempfile.TemporaryDirectory(dir=output.parent) as tmp:
        folder = Path(tmp) / "sources"
        folder.mkdir()
        for name, item in lock["sources"].items():
            check(cache / name, item["sha256"])
            shutil.copyfile(cache / name, folder / name)
        for path in companions():
            shutil.copyfile(path, folder / path.name)
        select_recipes(cache, lock, folder / RECIPES)
        verify(folder, lock)
        folder.rename(output)


def check_entries(lib, rows):
    """Recheck the resources themselves before comparing with private sources."""
    grouped = {}
    for row in rows.values():
        name, entry = row["entry"].split("!", 1)
        require(Path(name).name == name and name.endswith(".jar"), name)
        entries = grouped.setdefault(name, {})
        require(entry not in entries, entry)
        entries[entry] = row["SHA256"]
    for name, entries in grouped.items():
        path = lib / name
        require(not path.is_symlink() and path.is_file(), name)
        with ZipFile(path) as jar:
            require(len(jar.namelist()) == len(set(jar.namelist())), name)
            for entry, expected in entries.items():
                require(digest(jar.read(entry)) == expected, entry)


def evidence(cache, lock, payload):
    for name, item in lock["evidence"].items():
        check(cache / name, item["sha256"])
    notices = payload / "notices"
    require((notices / "licenses/source-lock.json").read_bytes() == LOCK.read_bytes(), "payload lock")
    rows = json.loads((notices / "semantic.json").read_bytes())
    require(len(rows) == 247, "semantic manifest coverage")
    check_entries(payload / "lib", rows)
    decision = json.loads((notices / "external/bian/distribution-admission.json").read_bytes())
    require(decision == json.loads((ROOT / "ontology/karabakom-ontology-bian/src/main/resources"
                                    / "external/bian/distribution-admission.json").read_bytes()),
            "BIAN admission")
    with ZipFile(cache / "bian.zip") as bian:
        prefix = "public-" + decision["revision"] + "/"
        for source in decision["sources"]:
            require(digest(bian.read(prefix + source["path"])) == source["sha256"], source["path"])
        require(bian.read(prefix + "LICENSE") == (notices / "external/bian/licenses/bian-public-LICENSE").read_bytes(),
                "BIAN license")
    counts = dict(fibo=0, ssn=0, shacl=0)
    with ZipFile(cache / "prod.ttl.zip") as fibo, ZipFile(cache / "jena-shacl-6.3.0-sources.jar") as jena:
        for row in rows.values():
            entry = row["entry"].split("!", 1)[1]
            if entry.startswith("external/fibo/"):
                family, data = "fibo", fibo.read(entry.removeprefix("external/"))
                require(b"Permission is hereby granted" in data or b"opensource.org/licenses/MIT" in data, entry)
            elif entry.startswith("external/ssn/"):
                family, data = "ssn", (cache / Path(entry).name).read_bytes()
            elif entry.startswith("std/shacl"):
                family, data = "shacl", jena.read(entry)
            else:
                continue
            require(digest(data) == row["SHA256"], entry)
            counts[family] += 1
    require(counts == dict(fibo=156, ssn=2, shacl=2) and len(decision["sources"]) == 18, counts)
    print("FIBO 156, SOSA/SSN 2, Jena SHACL 2 and BIAN 18 matched. Keep evidence private.")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    action = parser.add_mutually_exclusive_group(required=True)
    action.add_argument("--stage", type=Path)
    action.add_argument("--verify", type=Path)
    action.add_argument("--evidence", type=Path, help="compare a verified payload against private upstream inputs")
    parser.add_argument("--cache", type=Path)
    parser.add_argument("--fetch", action="store_true", help="download missing pinned files to the cache")
    args = parser.parse_args()
    _, kit = notices()
    lock = json.loads(kit["licenses/source-lock.json"])
    if args.verify:
        if args.fetch or args.cache:
            parser.error("--verify is offline and takes no cache")
        verify(args.verify, lock)
        return
    if not args.cache:
        parser.error("--cache required")
    if args.fetch:
        acquire(args.cache, lock["evidence"] if args.evidence else lock["recipes"] | lock["sources"])
    if args.stage:
        stage(args.cache, args.stage, lock)
    else:
        evidence(args.cache, lock, args.evidence)


if __name__ == "__main__":
    main()
