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

Existing format-2 stores can contain content-addressed import intents, inbox receipt links and private identity reservations created by the removed import workflow. Both formats use the same physical store and semantic snapshots. Historical import rows, selections and actor identities remain outside active and reference membership. Older format-1 binaries reject format 2 on open. For a downgrade restore a matching pre-extension backup, configuration, lock and packaged binaries. Whole-dataset administrative recovery includes the private acquisition and inbox graphs.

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

## Retained acquisition evidence storage

TDB2 retains source configuration pins and immutable acquisition receipts with exact original bytes in the private import graph. The source key includes the authenticated issuer, assigned provider and source UUID. `AuthorizedAcquisition` rechecks owner and configuration before recording an attempt. The store verifies the supplied digest, rejects conflicting attempt reuse and commits receipt and bytes atomically. `originalEvidence` checks the receipt and stored digest when reading. Existing historic normalization records remain readable under the storage contract.

The private graph is excluded from discovery and published semantic snapshots. Administrative whole-store export and restore include its records; a semantic snapshot alone does not recover them. Restrict store files, archives and source assignments to authorized administrators.

### Registry effect references

D26 attaches exact affected graph and revision references to committed publication
and withdrawal decisions in the private registration inbox graph. The lookup also
binds a technical publication to its exact assigned source. A graph may have
several historical effects, including introduction and withdrawal. Membership
changes, including the references, commit in the same writer transaction and the
final authorization failure rolls them back together. The original decision
identifier, time, digest and evidence are retained. Replays, reference-only
changes and publications with no active graph delta add no effect.

The managed HTTPS server fills missing references in bounded serial batches
outside request dispatch. Each batch commits its references and private TDB2
bookmark atomically. An unfinished sweep resumes on restart. A physical generation
change or portable restore restarts a partial sweep and reuses previously verified
references. Whole-store recovery preserves the original journal and the completed
references. A missing or inconsistent authoritative effect leaves Providers
unavailable until the evidence is resolved. Operators can use the existing
registration workflow while compatibility verification is pending.

For rollback, restore the pre-D26 cold backup with its matching binaries,
configuration and lock. An older writer cannot maintain D26 references. Running
old binaries against an upgraded writable store requires restoring a matching
backup before relying on Providers readiness.

## D34.1.J.A recovery

The existing private AI record stores the [usage policy](administrative-ai-providers-api.md#ai-usage-policy-for-d341j2)
with provider state. Older records without usage load disabled. No new graph,
migration command or provider setup is required. The single TDB2 writer
orders changes with audit. A qualification commit checks the live usage
revision, activation generation and grant in that writer. A worker holds
no writer transaction while awaiting the remote answer.

The registration journal is authoritative. Reopen with assistance off if
authority is uncertain. Inspect private Triage and the administrative audit.
An inactive QUEUED revision displays AWAITING_REPLAY. An authenticated
exact intake replay can resume undispatched work under current checks.
DISPATCHED without a worker displays DELIVERY_UNKNOWN. The provider may
already have processed it. Reconciliation of abandoned reservations records
UNKNOWN on the next provider operation. Never edit the journal or resubmit
unknown work automatically. Investigate infrastructure failures before
authorizing a new assessment. A committed proposal remains private until
an independent decision. Confirmation and publication history remain in the
existing journal.

## D34.1.J.B delivery and recovery

1. Inspect the private registration revision, its current dependency head
   and AI audit together. Preserve history. Disable Usage first if custody,
   authorization or the active destination is in doubt.
2. QUEUED is durable before worker submission. Queue refusal, shutdown or
   expiry before execution can leave this revision without a worker.
   AWAITING_REPLAY indicates that an authenticated exact replay can attempt
   admission again. AUTHORIZATION_REQUIRED indicates a missing or mismatched
   worker pin. Check the active grant and reusable sharing scope. A new consent
   revision cannot silently assume the old claim. Reassess under a new
   authorized revision if the old inputs cannot be restored.
   METADATA_RESTRICTED retains private evidence before dispatch. Review source
   text and catalog eligibility or resolve locally. No single-request override exists.
3. DISPATCHED precedes external I/O. Timeout, interruption, truncated output,
   loss of a response or a process halt can leave delivery uncertain.
   A detached DISPATCHED revision and an explicit DELIVERY_UNKNOWN both
   require reconciliation. A local denial after the durable transition can
   also lead to this conservative result. Compare the reservation identifier,
   time and destination against authorized provider-side evidence if available.
   Never assume that the provider did no work or incurred no cost. Reopening
   the store cannot prove exactly-once delivery.
4. Do not retry an uncertain request automatically. An administrator should
   investigate the cause and authorize any genuinely new assessment separately.
   Ordinary intake replay cannot reset the uncertainty marker. Only local
   contention before reservation has a bounded retry option. A pre-dispatch
   INFRASTRUCTURE_FAILURE calls for investigation, not a resend loop.
5. After recovery verify the current qualification, exact confirmation and
   publication identity independently. Never promote old private evidence by
   editing TDB2. Use normal review after a material change. Revocation can
   stop further transmission and settlement but cannot recall bytes sent.

## Offering links in the private inbox

AR.10.4 records the issuer-scoped provider ID during authenticated admission. The first identifiable assessment fixes the sorted offering membership on the receipt. English-3 evidence and immutable member rows are staged with the qualification in one TDB2 writer before the final authorization callback. Refusal rolls back every staged row. Subsequent assessments or supplements can change revisions and advance the view pointer without replacing prior rows. An exact replay preserves its generation. Direct ordinal lookup reads at most 25 member rows without decoding the qualification record.

Private matching entries use versioned dependency keys and content checks. Missing entries trigger normal matching. Oversized evidence need not be cached. The additional memoized payload is limited to 1,048,576 characters per write. A checksum mismatch cannot grant reuse. These rows have no enterprise graph membership and confer no approval. Preserve the whole store when backing up. There is no automatic reset or bulk historical backfill.

### Per-offering qualification

AR.10.5 writes private child proofs, checksums and projected results in the same journal transaction as the qualification. Each proof includes the revision and assessment identifiers, the result, any diagnostic code and the selected canonical targets with their editions. A proof exceeding 131,072 characters is replaced by a local EVIDENCE_LIMIT exception. A compact multi-offering summary binds the counts to the ordered proof set. Replaying the same content keeps the original generation. The parent cannot grant approval to those children. Existing admission limits, graph boundaries and publication checks still apply.

## Ontology staging

The private TDB2 ontology-staging graph holds append-only installation receipts under the existing writer. Each event binds the administrator, UTC time, reviewed inventory and preview. The [administrative contract](administrative-ontologies-api.md) describes the bounds and how to reconcile an interrupted response. Staging leaves the verified composition and discovery data unchanged.

Before the first installation, retain a consistent backup of the store, matching installation configuration and distributions. Earlier servers reject the new private graph once a receipt exists. A binary downgrade alone cannot reopen that store. Restore the complete pre-installation backup if reverting, accounting for any later writes that would be lost. Never delete the graph by hand.

D34.4 adds the private ontology-sources graph. One Base64 literal per customer installation retains the original bytes keyed by receipt ID. The same TDB2 write transaction commits the file and its decision. Reopen checks the source count and recalculates each digest before accepting the store. A missing, changed or orphaned source blocks reopen. Pre-existing packaged receipts have no import decision or source. Include customer data in access controls and backup protection. Base64 provides no confidentiality. Retain a consistent backup before the first customer import because D34.3 cannot open the new graph.

## Ontology lifecycle

D34.6 stores an append-only [decision journal](../libraries/karabakom-persistence/src/main/java/org/karabakom/persistence/OntologyLifecycle.java) in the private ontology-lifecycle graph. The original verified setup lock and staged files remain authoritative inputs. The [runtime composition](../libraries/karabakom-setup/src/main/java/org/karabakom/setup/ManagedComposition.java) reconstructs the approved packaged roots and customer graphs from those inputs. Customer documents have immutable graph identifiers, version IRIs, declared terms and source digests. The effective registration context is checked against the store composition after checking the base lock.

The exclusive owner reconstructs the last effective state first. For an accepted change, a new effective head, composition and completion event commit together. Historical head metadata keeps the prior composition. A view requiring a different historical engine fails with HISTORICAL_COMPOSITION_OFFLINE. Retained metadata is not a reconstruction of that engine. The [administrative API](administrative-ontologies-api.md#d346-lifecycle-and-dependencies) describes blocked usage and restart requirements.

Take a consistent backup of configuration, distributions and the entire stopped store before the first lifecycle decision, including cancellation or retirement. Older binaries cannot interpret the journal. Restore matching artifacts and data as a set. A backup with a pending decision will attempt that decision on opening. Never edit graph contents or swap only the lock file.
