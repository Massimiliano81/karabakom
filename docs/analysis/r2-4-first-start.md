# R2.4 — First local start

25 December 2026 · Accepted with limitations at `5552a8c31365b221ee018937aa7467d41cc40b1a`. All outstanding checks remain required. · [Roadmap](../../ROADMAP.md#r24--first-local-start) · [Instructions](../platform-deployment.md#first-local-start)

The maintainer accepted [R2.3](r2-3-server-readiness.md) with its outstanding checks. This step covers one local installation. It reuses Setup, the four existing domain templates, the Server TLS loader and Studio asset validation. Normal startup remains unchanged. Only an explicit initialization can create a configuration in an empty installation directory. The operator retrieves the initial credential separately. No automatic trust, publisher grants, external identity, store initialization, AI activation or release.

## Level 2 evidence

- Compiled the Server with Java 27 against existing packaged dependencies and staged the distribution with the selected resources. The packaging check verified 83 JARs and 110 notice files.
- Ran `python3 tests/packaging/verify-first-start.py PATH_TO_STAGED_PAYLOAD` with a disposable localhost certificate. Missing TLS and missing requested Web assets failed before writing configuration. Banking, Insurance and Manufacturing initialized without Studio. Native initialized with fixture assets. Repeating initialization failed with file contents preserved in each case.
- The staged Server served HTTPS on loopback. Liveness returned 200, readiness 503, bootstrap was true, Studio fixture returned 200 and discovery was unavailable. Credential retrieval succeeded once and failed on repeat. Web-origin login returned 204. The password was absent from initialization stdout and captured Server logs.
- Seven Python helper tests passed with simulated Docker commands. Four existing Docker build script tests passed. Checked Compose YAML, Maven resource declarations and the patch locally.

## Before release

Run the full Maven build and tests, build both images, verify volume ownership and protected TLS mounts on Docker including Windows, and repeat first login with the actual Studio build. Exercise stop, restart, failure recovery and transition to normal operation with configured identity and a new store. Independent review and earlier release checks remain open. No live Docker result is claimed.
