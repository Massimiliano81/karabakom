# Enterprise ABox persistence

The embedded store holds descriptions of assets, capabilities, contracts, schemas, bindings, mappings and governance declarations. Supply synthetic descriptions or authorized enterprise definitions. Business records, telemetry, runtime instances and health observations belong outside this store. The trusted Java caller owns admission of submitted RDF. Named graph ownership identifies provenance and enforces immutable definitions. Future service consumers must authenticate callers and enforce provider and resource authorization before invoking these trusted local APIs. See the [provider security contract](provider-security.md).

## Installation

Save this configuration as `karabakom.yaml` in the installation directory. The same optional section works with all Domain Setup recipes.

```yaml
karabakom:
  setup:
    version: 1
    ontologies:
      native: {}
  persistence:
    version: 1
    type: tdb2
    directory: ../data/tdb2
```

All three persistence fields are required when the section is present. The strict setup parser rejects unknown and duplicate keys, unsupported types and versions, and non-string directories. A relative directory resolves against the YAML file's parent. Setup validates the settings without accessing the directory. Only normalized ontology selections and profile choices enter the intent digest. Apply ontology changes explicitly. Moving the storage location leaves the ontology lock bytes intact and selects a different physical store.

With the persistence JAR and runtime dependencies on the classpath, the following Java code creates a store, commits one description and opens it again. Use a new directory for the create operation.

```java
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import org.apache.jena.rdf.model.ModelFactory;
import org.apache.jena.vocabulary.RDF;
import org.karabakom.persistence.Tdb2KnowledgeStore;
import org.karabakom.setup.Installation;
import org.karabakom.engine.query.*;

void main() throws Exception {
    var installation = new Installation(Path.of("config"));
    installation.apply(); // Explicitly accept the desired ontology composition.
    var packet = ModelFactory.createDefaultModel();
    String graph = "urn:karabakom:enterprise:assertions:catalog-v1";
    packet.createResource("urn:example:catalog").addProperty(RDF.type, packet.createResource(
        "https://karabakom.org/karabakom/ontology/asset/Application"));
    try (var store = Tdb2KnowledgeStore.create(installation)) {
        store.commit(store.current().id(), Map.of(graph, packet), Set.of(graph), Set.of());
    } finally {
        packet.close();
    }
    try (var store = Tdb2KnowledgeStore.open(installation);
         var view = store.view(store.current().id(), false)) {
        var result = view.sparql().execute("ASK { <urn:example:catalog> a ?type }",
            QueryScope.namedGraph(graph), QueryOptions.defaults());
        System.out.println(((AskQueryResult) result).answer());
    }
}
```

## Module and lifecycle boundaries

| Consumer | Direct production dependencies |
|---|---|
| Engine | Native ontology JAR, Jena ARQ and SHACL 6.3.0, SLF4J |
| Setup | Engine, SnakeYAML 2.7, Gson 2.15.0 |
| Persistence | Setup, Jena TDB2 6.3.0 |

The TDB2 dependency resolves through `jena-dboe-storage â†’ jena-dboe-trans-data` to the transaction, base and index modules. The root POM supplies the common Jena version. Sector artifacts enter the installation classpath independently. Run the Maven dependency plugin's `tree -Dscope=runtime` goal to inspect the full transitive tree.

The existing builder owns one in-memory dataset per engine. It classifies loaded documents by source family, attaches packaged reference, evidence and diagnostic graphs, then commits the build in one write transaction. Reads use scoped transactions. Query results and selected inference inputs detach from the dataset. Storage reuses these boundaries, the configured document index, validation manifest, strict resource loader and SPARQL executor.

Both storage entry points verify the YAML, accepted lock and resource bytes before opening TDB2. Create requires an absent or empty directory and creates a directory marker with exclusive creation. Open requires that marker and an existing TDB2 generation. Each handle locks the marker and owns the backend and verified engine. Close waits for in-flight transactions, releases TDB2's cached connection and directory lock, and closes the ontology handle. A failed initialization closes acquired resources. A partially initialized directory requires inspection by the operator.

## Governed import storage compatibility

Preparation of the first immutable import intent advances the private store format to 2 in the same TDB2 transaction. Both formats use the same physical store and semantic snapshots. Format 2 adds content-addressed workspace intents, inbox receipt links and private identity reservations. Import rows, selections and actor identities stay outside active and reference membership. Older format-1 binaries reject format 2 on open. For a downgrade restore a matching pre-extension backup, configuration, lock and packaged binaries. Whole-dataset administrative recovery includes the private workspace and inbox graphs.

## Format 1 and revisions

The store directory contains `karabakom.store` and a `database` subdirectory. A private named graph `urn:karabakom:storage:index` holds the store UUID, format integer, composition identity and current snapshot UUID. Each snapshot resource has its own UUID, creation instant, optional parent and exact sets of active and historical-reference graph names. It inherits the store's immutable format and composition identity. Enumeration follows parents back to the initial empty snapshot.

Enterprise graph names have the form `urn:karabakom:enterprise:<role>:<id>`. Roles are `assertions`, `governance` and `evidence`. IDs use ASCII letters, digits, dot, underscore and hyphen. Choose independent names for packets with independent publication lifetimes. Each packet owns its named RDF subjects and internal blank nodes. The same URI may occur as an object in many packets. A successor can cite a previously described stable asset or revision by URI. Separately identified reviews can cite a withdrawn revision. Package definitions separately when consumers need to resolve them independently of offering membership.

A packet's first commit freezes its entire graph, including revision-owned fields, contract slots and schema members. Submitting an isomorphic graph under the same name is accepted and can advance the snapshot. Conflicting content or defining the same named subject in a different packet is rejected. Blank nodes are standardized apart on insertion. Snapshots share immutable graph content. Withdrawing a packet from active membership preserves it for historical reads and future exact pins.

## Commit and inspection

`EnterpriseKnowledgeStore.commit` accepts the expected head UUID, newly supplied definitions, the complete desired active membership and optional, disjoint historical reference membership. Existing packets need only their names. Stabilize any supplied models for the duration of the call. TDB2 serializes writers, checks the base inside the transaction, and stages the candidate before validation. Only the staged content goes into the detached validation view. Publication writes the immutable membership and head in that transaction. Exceptions abort the write. A successful result contains both the new snapshot and its SHACL report.

Every commit validates the manifest's `complete-native` recipe, the selected installation profiles and applicable alignment shapes. Validation includes the selected enterprise packets, explicit historical references, packaged assertions and selected ontologies. A partial, nonconformant or budget-exhausted result rejects the write. External citations resolve against the selected declaring document, release and term kind, including supplied version and digest. Local references resolve within the proposed packet set. Container-relative field citations are checked against the selected schema member. The publisher supplies the historical dependency set. Validation makes no assertion about business truth, ownership credentials, actual authorization or provider availability.

| Inspection | Selection |
|---|---|
| Ontology or packaged knowledge only | Existing `Installation.startup()` engine |
| Current publication | `view(current().id(), false)` |
| Exact historical publication | `view(snapshotId, false)` |
| Publication plus its explicitly pinned reference graphs | `view(snapshotId, true)` |
| Individual enterprise assertions | `QueryScope.namedGraph(packet)` or `selectedGraphs(...)` on the view |
| Combined assertion scope | `QueryScope.semanticUnion()` on the view |
| Evidence and graph provenance | Explicit named graph or dataset scope |

The internal index is absent from every semantic view. Ontology union excludes enterprise assertions. Evidence graphs require explicit query selection. The reference-inclusive view is for resolving historical definitions. Use active membership for provider enumeration. Each detached engine remains independently usable until closed and supports the existing query, concept, validation and reasoning interfaces. Inference stays outside the persisted graphs.

## Operations

Use one owning application process per database directory on a filesystem that supports reliable exclusive locks. Independent read transactions can overlap one writer. Validation holds the writer for its duration. Each combined view copies the selected ontology composition and enterprise membership into memory. Validation adds another bounded working set. Opening a store verifies its lineage, so startup cost increases with history. Per-snapshot membership costs grow with the number of named packets. Definitions and backend indexes consume disk as the history grows.

For a Jena 5.5 to 6.3 upgrade use the [offline reload and recovery procedure](platform-deployment.md#store-upgrade-and-recovery). Stop the owner cleanly before taking a filesystem backup. Preserve the entire directory, administrator configuration, exact lock and matching packaged artifacts. Restore into an independent location, then verify the matching composition and inspect snapshots before use. Retain the source backup until verification finishes. Format 1 provides no pruning, live backup, automatic migration or distributed coordination. A future migration can explicitly validate a copy against a newly accepted composition and record provenance linking old and new stores. Controlled rollback and clean independent-process restart tests give no power-loss or disaster-recovery certification. ACL-denial tests depend on filesystem privileges. The suite uses deterministic path obstructions and ownership conflicts instead.

The packaged acceptance runner records startup, writes, reads, RDF sizes and logical file lengths in temporary directories on the executing host. Logical file lengths can include sparse or preallocated space. They do not measure occupied filesystem blocks.

The [registration inbox](registration-api.md) shares the TDB2 owner and write transactions. Pending packet storage sits outside snapshot graph membership.

The [governed registry](semantic-registry.md) describes the HTTPS management launcher, operator grants, durable decisions and snapshot publication on this installation.

Review records, scoped retry responses and publication outcomes reside in the private registration inbox graph. Published review assertions occupy immutable governance graphs in semantic snapshot membership. Cold export includes both. Preserve the active administrator configuration with the archive because effective review decisions depend on its issuer, ownership assignments and reviewer grants. After a verified reload into a fresh store, inspect the original receipt and exact revision under the restored policy and compare the history, digest, semantic head and effective outcome. The packaged review qualification repeats this inspection in independent processes.


The governed mapping qualification separately exports the closed approved and revoked states, restores each into a fresh store, and repeats the same Discovery request in a new JVM. The approved restore must return the original review identifier, digest, publication and semantic snapshot. Restored revocation must preserve history and remove the match. The synthetic consumer has explicit catalog permission so that missing runtime leases after restart do not prevent verification of semantic eligibility.

Mapping review records keep the original receipt and payload digest across cold export and verified reload. The extended profile adds a versioned semantic binding digest to the private issuance record. Reading an older record uses its original payload binding without backfilling the journal. Immutable snapshot membership, publication identities and revocation targets survive restore. Runtime leases start empty.

## Adopting the duration edition

Stop the old installation and retain a complete cold backup, original binaries, keys, YAML and lock. Export a separate cold copy using the existing StoreTransfer export operation and record the archive SHA-256. Set up a fresh installation with the same authorization policy and the corresponding 0.2.0-SNAPSHOT distribution selection. Use Setup apply and verify to create its own lock. The configured database directory must be absent.

With the destination's verified application and ontology classpath, run:

```
java -cp <destination-classpath> tools/storage/org/karabakom/tools/DurationEditionTransfer.java <new-installation> <archive.nq> <export-sha256>
```

This offline operation checks the archive digest and whole-dataset isomorphism before changing the copied store. It requires a recognized source/destination composition pair from the packaged upgrade inventory. It creates a new head with the previous membership and records the original composition for historical snapshots. No definitions, receipts or review decisions are issued by transfer. Current mapping approval requires a new proposal in the current composition and independent authenticated review. Reopen the original installation and original store for rollback. Writes made after cutover belong to the new store.

## Durable business authority

TDB2 retains the original assertion packet, private issuance record, exact jurisdiction, authenticated principal, policy identity and composition. Publishing and invalidating an endorsement each advance the semantic head and record that snapshot in the same writer transaction. The target retains its issuance and publication history after invalidation. Cold export and restore copy this evidence with the existing store. Runtime leases must be established again after restart. Current operator grants control historical inspection.

## Private integration workspace

The existing TDB2 handle owns urn:karabakom:storage:import-v1. Blank-node records have literal-only fields and a private lookup key. The source key includes the authenticated issuer, assigned provider and source UUID. Attempt and revision keys extend that source key. The detached document is bounded version-one technical JSON. Imported identifiers never become RDF subjects, predicates, graph names or linked resources. The reopen inventory permits this exact private graph. The default graph must still be empty.

Normalization runs before the existing TDB2 writer transaction. The writer resolves the live owner before reading private state and rechecks authorization before commit. Source head, immutable revision, receipt and capacity ledger commit together. Exceptions abort the writer, including authorization loss after staging. Replays consume a receipt only for a new attempt. The private ledger caps each owner's records at the installation's maxPending ceiling independently of the registration inbox. Administrative capacity planning must include private history. There is no background deletion.

Enterprise descriptors admit only enterprise packet names. The detached published view and its semantic union contain the selected snapshot graphs and installed ontology. Discovery reads filter enterprise membership and the installation-owned comparator uses only ontology. URI-based cross-graph subject and relationship scans cannot select private blank subjects or literal fields. Access to the raw database directory and offline exports remains an administrator privilege.

Cold backup covers the complete closed directory. StoreTransfer export includes private records in its administrative N-Quads archive, and verify checks whole-dataset isomorphism. Restrict archives, configuration and source assignments to authorized administrators and restore the matching policy and compiled adapter identities. A semantic snapshot is insufficient for workspace recovery. Older binaries reject stores containing the new graph at inventory validation. Retain the pre-import backup and matching installation for downgrade.

Successful metadata acquisition appends an owner-scoped receipt to the existing private import journal. Its acquisition field records sanitized transport evidence and the digest of the bounded document. Earlier normalization receipts omit that field. Acquisition creates no draft or published graph. The workspace rechecks the persisted source configuration in a short read transaction before transport and verifies ownership again inside the receipt transaction. [Acquisition contract](design/ecosystem-integration.md#secure-acquisition)

OpenAPI submission verifies each member against an acquisition receipt for the
same source. The normalization receipt stores logical names, SHA-256 digests
and acquisition attempt IDs. The revision covers the normalized result. It can
remain stable across changes to excluded examples. The existing private
journal stores the structured contract alongside its operation citations.
Older citation-only records omit the optional contract and bundle fields.
See the [OpenAPI import profile](design/ecosystem-integration.md#openapi-import-profile).

Private semantic mapping revisions and their source-draft history ledger use the existing workspace graph,
owner capacity and transaction boundary. Administrative whole-store export includes those records. Published
snapshot membership, reasoning inputs and public semantic queries exclude the workspace. A confidential archive
must receive the same access controls as the source store. See the [mapping contract](design/ecosystem-integration.md#semantic-mapping-manifest).

Deterministic matching uses the same private mapping revision ledger and capacity limits. Generated receipts store actor-attributed decisions, evidence and the policy version beside the validated manifest. Entirely unmatched requests allocate no candidate revision. Reopen reconstructs the lexical index from the verified installed ontology.

Deterministic receipts retain the generating policy identifier. A change of policy creates a distinct generation identity even for the same actor, selector, source revision and edition. Readers decode earlier receipts with their historical evidence fields. Re-evaluation appends through the same private validator and leaves the original receipt addressable.

English-3 comparative observations use the existing private decision evidence fields. Re-evaluating an English-1 or English-2 source revision binds the new generation to the same immutable draft and installed composition through the existing manifest validator.

### Private clarification records

The workspace graph in the existing store retains questions, actor-attributed response receipts and links to
validated clarified candidates. A writer checks the current source head, installed composition and owner grant.
Answer and candidate append in the same transaction. Replay at the current revision returns the recorded response.
A changed head prevents a new submission while historical reads retain the earlier evidence. Stable source, revision,
selector and composition keys scope the response history across actors. Neither timestamps nor the last response
choose the winning interpretation. Separate bounded transactions serve summary queries. A summary spans multiple reads instead of a
transactionally consistent snapshot across a whole workflow.

At most 32 questions can be stored per draft and 16 answers per question. Question and candidate payloads each
have a 131,072-unit ceiling and the answer receipt has an 8,192-unit ceiling. The ordinary candidate ledger limits also
apply to selected answers. Matching and validation run before the answer's store write transaction. The originating
English-3 candidate can already exist when a later question or answer fails. Published snapshot membership and the
private workspace remain separate. Administrative dataset export carries this private evidence with the source store.
[Application contract](design/ecosystem-integration.md#private-clarification-and-governed-reuse-eligibility)
