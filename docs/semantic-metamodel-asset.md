# Native Asset model

Step 13.3 describes identifiable digital resources and what a particular revision says about them. A bank can describe an application, an independently identified service inside it, and an AI agent using the same history model. A discovery client would need additional evidence to answer which of these can supply a specified outcome.

## Vocabulary and identity

The prefix `kasset:` expands to `https://karabakom.org/karabakom/ontology/asset/` for every class and property below. Version 0.1.0-SNAPSHOT has version IRI `https://karabakom.org/karabakom/ontology/asset/0.1.0-SNAPSHOT/` and Apache-2.0 license metadata. Term IRIs remain stable across releases.

```mermaid
classDiagram
    SemanticResource <|-- DigitalAsset
    DigitalAsset <|-- SoftwareSystem
    SoftwareSystem <|-- Application
    SoftwareSystem <|-- SoftwareService
    SoftwareSystem <|-- AIAgent
    ResourceVersion --> SemanticResource : isVersionOf
    ResourceVersion --> ProviderRole : hasProviderRole
```

| Class | What its IRI identifies |
|---|---|
| DigitalAsset | Persistent identity of a digital resource. This accommodates future informational assets. |
| SoftwareSystem | Coherent digital resource implemented in software. |
| Application | Software system identifiable by functional purpose. Its interface can be unknown. |
| SoftwareService | Identifiable software system performing a service, including a component embedded in another system. |
| AIAgent | Software system capable of selecting actions towards a goal. The definition is independent of the implementation technique. |
| ProviderRole | A declaration of provider participation scoped to one asset revision. Its IRI gives a future offering a specific declaration to cite. |

A single identity can satisfy several classes. For example, a credit risk application can also be an agent. Both use Core revision IRIs, identifiers, lifecycle and supersession. Future offerings could cite the same role for multiple outcomes or bindings. Consumer participation needs no mandatory counterpart role here.

## Revision declarations

All three properties are ordinary OWL object properties. Their subjects are describing revisions. Their meanings are direct, and their validation types are local to the profile. The vocabulary has no global domain or range assertions for these properties. In particular a partial triple cannot classify its endpoints by domain or range inference.

| Property IRI (prefixed) | Value and meaning | Use |
|---|---|---|
| kasset:hasComponent | Stable DigitalAsset IRI identifying a direct constituent of the described asset at this revision | Find components of a selected historical description. |
| kasset:dependsOnAsset | Stable DigitalAsset IRI identifying a direct dependency of the described asset at this revision | Inspect declared dependencies without resolving versions or invoking services. |
| kasset:hasProviderRole | ProviderRole IRI qualifying the described asset's participation as a provider | Follow the incoming declaration and Core identity link from a future offering's provider reference. |

Use the revision's Core effective interval when supplied. A target asset IRI alone selects no target revision. A later revision can omit a declaration. Under open-world semantics that omission leaves the later relationship unknown. Composition establishes neither ownership nor availability. Dependencies grant no access. Provider declarations establish no capability, authority, endpoint, permission or operational status.

An inverse composition property would lose sight of which revision documents membership unless its object were also the describing revision. Reverse triple patterns already answer that question. The module adds no inverse, transitive, functional or disjointness axioms. Existing OWL Micro reasoning supports the subclass chain. Validation can select declarations by property use, so a separate AssetVersion class would add no necessary targeting or identity semantics.

## Structural validation

Load both local profiles explicitly with `ShapeSet.load(500, "shapes/karabakom-core-shapes.ttl", "shapes/karabakom-asset-shapes.ttl")`. Use the submitted assertions plus the standalone Asset/Core ontology closure as the data graph. SHACL's class targets and class tests follow asserted subclass paths in that graph. Detached fixtures containing only leaf types need this schema context. Import traversal loads OWL documents and does not select shapes.

* Core Resource and Asset Asset both target all three banking identities through the class hierarchy. Both require IRI identity.
* Core Revision targets the three explicitly typed revisions. Each needs exactly one identified SemanticResource and one nonempty string version identifier. Core also checks optional dates, statuses, citations and supersession.
* Asset Declaration targets every subject of any of the three Asset properties, even an untyped subject. It checks ResourceVersion membership, a DigitalAsset owner and typed IRI targets. Its local SPARQL constraint compares the component with the revision's owner.
* Asset Role targets the two declared role individuals. Each needs an IRI and exactly one incoming declaration in the submitted graph. Fresh roles can be declared in successive revisions. The ledger service needs no role.

These checks concern the supplied description. Isolated untyped nodes have no guaranteed focus. Completeness of an organization's inventory, durable immutability, lifecycle selection and publication eligibility require other evidence.

## Synthetic example

With `ex:` bound to `urn:fixture:asset:` and `kcore:` to `https://karabakom.org/karabakom/ontology/core/`, the second banking revision adds a ledger component and a provider declaration.

```turtle
ex:bank a kasset:Application .
ex:ledger a kasset:SoftwareService .
ex:bank2 a kcore:ResourceVersion ;
    kcore:isVersionOf ex:bank ; kcore:versionIdentifier "2" ;
    kcore:hasStatus kcore:ACTIVE ; kcore:supersedesVersion ex:bank1 ;
    kasset:hasComponent ex:ledger ; kasset:hasProviderRole ex:bankProvider .
ex:bankProvider a kasset:ProviderRole .
```

The complete [banking fixture](../libraries/karabakom-engine/src/test/resources/asset/banking.ttl) also describes the retired first revision and a draft credit risk agent revision. The agent depends on the ledger and has its own provider declaration. To list provider declarations using the same prefixes:

```sparql
SELECT ?asset ?revision ?role WHERE {
  ?revision kcore:isVersionOf ?asset ; kasset:hasProviderRole ?role .
} ORDER BY ?asset ?revision
```

To list direct users of the ledger by revision:

```sparql
SELECT ?asset ?revision WHERE {
  ?revision kasset:dependsOnAsset ex:ledger ; kcore:isVersionOf ?asset .
}
```

## Reuse, composition and future integration

The [reuse register](semantic-metamodel-ontology-reuse.md) identifies the local independent BIAN ServiceDomain, ServiceOperation and BusinessCapability as architectural responsibility, action and organizational ability respectively. A native software service identifies the software realizing some function. The bundled FIBO hasLoanBalance property supplies financial meaning, and OMG Commons Classifier represents scheme-based classification. None supplies revision-qualified software identity or provider participation. Define these locally, allow qualified Core citations where evidence exists and defer formal alignments to Step 13.9.

The catalog maps both Asset aliases to `ontologies/metamodel/karabakom-asset.ttl`. Asset imports only the versioned Core. The composition root imports the versioned Asset; the source manifest assigns its exact path to the ONTOLOGY graph `urn:karabakom:graph:ontology:karabakom-asset`. Shapes and fixture assertions are selected separately. The [acceptance report](analysis/semantic-metamodel-asset-acceptance.md) records measured inventories.

A future CapabilityOffering revision can identify a ProviderRole and follow the declaring revision to its persistent asset. Step 13.4 must define offering and contract semantics before this becomes a discoverable commitment. A future Data module can specialize DigitalAsset for datasets independently of SoftwareSystem.
