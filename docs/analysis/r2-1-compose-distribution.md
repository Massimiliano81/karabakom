# R2.1 — Server and Studio image build

25 December 2026 · Accepted with limitations at `e5e924df5cb0333dfee3040882b1634dfcb11eaa` · [Roadmap](../../ROADMAP.md#r21--server-and-studio-image-build)

The maintainer accepted [R1.11 with limitations](r1-11-integrated-studio.md) and authorized R2 on a separate branch. The first increment extends the existing single-node deployment to POSIX build hosts. No public image, release or change to the installed registry is included.

## What changes

The [build and startup guide](../platform-deployment.md#build-and-start-server-and-studio) covers the default Server image and optional Studio Web assets. Both use the existing Dockerfile, entry point and Compose service. Windows retains its PowerShell build. The new shell build sends Docker only the recipe, launcher and a fresh payload. The offline license tool stages the JARs selected by its existing inventory, copies optional Web assets and verifies the assembled files and notices. No new runtime dependency or service is required.

## Level 2 verification

- PASS for shell syntax and four isolated tests. Run `sh -n infrastructure/docker/build.sh` and `python3 tests/packaging/test_docker_build.py -v`. The tests run the shell script and Python staging logic with temporary files. They substitute Maven, Flutter, Docker and the upstream inventory. They exercise both variants, image tags, notice packaging, context isolation, cleanup and rejection of missing Web files, symbolic links, invalid options and failed packaging.
- PASS for static inspection of the existing Compose YAML against the documented tag, Studio environment variable, loopback default, service user and read-only mounts. This does not verify Docker Compose interpolation.
- BLOCKED for actual packaging and startup. The host has Java 21 and lacks Maven, Flutter and Docker. The build stopped at its missing Maven check. No real artifact, license inventory, Compose startup, native macOS run or Windows rerun is claimed. Review was by the implementer only.
- UNCHANGED for semantic matching, authorization, registry storage, AI defaults and SDK behavior. No release evidence is inferred from earlier development images.

## Remaining checks before release

On a Docker host with the required toolchain, build both variants with distinct tags. Check their extracted payloads using the existing license verifier, including `--studio` for the Web image. Use an isolated installation, trusted TLS and a separate Compose project. Verify login, Registry, disabled Web in Server-only mode, failure when Studio is requested but absent, restart persistence and session invalidation. Do not initialize or replace an existing store.

The supported release image, [application logging qualification](r2-2-application-logging.md), readiness, physical failure and recovery, SDKs and all R1.11 follow-ups remain open.
