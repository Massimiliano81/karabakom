# ADR 0020. Record the elapsed aggregation window on a schema revision

## Decision

A Data schema revision describes one repeatable observation under ADR 0013. An hourly grain designation could previously distinguish a named kind of observation, but could not answer whether its guaranteed window lasted 3,600 seconds. The 0.2.0-SNAPSHOT edition adds the optional datatype property `data:aggregationDuration`. Its domain is the existing Core ResourceVersion. The Data shape targets subjects declaring the property and requires a revision of a DataSchema with its usual subject, grain and members.

The literal has datatype `xsd:dayTimeDuration`. The selection of this datatype is enforced by SHACL and admission. OWL 2's standard datatype map omits it. The ontology declares a datatype property without adding a formal range axiom for an unrecognized OWL datatype. Reasoning about classes and imports continues to use the selected profile. Duration comparison uses explicit authorized assertions.

The profile admits at most one positive value, up to eight decimal digits per day, hour, minute or integral second component and up to nine fractional second digits. Days last exactly 86,400 seconds. Java normalizes the components into exact seconds and nanoseconds. Providers keep their original lexical forms, packet bytes and payload digests. Equality establishes a duration condition only. All other mandatory conditions still apply.

## Editions and trusted history

The separately packaged native artifact uses the existing Maven coordinates with version 0.2.0-SNAPSHOT. Install exactly one version on a process classpath. The new Data and native root IRIs have new version identifiers. Historical exact IRIs point at historical documents, while stable aliases select the installed edition. Unchanged imported modules retain their version IRIs. The banking distribution for this edition keeps its alignment RDF and citation identities and pins the compatible native version in its manifest.

Installation verifies the selected closure, validation resources and composition digest. An administrator may adopt a qualified edition pair through a verified cold export to a new installation. The restored store gains a successor snapshot with unchanged membership. The previous composition stays available as the context of earlier snapshots. Prior receipts and review records retain their original composition. A new effective approval requires an authenticated proposal and independent review in the new composition. Historical inspection uses the original jurisdiction. See [Enterprise persistence](../enterprise-persistence.md).

## Authoring and evaluation

The SDK and registration service use the same bounded parser as Discovery. The SDK retains the literal spelling. Admission uses the property inventory from the selected artifact. Publication validates the schema shape and immutable revision ownership. A change to a window requires a successor revision with fresh element identities.

Discovery resolves the exact schema and member through a Data pin or through the offered dataset and the scalar slot's member citation. Grouped fields retain their binding-owned container and relative correspondence. Matching runs after the other field, membership and grant checks. The snapshot and composition accompany the result. If the required fact is hidden, absent, malformed or ambiguous, the candidate cannot establish compatibility.

## Alternatives and limits

Labels and sector-specific properties would prevent domain-independent quantitative equality. An hourly grain, data freshness threshold, review validity interval or SOSA phenomenon time answers a different question. Calendar months and years need a calendar and an anchor. Replacing documents under existing version IRIs would change the meaning of historical references. These alternatives were rejected.

The property supplies no aggregation function, alignment, sliding step, sampling or reporting frequency, timezone rule, occurrence count or permission. Matching does not aggregate, split or combine observations. The previous identifier-valued interval request remains unsupported.
