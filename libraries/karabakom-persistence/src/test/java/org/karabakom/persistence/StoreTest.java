// SPDX-License-Identifier: Apache-2.0
package org.karabakom.persistence;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import org.apache.jena.rdf.model.*;
import org.apache.jena.vocabulary.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.karabakom.setup.Installation;
import static org.junit.jupiter.api.Assertions.*;

/** Exercises one real embedded installation per test. The tests compare the
 * committed lineage after failures and reopen, independently of any in-memory
 * engine results retained by a caller. No optional sector artifacts participate. */
class StoreTest {
    @TempDir Path directory;
    private static final String CONFIG = "karabakom:\n  setup: {version: 1}\n";
    private static final String STORAGE = "  persistence: {version: 1, type: tdb2, directory: db}\n";
    private static final String GRAPH = "urn:karabakom:enterprise:assertions:test";
    private Installation install() throws Exception {
        Files.writeString(directory.resolve("karabakom.yaml"), CONFIG + STORAGE);
        var installation = new Installation(directory);
        installation.apply();
        return installation;
    }

    private Model packet() {
        var m = ModelFactory.createDefaultModel();
        m.createResource("urn:test:asset").addProperty(RDFS.label, m.createResource().addProperty(RDFS.label, "label"));
        return m;
    }

    @Test void authorityPublicationAndInvalidationRollBackWithTheSemanticHead() throws Exception {
        var installation=install();
        RegistryJournal.AuthorityState invalidated;
        try (var store=Tdb2KnowledgeStore.create(installation)) {
            var journal=(RegistryJournal)store;
            var head=store.current();
            var decision=new RegistryJournal.Attestation(UUID.randomUUID(),UUID.randomUUID(),"urn:test:authority","digest",
                    head.metadata().composition(),head.id(),"policy","issuer","client","subject","2026-12-01T00:00:00Z",
                    Set.of("urn:test:authority"));
            var pending=journal.issueAuthority(decision,"issue","body",() -> {});
            assertNull(pending.publication());
            var checks=new java.util.concurrent.atomic.AtomicInteger();
            assertThrows(SecurityException.class,() -> journal.transitionAuthority(head.id(),decision.id(),false,"publisher","pub","body",() -> {
                if (checks.incrementAndGet()==2) throw new SecurityException();
            }));
            assertEquals(head,store.current());
            assertEquals(List.of(pending),journal.authorityHistory(head.id(),decision.assertion()));
            var published=journal.transitionAuthority(head.id(),decision.id(),false,"publisher","pub","body",() -> {});
            assertEquals(published,journal.transitionAuthority(head.id(),decision.id(),false,"publisher","pub","body",() -> {}));
            assertThrows(ConcurrentModificationException.class,() -> journal.transitionAuthority(head.id(),decision.id(),true,"officer","inv","body",() -> {}));
            invalidated=journal.transitionAuthority(published.publication(),decision.id(),true,"officer","inv","body",() -> {});
        }
        try (var reopened=Tdb2KnowledgeStore.open(installation)) {
            assertEquals(invalidated.invalidation(),reopened.current().id());
            assertEquals(List.of(invalidated),((RegistryJournal)reopened).authorityHistory(invalidated.invalidation(),"urn:test:authority"));
        }
    }

    @Test void registryRollbackPreservesApprovalAndHead() throws Exception {
        var installation = install();
        UUID id;
        UUID base;
        var definition = ModelFactory.createDefaultModel();
        definition.createResource("urn:test:item").addProperty(RDFS.label,"synthetic");
        try (var store = Tdb2KnowledgeStore.create(installation)) {
            var snapshot = store.current();
            base = snapshot.id();
            var inbox = (RegistrationInbox)store;
            var journal = (RegistryJournal)store;
            var packet = new RegistrationInbox.Packet("issuer","client","subject","provider","1",
                    snapshot.metadata().composition(),"key","fingerprint","digest","",UUID.randomUUID(),base);
            id = inbox.admit(packet,definition,() -> {}).pending().id();
            journal.validate(id,base,"plan","reviewer","policy","fixture",definition,Map.of(GRAPH,definition),() -> {});
            var approval = journal.approve(id,base,"plan","reviewer","policy",() -> {});
            assertThrows(IllegalStateException.class, () -> journal.publishApproved(id,base,"plan","publisher","policy",
                    Map.of(GRAPH+"-changed",definition),() -> {}));
            assertThrows(SecurityException.class, () -> journal.publishApproved(id,base,"plan","publisher","policy",
                    Map.of(GRAPH,definition),() -> { throw new SecurityException("expired after staging"); }));
            assertEquals(approval,journal.latest(id).orElseThrow());
            assertEquals(2,journal.inspect(id).recent().size());
            assertEquals(base,store.current().id());
        } finally { definition.close(); }
        try (var store = Tdb2KnowledgeStore.open(installation)) {
            assertEquals(base,store.current().id());
            assertEquals("APPROVED",((RegistryJournal)store).latest(id).orElseThrow().state());
        }
    }

    @Test void immutableDefinitionsAndRollbackSurviveReopen() throws Exception {
        var installation = install();
        EnterpriseKnowledgeStore.Snapshot accepted;
        try (var store = Tdb2KnowledgeStore.create(installation)) {
            var empty = store.current();
            accepted = store.commit(empty.id(), Map.of(GRAPH, packet()), Set.of(GRAPH), Set.of()).snapshot();
            var model = packet();
            accepted = store.commit(accepted.id(), Map.of(GRAPH, model), Set.of(GRAPH), Set.of()).snapshot();
            model.createResource("urn:test:asset").addProperty(RDFS.label, "changed");
            var base = accepted.id();
            assertThrows(IllegalArgumentException.class, () -> store.commit(base, Map.of(GRAPH, model), Set.of(GRAPH), Set.of()));
            assertThrows(IllegalArgumentException.class, () -> store.commit(base, Map.of(GRAPH+"2", model), Set.of(GRAPH+"2"), Set.of()));
            var invalid = ModelFactory.createDefaultModel();
            invalid.createResource("urn:test:broken").addProperty(RDF.type, invalid.createResource(
                    "https://karabakom.org/karabakom/ontology/core/ResourceVersion"));
            assertThrows(IllegalArgumentException.class, () -> store.commit(base, Map.of(GRAPH+"2", invalid), Set.of(GRAPH+"2"), Set.of()));
            assertThrows(IllegalArgumentException.class, () -> store.commit(base, Map.of(), Set.of(GRAPH+"2"), Set.of()));
            assertThrows(IllegalArgumentException.class, () -> store.snapshot(UUID.randomUUID()));
            assertThrows(IOException.class, () -> Tdb2KnowledgeStore.open(installation));
        }
        try (var reopened = Tdb2KnowledgeStore.open(installation)) {
            assertEquals(accepted, reopened.current());
            assertEquals(3, reopened.snapshots().size());
        }
    }

    @Test void conflictingSubjectOriginsCannotEnterPublishedMembership() throws Exception {
        var installation=install();
        var first=ModelFactory.createDefaultModel();
        var second=ModelFactory.createDefaultModel();
        String id="urn:test:split";
        first.createResource(id).addProperty(RDFS.label,"first description");
        second.createResource(id).addProperty(RDFS.label,"second description");
        var graphs=Map.of(GRAPH,first,GRAPH+"2",second);
        try (var store=Tdb2KnowledgeStore.create(installation)) {
            var head=store.current().id();
            var failure=assertThrows(IllegalArgumentException.class,() -> store.commit(head,graphs,graphs.keySet(),Set.of()));
            assertTrue(failure.getMessage().contains("Subject already defined in another packet"));
            assertEquals(head,store.current().id());
        } finally { first.close(); second.close(); }
    }

    @Test void discoveryReadsOnlyGrantedCurrentFactsAndPreservesTheStore() throws Exception {
        var installation = install();
        var graph = org.apache.jena.rdf.model.ModelFactory.createDefaultModel();
        try (var store = (Tdb2KnowledgeStore) Tdb2KnowledgeStore.create(installation)) {
            var subject = graph.createResource("urn:test:visible");
            subject.addProperty(RDFS.label,"published");
            graph.createResource("urn:test:hidden").addProperty(RDFS.label,"private");
            var snapshot = store.commit(store.current().id(),Map.of(GRAPH,graph),Set.of(GRAPH),Set.of()).snapshot();
            try (var observed = store.describe(Set.of(subject.getURI()),8,System.nanoTime()+1_000_000_000L)) {
                assertEquals(snapshot.id(),observed.snapshot());
                assertEquals(1,observed.model().size());
                assertTrue(observed.model().contains(subject,RDFS.label,"published"));
                var successor = store.commit(snapshot.id(),Map.of(),Set.of(),Set.of(GRAPH)).snapshot();
                try (var current = store.describe(Set.of(subject.getURI()),8,System.nanoTime()+1_000_000_000L)) {
                    assertTrue(current.model().isEmpty());
                    assertEquals(successor.id(),current.snapshot());
                }
                assertEquals(1,observed.model().size());
            }
            var before = store.current();
            String asset = "https://karabakom.org/karabakom/ontology/asset/";
            var result = store.compareOutputClasses(asset+"Application",asset+"DigitalAsset",System.nanoTime()+3_000_000_000L);
            assertEquals(org.karabakom.engine.explorer.SemanticMatchResult.Assessment.ESTABLISHED,result.forward());
            assertEquals(before,store.current());
        } finally { graph.close(); }
    }

    @Test void preparedComparisonUsesOneContextAndPreservesOrderedEvidence() throws Exception {
        var installation = install();
        String offered = "https://karabakom.org/karabakom/ontology/asset/Application";
        String required = "https://karabakom.org/karabakom/ontology/asset/DigitalAsset";
        try (var store = (Tdb2KnowledgeStore) Tdb2KnowledgeStore.create(installation)) {
            var control = store.compareOutputClasses(offered, required, System.nanoTime() + TimeUnit.SECONDS.toNanos(5));
            store.prepareDiscoveryReasoning();
            var first = store.compareOutputClasses(offered, required, System.nanoTime() + TimeUnit.SECONDS.toNanos(2));
            assertEquals(control.forward(), first.forward());
            assertEquals(control.relationships(), first.relationships());
            assertEquals(control.evidence(), first.evidence());
            store.prepareDiscoveryReasoning();
            var second = store.compareOutputClasses(required, offered, System.nanoTime() + TimeUnit.SECONDS.toNanos(2));
            assertSame(first.context().orElseThrow(), second.context().orElseThrow());
            assertEquals("DISCOVERY_TIMEOUT", assertThrows(IllegalStateException.class,
                    () -> store.compareOutputClasses(offered, required, System.nanoTime())).getMessage());
            Thread.currentThread().interrupt();
            try {
                assertEquals("DISCOVERY_UNAVAILABLE", assertThrows(IllegalStateException.class,
                        () -> store.compareOutputClasses(offered, required, System.nanoTime() + TimeUnit.SECONDS.toNanos(2))).getMessage());
                assertTrue(Thread.currentThread().isInterrupted());
            } finally { Thread.interrupted(); }
            assertTrue(store.compareOutputClasses(offered, offered, System.nanoTime() + TimeUnit.SECONDS.toNanos(2)).context().isEmpty());
        }
    }

    @Test void identityComparisonChecksClassKindWithoutPreparingInference() throws Exception {
        var installation = install();
        String asset = "https://karabakom.org/karabakom/ontology/asset/Application";
        try (var store = (Tdb2KnowledgeStore) Tdb2KnowledgeStore.create(installation)) {
            var match = store.compareOutputClasses(asset, asset, System.nanoTime() + 3_000_000_000L);
            assertEquals(org.karabakom.engine.explorer.SemanticMatchResult.Availability.EXPECTED_KIND,
                    match.offeredAvailability());
            assertEquals(org.karabakom.engine.explorer.SemanticMatchResult.Assessment.ESTABLISHED, match.forward());
            assertTrue(match.context().isEmpty());
            assertTrue(match.checks().isEmpty());
            String absent = "urn:test:absent";
            var unknown = store.compareOutputClasses(absent, absent, System.nanoTime() + 3_000_000_000L);
            assertEquals(org.karabakom.engine.explorer.SemanticMatchResult.Availability.ABSENT,
                    unknown.offeredAvailability());
        }
    }

    @Test void exceptionAfterHeadUpdateAbortsEveryWrite() throws Exception {
        var installation = install();
        try (var store = (Tdb2KnowledgeStore) Tdb2KnowledgeStore.create(installation)) {
            var empty = store.current();
            assertThrows(ArithmeticException.class, () -> store.commit(empty.id(), Map.of(GRAPH, packet()),
                    Set.of(GRAPH), Set.of(), () -> { throw new ArithmeticException("controlled failure"); }));
            assertEquals(List.of(empty), store.snapshots());
            assertThrows(IllegalArgumentException.class, () -> store.commit(empty.id(), Map.of(), Set.of(GRAPH), Set.of()));
        }
        try (var store = Tdb2KnowledgeStore.open(installation)) { assertEquals(1, store.snapshots().size()); }
    }

    @ParameterizedTest @ValueSource(strings={"urn:karabakom:storage:index","urn:karabakom:graph:ontology:karabakom-native",
            "urn:x-arq:UnionGraph","urn:karabakom:enterprise:assertions:../bad"})
    void rejectsReservedGraphs(String name) throws Exception {
        var installation = install();
        try (var store = Tdb2KnowledgeStore.create(installation)) {
            var empty = store.current();
            assertThrows(IllegalArgumentException.class, () -> store.commit(empty.id(), Map.of(name, packet()), Set.of(name), Set.of()));
            assertEquals(List.of(empty), store.snapshots());
        }
    }

    @Test void successorUsesExactHistoricalContractAndAllowsLaterAuthority() throws Exception {
        var installation = install();
        var original = ModelFactory.createDefaultModel();
        org.apache.jena.riot.RDFDataMgr.read(original, Path.of("../karabakom-engine/src/test/resources/integration/machine-temperature.ttl")
                .toUri().toString());
        String prefix = "urn:fixture:factory:";
        String second = GRAPH + "2", governance = "urn:karabakom:enterprise:governance:review";
        try (var store = Tdb2KnowledgeStore.create(installation)) {
            var first = store.commit(store.current().id(), Map.of(GRAPH, original), Set.of(GRAPH), Set.of()).snapshot();
            var successor = ModelFactory.createDefaultModel();
            var updated = successor.createResource(prefix+"secondContract");
            var prior = original.getResource(prefix+"sampleContract1");
            // Copy revision properties and give the successor individually owned parameters.
            prior.listProperties().forEachRemaining(statement -> {
                var property = statement.getPredicate();
                switch (property.getLocalName()) {
                    case "versionIdentifier" -> updated.addProperty(property, "2");
                    case "hasParameter" -> {
                        var oldSlot = statement.getResource();
                        var newSlot = successor.createResource(oldSlot.getURI()+"V2");
                        oldSlot.listProperties().forEachRemaining(p -> {
                            if (p.getPredicate().getLocalName().equals("qualifiesParameter"))
                                newSlot.addProperty(p.getPredicate(), successor.createResource(p.getResource().getURI()+"V2"));
                            else if (p.getPredicate().equals(RDFS.label)) newSlot.addProperty(RDFS.label, p.getString()+" (revised)");
                            else newSlot.addProperty(p.getPredicate(), p.getObject());
                        });
                        updated.addProperty(property, newSlot);
                    }
                    default -> updated.addProperty(property, statement.getObject());
                }
            });
            updated.addProperty(successor.createProperty("https://karabakom.org/karabakom/ontology/core/supersedesVersion"),prior);
            var declaration = ModelFactory.createDefaultModel();
            var review = declaration.createResource(prefix+"laterAuthority");
            original.getResource(prefix+"maintenanceAuthority").listProperties().forEachRemaining(
                    st -> review.addProperty(st.getPredicate(), st.getObject()));
            var next = store.commit(first.id(), Map.of(second,successor, governance,declaration),
                    Set.of(second,governance), Set.of(GRAPH)).snapshot();
            String query = "ASK { <urn:fixture:factory:panelOffer1> ?p ?o }";
            try (var historic = store.view(first.id(), false); var current = store.view(next.id(), false);
                    var resolved = store.view(next.id(), true)) {
                assertTrue(ask(historic, query));
                assertFalse(ask(current, query));
                assertTrue(ask(resolved, query));
            }
        }
    }

    private boolean ask(org.karabakom.engine.SemanticEngine engine, String query) {
        return ((org.karabakom.engine.query.AskQueryResult)engine.sparql().execute(query,
                org.karabakom.engine.query.QueryScope.semanticUnion(),org.karabakom.engine.query.QueryOptions.defaults())).answer();
    }

    @ParameterizedTest @ValueSource(strings={"format","current"})
    void invalidMetadataFailsClosedAndReleasesOwnership(String field) throws Exception {
        var installation = install();
        try (var store = Tdb2KnowledgeStore.create(installation)) { assertEquals(1, store.snapshots().size()); }
        var database = org.apache.jena.tdb2.TDB2Factory.connectDataset(directory.resolve("db/database").toString());
        try {
            org.apache.jena.system.Txn.executeWrite(database, () -> {
                var model = database.getNamedModel("urn:karabakom:storage:index");
                var resource = model.getResource("urn:karabakom:storage:store");
                var property = model.getProperty("urn:karabakom:storage:"+field);
                resource.removeAll(property);
                if (field.equals("format")) resource.addProperty(property, "99");
            });
        } finally {
            var graph = database.asDatasetGraph();
            database.close();
            org.apache.jena.tdb2.sys.TDBInternal.expel(graph);
        }
        for (int attempt=0; attempt<2; attempt++)
            assertThrows(IllegalStateException.class, () -> Tdb2KnowledgeStore.open(installation));
        assertThrows(IOException.class, () -> Tdb2KnowledgeStore.create(installation));
    }

    @Test void readersSeePreviousHeadWhileWriterHasStagedSuccessor() throws Exception {
        var installation = install();
        try (var store = (Tdb2KnowledgeStore) Tdb2KnowledgeStore.create(installation);
                var threads = Executors.newFixedThreadPool(3)) {
            var base = store.current();
            var staged = new CountDownLatch(1);
            var inspected = new CountDownLatch(1);
            var writer = threads.submit(() -> store.commit(base.id(), Map.of(GRAPH, packet()), Set.of(GRAPH), Set.of(), () -> {
                staged.countDown();
                try { assertTrue(inspected.await(30, TimeUnit.SECONDS)); }
                catch (InterruptedException interrupted) { throw new AssertionError(interrupted); }
            }));
            try {
                assertTrue(staged.await(30, TimeUnit.SECONDS));
                var readers = List.of(threads.submit(store::snapshots), threads.submit(store::snapshots));
                for (var reader : readers) assertEquals(List.of(base), reader.get(30, TimeUnit.SECONDS));
            } finally { inspected.countDown(); }
            assertEquals(writer.get().snapshot(), store.current());
        }
    }

    @Test void racingWritersAndReaders() throws Exception {
        var installation = install();
        try (var store = Tdb2KnowledgeStore.create(installation); var pool = Executors.newFixedThreadPool(4)) {
            var base = store.current();
            var start = new CyclicBarrier(4);
            Callable<Boolean> writer = () -> {
                start.await();
                try { store.commit(base.id(), Map.of(GRAPH, packet()), Set.of(GRAPH), Set.of()); return true; }
                catch (IllegalStateException stale) { assertTrue(stale.getMessage().contains("stale")); return false; }
            };
            Callable<Boolean> reader = () -> {
                start.await();
                for (int i = 0; i < 10; i++) {
                    var history = store.snapshots();
                    assertEquals(base, history.getLast());
                    assertEquals(history.size() == 1 ? Set.of() : Set.of(GRAPH), history.getFirst().active());
                }
                return true;
            };
            var results = pool.invokeAll(List.of(writer, writer, reader, reader));
            assertNotEquals(results.get(0).get(), results.get(1).get());
            assertTrue(results.get(2).get() && results.get(3).get());
            assertEquals(2, store.snapshots().size());
        }
    }

    @Test void locationDoesNotAffectAcceptedOntologyOrPriorDatabase() throws Exception {
        var installation = install();
        var lock = installation.show();
        assertFalse(Files.exists(directory.resolve("db")));
        assertThrows(IOException.class, () -> Tdb2KnowledgeStore.open(installation));
        var store = Tdb2KnowledgeStore.create(installation);
        var prior = store.current();
        store.close();
        assertThrows(IllegalStateException.class, store::current);
        Files.writeString(directory.resolve("karabakom.yaml"), CONFIG + STORAGE.replace("directory: db", "directory: newdb"));
        assertEquals(lock, installation.plan());
        try (var fresh = Tdb2KnowledgeStore.create(installation)) {
            assertNotEquals(prior.metadata().store(), fresh.current().metadata().store());
            assertEquals(prior.metadata().composition(), fresh.current().metadata().composition());
        }
        Files.writeString(directory.resolve("karabakom.yaml"), CONFIG + STORAGE);
        try (var original = Tdb2KnowledgeStore.open(installation)) { assertEquals(prior, original.current()); }
        assertEquals(lock, installation.show());
    }

    @ParameterizedTest @ValueSource(strings={"type: other", "version: 2", "unexpected: true", "directory: !!map {}", "type: tdb2, type: tdb2"})
    void rejectsMalformedStorageConfiguration(String field) throws Exception {
        var config = STORAGE.replace(field.startsWith("version") ? "version: 1" : field.startsWith("directory") ?
                "directory: db" : "type: tdb2", field);
        Files.writeString(directory.resolve("karabakom.yaml"), CONFIG + config);
        assertThrows(IllegalArgumentException.class, new Installation(directory)::plan);
    }

    @Test void missingLocalOrExternalTermAbortsCommit() throws Exception {
        var installation = install();
        String core = "https://karabakom.org/karabakom/ontology/core/";
        try (var store = Tdb2KnowledgeStore.create(installation)) {
            var empty = store.current();
            for (boolean external : List.of(false,true)) {
                var m = ModelFactory.createDefaultModel();
                var ref = m.createResource("urn:test:citation").addProperty(RDF.type, m.getResource(core+"SemanticReference"));
                ref.addProperty(m.createProperty(core+"referencedTermKind"),m.getResource(core+"NAMED_INDIVIDUAL"));
                ref.addLiteral(m.createProperty(core+"referencedTermIRI"),m.createTypedLiteral("urn:test:missing",
                        org.apache.jena.datatypes.xsd.XSDDatatype.XSDanyURI));
                if (external) ref.addLiteral(m.createProperty(core+"referencedOntologyIRI"),m.createTypedLiteral(
                        "urn:test:missingOntology", org.apache.jena.datatypes.xsd.XSDDatatype.XSDanyURI));
                assertThrows(IllegalArgumentException.class, () -> store.commit(empty.id(), Map.of(GRAPH,m), Set.of(GRAPH), Set.of()));
                assertEquals(List.of(empty), store.snapshots());
            }
        }
    }

    @Test void directoryPathOccupiedByFileFailsWithoutReplacement() throws Exception {
        var installation = install();
        var obstruction = Files.writeString(directory.resolve("db"), "existing file");
        assertThrows(IOException.class, () -> Tdb2KnowledgeStore.create(installation));
        assertEquals("existing file", Files.readString(obstruction));
    }

    @Test void rejectsUnownedDirectoriesAndMissingConfiguration() throws Exception {
        var installation = install();
        var dir = Files.createDirectory(directory.resolve("db"));
        var foreign = org.apache.jena.tdb2.TDB2Factory.connectDataset(dir.toString());
        try {
            org.apache.jena.system.Txn.executeWrite(foreign, () -> foreign.getDefaultModel().add(packet()));
        } finally {
            var graph = foreign.asDatasetGraph();
            foreign.close();
            org.apache.jena.tdb2.sys.TDBInternal.expel(graph);
        }
        Files.writeString(dir.resolve("other-data"), "keep");
        assertThrows(IOException.class, () -> Tdb2KnowledgeStore.create(installation));
        assertThrows(IOException.class, () -> Tdb2KnowledgeStore.open(installation));
        assertEquals("keep", Files.readString(dir.resolve("other-data")));
        Files.writeString(directory.resolve("karabakom.yaml"), CONFIG);
        assertThrows(IOException.class, () -> Tdb2KnowledgeStore.create(installation));
    }
}
