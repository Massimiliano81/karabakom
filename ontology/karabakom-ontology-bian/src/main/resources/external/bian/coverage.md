<!-- SPDX-License-Identifier: Apache-2.0 -->
# Semantic coverage and known limitations

This is an independent OWL representation of the BIAN architectural metamodel, accompanied by a limited source-evidenced projection of admitted BIAN 14.0.0 publications. Its permitted audience is **local-candidate**.

| Measure | Coverage in available-1 |
|---|---|
| Source selection | 18 of 1,032 inspected publications were individually admitted and converted. The 498 deferred mixed BOM publications and 516 deferred ISO/DDD publications are excluded. No architecture portal data or Model Access response was admitted. |
| Vocabulary | Seven modules and one root. Of 44 project classes, 21 have individuals including named-subclass membership across all four roles. The other 23 classes are present with empty populations. |
| Domain identity | 17 project-identified logical Service Domains and 17 release-specific domain records. Legal Advisory has two technical publications and one domain identity. There are zero scheme-qualified official domain IDs. |
| Landscape and capability | Zero populated Business Areas, Business Domains or Business Capabilities. The authoritative Service Landscape hierarchy and capability assignments are missing. |
| Design | One Control Record and two Behaviour Qualifiers. Five evidence pointers support one Servicing Activity Analysis domain-to-Control Record link. Neither qualifier has a verified parent record. |
| Business information and scenarios | Zero populated Business Object Definitions, Business Scenarios, Service Connections or Business Event types. An interface schema represents a technical declaration. |
| Technical metadata | 17 REST publications, one async publication, 12 HTTP operations, six async operations, 77 interface schemas and three message definitions. Fifteen REST publications have an explicit zero-method count. |
| Operation alignment | Zero populated architectural Service Operations and zero verified technical-to-architectural crosswalks. All 18 technical operations have an unresolved mapping diagnostic. |
| Evidence and diagnostics | 546 assertions, 767 witnesses and 58 source-located diagnostics. Four unresolved parameter references occur in the Interactive Help publication. |

BIAN reports 322 architectural Service Domains. Each of four publication families has 258 filename keys. The arithmetic difference of 64 cannot identify a verified set of missing domains. BIAN counts 4,905 architectural Service Operations and 242 logical Semantic APIs. Neither is a denominator for this package's technical operation or document occurrences. The release notes are a bibliographic reference. Loading and querying this package works offline. [BIAN v14.0 release notes, Figure 1 and §11](https://bian.org/wp-content/uploads/2026/02/BIAN-v14.0-Release-Notes-v1.0_-Final-Version.pdf)

An empty result for an architectural join leaves the relationship unknown. Diagnostics record the gaps actually observed. Upstream source pointers identify evidence locations even when a user lacks the original bytes. Reconstructing and explaining the witnessed RDF needs only this package. Independently checking a pointer against the original YAML requires separately entitled source access.

The provisional namespace is `https://example.org/independent-banking/`. It has no permanent public stewardship. Project registry IDs, publication occurrences, diagram locators and official architectural identifiers have different scopes. No deployment endpoint or operational customer data is represented.
