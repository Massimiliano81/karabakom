# Step 22.5 — Grouped Contract & Historical Schema Compatibility

## 1. Repository and regression baseline

The working branch was `main` at `c53c946c4355f53fd47ad26516dc47253fc3f3e9`. The index matched HEAD. The working tree contained prior tracked edits and untracked Discovery, Runtime, Registry, persistence and packaging sources. The retained Step 22.4.1 release checkout supplied the baseline Surefire XML. It contained 645 distinct class/name pairs, with zero failures, errors or skips. Baseline comparisons use those identities and the working-tree bytes, including untracked historical reports.

## 2–5. Representation, component reuse and correlation

Each Capability parameter has slot-level participation bounds. A Data schema revision describes one repeatable observation. Its Data elements have within-observation bounds. An Interface binding owns its operation selection, observation containers and field correspondences. The grouped publication profile requires explicit semantic references. The accepted batch fixture in `interface/bindings.ttl` and `interface/observations.ttl` cites the schema on the container and the individual element on each correspondence. ADR 0013 explains these separate scopes.

The previous evaluator compared scalar fields to parameters. Technical inspection could return a container but binding assessment treated any grouped field as unsupported. The new `ContractCompatibility.Member` identifies a collection parameter, an optional exact container, cardinality criteria and an optional relative pointer. Existing v1 scalar constructors and payloads remain supported. `ObservationCompatibility` partitions requested members by parameter and checks one container at a time. Every mandatory member in an allocation shares the slot, schema, dataset pin and binding-owned observation. Without a container pin it tries visible candidates in identity order and retains the best complete assessment. Every selected member has an actual correspondence.

The evaluator projects the cited member's Data role, identifier scheme, unit and datatype and its schema's subject and temporal basis for the existing directional field comparator. It reuses that comparator's exact Data pin and mapping checks. The temporary model is local to the comparison. DiscoveryService retains its existing candidate query, authorization, ontology comparison, usage checks, runtime lookup and final head check. No domain dispatch, persistence write, new module or provider invocation was added to Discovery.

## 6–7. Mandatory members and multiplicity

For outputs, a positive member minimum requires that many guaranteed values within each observation. Repeated demands for the same element consume a cumulative allocation. Different field selectors cannot multiply an element's guaranteed count. A zero-minimum requested member may be absent or have an unsupported representation. An optional-only group supplies insufficient evidence for a positive collection. Unknown, contradictory, concealed and explicitly unsupported mandatory evidence prevents an established result. The existing conditional inventory outcome remains available for capability-only searches.

The collection minimum counts contract slot occurrences. A required slot containing an array can provide one collection with zero rows. A positive requested observation count therefore remains unresolved. Element maxima and slot bounds are checked separately. For inputs, the supplied collection count must satisfy the applicable provider bounds. The schema must accept the offered value ranges, and each required element must be present. Available scalar fields retain their independent augmenting-path assignment. Grouped member requests cannot become scalar occurrences. Uninterpreted constraints on the whole structured input prevent establishment.

## 8–9. Historical schema and Data membership

Only the active authorized model supplies candidates. Container and correspondence citations select named individuals in the authorized definition view captured in the same store read. A dataset request must select the candidate dataset revision and its asserted schema. Membership requires the selected schema's `hasElement` edge and the Data element definition. A similarly named successor cannot replace it. The dataset schema link is also checked when the request omits a dataset pin and the candidate declares that link.

The historical component test reads the accepted batch interface as active facts and the banking Data fixtures as a separate reference model. The governed packaged fixture publishes a schema, a successor with a fresh currency element, a dataset still pinned to the original, and the offerings over secured registration and Registry operations. Publication is additive. With the server stopped, the qualification uses the administrative store membership API to move already-published schema/member graphs into reference membership. The schema bytes and reviews do not change. The restarted server resolves those definitions over HTTPS. This administrative membership transition is part of the test setup.

## 10–12. Representation, governed mapping and explanations

The parent and member selectors use JSON Pointer in the supported path profile. Both selectors must identify a bounded nonempty path, the correspondence must cite the exact element, and its location and owner must agree with the container. A nested pointer such as `/record/nominalAmount` stays within one observation. Independently repeated logical subgroups have no parent-occurrence identity in the accepted vocabulary. The HTTP parser explicitly rejects a nested group criterion. Other selector languages can be reported as unsupported. REST, MCP and A2A still use the common binding model.

MappingCompatibility uses the original revision, directed endpoint roles, owner, context and authenticated effective review. Group correlation and multiplicity must independently hold. An approval for a different element, a successor or a BROADER relation cannot supply an exact member match. Evidence includes the consumer's request index, parameter, schema/element pin, container, correspondence, pointer, guaranteed minimum, cumulative allocated values and applicable finite bounds. Review and endpoint evidence use the existing mapping witness. The offering, contract, binding, operation, eligibility and runtime observation are on the candidate. Missing evidence carries a reason code without a fabricated allocation.

## 13–16. HTTPS proof, domain fixtures and confidentiality

The packaged qualification uses provider-owned N-Quads, secured registration, independent Registry publication, authenticated review inspection and issuance, and a separately authorized review publisher. The compatible banking fixture carries four required fields on one collection. The other compositions use three. The split offering carries the same fields on two disjoint containers. Its amount selector even matches the requested nested pointer. Neither candidate enumeration nor an exact container pin can use the split fields as one observation. A separate control asks for the selector that is available only in the other collection. Another changes just the currency element to its successor.

The native-only installation removes optional sector artifacts from its classpath. The insurance packet uses enterprise-local claim, claim identifier, settlement amount and settlement currency designations. Manufacturing uses machine, machine identifier, per-instant grain and a temperature in degrees Celsius. Banking requires the loan identifier, outstanding principal and its qualifying currency. A separate nominal-amount member exercises F01 without equating nominal and outstanding principal. All use the same evaluator. The consumer without the currency element grant must receive no positive row and no serialized hidden element identity. The split result and the mapping lifecycle are checked by the actual HTTPS client.

The independent final banking qualification exited 0. Request SHA-256 `0a4dd34676dc24786970286f8c35e7c77f3374b152afd5ee679a26f35b8d321c` returned one compatible result after approval and zero after targeted revocation. Both measurements used the same request bytes.

| Published decision | Review | Published snapshot | Verified cold archive SHA-256 |
| --- | --- | --- | --- |
| Approved | `0c6655a9-34a8-4e62-8f36-21817417b8d7` | `ff959da1-b303-4fae-a626-f8c98d0d3449` | `d9273f0925ed4293103e994ed477e382e0af5e5b4733f2edc256a63d1de6ca2b` |
| Revoked | `0c391b0c-9b62-47de-8e99-02f3f373952d` | `872e335d-0a5a-498c-90d6-3e171f05562e` | `97858aef7c0c198a4ab6316f7a1eb73eb20e665c1e37d206ecdac0a6e095e99a` |

The schema-owned endpoint selected `urn:demo:first:nominalAmount` on `urn:demo:first:schema1`. Its target cited the FIBO Loans principal property. Selecting outstanding principal instead of nominal amount with the same mapping did not establish the result. The separately approved BROADER control produced zero compatible rows. Direct historical banking discovery took 383.250 ms. Grouped HTTPS after verified cold restore took 129.342 ms for the approved snapshot and 100.146 ms for the revoked snapshot.

## 17. Workload protection and observed performance

Requests retain the combined 16-field limit. Candidates retain their policy limits, binding projection allows at most 32 visible correspondences and input completeness scans at most 64 schema elements. The accepted JSON Pointer subset allows up to 16 segments and 512 characters. Explicit cardinalities are compared arithmetically. They do not expand occurrences into an unbounded allocation tree. The schema search stays within the 256-subject and 8192-triple store projection. Mapping lookups share the existing evaluation cache and snapshot guards. Requests retain the existing explanation byte limit and cooperative deadline checks.

A separate Jena/TDB2 probe opened the retained banking installation and requested only `schema1`, `nominalAmount`, `currency` and `loanId`. At snapshot `5389c9de-9687-4888-8e93-9d1f55a9ef32`, all three reads returned zero active triples and 24 reference triples from four subjects. Elapsed times were 22.067, 9.326 and 4.954 ms. These are local synthetic observations.

## 18–21. Recovery, mapping regressions and integrity

The separate five-store qualification reopened disposable predecessor copies and checked digest-verified cold restores for native, banking, manufacturing, insurance and cross-domain stores. Direct logical comparisons returned zero for all five. Application reads, writes and receipt replay ran against disposable stores. The originals remained the inputs. The grouped restore proof exports the approved and subsequently revoked state and compares Discovery over HTTPS in new JVMs with both the original and restored membership.

All 336 tracked ontology paths were fingerprinted before edits. The packaged composition tuples compare document, graph and quad counts and composition digest with Step 22.4.1 for all 13 configurations. Direct Jena reads counted Core 115, Asset 39, Capability 131, Data 58, Interface 167, Mapping 144 and Governance 165 triples, totaling 819 across the seven universal modules. Discovery's external classpath matched the baseline, including Jena 6.3.0, libthrift 0.25.0 and Nimbus JOSE + JWT 10.9.1. No dependency or SDK boundary changed in this step.

## 22. Code hygiene and documentation

The binding assessment now selects the exact grouped correspondence instead of requiring a unique field for the entire collection slot. The scalar-only fallback still handles legacy requests without a member witness. Constructors used by v1 callers and the legacy findings projection remain available. No ontology, historical report, ADR, license, snapshot or digest was removed. The shared scalar comparator, input allocation and effective review implementation remain in use. The harness shares one archive and restart cycle across the scalar and grouped queries on each mapping state. The banking review fixture provisions the one provider it registers. Removing unused provider grants kept the expanded configuration within the existing YAML reader limit. The earlier unqualified statement about grouped allocation and the outdated designation-only OpenAPI description were replaced. The active Discovery guide contains an executable v1 field example. The root roadmap points to this report.

## 23–24. Executed verification

The final workspace ran `mvn -o -B clean verify` under Eclipse Adoptium Temurin Java 27.0.1. The 21-project reactor exited 0 in 4 minutes 28 seconds. Surefire recorded 647 distinct tests with zero failures, errors or skips. All 645 baseline class/name pairs were retained. The two additions were `ContractCompatibilityTest.historicalCollectionMembersStayWithinTheSameObservation` and `ContractCompatibilityTest.inputCollectionMustCoverEachRequiredSchemaMemberAndFitProviderBounds`.

The complete packaged harness invokes the governed Discovery harness as its last step. Earlier independent targeted banking and native runs also exited 0. The final package run uses the final workspace build. An intermediate source-copy run was stopped when review identified an alternative-correspondence case requiring evaluation of a later witness. That interrupted run does not count towards acceptance. Verification logs are retained under `%TEMP%/karabakom225-evidence`. The investigation retained the failed first admission (missing required parameter label) and the interrupted insurance catalog read (EOF before any response headers after HTTP 429). The fixture now supplies the SHACL-required label. The catalog read uses the harness's existing bounded retry for read-only requests on a closed pooled connection. A later packaged run reached the last banking installation and failed at YAML startup because the expanded grants exceeded 65,536 characters. Provisioning only the banking review provider reduced its observed configuration size to 50,999 bytes. The five-provider gold-set and fourth-provider enrollment configurations were retained.

The final uninterrupted `python tests/packaging/verify.py` exited 0. Its included governed harness completed each installation. It retained the original banking request digest `9857c4f57c3c8645c97240bcefdc97c9a591fcb578e35baa0cdbe568ff4787e9`, reproduced the 409 stale-head race, and established one gold-set result among five active providers. The standalone final banking proof also exited 0. The final complete run observed these grouped historical HTTPS results.

| Composition | Semantic snapshot | Elapsed ms |
| --- | --- | ---: |
| native-only | `da808f19-fdcf-4ad9-abba-23134c9c08c1` | 308.069 |
| manufacturing | `9d79c0cf-4f17-409d-a465-6e69a34c94a1` | 382.196 |
| insurance | `11ae35b6-6859-4b70-a52c-74c90bb303bc` | 425.374 |
| banking | `4579b603-a15e-4f63-ad81-f5c522e13465` | 326.233 |

The complete run returned one compatible result after review `a1d688c2-ef7e-4171-9854-c37c83018070` and zero after targeted revocation `ea529940-b923-4688-890a-72f4d75f0e0e`. The grouped request digest matched the independent banking run. The same approved and revoked outcomes survived both JVM restart and verified cold restore. The following log files under the evidence directory retain the command output.

| File | Command or observation |
| --- | --- |
| `acceptance-reactor.log` | Final offline clean Maven verification |
| `complete-packaged.log` | Final complete packaged verification, including the governed HTTPS harness |
| `acceptance-banking.log` | Independent final banking registration, review, Discovery, revocation and restore sequence |
| `recovery.log` | `python tests/packaging/verify-upgrade.py qualify . <originals> <archives>` for all five predecessor stores |
| `historical-read.log` | Bounded historical subject reads |
| `baseline.json` | Initial SHA-256 for the ontology paths, existing analysis files and Git index |

All 33 pre-existing Markdown analysis reports, including the 32 predecessors of the authenticated-selector report, retained their initial bytes. The index SHA-256 remained `5cb6144efac18f3f1b3b52ddc134834aebf812ae15e98698f375bb9342246171`. No refs or staging entries were created or changed.

## 25. Representational limits

A positive field-level assessment describes each observation in an admissible exchange. It cannot certify row count, payload conformance, selector execution or a relationship between independent nested arrays. Exact scoped Data pins are required for grouped comparison. The supported pointer subset excludes empty tokens. Unknown finite maxima, ambiguous identities and insufficient authorization can leave comparisons unresolved. No aggregation-duration, distribution, authority issuance or production-capacity claim follows. The first functional Semantic Discovery milestone remains open.

## 26. Acceptance matrix

| Criterion | Result | Executed evidence |
| --- | --- | --- |
| Supported group identity | Verified | The historical batch component returned `rowAmount` on `rows` for `observations`. HTTPS checked the number of member witnesses on each compatible row. |
| Required and optional members | Verified | Removing the currency correspondence suppressed establishment. The same optional unrepresented field and optional unsupported notation left the amount request established. |
| Unknown and unsupported members | Verified | Hiding the required currency element removed the member witness. Replacing the required notation returned UNSUPPORTED. A concealed HTTP consumer received no hidden element identity. |
| Slot cardinality | Verified | The batch contract's one mandatory collection failed a two-collection requirement. Requiring a nonempty array yielded `OUTPUT_OBSERVATION_COUNT_UNKNOWN`. |
| Member cardinality | Verified | Minimum and maximum one passed. A missing finite maximum returned unknown. An offered maximum of two exceeded the ceiling of one. A maximum below the declared minimum failed closed. |
| Allocation and reuse | Verified | Two amount requests failed against one guaranteed value. A complete unpinned collection beat an incomplete alternative. Two complete currency-only allocations consistently selected `otherRows/otherCurrency`. Scalar augmenting-path tests retained their original identities. |
| Input direction and completeness | Verified | Four supplied members on an input-argument container established the accepted batch structure. An excessive member maximum failed. Removing a required member returned incompatible, and hiding its definition returned insufficient evidence. |
| Historical definitions | Verified | After schema retirement the current dataset resolved `schema1` from reference membership. The catalog regression also rejected a stale head and excluded historical-only active leases. |
| Data membership and successor exclusion | Verified | The older slot/correspondence cites the original element. Replacing just the requested currency with `successorCurrency` yielded zero compatible rows. |
| Scalar attributes within a group | Verified | A supplementary final-build read of the accepted batch fixture established the loan identifier. Four isolated changes returned INCOMPATIBLE with `OUTPUT_IDENTIFIER_SCHEME_DIFFERS`, `OUTPUT_DATATYPE_DIFFERS`, `OUTPUT_TEMPORAL_BASIS_DIFFERS` and `OBSERVATION_GRAIN_DIFFERS`. |
| Relative selectors | Verified | `/record/nominalAmount` passed. A currency selector belonging to the other collection failed. The binding assessment retained the selected correspondence and checked operation completeness. |
| Nested logical groups | Verified boundary | The secured request with an independent `nestedGroup` criterion returned HTTP 422 and `UNSUPPORTED_CRITERION`. |
| Positive and split-group HTTPS | Verified | Secured intake and governed publication admitted distinct complete and split offerings. Unpinned search returned the complete row. The split offering appeared only among non-established results. |
| Governed group substitution | Verified | The schema-owned nominal-amount review, request digest, decisions, snapshots and physical archives are recorded above. Wrong member and wrong schema controls failed. |
| Revocation and explanations | Verified | Unchanged request bytes lost compatibility after the targeted decision. The recovered witness list and public review evidence matched the live result after restore. |
| Native-only and sector neutrality | Verified | The final complete run established all four grouped historical HTTPS results listed above. The independent banking run also passed. All used a single evaluator. |
| Confidentiality and consistency | Verified | Restricted fourth-provider discovery, concealed mapping evidence, hidden required historical member, combined-domain consumers and concurrent head-change checks ran over the existing protected paths. |
| Mapping and provider regressions | Verified | The five selector families, both F01 endpoint forms, approved BROADER rejection, approval/targeted revocation, provider-side invocation and five-provider banking gold set ran. The gold set contained one compatible current-principal provider. |
| Existing Discovery contracts | Verified | Retained regression identities include scalar input assignment, class comparison in both directions, protocol preference, catalog-only bindings and unknown runtime availability. |
| Historical recovery | Verified | All five predecessor qualifications exited successfully. Both approved and revoked grouped states survived verified reload and a fresh server process. |
| Workload and timing | Verified | Bounded request, selector, projection and allocation checks plus the historical-read and real HTTPS observations above. No production capacity claim. |
| Platform integrity | Verified | 13 matching composition identities, 336 byte-identical tracked ontology files, seven native modules, 819 metamodel triples and unchanged external Discovery classpath. |
| Source and documentation hygiene | Verified | Both Git whitespace checks passed. The closed OpenAPI document parsed and every local reference resolved. Active documentation, examples and the implementation diff were reviewed. |
| Full Maven reactor | Verified | 647 distinct tests, all 645 prior identities retained, zero failures, errors or skips. |
| Complete packaged run | Verified | The uninterrupted final command exited 0 after the last banking review and restore scenario. |

The next architectural decision and implementation phase is Step 22.6 � Aggregation Interval Metamodel Extension. It requires separate approval.

PASS � Step 22.5 complete. Grouped Contract & Historical Schema Compatibility accepted.
