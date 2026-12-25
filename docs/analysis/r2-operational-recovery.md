# R2 — Operational recovery

25 December 2026 · Accepted with limitations at `d06e12528b077c93c6ef4c2707cc8475d9a4c7da` · **Release blocked**

[Roadmap](../../ROADMAP.md#r2--operational-recovery) · [Operator procedure](../platform-deployment.md#respond-to-a-storage-incident) · [Storage decision](../adr/0029-immutable-acquisition-evidence.md)

The maintainer accepted [distribution and source work](r2-distribution-sources.md)
with limitations. This increment changes test fixtures and documentation only.
Server behavior, SDKs, authorization, AI defaults, on-disk format and the
single distribution with 15 ontology modules are unchanged.

## Scope and evidence

Targeted Level 2 checks and packaged Level 3 scenarios on disposable Linux
state. No overall Level 3 or release PASS. Java 27, staged development JARs,
Python Provider and Consumer development wheels, synthetic credentials and
local TLS. The staged Setup initially lacked ColdCopy. For recovery and
first start we refreshed Setup and the Server AiProviders classes directly
from this checkout with javac and jar in a disposable copy (83 JARs).
Other packaging scripts use their existing Server target. These inputs
require fresh qualification on the final build.

| Scenario | Evidence |
| --- | --- |
| Cold copy | PASS. An open installation refused backup. A wrong digest refused restoration. Both destinations remained empty. |
| Interrupted intake | PASS. After backup, one Native submission completed. With a second HTTP body still incomplete inside the handler, the test killed the writer with SIGKILL. The first key replayed the same ID on restart. The incomplete key was fresh. This does not cover a kill during database commit. |
| Full volume | PASS. A restored clone ran on a dedicated tmpfs. The kernel refused a bounded write with ENOSPC. A new submission returned HTTP 503 PERSISTENCE_FAILURE and readiness returned 503 NOT_READY. The clone was discarded. |
| Isolated restore | PASS. A fresh destination reopened using the trusted digest. Native, OpenAPI, MCP and A2A requests replayed the same IDs, digests, provider, receipt times and composition. The post-backup and full-volume keys were fresh on this restore. This establishes the backup boundary only. |
| Access and discovery | PASS. A foreign submission was denied with 403. The separate seeded catalog returned four conditional matches for one caller and three for the restricted caller, with matching REST and MCP results before and after recovery. The intake samples were supplied documents. They did not populate this search catalog. |
| Shutdown | PASS on the final full script. REST and MCP drained, the receipt reopened, concurrent shutdown released one installation, startup cleanup and explicit close errors were checked. Protected reads, writes and queued work drained. The 120-second warning retained ownership until release. The terminal error was reported without the injected message. |
| Logging | PASS. Console output, audit separation, rotation, compression, retention, archive limit, levels and startup failure. |
| First start | PASS. Banking, Insurance, Manufacturing and Native initialized once and rejected repeat initialization without file changes. Native served placeholder Studio assets and accepted the one-time administrator login over HTTPS. |
| Installed Python Consumer | PASS. Restricted and broad REST/MCP projections, lease expiry and return, filters, concept access and description checks on the local fixture. |
| Packaging | PASS. 26 Python tests and the packaged integration examples. |

## Repeat on a disposable Linux worker

Set JAVA_HOME and PATH to JDK 27. Build the packaged Server and ontology
targets. Set PAYLOAD to a staged distribution with lib/ including Setup,
Server and all 15 ontology modules. Use a Python environment with the
project's Consumer and Provider wheels, cryptography and jsonschema. Enable
local loopback, user namespaces, private mount namespaces and tmpfs.
Use normal Python assertions and allow several minutes for shutdown.

```sh
python3 -m unittest discover -s tests/packaging -p 'test_*.py'
python3 tests/packaging/verify-logging.py
python3 tests/packaging/verify-first-start.py "$PAYLOAD"
python3 tests/packaging/verify-python-consumer.py
python3 tests/packaging/verify-integration-examples.py
python3 tests/packaging/verify-shutdown.py
unshare --user --map-root-user --mount --propagation private \
  python3 tests/packaging/verify-operational-recovery.py --payload "$PAYLOAD"
```

The drill creates its own installation. The fault volume starts at 512 MiB
and shrinks to current use plus 1 MiB. The reserve loop is bounded at 2 MiB.
If mounting fails, stop. Never substitute a shared or production volume.
The test checks the mount boundary and uses a separate, untouched backup.

## Review and next evidence

External JVM attachment timed out during initial shutdown checks. The Java
fixture now reports only handler counts over its local control pipe. Another
fixture mixed application events with lifecycle markers. Its logs now go
to stderr. The explicit close test verifies the injected cause in process.
An earlier run failed because the old terminal assertion expected the raw injected message in application logs. The revised terminal hook test checks the error category and absence of raw exception
detail in logs. No production diagnostic endpoint was added.
The strict repeat of the volume test and the final shutdown run used
-XX:TieredStopAtLevel=1 for the child JVMs. No timing claims are inferred.

**NOT_RUN** — Physical device failure and recovery under ADR 0029. The
worker exposes no disposable block device or Docker daemon. On a dedicated
test host, capture a baseline of identities, grants, revocations, decisions,
receipts and scoped results. Keep a verified offline copy on separate media.
Record an actual storage fault, affected request outcomes, readiness and
containment. Recover to healthy storage following the operator procedure.
Reconcile changes since the backup and compare with the baseline before
reopening access. Preserve sanitized evidence for R3.07 and R3.12.

Both Docker variants, a complete decision and revocation history, an
independent deployment, final release artifacts and independent review are
outstanding. Earlier rights, delivery, desktop and deferred Luna checks
remain open. No merge or release.
