// SPDX-License-Identifier: Apache-2.0
package org.karabakom.integration;
import org.karabakom.persistence.MatchingVocabularyAccess;

import org.karabakom.engine.matching.InstalledConceptIndex;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.HexFormat;
import java.util.Map;
import java.util.Set;
import java.security.MessageDigest;
import org.apache.jena.rdf.model.ModelFactory;
import org.apache.jena.vocabulary.OWL;
import org.apache.jena.vocabulary.RDF;
import org.apache.jena.vocabulary.RDFS;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.karabakom.persistence.ImportStorage;
import org.karabakom.persistence.Tdb2KnowledgeStore;
import org.karabakom.setup.Installation;
import static org.junit.jupiter.api.Assertions.*;

/** Active vocabulary is indexed at its exact packet and snapshot, with historical isolation. */
class EnterpriseMatchingIndexTest {
    @TempDir Path directory;
    private static final String TERM = "https://example.test/catalog/EnterpriseApplication";
    private static final String SKOS = "https://example.test/catalog/EnterpriseCategory";
    private static final String CAPABILITY = "https://example.test/catalog/RetrievePrincipal";

    private static String graph(String iri) throws Exception {
        return "urn:karabakom:enterprise:vocabulary:v-" + HexFormat.of().formatHex(
                MessageDigest.getInstance("SHA-256").digest(iri.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
    }

    private static InstalledConceptIndex index(ImportStorage store) {
        return new InstalledConceptIndex(new MatchingVocabularyAccess(store, ignored -> true), System.nanoTime() + Duration.ofSeconds(30).toNanos());
    }

    @Test void activeRevisionIsIndexedAndRetiredRevisionDisappears() throws Exception {
        Files.writeString(directory.resolve("karabakom.yaml"), """
                karabakom:
                  setup: {version: 1}
                  persistence: {version: 1, type: tdb2, directory: db}
                """);
        var installation = new Installation(directory);
        installation.apply();
        var packet = ModelFactory.createDefaultModel();
        var taxonomy = ModelFactory.createDefaultModel();
        var capability = ModelFactory.createDefaultModel();
        try (var store = Tdb2KnowledgeStore.create(installation)) {
            var subject = packet.createResource(TERM);
            subject.addProperty(RDF.type, OWL.Class)
                    .addProperty(RDFS.label, packet.createLiteral("Enterprise Application", "en"));
            String graph = graph(TERM);
            taxonomy.createResource(SKOS).addProperty(RDF.type,
                            taxonomy.createResource("http://www.w3.org/2004/02/skos/core#Concept"))
                    .addProperty(RDFS.label, taxonomy.createLiteral("Enterprise Category", "en"))
                    .addProperty(taxonomy.createProperty("http://www.w3.org/2004/02/skos/core#hiddenLabel"),
                            taxonomy.createLiteral("Business Category", "en"));
            capability.createResource(CAPABILITY).addProperty(RDF.type, capability.createResource(
                            "https://karabakom.org/karabakom/ontology/capability/Capability"))
                    .addProperty(RDFS.label, capability.createLiteral("Retrieve Principal", "en"));
            assertTrue(index((ImportStorage) store).lookup("enterprise application").isEmpty());
            var packets = Map.of(graph, packet, graph(SKOS), taxonomy, graph(CAPABILITY), capability);
            var active = store.commit(store.current().id(), packets, packets.keySet(), Set.of()).snapshot();
            var indexed = index((ImportStorage) store);
            var term = indexed.lookup("enterprise application").stream()
                    .filter(t -> t.concept().equals(TERM)).findFirst().orElseThrow();
            assertEquals(graph, term.edition());
            assertEquals(active.id(), term.vocabularySnapshot());
            assertEquals(active.id(), indexed.vocabularySnapshot);
            assertTrue(indexed.lookup("business category").stream().anyMatch(t ->
                    t.concept().equals(SKOS) && t.types().contains("SKOS_CONCEPT")));
            assertTrue(indexed.lookup("retrieve principal").stream().anyMatch(t ->
                    t.concept().equals(CAPABILITY) && t.types().contains("CAPABILITY")));
            assertTrue(new InstalledConceptIndex(new MatchingVocabularyAccess((ImportStorage) store, iri -> false),
                    System.nanoTime() + Duration.ofSeconds(30).toNanos())
                    .lookup("enterprise application").isEmpty());
            var retired = store.commit(active.id(), Map.of(), Set.of(), packets.keySet()).snapshot();
            assertNotEquals(indexed.vocabularySnapshot, retired.id());
            assertThrows(IllegalStateException.class, () -> ((ImportStorage)store).enterpriseConcept(
                    TERM,graph,active.id(),Duration.ofSeconds(2)));
            assertTrue(index((ImportStorage) store).lookup("enterprise application").isEmpty());
        } finally { packet.close(); taxonomy.close(); capability.close(); }
    }
}
