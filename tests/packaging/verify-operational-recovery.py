# SPDX-License-Identifier: Apache-2.0
"""Linux disposable HTTPS recovery drill. Never takes an installation path."""
from contextlib import contextmanager
import argparse
import errno
import json
import os
from pathlib import Path
import resource
import runpy
import select
import signal
import subprocess
from uuid import uuid4

from consumer_scenarios import fixture
from karabakom_provider import Client, ProviderError

provider = runpy.run_path(str(Path(__file__).with_name("verify-python-provider.py")))
shutdown = runpy.run_path(str(Path(__file__).with_name("verify-shutdown.py")))
NS = "urn:fixture:factory:"


def copy_store(source, target, digest=None, refuse=False):
    target.mkdir(mode=0o700)
    args = [fixture.JAVA, "-cp", fixture.CP, "org.karabakom.setup.ColdCopy",
            "restore" if digest else "backup", source, target]
    result = subprocess.run(args + ([digest] if digest else []), env=fixture.PROCESS_ENV,
                            capture_output=True, timeout=150, text=True)
    if refuse:
        assert result.returncode == 1 and "Cold copy refused" in result.stderr
        assert not result.stdout and not any(target.iterdir())
        return
    assert result.returncode == 0, result.stderr[-300:]
    value = result.stdout.strip()
    assert len(value) == 64 and (not digest or value == digest)
    return value


def ready(api):
    code, _, data = fixture.request(api.tls, api.rest.removesuffix("/api/v1/") + "/health/ready")
    return code, json.loads(data)["status"]


def client(api):
    return Client(api.rest.removesuffix("/api/v1/"), api.composition,
                  api.token("first", scope=provider["SCOPES"]), ca_file=str(api.work / "cert.pem"),
                  timeout=35, attempts=1)


def snapshot(api, attempts, replay):
    assert ready(api) == (200, "READY")
    sdk = client(api)
    receipts = [sdk.native("saved", provider["packet"]())]
    for key, args in attempts.items():
        receipts.append(sdk.technical(key, *args))
    assert all(r.replayed == replay for r in receipts)
    assert len({r.registration_id for r in receipts}) == 4
    try:
        sdk.native("denied", provider["packet"]().replace(b"fixture:native:", b"fixture:foreign:"))
    except ProviderError as failure:
        assert failure.status == 403
    else:
        raise AssertionError("Foreign resource accepted")
    pages = []
    for user, size in (("catalog", 4), ("limited", 3)):
        page = api.compare(user, {"capability": NS + "temperature", "includeUnavailable": True}, user)
        assert len(page["conditional"]) == size
        pages.append(page)
    return [(r.registration_id, r.digest, r.provider, r.received, r.composition) for r in receipts], pages


@contextmanager
def volume(directory):
    # A fresh mount is essential. Never consume space on the surrounding filesystem.
    root = directory / "fault-volume"
    root.mkdir(mode=0o700)
    subprocess.run(["mount", "-t", "tmpfs", "-o", "size=512M,mode=0700,nodev,nosuid,noexec",
                    "tmpfs", root], check=True)
    try:
        assert root.is_mount() and root.stat().st_dev != directory.stat().st_dev
        yield root
    finally:
        subprocess.run(["umount", root], check=True)


def exhaust(root):
    assert root.is_mount() and root.stat().st_dev != root.parent.stat().st_dev
    stats = os.statvfs(root)
    used = stats.f_blocks - stats.f_bfree
    # Shrink this private mount to its current usage plus at most one MiB.
    subprocess.run(["mount", "-t", "tmpfs", "-o", f"remount,nodev,nosuid,noexec,size={used * stats.f_frsize + 1048576}", "tmpfs", root], check=True)
    with (root / "reserve").open("xb", buffering=0) as reserve:
        try:
            for _ in range(512):
                reserve.write(bytes(4096))
        except OSError as failure:
            if failure.errno != errno.ENOSPC:
                raise
        else:
            raise AssertionError("Expected bounded ENOSPC")
    assert os.statvfs(root).f_bavail == 0


def lifecycle(work, installation, command, env, connect):
    installation.chmod(0o700)
    attempts = {}
    for name, revision in provider["ORIGINS"].items():
        key = name.lower()
        attempts[key] = (json.loads((work / f"{key}-source.json").read_bytes()),
                         key, uuid4(), revision, (work / f"{key}.json").read_bytes())

    @contextmanager
    def server(store, stage):
        args = [store if value == installation else value for value in command]
        args[1:1] = ["-XX:-CreateCoredumpOnCrash", f"-XX:ErrorFile={work}/hs-%p.log"]
        with (work / (stage + ".log")).open("wb") as log, subprocess.Popen(
                args, env=env, stdin=subprocess.PIPE, stdout=subprocess.PIPE, stderr=log) as process:
            try:
                assert select.select([process.stdout], [], [], 100)[0] and process.stdout.readline().strip() == b"READY", stage
                yield process, connect(store)
                if stage not in ("crash", "full"):
                    assert process.poll() is None, stage
                    process.stdin.close()
                    assert process.wait(timeout=60) == 0, stage
            finally:
                if process.poll() is None:
                    process.kill()
                    process.wait()

    with server(installation, "seed") as (_, api):
        original = snapshot(api, attempts, False)
        copy_store(installation, work / "busy", refuse=True)
    backup = work / "backup"
    digest = copy_store(installation, backup)
    copy_store(backup, work / "wrong", "0" * 64, refuse=True)
    print("Four receipts and scoped discovery saved. Busy and wrong digest refused.", flush=True)

    with server(installation, "crash") as (process, api):
        assert snapshot(api, attempts, True) == original
        acknowledged = client(api).native("after-backup", provider["packet"]())
        assert not acknowledged.replayed
        stream, _ = shutdown["partial"](api.tls, fixture.urlsplit(api.rest).port, "/api/v1/registrations", {
            "Authorization": "Bearer " + api.token("first", scope=provider["SCOPES"]),
            "Content-Type": "application/n-quads", "Registration-Version": "1",
            "Ontology-Composition": api.composition, "Idempotency-Key": "unfinished"}, provider["packet"]())
        with stream:
            shutdown["accepted"](process, mcp_handlers=0)
            process.kill()
            assert process.wait(timeout=20) == -signal.SIGKILL

    with server(installation, "restart") as (_, api):
        recovered = client(api).native("after-backup", provider["packet"]())
        assert recovered.replayed and recovered.registration_id == acknowledged.registration_id
        assert not client(api).native("unfinished", provider["packet"]()).replayed
        assert snapshot(api, attempts, True) == original
    print("SIGKILL restart preserved acknowledged work. Partial input left no receipt.", flush=True)

    with volume(work) as root:
        broken = root / "copy"
        copy_store(backup, broken, digest)
        with server(broken, "full") as (process, api):
            assert ready(api) == (200, "READY")
            sdk = client(api)
            exhaust(root)
            try:
                sdk.native("no-space", provider["packet"]())
            except ProviderError as failure:
                print("ENOSPC submission", failure.status, failure.code, flush=True)
                assert (failure.status, failure.code) == (503, "PERSISTENCE_FAILURE")
            else:
                raise AssertionError("Unexpected acknowledgment under ENOSPC")
            status = ready(api)
            print("After failed write", status, flush=True)
            assert status == (503, "NOT_READY")
            process.kill()
            assert process.wait(timeout=20) == -signal.SIGKILL

    restored = work / "recovered"
    copy_store(backup, restored, digest)
    with server(restored, "restored") as (_, api):
        assert snapshot(api, attempts, True) == original
        sdk = client(api)
        assert not sdk.native("after-backup", provider["packet"]()).replayed
        assert not sdk.native("no-space", provider["packet"]()).replayed
    print("Isolated restore preserved the backup boundary, receipts, authorization and search.", flush=True)


if __name__ == "__main__":
    if not __debug__:
        raise RuntimeError("Assertions required")
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--payload", type=Path, required=True, help="staged distribution with lib/")
    lib = parser.parse_args().payload.resolve(strict=True) / "lib"
    assert len(list(lib.glob("karabakom-ontology-*.jar"))) == 15
    fixture.CP = str(lib / "*")
    resource.setrlimit(resource.RLIMIT_CORE, (0, 0))
    fixture.run("native", provider_test=provider["configure"], lifecycle=lifecycle)
