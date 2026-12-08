# Governed publication sector oracles

Each sector directory contains the supplied OpenAPI bytes, the expected
registration packet, and the installation assignments and correspondence
positions in `oracle.json`. The inputs describe synthetic services. The one
successful response carries a JSON string containing the IRI of the chosen
entity. The owner asserts that the body is required and identifies its sector
meaning. Each input names a string-valued property declared in that edition.

The expected packets use the same local resource names across disjoint
provider namespaces. Each response slot has occurrence bounds of one within
the selected response. The private position pins the status; its correspondence
uses the JSONPath root of the successful JSON representation. The packet
continues to require owner intake and independent publication review.

This directory is historical qualification evidence for the removed manual
import and publication workflow. Its standalone verifier and conversion
rejection script are no longer part of the retained test suite. The source,
packet, oracle, and recorded qualification results remain available for
historical comparison. Current semantic reference, SHACL, registration, and
persistence guarantees are tested through the retained component suites.

| Sector | Quads | Assigned subjects | Installed validation outcome |
|---|---:|---:|---|
| Banking | 93 | 23 | CONFORMANT |
| Insurance | 93 | 23 | CONFORMANT |
| Manufacturing | 93 | 23 | CONFORMANT |

These observations apply to the SHA-256 digests of the source, expected packet
and ontology documents in each oracle. End-to-end qualification must separately
compare importer output, accepted receipts, reviewer decisions, discovery and
withdrawal to the approved acceptance matrix.
