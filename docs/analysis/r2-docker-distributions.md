# R2 — Server and Studio distribution checks

25 December 2026 · Accepted with limitations at `7f96f28c5de32ae2576c1af9f596ae104d6a39a0`. Docker and hardware checks deferred to the local environment · **Docker NOT_RUN**

[Roadmap](../../ROADMAP.md#r2--docker-distribution-checks) · [Consolidation](r2-consolidation.md) · [Build guide](../platform-deployment.md#build-and-start-server-and-studio)

The maintainer accepted consolidation with its outstanding checks. This change
tightens packaging verification and adds a disposable test. It leaves the
Dockerfile, Compose service, Server, Studio, defaults and permissions unchanged.

## Evidence on this worker

Both POSIX build commands stopped at the Docker prerequisite. No Docker CLI,
daemon socket or Flutter SDK was available. No image was built or started.
The following targeted checks cover only local inputs.

| Check | Result and boundary |
| --- | --- |
| Packaging | PASS. Both scripts passed shell syntax checks. All 27 packaging unit tests passed, including missing, empty and altered authentication files. |
| Server | PASS on a staged payload. 83 JARs and 113 notice files verified. The five Web requests returned 404. FirstStart refused requested but absent Studio assets without initializing the empty directory. |
| Server with Web fixture | PASS for serving files only. 83 JARs and 114 notice files including a test credit. The index, bootstrap script, application script and two authentication files returned 200. No Flutter compilation, browser rendering or real Web credit verification. |
| Shared contents | PASS. Identical names and SHA-256 values for all 15 ontology JARs from the shared development build. Independent clean image builds still need comparison. |
| HTTPS and persistence | PASS on both local processes. Native first start, liveness 200, readiness 503 during restricted bootstrap, discovery unavailable, one-time secret retrieval, authenticated installation-only status and nonempty application log. After process replacement the previous session returned 401 and the saved credential worked again. |
| Compose orchestration | PASS with simulated subprocesses for both command sequences, rejection of a repeated container ID and cleanup. No Docker runtime evidence. |

For the local run we refreshed Setup and Server classes with javac 27 in a
disposable copy of existing development JARs and staged both payloads through
[the verifier](../../tests/packaging/licenses.py). The Web fixture used the
checkout's authentication files and index with a local base path. Its Dart
output, bootstrap script and Flutter credit were placeholders. Never ship this
fixture. The real entrypoint ran with each payload mounted at /opt/karabakom
in a private Linux namespace. A local adapter supplied process start and
secret retrieval to the same HTTPS checks used by the Docker test. It used
loopback, temporary certificates, one private installation per variant and
two processes per installation. This does not exercise Alpine or Docker UID,
volume ownership, health probes or network bindings.

## Repeat on a clean Docker worker

Use a disposable POSIX checkout with JDK 27, JAVA_HOME, Maven 3.9, Python
3.10+, Flutter 3.44.8 and a local Docker Engine with Compose v2. Make the
temporary directory available to Docker for read-only bind mounts. Allow
access to the build dependencies and base image. Run from the repository root.

```sh
python3 tests/packaging/verify-docker.py
```

[The test](../../tests/packaging/verify-docker.py) invokes the existing clean
build twice with a shared Maven output timestamp. It uses unique local tags,
random project names, loopback ports, private temporary TLS material and
fresh named volumes. It recreates the container, checks the session boundary,
checks the log file, extracts the application and verifies its notices,
JARs and required Web files against the build. It compares ontology digests
across variants. It removes only the disposable projects and their volumes
on normal completion or handled failure. Images stay local for inspection.
Retain image IDs, the build timestamp, platform and sanitized output.

## Still required

**NOT_RUN** — Actual image builds, package inventory on Alpine, real Compose
startup and recreation, health transition to ready after external identity
configuration, real Flutter login and authorized Registry access. Follow the
[installation guide](../platform-deployment.md#first-local-start) on separate
configured installations for that walkthrough. Record log rotation, access
controls and persistent registry data. Bootstrap deliberately allows only
installation administration. A successful bootstrap is insufficient for
normal service qualification.

Self-review only. Independent review, physical recovery, distribution rights,
the offline comparison and fresh R3 evidence remain open. No publication or merge.
