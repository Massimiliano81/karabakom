# Step 22.6 verification

## 1. Initial state

The working tree on main at `c53c946c4355f53fd47ad26516dc47253fc3f3e9` included tracked and untracked Step 22.5 work. The index matched HEAD. The initial Temurin 27.0.1 offline clean reactor passed. Surefire recorded 647 distinct class/name pairs. The pre-edit inventory captured the raw index, 336 tracked ontology paths and every file below docs/analysis, including 34 Markdown reports. Local command logs and fingerprints are under `C:\Users\fazzini\AppData\Local\Temp\karabakom226-82e9b7c2-0183-439e-a8e9-a4863f12a8da`.

## 2. Original gap

The baseline historical element and grain test exercised the independent interval on an otherwise established pin. DataPin.interval is an identifier. ContractCompatibility.compare returned AGGREGATION_INTERVAL_UNSUPPORTED after resolving the slot, citation, schema and dataset. Grain identifies the kind of observation, temporal basis identifies the interpretation of time, and neither supplies the elapsed window.

## 3. Decision

ADR 0020 records the additive Data property, the division between ontology and asserted validation, exact elapsed arithmetic and the edition transition. All domains use the same schema term, Java type and evaluator.

## 4. Data ontology

Only the Data module gains public vocabulary. The new property has owl:DatatypeProperty type, a Core ResourceVersion domain and an English label and comment. SHACL constrains the owner to the revision of an existing DataSchema. The native root imports the new version of Data and the previous versions of its six siblings.

## 5. Measured native vocabulary

The packaged Jena check counted the seven-module union without the root.

| Inventory | Previous | New |
|---|---:|---:|
| Modules | 7 | 7 |
| Classes | 51 | 51 |
| Object properties | 95 | 95 |
| Datatype properties | 50 | 51 |
| Controlled individuals | 44 | 44 |
| Distinct triples | 819 | 823 |

The standalone Data import closure increased from 212 to 216 triples. The extra statements are the four declarations described above.

## 6. Datatype and reasoning profiles

Jena 6.3.0 parsed typed literals and the packaged SHACL graph. The selected native closure passed OWL Micro validation. The repository OWLAPI profile probe reported the same 14 undeclared Dublin Core annotation uses on each native closure under DL, EL, QL and RL. An isolated OWLAPI structural probe returned zero DL violations for the datatype property declaration alone and an undeclared datatype violation after adding a DataPropertyRange axiom for xsd:dayTimeDuration. The selected edition enforces the literal range in SHACL and application logic. No complete OWL 2 DL conformance claim follows. [OWL 2 datatype map](https://www.w3.org/TR/owl2-syntax/#Datatype_Maps)

An independent write/read JVM pair parsed N-Quads, closed TDB2, reopened it and serialized the original `"PT60M"^^xsd:dayTimeDuration` lexical form. See literal-final.log and owl-range.log. The Data shape also accepted the maximum eight-digit components together with nine fractional digits.

## 7. Validation bounds

AggregationDuration.parse accepts uppercase XML Schema day/time components, up to eight digits per integral component and nine fractional second digits. It bounds input length before matching or parsing. SDK, registration and Discovery share the same implementation. Zero, negative, malformed and calendar quantities fail. A wrong RDF type or multiple objects cannot establish a match.

## 8. Exact comparison

Java Duration represents integral seconds and nanoseconds. The evaluator tests equality directly. PT60M and PT3600S established equality with PT1H, P1D with PT24H, and PT0.001S with PT0.001000000S. PT5M and PT30M matched their own declarations. RDF evidence retains its original spelling. No local timezone, calendar or floating point operation participates.

## 9. Data validation profile

The 0.2 Data SchemaRevision shape targets subjects declaring the property. It requires the existing revision structure, at most one supported literal, valid components and at least one nonzero digit. DurationEditionCheck ran the actual SHACL processor over absence, positive forms, wrong subject, wrong datatype, multiple values, zero, negative, year, month, excessive components and unsupported precision. Existing shape resources remain available in the original JAR.

The five updated recipes are data, complete-native, publication, reviewed-publication and grouped-publication. The previous edition retains each original recipe. No native category asserts that a named local grain always represents an individual observation, so the profile does not guess an observation category from a label.

## 10. Edition selection

The reactor builds separate 0.1.0-SNAPSHOT and 0.2.0-SNAPSHOT artifacts with the same native Maven artifact ID. Each process receives one native artifact. Inventory duplicate-distribution protection remains enabled. Banking has a matching 0.2 artifact with the original alignment release coordinate and payload. The bfo, bian, fibo, insurance, iof, omg, saref and ssn artifacts retain version 0.1.0-SNAPSHOT.

## 11. Historical preservation

All original native RDF and shape files remain in their original module. The new JAR also includes the two previous ontology documents under history/0.1.0-SNAPSHOT. Exact Data version IRIs loaded different verified closures. Selecting the new stable alias loaded only the new active Data edition.

## 12. Catalogs, manifests and resource integrity

The new catalogs map stable and exact root/Data names separately. The source manifest changes the Data and root release. Validation recipes including Data pin the new closure and shape digest. Unchanged resources come from the original module during packaging. The banking descriptor and alignment manifest change the artifact and native dependency versions respectively.

| Distribution source | Resource | SHA-256 |
|---|---|---|
| edition-0.2 | `catalog/metamodel.xml` | `e67395010fb2bd2a8e306f3e640d640af92a8b386af9fee8f03c89cb239c8660` |
| edition-0.2 | `catalog/native-sources.json` | `f596cd57e779c8ee60142a7bffdf1cb75cadd6876095ae1133abe0cc7fb56f31` |
| edition-0.2 | `catalog/native.xml` | `577d4f2e0d87e626e8fd5e34a505d9b5d776a393f48657baa4c939053959c163` |
| edition-0.2 | `META-INF/karabakom/aggregation-duration-upgrades.properties` | `933e8d2d531afe04e2fb540bbf2abbcfa72ce4916d577ee6f310ec4e53650980` |
| edition-0.2 | `META-INF/karabakom/native.json` | `a13312f74561c48693f20f2006196c1e8067afbeffa491b20d2e17938641c228` |
| edition-0.2 | `ontologies/karabakom-native.ttl` | `0ae4af382534f6adaa23563a029f1d1f82c1f112a9dcbbc2e86153879b51db3c` |
| edition-0.2 | `ontologies/metamodel/karabakom-data.ttl` | `f6eeb8352e379450559637b2726c611e01b99d0271cbb9e54e67d623dc74d749` |
| edition-0.2 | `shapes/karabakom-data-shapes.ttl` | `2002edaba0311868426235101585bdb29606d6c7f03d6e577533156cd38b256f` |
| edition-0.2 | `shapes/validation-profiles.json` | `1c4aa1e2421825f84ba64572cb13fc2924db3414fb53bffb762d28f3db514911` |
| banking-edition-0.2 | `mappings/alignment-manifest.json` | `5208b6a62fc6b68ba3d6518cd115698f17c5353b29fc5bc3f86fde7f791b99a1` |
| banking-edition-0.2 | `META-INF/karabakom/banking.json` | `51c9aa8791328fe44161f039f220e1425470bff8f46b782eeda89649e5684b87` |

## 13. Composition inventory

Setup plan produced the following identities. The packaged apply/verify check independently compared all 13 pairs. Each configuration selects native. Consequently all 13 identities change. Catalog, manifest and underlying document hashes participate in the existing algorithm.

| Configuration | Previous | New |
|---|---|---|
| karabakom.example | `6379108a022cbb9e998ea76958b1f4172f4fbc7bd8a2c5c16ac19af53e5de4c4` | `97ac0d71f462db5348acdc73d286c73459fc2fa38df6f90a5f430ad9e4025ad4` |
| financial | `a5bfe7e88659a43d681a88bd58ef82230d5b65bb09508bcb055d52f03f764036` | `a0ca089c1d144734e5fcb7a6737bea8cd7f4a5bd22c185b937820d7f8723f1ec` |
| bian | `7b2065c0de1c329afbbdd106f31701bef1fe3fe4f7a63e85bdc7ce08818ea304` | `a53cbe76442b6b430979c40402ab690b179e440ab02688400e82a144bbc6d593` |
| omg-classifiers | `08ebb80b6bad1be6d1bdb0aa6d83bc5045f9cb540972180ed9cc6b213b2f2494` | `dd8684d92f4d791b770564afe4d12eea1b984b6eb65f92cc4ea3b9ac92137a0e` |
| manufacturing | `43a4dac595a4dbe39252c97c5b174f4cb1e773b319634f02e17ca436e7650c8a` | `e8140655c06a2fca59b299521f8eca68915a6aad689eb33e2e90c9091995df04` |
| insurance | `264c55ad76b89d7d6504f2c5d0ddfc0b848a6d51c7191dc5a98ecaa5c9f9df31` | `3f40172017fbdb2f03167ea25bfd9254673e791e7e732ada58058a849d4d94b4` |
| bfo | `0001082fcd07a275bf554cfbce4491f49cabe3359ffe4204487fa8a16684a455` | `f9f54c1e52b46adb4c4e1996b84300b6a1e2c4d8e96e69792f18ce41aece030c` |
| ssn | `84b2850b33c7bd77a2b12a1c79c6f5f51525c95737554acb7c7261d5a01175ab` | `dc343b3f26c783751c58e84a6544f6b4be39632686b093772448a5b090f1c39c` |
| saref | `20a06cc96da423663ec9da5e08d9ae0e69e0d17179a511c0f7a9afcb7597d186` | `4144413d9518dcdfa30cdaccb459da9cdd8e97b51668b589a046755a33c2c507` |
| iof | `eaae67ed7808f2ba14c1bd6c0b482075ae3a898c2599276a7f598823f22490c6` | `731584dd7820b6409acbd578aec103eff09deb1e0cfdbb978957e0097d7dc5a5` |
| iro | `6a675214c2696ab4d95648d82328788351b9847700c58d60be052b50f14e1689` | `f401b8b3eb1445e1b2f0538c8a93ece2e05c5895bcf1aeb3ecc56ea440481b9a` |
| cross-domain | `d03774ba910c15abbbd45a953ee1e09c1c588dc4aeb2b82cf88d65f5048c1d74` | `8f433f7a51678b96923cabae655fa47551116f4e3533f4caaee3dfb68359d609` |
| banking | `c937a07b643a5e4f2f4f700135fed83313706049ec560dfc1b7057e83d750834` | `e38775693365074a62268e18952c6ab9dde6abd1c722fddfb6845f00b4b85a43` |

## 14. Installation locks

Setup apply creates a separate destination lock. The old installation retains its original intent and lock. Normal open compares the store composition against the verified selected closure. The duration upgrade requires an exact qualified pair and a fresh destination directory. It does not patch an existing lock.

Opening a copy of the previous native archive under the new installation lock produced the expected composition mismatch. The previous native cold installation retained all 57 file hashes, including lock SHA-256 `0e950ef05fb874bac5848b651ea5870fdc74f7bde1b0968d0ca2ab4c46d0a12d` (mismatch.log).

## 15. Store adoption

DurationEditionTransfer invoked the verified cold archive reader and checked dataset isomorphism before creating the successor head. An independent native smoke test upgraded archive `f51fdeb2dee2b4c11b25890ea0d4124f0ef27412a628b43e018ddef5d06b8c9e` and reopened the destination at `3a7268bb-43da-4a9b-9046-a908e3e85d15`. The open checked lineage and graph inventory; the parent retained the prior composition. The original source was never opened for writing.

A second export of the reopened destination was compared against the original archive. Removing only the documented edition transition from detached models reproduced an isomorphic whole dataset, including all private indexes and snapshots. The original head was `712092a9-e2f3-495d-af03-50f5cdd6dc4f`. See upgrade-isomorphism.log.

## 16. Historical schema

The new head inherits the previous active and reference memberships. Earlier snapshots retain their IDs, parents, timestamps and original revision assertions. The transfer records the predecessor composition on the store and the new composition on successor snapshots. Providers create successor revisions to change a duration. The historical membership qualification moves already published B/schema1 and its volume element to reference membership on a disposable installation.

## 17. Trusted reviews

Binding still checks the exact original payload digest, owner, composition, scope and publication. Current authorization governs historical inspection. A previous-composition record returns HISTORICAL_COMPOSITION with original history. It cannot establish current compatibility. A newly published mapping revision and independent reviewer in the new composition are required. No records are rewritten or automatically issued during restore.

The authenticated upgrade rehearsal adopted an approved native review from archive `81763a4c027b15b444409a6bf750154d25c6e0a7d49be9a03c4b16dc6b0a293a`. The new head `5c6e675e-96bd-417c-a395-faf8cf1cf5cb` returned no compatible row for the mapped request. The authorized reviewer received the same history and original composition with outcome HISTORICAL_COMPOSITION. In a separate new-edition installation the independently authenticated approval established the duration-aware request once. Targeted revocation removed that match.

## 18. SDK

SemanticDescriptionBuilder.aggregationDuration emits the typed literal on an exact revision. Generic typed authoring uses the same validator. ProviderSdkTest checks lexical preservation and rejects the wrong datatype and zero. The SDK requires the small standalone duration library. The packaged client has no Jena, TDB2 or server classes.

## 19. Secured intake

SubmissionPolicy discovers the predicate in the installed Data vocabulary and permits its specific literal type only on this property. Payload bounds, exact ownership, immutable definitions and receipt identity remain in force. The scenario submits independent packets through authenticated HTTPS; a cross-owner successor is denied.

## 20. Publication

The operator validates, approves and publishes each provider receipt at the governed endpoints. The scenario checks B is absent from Discovery while pending. A separate B successor receives its own receipt. A change to the already published duration on that revision receives HTTP 409 IMMUTABLE_REVISION_CONFLICT.

## 21. Discovery

The additive field criterion can be used with an exact client Data pin or with a scalar output on the candidate dataset. The latter path follows the offered dataset revision and contract slot citation to the exact schema and member. Existing semantic, mapping and cardinality checks run before duration comparison. Missing data, invalid literals and projected-away evidence cannot establish equality. Identifier-valued interval requests retain their original semantics.

## 22. Grouped observations

ObservationCompatibility keeps the selected binding container, relative member and schema-owner evidence together. The grouped probe exercises original PT30M after its successor declares PT1H, across restart and restore. Duration does not change observation count, member allocation or nested group support.

## 23. Explanations

Conditions carry the direction, request index, reason, exact Data pin, original requested and valid declared lexical forms. Authorized grain and temporal basis can accompany the duration. Grouped conditions include the container and correspondence, and the response identifies the captured snapshot and composition. The shape/type of a malformed private declaration is not serialized.

The executable codes are OUTPUT_AGGREGATION_DURATION_EQUAL, OUTPUT_AGGREGATION_DURATION_DIFFERS, OUTPUT_AGGREGATION_DURATION_MISSING and OUTPUT_AGGREGATION_DURATION_INVALID for output comparisons. Input comparisons use INPUT_ in place of OUTPUT_. AGGREGATION_DURATION_UNSUPPORTED is a request/admission error. The identifier-valued criterion retains AGGREGATION_INTERVAL_UNSUPPORTED.

## 24. HTTPS selection

Four distinct providers publish compatible total or mean semantics over fixed windows. A declares PT5M, B PT30M, C PT1H and D omits duration. The executable checks the entire compatible provider list for PT30M, PT60M and PT1H, validates the mismatch and missing reason codes, and checks authorized lexical evidence.

The complete harness recorded these bounded end-to-end observations. Provider D supplied insufficient evidence in each installation.

| Installation | PT30M / B ms | PT60M / C ms | PT1H / C ms | Historical grouped restart / restore ms | Historical snapshot |
|---|---:|---:|---:|---|---|
| Native only | 70.467 | 50.050 | 57.278 | 298.241 / 262.668 | `58aa0373-dde6-4634-baa6-56303156d303` |
| Banking | 90.832 | 53.258 | 57.678 | 367.081 / 384.070 | `9120f773-7e91-4e40-ab1b-96db69547b57` |
| Insurance | 71.707 | 47.024 | 45.277 | 404.302 / 463.243 | `139b1247-e87a-402e-9671-49bf7cf4a6fa` |
| Manufacturing | 64.838 | 69.953 | 64.256 | 410.592 / 237.674 | `12e4862d-06ac-4160-8924-8d9f121c313b` |
| Combined | 64.483 | 49.021 | 46.713 | 328.439 / 315.780 | `a04e6caa-9fe7-4768-92da-099af58ddf85` |

## 25. Negative cases

The unit test and packaged profile cover exact mismatch, missing, wrong datatype, multiple objects, zero, negative, calendar, malformed, excessive digits and excessive precision. The secured scenario exercises wrong ownership, invalid request form, immutable conflict and pending publication. The grouped controls constrain schema, container, semantic role, temporal basis, grain, datatype and unit independently.

## 26. Native only

The dedicated native classpath excludes optional sector artifacts. Setup resolves the new root and the Data validator and evaluator operate on locally authored observation semantics.

## 27. Banking

The duration fixture uses payment stream totals, settlement time and EUR. The existing five-provider outstanding principal gold set remains a separate proof with its original request.

## 28. Insurance

Enterprise-local claims portfolio, total settled claims, portfolio key and settlement time share the same duration evaluator. No regulatory calendar period is inferred.

## 29. Manufacturing

The synthetic aggregate uses machine, mean temperature, degree Celsius and measurement time. The existing individual machine observation examples retain their original meaning.

## 30. Combined domain

The cross-domain installation selects manufacturing and insurance dependencies together. The same property, validator, authorization and evaluator are exercised across independent provider ownership.

## 31. Restart and restore

The SDK/HTTPS qualification stops the semantic owner, archives the original published schema into reference membership, restarts in an independent JVM, exports a cold N-Quads archive, restores and verifies it, and repeats both scalar and historical grouped reads.

The independent historical recovery command exited 0 for each retained original and verified archive. Full composition digests are in section 13.

| Historical installation | Verified archive SHA-256 |
|---|---|
| karabakom.example | `f51fdeb2dee2b4c11b25890ea0d4124f0ef27412a628b43e018ddef5d06b8c9e` |
| banking | `c8d4dc647ec0c2d25e9d128e422f153b115e5f6b0afaa7c759dc19711077ab3b` |
| manufacturing | `ec7fa197190db4cf7d76c55050b71e2586a1e3e76acb1ab881a35969a570f2c7` |
| insurance | `19f0df09cf1894a8df1026a827e05ceb6e626f6d0ae406d4c4b0873c581a1b40` |
| cross-domain | `4be020ff05daaab0f4d96049189e190bbfb908e15b1b0e6f8e6707e0a6f5a317` |

## 32. Mapping regressions

See the executed packaged evidence below for designation, citation, stable resource, resource revision and owned-element selectors; F01 contract and Data endpoints; authenticated approval and targeted revocation; and the BROADER negative.

## 33. Grouped regressions

The historical group, split collection, relative correspondence, independent nested-group limitation, member allocation and hidden-member controls remain in the packaging harness. The 647 predecessor Maven test identities also remain.

## 34. Fourth provider and invocation

The governed onboarding and gold-set fixtures use their existing consumer, transport and canonical request. The consumer performs any authorized direct HTTPS call. Discovery performs semantic reads.

## 35. Workload and security

The 52-character guard bounds parsing before regex work. Component limits avoid overflow. No time zone or external service participates. Existing request byte, candidate, subject, triple, explanation, deadline and concurrency budgets continue to apply. Missing metadata and earlier approvals do not supply positive evidence.

## 36. Bounded measurements

DurationEditionCheck on Temurin 27 performed 100,000 parses of PT1H in 43,083,100 ns, 100,000 parses and normalizations of equivalent PT60M/PT3600S in 38,571,700 ns and 100,000 pre-parsed equality checks in 2,119,100 ns. The log final-edition-check.log records this single local observation. HTTPS timings include authorization, TDB2 reads, serialization and transport. No production capacity has been qualified.

GroupDurationTiming assessed the detached historical B schema 100 times, with one mandatory input and one correlated output. Median elapsed time was 350,000 ns and p95 was 1,475,300 ns on snapshot `beab27c3-96bb-49e0-a818-8a04ec7ecae4`. Table 24 gives the complete HTTPS timings. Performance values are observations, with no acceptance threshold.

## 37. Dependencies

The resolved external Surefire classpaths match the retained Step 22.5 build by JAR name for Discovery (43), registration (43) and SDK (10), including test dependencies. Jena remains 6.3.0 and libthrift 0.25.0. The added first-party duration artifact uses only the JDK. No third-party version or external package was introduced.

All 35 external Discovery runtime JARs were SHA-256 identical to the accepted build, including Nimbus JOSE + JWT 10.9.1. The repeated OSV Maven batch query returned zero matches across these 35 coordinates. The Jena advisory lists 6.3.0 as the correction for the previously assessed issues through 6.2.0. The Maven Thrift advisory identifies releases before 0.24.0 as affected. See runtime-jars.json and osv-results.json. [Apache Jena advisories](https://jena.apache.org/security/advisories.html) and [Thrift advisory](https://github.com/advisories/GHSA-8wv5-x4w7-5gww)

## 38. Hygiene

The obsolete blanket statement that the Data model lacks a duration property was replaced in the active Discovery guide. The original interval branch and its constructors have live v1 callers and tests. The original profile, ontology and distribution paths are required by exact references, previous locks and store recovery. The existing immutable history and open-time composition guard are required by the trust model. No previous ADR, report, third-party source, user change or staged decision was selected for deletion.

Of 336 initially tracked ontology paths, 335 retained their bytes. The single change in ontology/pom.xml adds the two versioned artifact builds. All original module resources, immutable manifests and third-party bytes matched the pre-edit hashes. The 34 existing Markdown reports and all other analysis assets matched before.json. Two new .gitattributes rules pin LF for the new resource overlays. Temporary command logs are outside the repository.

## 39. Maven

Baseline clean verify passed with 647 tests. An intermediate full run found the SDK term had initially been added only to a generated copy. The source resource was corrected and the SDK test passed. The working reactor subsequently passed. Final clean verification of the retained source copy on Temurin 27.0.1 passed in 3 min 59 s with 649 distinct cases, zero failures, errors or skips and all 647 earlier identities retained. The two additions are ContractCompatibilityTest.durationRequiresExactAuthorizedSchemaEvidence and ProviderSdkTest.aggregationWindowKeepsProviderLexicalEvidence.

The final-source build used a separate copy to avoid replacing JARs used by ongoing packaged JVMs. All 667 checked class/resource/manifest entries matched the packaged workspace artifacts byte for byte, excluding Maven-generated coordinate metadata.

## 40. Packaged verification

`python tests/packaging/verify.py` exited 0. The log records 13 duration composition comparisons, 25 scalar duration HTTPS queries, ten historical grouped duration queries across restart and restore, and five historical grouped HTTPS regression runs. The banking gold set had one compatible current-principal result among five active published providers. Governed onboarding established three bindings before publication and four afterward. The restricted consumer retained three. The authorized consumer invoked the fourth provider directly using the existing canonical request. Its recorded request digest was `d737bb548cfe902cffcd030823035e30d34d71b0b981ad3af2dceed655abd839`.

The new-edition approval established one mapped duration match on snapshot `934fd150-9f15-4d9e-87f4-eb5c8f4e3095`. Targeted revocation yielded zero on `edb515d8-d1dd-479c-b73e-f500fa571d24`. The existing grouped mapping probe also recorded one result after approval and zero after revocation. Authenticated review recovery verified restart, restored history, rollback and changed grants using archive `3ef95b9f6daa11d473d0199f356c791f42b07da04a9c5463666e418e0733af21`.

The complete harness log is `acceptance-packaged.log`. Additional independent executions cover the five original stores (`recovery.log`), previous lock mismatch (`mismatch.log`), whole-dataset comparison after adoption (`upgrade-isomorphism.log`), lexical persistence (`literal-final.log`), maximum duration and historical root resolution (`final-edition-extremes.log`), and isolated group timings (`group-evaluator.log`).

## 41. Limits

The upgrade inventory covers the 13 measured transitions. Other edition pairs fail closed. There is no automatic in-place conversion or downgrade. Rollback reopens the original store with its original deployment. The model describes fixed elapsed windows. Calendar schedules, regulatory periods, automatic aggregation, nested repeated logical groups and general aggregation-function vocabulary remain outside this extension. The first Semantic Discovery milestone remains open.

## 42. Acceptance matrix

All results below refer to executed checks. Section numbers identify the evidence and its scope.

| Criterion | Result and evidence |
|---|---|
| Single public Data property | Pass. The measured native union gained one datatype property and four triples. All other vocabulary counts stayed fixed (4-5). |
| Immutable schema scope and explicit semantics | Pass. The shape accepted the schema revision and rejected a declaration on another subject (3-4, 9). |
| Datatype and reasoning guarantees | Pass. Packaged Jena, OWL Micro, OWLAPI profile comparison and separate TDB2 read/write JVMs verified the selected representation (6). |
| Positive elapsed duration and safe bounds | Pass. The shared parser and packaged shapes enforced positivity, component bounds and nanosecond precision (7-9, 25). |
| Exact equality | Pass. Equivalent minute, second, day and fractional representations matched. Distinct five-minute, half-hour and one-hour windows differed (8, 24-25). |
| Calendar, malformed and ambiguous evidence | Pass. Validation rejected years, months, invalid lexical forms, wrong types and multiple values (7-9, 25). |
| Optionality and missing evidence | Pass. Schemas without duration remained valid. D failed to establish an explicit duration requirement (9, 24). |
| Identifier-valued interval | Pass. The separate legacy request retained AGGREGATION_INTERVAL_UNSUPPORTED (2, 21, 23). |
| Historical and current ontology resolution | Pass. Exact root and Data releases and active aliases resolved through the selected catalog (6, 10-12). |
| Deterministic composition identity | Pass. All 13 measured transitions agreed with independently applied and verified compositions (13). |
| Lock and source preservation | Pass. Wrong-composition open failed. Original cold installation and lock hashes matched (14). |
| Explicit upgrade and immutable history | Pass. Adoption produced a successor head. An independent whole-archive graph comparison verified original assertions, receipts, publication, revisions and internal graphs (15-16). |
| Historical review provenance | Pass. Authorized inspection returned the original record and recorded composition. It established no current match after adoption (17). |
| Independent current review and revocation | Pass. New-edition authorization established one match and targeted revocation removed it (17, 40). |
| Independent SDK | Pass. Packaged authoring emitted a typed duration with its original spelling (18). |
| Secured admission and governed publication | Pass. Valid receipts remained pending until publication. Cross-owner modification, invalid duration and in-place revision changes were rejected (19-20, 25). |
| Successor and historical schema pins | Pass. B published an independent PT1H successor while its offering still selected the original PT30M revision (16, 20, 22, 24). |
| Scoped grouped evaluation | Pass. The correlated request used its authorized container, members and exact schema after restart and restore (22-25, 33). |
| Independent contract constraints | Pass. Temporal basis, grain, function designation, datatype, unit, required member, mapping and allocation controls retained their independent outcomes (21-25, 32-33). |
| Protected evidence | Pass. Hidden historical metadata and missing mandatory evidence did not establish compatibility (21-25, 35). |
| Authorized explanations | Pass. The HTTPS assertions checked equality, mismatch and missing evidence against the exact revision and captured context (23-24). |
| Actual provider selection over HTTPS | Pass. Only B matched PT30M. Only C matched PT60M and PT1H (24). |
| Domain-independent operation | Pass. Native only, banking, insurance, manufacturing and the combined installation ran the same evaluator (24, 26-30). |
| Recovery | Pass. Grouped duration selection survived restart and cold restore in all five installations. All five historical recoveries passed separately (24, 31). |
| Mapping and grouped regressions | Pass. The existing selector, owned-endpoint, BROADER, allocation and historical-group scenarios ran in the complete harness (32-33, 40). |
| Fourth-provider, banking and existing Discovery behavior | Pass. Governed onboarding, independent invocation, the restricted consumer and banking gold set passed alongside the catalog, runtime and preference regressions (34, 39-40). |
| Bounded work and dependencies | Pass. Parsing, normalization, comparison, grouped evaluation and HTTPS were measured. The 35 external runtime JARs retained their digests (35-37). |
| Complete regression and hygiene | Pass. Both Git whitespace checks passed. All pre-existing analysis assets retained their hashes. The clean reactor retained every one of the 647 baseline tests and passed 649 in total (38-40). |

Step 22.7 — Governance & Authority Qualification is next. The first Semantic Discovery milestone remains open.

PASS — Step 22.6 complete. Aggregation Interval Metamodel Extension accepted.
