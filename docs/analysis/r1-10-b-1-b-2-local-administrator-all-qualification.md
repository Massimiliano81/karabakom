# R1.10.B.1.B.2 Local Administrator ALL qualification

**Result:** PASS within the documented Native backend scope.

The verification baseline was `c5a05ac7bf1631eb7c6330bb3cae68e598f6ec75`
on `main` with the existing uncommitted B.2 implementation. Qualification
uses Level 3 of the [testing strategy](../engineering/testing-strategy.md)
because the milestone crosses authentication, public transport, Registry
governance, TDB2 persistence and semantic projection. The fixture starts the
production Discovery server in a separate JVM with certificate verification,
disposable credentials and its own temporary installation and store.

## Operation coverage matrix

| Operation | State | Observation |
| --- | --- | --- |
| Registry list, inspect, validate, approve and confirm Native | PASS | Administrator lists and reads both provider namespaces. Independent provider intake reaches pending confirmation. Administrator supplies the exact association or plan and the existing application publisher applies the publication. A substituted plan is denied. |
| Mapping review inspection and exact jurisdiction | PASS | Administrator inspects the original published proposal and verifies the returned owner, mapping, revision, endpoints, roles, context and policy. Missing and competing current jurisdictions return the same HTTP 403. |
| Mapping issuance, publication and effective lookup | PASS | Administrator issues approval, revocation and rejection. A separately granted machine publisher publishes those decisions. Administrator publication also succeeds for an independently issued decision. Pending approval, policy substitution, proposer self-approval, stale snapshot, wrong receipt/revision pairing and unauthorized publication are checked. |
| Discovery search, concept lookup and description | PASS | Production HTTPS returns compatible offerings across two provider namespaces, an installed ontology concept and each exact current contract. Private account, authorization audit, inbox and stewardship graph identifiers do not return semantic data. |
| Effective mapping in Discovery | PASS | The same directed request has no compatible result before publication, including while approval is pending. After publication the contract assessment names the exact approval as its mapping witness. Revocation, rejection, conflict, expiration and invalidated jurisdiction prevent a compatible result. |
| Usage eligibility | PASS | The positive direct search establishes declared purpose. Replacing it with an unrelated purpose yields no compatible offering. Published compiler member references remain subject to the same usage evaluator. |
| Restart and attribution | PASS | A clean server restart rejects the old session. A new session sees identical inspection history, snapshot and installation actor identity, and the same approval ID appears in the mapping witness. Removing or conflicting the authoritative bindings makes the retained approval ineligible. Restoring the original bindings restores eligibility at the original snapshot. |
| Authority attestation and Registry rejection | PASS | Administrator inspects and issues an attestation, and a distinct publisher must publish it. The administrator cannot publish its own attestation. Administrator invalidation is recorded. An independent registration is rejected through the governed Registry route. |
| Aggregate Native withdrawal | PASS | The exact set for the second provider is denied because published declarations still reference it. An incomplete set for the third provider is denied without advancing the head. Its complete independent publication is withdrawn and its offering becomes unavailable. |
| Session lifetime and transport controls | PASS | Deterministic idle and absolute expiry checks exercise the administrative session verifier. HTTPS checks exact Origin, same-session CSRF, bearer restrictions, logout, session invalidation, credential rotation and restart. |
| Restricted bootstrap | PASS | Valid administrator session reports zero semantic permissions. Registry and all three Discovery routes return 404 on an actual bootstrap HTTPS listener and no persistence store is created. |
| Machine and ordinary human authorization | PASS | Signed providers use their existing submission and runtime routes. Focused security and persistent human integration tests check signed scopes, exact jurisdiction, live role removal, disabled accounts, distinct reviewers, and machine/human separation. |
| Automatic publication | PASS | Native confirmation and governed approval invoke the separately granted application publisher. The focused Registry tests require publication authorization and retained evidence through the original lifecycle. |
| Users & Roles Flutter and later screens | NOT_APPLICABLE | This milestone is backend only. |

During qualification the HTTPS adapter was corrected to dispatch administrator
concepts and descriptions through the existing bounded Discovery methods.
Cookie parsing now validates the same session selected for dispatch and rejects
duplicate or mixed credentials. Mapping policy resolution failures now use the
confidential HTTP 403 response. An early search matched contract attributes but
withheld business usage evidence. The qualifying Native publication contained
digest-suffixed member references that the administrator projection had omitted.
The projection now includes those references from verified publication evidence
under exact installed sources. Administrator aggregate withdrawal uses the same
source validation for the exact active member set. A still published dependent
resource continues to veto withdrawal. The ordinary consumer projection retains
its original resource selection.

## Evidence and limits

Run the following with the same Java 27 used by the reactor. The first command
packages the affected production artifacts and runs the component regressions.
The Python scenario uses those artifacts and the existing Native mapping and
provider fixtures. Each scenario invocation starts from a fresh installation.

```powershell
mvn -o -B -pl libraries/karabakom-server,libraries/karabakom-provider-sdk -am '-Dtest=ResourceServerTest,AdministrativeHttpTest,HumanAuthorizationIntegrationTest,RegistryTest#tlsManagementUsesSeparateGrantsAndProtectsExistence+interactiveConfirmationInvokesGovernedPublisher+fourthProviderAndOfferingWithdrawalPreserveExactHistory,MappingCompatibilityTest,ReviewDefinitionTest,PersistenceExecutionTest,DiscoveryRequestTest,DiscoveryReleaseTest,RegistrationTest#freshBootstrapHasOnlyAdministrativeAndOptionalStudioRoutes' '-Dsurefire.failIfNoSpecifiedTests=false' package
python -X utf8 -B tests/packaging/discovery/qualify.py --scenario administrator-all
```

Surefire reports are under the affected modules' `target/surefire-reports`.
The HTTPS harness emits `ADMIN_APPROVAL`, `ADMIN_RESTART`, `ADMIN_JURISDICTION`,
`ADMIN_REVIEW`, `ADMIN_EXPIRY`, `ADMIN_DISCOVERY`, `ADMIN_TRANSPORT`,
`ADMIN_AUTHORITY`, and `ADMIN_REGISTRY`.

| Final HTTPS observation | Recorded identity |
| --- | --- |
| Published mapping approval and recovered witness | Review `41eec072-85be-4b4d-ba89-6cc8308c41ee` at snapshot `098f58d9-0fed-44ca-8752-7c41cfd11d02` |
| Targeted revocation | Review `79af20b4-7c6a-4bbf-b6e5-d146e2c821c6` |
| Published rejection and conflicting approval | Reviews `8813fd9e-d75e-4760-b45d-2d3bdb123641` and `27298d83-f8fd-4915-9b56-0bbe37bc59f8` |
| Expired successor approval | Review `a5bfc4a9-2cb1-48d5-97c8-ea3c9740d8fb` at unchanged snapshot `ddadb2dc-2d23-4c0c-a95e-223aa9a14a73` |
| Authority attestation publication and invalidation | Attestation `30027060-b54a-4a40-bb24-d142e4ea1342`, publication `21362f7e-91b5-4562-a99c-7ae7113a6720`, invalidation `281236d3-b6a5-4103-86dd-677fa52fe984` |
| Registration rejection and qualified Native withdrawal | Receipts `d17c8807-6769-45f1-bb85-e4179f40cd65` and `047271f8-d395-4bfa-806f-9470da341bda` |

The final packaged Server JAR SHA-256 was
`f3617986a82af2db5a6302fe25e20cedbe38f352fa3f32e31188bc61102e9cff`.
The Registry JAR SHA-256 was
`9a70d5ee4f3d812d6281f9127992282e3fc0e2b7161176d39b0f65edd6fd9d83`.

- PASS. The focused reactor passed 71 tests with zero failures, errors or
  skips (Security 38, Registry 5, Persistence 11, Server 17). Server included
  the restricted bootstrap HTTPS test with valid administrator credentials.
- FAIL, corrected. Early harness attempts exposed an invalid HTTP client context
  manager and a fixture credential without valid human operator enrollment.
  The fixture now uses the real administrator for confirmation and a separate
  machine publisher. The initial machine context assertion also expected a
  permission the fixture never granted. Machine admission and runtime
  registration succeeded and the ungranted context read remained forbidden.
  The earlier projection and withdrawal failures for Native member references
  passed after the same publication provenance was recognized in both paths.
- PASS. Independent inspection identified the missing
  exploration dispatch, duplicate cookie identity mismatch and incorrect 503
  response for jurisdiction denials. The reviewer rechecked the fixes and
  confirmed that Native projection and withdrawal rely on verified publication
  evidence and current membership. Independent review matched the final HTTPS
  observations and evidence identities, the packaged JAR checksums and the
  reactor results. No material finding remains open.
- NOT_APPLICABLE. Ontology, SHACL, semantic matching and reasoning campaigns.
  Application qualification exercises the unchanged Native ontology closure,
  exact mapping direction and provenance, and usage decisions at the production
  boundary. No ontology or semantic algorithm change requires a separate campaign.
- NOT_APPLICABLE. Level 4 qualifies candidate public release artifacts. This
  run qualifies the authorized backend milestone.

The evidence covers a representative Native installation. Search establishes
compatible offerings from two authorized provider namespaces together. A third
namespace supplies the isolated qualified withdrawal case. Discovery retains its existing
bounded projection, request and workload limits. No large reviewer inventory
latency or public release qualification is established by this scenario.
