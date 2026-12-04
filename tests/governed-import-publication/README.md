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

Run `VerifyOracle.java` with the integration test runtime classpath and the
registration module classes. Supply one sector fixture directory and a fresh
scratch directory as positional arguments. The program provisions a local
installation, checks the exact registration scope and term references, then
commits the expected RDF through the enterprise store to exercise the installed
SHACL profile and citation verifier.

On the packaged integration runtime classpath, compile
`VerifyConversionRejections.java` with `javac -cp <classpath> -d <classes>`.
Run `org.karabakom.integration.VerifyConversionRejections` with those classes
and the same jars on the classpath, passing the Banking fixture directory.
The verifier compares the positive control to the independent packet before
checking six changes to the source contract or selected correspondence.

| Sector | Quads | Assigned subjects | Installed validation outcome |
|---|---:|---:|---|
| Banking | 93 | 23 | CONFORMANT |
| Insurance | 93 | 23 | CONFORMANT |
| Manufacturing | 93 | 23 | CONFORMANT |

These observations apply to the SHA-256 digests of the source, expected packet
and ontology documents in each oracle. End-to-end qualification must separately
compare importer output, accepted receipts, reviewer decisions, discovery and
withdrawal to the approved acceptance matrix.
