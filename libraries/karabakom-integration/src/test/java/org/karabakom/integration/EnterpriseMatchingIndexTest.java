// SPDX-License-Identifier: Apache-2.0
package org.karabakom.integration;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.HexFormat;
import java.util.Map;
import java.util.Set;
import java.util.List;
import java.util.UUID;
import java.security.MessageDigest;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import org.apache.jena.rdf.model.ModelFactory;
import org.apache.jena.vocabulary.OWL;
import org.apache.jena.vocabulary.RDF;
import org.apache.jena.vocabulary.RDFS;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.karabakom.persistence.ImportStorage;
import org.karabakom.persistence.Tdb2KnowledgeStore;
import org.karabakom.setup.Installation;
import org.karabakom.security.ResourceServer;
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
        return new InstalledConceptIndex(store, System.nanoTime() + Duration.ofSeconds(30).toNanos());
    }

    @Test void authorizedEnterpriseProposalPersistsExactRevision() throws Exception {
        String namespace = "https://example.test/catalog/";
        String grant = "urn:karabakom:catalog:namespace:" + HexFormat.of().formatHex(
                MessageDigest.getInstance("SHA-256").digest(namespace.getBytes(StandardCharsets.UTF_8)));
        String config = Files.readString(Path.of("../../config/security.example.yaml"))
                .replace("registration:submit", "integration:write")
                .replace("registration:read", "integration:read");
        Path yaml = directory.resolve("karabakom.yaml");
        Files.writeString(yaml, config + "\n      consumers:\n        native-client:\n"
                + "          enabled: true\n          permissions: ['concepts:read']\n"
                + "          resources: ['urn:fixture:native:read', '" + grant + "']\n"
                + "  persistence: {version: 1, type: tdb2, directory: db}\n");
        var installation = new Installation(directory);
        installation.apply();
        var key = new RSAKeyGenerator(2048).keyID("test").algorithm(JWSAlgorithm.RS256)
                .keyUse(KeyUse.SIGNATURE).generate();
        Files.writeString(directory.resolve("public-keys.json"),new JWKSet(key.toPublicJWK()).toString());
        var auth = ResourceServer.open(yaml, event -> {});
        var actor = WorkspaceTest.actor(auth,key,"native-client","integration:write integration:read concepts:read");
        var adapter = new OpenApiAdapter(true);
        var source = new ImportWorkspace.Source(UUID.randomUUID(),"mapping-fixture",
                new IntegrationAdapter.Format("openapi","application/json","3.2.0"),adapter.identity());
        var packet = ModelFactory.createDefaultModel();
        try (var store = Tdb2KnowledgeStore.create(installation)) {
            packet.createResource(TERM).addProperty(RDF.type, OWL.Class)
                    .addProperty(RDFS.label, packet.createLiteral("Enterprise Application", "en"))
                    .addProperty(RDFS.comment, packet.createLiteral("An enterprise application system.", "en"));
            String graph = graph(TERM);
            var snapshot = store.commit(store.current().id(),Map.of(graph,packet),Set.of(graph),Set.of()).snapshot();
            var workspace = new ImportWorkspace((ImportStorage)store,auth,
                    List.of(new ImportWorkspace.Assignment("native",source)),List.of(adapter));
            workspace.create(actor,source);
            var document = JsonParser.parseString(OpenApiAdapterTest.fixture("3.2.0","Enterprise","{}"))
                    .getAsJsonObject();
            var components = new JsonObject();
            var schemas = new JsonObject();
            schemas.add("EnterpriseApplication",JsonParser.parseString("""
                    {"type":"object","title":"Enterprise Application",
                     "description":"An enterprise application system."}
                    """));
            components.add("schemas",schemas);
            document.add("components",components);
            var acquisition = new SecureAcquisition(workspace,List.of(new AcquisitionGrant(source,
                    java.net.URI.create("https://fixture.test/doc"),Set.of(AcquisitionTest.fixtureAddress()),null,null)),
                    SecureAcquisition.Limits.defaults(),event -> {});
            try (acquisition) {
                var member = UUID.randomUUID();
                var supplied = acquisition.supplied(actor,source.id(),member,
                        document.toString().getBytes(StandardCharsets.UTF_8));
                var draft = workspace.submitAcquired(actor,source,null,UUID.randomUUID(),"root",
                        Map.of("root",member),Map.of("root",supplied));
                var selector = new SemanticMappingManifest.Selector(SemanticMappingManifest.Target.SCHEMA,
                        List.of("schemas","root#/components/schemas/EnterpriseApplication"));
                var result = workspace.mappings().match(actor,source.id(),draft.revision(),List.of(selector));
                var proposal = result.decisions().getFirst().proposals().stream()
                        .filter(p -> p.concept().equals(TERM)).findFirst().orElseThrow();
                assertEquals(graph,proposal.edition());
                assertEquals(snapshot.id(),proposal.vocabularySnapshot());
                var candidate = result.artifact();
                assertNotNull(candidate);
                var entry = candidate.manifest().entries().stream().filter(e -> e.concept().equals(TERM))
                        .findFirst().orElseThrow();
                assertEquals(graph,entry.edition());
                assertEquals(snapshot.id(),entry.vocabularySnapshot());
                assertEquals(candidate,workspace.mappings().read(actor,source.id(),
                        candidate.manifest().id(),candidate.manifest().revision()));
                Path deniedYaml = directory.resolve("denied.yaml");
                Files.writeString(deniedYaml, config + "\n      consumers:\n        native-client:\n"
                        + "          enabled: true\n          permissions: ['concepts:read']\n"
                        + "          resources: ['urn:fixture:native:read']\n"
                        + "  persistence: {version: 1, type: tdb2, directory: db}\n");
                var deniedAuth = ResourceServer.open(deniedYaml,event -> {});
                var deniedActor = WorkspaceTest.actor(deniedAuth,key,"native-client",
                        "integration:write integration:read concepts:read");
                var deniedWorkspace = new ImportWorkspace((ImportStorage)store,deniedAuth,
                        List.of(new ImportWorkspace.Assignment("native",source)),List.of(adapter));
                var denied = deniedWorkspace.mappings().match(deniedActor,source.id(),draft.revision(),List.of(selector));
                assertTrue(denied.decisions().getFirst().proposals().stream()
                        .noneMatch(p -> p.concept().equals(TERM)));
            }
        } finally { packet.close(); }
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
            assertTrue(new InstalledConceptIndex((ImportStorage) store,
                    System.nanoTime() + Duration.ofSeconds(30).toNanos(), iri -> false)
                    .lookup("enterprise application").isEmpty());
            var retired = store.commit(active.id(), Map.of(), Set.of(), packets.keySet()).snapshot();
            assertNotEquals(indexed.vocabularySnapshot, retired.id());
            assertThrows(IllegalStateException.class, () -> ((ImportStorage)store).enterpriseConcept(
                    TERM,graph,active.id(),Duration.ofSeconds(2)));
            assertTrue(index((ImportStorage) store).lookup("enterprise application").isEmpty());
        } finally { packet.close(); taxonomy.close(); capability.close(); }
    }
}
