# Step 24.10 — Minimum Runtime Availability acceptance

**Qualification:** Standard, delta-first. **Recommendation:** PASS for maintainer review. Step 24.8.3 remains the accepted baseline; Step 24.8.1.1 physical storage failure and recovery remain deferred to Step 27.

## Reused implementation and scope

Step 21 already supplies authenticated provider-scoped registration, stable provider and instance identity, exact published revision pins, generation-fenced leases, heartbeat renewal, monotonic expiry, in-memory cleanup, publication eligibility, authorization, SDK calls, and trusted lookup. Discovery already has operational and `includeUnavailable` catalog modes, the `availability` response field, REST and MCP parity, and a current-publication check. OpenAPI, MCP and A2A importers publish exact owned bindings without creating runtime instances. No production code, protocol, semantic artifact, Maven module, dependency, persistence path, scheduler, endpoint or lifecycle state changed.

The missing qualification was a current packaged proof that an authenticated owner can attach and renew a native lease for **each** imported protocol's published binding, while unauthorized registration and heartbeat fail and withdrawal still hides the entry. The existing packaged importer driver now performs those checks for all three protocols. The native Step 21 and discovery mechanisms are reused unchanged.

## Supported semantics

| Observation | Existing representation and discovery result |
| --- | --- |
| Eligible authenticated active lease for the exact published provider, asset, offering and binding | `ACTIVE`; operational discovery includes the entry. |
| No lease after acquisition or publication | `NO_ACTIVE_INSTANCE`; authorized catalog discovery includes the published entry, operational discovery excludes it. |
| Previously established lease expired | Runtime renewal can return `EXPIRED_LEASE`; trusted lookup excludes it. Catalog discovery reports `NO_ACTIVE_INSTANCE`, which does not distinguish it from no prior lease. |
| Runtime store unavailable | Authorized catalog discovery reports `UNKNOWN`; operational discovery fails. |
| Withdrawal with a still valid lease | No discovery result. |

A lease is provider-reported presence. It does not verify endpoint health, reachability, latency or business execution. Lease expiry does not remove semantic knowledge, historical revisions or acquisition evidence. The default operational discovery behavior is unchanged.

## Qualification evidence

| Check | State | Evidence |
| --- | --- | --- |
| Java 27 offline reactor | PASS | `mvn -o -B -q clean verify`, exit 0. 26 projects; 67 Surefire XML suites; 966 cases and distinct `(classname,name)` identities; zero failures, errors, skips or duplicates. Exact set equality with [accepted 966 identities](a2a-functional-completion-test-identities.json), zero missing and zero added. `%TEMP%/kb2410-reactor.log`, SHA-256 `9596e4780e12a63bf529d5ce71baca44606ee2d485d33bacb98c6b2da1e3152a`. |
| External runtime dependencies | PASS | All 55 accepted coordinate, JAR and SHA-256 triples in [the retained inventory](a2a-functional-completion-runtime-dependencies.json) match local Maven artifacts; no POM change. |
| Imported Banking, Insurance and Manufacturing; OpenAPI, MCP and A2A | PASS | Nine Java 27 authenticated packaged HTTPS runs of `tests/packaging/discovery/import_publication_parity.py` with `--source-type` and sector arguments. All exited zero. Each checks publication without a lease, catalog and operational filtering, active registration, forbidden reviewer registration and renewal, successful owner renewal with a later expiry, exact binding association, withdrawal with a valid lease, and REST/MCP parity. Logs: `%TEMP%/kb2410-{openapi,mcp,a2a}-{banking,insurance,manufacturing}.log`. |
| Semantic publication and governance boundary | PASS | The same nine packaged runs observe pending entries absent, published entries visible to authorized catalog discovery without leases, operational filtering until authenticated registration, and withdrawal hiding entries despite an active lease. No ontology, SHACL, mapping, edition or graph-composition input changed; separate OWL and SHACL qualification is NOT_APPLICABLE to this delta. |
| Expiry and lease fencing | PASS | Current reactor `MemoryRuntimeStoreTest` advances a deterministic elapsed clock: expired renewal fails, candidate lookup excludes the expired replica, active renewed replicas remain, and an old generation cannot affect replacement. Step 21 packaged runtime evidence also covers unauthorized and unrelated binding registration. |
| Native packaged REST discovery | PASS | Fresh Java 27 `qualify.run(work)` of the existing discovery driver exited zero. Its authenticated packaged observation reports three, then four established live bindings and direct invocation while the withheld fourth is invisible. `%TEMP%/kb2410-native.log`, SHA-256 `8dd90a54430015b3254daf473140a680c9ba54a39d99b4ab450934898f6e14da`. |
| Native packaged REST/MCP parity | PASS | Fresh Java 27 `qualify.run(work, gold_set=True, authority=True, parity=Parity())` exited zero. Authenticated `GOVERNED_PARITY` compared REST with MCP discovery on the native authority fixture. `%TEMP%/kb2410-native-mcp-corrected.log`, SHA-256 `1a157a774d3d7fcef3795714ff18be43c4689484a442b20a64efa0cace3863c6`. |
| Other importer, ontology upgrade, storage, shutdown, secure acquisition and performance campaigns | NOT_APPLICABLE | No affected implementation or relevant input changed; prior accepted evidence remains historical for its own inputs. No previous campaign was reopened. |

The A2A packaged publication search took 71.763–87.111 ms on REST and 55.421–61.446 ms on MCP across the three sectors, all PASS under the 2,000 ms configured deadline. The 2,000–4,000 ms warning band and above-4,000 ms failure band were retained; no deadline hardening was performed. The packaged driver compares authenticated REST search results with MCP `semantic_search` for each availability stage.

The nine packaged logs are identified by their SHA-256 values in Banking, Insurance, Manufacturing order: OpenAPI `64ea8c4f5dc1650cdaa0afd19f3f1248c80a28634ff0d8371e69a09edad34136`, `69a50a90b54ef09d8b4b85cf5c315c9581fc5a77a6464de68ce6bb1ce1cb6747`, `a10b5cca9282e82b130dba7c69777619d8d72e165235edf37b224da9a13c9c36`; MCP `43ab0e5428db49562c75049ef0144e4d1f676df321aa8b7b2158d3db4659b895`, `ea91a82bd08db499cf480ff4b2c8346ce20d5e062f6820fb0053bd5f4b0a065c`, `052a9f8099fcc6838d971976013a914edca3a32cafd7211ca1eccb23f30ddb59`; A2A `ca574302397002dcfc4738723a86a112734d0a4e6a27c3d84fa34897dc525d09`, `a85edfeedcc6a891d2a5da3b9160309c473ad8c4b0867006be59e2ae0c314123`, `7c195969acb3efd660f20953ccf9bd89c3104905267a8b1d35cebdc`.

The first native MCP invocation used the default Banking profile with the MCP launcher and failed at startup because its package lacks the Banking distribution. This was an invalid fixture selection, not an availability observation: `%TEMP%/kb2410-native-mcp.log`, SHA-256 `6f4e89003fb629ad59b407f999fd7e8301ca9f0b66a43e57c79eac4f4e56fd58`. The corrected supported authority-profile invocation above passed. The failed result is retained as FAIL for that invocation.

## Review, inventory and limitations

The one independent review found no production defect. It found two qualification assertions that would overclaim evidence: a stable binding ID did not prove an unrelated *published* binding mismatch, and `>=` allowed a renewal with unchanged expiry. The misleading mismatch probe was removed; the renewal assertion now requires a strictly later expiry. Step 21's existing binding mismatch evidence remains the applicable negative check. The generated syntax-check bytecode was removed. The complete task diff is limited to this report, the packaged importer fixture, the runtime and discovery guides, and `ROADMAP.md`; there are no new production files or dependencies.

Operational limitations remain process-local leases, no independent endpoint health observation, shared provider credentials within a provider, lease loss on restart, and a catalog `NO_ACTIVE_INSTANCE` value that does not encode prior expiry. Physical storage failure and recovery remain NOT_RUN until Step 27. The next increment is Step 24.11 after maintainer acceptance.
