// SPDX-License-Identifier: Apache-2.0
package org.karabakom.integration;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.*;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.karabakom.persistence.*;
import org.karabakom.security.ResourceServer;
import org.karabakom.setup.Installation;
import static org.junit.jupiter.api.Assertions.*;
import static org.karabakom.integration.SemanticMappingManifest.*;

/** Exercises actual edition-scoped declarations with signed local principals and immutable OpenAPI drafts. */
class MappingQualificationTest {
    @TempDir Path directory;

    @ParameterizedTest
    @CsvSource({
        "native,karabakom-capability,https://karabakom.org/karabakom/ontology/capability/Capability",
        "fibo,fibo,https://spec.edmcouncil.org/fibo/ontology/FBC/ProductsAndServices/ClientsAndAccounts/DepositAccount",
        "insurance,insurance,https://gov.tesseract.academy/def/insurance#InsuranceUndertaking",
        "combined,insurance,https://gov.tesseract.academy/def/insurance#InsuranceUndertaking",
        "iof,iof,https://spec.industrialontologies.org/ontology/construct/Customer"
    })
    void sourceToPrivateCandidate(String domain, String graph, String concept) throws Exception {
        String config = Files.readString(Path.of("../../config/security.example.yaml"))
                .replace("registration:submit","integration:write").replace("registration:read","integration:read");
        if (!domain.equals("native")) config = config.replace("setup: {version: 1}",
                "setup: {version: 1, ontologies: {" + (domain.equals("combined") ? "iof: {}, insurance" : domain) + ": {}}}");
        Path yaml = directory.resolve("karabakom.yaml");
        Files.writeString(yaml, config + "\n      consumers:\n        investigator:\n          enabled: true\n"
                + "          permissions: ['discovery:read']\n          resources: ['urn:fixture:native:read']\n  persistence: {version: 1, type: tdb2, directory: db}\n");
        var installation = new Installation(directory);
        installation.apply();
        var key = new RSAKeyGenerator(2048).keyID("test").algorithm(JWSAlgorithm.RS256).keyUse(KeyUse.SIGNATURE).generate();
        Files.writeString(directory.resolve("public-keys.json"),new JWKSet(key.toPublicJWK()).toString());
        var auth = ResourceServer.open(yaml, event -> {});
        var owner = WorkspaceTest.actor(auth,key,"native-client","integration:write integration:read");
        var reader = WorkspaceTest.actor(auth,key,"native-client","integration:read");
        var adapter = new OpenApiAdapter(true);
        var source = new ImportWorkspace.Source(id(domain),"mapping-fixture",
                new IntegrationAdapter.Format("openapi","application/json","3.2.0"),adapter.identity());
        var assignments = List.of(new ImportWorkspace.Assignment("native",source));
        String document = OpenApiAdapterTest.fixture("3.2.0",domain,OpenApiAdapterTest.SCHEMA)
                .replace("\"summary\":","\"x-karabakom\":[\"" + concept + "\"],\"summary\":");
        document = document.replace("\"paths\":", "\"components\":{\"securitySchemes\":{\"annotationDigests\":{\"type\":\"http\",\"scheme\":\"basic\"}}},\"paths\":")
                .replace("\"summary\":", "\"security\":[{\"annotationDigests\":[]}],\"summary\":");
        if (domain.equals("native")) {
            String parameter = "{\"name\":\"item\",\"in\":\"query\",\"schema\":{\"type\":\"string\"}}";
            document = document.replace("\"lines\"","\"parameters\"").replace("\"summary\":",
                    "\"parameters\":[" + parameter + "," + parameter + "],\"summary\":");
        }
        SemanticMappingManifest manifest;
        try (var store = Tdb2KnowledgeStore.create(installation)) {
            var ws = new ImportWorkspace((ImportStorage)store,auth,assignments,List.of(adapter));
            ws.create(owner,source);
            var grant = new AcquisitionGrant(source,java.net.URI.create("https://fixture.test/doc"),
                    Set.of(AcquisitionTest.fixtureAddress()),null,null);
            try (var acq = new SecureAcquisition(ws,List.of(grant),SecureAcquisition.Limits.defaults(),event -> {})) {
                var member = id("member");
                var supplied = acq.supplied(owner,source.id(),member,document.getBytes(StandardCharsets.UTF_8));
                var draft = ws.submitAcquired(owner,source,null,id("attempt"),"root",Map.of("root",member),Map.of("root",supplied));
                var snapshot = store.current();
                var path = List.of("operations",draft.result().candidate().operations().getFirst().key());
                var entry = new Entry(id("first"),new Selector(Target.CAPABILITY,path),Meaning.DENOTES,concept,
                        "urn:karabakom:graph:ontology:" + graph);
                manifest = new SemanticMappingManifest("1",id("series"),1,source.id(),draft.revision(),
                        draft.contentFingerprint(),snapshot.metadata().composition(),List.of(entry));
                var mappings = ws.mappings();
                assertEquals(SemanticMappingService.Origin.EXPLICIT,mappings.explicit(owner,manifest).origin());
                assertEquals(mappings.explicit(owner,manifest),mappings.read(reader,source.id(),manifest.id(),1));
                var translated = mappings.fromAnnotations(owner,source.id(),manifest.artifact(),id("extracted"),1,
                        manifest.composition(),List.of(new SemanticMappingService.Reference(concept,entry.edition())));
                assertEquals(entry.selector(),translated.manifest().entries().getFirst().selector());
                assertThrows(IllegalArgumentException.class,() -> mappings.fromAnnotations(owner,source.id(),
                        manifest.artifact(),id("missing-witness"),1,manifest.composition(),List.of()));
                var next = new SemanticMappingManifest("1",manifest.id(),2,source.id(),draft.revision(),manifest.content(),
                        manifest.composition(),manifest.entries());
                assertEquals(owner.client(),mappings.manual(owner,next).client());
                assertThrows(SecurityException.class,() -> mappings.manual(reader,next));
                assertThrows(IllegalStateException.class,() -> mappings.submit(owner,source.id(),"application/json",next.canonical()));
                assertEquals(3,mappings.alternatives(reader,source.id(),manifest.artifact(),entry.selector()).size());
                assertEquals("DUPLICATE_PROPOSAL",mappings.conflicts(reader,source.id(),manifest.artifact(),entry.selector()).getFirst().code());
                var submitted = new SemanticMappingManifest("1",id("authored"),1,source.id(),draft.revision(),manifest.content(),
                        manifest.composition(),manifest.entries());
                assertEquals(SemanticMappingService.Origin.MANIFEST,
                        mappings.submit(owner,source.id(),"application/json",submitted.canonical()).origin());
                var unknown = new Entry(id("unknown"),entry.selector(),entry.meaning(),"urn:fixture:absent",entry.edition());
                assertThrows(IllegalArgumentException.class,() -> mappings.manual(owner,new SemanticMappingManifest("1",
                        id("invalid"),1,source.id(),draft.revision(),manifest.content(),manifest.composition(),List.of(unknown))));
                if (domain.equals("native")) {
                    var duplicate = new Entry(id("copy"),entry.selector(),entry.meaning(),entry.concept(),entry.edition());
                    var topic = new Entry(id("topic"),entry.selector(),Meaning.TOPIC,entry.concept(),entry.edition());
                    var other = new Entry(id("other"),entry.selector(),entry.meaning(),
                            "https://karabakom.org/karabakom/ontology/core/ResourceVersion","urn:karabakom:graph:ontology:karabakom-core");
                    var proposals = new SemanticMappingManifest("1",id("alternatives"),1,source.id(),draft.revision(),
                            manifest.content(),manifest.composition(),List.of(entry,duplicate,topic,other));
                    var findings = mappings.manual(owner,proposals).findings().stream().map(SemanticMappingService.Finding::code).toList();
                    assertTrue(findings.contains("ALTERNATIVE_MEANING"));
                    assertTrue(findings.contains("DUPLICATE_PROPOSAL"));
                    assertThrows(IllegalArgumentException.class,() -> mappings.explicit(owner,proposals));
                    for (String field : List.of("content","composition","edition","artifact","source","target","category")) {
                        var obj = com.google.gson.JsonParser.parseString(manifest.canonical()).getAsJsonObject();
                        obj.addProperty("id",id("rejected-" + field).toString());
                        var e = obj.getAsJsonArray("entries").get(0).getAsJsonObject();
                        switch (field) {
                            case "edition" -> e.addProperty("edition","urn:karabakom:graph:ontology:iof");
                            case "target" -> e.getAsJsonObject("selector").getAsJsonArray("path").set(1,
                                    new com.google.gson.JsonPrimitive("op-missing"));
                            case "category" -> e.addProperty("concept",
                                    "https://karabakom.org/karabakom/ontology/capability/hasParameter");
                            case "source" -> obj.addProperty("source",id("unrelated").toString());
                            default -> obj.addProperty(field,"0".repeat(64));
                        }
                        var failure = assertThrows(RuntimeException.class,
                                () -> mappings.submit(owner,source.id(),"application/json",obj.toString()));
                        String expected = switch (field) {
                            case "content" -> "CONTENT_MISMATCH";
                            case "composition" -> "COMPOSITION_MISMATCH";
                            case "edition" -> "CONCEPT_UNAVAILABLE";
                            case "artifact" -> "Workspace record unavailable";
                            case "source" -> "SOURCE_MISMATCH";
                            case "target" -> "UNRESOLVED_SELECTOR";
                            case "category" -> "CONCEPT_CATEGORY";
                            default -> throw new AssertionError(field);
                        };
                        if (Set.of("edition","target","category").contains(field)) {
                            var rejected = assertInstanceOf(SemanticMappingService.Rejected.class,failure);
                            assertEquals(List.of(entry.id()),rejected.diagnostic().entries());
                        }
                        assertEquals(expected,failure.getMessage());
                        assertThrows(NoSuchElementException.class,() -> mappings.read(reader,source.id(),id("rejected-" + field),1));
                    }
                    try (var view = store.view(snapshot.id(),true)) {
                        var answer = (org.karabakom.engine.query.AskQueryResult)view.sparql().execute(
                                "ASK { GRAPH <urn:karabakom:storage:import-v1> { ?s ?p ?o } }",
                                org.karabakom.engine.query.QueryScope.dataset(),org.karabakom.engine.query.QueryOptions.defaults());
                        assertFalse(answer.answer());
                    }
                    var runtimePolicy = new org.karabakom.setup.RuntimePolicy(true,90,30,10,5,16,32,64,8192,10,60);
                    var discoveryPolicy = new org.karabakom.setup.DiscoveryPolicy(true,4096,16,256,32,65536,1,2000);
                    try (var runtime = new org.karabakom.runtime.RuntimeRegistry((PublishedMembership)store,auth,Map.of(),runtimePolicy)) {
                        var discovery = new org.karabakom.discovery.DiscoveryService((PublishedDescription)store,auth,runtime,Map.of(),discoveryPolicy);
                        var search = new org.karabakom.discovery.DiscoveryService.Request(manifest.composition(),"urn:fixture:native:read",1);
                        var consumer = WorkspaceTest.actor(auth,key,"investigator","discovery:read");
                        var found = discovery.search(consumer,search,UUID.randomUUID());
                        assertEquals(snapshot.id(),found.snapshot());
                        assertTrue(found.compatible().isEmpty());
                    }
                    assertTrue(draft.result().diagnostics().stream().anyMatch(d -> d.code().equals("DUPLICATE_PARAMETER")));
                    var ambiguous = new Entry(id("ambiguous"),new Selector(Target.PARAMETER,List.of("operations",path.get(1),
                            "parameters","query/item")),Meaning.TOPIC,concept,entry.edition());
                    var ambiguousManifest = new SemanticMappingManifest("1",id("ambiguous"),1,source.id(),manifest.artifact(),
                            manifest.content(),manifest.composition(),List.of(ambiguous));
                    assertEquals("AMBIGUOUS_SELECTOR",assertThrows(SemanticMappingService.Rejected.class,
                            () -> mappings.manual(owner,ambiguousManifest)).diagnostic().code());
                    var propertyPath = new ArrayList<>(path);
                    propertyPath.addAll(List.of("responses","200","content","application/json","schema","properties","parameters"));
                    var property = new Entry(id("property"),new Selector(Target.PROPERTY,propertyPath),Meaning.DENOTES,
                            "https://karabakom.org/karabakom/ontology/capability/hasParameter",entry.edition());
                    var propertyProposal = new SemanticMappingManifest("1",id("property-series"),1,source.id(),manifest.artifact(),
                            manifest.content(),manifest.composition(),List.of(property));
                    assertEquals(propertyProposal,mappings.manual(owner,propertyProposal).manifest());
                    var storage = (ImportStorage)store;
                    var checks = new java.util.concurrent.atomic.AtomicInteger();
                    var actual = ws.owner(owner,ResourceServer.Operation.IMPORT_WRITE,source.id());
                    UUID denied = id("denied");
                    assertThrows(SecurityException.class,() -> storage.appendCandidate(() -> {
                        if (checks.incrementAndGet() == 2) throw new SecurityException("RESOURCE_DENIED");
                        return actual.get();
                    },source.id(),manifest.artifact(),denied,1,"synthetic"));
                    assertThrows(NoSuchElementException.class,() -> mappings.read(reader,source.id(),denied,1));
                    var changedId = id("changed");
                    var changed = acq.supplied(owner,source.id(),changedId,document.replace("List items","New list")
                            .getBytes(StandardCharsets.UTF_8));
                    var changedDraft = ws.submitAcquired(owner,source,manifest.artifact(),id("second-attempt"),"root",
                            Map.of("root",changedId),Map.of("root",changed));
                    assertNotEquals(manifest.artifact(),changedDraft.revision());
                    assertTrue(mappings.alternatives(reader,source.id(),changedDraft.revision(),entry.selector()).isEmpty());
                    assertEquals(manifest,mappings.read(reader,source.id(),manifest.id(),1).manifest());
                    var stranger = WorkspaceTest.actor(auth,key,"other-client","integration:read integration:write");
                    assertThrows(SecurityException.class,() -> mappings.read(stranger,source.id(),manifest.id(),1));
                    assertThrows(SecurityException.class,() -> mappings.manual(stranger,manifest));
                    assertThrows(SecurityException.class,() -> mappings.alternatives(stranger,source.id(),manifest.artifact(),entry.selector()));
                }
                assertEquals(snapshot.id(),store.current().id());
                Path examples = Path.of("target","mapping-examples");
                Files.createDirectories(examples);
                Files.writeString(examples.resolve(domain + ".json"),manifest.canonical()+"\n");
            }
        }
        if (domain.equals("native")) {
            Path archive = directory.resolve("mapping.nq");
            WorkspaceTest.transfer("export",directory.resolve("db"),archive,null);
            Path restored = Files.createDirectory(directory.resolve("restore"));
            String hash = OpenApiAdapter.fingerprint(Files.readAllBytes(archive));
            WorkspaceTest.transfer("restore",restored.resolve("db"),archive,hash);
            Files.copy(yaml,restored.resolve("karabakom.yaml"));
            Files.copy(directory.resolve("public-keys.json"),restored.resolve("public-keys.json"));
            var recovered = new Installation(restored);
            recovered.apply();
            try (var store = Tdb2KnowledgeStore.open(recovered)) {
                var ws = new ImportWorkspace((ImportStorage)store,auth,assignments,List.of(adapter));
                assertEquals(manifest.fingerprint(),ws.mappings().read(reader,source.id(),manifest.id(),1).fingerprint());
            }
        }
        try (var reopened = Tdb2KnowledgeStore.open(installation)) {
            var ws = new ImportWorkspace((ImportStorage)reopened,auth,assignments,List.of(adapter));
            assertEquals(manifest,ws.mappings().read(reader,source.id(),manifest.id(),1).manifest());
        }
    }

    private static UUID id(String name) { return UUID.nameUUIDFromBytes(name.getBytes(StandardCharsets.UTF_8)); }
}
