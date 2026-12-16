# D36.B human-readable Provider Detail implementation qualification

## D40 residual qualification addendum (16 December 2026)

A deterministic packaged R13B fixture selected an OpenAPI contract inside the
Registry projection, then changed the human assignment before release. The
final authorization check denied disclosure:
`D36B_PROJECTION_REVOKED selected=contract finalDisclosure=DENIED`.
Another run selected the same contract, then committed a governed withdrawal
before release. The final publication check denied the stale projection:
`D36B_PROJECTION_PUBLICATION_CHANGED selected=contract finalDisclosure=DENIED`.
The first publication race run exposed that the final head check inside a read
transaction could see its earlier snapshot; `ProviderRegistry` now repeats the
head comparison after that read transaction closes. The corrected race run
passed without changing authorization or read limits. The distinct OpenAPI
successor and the post-successor collection/detail limits are recorded in the
[D40 qualification](d40-implementation-qualification.md); R1.3.D final
acceptance remains with the maintainer.

**Decision and status (16 December 2026).** The maintainer approved D36.B and
D37, D38 and D39. This increment starts from clean `main` at `42bd61d` and the
[independently reviewed assessment](d36-semantic-metadata-assessment.md). The
[optional REST contract](../provider-detail-descriptive-contract.md) was fixed
before implementation. Technical qualification below is bounded to the governed
fixtures and checks named here. R1.3.D visual acceptance remains with the
maintainer; R1.3.E and D34 have not started.

## Implementation and semantic findings

The existing Provider Registry selects the requested detail page inside its
published snapshot, enriches only those rows, and then repeats the exact grant,
head and publication eligibility checks before response release. The existing
deadline, work budget and response-size guard remain the failure boundary.
Display text is additive and optional; no collection metadata enrichment or
new persistent catalog was introduced. Native text is read from the exact
publication effect graph. Imported text requires the published binding,
offering and operation identity, the original source pin, immutable acquisition
evidence and retained qualified normalized document. Request-local graph,
annotation and source-document reuse limits repeated work. Historical names
use the original event snapshot and effect graph or original pinned source;
missing evidence leaves the exact historical event and references intact.

The Engine's annotation language rank and predicate vocabulary are reused.
Requested language and compatible regional tags precede default English,
untagged and deterministic other-language selection. Within each rank,
`skos:prefLabel`, `rdfs:label` and `dct:title` retain precedence. Definitions,
descriptions, provider claims and technical identifiers remain separate.
Selected text reports its actual field or predicate, language when present,
graph or pinned source revision, and ontology identity and edition when
applicable. The installed ontology target and exact viewer grant are required.
Studio renders untrusted values as selectable plain text; exact references and
provenance sit in keyboard-accessible disclosures with adjacent copy controls.

D38 examined the pinned MCP SDK 2.2.0 modern `server/discover` shape. It has no
server name, title, description or version field in Karabakom's supported
acquisition profile. Thus the empty normalized `serverName` slot has no
supported source value to correct. Existing tool name/title/description and
annotation title survive normalization and are projected from the original
published source. Registered provider identity remains the server fallback.
No additional network request or historical normalization rewrite was made.

## Verification

| Check | Result and boundary |
| --- | --- |
| Focused Java tests | **PASS.** `ProviderHttpTest` and applicable reactor tests under JDK 27. |
| Java package | **PASS.** Offline reactor package with `-Dmdep.skip=true`; dependency-copy plugin skip avoids an unrelated open `target/lib` JAR handle. |
| Packaged governed four-origin HTTPS | **PASS.** Native, OpenAPI, MCP and A2A publication, five detail sections, sparse viewer, pagination, active lease, Administrator ALL, browser/desktop authentication, immediate disable and request limit. Checks actual Native title/version, canonical versus provider text, Italian request falling back to English, pinned concept edition, MCP missing version, A2A agent/card scope and original Native event title. |
| Historical normalized compatibility | **PASS.** The governed `R13B_RETAINED=1` export/restore variant removed the newer private effect index predicates; the four-origin HTTPS and original publication history checks still passed. No historical records were rewritten. |
| Digest-only original evidence | **PASS.** A disposable governed export/restore variant omitted the original acquisition byte predicates while retaining publication records. OpenAPI, MCP and A2A current and historical rows kept their exact references and omitted source descriptive fields. |
| Response boundary | **PASS.** Governed 32-row response was 100,855 bytes; an over-budget full page (280,512 estimated bytes) was rejected with the existing bounded response; a later request recovered with 200. Default 16, maximum 64 and 256 KiB limits remain in the REST contract. |
| Studio | **PASS.** `flutter analyze`, 16 Registry widget tests including literal untrusted source text, `flutter build web --release --base-href /studio/ --no-web-resources-cdn`, and `flutter build windows --release`. Release Web graphical captures cover all five sections and a 650 px viewport. Windows executable built; no interactive Windows screenshot is claimed. |
| D33 collection regression | **PASS on the original governed 17-provider fixture.** First page 16 rows and cursor, second page 1 row. Both first and warm pages consumed 9,515/10,000 work units; second page 9,394. Collection projection remains unchanged. |
| Historical and negative boundaries | **PARTIAL.** Original Native event title and exact resource/revision pairing, absent MCP version, sparse viewer, hidden provider 404, disabled operator, retained historical normalized behavior and digest-only source omission were exercised. An isolated mid-projection revocation/publication race and a source revision replacement with distinct descriptive text were not separately injected in this run. The implementation uses the same final revalidation and original evidence guards as the qualified Registry read. |

An attempt to reuse the older `AR72_BATCH=H` revision campaign stopped at its
initial Native confirmation: its reviewer token and fixture operator policy do
not agree (`RESOURCE_DENIED`/authentication denial), before any revision
projection is reached. This is recorded as **UNAVAILABLE** evidence for the
distinct-text revision case, not a D36.B application failure or a pass.
A separate disposable R13B successor attempt also stopped at the retained
reviewer check before successor publication. Adding the successor's exact
qualification scope and published subjects to that fixture's policy did not
establish a retained operator for the new confirmation. The experimental
policy edits and diagnostic logging were removed; production authorization
was not relaxed. Thus the distinct-text successor projection remains
unqualified in this record.

The independent read-only critical review inspected semantic authority,
provenance, exact revision binding, source privacy, history, authorization,
performance and UI presentation. It found repeated normalized source parsing
and provenance disclosures that were not visibly operable with selectable row
text. Both were corrected with one request-local parsed-source cache and an
explicit accessible disclosure button. The reviewer also identified the
negative and race qualification limits stated above. A final read-only pass
found no further material code defect, but caught a Semantic Mapping screenshot
of an unlabeled parameter; the governed labeled capability mapping was then
captured for the release evidence. No unsupported success claim is made for the
remaining race and revision-replacement cases. No new architectural or security
decision arose.

## Bounded performance

An instrumented build of the same projection logic measured internal time and
work. The final package removes the diagnostic logging. HTTPS values include
local loopback transport. “Cold” means the first request for that route in a
running fixture process, and “warm” its immediate repeat; these are not
machine startup measurements. Rows and inventory are deliberately small.

| Origin / section | Rows | Internal cold / warm ms | HTTPS cold / warm ms | Work units | JSON bytes |
| --- | ---: | ---: | ---: | ---: | ---: |
| Native capabilities | 1 | 36.775 / 16.748 | 83.089 / 50.596 | 907 | 2,053 |
| Native contracts | 1 | 24.001 / 19.569 | 54.197 / 51.576 | 860 | 1,156 |
| OpenAPI capabilities | 1 | 25.419 / 13.912 | 55.962 / 41.465 | 836 | 2,779 |
| OpenAPI contracts | 1 | 12.740 / 9.681 | 39.227 / 33.345 | 809 | 941 |
| MCP capabilities | 1 | 15.067 / 8.514 | 40.927 / 31.527 | 815 | 2,623 |
| MCP contracts | 1 | 19.303 / 20.634 | 46.290 / 48.235 | 788 | 1,055 |
| A2A capabilities | 1 | 17.679 / 16.948 | 44.994 / 44.117 | 708 | 2,779 |
| A2A contracts | 1 | 16.517 / 15.724 | 46.208 / 43.040 | 684 | 1,726 |

The four-origin requests leave at least 9,093 work units, 1,963 ms of the
2,000 ms internal deadline and at least 259,365 bytes of the 256 KiB response bound
for the measured one-row pages. The 17-provider collection first page leaves
485 work units; its internal first/warm times were 465.458/165.649 ms, HTTPS
519.826/211.432 ms, and response size 3,430 bytes. A four-origin
multiprotocol fixture with four capability rows used 10,090 bytes and
106.694/73.688 ms local HTTPS for first/repeat page; contracts used 4,734
bytes and 78.313/59.852 ms. This establishes bounded fixture behavior, not
production-scale scalability. Larger inventory qualification remains R3 work.

## Release graphical evidence and walkthrough

These are actual release Web captures from a disposable governed four-origin
publication using declared source metadata. They are not design mockups.

| Section | Capture |
| --- | --- |
| Capabilities | [Canonical and provider meaning](evidence/d36-b/capabilities.png) |
| Contracts | [A2A skill and agent scope](evidence/d36-b/contracts.png) |
| Semantic Mapping | [Confirmed concept and ontology edition](evidence/d36-b/semantic-mapping.png) · [Unlabeled source fallback](evidence/d36-b/semantic-mapping-fallback.png) |
| Instances | [Lease, expiration and observation](evidence/d36-b/instances.png) · [650 px layout](evidence/d36-b/instances-narrow.png) |
| History | [Original event and affected revisions](evidence/d36-b/history.png) |

For live visual acceptance in this workspace, open
`https://127.0.0.1:31446/studio/` while the disposable D36.B server is running
and sign in as Local Administrator using the existing local bootstrap secret.
The screenshot links above remain the durable review route after that server
stops. In Registry → Providers, open `native` for Capabilities, Semantic
Mapping and History; open `a2a` for Contracts; open `api` for Instances. Use the
chevron disclosure button to inspect and copy complete exact references and
metadata provenance. The local instance lease may expire between visits; the
shown state and observation time remain the runtime source of truth.

The material remaining gate is maintainer visual acceptance of the redesigned
Provider Detail. No acceptance or R1.3.E start is inferred from this technical
record.

Local release artifact SHA-256: Web `main.dart.js`
`3fe1e265a26bf4c916806933e75255d8292792ecc525dbdb55266bc6978a9f3e`;
Windows `karabakom_studio.exe`
`a91557a35e088894978b8e963379c6aff6ce9a7758e5519d59ed16ad59c78312`.
