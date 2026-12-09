// SPDX-License-Identifier: Apache-2.0
package org.karabakom.integration;
import org.karabakom.persistence.MatchingVocabularyAccess;

import org.karabakom.engine.matching.InstalledConceptIndex;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.lang.reflect.Proxy;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.apache.jena.graph.Triple;
import org.apache.jena.rdf.model.ModelFactory;
import org.apache.jena.vocabulary.OWL;
import org.apache.jena.vocabulary.RDF;
import org.apache.jena.vocabulary.RDFS;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.karabakom.persistence.Tdb2KnowledgeStore;
import org.karabakom.persistence.ImportStorage;
import org.karabakom.setup.Installation;
import org.karabakom.engine.graph.FeasibilityOntologyView;
import org.karabakom.engine.explorer.ExplorerOptions;
import org.karabakom.engine.query.QueryScope;
import org.karabakom.engine.reasoning.ReasoningOptions;
import org.karabakom.engine.reasoning.EntailmentResult;
import static org.junit.jupiter.api.Assertions.*;

/** Experimental store and English-3 boundary proof; it adds no supported catalog behavior. */
class EnterpriseVocabularyFeasibilityTest {
    @TempDir Path directory;
    private static final String GRAPH = "urn:karabakom:enterprise:assertions:vocabulary-proof";
    private static final String TERM = "urn:fixture:enterprise:EnterpriseApplication";
    private static final String CAPABILITY = "urn:fixture:enterprise:RetrievePrincipal";
    private static final String NOVEL = "urn:fixture:enterprise:LocalBusinessEvent";
    private static final String STANDARD = "https://karabakom.org/karabakom/ontology/asset/Application";

    private static InstalledConceptIndex projected(Tdb2KnowledgeStore store, UUID pinned,
            org.apache.jena.rdf.model.Model packet) {
        ImportStorage adapter = (ImportStorage) Proxy.newProxyInstance(ImportStorage.class.getClassLoader(),
                new Class<?>[]{ImportStorage.class}, (proxy, method, args) -> {
                    if (!method.getName().equals("visitMatchingVocabulary")) throw new UnsupportedOperationException();
                    if (!store.current().id().equals(pinned)) throw new IllegalStateException("STALE_VOCABULARY_HEAD");
                    @SuppressWarnings("unchecked")
                    var visitor = (ImportStorage.VocabularyVisitor) args[0];
                    String composition = ((ImportStorage) store).visitOntology((edition,graph) ->
                            visitor.accept(edition,graph,null));
                    if (store.current().active().contains(GRAPH))
                        FeasibilityOntologyView.visit(GRAPH, packet, (edition,graph) ->
                                visitor.accept(edition,graph,pinned));
                    return new ImportStorage.MatchingVocabulary(composition,pinned);
                });
        return new InstalledConceptIndex(new MatchingVocabularyAccess(adapter, ignored -> true), System.nanoTime() + Duration.ofSeconds(30).toNanos());
    }

    @Test void pinnedActivePacketProjectsIntoMatcherAndExistingSemanticServices() throws Exception {
        Files.writeString(directory.resolve("karabakom.yaml"), """
                karabakom:
                  setup: {version: 1}
                  persistence: {version: 1, type: tdb2, directory: db}
                """);
        var installation = new Installation(directory);
        installation.apply();
        var packet = ModelFactory.createDefaultModel();
        try {
            packet.createResource(TERM).addProperty(RDF.type, OWL.Class)
                    .addProperty(RDFS.label, packet.createLiteral("Enterprise Application", "en"))
                    .addProperty(RDFS.subClassOf, packet.createResource(STANDARD));
            String instance = "urn:fixture:enterprise:application-instance";
            packet.createResource(instance).addProperty(RDF.type, packet.getResource(TERM));
            String core = "https://karabakom.org/karabakom/ontology/core/";
            packet.createResource("urn:fixture:enterprise:reference").addProperty(RDF.type,
                    packet.getResource(core + "SemanticReference"))
                    .addProperty(packet.createProperty(core + "referencedTermKind"), packet.getResource(core + "CLASS"))
                    .addLiteral(packet.createProperty(core + "referencedTermIRI"), packet.createTypedLiteral(TERM,
                            org.apache.jena.datatypes.xsd.XSDDatatype.XSDanyURI));
            var privatePacket = ModelFactory.createDefaultModel();
            try {
                privatePacket.createResource("urn:fixture:enterprise:PrivateClass").addProperty(RDF.type, OWL.Class)
                        .addProperty(RDFS.label, privatePacket.createLiteral("Private Class", "en"));
                try (var store = (Tdb2KnowledgeStore) Tdb2KnowledgeStore.create(installation)) {
                    var base = store.current();
                    var active = store.commit(base.id(), Map.of(GRAPH, packet), Set.of(GRAPH), Set.of()).snapshot();
                    try (var description = store.describe(Set.of(TERM, instance,
                            "urn:fixture:enterprise:reference"), 32,
                            System.nanoTime() + Duration.ofSeconds(2).toNanos())) {
                        var index = projected(store, active.id(), description.model());
                        assertTrue(index.lookup("enterprise application").stream().anyMatch(t ->
                                t.concept().equals(TERM) && t.edition().equals(GRAPH)
                                        && t.types().contains("OWL_CLASS")));
                        var schemas = new com.google.gson.JsonObject();
                        String key = "root#/components/schemas/EnterpriseApplication";
                        schemas.add(key, com.google.gson.JsonParser.parseString("""
                                {"type":"object","description":"Enterprise application for an internal business service."}
                                """));
                        var contract = new com.google.gson.JsonObject();
                        contract.add("schemas", schemas);
                        var decision = MatchingSelectorAdapter.decide(index, contract,
                                new SemanticMappingManifest.Selector(SemanticMappingManifest.Target.SCHEMA,
                                        java.util.List.of("schemas", key)),
                                System.nanoTime() + Duration.ofSeconds(5).toNanos(), new long[1]);
                        assertTrue(decision.proposals().stream().anyMatch(p -> p.concept().equals(TERM)));
                        assertTrue(index.lookup("private class").isEmpty());
                        assertTrue(index.lookup("application").stream().anyMatch(t -> t.concept().equals(STANDARD)));
                    }
                    try (var view = store.view(active.id(), false);
                         var session = view.openSession(QueryScope.semanticUnion(), ReasoningOptions.defaults())) {
                        var claim = Triple.create(packet.getResource(instance).asNode(), RDF.type.asNode(),
                                packet.getResource(STANDARD).asNode());
                        assertEquals(EntailmentResult.Status.ENTAILED, session.entails(claim).status());
                        assertTrue(view.concepts().findConcept(TERM, ExplorerOptions.defaults()
                                .withScope(QueryScope.semanticUnion())).isPresent());
                        assertTrue(view.concepts().findConcept("urn:fixture:enterprise:PrivateClass",
                                ExplorerOptions.defaults().withScope(QueryScope.semanticUnion())).isEmpty());
                    }
                    var history = store.commit(active.id(), Map.of(), Set.of(), Set.of(GRAPH)).snapshot();
                    assertTrue(projected(store, history.id(), packet).lookup("enterprise application").isEmpty());
                    assertThrows(IllegalStateException.class, () -> projected(store, active.id(), packet));
                    try (var current = store.view(history.id(), false)) {
                        assertTrue(current.concepts().findConcept(TERM, ExplorerOptions.defaults()
                                .withScope(QueryScope.semanticUnion())).isEmpty());
                    }
                }
            } finally { privatePacket.close(); }
        } finally { packet.close(); }
    }

    @Test void activePacketPersistsButExistingOntologyIndexExcludesIt() throws Exception {
        Files.writeString(directory.resolve("karabakom.yaml"), """
                karabakom:
                  setup: {version: 1}
                  persistence: {version: 1, type: tdb2, directory: db}
                """);
        var installation = new Installation(directory);
        installation.apply();
        var packet = ModelFactory.createDefaultModel();
        try {
            packet.createResource(TERM).addProperty(RDF.type, OWL.Class)
                    .addProperty(RDFS.label, packet.createLiteral("Enterprise Application", "en"))
                    .addProperty(RDFS.subClassOf, packet.createResource(STANDARD));
            packet.createResource(NOVEL).addProperty(RDF.type, OWL.Class)
                    .addProperty(RDFS.label, packet.createLiteral("Local Business Event", "en"));
            packet.createResource(CAPABILITY).addProperty(RDF.type, packet.createResource(
                    "https://karabakom.org/karabakom/ontology/capability/Capability"))
                    .addProperty(RDFS.label, "Retrieve Principal");
            java.util.UUID active;
            try (var store = Tdb2KnowledgeStore.create(installation)) {
                var base = store.current();
                assertTrue(new InstalledConceptIndex(new MatchingVocabularyAccess((ImportStorage) store, ignored -> true),
                        System.nanoTime() + Duration.ofSeconds(30).toNanos()).lookup("enterprise application").isEmpty());
                active = store.commit(base.id(), Map.of(GRAPH, packet), Set.of(GRAPH), Set.of()).snapshot().id();
                assertTrue(store.current().active().contains(GRAPH));
                assertEquals(active, store.current().id());
                try (var visible = ((Tdb2KnowledgeStore) store).describe(Set.of(CAPABILITY), 8,
                        System.nanoTime() + Duration.ofSeconds(2).toNanos())) {
                    assertTrue(visible.model().containsResource(packet.getResource(CAPABILITY)));
                }
                assertThrows(IllegalStateException.class,
                        () -> store.commit(base.id(), Map.of(), Set.of(GRAPH), Set.of()));
                assertTrue(new InstalledConceptIndex(new MatchingVocabularyAccess((ImportStorage) store, ignored -> true),
                        System.nanoTime() + Duration.ofSeconds(30).toNanos()).lookup("enterprise application").isEmpty());
                var historical = store.commit(active, Map.of(), Set.of(), Set.of(GRAPH)).snapshot();
                assertFalse(historical.active().contains(GRAPH));
                assertTrue(historical.references().contains(GRAPH));
            }
            try (var reopened = Tdb2KnowledgeStore.open(installation)) {
                assertEquals(active, reopened.current().parent().orElseThrow());
                assertFalse(reopened.current().active().contains(GRAPH));
                assertTrue(reopened.current().references().contains(GRAPH));
                assertTrue(new InstalledConceptIndex(new MatchingVocabularyAccess((ImportStorage) reopened, ignored -> true),
                        System.nanoTime() + Duration.ofSeconds(30).toNanos()).lookup("enterprise application").isEmpty());
            }
        } finally { packet.close(); }
    }
}
