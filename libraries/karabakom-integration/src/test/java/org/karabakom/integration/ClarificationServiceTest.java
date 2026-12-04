// SPDX-License-Identifier: Apache-2.0
package org.karabakom.integration;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.*;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.Test;

import org.karabakom.persistence.*;
import org.karabakom.security.ResourceServer;
import org.karabakom.setup.Installation;
import static org.junit.jupiter.api.Assertions.*;
import static org.karabakom.integration.SemanticMappingManifest.*;

/** Checks signed clarification, source-head fencing, exact replay and private archive restoration. */
class ClarificationServiceTest {
    @TempDir Path directory;

    @Test void authenticatedRevisionBoundHistory() throws Exception {
        String config = Files.readString(Path.of("../../config/security.example.yaml"))
                .replace("registration:submit","integration:write").replace("registration:read","integration:read");
        Path yaml = directory.resolve("karabakom.yaml");
        Files.writeString(yaml, config + "\n      consumers:\n        native-client: {enabled: true, permissions: ['concepts:read'], resources: ['urn:fixture:native:read']}\n  persistence: {version: 1, type: tdb2, directory: db}\n");
        var installation = new Installation(directory);
        installation.apply();
        var key = new RSAKeyGenerator(2048).keyID("test").algorithm(JWSAlgorithm.RS256).keyUse(KeyUse.SIGNATURE).generate();
        Files.writeString(directory.resolve("public-keys.json"),new JWKSet(key.toPublicJWK()).toString());
        var auth = ResourceServer.open(yaml, event -> {});
        var owner = WorkspaceTest.actor(auth,key,"native-client","integration:write integration:read concepts:read");
        var reader = WorkspaceTest.actor(auth,key,"native-client","integration:read concepts:read");
        var adapter = new OpenApiAdapter(true);
        var source = new ImportWorkspace.Source(UUID.randomUUID(),"mapping-fixture",
                new IntegrationAdapter.Format("openapi","application/json","3.2.0"),adapter.identity());
        var assignments = List.of(new ImportWorkspace.Assignment("native",source));

        UUID question,candidate;
        try (var store=Tdb2KnowledgeStore.create(installation)) {
            var snapshot=store.current().id();
            var ws=new ImportWorkspace((ImportStorage)store,auth,assignments,List.of(adapter));
            ws.create(owner,source);
            var grant=new AcquisitionGrant(source,java.net.URI.create("https://fixture.test/doc"),
                    Set.of(AcquisitionTest.fixtureAddress()),null,null);
            String artifact;
            var selector=new Selector(Target.SCHEMA,List.of("schemas","root#/components/schemas/Capability"));
            try (var acquisition=new SecureAcquisition(ws,List.of(grant),SecureAcquisition.Limits.defaults(),event -> {})) {
                String doc=OpenApiAdapterTest.fixture("3.2.0","Native","{}").replace("\"paths\":",
                        "\"components\":{\"schemas\":{\"Capability\":{\"type\":\"object\"}}},\"paths\":");
                doc=doc.replace("\"Capability\":{\"type\":", "\"Capability\":{\"x-karabakom\":["
                        + "\"https://karabakom.org/karabakom/ontology/capability/Capability\",\"urn:missing:competing\"],\"type\":");
                var member=UUID.randomUUID();
                var input=acquisition.supplied(owner,source.id(),member,doc.getBytes(StandardCharsets.UTF_8));
                artifact=ws.submitAcquired(owner,source,null,UUID.randomUUID(),"root",Map.of("root",member),Map.of("root",input)).revision();
            }
            var service=ws.clarifications();
            var q=service.request(owner,source.id(),artifact,selector);
            question=q.id();
            assertEquals(q,service.request(owner,source.id(),artifact,selector));
            assertEquals(q,service.read(reader,source.id(),question));
            assertEquals("UNRESOLVED_SOURCE_ALTERNATIVES",q.decision().reason());
            assertTrue(q.prompt().contains("source"));
            var p=q.decision().proposals().getFirst();
            var select=new ClarificationService.Answer(ClarificationService.Choice.SELECT,p.concept(),p.edition(),"Reviewed");
            var abstain=new ClarificationService.Answer(ClarificationService.Choice.REJECT_ALL,null,null,null);
            assertThrows(SecurityException.class,()->service.submit(reader,source.id(),q.id(),1,select));
            assertThrows(IllegalArgumentException.class,()->service.submit(owner,source.id(),q.id(),2,select));
            assertThrows(IllegalArgumentException.class,()->service.submit(owner,source.id(),q.id(),1,
                    new ClarificationService.Answer(ClarificationService.Choice.SELECT,p.concept(),"urn:wrong:edition",null)));
            assertTrue(service.history(owner,source.id(),q.id()).isEmpty());
            // A late grant withdrawal rolls the staged answer and candidate back together.
            var storage=(ImportStorage)store;
            var checked=ws.owner(owner,ResourceServer.Operation.IMPORT_WRITE,source.id());
            var calls=new java.util.concurrent.atomic.AtomicInteger();
            UUID rolledBack=UUID.randomUUID();
            assertThrows(SecurityException.class,()->storage.answer(() -> {
                if (calls.incrementAndGet()==2) throw new SecurityException("RESOURCE_DENIED");
                return checked.get();
            },source.id(),artifact,q.id(),UUID.randomUUID(),"synthetic",rolledBack,"synthetic"));
            assertThrows(NoSuchElementException.class,()->storage.readCandidate(checked,source.id(),rolledBack,1));
            assertTrue(service.targetHistory(owner,source.id(),artifact,selector).isEmpty());
            assertEquals(snapshot,store.current().id());
            var selected=service.submit(owner,source.id(),q.id(),1,select);
            assertEquals(selected,service.submit(owner,source.id(),q.id(),1,select));
            candidate=selected.candidate();
            var c=ws.mappings().read(reader,source.id(),candidate,1);
            assertEquals(SemanticMappingService.Origin.CLARIFIED,c.origin());
            assertEquals(selected.id(),c.clarification().response());
            assertEquals(q.id(),c.clarification().question());
            var mappings = ws.mappings();
            var suggestion = mappings.read(owner, source.id(), q.generation(), 1);
            var entry = suggestion.manifest().entries().getFirst();
            var citation = new SemanticMappingService.Citation(suggestion.manifest().id(), 1, entry.id());
            var assertionId = UUID.randomUUID();
            assertThrows(SecurityException.class, () -> mappings.confirmSuggestion(reader, source.id(),
                    citation, suggestion.fingerprint(), assertionId));
            assertThrows(IllegalArgumentException.class, () -> mappings.confirmSuggestion(owner, source.id(),
                    citation, "0".repeat(64), assertionId));
            var clarified = new SemanticMappingService.Citation(candidate, 1, c.manifest().entries().getFirst().id());
            assertThrows(IllegalArgumentException.class, () -> mappings.confirmSuggestion(owner, source.id(),
                    clarified, c.fingerprint(), assertionId));
            var confirmed = mappings.confirmSuggestion(owner, source.id(), citation, suggestion.fingerprint(), assertionId);
            assertEquals(SemanticMappingService.Origin.MANUAL, confirmed.origin());
            assertEquals(owner.client(), confirmed.client());
            assertEquals(List.of(entry), confirmed.manifest().entries());
            assertEquals(confirmed, mappings.read(reader, source.id(), assertionId, 1));
            var composition = confirmed.manifest().composition();
            var chosen = new SemanticMappingService.Selection(
                    new SemanticMappingService.Citation(assertionId, 1, entry.id()), confirmed.fingerprint());
            assertEquals(List.of(new SemanticMappingService.SelectedEntry(chosen, entry)),
                    mappings.resolveSelection(owner, source.id(), artifact, composition, List.of(chosen)));
            assertThrows(SecurityException.class, () -> mappings.resolveSelection(reader, source.id(),
                    artifact, composition, List.of(chosen)));
            for (var ineligible : List.of(new SemanticMappingService.Selection(citation, suggestion.fingerprint()),
                    new SemanticMappingService.Selection(clarified, c.fingerprint()))) {
                var denied = assertThrows(IllegalArgumentException.class, () -> mappings.resolveSelection(owner,
                        source.id(), artifact, composition, List.of(ineligible)));
                assertEquals("OWNER_ASSERTION_REQUIRED", denied.getMessage());
            }
            assertThrows(IllegalArgumentException.class, () -> mappings.resolveSelection(owner, source.id(),
                    artifact, composition, List.of(chosen, chosen)));
            assertEquals(snapshot, store.current().id());
            assertEquals(owner.client(),selected.client());
            assertNotNull(selected.recorded());
            assertFalse(service.conflicting(reader,source.id(),q.id()));
            assertNull(service.submit(owner,source.id(),q.id(),1,abstain).candidate());
            assertTrue(service.conflicting(reader,source.id(),q.id()));
            var unauthorized=WorkspaceTest.actor(auth,key,"other-client","integration:read concepts:read");
            assertThrows(SecurityException.class,()->service.read(unauthorized,source.id(),q.id()));
            assertThrows(SecurityException.class,()->service.read(unauthorized,source.id(),UUID.randomUUID()));
            try (var acquisition=new SecureAcquisition(ws,List.of(grant),SecureAcquisition.Limits.defaults(),event -> {})) {
                var member=UUID.randomUUID();
                var input=acquisition.supplied(owner,source.id(),member,OpenApiAdapterTest.fixture("3.2.0","Successor","{}")
                        .getBytes(StandardCharsets.UTF_8));
                ws.submitAcquired(owner,source,artifact,UUID.randomUUID(),"root",Map.of("root",member),Map.of("root",input));
            }
            assertThrows(ConcurrentModificationException.class,()->service.submit(owner,source.id(),q.id(),1,select));
            assertEquals("STALE_REVISION", assertThrows(IllegalArgumentException.class,
                    () -> mappings.resolveSelection(owner, source.id(), artifact, composition, List.of(chosen))).getMessage());
            assertEquals(2,service.history(owner,source.id(),q.id()).size());
            assertEquals(snapshot,store.current().id());
        }
        Path archive=directory.resolve("private-history.nq");
        WorkspaceTest.transfer("export",directory.resolve("db"),archive,null);
        Path restored=Files.createDirectory(directory.resolve("restored"));
        WorkspaceTest.transfer("restore",restored.resolve("db"),archive,OpenApiAdapter.fingerprint(Files.readAllBytes(archive)));
        Files.copy(yaml,restored.resolve("karabakom.yaml"));
        Files.copy(directory.resolve("public-keys.json"),restored.resolve("public-keys.json"));
        var recovery=new Installation(restored);
        recovery.apply();
        for (var context:List.of(installation,recovery)) {
            try (var store=Tdb2KnowledgeStore.open(context)) {
                var ws=new ImportWorkspace((ImportStorage)store,auth,assignments,List.of(adapter));
                var history=ws.clarifications().history(reader,source.id(),question);
                assertEquals(2,history.size());
                assertEquals(candidate,history.getFirst().candidate());
                assertTrue(ws.clarifications().conflicting(reader,source.id(),question));
                assertEquals(question,ws.mappings().read(reader,source.id(),candidate,1).clarification().question());
            }
        }
    }

    @Test void boundedStructuredAnswers() {
        var choice=ClarificationService.Choice.INSUFFICIENT_INFORMATION;
        assertThrows(IllegalArgumentException.class,()->new ClarificationService.Answer(choice,"urn:untrusted",null,null));
        assertThrows(IllegalArgumentException.class,()->new ClarificationService.Answer(choice,null,null,"x".repeat(1025)));
        assertThrows(IllegalArgumentException.class,()->new ClarificationService.Answer(ClarificationService.Choice.SELECT,null,null,null));
    }
}
