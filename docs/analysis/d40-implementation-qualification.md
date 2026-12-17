# D40 implementation and qualification record

**Subsequent decision record:** D43–D46 were approved for targeted consolidation after this recorded run. See [D40 consolidation qualification](d40-consolidation-qualification.md) for the later baseline, implementation status and outstanding checks. This record retains its original results, including the failed post-successor reads.

**State: representative implementation qualified; two post-successor reads failed (16 December 2026).**
Baseline: clean `main` at `02b075d6f03e1a1704c292c9806ff9ab5cc074ff`.
The recorded read limit remains a failed first-release scenario requiring
maintainer acceptance. The maintainer granted D40 and R1.3.D visual acceptance
on 16 December 2026. Final technical acceptance remains pending; R1.3.E is
not authorized.

## Trace and decision

`NormalizedTechnicalContract` retains four-origin operation identity,
direction completeness, positions, types, cardinality, selector paths and
origin-specific attributes. The selected-contract projection uses the exact
published source evidence for descriptions, nested schemas, enumerations and
protocol facts. It is bounded and requested on demand; the collection retains
its established summary contract. Final authorization and publication-head
rechecks apply before response release. Missing declared requiredness remains
unknown rather than becoming optional.

Studio now selects an authoritative contract and member in a responsive
master-detail view. It distinguishes Native and OpenAPI operations, MCP tools,
and A2A skills; it separates OpenAPI parameter and response alternatives,
preserves nested objects and arrays, and leaves A2A descriptive skills
unstructured where the Agent Card declares no structured fields. All five
Provider Detail sections put business text first and exact identifiers in
collapsed technical disclosures. The industrial values reside in governed
fixtures, never in Flutter production code.

The Native demonstration has one contract revision with two bindings. Its
operation JSON schemas declare required fields per operation. Additional
semantic slots present in only one binding carry minimum cardinality zero at
the shared contract scope, because the publication shape requires every
mandatory semantic slot to be corresponded on every binding. The selected
operation view takes requiredness from that operation's authoritative schema;
it must not interpret the shared semantic slot minimum as operation-level
optional status. This modeling distinction is a documented limitation of the
shared contract representation, not a change to the Native SDK contract.

## Verification

| Check | State | Evidence |
| --- | --- | --- |
| Governed industrial fixture | PASS | Disposable installation: 43 catalog terms, four independently qualified and published origins, one contract and two members per origin, all five REST sections; all before the successor publication. |
| Shared field semantics | PASS | Exact published field owners and selector annotations establish Equipment identifier input/output associations across Native, OpenAPI, MCP and A2A. Multiple uses of the same term no longer suppress qualified mappings. |
| Qualification compression and restart | PASS | Five exact decoded evidence digests across Native, OpenAPI 2.1, MCP, A2A and OpenAPI 2.2 matched after cold export, verify and restore. Four journal rows were compressed; the largest was 16,705 characters. |
| Descriptive successor | PARTIAL | OpenAPI 2.2 independently confirmed and published with a distinct authoritative description. Both immutable evidence records and their exact text survive cold restore. The current detail/history projection fails at the work limit after the successor, and both revisions remain active because withdrawal of 2.1 was rejected with `REQUIRED_CURRENT_DEPENDENCY`. |
| Collection after successor | FAIL, accepted deferral for optimization only | Four-origin collection with the successor reaches 10,000 work units and returns `PROVIDER_READ_LIMIT`/HTTP 413. Requires release impact acceptance. |
| Provider detail after successor | FAIL, accepted deferral for optimization only | Selected Maintenance Management API detail with two published revisions reaches 10,000 work units and returns `PROVIDER_READ_LIMIT`. Current successor description and historical event display cannot be qualified through this REST view. Requires release impact acceptance. |
| Mid-projection revocation and publication change | PASS | Packaged R13B fixture selected an OpenAPI contract, then revoked the human grant or committed withdrawal before release. Both final checks denied disclosure. The first publication race found a stale read transaction snapshot; a final head check after that transaction closes corrected it, and the rerun passed. |
| Studio analysis, tests and release builds | PASS | `flutter analyze --no-pub` found no issues. Focused functional Contracts and Registry tests passed (17 tests). Web and Windows release builds succeeded. |
| Release screenshots | PASS | Eleven release Web captures from the governed, pre-successor four-provider installation, including all five views, four origin Contracts screens, expanded technical details and a narrow viewport. |
| Independent critical review | PASS with correction | Reviewer found an authorization gap in field owner proof; correspondence/container and slot use now requires the existing exact grants. Reviewer rechecked and found no remaining concrete defect in this change. |

The existing D36.B evidence is reused only for unchanged descriptive summary,
authorization and history behavior. The selected-contract route and industrial
scenario require fresh qualification. No maintainer installation or unrelated
persistent volume was modified.

## Release Web visual evidence

The governed pre-successor installation supplied the actual REST data in all
screenshots. The captures use the Web release build and retain the approved
Studio shell. The local `/studio/` deployment requires the matching Flutter
base path and bundled Web resources under the Studio content security policy:
`flutter build web --release --no-pub --base-href /studio/ --no-web-resources-cdn`.
They are in [evidence/d40](evidence/d40/):

1. [Providers collection](evidence/d40/01-providers.png)
2. [Capabilities](evidence/d40/02-capabilities.png)
3. [Native Contracts](evidence/d40/03-contract-native.png)
4. [OpenAPI Contracts](evidence/d40/04-contract-openapi.png)
5. [MCP Contracts](evidence/d40/05-contract-mcp.png)
6. [A2A Contracts](evidence/d40/06-contract-a2a.png)
7. [Semantic Mapping](evidence/d40/07-semantic-mapping.png)
8. [Instances](evidence/d40/08-instances.png)
9. [History](evidence/d40/09-history.png)
10. [Technical references](evidence/d40/10-technical-references.png)
11. [Narrow viewport](evidence/d40/11-narrow-viewport.png)

## Qualification evidence compression decision and measurement

The maintainer approved bounded JDK compression for qualification evidence on
16 December 2026. `QualificationEvidenceCodec` keeps the existing immutable
journal field and transparently reads legacy plain text. Oversized evidence is
encoded as gzip plus base64 with its exact UTF-8 byte length and SHA-256. The
stored limit remains 131,072 characters and the expanded limit is 1 MiB;
malformed, oversized or digest-mismatched values fail closed. No evidence is
truncated. The original source documents and publication records remain in
their existing stores.

The two-operation industrial OpenAPI qualification produced 228,137 characters:
7,943 identity, 62,953 assessments and 144,502 retained compiled publication.
The operation identifier occurred twice. Inspection found no embedded second
source document or repeated full normalized contract. The largest component is
the required compiled publication used for independent confirmation and exact
revision revalidation, so compression addresses the measured stored size rather
than hiding a duplicated source catalog. Native, OpenAPI, MCP and A2A all
published through governed qualification in a disposable installation. A cold
export, verified restore and separate-process read returned identical decoded
qualification evidence SHA-256 hashes for all four origins; the restored
dataset verification also passed. This is technical qualification, not final
maintainer acceptance.

## Deferred Registry read limit

After all four industrial providers publish and the Maintenance Work Order API
has a separately qualified and independently confirmed 2.2.0 descriptive
successor, a current Providers collection read exhausts the unchanged 10,000
work unit allowance. The direct projection returned `PROVIDER_READ_LIMIT` at
exactly 10,000 units in 317 ms; the HTTPS route returned HTTP 413 with the
same code. The selected maintenance provider detail likewise reaches 10,000
units and fails closed. Reproduction: run the disposable
`D40_INDUSTRIAL_CHECK=1` packaged fixture, which governs 43 catalog terms,
publishes Native, OpenAPI, MCP and A2A providers with two members each, then
independently confirms and publishes the distinct OpenAPI 2.2.0 successor;
invoke `measure-collection` and `measure-detail` against that installation.
The harness asserts and prints both `D40_SUCCESSOR_COLLECTION_LIMIT` and
`D40_SUCCESSOR_DETAIL_LIMIT`. Before the successor, the four-provider
collection and all five detail routes passed. The successor itself published.
Both post-successor reads are **FAILED / known limitations**, not qualified
as passing D40 workflows. They can block first-release browsing and direct
contract/history inspection for a provider with this historical depth. The
maintainer deferred Registry read scalability optimization to a
post-first-release roadmap item; D40 preserves the 2,000 ms deadline, work
and response caps, authorization and fail-closed behavior. This essential
first-release impact requires explicit maintainer acceptance; no optimization
is attempted within D40.

For the representative four-provider published fixture before the successor,
the direct collection returned four rows in 340 ms using 8,405 work units.
That fixture is the release Web capture workload; it stays inside the same
limits. A selected maintenance provider detail read before the successor
returned one row in 214 ms using 6,740 work units. These are local fixture
observations, not general throughput claims.

The supported lifecycle leaves both OpenAPI source revisions active after the
successor publication. A governed attempt to withdraw the original 2.1.0
publication was rejected with `REQUIRED_CURRENT_DEPENDENCY` because the active
successor shares required published resources. No deletion or security bypass
was attempted. The immutable original and successor qualification evidence
both survived cold restore with exact digests. The current provider-specific
REST read fails at the work cap, so D40 cannot claim current or historical
successor text is visible in Studio for this installation. Nor can it claim
that the 2.2.0 description is the sole current contract description. These
are separate first-release acceptance limitations for a descriptive successor
under the current lifecycle.

## Subsequent D40 consolidation status

This record preserves the result for its stated checkout. The later D45 implementation now distinguishes independently confirmed exact supersession from intentional concurrent versions; fresh Native, OpenAPI, MCP and A2A discovery and historical-evidence results are in [D40 consolidation qualification](d40-consolidation-qualification.md). The maintainer accepted `PROVIDER_READ_LIMIT` only as a temporary D40 closure exception. It remains a D46 first-release blocker and is not accepted for production or public release.
