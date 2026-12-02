# Native Data model

## Design and responsibilities

A dataset describes a collection of observations. Its identity persists across changes to the logical structure it uses. A Dataset specializes Asset DigitalAsset. A DataSchema is an independently managed Core SemanticResource. A Core ResourceVersion of a dataset pins exactly one Core ResourceVersion of a schema. Schema revision IRIs identify descriptions of one logical observation, including its subject, grain and owned elements. Different datasets may share a schema revision.

The repeatable unit is the whole observation. A currency, date or identifier qualifies an amount within that same occurrence. A schema can describe many loan observations without making four parallel lists or asserting any observation instances. Within an observation explicit qualifier links require scalar endpoints. Repeated independent values have their own per-observation bounds. Nested repeated groups and correlations between their members require a richer future profile.

A DataElement identifies one member definition in exactly one schema revision. Every successor uses fresh element IRIs, including for unchanged roles. An old dataset pin or a parameter citation therefore still names the original description. This applies ADR 0012's ownership principle to schemas using existing Core revision and lifecycle semantics. No new revision class or separate versioning mechanism is needed.

## Dependencies and reuse

Data directly imports the versioned Core and Asset modules. Capability remains an independent sibling. Core SemanticReference and its existing entity-kind vocabulary support a contract parameter citing a named schema revision or an element by its exact IRI. A citation of a stable schema identifies the history and leaves the revision unspecified. The citation asserts neither mapping approval nor compatibility. ContractParameter carries direction and contractual participation guarantees. DataElement describes structure within an observation. Using contract predicates on a schema member would trigger the contract-slot ownership and direction constraints in a combined profile.

Observation grain is an identified designation on a schema revision. Element membership and qualification are direct relationships. Logical datatypes are named by absolute IRI literals. These choices avoid separate relationship, representation and granularity class hierarchies. The design covers logical information descriptions. Access distributions, physical schemas, data ingestion and runtime processing are outside this increment.

## Native vocabulary

Prefix kdata expands to `https://karabakom.org/karabakom/ontology/data/`. Version 0.1.0-SNAPSHOT has its own document IRI under this base. Term names remain stable. Dataset, DataSchema and DataElement have the identity boundaries above. All properties describe direct declarations. The profile supplies local counts and type tests. The ontology avoids global domain and range inference for partial descriptions.

| Property | Subject | Value and expected count |
|---|---|---|
| describedBySchemaRevision | Dataset revision | Exactly one identified Core revision of a DataSchema |
| hasElement | Schema revision | One or more identified DataElements. Each has exactly one incoming owner. |
| observedSubject | Schema revision | One IRI identifying the entity kind observed |
| observationGrain | Schema revision | One IRI identifying the unit of observation, such as a loan at a close |
| temporalBasis | Schema revision | Optional IRI distinguishing operational observation from historical close |
| elementRole | Element | One IRI identifying what the value means relative to that subject |
| logicalDatatype | Element | Optional absolute xsd:anyURI literal naming the logical type of each value |
| identifierScheme | Element | Optional scheme IRI for interpreting identifiers |
| namingAuthority | Scheme | One authority IRI for a scheme used in the description |
| fixedUnit | Element | Optional IRI for a fixed unit or currency |
| qualifiesElement | Element | Zero or more distinct scalar elements of the same schema revision qualified by this contextual value |
| minimumOccurrences | Element | One nonnegative xsd:integer counting values per observation. Zero permits omission. |
| maximumOccurrences | Element | Optional finite nonnegative xsd:integer at least equal to the minimum. Absence leaves the limit unspecified. |

logicalDatatype and the two bounds are datatype properties. All other properties above are object properties. A varying currency is a contextual value with a currency role, linked to its amount. A schema can declare the same qualifier for several amount elements. Observation dates convey when the value applies. A Core effective date describes the validity of metadata. Neither date establishes operational freshness. Designations such as information roles and temporal bases can be reused between contract and data descriptions without identifying their slots or asserting compatibility.

## Synthetic banking examples

The [banking fixture](../libraries/karabakom-engine/src/test/resources/data/banking.ttl) describes three dataset identities. Operational principal is a decimal amount for one loan at observation time. Historical principal describes a loan at close, with its closing date and currency. The exposure dataset describes principal, interest and fees as distinct components of exposure. The exposure and principal amounts both have the label "balance". Their logical roles distinguish them.

In the archive, every occurrence of an observation carries its own loan key, principal, currency and date. The collection may contain any number of such occurrences. Members never pair by list position. The second archive schema requires a booking ledger identifier from a separate authority. Its predecessor still describes the first dataset revision. The risk schema also includes independent, optional, repeatable functional domain codes. The [ownership and grouping decision](adr/0013-observation-granularity.md) states the limits of this representation.

With ex bound to urn:fixture:data:, kcore to the Core namespace and kdata as above, these queries inspect declarations across revisions.

```sparql
SELECT ?datasetRevision ?schema ?grain ?amount ?qualifier ?role WHERE {
  ?datasetRevision kcore:isVersionOf ex:archive ; kdata:describedBySchemaRevision ?schema .
  ?schema kdata:observationGrain ?grain ; kdata:hasElement ?amount, ?qualifier .
  ?amount kdata:elementRole ex:principalAmount .
  ?qualifier kdata:qualifiesElement ?amount ; kdata:elementRole ?role .
} ORDER BY ?datasetRevision ?role
```

Resolve the named-individual citation in the joint fixture by comparing the literal IRI with the identified member. Repeating this query after adding close2 still returns close1 and close1Principal.

```sparql
SELECT ?schema ?element WHERE {
  <urn:fixture:capability:closing1Amount> kcore:hasSemanticReference ?ref .
  ?ref kcore:referencedTermKind kcore:NAMED_INDIVIDUAL ; kcore:referencedTermIRI ?iri .
  ?schema kdata:hasElement ?element .
  FILTER (STR(?element) = STR(?iri))
}
```

The FIBO Loans 2026Q3 hasLoanBalance object property supplies financial context for principal. It is a relationship on a loan. A decimal element represents only its amount role. The independent BIAN landscape 0.3.0 ServiceDomain class supplies context for a functional domain code. The OMG Commons 1.3 IdentificationScheme class supplies context for the synthetic loan key scheme. The fixture records stable and versioned ontology IRIs, release, term IRI and kind. An integration test resolves each source version through the offline catalog and checks the declaration in that specific document.

## Structural validation and offline selection

Select the Core, Asset and Data shape files together and include the native Data closure in the asserted data graph. To validate the contract example, also include the Capability closure, its banking fixture, the citation overlay and its profile. The catalog maps both Data aliases to ontologies/metamodel/karabakom-data.ttl. The manifest assigns that path to urn:karabakom:graph:ontology:karabakom-data with role ONTOLOGY. Shapes and examples remain separate.

Identity shapes follow incoming isVersionOf links, catching revisions that lack all Data predicates. Declarations target subjects using Data properties as well as typed elements and pinned revisions. Core checks revision identifiers and qualified references. Asset and Core class targets recognize Dataset through the asserted subclass chain. Data checks pin ownership, nonempty observation structure, element role, ownership and bounds, and qualifier scope and multiplicity. Schema and dataset identities may exist before their first revision. An isolated node lacking any identifying type or predicate cannot be recognized as a submission by SHACL.

A successful validation applies to the selected metadata snapshot. Durable retention of historical declarations requires future persistence guarantees. Neither validation nor a citation establishes payload validity, freshness, permission, data authority or semantic compatibility. Changes to scheme meaning or naming authority require a new designation to keep prior descriptions interpretable.

## Fixed elapsed aggregation windows

In Data edition 0.2.0-SNAPSHOT, an observation schema revision can declare one `data:aggregationDuration`. A five-minute window is written as `"PT5M"^^xsd:dayTimeDuration`. A schema with no window declaration remains valid. No observation category or aggregation function follows from presence or absence. An independently mandatory mean or sum must be supported by the observation's semantic designation.

The Data shape checks the revision owner, literal datatype, cardinality, lexical form, strict positivity and bounds. Each integral component has at most eight digits. Fractional seconds have at most nine. A fixed elapsed day equals 24 hours throughout the year. [ADR 0020](adr/0020-observation-aggregation-duration.md)
