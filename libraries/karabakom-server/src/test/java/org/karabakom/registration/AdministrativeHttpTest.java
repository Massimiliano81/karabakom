// SPDX-License-Identifier: Apache-2.0
package org.karabakom.registration;

import com.google.gson.JsonParser;
import com.sun.net.httpserver.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.Optional;
import javax.net.ssl.SSLSession;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.karabakom.setup.*;
import org.karabakom.persistence.Tdb2KnowledgeStore;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.*;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.util.Date;
import java.util.Set;
import java.util.UUID;
import org.karabakom.security.ResourceServer;
import static org.junit.jupiter.api.Assertions.*;

/** Exercises the administrative HTTP admission boundary without semantic routes. */
public final class AdministrativeHttpTest {
    private java.util.function.Consumer<java.util.Map<String,Runnable>> load;

    /** Supply isolated authenticated handler probes for the standalone catalog load harness.
     * Each call owns new installation and custody directories under the supplied test root. */
    public static void withAdministrativeLoad(Path root, java.util.function.Consumer<java.util.Map<String,Runnable>> sample)
            throws Exception {
        var test = new AdministrativeHttpTest();
        test.directory = Files.createTempDirectory(root,"administrator");
        test.load = sample;
        test.providerAdministrationRequiresLivePostBootstrapSessionBeforeParsing(Files.createTempDirectory(root,"custody"));
    }

    private static Runnable probe(AdministrativeHttp handler, String path, String token, int status) {
        return () -> {
            try { assertEquals(status, call(handler,"GET","/api/v1/admin/"+path,null,token).code); }
            catch (Exception failure) { throw new IllegalStateException(failure); }
        };
    }

    @TempDir Path directory;
    private static String encoded(String source) {
        return java.util.Base64.getEncoder().encodeToString(source.getBytes(StandardCharsets.UTF_8));
    }

    @Test void externalImportBindsSourceLanguageRightsAndInventoryAcrossRestart() throws Exception {
        protectDirectory();
        String base = "/api/v1/admin/ontologies";
        String review = base+"/import/preview", install = base+"/import/install";
        String source = """
                <https://factory.example/maintenance> <http://www.w3.org/1999/02/22-rdf-syntax-ns#type> <http://www.w3.org/2002/07/owl#Ontology> .
                <https://factory.example/maintenance> <http://www.w3.org/2002/07/owl#versionIRI> <https://factory.example/maintenance/1.0> .
                <https://factory.example/maintenance#Pump> <http://www.w3.org/1999/02/22-rdf-syntax-ns#type> <http://www.w3.org/2002/07/owl#Class> .
                <https://factory.example/maintenance#Pump> <http://www.w3.org/2000/01/rdf-schema#label> "Pump"@en-GB .
                <https://factory.example/maintenance#Pump> <http://www.w3.org/2004/02/skos/core#definition> "Transfers hydraulic fluid"@en .
                <https://factory.example/maintenance#Pump> <http://www.w3.org/2004/02/skos/core#altLabel> "Water pump" .
                <https://factory.example/maintenance#Pump> <http://www.w3.org/2000/01/rdf-schema#label> "Pompa"@it .
                """;
        var config = directory.resolve("karabakom.yaml");
        String initial = """
                karabakom:
                  setup: {version: 1}
                  persistence: {version: 1, type: tdb2, directory: db}
                  administration: {version: 1, bootstrap: true, verifier-file: admin-verifier.json, web-origin: 'https://admin.example'}
                """;
        Files.writeString(config,initial);
        var installation = new Installation(directory);
        installation.apply();
        LocalAdministrator.initialize(directory);
        String secret = LocalAdministrator.takeSecret(directory).strip();
        Files.writeString(config,initial.replace("bootstrap: true","bootstrap: false"));
        String lock = installation.apply();
        var policy = installation.administrationPolicy().orElseThrow();
        var command = new com.google.gson.JsonObject();
        try (var store = (Tdb2KnowledgeStore) Tdb2KnowledgeStore.create(installation);
             var handler = new AdministrativeHttp(new LocalAdministrator(directory,policy),policy,directory,store)) {
            var head = store.current().id();
            assertEquals(401,callJson(handler,"POST",review,"{}",null).code);
            String token = JsonParser.parseString(call(handler,"POST","/api/v1/admin/login",secret,null).body())
                    .getAsJsonObject().get("session").getAsString();
            var page = JsonParser.parseString(call(handler,"GET",base,null,token).body()).getAsJsonObject();
            command.add("revision",page.get("revision"));
            command.addProperty("name","Maintenance");
            command.addProperty("license","Internal");
            command.addProperty("language","TAGGED");
            String missing = "<https://factory.example/maintenance> <http://www.w3.org/2002/07/owl#imports> <https://absent.example/module> .";
            for (var invalid : java.util.List.of("not RDF", source+missing,source.replace("factory.example","karabakom.org"),
                    source.replace("maintenance#Pump","other#Pump"),source.replace("@en-GB","@it").replace("pump\" .","pump\"@it ."))) {
                command.addProperty("source",encoded(invalid));
                var rejected = callJson(handler,"POST",review,command.toString(),token);
                assertEquals(422,rejected.code,rejected.body());
                if (invalid.endsWith(missing)) assertTrue(rejected.body().contains("MISSING_IMPORT"));
            }
            command.addProperty("source",encoded("a".repeat(131073)));
            assertEquals(413,callJson(handler,"POST",review,command.toString(),token).code);
            command.addProperty("source",encoded(source));
            var pending = callJson(handler,"POST",review,command.toString(),token);
            assertEquals(200,pending.code,pending.body());
            var attempted = command.deepCopy();
            attempted.add("accept",JsonParser.parseString(pending.body()).getAsJsonObject().get("accept"));
            attempted.addProperty("confirmEnglish",true);
            attempted.addProperty("confirmRights",true);
            assertEquals(409,callJson(handler,"POST",install,attempted.toString(),token).code);
            command.addProperty("language","ENGLISH");
            var reviewed = callJson(handler,"POST",review,command.toString(),token);
            assertEquals(200,reviewed.code,reviewed.body());
            var result = JsonParser.parseString(reviewed.body()).getAsJsonObject();
            assertTrue(result.get("requiresEnglishConfirmation").getAsBoolean());
            var evidence = result.getAsJsonObject("preview").getAsJsonObject("edition").getAsJsonObject("coordinates");
            for (var key : java.util.List.of("english","untagged","other")) assertEquals(1,evidence.get(key).getAsInt());
            var write = command.deepCopy();
            write.add("accept",result.get("accept"));
            write.addProperty("confirmEnglish",false);
            write.addProperty("confirmRights",true);
            assertEquals(409,callJson(handler,"POST",install,write.toString(),token).code);
            write.addProperty("confirmEnglish",true);
            write.addProperty("confirmRights",false);
            assertEquals(409,callJson(handler,"POST",install,write.toString(),token).code);
            write.addProperty("confirmRights",true);
            write.addProperty("source",encoded(source.replace("Water","Coolant")));
            assertEquals(409,callJson(handler,"POST",install,write.toString(),token).code);
            assertTrue(store.ontologyReceipts().isEmpty());
            write.add("source",command.get("source"));
            var saved = callJson(handler,"POST",install,write.toString(),token);
            assertEquals(200,saved.code,saved.body());
            assertTrue(saved.body().contains("RIGHTS_AND_UNTAGGED_ENGLISH_CONFIRMED"));
            assertFalse(saved.body().contains("Pompa"));
            assertEquals(409,callJson(handler,"POST",install,write.toString(),token).code);
            assertEquals(head,store.current().id());
            assertEquals(lock,installation.show());
        }
        try (var store = Tdb2KnowledgeStore.openOwned(installation);
             var handler = new AdministrativeHttp(new LocalAdministrator(directory,policy),policy,directory,store)) {
            String token = JsonParser.parseString(call(handler,"POST","/api/v1/admin/login",secret,null).body())
                    .getAsJsonObject().get("session").getAsString();
            var page = call(handler,"GET",base,null,token);
            assertTrue(page.body().contains("Maintenance") && page.body().contains("INSTALLED"),page.body());
            command.add("revision",JsonParser.parseString(page.body()).getAsJsonObject().get("revision"));
            assertEquals(409,callJson(handler,"POST",review,command.toString(),token).code);
            var receipt = store.ontologyReceipts().getFirst();
            assertEquals(ExternalOntology.sourceHash(source.getBytes(StandardCharsets.UTF_8)),receipt.preview().candidate());
            var request = new com.google.gson.JsonObject();
            request.add("revision",command.get("revision"));
            request.addProperty("receipt",receipt.id().toString());
            request.addProperty("offset",0);
            var filter = new com.google.gson.JsonObject();
            filter.add("revision",command.get("revision"));
            filter.addProperty("offset",0);
            filter.addProperty("kind","CUSTOMER");
            filter.addProperty("query","MaInT");
            filter.addProperty("state","INSTALLED");
            var filtered = callJson(handler,"POST",base+"/page",filter.toString(),token);
            assertEquals(200,filtered.code,filtered.body());
            var filteredPage = JsonParser.parseString(filtered.body()).getAsJsonObject();
            assertEquals(1,filteredPage.get("total").getAsInt());
            assertEquals("Maintenance",filteredPage.getAsJsonArray("items").get(0).getAsJsonObject().get("name").getAsString());
            filter.addProperty("state","ACTIVE");
            var empty = callJson(handler,"POST",base+"/page",filter.toString(),token);
            assertEquals(0,JsonParser.parseString(empty.body()).getAsJsonObject().get("total").getAsInt());
            assertEquals(400,callJson(handler,"POST",base+"/history",filter.toString(),token).code);
            filter.addProperty("state","INVALID");
            assertEquals(400,callJson(handler,"POST",base+"/page",filter.toString(),token).code);
            String previewPath = base+"/semantics";
            assertEquals(401,callJson(handler,"POST",previewPath,request.toString(),null).code);
            var view = callJson(handler,"POST",previewPath,request.toString(),token);
            assertEquals(200,view.code,view.body());
            var result = JsonParser.parseString(view.body()).getAsJsonObject();
            assertEquals(1,result.get("concepts").getAsInt());
            assertEquals(3,result.getAsJsonArray("items").size());
            assertTrue(view.body().contains("ADMIN_CONFIRMED_ENGLISH"));
            assertFalse(view.body().contains("Pompa"));
            var probe = request.deepCopy();
            probe.remove("offset");
            probe.addProperty("category","SCHEMA");
            probe.addProperty("query","Water pump");
            var match = callJson(handler,"POST",base+"/match",probe.toString(),token);
            assertEquals(200,match.code,match.body());
            assertTrue(match.body().contains("maintenance#Pump"),match.body());
            assertEquals(match.body(),callJson(handler,"POST",base+"/match",probe.toString(),token).body());
            assertTrue(match.body().contains("AMBIGUOUS"));
            probe.addProperty("description","Transfers hydraulic fluid");
            var strong = callJson(handler,"POST",base+"/match",probe.toString(),token);
            assertTrue(strong.body().contains("STRONG_EVIDENCE"),strong.body());
            probe.addProperty("description","Not a water pump");
            var denied = callJson(handler,"POST",base+"/match",probe.toString(),token);
            assertTrue(denied.body().contains("EXPLICIT_NEGATION"),denied.body());
            var active = new org.karabakom.engine.matching.InstalledConceptIndex(
                    new org.karabakom.persistence.MatchingVocabularyAccess(store,iri -> true),
                    System.nanoTime()+10_000_000_000L);
            assertTrue(active.uniqueTerms().noneMatch(term -> term.concept().endsWith("maintenance#Pump")));
            String tagged = source.replace("maintenance/1.0","maintenance/2.0").replace("pump\" .","pump\"@en .");
            command.addProperty("source",encoded(tagged));
            command.addProperty("language","TAGGED");
            var explicit = callJson(handler,"POST",review,command.toString(),token);
            assertEquals(200,explicit.code,explicit.body());
            var decision = JsonParser.parseString(explicit.body()).getAsJsonObject();
            assertFalse(decision.get("requiresEnglishConfirmation").getAsBoolean());
            command.add("accept",decision.get("accept"));
            command.addProperty("confirmEnglish",false);
            command.addProperty("confirmRights",true);
            var successor = callJson(handler,"POST",install,command.toString(),token);
            assertEquals(200,successor.code,successor.body());
            assertTrue(successor.body().contains("RIGHTS_CONFIRMED"));
            assertEquals(2,store.ontologyReceipts().size());
            assertEquals(409,callJson(handler,"POST",previewPath,request.toString(),token).code);
            request.add("revision",JsonParser.parseString(call(handler,"GET",base,null,token).body())
                    .getAsJsonObject().get("revision"));
            request.add("receipt",JsonParser.parseString(successor.body()).getAsJsonObject().get("id"));
            var next = callJson(handler,"POST",previewPath,request.toString(),token);
            assertEquals(200,next.code,next.body());
            assertTrue(next.body().contains("maintenance#Pump"));
            assertFalse(next.body().contains("ADMIN_CONFIRMED_ENGLISH"));
            assertNotEquals(result.get("edition"),JsonParser.parseString(next.body()).getAsJsonObject().get("edition"));
            assertEquals(installation.verify(),store.current().metadata().composition());
        }
    }

    @Test void lifecycleConfirmsExactDependencyClosureAndRechecksImpactOnReopen() throws Exception {
        protectDirectory();
        var config = directory.resolve("karabakom.yaml");
        String initial = """
                karabakom:
                  setup: {version: 1}
                  persistence: {version: 1, type: tdb2, directory: db}
                  administration: {version: 1, bootstrap: true, verifier-file: admin-verifier.json, web-origin: 'https://admin.example'}
                """;
        Files.writeString(config,initial);
        var installation = new Installation(directory);
        installation.apply();
        LocalAdministrator.initialize(directory);
        String secret = LocalAdministrator.takeSecret(directory).strip();
        Files.writeString(config,initial.replace("bootstrap: true","bootstrap: false"));
        String lock = installation.apply();
        var policy = installation.administrationPolicy().orElseThrow();
        String path = "/api/v1/admin/ontologies";
        UUID old, root, child, proposal = UUID.randomUUID();
        try (var store = (Tdb2KnowledgeStore) Tdb2KnowledgeStore.create(installation);
             var handler = new AdministrativeHttp(new LocalAdministrator(directory,policy),policy,directory,store)) {
            old = store.currentHead();
            var inventory = store.ontologyInventory();
            String document = """
                    <https://factory.example/parts> <http://www.w3.org/1999/02/22-rdf-syntax-ns#type> <http://www.w3.org/2002/07/owl#Ontology> .
                    <https://factory.example/parts> <http://www.w3.org/2002/07/owl#versionIRI> <https://factory.example/parts/1> .
                    <https://factory.example/parts#X> <http://www.w3.org/1999/02/22-rdf-syntax-ns#type> <http://www.w3.org/2002/07/owl#Class> .
                    <https://factory.example/parts#X> <http://www.w3.org/2000/01/rdf-schema#label> "Hydraulic coupling" .
                    """;
            byte[] bytes = document.getBytes(StandardCharsets.UTF_8);
            var first = ExternalOntology.inspect(inventory,directory,bytes,"Parts","Internal","ENGLISH");
            root = store.stageOntology(store.ontologyReceipts(),inventory.identity(),first,bytes,true,true,() -> {}).id();
            var part = document.replace("parts","orders").replace("Hydraulic coupling","Factory repair order")
                    + "<https://factory.example/orders> <http://www.w3.org/2002/07/owl#imports> <https://factory.example/parts/1> .";
            var more = part.getBytes(StandardCharsets.UTF_8);
            var second = ExternalOntology.inspect(inventory,directory,more,"Orders","Internal","ENGLISH",
                    Set.of(first.edition().versionIri()));
            child = store.stageOntology(store.ontologyReceipts(),inventory.identity(),second,more,true,true,() -> {}).id();
            String token = JsonParser.parseString(call(handler,"POST","/api/v1/admin/login",secret,null).body())
                    .getAsJsonObject().get("session").getAsString();
            var cmd = new com.google.gson.JsonObject();
            cmd.add("revision",JsonParser.parseString(call(handler,"GET",path,null,token).body()).getAsJsonObject().get("revision"));
            cmd.addProperty("action","ACTIVATE");
            cmd.addProperty("receipt",child.toString());
            cmd.addProperty("reason","Factory vocabulary");
            assertEquals(401,callJson(handler,"POST",path+"/plan",cmd.toString(),null).code);
            var preview = callJson(handler,"POST",path+"/plan",cmd.toString(),token);
            assertEquals(200,preview.code,preview.body());
            var plan = JsonParser.parseString(preview.body()).getAsJsonObject();
            assertEquals(root.toString(),plan.getAsJsonObject("plan").getAsJsonObject("selection")
                    .getAsJsonArray("additional").get(0).getAsString());
            cmd.add("accept",plan.get("accept"));
            cmd.addProperty("confirmDependencies",false);
            assertEquals(409,callJson(handler,"POST",path+"/apply",cmd.toString(),token).code);
            cmd.addProperty("confirmDependencies",true);
            var response = callJson(handler,"POST",path+"/apply",cmd.toString(),token);
            assertEquals(200,response.code,response.body());
            assertEquals(409,callJson(handler,"POST",path+"/apply",cmd.toString(),token).code);
            assertEquals(old,store.currentHead());
            assertTrue(store.ontologyState().active().isEmpty());
            assertNotNull(store.ontologyState().pending());
        }
        try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
            assertEquals(Set.of(root,child),Set.copyOf(store.ontologyState().active()));
            assertNotEquals(old,store.currentHead());
            assertEquals(installation.verify(),store.snapshot(old).metadata().composition());
            assertNotEquals(installation.verify(),store.current().metadata().composition());
            assertEquals(store.current().metadata().composition(),JsonParser.parseString(store.registrationLock(lock))
                    .getAsJsonObject().get("compositionIdentity").getAsString());
            var active = new org.karabakom.engine.matching.InstalledConceptIndex(
                    new org.karabakom.persistence.MatchingVocabularyAccess(store,iri -> false),
                    System.nanoTime()+10_000_000_000L);
            assertTrue(active.lookup("hydraulic coupling").stream().anyMatch(term ->
                    term.concept().equals("https://factory.example/parts#X")
                    && term.words().stream().anyMatch(w -> w.admission().equals("ADMIN_CONFIRMED_ENGLISH"))));
            var preview = store.previewCustomer(directory,store.ontologyInventory(),child,
                    new org.karabakom.persistence.MatchingVocabularyAccess(store,iri -> false),
                    System.nanoTime()+10_000_000_000L);
            assertEquals(1,preview.concepts());
            var state = store.ontologyState();
            var history = store.ontologyReceipts();
            var action = org.karabakom.persistence.OntologyLifecycle.Action.DEACTIVATE;
            assertEquals("DEPENDENCY_IN_USE",assertThrows(IllegalStateException.class,
                    () -> store.planOntology(directory,state,history,"rev",action,root,"In use")).getMessage());
            var plan = store.planOntology(directory,state,history,"rev",action,child,"Change");
            assertThrows(SecurityException.class,() -> store.decideOntology(state,history,plan,false,
                    () -> { throw new SecurityException(); }));
            assertEquals(state,store.ontologyState());
            store.decideOntology(state,history,plan,false,() -> {});
            store.appendSemanticProposal(store.currentHead(),proposal,"urn:factory:","reviewer","pending",() -> {});
        }
        try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
            assertNull(store.ontologyState().pending());
            assertEquals("REJECTED",store.ontologyEvents().getLast().outcome().name());
            assertTrue(store.ontologyState().active().contains(child));
            assertEquals("pending",store.semanticProposal(proposal).payload());
            assertEquals(lock,installation.show());
        }
    }

    @Test void localOntologyStagingRequiresExplicitReviewAndPreservesTheRunningComposition() throws Exception {
        protectDirectory();
        String base = "/api/v1/admin/ontologies";
        var config = directory.resolve("karabakom.yaml");
        String initial = """
                karabakom:
                  setup: {version: 1}
                  persistence: {version: 1, type: tdb2, directory: db}
                  administration: {version: 1, bootstrap: true, verifier-file: admin-verifier.json, web-origin: 'https://admin.example'}
                """;
        Files.writeString(config,initial);
        var installation = new Installation(directory);
        installation.apply();
        LocalAdministrator.initialize(directory);
        String secret = LocalAdministrator.takeSecret(directory).strip();
        var bootstrap = installation.administrationPolicy().orElseThrow();
        try (var handler = new AdministrativeHttp(new LocalAdministrator(directory,bootstrap),bootstrap)) {
            String token = JsonParser.parseString(call(handler,"POST","/api/v1/admin/login",secret,null).body())
                    .getAsJsonObject().get("session").getAsString();
            assertEquals(403,call(handler,"GET",base,null,token).code);
        }
        String configured = initial.replace("bootstrap: true","bootstrap: false");
        Files.writeString(config,configured);
        String lock = installation.apply();
        var policy = installation.administrationPolicy().orElseThrow();
        UUID receipt;
        try (var store = (Tdb2KnowledgeStore) Tdb2KnowledgeStore.create(installation);
             var handler = new AdministrativeHttp(new LocalAdministrator(directory,policy),policy,directory,store)) {
            var head = store.current().id();
            assertEquals(401,callJson(handler,"POST",base+"/install","{",null).code);
            assertEquals(401,call(handler,"GET",base,null,"x".repeat(43)).code);
            String token = JsonParser.parseString(call(handler,"POST","/api/v1/admin/login",secret,null).body())
                    .getAsJsonObject().get("session").getAsString();
            var response = call(handler,"GET",base,null,token);
            assertEquals(200,response.code,response.body());
            var page = JsonParser.parseString(response.body()).getAsJsonObject();
            String revision = page.get("revision").getAsString();
            assertTrue(response.body().contains("AVAILABLE"));
            assertTrue(response.body().contains("ACTIVE"));
            assertFalse(response.body().contains("karabakom.yaml"));
            String query = "{\"revision\":\""+revision+"\",\"distribution\":\"bfo\",\"entry\":\"default\"}";
            assertEquals(1,page.getAsJsonArray("items").asList().stream()
                    .filter(row -> row.getAsJsonObject().get("distribution").getAsString().equals("bfo")).count());
            var detail = callJson(handler,"POST",base+"/detail",query,token);
            assertEquals(200,detail.code);
            assertTrue(detail.body().contains("http://purl.obolibrary.org/obo/bfo.owl"));
            assertFalse(response.body().contains("http://purl.obolibrary.org/obo/bfo.owl"));
            assertEquals(404,callJson(handler,"POST",base+"/activate",query,token).code);
            assertEquals(409,callJson(handler,"POST",base+"/preview",query.replace("bfo","native"),token).code);
            assertEquals(404,callJson(handler,"POST",base+"/preview",query.replace("bfo","unknown"),token).code);
            assertEquals(400,callJson(handler,"POST",base+"/preview",query.replace("{","{\"entry\":\"x\","),token).code);
            assertEquals(400,callJson(handler,"POST",base+"/install",query,token).code);
            var browser = new Fake("POST","/api/v1/admin/login",secret);
            browser.request.set("Host","admin.example");
            browser.request.set("Origin","https://admin.example");
            browser.request.set("Content-Type","text/plain");
            handler.handle(browser);
            assertEquals(204,browser.code);
            for (boolean csrf : new boolean[]{false,true}) {
                var request = new Fake("POST",base+"/page","{\"revision\":\""+revision+"\",\"offset\":0}");
                request.request.set("Host","admin.example");
                request.request.set("Origin","https://admin.example");
                request.request.set("Cookie",browser.response.getFirst("Set-Cookie").split(";",2)[0]);
                request.request.set("Content-Type","application/json");
                if (csrf) request.request.set("X-CSRF-Token",browser.response.getFirst("X-CSRF-Token"));
                handler.handle(request);
                assertEquals(csrf ? 200 : 401,request.code);
                if (csrf) assertEquals(response.body(),request.body());
            }
            var proposed = callJson(handler,"POST",base+"/preview",query,token);
            assertEquals(200,proposed.code,proposed.body());
            var preview = JsonParser.parseString(proposed.body()).getAsJsonObject();
            assertNotEquals(page.get("composition"),preview.get("candidate"));
            assertTrue(store.ontologyReceipts().isEmpty());
            String command = query.replace("}",",\"accept\":"+preview.get("digest")+"}");
            assertEquals(409,callJson(handler,"POST",base+"/install",
                    command.replace(preview.get("digest").getAsString(),"wrong"),token).code);
            Files.writeString(config,configured.replace("version: 1}","version: 1, profiles: [core]}"));
            assertEquals(409,callJson(handler,"POST",base+"/install",command,token).code);
            Files.writeString(config,configured);
            assertTrue(store.ontologyReceipts().isEmpty());
            var inventory = store.ontologyInventory();
            var reviewed = inventory.preview(directory,"bfo","bfo");
            assertEquals(preview.get("digest").getAsString(),reviewed.digest());
            assertThrows(SecurityException.class, () -> store.stageOntology(java.util.List.of(),inventory.identity(),
                    reviewed,() -> { throw new SecurityException(); }));
            assertTrue(store.ontologyReceipts().isEmpty());
            var saved = callJson(handler,"POST",base+"/install",command,token);
            assertEquals(200,saved.code,saved.body());
            assertThrows(java.util.ConcurrentModificationException.class, () -> store.stageOntology(
                    java.util.List.of(),inventory.identity(),reviewed,() -> fail("stale writer")));
            receipt = UUID.fromString(JsonParser.parseString(saved.body()).getAsJsonObject().get("id").getAsString());
            assertEquals(409,callJson(handler,"POST",base+"/install",command,token).code);
            assertEquals(1,store.ontologyReceipts().size());
            assertEquals(head,store.current().id());
            assertEquals(lock,installation.show());
            assertEquals(configured,Files.readString(config));
            assertEquals(204,call(handler,"POST","/api/v1/admin/logout",null,token).code);
            assertEquals(401,call(handler,"GET",base,null,token).code);
        }
        try (var store = Tdb2KnowledgeStore.openOwned(installation);
             var handler = new AdministrativeHttp(new LocalAdministrator(directory,policy),policy,directory,store)) {
            String token = JsonParser.parseString(call(handler,"POST","/api/v1/admin/login",secret,null).body())
                    .getAsJsonObject().get("session").getAsString();
            var page = call(handler,"GET",base,null,token);
            assertTrue(page.body().contains("INSTALLED"),page.body());
            var revision = JsonParser.parseString(page.body()).getAsJsonObject().get("revision");
            var history = callJson(handler,"POST",base+"/history","{\"offset\":0,\"revision\":"+revision+"}",token);
            assertEquals(200,history.code);
            assertTrue(history.body().contains(receipt.toString()));
            assertEquals(1,store.ontologyReceipts().size());
            assertEquals(installation.verify(),store.current().metadata().composition());
        }
    }


    @Test void interactiveAccountRestAssignmentAndRevocationStayEffectiveAfterRestart() throws Exception {
        protectDirectory();
        var key = new RSAKeyGenerator(2048).keyID("lifecycle").algorithm(JWSAlgorithm.RS256)
                .keyUse(KeyUse.SIGNATURE).generate();
        Files.writeString(directory.resolve("keys.json"), new JWKSet(key.toPublicJWK()).toString());
        String configuration = """
                karabakom:
                  setup: {version: 1}
                  persistence: {version: 1, type: tdb2, directory: db}
                  administration: {version: 1, bootstrap: true, verifier-file: admin-verifier.json, web-origin: 'https://admin.example'}
                  security:
                    version: 1
                    authentication: {type: oauth2-jwt, issuer-uri: https://issuer.example, audience: test, principal-claim: client_id, jwks-file: keys.json, web-public-client-id: studio-web, required-scopes: [openid]}
                    authorization:
                      providers: {}
                """;
        Files.writeString(directory.resolve("karabakom.yaml"), configuration.substring(0,
                configuration.indexOf("  security:")));
        var installation = new Installation(directory);
        installation.apply();
        LocalAdministrator.initialize(directory);
        String secret = LocalAdministrator.takeSecret(directory).strip();
        Files.writeString(directory.resolve("karabakom.yaml"), configuration);
        installation.apply();
        var adminPolicy = new AdminPolicy(true, "admin-verifier.json", Optional.of("https://admin.example"));
        String accessToken = humanToken(key);
        UUID userId;
        try (var store = (Tdb2KnowledgeStore) Tdb2KnowledgeStore.create(installation);
                var admin = new AdministrativeHttp(new LocalAdministrator(directory, adminPolicy), adminPolicy,
                        System::nanoTime, directory, store)) {
            var policy = ProviderPolicy.require(directory.resolve("karabakom.yaml"));
            assertEquals(0, store.migrateHumanGrants(policy));
            var security = ResourceServer.open(directory.resolve("karabakom.yaml"));
            HumanAuthorizationBinding.bind(security, store);
            var identity = new AuthenticatedIdentityHttp(security, policy, store, true);
            var login = new Fake("GET", "/api/v1/auth/session", null);
            login.request.set("Authorization", "Bearer " + accessToken);
            identity.handle(login);
            assertEquals(200, login.code);
            var pending = JsonParser.parseString(login.body()).getAsJsonObject();
            assertEquals("PENDING", pending.get("state").getAsString());
            userId = UUID.fromString(pending.get("id").getAsString());
            var caller = security.authenticate(accessToken, UUID.randomUUID());
            assertThrows(SecurityException.class, () -> security.govern(caller,
                    ResourceServer.Operation.READ, Set.of("urn:test:asset"), UUID.randomUUID()));
            String adminSession = JsonParser.parseString(call(admin, "POST", "/api/v1/admin/login", secret, null).body())
                    .getAsJsonObject().get("session").getAsString();
            admin.attach(org.karabakom.registry.SemanticRegistry.fromStorage(security,store,java.util.Map.of()));
            String route = "/api/v1/admin/automatic-approvals";
            assertEquals(401,call(admin,"GET",route,null,null).code);
            var defaults = JsonParser.parseString(call(admin,"GET",route,null,adminSession).body()).getAsJsonObject();
            assertFalse(defaults.get("automaticApprovals").getAsBoolean());
            assertTrue(defaults.remove("independentManualReview").getAsBoolean());
            defaults.addProperty("automaticApprovals","true");
            assertEquals(400,callJson(admin,"POST",route,defaults.toString(),adminSession).code);
            defaults.addProperty("automaticApprovals",true);
            assertEquals(401,callJson(admin,"POST",route,defaults.toString(),null).code);
            assertEquals(200,callJson(admin,"POST",route,defaults.toString(),adminSession).code);
            assertEquals(409,callJson(admin,"POST",route,defaults.toString(),adminSession).code);
            assertEquals(200, callJson(admin, "PATCH", "/api/v1/admin/users/" + userId,
                    "{\"version\":0,\"roles\":[\"REGISTRY_OPERATOR\"]}", adminSession).code);
            security.govern(caller, ResourceServer.Operation.READ, Set.of("urn:test:asset"), UUID.randomUUID());
            assertEquals(200, callJson(admin, "PATCH", "/api/v1/admin/users/" + userId,
                    "{\"version\":1,\"roles\":[]}", adminSession).code);
            assertThrows(SecurityException.class, () -> security.govern(caller,
                    ResourceServer.Operation.READ, Set.of("urn:test:asset"), UUID.randomUUID()));
        }
        try (var reopened = (Tdb2KnowledgeStore) Tdb2KnowledgeStore.open(installation)) {
            assertTrue(reopened.approvalPolicy().automaticApprovals());
            assertEquals(0, reopened.migrateHumanGrants(ProviderPolicy.require(directory.resolve("karabakom.yaml"))));
            assertEquals("PENDING", reopened.humanUser("https://issuer.example", "person-one").orElseThrow().state());
            var security = ResourceServer.open(directory.resolve("karabakom.yaml"));
            HumanAuthorizationBinding.bind(security, reopened);
            var caller = security.authenticate(accessToken, UUID.randomUUID());
            assertThrows(SecurityException.class, () -> security.govern(caller,
                    ResourceServer.Operation.READ, Set.of("urn:test:asset"), UUID.randomUUID()));
            var field = Tdb2KnowledgeStore.class.getDeclaredField("dataset");
            field.setAccessible(true);
            var dataset = (org.apache.jena.query.Dataset) field.get(reopened);
            dataset.begin(org.apache.jena.query.ReadWrite.READ);
            try {
                var audit = dataset.getNamedModel("urn:karabakom:storage:human-authorization-audit");
                assertEquals(2, audit.size());
                var events = audit.listStatements();
                try {
                    while (events.hasNext()) {
                        var event = JsonParser.parseString(events.next().getString()).getAsJsonObject();
                        assertEquals("local-administrator", event.get("actor").getAsString());
                        assertEquals(userId.toString(), event.get("account").getAsString());
                        assertTrue(event.has("correlation"));
                        assertTrue(event.has("previous"));
                        assertTrue(event.has("current"));
                    }
                } finally { events.close(); }
            }
            finally { dataset.end(); }
        }
    }

    @Test void aiIntentIsSingleUseScopedAndExpires() {
        var intent = new AiProvidersHttp.Intent();
        var value = intent.issue(0, "target", 2, "grant");
        assertEquals("grant", intent.consume(1, "target", 2, value));
        assertThrows(SecurityException.class, () -> intent.consume(1, "target", 2, value));
        var rotated = intent.issue(1, "target", 2, "grant");
        assertThrows(SecurityException.class, () -> intent.consume(2, "target", 3, rotated));
        var moved = intent.issue(2, "target", 2, "grant");
        assertThrows(SecurityException.class, () -> intent.consume(3, "other", 2, moved));
        var expired = intent.issue(0, "target", 2, "grant");
        assertThrows(SecurityException.class, () -> intent.consume(
                java.util.concurrent.TimeUnit.MINUTES.toNanos(10), "target", 2, expired));
    }

    @Test void providerAdministrationRequiresLivePostBootstrapSessionBeforeParsing(@TempDir Path custody) throws Exception {
        protectDirectory();
        Files.writeString(directory.resolve("karabakom.yaml"), """
                karabakom:
                  setup: {version: 1}
                  persistence: {version: 1, type: tdb2, directory: db}
                  administration: {version: 1, bootstrap: true, verifier-file: admin-verifier.json, web-origin: 'https://admin.example'}
                """);
        var installation = new Installation(directory);
        installation.apply();
        LocalAdministrator.initialize(directory);
        String secret = LocalAdministrator.takeSecret(directory).strip();
        var bootstrap = new AdminPolicy(true, "admin-verifier.json", Optional.of("https://admin.example"));
        String base = "/api/v1/admin/ai-providers";
        try (var handler = new AdministrativeHttp(new LocalAdministrator(directory, bootstrap), bootstrap)) {
            String token = JsonParser.parseString(call(handler, "POST", "/api/v1/admin/login", secret, null).body())
                    .getAsJsonObject().get("session").getAsString();
            assertEquals(403, ai(handler, "GET", base, null, token, null).code);
        }
        var policy = new AdminPolicy(false, "admin-verifier.json", bootstrap.webOrigin());
        try (var fixture = new AiFixture(custody);
             var store = (Tdb2KnowledgeStore) Tdb2KnowledgeStore.create(installation);
             var handler = new AdministrativeHttp(new LocalAdministrator(directory, policy), policy, directory, store)) {
            fixture.initialize(store);
            var key = new RSAKeyGenerator(2048).keyID("ai-test").generate();
            for (String token : new String[]{null, humanToken(key), "x".repeat(43)}) {
                for (String path : new String[]{"", "/usage", "/bad?secret=denied", "/presets", "/audit", "/bad/inference"}) {
                    var denied = ai(handler, "GET", base + path, null, token, null);
                    assertEquals(401, denied.code);
                    assertFalse(denied.body().contains("secret"));
                }
            }
            for (String role : Set.of("REVIEWER", "STEWARD", "USER", "ALL", "PROVIDER", "CONSUMER")) {
                var jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.RS256), new JWTClaimsSet.Builder()
                        .issuer("https://issuer.example").subject("principal").claim("roles", java.util.List.of(role))
                        .claim("client_id", role).build());
                jwt.sign(new RSASSASigner(key));
                assertEquals(401, ai(handler, "GET", base + "/presets", null, jwt.serialize(), null).code);
                assertEquals(401, ai(handler, "POST", base, "invalid", jwt.serialize(), null).code);
                assertAiIsolation(handler, base, jwt.serialize());
            }
            assertAiIsolation(handler, base, null);
            var login = new Fake("POST", "/api/v1/admin/login", secret);
            login.request.set("Host", "admin.example");
            login.request.set("Origin", "https://admin.example");
            login.request.set("Content-Type", "text/plain");
            handler.handle(login);
            assertEquals(204, login.code);
            var browser = new Fake("POST", base, null);
            browser.request.set("Host", "admin.example");
            browser.request.set("Origin", "https://admin.example");
            browser.request.set("Cookie", login.response.getFirst("Set-Cookie").split(";")[0]);
            handler.handle(browser);
            assertEquals(401, browser.code);
            browser.request.set("X-CSRF-Token", login.response.getFirst("X-CSRF-Token"));
            handler.handle(browser);
            assertEquals(428, browser.code);
            String token = JsonParser.parseString(call(handler, "POST", "/api/v1/admin/login", secret, null).body())
                    .getAsJsonObject().get("session").getAsString();
            assertEquals(403, call(handler, "GET", base, null, token).code);
            if (load != null) load.accept(java.util.Map.of(
                    "admin",probe(handler,"status",token,200),
                    "check",probe(handler,"check",token,204)));
            var list = ai(handler, "GET", base + "?limit=1", null, token, null);
            assertEquals(200, list.code);
            assertEquals("no-store", list.response.getFirst("Cache-Control"));
            String etag = list.response.getFirst("ETag");
            var usage = ai(handler, "GET", base + "/usage", null, token, null);
            assertEquals(200, usage.code);
            assertEquals(etag, usage.response.getFirst("ETag"));
            var snapshot = JsonParser.parseString(usage.body()).getAsJsonObject();
            assertFalse(snapshot.get("effective").getAsBoolean());
            assertFalse(snapshot.getAsJsonObject("usage").get("authorized").getAsBoolean());
            assertEquals(12, JsonParser.parseString(ai(handler, "GET", base + "/presets", null, token, null).body())
                    .getAsJsonObject().getAsJsonArray("items").size());
            String body = """
                    {"name":"My provider","preset":"custom","endpoint":"https://test.example/v1","model":"small","zone":"private"}
                    """;
            assertEquals(428, ai(handler, "POST", base, body, token, null).code);
            assertEquals(400, ai(handler, "POST", base, "{\"x\":1,\"x\":1}", token, etag).code);
            var created = ai(handler, "POST", base, body, token, etag);
            assertEquals(201, created.code);
            assertEquals(1, JsonParser.parseString(ai(handler, "GET", base + "?search=my%20p", null, token, null).body())
                    .getAsJsonObject().get("total").getAsInt());
            assertEquals(412, ai(handler, "POST", base, body, token, etag).code);
            String path = base + "/" + JsonParser.parseString(created.body()).getAsJsonObject()
                    .getAsJsonObject("item").get("id").getAsString();
            var malformed = ai(handler, "PUT", path + "/credential",
                    "{\"intent\":\"bad\",\"secret\":\"synthetic-test-secret\"}", token, created.response.getFirst("ETag"));
            assertEquals(403, malformed.code);
            assertFalse(malformed.body().contains("synthetic-test-secret"));
            String prior = System.getProperty("karabakom.ai.grants");
            try {
                Path grants = Files.writeString(custody.resolve("grants"),
                        "custom https://test.example/v1 small private 10.1.2.3 " + "a".repeat(64)
                                + " small bearer max_tokens");
                System.setProperty("karabakom.ai.grants", grants.toString());
                String current = created.response.getFirst("ETag");
                for (String secretValue : new String[]{"synthetic-alpha", "synthetic-beta"}) {
                    var challenge = ai(handler, "POST", path + "/credential-intent", "{}", token, current);
                    assertEquals(200, challenge.code);
                    assertFalse(challenge.body().contains("grant"));
                    String intent = JsonParser.parseString(challenge.body()).getAsJsonObject().get("intent").getAsString();
                    String request = "{\"intent\":\"" + intent + "\",\"secret\":\"" + secretValue + "\"}";
                    var result = ai(handler, "PUT", path + "/credential", request, token, current);
                    assertEquals(204, result.code);
                    assertEquals("", result.body());
                    assertEquals(403, ai(handler, "PUT", path + "/credential", request, token, current).code);
                    current = result.response.getFirst("ETag");
                    var detail = ai(handler, "GET", path, null, token, null);
                    assertTrue(detail.body().contains("\"credentialPresent\":true"));
                    assertFalse(detail.body().contains(secretValue));
                    var audit = ai(handler, "GET", base + "/audit?limit=100", null, token, null);
                    assertEquals(200, audit.code);
                    assertTrue(audit.body().contains("\"operation\":\"credential\""));
                    assertFalse(audit.body().contains(secretValue));
                }
                assertEquals(204, ai(handler, "DELETE", path + "/credential", null, token, current).code);
                assertTrue(ai(handler, "GET", path, null, token, null).body().contains("\"credentialPresent\":false"));
            } finally {
                if (prior == null) System.clearProperty("karabakom.ai.grants");
                else System.setProperty("karabakom.ai.grants", prior);
            }
            assertFalse(ai(handler, "GET", base + "/audit", null, token, null).body().contains("synthetic-test-secret"));
            assertEquals(204, call(handler, "POST", "/api/v1/admin/logout", null, token).code);
            assertEquals(401, ai(handler, "GET", path, null, token, null).code);
        }
    }

    private static void assertAiIsolation(AdministrativeHttp handler, String base, String token) throws Exception {
        String target = "/" + UUID.randomUUID();
        for (String route : new String[]{"GET ", "POST ", "GET /usage", "PUT /usage", "GET /presets", "GET /capabilities",
                "GET /presets/custom/fields", "GET /audit", "PUT /activation", "GET #", "PATCH #",
                "DELETE #", "POST #/duplicate", "PUT #/credential", "DELETE #/credential",
                "POST #/credential-intent", "POST #/connection", "POST #/models", "POST #/inference"}) {
            String[] parts = route.split(" ", -1);
            var denied = ai(handler, parts[0], base + parts[1].replace("#", target), "invalid", token, null);
            assertEquals(401, denied.code);
            assertFalse(denied.body().contains("credential"));
        }
    }

    private static Fake ai(AdministrativeHttp handler, String method, String path, String body,
                           String token, String etag) throws Exception {
        var request = new Fake(method, path, body);
        request.request.set("Host", "admin.example");
        request.request.set("Content-Type", "application/json");
        if (token != null) request.request.set("Authorization", "Bearer " + token);
        if (etag != null) request.request.set("If-Match", etag);
        handler.handle(request);
        return request;
    }

    private static String humanToken(RSAKey key) throws Exception {
        var now = java.time.Instant.now();
        var jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256)
                .type(new JOSEObjectType("at+jwt")).keyID(key.getKeyID()).build(),
                new JWTClaimsSet.Builder().issuer("https://issuer.example").audience("test")
                        .subject("person-one").claim("client_id", "studio-web").claim("azp", "studio-web")
                        .claim("gty", "authorization_code").claim("scope", "openid registry:read")
                        .issueTime(Date.from(now)).expirationTime(Date.from(now.plusSeconds(600))).build());
        jwt.sign(new RSASSASigner(key));
        return jwt.serialize();
    }

    @Test void usersAndRolesRoutesEnforceSessionVersionsAndSeparatedAssignments() throws Exception {
        protectDirectory();
        Files.writeString(directory.resolve("karabakom.yaml"), """
                karabakom:
                  setup: {version: 1}
                  persistence: {version: 1, type: tdb2, directory: db}
                  administration: {version: 1, bootstrap: true, verifier-file: admin-verifier.json, web-origin: 'https://admin.example'}
                """);
        var installation = new Installation(directory);
        installation.apply();
        LocalAdministrator.initialize(directory);
        String secret = LocalAdministrator.takeSecret(directory).strip();
        var policy = new AdminPolicy(true, "admin-verifier.json", Optional.of("https://admin.example"));
        var ticks = new java.util.concurrent.atomic.AtomicLong();
        String id;
        String legacyId;
        try (var store = (Tdb2KnowledgeStore) Tdb2KnowledgeStore.create(installation);
                var handler = new AdministrativeHttp(new LocalAdministrator(directory, policy), policy,
                        ticks::get, directory, store)) {
            var migratedPolicy = new ProviderPolicy("https://issuer.example", "audience", 0,
                    directory.resolve("keys.json"), java.util.Map.of(), java.util.Map.of(), Optional.empty(),
                    java.util.Map.of(), java.util.Map.of(), Optional.of("studio-web"), Optional.empty(),
                    java.util.Set.of("openid"), Optional.empty(),
                    java.util.Map.of("legacy", new ProviderPolicy.Operator(java.util.Set.of("registry:read"),
                            java.util.Set.of("urn:test:legacy"))), java.util.Map.of(), java.util.Map.of());
            assertEquals(1, store.migrateHumanGrants(migratedPolicy));
            var legacy = store.humanUser("https://issuer.example", "legacy").orElseThrow();
            legacyId = legacy.id().toString();
            var user = store.registerHuman("https://issuer.example", "alice", "Alice", null, java.time.Instant.now());
            id = user.id().toString();
            assertEquals(401, call(handler, "GET", "/api/v1/admin/users", null, "ordinary-oidc-token").code);
            assertEquals(401, call(handler, "GET", "/api/v1/admin/roles", null, "machine-token").code);
            String token = JsonParser.parseString(call(handler, "POST", "/api/v1/admin/login", secret, null).body())
                    .getAsJsonObject().get("session").getAsString();
            assertTrue(handler.validApplicationSession(token));
            var application = new Fake("GET", "/api/v1/registry/registrations", null);
            application.request.set("Authorization", "Bearer " + token);
            assertEquals(token, handler.applicationSession(application, true));
            assertNull(handler.applicationSession(new Fake("GET", "/api/v1/registry/registrations", null), true));
            assertEquals(200, call(handler, "GET", "/api/v1/admin/roles", null, token).code);
            var list = JsonParser.parseString(call(handler, "GET", "/api/v1/admin/users?limit=1&search=alice", null, token).body())
                    .getAsJsonObject();
            assertEquals(1, list.get("total").getAsInt());
            assertEquals(id, list.getAsJsonArray("users").get(0).getAsJsonObject().get("id").getAsString());
            assertEquals(0, JsonParser.parseString(call(handler, "GET",
                    "/api/v1/admin/users?offset=1&limit=1&search=alice", null, token).body())
                    .getAsJsonObject().getAsJsonArray("users").size());
            assertEquals(200, call(handler, "GET", "/api/v1/admin/users/" + id, null, token).code);
            assertEquals(java.util.Set.of("registry:read"), legacy.directPermissions());
            assertEquals(200, callJson(handler, "PATCH", "/api/v1/admin/users/" + legacy.id(),
                    "{\"version\":0,\"roles\":[\"SEMANTIC_STEWARD\"]}", token).code);
            var legacyDetail = JsonParser.parseString(call(handler, "GET",
                    "/api/v1/admin/users/" + legacy.id(), null, token).body()).getAsJsonObject();
            assertEquals(0, legacyDetail.getAsJsonArray("registryResources").size());
            assertEquals("urn:test:legacy", legacyDetail.getAsJsonArray("legacyRegistryResources")
                    .get(0).getAsString());
            assertEquals("NOT_EVALUATED_NO_TOKEN", legacyDetail.get("signedTokenScopes").getAsString());
            assertEquals(java.util.Set.of("urn:test:legacy"), store.humanUser("https://issuer.example", "legacy")
                    .orElseThrow().registryResources());
            assertEquals(200, callJson(handler, "PATCH", "/api/v1/admin/users/" + legacy.id(),
                    "{\"version\":1,\"revokeDirectPermissions\":[\"registry:read\"]}", token).code);
            assertTrue(store.humanUser("https://issuer.example", "legacy").orElseThrow().directPermissions().isEmpty());
            var browserLogin = new Fake("POST", "/api/v1/admin/login", secret);
            browserLogin.request.set("Content-Type", "text/plain");
            browserLogin.request.set("Host", "admin.example");
            browserLogin.request.set("Origin", "https://admin.example");
            handler.handle(browserLogin);
            assertEquals(204, browserLogin.code);
            String cookie = browserLogin.response.getFirst("Set-Cookie").split(";", 2)[0];
            var noCsrf = new Fake("PATCH", "/api/v1/admin/users/" + id, "{\"version\":0,\"disabled\":true}");
            noCsrf.request.set("Content-Type", "application/json");
            noCsrf.request.set("Host", "admin.example");
            noCsrf.request.set("Origin", "https://admin.example");
            noCsrf.request.set("Cookie", cookie);
            handler.handle(noCsrf);
            assertEquals(401, noCsrf.code);
            var wrongOrigin = new Fake("GET", "/api/v1/admin/users", null);
            wrongOrigin.request.set("Host", "evil.example");
            wrongOrigin.request.set("Cookie", cookie);
            handler.handle(wrongOrigin);
            assertEquals(401, wrongOrigin.code);
            String change = "{\"version\":0,\"roles\":[\"REGISTRY_OPERATOR\",\"SEMANTIC_CONSUMER\"],"
                    + "\"discoveryResources\":[\"urn:test:asset\"]}";
            assertEquals(400, callJson(handler, "PATCH", "/api/v1/admin/users/" + id,
                    "{\"version\":0,\"registryResources\":[\"urn:test:asset\"]}", token).code);
            assertEquals(200, callJson(handler, "PATCH", "/api/v1/admin/users/" + id, change, token).code);
            assertEquals(409, callJson(handler, "PATCH", "/api/v1/admin/users/" + id, change, token).code);
            assertEquals(400, callJson(handler, "PATCH", "/api/v1/admin/users/" + id,
                    "{\"version\":1,\"roles\":[\"ALL\"]}", token).code);
            assertEquals(400, callJson(handler, "PATCH", "/api/v1/admin/users/" + id, "{bad", token).code);
            assertEquals(403, callJson(handler, "PATCH", "/api/v1/admin/users/00000000-0000-0000-0000-000000000001",
                    "{\"version\":0,\"disabled\":true}", token).code);
            assertEquals(200, callJson(handler, "PATCH", "/api/v1/admin/users/" + id,
                    "{\"version\":1,\"disabled\":true}", token).code);
            assertEquals("DISABLED", store.humanUser("https://issuer.example", "alice").orElseThrow().state());
            assertEquals(1, JsonParser.parseString(call(handler, "GET",
                    "/api/v1/admin/users?state=DISABLED", null, token).body())
                    .getAsJsonObject().get("total").getAsInt());
            assertEquals(200, callJson(handler, "PATCH", "/api/v1/admin/users/" + id,
                    "{\"version\":2,\"disabled\":false,\"roles\":[]}", token).code);
            assertEquals("PENDING", store.humanUser("https://issuer.example", "alice").orElseThrow().state());
            ticks.addAndGet(java.util.concurrent.TimeUnit.MINUTES.toNanos(15));
            assertFalse(handler.validApplicationSession(token));
            assertEquals(401, call(handler, "GET", "/api/v1/admin/users", null, token).code);
        }
        try (var reopened = (Tdb2KnowledgeStore) Tdb2KnowledgeStore.open(installation)) {
            assertEquals(3, reopened.humanUser("https://issuer.example", "alice").orElseThrow().version());
            var field = Tdb2KnowledgeStore.class.getDeclaredField("dataset");
            field.setAccessible(true);
            var dataset = (org.apache.jena.query.Dataset) field.get(reopened);
            dataset.begin(org.apache.jena.query.ReadWrite.READ);
            try {
                var audit = dataset.getNamedModel("urn:karabakom:storage:human-authorization-audit");
                assertEquals(5, audit.size());
                var events = audit.listStatements();
                try {
                    while (events.hasNext()) {
                        var event = JsonParser.parseString(events.next().getString()).getAsJsonObject();
                        assertEquals("local-administrator", event.get("actor").getAsString());
                        assertEquals("COMMITTED", event.get("outcome").getAsString());
                        assertTrue(java.util.Set.of(id, legacyId).contains(
                                event.get("account").getAsString()));
                        assertTrue(event.has("previous"));
                        assertTrue(event.has("current"));
                        assertTrue(event.has("correlation"));
                        assertTrue(event.has("timestamp"));
                        assertEquals(event.getAsJsonObject("previous").get("version").getAsLong() + 1,
                                event.getAsJsonObject("current").get("version").getAsLong());
                    }
                } finally { events.close(); }
            } finally { dataset.end(); }
        }
    }

    @Test void identityProviderApiRequiresAdminAndStagesValidatedBootstrap() throws Exception {
        protectDirectory();
        Files.writeString(directory.resolve("karabakom.yaml"), """
                karabakom:
                  setup: {version: 1}
                  administration: {version: 1, bootstrap: true, verifier-file: admin-verifier.json, oidc-test-hosts: [idp.example.test]}
                """);
        new Installation(directory).apply();
        LocalAdministrator.initialize(directory);
        String secret = LocalAdministrator.takeSecret(directory).strip();
        var policy = new AdminPolicy(true, "admin-verifier.json", Optional.empty(), java.util.Set.of("idp.example.test"));
        try (var handler = new AdministrativeHttp(new LocalAdministrator(directory, policy), policy, directory)) {
            assertEquals(401, call(handler, "GET", "/api/v1/admin/identity-provider", null, null).code);
            assertEquals(401, call(handler, "GET", "/api/v1/admin/identity-provider", null, "machine-token").code);
            String token = JsonParser.parseString(call(handler, "POST", "/api/v1/admin/login", secret, null).body())
                    .getAsJsonObject().get("session").getAsString();
            assertEquals(400, callJson(handler, "POST", "/api/v1/admin/identity-provider/test",
                    "{\"candidate\":42}", token).code);
            var state = JsonParser.parseString(call(handler, "GET", "/api/v1/admin/identity-provider", null, token).body())
                    .getAsJsonObject();
            assertTrue(state.get("bootstrap").getAsBoolean());
            assertFalse(state.has("runtime"));
            String revision = state.get("revision").getAsString();
            var key = new RSAKeyGenerator(2048).keyID("first").algorithm(JWSAlgorithm.RS256)
                    .keyUse(KeyUse.SIGNATURE).generate();
            var importBody = new com.google.gson.JsonObject();
            importBody.addProperty("revision", revision);
            importBody.addProperty("publicJwks", new JWKSet(key).toString(false));
            assertEquals(400, callJson(handler, "POST", "/api/v1/admin/identity-provider/keys",
                    importBody.toString(), token).code);
            importBody.addProperty("publicJwks", new JWKSet(key.toPublicJWK()).toString());
            assertEquals(200, callJson(handler, "POST", "/api/v1/admin/identity-provider/keys",
                    importBody.toString(), token).code);
            importBody.addProperty("publicJwks", new JWKSet(key).toString(false));
            assertEquals(409, callJson(handler, "POST", "/api/v1/admin/identity-provider/keys",
                    importBody.toString(), token).code);
            revision = JsonParser.parseString(call(handler, "GET", "/api/v1/admin/identity-provider", null, token).body())
                    .getAsJsonObject().get("revision").getAsString();
            var candidate = new com.google.gson.JsonObject();
            candidate.addProperty("providerName", "");
            candidate.addProperty("issuer", "https://idp.example.test/realm");
            candidate.addProperty("audience", "karabakom");
            candidate.addProperty("webClient", "studio-web");
            candidate.addProperty("desktopClient", "studio-desktop");
            candidate.addProperty("jwksFile", "public-keys.json");
            var scopes = new com.google.gson.JsonArray(); scopes.add("openid");
            candidate.add("requiredScopes", scopes);
            var request = new com.google.gson.JsonObject();
            request.add("candidate", candidate);
            request.addProperty("revision", revision);
            var test = JsonParser.parseString(callJson(handler, "POST", "/api/v1/admin/identity-provider/test",
                    request.toString(), token).body()).getAsJsonObject();
            assertEquals("failed", test.getAsJsonObject("discovery").get("status").getAsString());
            assertEquals("passed", test.getAsJsonObject("verificationKeys").get("status").getAsString());
            assertEquals("notVerified", test.getAsJsonObject("tokenProfile").get("status").getAsString());
            assertEquals(200, callJson(handler, "POST", "/api/v1/admin/identity-provider/save",
                    request.toString(), token).code);
            assertEquals(409, callJson(handler, "POST", "/api/v1/admin/identity-provider/save",
                    request.toString().replace(revision, "0".repeat(64)), token).code);
            assertTrue(Files.exists(directory.resolve("karabakom.pending.yaml")));
            assertFalse(Files.exists(directory.resolve("public-keys.json")));
            assertThrows(IOException.class, () -> IdentityProviderActivation.main(new String[]{directory.toString()}));
            assertTrue(Files.exists(directory.resolve("karabakom.pending-jwks.json")));
            assertFalse(Files.exists(directory.resolve("public-keys.json")));
        }
        var blocked = assertThrows(IllegalArgumentException.class,
                () -> IdentityProviderActivation.main(new String[]{directory.toString(),"--mcp"}));
        for (String code : java.util.List.of("RUNTIME_DISABLED","DISCOVERY_DISABLED","TDB2_NOT_CONFIGURED"))
            assertTrue(blocked.getMessage().contains(code));
        assertTrue(Files.exists(directory.resolve("karabakom.pending-jwks.json")));
        assertFalse(Files.exists(directory.resolve("public-keys.json")));
        assertTrue(Files.readString(directory.resolve("karabakom.yaml")).contains("bootstrap: true"));
        IdentityProviderActivation.main(new String[]{directory.toString()});
        assertTrue(Files.exists(directory.resolve("public-keys.json")));
        assertFalse(Files.exists(directory.resolve("karabakom.pending.yaml")));
        assertFalse(Files.exists(directory.resolve("karabakom.pending-jwks.json")));
        assertTrue(Files.readString(directory.resolve("karabakom.yaml")).contains("bootstrap: false"));
        assertNotNull(new Installation(directory).verify());
    }

    @Test void agentBootstrapOnlyPublishesConfiguredTransports() throws Exception {
        String path = "/.well-known/karabakom";
        var rest = new AgentBootstrapHttp(null);
        var get = new Fake("GET", path, null);
        get.request.set("Host", "unexpected.invalid");
        rest.handle(get);
        assertEquals(200, get.code);
        assertEquals("no-store", get.response.getFirst("Cache-Control"));
        var index = JsonParser.parseString(get.body()).getAsJsonObject();
        assertEquals(Set.of("version", "authentication", "rest", "instructions"), index.keySet());
        assertEquals("1", index.get("version").getAsString());
        assertEquals("/api/v1/auth/configuration", index.get("authentication").getAsString());
        assertEquals("/api/v1/discovery/choices", index.getAsJsonObject("rest").get("choices").getAsString());
        assertEquals("/api/v1/discovery/search", index.getAsJsonObject("rest").get("search").getAsString());
        assertFalse(get.body().contains("unexpected.invalid"));
        var combined = new Fake("GET", path, null);
        String resource = "https://agent.example:8553/custom";
        new AgentBootstrapHttp(URI.create(resource)).handle(combined);
        index.addProperty("mcp", resource);
        assertEquals(index, JsonParser.parseString(combined.body()));
        for (String suffix : new String[]{"/", "?debug", "/extra", ""}) {
            var denied = new Fake(suffix.isEmpty() ? "POST" : "GET", path + suffix, null);
            rest.handle(denied);
            assertEquals(404, denied.code);
        }
    }

    @Test void publicBootstrapConfigurationIsMinimalAndReadOnly() throws Exception {
        var handler = new AuthenticationConfigurationHttp(null);
        var request = new Fake("GET", "/api/v1/auth/configuration", null);
        handler.handle(request);
        assertEquals(200, request.code);
        assertEquals("{\"bootstrap\":true}", request.body());
        assertEquals("no-store", request.response.getFirst("Cache-Control"));
        var rejected = new Fake("POST", "/api/v1/auth/configuration", null);
        handler.handle(rejected);
        assertEquals(404, rejected.code);
    }

    @Test void studioAssetsServeOnlyContainedKnownFilesOverHttps() throws Exception {
        Files.writeString(directory.resolve("index.html"), "studio document");
        Files.writeString(directory.resolve("auth.html"), "callback document");
        var handler = new StudioAssetsHttp(directory.toRealPath());
        var document = new Fake("GET", "/studio/", null);
        handler.handle(document);
        assertEquals(200, document.code);
        assertEquals("studio document", document.body());
        assertEquals("no-store", document.response.getFirst("Cache-Control"));
        var callback = new Fake("GET", "/studio/auth.html?code=secret&state=opaque", null);
        handler.handle(callback);
        assertEquals(200, callback.code);
        assertEquals("callback document", callback.body());
        for (String path : new String[]{"/studio/../karabakom.yaml", "/studio/%2e%2e/karabakom.yaml",
                "/studio/.hidden", "/studio/missing.js"}) {
            var rejected = new Fake("GET", path, null);
            handler.handle(rejected);
            assertEquals(404, rejected.code, path);
        }
    }

    @Test void desktopSessionRateLimitRotationAndLogout() throws Exception {
        protectDirectory();
        Files.writeString(directory.resolve("karabakom.yaml"), """
                karabakom:
                  setup: {version: 1}
                  administration: {version: 1, bootstrap: true, verifier-file: admin-verifier.json}
                """);
        LocalAdministrator.initialize(directory);
        String secret = LocalAdministrator.takeSecret(directory).strip();
        var admin = new LocalAdministrator(directory, new AdminPolicy(true, "admin-verifier.json", Optional.empty()));
        try (var handler = new AdministrativeHttp(admin, new AdminPolicy(true, "admin-verifier.json", Optional.empty()))) {
            var bad = call(handler, "POST", "/api/v1/admin/login", "invalid", null);
            assertEquals(401, bad.code);
            var login = callJson(handler, "POST", "/api/v1/admin/login", "{\"secret\":\"" + secret + "\"}", null);
            assertEquals(200, login.code);
            String token = JsonParser.parseString(login.body()).getAsJsonObject().get("session").getAsString();
            assertEquals(43, token.length());
            var sessions = AdministrativeHttp.class.getDeclaredField("sessions");
            sessions.setAccessible(true);
            var stored = (java.util.Map<?,?>) sessions.get(handler);
            assertFalse(stored.containsKey(token));
            assertTrue(stored.keySet().stream().allMatch(key -> key.toString().matches("[a-f0-9]{64}")));
            assertEquals(200, call(handler, "GET", "/api/v1/admin/status", null, token).code);
            assertEquals(404, call(handler, "GET", "/api/v1/admin/registrations", null, token).code);
            assertEquals(401, call(handler, "GET", "/api/v1/admin/status", null, "invalid").code);
            assertEquals(400, callJson(handler, "POST", "/api/v1/admin/rotate",
                    "{\"currentSecret\":\"" + secret + "\",\"extra\":true}", token).code);
            assertEquals(204, callJson(handler, "POST", "/api/v1/admin/rotate",
                    "{\"currentSecret\":\"" + secret + "\"}", token).code);
            assertEquals(401, call(handler, "GET", "/api/v1/admin/status", null, token).code);
            String rotated = LocalAdministrator.takeSecret(directory).strip();
            assertEquals(401, call(handler, "POST", "/api/v1/admin/login", secret, null).code);
            String next = JsonParser.parseString(call(handler, "POST", "/api/v1/admin/login", rotated, null).body())
                    .getAsJsonObject().get("session").getAsString();
            assertEquals(204, call(handler, "POST", "/api/v1/admin/logout", null, next).code);
            assertEquals(401, call(handler, "GET", "/api/v1/admin/status", null, next).code);
            for (int i = 0; i < 7; i++) call(handler, "POST", "/api/v1/admin/login", "invalid", null);
            assertEquals(429, call(handler, "POST", "/api/v1/admin/login", rotated, null).code);
        }
    }

    @Test void webCookieRequiresOriginAndCsrfAndRestartDropsSession() throws Exception {
        protectDirectory();
        Files.writeString(directory.resolve("karabakom.yaml"), """
                karabakom:
                  setup: {version: 1}
                  administration: {version: 1, bootstrap: true, verifier-file: admin-verifier.json, web-origin: 'https://admin.example'}
                """);
        LocalAdministrator.initialize(directory);
        String secret = LocalAdministrator.takeSecret(directory).strip();
        var policy = new AdminPolicy(true, "admin-verifier.json", Optional.of("https://admin.example"));
        var credential = new LocalAdministrator(directory, policy);
        String cookie;
        try (var handler = new AdministrativeHttp(credential, policy, directory)) {
            var rejected = new Fake("POST", "/api/v1/admin/login", secret);
            rejected.request.set("Content-Type", "text/plain");
            rejected.request.set("Origin", "https://evil.example");
            rejected.request.set("Host", "admin.example");
            handler.handle(rejected);
            assertEquals(403, rejected.code);
            var login = new Fake("POST", "/api/v1/admin/login", secret);
            login.request.set("Content-Type", "text/plain");
            login.request.set("Origin", "https://admin.example");
            login.request.set("Host", "admin.example");
            handler.handle(login);
            assertEquals(204, login.code);
            cookie = login.response.getFirst("Set-Cookie").split(";", 2)[0];
            assertTrue(login.response.getFirst("Set-Cookie").contains("HttpOnly; SameSite=Strict"));
            var applicationPoll = new Fake("POST", "/api/v1/registry/providers/lease-status", "{}");
            applicationPoll.request.set("Host", "admin.example");
            applicationPoll.request.set("Origin", "https://admin.example");
            applicationPoll.request.set("Cookie", cookie);
            assertNull(handler.applicationSession(applicationPoll, false));
            applicationPoll.request.set("X-CSRF-Token", login.response.getFirst("X-CSRF-Token"));
            assertNotNull(handler.applicationSession(applicationPoll, false));
            applicationPoll.request.set("Origin", "https://evil.example");
            assertNull(handler.applicationSession(applicationPoll, false));
            applicationPoll.request.set("Origin", "https://admin.example");
            applicationPoll.request.set("Host", "evil.example");
            assertNull(handler.applicationSession(applicationPoll, false));
            var noCsrf = new Fake("POST", "/api/v1/admin/logout", null);
            noCsrf.request.set("Host", "admin.example");
            noCsrf.request.set("Origin", "https://admin.example");
            noCsrf.request.set("Cookie", cookie);
            handler.handle(noCsrf);
            assertEquals(401, noCsrf.code);
            var idpNoCsrf = new Fake("POST", "/api/v1/admin/identity-provider/test", "{}");
            idpNoCsrf.request.set("Host", "admin.example");
            idpNoCsrf.request.set("Origin", "https://admin.example");
            idpNoCsrf.request.set("Cookie", cookie);
            handler.handle(idpNoCsrf);
            assertEquals(401, idpNoCsrf.code);
            var idpWrongOrigin = new Fake("GET", "/api/v1/admin/identity-provider", null);
            idpWrongOrigin.request.set("Host", "evil.example");
            idpWrongOrigin.request.set("Cookie", cookie);
            handler.handle(idpWrongOrigin);
            assertEquals(401, idpWrongOrigin.code);
            var logout = new Fake("POST", "/api/v1/admin/logout", null);
            logout.request.set("Host", "admin.example");
            logout.request.set("Origin", "https://admin.example");
            logout.request.set("Cookie", cookie);
            logout.request.set("X-CSRF-Token", login.response.getFirst("X-CSRF-Token"));
            handler.handle(logout);
            assertEquals(204, logout.code);
        }
        try (var restarted = new AdministrativeHttp(credential, policy)) {
            var old = new Fake("GET", "/api/v1/admin/status", null);
            old.request.set("Host", "admin.example");
            old.request.set("Cookie", cookie);
            restarted.handle(old);
            assertEquals(401, old.code);
        }
    }

    @Test void idleAndAbsoluteExpiryRejectSessions() throws Exception {
        protectDirectory();
        Files.writeString(directory.resolve("karabakom.yaml"), """
                karabakom:
                  setup: {version: 1}
                  administration: {version: 1, bootstrap: true, verifier-file: admin-verifier.json}
                """);
        LocalAdministrator.initialize(directory);
        String secret = LocalAdministrator.takeSecret(directory).strip();
        var policy = new AdminPolicy(true, "admin-verifier.json", Optional.empty());
        var ticks = new java.util.concurrent.atomic.AtomicLong();
        try (var handler = new AdministrativeHttp(new LocalAdministrator(directory, policy), policy, ticks::get)) {
            String idle = JsonParser.parseString(call(handler, "POST", "/api/v1/admin/login", secret, null).body())
                    .getAsJsonObject().get("session").getAsString();
            ticks.addAndGet(java.util.concurrent.TimeUnit.MINUTES.toNanos(15));
            assertEquals(401, call(handler, "GET", "/api/v1/admin/status", null, idle).code);
            String passive = JsonParser.parseString(call(handler, "POST", "/api/v1/admin/login", secret, null).body())
                    .getAsJsonObject().get("session").getAsString();
            var applicationPoll = new Fake("POST", "/api/v1/registry/providers/lease-status", "{}");
            applicationPoll.request.set("Authorization", "Bearer " + passive);
            for (int poll = 1; poll < 30; poll++) {
                ticks.addAndGet(java.util.concurrent.TimeUnit.SECONDS.toNanos(30));
                assertEquals(passive, handler.applicationSession(applicationPoll, false));
                assertTrue(handler.validApplicationSession(passive));
            }
            assertEquals(204, call(handler, "GET", "/api/v1/admin/check", null, passive).code);
            ticks.addAndGet(java.util.concurrent.TimeUnit.SECONDS.toNanos(30));
            assertNull(handler.applicationSession(applicationPoll, false));
            assertEquals(401, call(handler, "GET", "/api/v1/admin/check", null, passive).code);
            ticks.addAndGet(java.util.concurrent.TimeUnit.MINUTES.toNanos(1));
            String absolute = JsonParser.parseString(call(handler, "POST", "/api/v1/admin/login", secret, null).body())
                    .getAsJsonObject().get("session").getAsString();
            for (int i = 0; i < 4; i++) {
                ticks.addAndGet(java.util.concurrent.TimeUnit.MINUTES.toNanos(14));
                assertEquals(200, call(handler, "GET", "/api/v1/admin/status", null, absolute).code);
            }
            ticks.addAndGet(java.util.concurrent.TimeUnit.MINUTES.toNanos(4));
            assertEquals(401, call(handler, "GET", "/api/v1/admin/status", null, absolute).code);
        }
    }

    private static Fake call(AdministrativeHttp handler, String method, String path, String body, String token) throws Exception {
        var exchange = new Fake(method, path, body);
        if (body != null) exchange.request.set("Content-Type", "text/plain");
        if (token != null) exchange.request.set("Authorization", "Bearer " + token);
        handler.handle(exchange);
        return exchange;
    }

    private static Fake callJson(AdministrativeHttp handler, String method, String path, String body, String token) throws Exception {
        var exchange = new Fake(method, path, body);
        exchange.request.set("Content-Type", "application/json; charset=utf-8");
        if (token != null) exchange.request.set("Authorization", "Bearer " + token);
        handler.handle(exchange);
        return exchange;
    }

    private void protectDirectory() throws Exception {
        var posix = Files.getFileAttributeView(directory, java.nio.file.attribute.PosixFileAttributeView.class);
        if (posix != null) Files.setPosixFilePermissions(directory, java.nio.file.attribute.PosixFilePermissions.fromString("rwx------"));
        else {
            var acl = Files.getFileAttributeView(directory, java.nio.file.attribute.AclFileAttributeView.class);
            var entry = java.nio.file.attribute.AclEntry.newBuilder().setType(java.nio.file.attribute.AclEntryType.ALLOW)
                    .setPrincipal(acl.getOwner()).setPermissions(java.nio.file.attribute.AclEntryPermission.values()).build();
            acl.setAcl(java.util.List.of(entry));
        }
    }

    private static final class Fake extends HttpsExchange {
        final Headers request = new Headers(), response = new Headers();
        final String method;
        final URI uri;
        InputStream input;
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        int code;
        Fake(String method, String path, String body) {
            this.method = method; this.uri = URI.create(path);
            input = new ByteArrayInputStream(body == null ? new byte[0] : body.getBytes(StandardCharsets.US_ASCII));
        }
        String body() { return output.toString(StandardCharsets.UTF_8); }
        @Override public SSLSession getSSLSession() { return null; }
        @Override public Headers getRequestHeaders() { return request; }
        @Override public Headers getResponseHeaders() { return response; }
        @Override public URI getRequestURI() { return uri; }
        @Override public String getRequestMethod() { return method; }
        @Override public HttpContext getHttpContext() { return null; }
        @Override public void close() {}
        @Override public InputStream getRequestBody() { return input; }
        @Override public OutputStream getResponseBody() { return output; }
        @Override public void sendResponseHeaders(int code, long length) { this.code = code; }
        @Override public InetSocketAddress getRemoteAddress() { return null; }
        @Override public int getResponseCode() { return code; }
        @Override public InetSocketAddress getLocalAddress() { return null; }
        @Override public String getProtocol() { return "HTTP/1.1"; }
        @Override public Object getAttribute(String key) { return null; }
        @Override public void setAttribute(String key, Object value) {}
        @Override public void setStreams(InputStream input, OutputStream output) { this.input = input; }
        @Override public HttpPrincipal getPrincipal() { return null; }
    }
}
