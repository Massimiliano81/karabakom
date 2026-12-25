// SPDX-License-Identifier: Apache-2.0
package org.karabakom.registry;

import java.net.URI;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.time.Instant;
import com.nimbusds.jwt.*;
import com.nimbusds.jose.*;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.*;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import org.karabakom.registration.*;
import org.karabakom.persistence.*;
import org.karabakom.security.ResourceServer;
import org.karabakom.security.ResourceServer.Operation;
import org.karabakom.setup.Installation;
import org.karabakom.provider.SemanticDescriptionBuilder;
import org.karabakom.integration.NormalizedTechnicalContract;
import org.karabakom.integration.ContractSource;
import org.karabakom.integration.IntegrationAdapter;
import static org.junit.jupiter.api.Assertions.*;

/** Drives the public registration and registry assembly with isolated installations
 * and process-local credentials. A second equivalent intake exercises stale approval
 * and no-op publication under separate decisions. */
public class RegistryTest {
    /** Test-only binding of the disposable gateway to the listener's store. */
    public interface Gateway {
        /** Return the installation owner to close before closing the store. */
        AutoCloseable bind(Tdb2KnowledgeStore store, SemanticRegistry registry) throws Exception;
    }
    private Gateway gateway;
    private Tdb2KnowledgeStore gatewayStore;
    // Optional synthetic load inputs for the standalone D34.1.J.A cost probe.
    RegistrationService.ManagementFactory syntheticCatalog;
    java.util.function.Consumer<Map<String,Runnable>> discoveryLoad;
    long simulatedDelay;

    /** Verify enterprise candidate sharing and uncalibrated Triage across gateway restart. */
    public static void gatewayRegistration(Path installation, Gateway gateway) throws Exception {
        var test = new RegistryTest();
        test.directory = installation;
        test.gateway = gateway;
        test.assistedRegistrationRestart("MCP");
    }

    private AutoCloseable bindGateway(RegistrationService service, SemanticRegistry registry) throws Exception {
        if (gateway == null) return () -> {};
        var owner = new java.util.concurrent.atomic.AtomicReference<Tdb2KnowledgeStore>();
        service.attach((RegistrationService.ManagementFactory)(security,store,owners) -> {
            owner.set((Tdb2KnowledgeStore)store);
            return registry;
        });
        gatewayStore = owner.get();
        return gateway.bind(gatewayStore,registry);
    }

    private static RSAKey testKey;

    @BeforeAll static void createSharedTestKey() throws Exception {
        testKey = new RSAKeyGenerator(2048).keyID("test")
                .algorithm(JWSAlgorithm.RS256).keyUse(KeyUse.SIGNATURE).generate();
    }

    /** Existing Registry fixtures use YAML human grants; project their exact
     * migrated content through the production verifier's required lookup. */
    private static ResourceServer configuredVerifier(Path yaml) throws java.io.IOException {
        return configuredVerifier(yaml, () -> true);
    }

    private static ResourceServer configuredVerifier(Path yaml, java.util.function.BooleanSupplier enabled)
            throws java.io.IOException {
        return configuredVerifier(yaml,enabled,() -> true,() -> true);
    }

    static ResourceServer configuredVerifier(Path yaml, java.util.function.BooleanSupplier enabled,
            java.util.function.BooleanSupplier approval, java.util.function.BooleanSupplier catalogVisible)
            throws java.io.IOException {
        var security = ResourceServer.open(yaml);
        var policy = org.karabakom.setup.ProviderPolicy.require(yaml);
        security.installHumanLookup(subject -> {
            if (!enabled.getAsBoolean()) return Optional.empty();
            var operator = policy.humanOperators().get(subject);
            var consumer = policy.humanConsumers().get(subject);
            var reviewer = policy.humanReviewers().get(subject);
            if (operator == null && consumer == null && reviewer == null) return Optional.empty();
            var permissions = new HashSet<String>();
            if (operator != null) permissions.addAll(operator.permissions());
            if (consumer != null && consumer.enabled()) permissions.addAll(consumer.permissions());
            if (reviewer != null && reviewer.enabled()) permissions.addAll(reviewer.permissions());
            var resources = new HashSet<String>();
            if (operator != null) resources.addAll(operator.resources());
            if (!approval.getAsBoolean()) permissions.remove("registry:approve");
            if (!catalogVisible.getAsBoolean()) resources.remove("urn:karabakom:catalog:standard-read");
            return Optional.of(new ResourceServer.HumanGrant(false, Set.of(), permissions,
                    resources,
                    consumer == null || !consumer.enabled() ? Set.of() : consumer.resources(),
                    reviewer == null || !reviewer.enabled() ? Map.of() : reviewer.revisions(),
                    consumer != null && consumer.enabled() && consumer.allowUnavailable(),
                    consumer == null || !consumer.enabled() ? null : consumer.organization(),
                    consumer == null || !consumer.enabled() ? null : consumer.category(),
                    consumer == null || !consumer.enabled() ? Set.of() : consumer.mappingReviewRevisions()));
        });
        return security;
    }
    @Test void generatedOwnerUsesExactAndMostSpecificSourceAssignments() {
        String source = "urn:fixture:source";
        String nested = source + ":published:inner";
        String pinned = nested + ":published:exact";
        var owners = Map.of(source,"outer",nested,"inner",pinned,"assigned");
        var budget = new org.karabakom.persistence.ProviderReadBudget();
        assertEquals("assigned",SemanticRegistry.ownerOf(owners,pinned,budget));
        assertEquals("inner",SemanticRegistry.ownerOf(owners,nested + ":published:version",budget));
        assertEquals("outer",SemanticRegistry.ownerOf(owners,source + ":published:other:published:version",budget));
        assertNull(SemanticRegistry.ownerOf(owners,"urn:fixture:other:published:version",budget));
    }

    @Test void ambiguousStructuredSelectorIsRejected() {
        var path = List.of("operations", "create", "requestBody", "content", "application/json", "schema");
        var first = new NormalizedTechnicalContract.Position(NormalizedTechnicalContract.Direction.INPUT,
                "first", true, "1..1", "string", "", path, "#/first", "", "3.1.1", Map.of());
        var second = new NormalizedTechnicalContract.Position(NormalizedTechnicalContract.Direction.INPUT,
                "second", true, "1..1", "string", "", path, "#/second", "", "3.1.1", Map.of());
        var operation = new NormalizedTechnicalContract.Operation("create", "Create", "http", Map.of(),
                new NormalizedTechnicalContract.DirectionEvidence(NormalizedTechnicalContract.Completeness.COMPLETE,
                        List.of(first, second)),
                new NormalizedTechnicalContract.DirectionEvidence(NormalizedTechnicalContract.Completeness.EMPTY,
                        List.of()));
        assertEquals("AMBIGUOUS_SELECTOR:create", assertThrows(IllegalStateException.class,
                () -> SemanticRegistry.requireUniquePositionSelectors(operation)).getMessage());
    }

    @TempDir Path directory;
    private static final String ROOT = "https://karabakom.org/karabakom/ontology/";
    private static final String ASSET = "urn:fixture:native:asset", REV = ASSET+":v1";
    private static final String GRAPH = "<urn:registration:assertions> .\n";
    private static final String TYPE = "<http://www.w3.org/1999/02/22-rdf-syntax-ns#type>";
    private static String quad(String s, String p, String o) { return "<"+s+"> "+p+" "+o+" "+GRAPH; }
    private static final String BODY = quad(ASSET, TYPE, "<"+ROOT+"asset/Application>")
            + quad(REV, TYPE, "<"+ROOT+"core/ResourceVersion>")
            + quad(REV, "<"+ROOT+"core/isVersionOf>", "<"+ASSET+">")
            + quad(REV, "<"+ROOT+"core/versionIdentifier>", "\"1\"");
    private static final String YAML = """
                karabakom:
                  setup: {version: 1}
                  persistence: {version: 1, type: tdb2, directory: db}
                  security:
                    version: 1
                    authentication: {type: oauth2-jwt, issuer-uri: https://issuer.example, audience: test, principal-claim: client_id, jwks-file: keys.json, web-public-client-id: studio-web, required-scopes: [openid]}
                    authorization:
                      operators:
                        reviewer: {permissions: ['registry:read','registry:approve','registry:validate','registry:publish','registry:reject'], resources: ['urn:fixture:native:asset','urn:fixture:native:asset:v1']}
                      human-operators:
                        independent-reviewer: {permissions: ['registry:read','registry:approve','registry:validate','registry:publish','registry:reject'], resources: ['urn:fixture:native:asset','urn:fixture:native:asset:v1']}
                        reviewer-one: {permissions: ['registry:read','registry:approve','registry:validate','registry:publish','registry:reject'], resources: ['urn:fixture:native:asset','urn:fixture:native:asset:v1']}
                      providers:
                        native: {principal: native, enabled: true, permissions: ['registration:submit','registration:read','registration:context:read'], allowed-resource-namespaces: ['urn:fixture:native:']}
                        other: {principal: other, enabled: true, permissions: ['registration:read'], allowed-resource-namespaces: ['urn:fixture:other:']}
                  registration:
                    version: 1
                    assignments: {'urn:fixture:native:asset': native, 'urn:fixture:native:asset:v1': native, 'urn:fixture:native:asset:v2': native, 'urn:fixture:other:asset': other, 'urn:fixture:nativeX:new': native}
                """;

    private void checkOfferingResponse(HttpClient client, HttpRequest submit, UUID receipt, RSAKey key)
            throws Exception {
        var uri = submit.uri().resolve("/api/v1/registrations/" + receipt + "/offerings");
        var page = client.send(HttpRequest.newBuilder(uri)
                .header("Authorization", submit.headers().firstValue("Authorization").orElseThrow())
                .GET().build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(200, page.statusCode(), page.body());
        var result = com.google.gson.JsonParser.parseString(page.body()).getAsJsonObject();
        assertEquals(receipt.toString(), result.get("registrationId").getAsString());
        assertTrue(result.get("providerId").getAsString().matches("[a-f0-9]{64}"));
        assertTrue(result.get("total").getAsInt() > 0);
        for (var item : result.getAsJsonArray("items")) {
            var fields = item.getAsJsonObject();
            assertTrue(fields.has("offeringId") && fields.has("revisionId"));
            assertTrue(Set.of("selector", "bindings", "offeringId", "revisionId", "assessmentId", "reused", "outcome", "reason", "reviewId")
                    .containsAll(fields.keySet()));
        }
        var denied = client.send(HttpRequest.newBuilder(uri).header("Authorization",
                "Bearer " + issue(key, "other", "registration:read")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(404, denied.statusCode());
        assertFalse(denied.body().contains(result.get("providerId").getAsString()));
    }

    @Test void validationBudgetBindsGlobalAndProviderPolicies() throws Exception {
        Files.writeString(directory.resolve("keys.json"), new JWKSet(testKey.toPublicJWK()).toString());
        var yaml = directory.resolve("karabakom.yaml");
        Files.writeString(yaml, YAML.replace("setup: {version: 1}", "setup: {version: 1, max-data-triples: 250000}"));
        var installation = new Installation(directory);
        installation.apply();
        var verifier = configuredVerifier(yaml);
        var owners = installation.registrationAssignments();
        try (var loaded = installation.startup()) {
            var options = loaded.validationOptions();
            assertNotEquals(RegistrationService.publicationPolicyIdentity(verifier, owners),
                    RegistrationService.installationPolicyIdentity(verifier, owners, options));
            assertNotEquals(RegistrationService.publicationPolicyIdentity(verifier, owners, "native"),
                    RegistrationService.publicationPolicyIdentity(verifier, owners, "native", options));
        }
    }

    @Test void receiptReusesNinetyNineIndependentEnglishAssessmentsAcrossRestart() throws Exception {
        var source = new ContractSource(UUID.randomUUID(), "local-offerings",
                new IntegrationAdapter.Format("openapi", "application/json", "3.1.1"),
                new IntegrationAdapter.Identity("openapi", "1"));
        String pin = SemanticRegistry.digest(new com.google.gson.Gson().toJson(source).getBytes(StandardCharsets.UTF_8));
        String config = YAML.replace("      operators:\n",
                "      operators:\n        application-assessor: {permissions: ['registry:read','registry:validate'], "
                + "resources: ['urn:fixture:openapi:source','urn:karabakom:catalog:standard-read']}\n")
                .replace("      providers:\n", "      providers:\n"
                + "        api: {principal: api, enabled: true, permissions: ['registration:submit','registration:read',"
                + "'integration:write','integration:read'], allowed-resource-namespaces: ['urn:fixture:openapi:']}\n")
                .replace("    assignments: {", "    import-sources: {'urn:fixture:openapi:source': '" + source.id() + "'}\n"
                + "    import-configurations: {'" + source.id() + "': '" + pin + "'}\n"
                + "    assignments: {'urn:fixture:openapi:source': api, ");
        Files.writeString(directory.resolve("keys.json"), new JWKSet(testKey.toPublicJWK()).toString());
        Files.writeString(directory.resolve("karabakom.yaml"), config);
        var installation = new Installation(directory);
        installation.apply();
        try (var store = Tdb2KnowledgeStore.create(installation)) { store.current(); }

        var paths = new com.google.gson.JsonObject();
        for (int i = 0; i < 100; i++) {
            var operation = new com.google.gson.JsonObject();
            operation.addProperty("operationId", "LocateFixture" + i);
            operation.addProperty("description", "Locate fixture " + i);
            operation.add("responses", com.google.gson.JsonParser.parseString("{\"204\":{\"description\":\"Done\"}}"));
            var path = new com.google.gson.JsonObject();
            path.add("get", operation);
            paths.add("/fixture" + i, path);
        }
        var original = new TreeMap<String,RegistryJournal.OfferingLink>();
        String identity = null;
        UUID first = null;
        for (int pass = 1; pass <= 2; pass++) {
            if (pass == 2) paths.getAsJsonObject("/fixture37").getAsJsonObject("get")
                    .addProperty("description", "Updated fixture 37");
            String version = Integer.toString(pass);
            var bytes = ("{\"openapi\":\"3.1.1\",\"info\":{\"title\":\"Synthetic\",\"version\":\"" + version
                    + "\"},\"servers\":[{\"url\":\"https://provider.example\"}],\"paths\":" + paths + "}")
                    .getBytes(StandardCharsets.UTF_8);
            try (var service = RegistrationService.open(directory)) {
                var correlation = UUID.randomUUID();
                var provider = service.authenticate(issue(testKey, "api",
                        "registration:submit registration:read integration:write integration:read"), correlation);
                var attempt = UUID.randomUUID();
                var receipt = service.submitTechnical(provider, source, attempt, version, "inventory-" + pass,
                        bytes, correlation).receipt().registrationId();
                assertNotEquals(first, receipt);
                var registry = (SemanticRegistry) service.attach(SemanticRegistry::new);
                assertEquals("EXCEPTION_TRIAGE", registry.qualifyTechnical(provider, receipt, correlation));
                var page = service.offerings(provider, receipt, null, 0, correlation);
                if (pass == 1) {
                    first = receipt;
                    identity = page.providerId();
                }
                assertEquals(identity, page.providerId());
                assertEquals(100, page.total());
                var generation = page.generation();
                var seen = new HashSet<String>();
                int hits = 0;
                do {
                    assertEquals(25, page.items().size());
                    for (var item : page.items()) {
                        assertTrue(seen.add(item.offeringId()));
                        assertNotNull(item.assessmentId());
                        assertEquals(1, item.bindings());
                        if (item.reused()) hits++;
                        if (pass == 1) original.put(item.offeringId(), item);
                        else {
                            var old = original.get(item.offeringId());
                            assertNotNull(old);
                            assertEquals(item.reused(), old.revisionId().equals(item.revisionId()));
                            assertEquals(item.reused(), old.assessmentId().equals(item.assessmentId()));
                        }
                    }
                    page = page.nextOffset() == null ? null : service.offerings(provider, receipt, generation,
                            page.nextOffset(), correlation);
                } while (page != null);
                assertEquals(100, seen.size());
                assertEquals(pass == 1 ? 0 : 99, hits);
                assertEquals(receipt, service.submitTechnical(provider, source, attempt, version,
                        "inventory-" + pass, bytes, correlation).receipt().registrationId());
                assertEquals(generation, service.offerings(provider, receipt, null, 0, correlation).generation());
                assertThrows(IllegalStateException.class, () -> service.offerings(provider, receipt,
                        UUID.randomUUID(), 25, correlation));
                assertThrows(IllegalArgumentException.class, () -> service.offerings(provider, receipt,
                        generation, 1, correlation));
                var other = service.authenticate(issue(testKey, "other", "registration:read"), correlation);
                assertThrows(NoSuchElementException.class, () -> service.offerings(other, receipt, null, 0, correlation));
                if (pass == 2) assertTrue(service.offerings(provider, first, null, 0, correlation).items()
                        .stream().allMatch(item -> original.get(item.offeringId()).equals(item)));
            }
        }
    }

    @Test void mixedOfferingQualification() throws Exception { offeringSet(false); }

    @Test void independentOfferingPublication() throws Exception { offeringSet(true); }

    @Test void automaticOfferingApproval() throws Exception { offeringSet(false,true); }

    @Test void approvalInterleavingsAndCorrectionAccess() throws Exception {
        offeringSet(false,true,Scenario.INTERLEAVE);
    }

    @Test void interruptedCorrectionAndPublication() throws Exception {
        offeringSet(false,true,Scenario.RECOVERY);
    }

    private void offeringSet(boolean publish) throws Exception { offeringSet(publish,false); }

    private void offeringSet(boolean publish, boolean automatic) throws Exception {
        offeringSet(publish,automatic,Scenario.DEFAULT);
    }

    @Test void studioCatalogLifecycle() throws Exception { offeringSet(false,false,Scenario.EDITOR); }

    @Test void studioQualityEvidence() {
        var term = new SemanticQuality.Expected("target","v1","Track");
        var facts = new SemanticQuality.Evidence();
        var proposal = new SemanticQuality.Proposal("a","track","","issue");
        assertEquals("missing",SemanticQuality.row(term,Map.of(),facts,true).state());
        facts.add("target","first",proposal);
        facts.add("target","first",proposal);
        var single = SemanticQuality.row(term,Map.of(),facts,true);
        assertEquals("fix",single.state());
        assertTrue(single.proposals().isEmpty());
        facts.add("target","second",new SemanticQuality.Proposal("b","track","","issue"));
        facts.waiting.add("target");
        assertEquals("wait",SemanticQuality.row(term,Map.of(),facts,true).state());
        var services = Map.of("one",new SemanticQuality.Service("a",true),
                "two",new SemanticQuality.Service("b",false));
        var row = SemanticQuality.row(term,services,facts,true);
        assertEquals("ok",row.state());
        assertEquals(1,row.live());
        assertTrue(row.matches("reuse") && row.matches("groups"));
        var unknown = SemanticQuality.row(term,services,facts,false);
        assertEquals("unknown",unknown.state());
        assertFalse(unknown.matches("todo"));
    }

    @Test void studioQualityLifecycle() throws Exception { offeringSet(false,false,Scenario.QUALITY); }

    private enum Scenario { DEFAULT, INTERLEAVE, RECOVERY, EDITOR, QUALITY }

    private void offeringSet(boolean publish, boolean automatic, Scenario scenario) throws Exception {
        boolean interleave = scenario == Scenario.INTERLEAVE;
        Map<String,String> recovery = null;
        UUID recoveryReceipt = null;
        var source = new ContractSource(UUID.randomUUID(), "local-offerings",
                new IntegrationAdapter.Format("openapi", "application/json", "3.1.1"),
                new IntegrationAdapter.Identity("openapi", "1"));
        String pin = SemanticRegistry.digest(new com.google.gson.Gson().toJson(source).getBytes(StandardCharsets.UTF_8));
        String config = YAML.replace("      operators:\n",
                "      operators:\n        application-assessor: {permissions: ['registry:read','registry:validate'], "
                + "resources: ['urn:fixture:openapi:source','urn:karabakom:catalog:standard-read']}\n")
                .replace("      providers:\n", "      providers:\n"
                + "        api: {principal: api, enabled: true, permissions: ['registration:submit','registration:read',"
                + "'integration:write','integration:read'], allowed-resource-namespaces: ['urn:fixture:openapi:']}\n")
                .replace("    assignments: {", "    import-sources: {'urn:fixture:openapi:source': '" + source.id() + "'}\n"
                + "    import-configurations: {'" + source.id() + "': '" + pin + "'}\n"
                + "    assignments: {'urn:fixture:openapi:source': api, ");
        String namespace = "urn:fixture:work:";
        String grant = EnterpriseSemanticCatalog.namespaceGrant(namespace);
        config = config.replace("      operators:\n","      operators:\n"
                + "        steward: {permissions: ['registry:read','registry:declaration'], resources: ['"
                + grant + "','urn:karabakom:catalog:standard-read']}\n"
                + "        application-uniqueness: {permissions: ['registry:read'], resources: ['"
                + grant + "','urn:karabakom:catalog:standard-read']}\n")
                .replace("resources: ['urn:fixture:openapi:source','urn:karabakom:catalog:standard-read']",
                        "resources: ['urn:fixture:openapi:source','urn:karabakom:catalog:standard-read','" + grant + "']");
        config = config.replace("'registry:reject'", "'registry:withdraw'")
                .replace("resources: ['urn:fixture:native:asset','urn:fixture:native:asset:v1']",
                "resources: ['urn:fixture:openapi:source','" + grant + "','urn:karabakom:catalog:standard-read']")
                .replace("      operators:\n","      operators:\n        application-publisher: {permissions: ['registry:publish'], resources: ['urn:fixture:openapi:source']}\n");
        if (!publish && !automatic) config = config.replace("reviewer-one: {permissions: [",
                "reviewer-one: {permissions: ['registry:declaration',");
        if (automatic) config = config.replace("      operators:\n","      operators:\n"
                + "        application-approver: {permissions: ['registry:read','registry:approve'], resources: ["
                + "'urn:fixture:openapi:source','" + grant + "','urn:karabakom:catalog:standard-read']}\n");
        if (interleave) {
            var reviewer = config.lines().filter(line -> line.stripLeading().startsWith("reviewer-one:")).findFirst().orElseThrow();
            config = config.replace(reviewer,reviewer + "\n" + reviewer.replace("reviewer-one:", "temporary-reviewer:")
                    + "\n" + reviewer.replace("reviewer-one:", "second-reviewer:"))
                    .replace("web-public-client-id: studio-web,", "web-public-client-id: studio-web, desktop-public-client-id: studio-desktop,");
        }
        Files.writeString(directory.resolve("keys.json"), new JWKSet(testKey.toPublicJWK()).toString());
        Files.writeString(directory.resolve("karabakom.yaml"), config);
        var installation = new Installation(directory);
        installation.apply();
        var key = testKey;
        var definition = new EnterpriseSemanticCatalog.Definition(namespace, "OrchestrateInternalWork",
                EnterpriseSemanticCatalog.Kind.CAPABILITY, "Orchestrate internal work",
                "Coordinate a governed internal work sequence.", null, null);
        String targetEdition;
        String otherEdition = null;
        var receiptType = new EnterpriseSemanticCatalog.Definition(namespace,"WorkReceipt",
                EnterpriseSemanticCatalog.Kind.OWL_CLASS,"work receipt",
                "Recorded completion of governed internal work.",null,null);
        try (var store = Tdb2KnowledgeStore.create(installation)) {

            var security = configuredVerifier(directory.resolve("karabakom.yaml"));
            var steward = security.authenticate(issue(key,"steward","registry:read registry:declaration"),
                    UUID.randomUUID());
            var catalog = new EnterpriseSemanticCatalog(store, security);
            var base = store.current().id();
            var novelty = new EnterpriseSemanticCatalog.NoveltyEvidence(base, definition,
                    "Coordinate governed internal work.", "Produce the requested coordinated outcome.",
                    "Enterprise internal work context.", "Distinct governed sequence of work.",
                    Set.of(), Set.of(), Set.of());
            targetEdition = catalog.resolve(steward, base, definition, new EnterpriseSemanticCatalog.Adjudication(
                    EnterpriseSemanticCatalog.MeaningDecision.ESTABLISHED_NEW_MEANING,
                    null, null, Set.of(), "Steward confirms a distinct internal work capability.", novelty),
                    null, UUID.randomUUID()).graph();
            if (interleave) {
                var head = store.current().id();
                otherEdition = catalog.resolve(steward,head,receiptType,new EnterpriseSemanticCatalog.Adjudication(
                        EnterpriseSemanticCatalog.MeaningDecision.ESTABLISHED_NEW_MEANING,null,null,Set.of(),
                        "Distinct work receipt meaning.",new EnterpriseSemanticCatalog.NoveltyEvidence(head,receiptType,
                        "Represent a completed work receipt.","Return its structured outcome.",
                        "Governed work result context.","Distinct result record meaning.",Set.of(),Set.of(),Set.of())),
                        null,UUID.randomUUID()).graph();
            }
        }

        if (scenario == Scenario.QUALITY) {
            var security = ResourceServer.open(directory.resolve("karabakom.yaml"));
            var enabled = new java.util.concurrent.atomic.AtomicBoolean(true);
            security.installHumanLookup(subject -> Optional.of(new ResourceServer.HumanGrant(false,
                    enabled.get()?Set.of(org.karabakom.security.ApplicationRole.SEMANTIC_STEWARD):Set.of(),
                    Set.of("registry:read","registry:declaration"),Set.of(grant),Set.of(),Map.of(),false,null,null,Set.of())));
            var id = UUID.randomUUID();
            var actor = security.authenticate(issueHuman(key,"reviewer","reviewer-one","registry:read registry:declaration"),id);
            var reader = security.authenticate(issueHuman(key,"reviewer","reviewer-one","registry:read"),id);
            var owners = installation.registrationAssignments();
            try (var db = Tdb2KnowledgeStore.openOwned(installation)) {
                var api = new ProviderRegistry(db,SemanticRegistry.fromStorage(security,db,owners),security,owners,null);
                var page = (Map<?,?>)api.quality(actor,Map.of(),id,new ProviderReadBudget());
                assertEquals(true,page.get("steward"));
                assertFalse(page.containsKey("total"));
                var on = Map.of("action","enable","scope",page.get("scope").toString(),"generation",page.get("designation").toString());
                assertThrows(SecurityException.class,() -> api.quality(reader,on,id,new ProviderReadBudget()));
                assertEquals(Map.of("saved",true),api.quality(actor,on,id,new ProviderReadBudget()));
                assertThrows(IllegalStateException.class,() -> api.quality(actor,on,id,new ProviderReadBudget()));
            }
            try (var db = Tdb2KnowledgeStore.openOwned(installation)) {
                var api = new ProviderRegistry(db,SemanticRegistry.fromStorage(security,db,owners),security,owners,null);
                var page = (Map<?,?>)api.quality(reader,Map.of(),id,new ProviderReadBudget());
                assertEquals(1,page.get("total"));
                assertEquals(0L,page.get("published"));
                assertFalse(page.containsKey("ok"));
                assertEquals(false,page.get("steward"));
                assertThrows(SecurityException.class,() -> api.quality(reader,Map.of("filter","groups"),id,new ProviderReadBudget()));
                assertThrows(IllegalStateException.class,() -> api.quality(reader,Map.of("generation","stale"),id,new ProviderReadBudget()));
                var admin = (Map<?,?>)api.quality(actor,Map.of(),id,new ProviderReadBudget());
                var off = Map.of("action","disable","scope",admin.get("scope").toString(),"generation",admin.get("designation").toString());
                enabled.set(false);
                assertThrows(SecurityException.class,() -> api.quality(actor,off,id,new ProviderReadBudget()));
                enabled.set(true);
                api.quality(actor,off,id,new ProviderReadBudget());
                assertTrue(((List<?>)((Map<?,?>)api.quality(reader,Map.of(),id,new ProviderReadBudget())).get("scopes")).isEmpty());
            }
            return;
        }

        if (scenario == Scenario.EDITOR) {
            try (var service = RegistrationService.open(directory)) {
                var registry = (SemanticRegistry)service.attach(SemanticRegistry::new);
                var id = UUID.randomUUID();
                var actor = service.authenticate(issueHuman(key,"reviewer","reviewer-one","registry:read registry:declaration"),id);
                var reader = service.authenticate(issueHuman(key,"reviewer","reviewer-one","registry:read"),id);
                var page = (Map<?,?>)registry.editCatalog(actor,Map.of("action","list"),id);
                var collection = (Map<?,?>)((List<?>)page.get("collections")).getFirst();
                var draft = new HashMap<>(Map.of("action","check","head",page.get("head").toString(),
                        "scope",page.get("scope").toString(),"collection",collection.get("id").toString(),
                        "name","Pickup window","meaning","Time agreed for collecting an order.","synonyms","Collection slot"));
                assertThrows(SecurityException.class,() -> registry.editCatalog(reader,draft,id));
                var check = (Map<?,?>)registry.editCatalog(actor,draft,id);
                assertNotNull(check.get("preview"),check.toString());
                draft.put("action","create");
                draft.put("preview",check.get("preview").toString());
                draft.put("context","A customer collects an order at the warehouse.");
                draft.put("difference","Specifies collection time instead of shipment time.");
                assertEquals(Map.of("saved",true),registry.editCatalog(actor,draft,id));
                assertThrows(IllegalStateException.class,() -> registry.editCatalog(actor,draft,id));
                page = (Map<?,?>)registry.editCatalog(actor,Map.of("action","list","query","collection slot","source","enterprise"),id);
                var row = (Map<?,?>)((List<?>)page.get("rows")).getFirst();
                assertEquals("Pickup window",row.get("name"));
                draft.put("head",page.get("head").toString());
                draft.put("scope",page.get("scope").toString());
                draft.put("action","check");
                assertTrue(((Map<?,?>)registry.editCatalog(actor,draft,id)).containsKey("matches"));
                var edit = new HashMap<>(Map.of("action","edit","head",draft.get("head"),"scope",draft.get("scope"),
                        "concept",row.get("concept").toString(),"meaning","Warehouse ".repeat(60)+"pickup.",
                        "synonyms","Collection slot, Pickup interval"));
                var preview = (Map<?,?>)registry.editCatalog(actor,edit,id);
                edit.put("preview",preview.get("preview").toString());
                var meaning = edit.put("meaning","Unreviewed change");
                assertThrows(IllegalStateException.class,() -> registry.editCatalog(actor,edit,id));
                edit.put("meaning",meaning);
                assertEquals(Map.of("saved",true),registry.editCatalog(actor,edit,id));
                page = (Map<?,?>)registry.editCatalog(actor,Map.of("action","list"),id);
                var open = Map.of("action","open","head",page.get("head").toString(),"scope",page.get("scope").toString(),
                        "concept",edit.get("concept"));
                var term = (Map<?,?>)((Map<?,?>)registry.editCatalog(actor,open,id)).get("term");
                assertEquals(meaning,term.get("meaning"));
                assertEquals(draft.get("meaning"),((Map<?,?>)term.get("previous")).get("meaning"));
            }
            try (var reopened = RegistrationService.open(directory)) {
                var registry = (SemanticRegistry)reopened.attach(SemanticRegistry::new);
                var id = UUID.randomUUID();
                var reader = reopened.authenticate(issueHuman(key,"reviewer","reviewer-one","registry:read"),id);
                var result = (Map<?,?>)registry.editCatalog(reader,Map.of("action","list","query","warehouse pickup."),id);
                assertTrue(((List<?>)result.get("collections")).isEmpty());
                assertEquals(1,((List<?>)result.get("rows")).size());
            }
            return;
        }

        var paths = new com.google.gson.JsonObject();
        for (int i = 0; i < 100; i++) {
            var operation = new com.google.gson.JsonObject();
            operation.addProperty("operationId", "Orchestrate" + (i/10 < 5 ? "-" : "_").repeat(1 + (i/10)%5) + "Internal" + (i%10 < 5 ? "-" : "_").repeat(1 + i%5) + "Work");
            operation.addProperty("summary", "Orchestrate internal work");
            operation.addProperty("description", "Coordinate a governed internal work sequence.");
            operation.add("responses", com.google.gson.JsonParser.parseString("{\"204\":{\"description\":\"Done\"}}"));
            var path = new com.google.gson.JsonObject();
            path.add("get", operation);
            paths.add("/fixture" + i, path);
        }
        var active = new HashMap<String,UUID>();
        var revisions = new HashMap<UUID,String>();
        ApprovalChecks.Outcome race = null;
        var pendingBeforeEnable = new HashSet<UUID>();
        var confirmations = new HashMap<UUID,RegistryJournal.Confirmation>();
        var publications = new HashMap<UUID,RegistryJournal.Decision>();
        RegistryJournal.ChangeRequest requested = null;
        RegistryJournal.Correction manual = null;
        var originalPaths = paths.deepCopy();
        for (int pass = 1; pass <= (publish || automatic ? 2 : 4); pass++) {
            if (pass == 4) paths = originalPaths;
            if (publish && pass == 2) paths.getAsJsonObject("/fixture37").getAsJsonObject("get")
                    .addProperty("description","Coordinate a governed internal work sequence. Updated.");
            if (!publish && pass == 2) for (int i : List.of(3,37,99)) {
                var unresolved = paths.getAsJsonObject("/fixture" + i).getAsJsonObject("get");
                unresolved.addProperty("operationId", "LocateFixture" + i);
                unresolved.remove("summary");
                unresolved.addProperty("description", "Locate fixture " + i);
            }
            if (pass == 3) paths.getAsJsonObject("/fixture45").getAsJsonObject("get")
                    .addProperty("unsupportedExample", true);
            String version = Integer.toString(pass);
            var submitted = paths.deepCopy();
            if (automatic) {
                for (int i = pass == 1 ? 2 : 8; i < 100; i++) submitted.remove("/fixture" + i);
                if (pass == 2) submitted.getAsJsonObject("/fixture7").getAsJsonObject("get")
                        .addProperty("unsupportedExample",true);
            }
            var bytes = ("{\"openapi\":\"3.1.1\",\"info\":{\"title\":\"Synthetic\",\"version\":\"" + version
                    + "\"},\"servers\":[{\"url\":\"https://provider.example\"}],\"paths\":" + submitted + "}")
                    .getBytes(StandardCharsets.UTF_8);
            try (var service = RegistrationService.open(directory);
                 var idle = !publish && !automatic && pass == 2 ? simulatedCapability() : null) {
                var correlation = UUID.randomUUID();
                var provider = service.authenticate(issue(testKey, "api",
                        "registration:submit registration:read integration:write integration:read"), correlation);
                var attempt = UUID.randomUUID();
                var receipt = service.submitTechnical(provider, source, attempt, version, "inventory-" + pass,
                        bytes, correlation).receipt().registrationId();
                var registry = (SemanticRegistry) service.attach(SemanticRegistry::new);
                if (idle != null) registry.isolatedAssistance(idle);
                if (interleave && pass == 2) {
                    var grants = "registry:read registry:approve";
                    race = ApprovalChecks.run(service,provider,receipt,definition,targetEdition,receiptType.iri(),otherEdition,
                            issueHuman(key,"studio-web","independent-reviewer",grants),
                            issueHuman(key,"studio-desktop","reviewer-one",grants),
                            issueHuman(key,"studio-web","temporary-reviewer",grants),
                            issueHuman(key,"studio-desktop","second-reviewer",grants),
                            issue(key,"steward","registry:read registry:declaration"));
                    break;
                }
                var state = registry.qualifyTechnical(provider, receipt, correlation);
                assertEquals("OFFERING_RESULTS", state);
                var page = service.offerings(provider, receipt, null, 0, correlation);
                if (scenario == Scenario.RECOVERY && pass == 2) {
                    registry.configureApprovals(registry.approvalPolicy().revision(),false,correlation,() -> {});
                    var author = reviewer(service,"independent-reviewer");
                    var item = page.items().stream().filter(m -> "UNRESOLVED_SEMANTIC_TARGET".equals(m.reason()))
                            .findFirst().orElseThrow();
                    recovery = overrideCommand(registry,author,page.generation(),receipt,0,item,
                            definition.iri(),targetEdition,correlation);
                    recoveryReceipt = receipt;
                    break;
                }
                if (!publish && !automatic && pass >= 2) {
                    var reviewer = service.authenticate(issueHuman(key,"reviewer","independent-reviewer",
                            "registry:read registry:approve"),correlation);
                    if (pass == 2) {
                        var before = page;
                        var original = new ArrayList<RegistryJournal.OfferingLink>();
                        do {
                            original.addAll(before.items());
                            before = before.nextOffset() == null ? null : service.offerings(provider,receipt,
                                    before.generation(),before.nextOffset(),correlation);
                        } while (before != null);
                        assertEquals(97,original.stream().filter(m -> "ACCEPTANCE".equals(m.outcome())).count());
                        assertEquals(3,original.stream().filter(m -> "TRIAGE".equals(m.outcome())).count());
                        assertEquals(97,original.stream().filter(RegistryJournal.OfferingLink::reused).count());
                        var privateJournal = attachedJournal(service,registry);
                        for (var link : original) {
                            if ("TRIAGE".equals(link.outcome())) assertNull(link.reviewId());
                            else assertPending(privateJournal,link.reviewId());
                        }
                        var queue = (Map<?,?>)registry.approvals(reviewer,Map.of("queue","triage"),correlation,new ProviderReadBudget());
                        var row = ((List<?>)queue.get("items")).stream().map(v -> (Map<?,?>)v)
                                .filter(v -> receipt.equals(v.get("registration"))).findFirst().orElseThrow();
                        assertEquals(3,row.get("triageCount"));
                        assertEquals(97,row.get("acceptanceCount"));
                        assertFalse(row.containsKey("canManageOfferings"));
                        var detail = (Map<?,?>)registry.approvals(reviewer,Map.of("queue","triage",
                                "registration",receipt.toString(),"qualificationRevision",row.get("qualificationRevision").toString()),
                                UUID.randomUUID(),new ProviderReadBudget());
                        assertEquals(true,detail.get("canManageOfferings"));
                        var selected = page;
                        int position = 0;
                        while (selected.items().stream().noneMatch(m -> "TRIAGE".equals(m.outcome()))) {
                            position = selected.nextOffset();
                            selected = service.offerings(provider,receipt,page.generation(),position,correlation);
                        }
                        var item = selected.items().stream().filter(m -> "TRIAGE".equals(m.outcome())).findFirst().orElseThrow();
                        var command = Map.of("action","REQUEST_RESUBMISSION","generation",page.generation().toString(),
                                "offset",Integer.toString(position),"offering",item.offeringId(),"revision",item.revisionId(),
                                "assessment",item.assessmentId(),"reason","Clarify the operation");
                        assertThrows(SecurityException.class,() -> registry.triage(provider,receipt,command,correlation));
                        var stale = new HashMap<>(command);
                        stale.put("assessment","0".repeat(64));
                        assertThrows(IllegalStateException.class,() -> registry.triage(reviewer,receipt,stale,correlation));
                        requested = (RegistryJournal.ChangeRequest)registry.triage(reviewer,receipt,command,correlation);
                        assertEquals(requested,registry.triage(reviewer,receipt,command,UUID.randomUUID()));
                        var conflict = new HashMap<>(command);
                        conflict.put("reason","Other");
                        assertThrows(IllegalStateException.class,() -> registry.triage(reviewer,receipt,conflict,correlation));
                    }
                    if (pass == 2) {
                        var selected = page;
                        int pos = 0;
                        String skipped = requested.pin().offering();
                        while (selected.items().stream().noneMatch(m -> "TRIAGE".equals(m.outcome()) && !skipped.equals(m.offeringId()))) {
                            pos = selected.nextOffset();
                            selected = service.offerings(provider,receipt,page.generation(),pos,correlation);
                        }
                        var item = selected.items().stream().filter(m -> "TRIAGE".equals(m.outcome())
                                && !skipped.equals(m.offeringId())).findFirst().orElseThrow();
                        var cmd = overrideCommand(registry,reviewer,page.generation(),receipt,pos,item,
                                definition.iri(),targetEdition,correlation);
                        manual = (RegistryJournal.Correction)registry.triage(reviewer,receipt,cmd,correlation);
                        assertFalse(idle.active(receipt));
                        assertEquals(0,idle.metrics().calls());
                        var updatedPage = service.offerings(provider,receipt,null,0,correlation);
                        assertNotEquals(page.generation(),updatedPage.generation());
                        page = updatedPage;
                        assertThrows(IllegalStateException.class,() -> registry.triage(reviewer,receipt,cmd,correlation));
                    }
                    var pinnedRequest = requested.pin();
                    var currentGeneration = service.offerings(provider,pinnedRequest.receipt(),null,0,correlation).generation();
                    var feedback = service.remediation(provider,pinnedRequest.receipt(),currentGeneration,pinnedRequest.offset(),
                            pinnedRequest.offering(),correlation);
                    assertEquals(requested.reason(),feedback.reason());
                    assertEquals(pass == 4 ? "RESUBMITTED" : "WAITING_FOR_RESUBMISSION",feedback.state());
                    assertEquals(pass == 4 ? receipt : null,feedback.successor());
                    if (pass >= 3) {
                        var change = manual;
                        var selected = page;
                        int offset = 0;
                        while (selected.items().stream().noneMatch(m -> change.pin().offering().equals(m.offeringId()))) {
                            offset = selected.nextOffset();
                            selected = service.offerings(provider,receipt,page.generation(),offset,correlation);
                        }
                        var item = selected.items().stream().filter(m -> change.pin().offering().equals(m.offeringId()))
                                .findFirst().orElseThrow();
                        if (pass == 4) {
                            assertEquals("OVERRIDE_CONFLICT",item.reason());
                            var live = active.get(item.offeringId());
                            assertNotNull(live);
                            var persisted = attachedJournal(service,registry);
                            assertEquals(publications.get(live),persisted.latest(live).orElseThrow());
                            assertTrue(persisted.activePredecessor(live,publications.get(live).id()));
                            assertNull(item.reviewId());
                            var retire = Map.of("action","RETIRE_OVERRIDE","generation",page.generation().toString(),
                                    "offset",Integer.toString(offset),"offering",item.offeringId(),"revision",item.revisionId(),
                                    "assessment",item.assessmentId(),"version",change.id().toString(),"selector",change.selector(),
                                    "reason","Explicitly accept corrected provider meaning");
                            var retired = (RegistryJournal.Correction)registry.triage(reviewer,receipt,retire,correlation);
                            assertTrue(retired.retired());
                            assertEquals(change.id(),retired.previous());
                            assertNotEquals(page.generation(),service.offerings(provider,receipt,null,0,correlation).generation());
                            var head = new java.util.concurrent.atomic.AtomicReference<UUID>();
                            service.attach((RegistrationService.ManagementFactory)(security,store,owners) -> {
                                head.set(store.current().id()); return registry;
                            });
                            var steward = service.authenticate(issueHuman(key,"reviewer","reviewer-one",
                                    "registry:read registry:declaration"),correlation);
                            var proposal = new HashMap<>(Map.of("head",head.get().toString(),"concept",definition.iri(),
                                    "add","Sequence coordination"));
                            assertThrows(SecurityException.class,() -> registry.synonyms(reviewer,proposal,correlation));
                            var preview = (SynonymImpact.Impact)registry.synonyms(steward,proposal,correlation);
                            assertEquals(100,preview.examined());
                            assertFalse(preview.impacted().isEmpty());
                            proposal.put("preview","stale");
                            assertThrows(IllegalStateException.class,() -> registry.synonyms(steward,proposal,correlation));
                            proposal.put("preview",preview.preview());
                            registry.synonyms(steward,proposal,correlation);
                            assertThrows(IllegalStateException.class,() -> registry.synonyms(steward,proposal,correlation));
                            checkSharedFailure(service,provider,registry,source,version,bytes,correlation);
                            continue;
                        }
                        assertEquals("ACCEPTANCE",item.outcome(),item.reason());
                        var ref = new java.util.concurrent.atomic.AtomicReference<RegistryJournal>();
                        service.attach((RegistrationService.ManagementFactory)(security,store,owners) -> {
                            ref.set((RegistryJournal)store); return registry;
                        });
                        var q = ref.get().qualification(item.reviewId()).orElseThrow();
                        var digest = com.google.gson.JsonParser.parseString(q.evidence()).getAsJsonObject().get("digest").getAsString();
                        assertThrows(SecurityException.class,() -> registry.confirmNative(reviewer,item.reviewId(),q.id(),digest,correlation));
                        var independent = service.authenticate(issueHuman(key,"reviewer","reviewer-one",
                                "registry:read registry:approve"),correlation);
                        var detailRequest = Map.of("registration",item.reviewId().toString(),
                                "qualificationRevision",q.id().toString(),"associationDigest",digest,"section","proposal");
                        var own = (Map<?,?>)registry.approvals(reviewer,detailRequest,correlation,new ProviderReadBudget());
                        assertEquals(false,own.get("canApprove"));
                        var other = (Map<?,?>)registry.approvals(independent,detailRequest,correlation,new ProviderReadBudget());
                        assertEquals(true,other.get("canApprove"));
                        assertEquals(1L,other.get("manualCount"));
                        var filtered = (Map<?,?>)registry.approvals(independent,Map.of("matchSource","MANUAL"),
                                UUID.randomUUID(),new ProviderReadBudget());
                        assertTrue(((List<?>)filtered.get("items")).stream().map(v -> (Map<?,?>)v)
                                .anyMatch(v -> item.reviewId().equals(v.get("registration"))));
                        registry.confirmNative(independent,item.reviewId(),q.id(),digest,correlation);
                        assertEquals("HUMAN",ref.get().confirmation(item.reviewId()).orElseThrow().audit().mode());
                        active.put(item.offeringId(),item.reviewId());
                        publications.put(item.reviewId(),ref.get().latest(item.reviewId()).orElseThrow());
                        assertEquals("PUBLISHED",publications.get(item.reviewId()).state());
                    }
                }
                var reviews = new ArrayList<RegistryJournal.OfferingLink>();
                int ready = 0, triage = 0, hits = 0, incomplete = 0;
                do {
                    for (var item : page.items()) {
                        if (item.reused()) hits++;
                        if ("ACCEPTANCE".equals(item.outcome())) {
                            ready++;
                            assertNotNull(item.reviewId());
                            reviews.add(item);
                            assertNull(item.reason());
                        } else {
                            assertEquals("TRIAGE", item.outcome());
                            if ("INCOMPLETE_TECHNICAL_CONTRACT".equals(item.reason())) {
                                incomplete++;
                                assertNull(item.assessmentId());
                            } else assertEquals("UNRESOLVED_SEMANTIC_TARGET", item.reason());
                            assertNull(item.reviewId());
                            triage++;
                        }
                    }
                    page = page.nextOffset() == null ? null : service.offerings(provider, receipt,
                            page.generation(), page.nextOffset(), correlation);
                } while (page != null);
                if (automatic) {
                    var ref = new java.util.concurrent.atomic.AtomicReference<RegistryJournal>();
                    var histories = new java.util.concurrent.atomic.AtomicReference<ProviderRegistry>();
                    service.attach((RegistrationService.ManagementFactory)(security,store,owners) -> {
                        histories.set(new ProviderRegistry((Tdb2KnowledgeStore)store,registry,security,owners,null));
                        ref.set((RegistryJournal)store);
                        return registry;
                    });
                    var journal = ref.get();
                    var policy = registry.approvalPolicy();
                    assertTrue(policy.independentManualReview());
                    assertFalse(SemanticRegistry.automaticEvidence(false,true,true));
                    assertFalse(SemanticRegistry.automaticEvidence(true,false,true));
                    if (pass == 1) {
                        assertFalse(policy.automaticApprovals());
                        reviews.forEach(link -> pendingBeforeEnable.add(link.reviewId()));
                        assertEquals(2,pendingBeforeEnable.size());
                        pendingBeforeEnable.forEach(id -> assertPending(journal,id));
                        var ordered = pendingBeforeEnable.stream().sorted().toList();
                        var visited = new ArrayList<UUID>();
                        assertEquals(ordered.subList(0,1),journal.pendingPage("PENDING_CONFIRMATION",null,1,
                                id -> { visited.add(id); return true; },new ProviderReadBudget()));
                        assertEquals(ordered.subList(0,1),visited);
                        assertEquals(ordered.subList(1,2),journal.pendingPage("PENDING_CONFIRMATION",
                                ordered.getFirst(),1,id -> true,new ProviderReadBudget()));
                        visited.clear();
                        assertEquals(ordered.subList(1,2),journal.pendingPage("PENDING_CONFIRMATION",null,1,
                                id -> { visited.add(id); return id.equals(ordered.getLast()); },new ProviderReadBudget()));
                        assertEquals(ordered,visited);
                        assertThrows(SecurityException.class, () -> registry.configureApprovals(policy.revision(),
                                true,correlation,() -> { throw new SecurityException(); }));
                        assertEquals(policy,registry.approvalPolicy());
                        registry.configureApprovals(policy.revision(),true,correlation,() -> {});
                        assertThrows(java.util.ConcurrentModificationException.class, () ->
                                registry.configureApprovals(policy.revision(),false,correlation,() -> {}));
                        assertEquals(0,registry.processApprovals(8));
                    } else {
                        assertTrue(policy.automaticApprovals());
                        pendingBeforeEnable.forEach(id -> assertPending(journal,id));
                        assertTrue(reviews.stream().map(RegistryJournal.OfferingLink::reviewId)
                                .toList().containsAll(pendingBeforeEnable));
                        assertEquals(6,ready);
                        assertEquals(2,triage);
                        assertEquals(1,incomplete);
                        var eligible = new HashSet<UUID>();
                        reviews.forEach(link -> eligible.add(link.reviewId()));
                        eligible.removeAll(pendingBeforeEnable);
                        assertEquals(4,eligible.size());
                        assertEquals(eligible,journal.automaticTasks(8).stream()
                                .map(RegistryJournal.ApprovalTask::registration).collect(java.util.stream.Collectors.toSet()));
                        assertEquals(2,registry.processApprovals(2));
                        int approved = 0;
                        for (var item : reviews) {
                            var id = item.reviewId();
                            var decision = journal.confirmation(id);
                            if (decision.isEmpty()) continue;
                            approved++;
                            var confirmation = decision.get();
                            assertEquals("application-approver",confirmation.reviewerClient());
                            assertEquals("AUTOMATIC",confirmation.audit().mode());
                            assertEquals(policy.revision(),confirmation.audit().revision());
                            assertNotNull(confirmation.audit().correlation());
                            assertTrue(confirmation.audit().resources().contains("urn:fixture:openapi:source"));
                            assertEquals("PUBLISHED",journal.latest(id).orElseThrow().state());
                            confirmations.put(id,confirmation);
                            publications.put(id,journal.latest(id).orElseThrow());
                            active.put(item.offeringId(),id);
                        }
                        assertEquals(2,approved);
                        var reader = service.authenticate(issueHuman(key,"reviewer","independent-reviewer",
                                "registry:read"),correlation);
                        var storage = (Tdb2KnowledgeStore)journal;
                        while (!storage.backfillJournalEffects(256)) { /* build derived history indexes */ }
                        var publication = journal.latest(active.values().iterator().next()).orElseThrow();
                        var detail = histories.get().lightHistoryDetail(reader,"api",publication.id(),
                                null,UUID.randomUUID(),new ProviderReadBudget());
                        assertEquals("AUTOMATIC",detail.item().approvalMode());
                        var mappings = histories.get().read(reader,"api",Optional.empty(),false,false,
                                UUID.randomUUID(),new ProviderReadBudget()).providers().get("api").semanticMapping();
                        assertFalse(mappings.isEmpty());
                        assertTrue(mappings.stream().allMatch(m -> "AUTOMATIC".equals(m.matchSource())
                                && Boolean.FALSE.equals(m.humanConfirmed())));
                        var off = registry.configureApprovals(policy.revision(),false,correlation,() -> {});
                        assertEquals(0,registry.processApprovals(8));
                        registry.configureApprovals(off.revision(),true,correlation,() -> {});
                        assertEquals(0,registry.processApprovals(8));
                        for (var id : active.values())
                            assertTrue(journal.activePredecessor(id,journal.latest(id).orElseThrow().id()));
                        var current = service.offerings(provider,receipt,null,0,correlation);
                        var corrected = correctUnderAutomation(service,registry,journal,provider,current,
                                definition.iri(),targetEdition);
                        confirmations.put(corrected,journal.confirmation(corrected).orElseThrow());
                        publications.put(corrected,journal.latest(corrected).orElseThrow());
                    }
                    continue;
                }
                if (publish) {
                    assertEquals(100,ready);
                    assertEquals(pass == 1 ? 0 : 99,hits);
                } else {
                    assertEquals(pass == 1 ? 100 : pass == 2 ? 98 : 97, ready);
                    assertEquals(pass == 1 ? 0 : pass == 2 ? 2 : 3, triage);
                    assertEquals(pass == 1 ? 0 : pass == 2 ? 100 : 99, hits);
                    assertEquals(pass == 3 ? 1 : 0, incomplete);
                }
                var journal = new java.util.concurrent.atomic.AtomicReference<RegistryJournal>();
                service.attach((RegistrationService.ManagementFactory)(security,store,owners) -> {
                    journal.set((RegistryJournal)store);
                    return registry;
                });
                var first = journal.get().qualification(receipt).orElseThrow();
                assertTrue(first.evidence().length() < 256);
                assertEquals(state, registry.qualifyTechnical(provider, receipt, correlation));
                if (!publish && pass == 2) {
                    var updated = journal.get().qualification(receipt).orElseThrow();
                    assertEquals(first,updated);
                    assertTrue(updated.evidence().contains("\"acceptance\":98"));
                    assertEquals(state,registry.qualifyTechnical(provider,receipt,correlation));
                    assertEquals(updated,journal.get().qualification(receipt).orElseThrow());
                } else if (pass == 3) {
                    var refreshed = journal.get().qualification(receipt).orElseThrow();
                    assertEquals(state,registry.qualifyTechnical(provider,receipt,correlation));
                    assertEquals(refreshed,journal.get().qualification(receipt).orElseThrow());
                } else assertEquals(first, journal.get().qualification(receipt).orElseThrow());
                assertTrue(journal.get().confirmation(receipt).isEmpty());
                assertTrue(journal.get().latest(receipt).isEmpty());
                if (publish) {
                    var reviewer = service.authenticate(issueHuman(key,"reviewer","independent-reviewer",
                            "registry:read registry:approve registry:withdraw"),correlation);
                    int unchanged = 0;
                    for (var item : reviews) {
                        UUID id = item.reviewId();
                        var q = journal.get().qualification(id).orElseThrow();
                        var json = com.google.gson.JsonParser.parseString(q.evidence()).getAsJsonObject();
                        assertEquals(1,json.getAsJsonObject("identity").getAsJsonArray("targets").size());
                        if (pass == 1) {
                            var decision = (RegistryJournal.Decision) registry.confirmNative(reviewer,id,q.id(),
                                    json.get("digest").getAsString(),UUID.randomUUID());
                            assertEquals("PUBLISHED",decision.state());
                            assertNull(active.put(item.offeringId(),id));
                            revisions.put(id,revisionOffering(journal.get(),id,decision.snapshot()));
                        } else {
                            UUID old = active.get(item.offeringId());
                            assertEquals("PUBLISHED",journal.get().latest(old).orElseThrow().state());
                            assertEquals(old.equals(id),item.reused());
                            if (old.equals(id)) unchanged++;
                            else {
                                assertTrue(journal.get().confirmation(id).isEmpty());
                                var prior = journal.get().latest(old).orElseThrow().id();
                                assertTrue(journal.get().activePredecessor(old,prior));
                                assertThrows(IllegalStateException.class, () -> registry.confirmNative(reviewer,id,
                                        q.id(),json.get("digest").getAsString(),UUID.randomUUID()));
                                journal.get().declare(id,new RegistryJournal.Intent("REPLACE",old,prior,null,"api"),() -> {});
                                var pinned = journal.get().qualification(id).orElseThrow();
                                assertNotEquals(q.id(),pinned.id());
                                var effect = (RegistryJournal.Decision)registry.confirmReplacing(reviewer,id,pinned.id(),
                                        json.get("digest").getAsString(),old,prior,UUID.randomUUID());
                                assertTrue(journal.get().superseded(old));
                                assertEquals("SUPERSEDED",service.status(provider,old,correlation).orElseThrow().status());
                                assertFalse(journal.get().activePredecessor(old,prior));
                                assertTrue(journal.get().activePredecessor(id,effect.id()));
                                var retry = (RegistryJournal.Decision)registry.confirmReplacing(reviewer,id,pinned.id(),
                                        json.get("digest").getAsString(),old,prior,UUID.randomUUID());
                                assertEquals(effect.id(),retry.id());
                                revisions.put(id,revisionOffering(journal.get(),id,effect.snapshot()));
                                assertEquals(old,active.put(item.offeringId(),id));
                            }
                        }
                    }
                    assertEquals(pass == 1 ? 0 : 99, unchanged);
                    var current = new HashSet<>(active.values());
                    assertEquals(100,current.size());
                    assertEquals(pass == 1 ? 100 : 101,revisions.size());
                    verifyEligibleRevisions(registry,(Tdb2KnowledgeStore)journal.get(),revisions,current);
                    if (pass == 2) {
                        var store = (Tdb2KnowledgeStore)journal.get();
                        var live = reviews.stream().filter(item -> item.reused()).toList();
                        var retiring = live.getFirst().reviewId();
                        var survivor = live.getLast().reviewId();
                        var snapshot = store.current().id();
                        var scope = journal.get().activePublicationMembers(retiring,snapshot);
                        var removed = (RegistryJournal.Decision)registry.withdrawImported(reviewer,retiring,snapshot,
                                scope,"retired",UUID.randomUUID());
                        assertEquals("WITHDRAWN",removed.state());
                        var status = service.status(provider,retiring,correlation).orElseThrow();
                        assertEquals("WITHDRAWN",status.status());
                        assertNull(status.publicationDecision());
                        var withdrawn = scope.stream().filter(iri -> iri.endsWith(":offering")
                                && iri.contains(":revision:")).findFirst().orElseThrow();
                        assertEquals(revisions.get(retiring),withdrawn);
                        assertTrue(current.remove(retiring));
                        assertEquals(99,current.size());
                        verifyEligibleRevisions(registry,store,revisions,current);
                        assertTrue(journal.get().activePredecessor(survivor,
                                journal.get().latest(survivor).orElseThrow().id()));
                    }
                }
            }
        }
        if (scenario == Scenario.RECOVERY) {
            recoverWrites(recoveryReceipt,recovery);
            return;
        }
        if (automatic) {
            try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
                RegistryJournal journal = store;
                if (interleave) {
                    assertNotNull(race);
                    race.verifyReopened(journal);
                    return;
                }
                assertTrue(journal.approvalPolicy().automaticApprovals());
                pendingBeforeEnable.forEach(id -> assertPending(journal,id));
                assertEquals(3,confirmations.size());
                for (var id : confirmations.keySet()) {
                    assertEquals(confirmations.get(id),journal.confirmation(id).orElseThrow());
                    var publication = journal.latest(id).orElseThrow();
                    assertEquals(publications.get(id),publication);
                    assertEquals("PUBLISHED",publication.state());
                    assertTrue(publication.actor().contains(" application-publisher "),publication.actor());
                    assertTrue(journal.activePredecessor(id,publication.id()));
                }
                while (!store.backfillJournalEffects(256)) { /* mirror server startup */ }
                var verifier = ResourceServer.open(directory.resolve("karabakom.yaml"));
                verifier.installHumanLookup(subject -> Optional.of(new ResourceServer.HumanGrant(false,
                        Set.of(org.karabakom.security.ApplicationRole.SEMANTIC_STEWARD),Set.of(),Set.of(),
                        Set.of(),Map.of(),false,null,null,Set.of())));
                var who = verifier.authenticate(issueHuman(key,"reviewer","reviewer-one",
                        "registry:read registry:declaration registry:approve"),UUID.randomUUID());
                var owners = installation.registrationAssignments();
                var projections = SemanticRegistry.fromStorage(verifier,store,owners);
                try (var runtime = new org.karabakom.runtime.RuntimeRegistry(store,verifier,owners,
                        new org.karabakom.setup.RuntimePolicy(true,90,30,16,16,8,8,64,4096,10,60),projections)) {
                    var api = new ProviderRegistry(store,projections,verifier,owners,runtime);
                    var scope = (Map<?,?>)api.quality(who,Map.of(),UUID.randomUUID(),new ProviderReadBudget());
                    api.quality(who,Map.of("action","enable","scope",scope.get("scope").toString(),
                            "generation",scope.get("designation").toString()),UUID.randomUUID(),new ProviderReadBudget());
                    var report = (Map<?,?>)api.quality(who,Map.of(),UUID.randomUUID(),new ProviderReadBudget());
                    assertEquals(1,report.get("total"));
                    assertEquals(1L,report.get("published"),report.toString());
                    assertEquals(1L,report.get("reuse"));
                    assertEquals(0L,report.get("ok"));
                    assertEquals(1L,report.get("todo"));
                }
            }
        }
    }

    private static String revisionOffering(RegistryJournal journal,UUID registration,UUID head) {
        var members = journal.activePublicationMembers(registration,head).stream()
                .filter(iri -> iri.endsWith(":offering") && iri.contains(":revision:")).toList();
        assertEquals(1,members.size());
        return members.getFirst();
    }

    // Count exact revisions independently of the bounded consumer search page.
    private static void verifyEligibleRevisions(SemanticRegistry registry,Tdb2KnowledgeStore store,
            Map<UUID,String> revisions,Set<UUID> expected) {
        var head = store.current().id();
        assertEquals(revisions.size(),new HashSet<>(revisions.values()).size());
        var eligible = new HashSet<UUID>();
        revisions.forEach((id,iri) -> {
            assertEquals(id,store.nativeOfferingRegistration(iri).orElseThrow());
            if (registry.nativePublicationEligible(iri,head)) eligible.add(id);
        });
        assertEquals(head,store.current().id());
        assertEquals(expected,eligible);
    }

    private ResourceServer.Principal reviewer(RegistrationService service,String subject) throws Exception {
        return service.authenticate(issueHuman(testKey,"reviewer",subject,"registry:read registry:approve"),UUID.randomUUID());
    }

    private void recoverWrites(UUID receipt,Map<String,String> command) throws Exception {
        var scope = Set.of(command.get("offering"));
        UUID head;
        try (var service = RegistrationService.open(directory)) {
            var registry = ApprovalChecks.interrupt(service,"correct",false);
            var store = (Tdb2KnowledgeStore)attachedJournal(service,registry);
            head = store.current().id();
            var author = reviewer(service,"independent-reviewer");
            assertThrows(ApprovalChecks.InterruptedWrite.class,() -> registry.triage(author,receipt,command,UUID.randomUUID()));
        }
        Map<String,RegistryJournal.Correction> corrections;
        try (var service = RegistrationService.open(directory)) {
            var registry = ApprovalChecks.interrupt(service,"correct",true);
            var store = (Tdb2KnowledgeStore)attachedJournal(service,registry);
            assertEquals(head,store.current().id());
            assertTrue(store.corrections(scope).isEmpty());
            var author = reviewer(service,"independent-reviewer");
            assertThrows(ApprovalChecks.InterruptedWrite.class,() -> registry.triage(author,receipt,command,UUID.randomUUID()));
            corrections = store.corrections(scope);
            assertEquals(1,corrections.size());
        }
        UUID id;
        RegistryJournal.Confirmation confirmation;
        String evidence;
        try (var service = RegistrationService.open(directory)) {
            var registry = ApprovalChecks.interrupt(service,"publishConfirmedNative",false);
            var store = (Tdb2KnowledgeStore)attachedJournal(service,registry);
            var author = reviewer(service,"independent-reviewer");
            assertEquals(corrections,store.corrections(scope));
            assertEquals("QUALIFICATION_STALE",assertThrows(IllegalStateException.class,
                    () -> registry.triage(author,receipt,command,UUID.randomUUID())).getMessage());
            var retry = new HashMap<>(command);
            retry.put("action","REASSESS");
            registry.triage(author,receipt,retry,UUID.randomUUID());
            var provider = service.authenticate(issue(testKey,"api",
                    "registration:submit registration:read integration:write integration:read"),UUID.randomUUID());
            var page = service.offerings(provider,receipt,null,0,UUID.randomUUID());
            assertNotEquals(command.get("generation"),page.generation().toString());
            id = page.items().stream().filter(i -> scope.contains(i.offeringId())).findFirst().orElseThrow().reviewId();
            assertPending(store,id);
            var q = store.qualification(id).orElseThrow();
            evidence = q.evidence();
            var digest = com.google.gson.JsonParser.parseString(evidence).getAsJsonObject().get("digest").getAsString();
            var actor = reviewer(service,"reviewer-one");
            assertThrows(ApprovalChecks.InterruptedWrite.class,
                    () -> registry.confirmNative(actor,id,q.id(),digest,UUID.randomUUID()));
            confirmation = store.confirmation(id).orElseThrow();
            assertEquals("HUMAN",confirmation.audit().mode());
            assertEquals("reviewer-one",confirmation.reviewerSubject());
        }
        RegistryJournal.Decision publication;
        try (var service = RegistrationService.open(directory)) {
            var registry = ApprovalChecks.interrupt(service,"publishConfirmedNative",true);
            var store = (Tdb2KnowledgeStore)attachedJournal(service,registry);
            assertEquals(head,store.current().id());
            assertEquals(confirmation,store.confirmation(id).orElseThrow());
            assertEquals("CONFIRMED",store.latest(id).orElseThrow().state());
            assertTrue(store.inspect(id).recent().stream().noneMatch(d -> d.state().equals("PUBLISHED")));
            assertEquals(0,registry.reconcileNative(16)); // response lost after commit
            publication = store.latest(id).orElseThrow();
            assertEquals("PUBLISHED",publication.state());
            assertEquals(head,publication.base());
            assertNotEquals(head,publication.snapshot());
        }
        try (var service = RegistrationService.open(directory)) {
            var registry = (SemanticRegistry)service.attach(SemanticRegistry::new);
            var store = (Tdb2KnowledgeStore)attachedJournal(service,registry);
            assertEquals(0,registry.reconcileNative(16));
            assertEquals(publication.snapshot(),store.current().id());
            assertEquals(publication,store.latest(id).orElseThrow());
            assertTrue(store.activePredecessor(id,publication.id()));
            assertEquals(corrections,store.corrections(scope));
            assertEquals(evidence,store.qualification(id).orElseThrow().evidence());
            assertEquals(confirmation,store.confirmation(id).orElseThrow());
            var history = store.inspect(id).recent();
            for (var state : List.of("CONFIRMED","PUBLISHED"))
                assertEquals(1,history.stream().filter(d -> d.state().equals(state)).count());
        }
    }

    private static RegistryJournal attachedJournal(RegistrationService service, SemanticRegistry registry) {
        var result = new java.util.concurrent.atomic.AtomicReference<RegistryJournal>();
        service.attach((RegistrationService.ManagementFactory)(security,store,owners) -> {
            result.set((RegistryJournal)store);
            return registry;
        });
        return result.get();
    }

    private static void assertPending(RegistryJournal journal, UUID id) {
        assertNotNull(id);
        assertEquals("PENDING_CONFIRMATION",journal.qualification(id).orElseThrow().state());
        assertTrue(journal.confirmation(id).isEmpty());
        assertTrue(journal.latest(id).isEmpty());
    }

    private static void checkSharedFailure(RegistrationService service, ResourceServer.Principal provider,
            SemanticRegistry registry, ContractSource source, String version, byte[] bytes, UUID correlation) {
        var invalid = new String(bytes,StandardCharsets.UTF_8)
                .replaceFirst("[{]","{\"unsupportedShared\":true,");
        var shared = service.submitTechnical(provider,source,UUID.randomUUID(),version,
                "shared",invalid.getBytes(StandardCharsets.UTF_8),correlation).receipt().registrationId();
        assertEquals("EXCEPTION_TRIAGE",registry.qualifyTechnical(provider,shared,correlation));
        var blocked = service.offerings(provider,shared,null,0,correlation);
        int total = 0;
        while (true) {
            for (var item : blocked.items()) {
                assertEquals("TRIAGE",item.outcome());
                assertNull(item.reviewId());
                total++;
            }
            if (blocked.nextOffset()==null) break;
            blocked = service.offerings(provider,shared,blocked.generation(),blocked.nextOffset(),correlation);
        }
        assertEquals(100,total);
    }

    private static Map<String,String> overrideCommand(SemanticRegistry registry, ResourceServer.Principal author,
            UUID generation, UUID receipt, int offset, RegistryJournal.OfferingLink item, String concept,
            String edition, UUID correlation) {
        var command = new HashMap<>(Map.of("action","TARGETS","generation",generation.toString(),
                "offset",Integer.toString(offset),"offering",item.offeringId(),"revision",item.revisionId(),"assessment",item.assessmentId()));
        var targets = (Map<?,?>)registry.triage(author,receipt,command,correlation);
        var target = (Map<?,?>)((List<?>)targets.get("targets")).getFirst();
        command.putAll(Map.of("action","SET_OVERRIDE","selector",target.get("selector").toString(),
                "concept",concept,"edition",edition,"version","NONE","reason","Reviewed contract meaning"));
        return command;
    }

    private UUID correctUnderAutomation(RegistrationService service, SemanticRegistry registry,
            RegistryJournal journal, ResourceServer.Principal provider, RegistryJournal.OfferingPage page,
            String concept, String edition) throws Exception {
        assertTrue(registry.approvalPolicy().automaticApprovals());
        var correlation = UUID.randomUUID();
        var author = service.authenticate(issueHuman(testKey,"reviewer","independent-reviewer",
                "registry:read registry:approve"),correlation);
        var item = page.items().stream().filter(m -> "UNRESOLVED_SEMANTIC_TARGET".equals(m.reason()))
                .findFirst().orElseThrow();
        var incomplete = page.items().stream().filter(m -> "INCOMPLETE_TECHNICAL_CONTRACT".equals(m.reason()))
                .findFirst().orElseThrow();
        var receipt = page.registrationId();
        var command = overrideCommand(registry,author,page.generation(),receipt,0,item,concept,edition,correlation);
        registry.triage(author,receipt,command,correlation);
        var refreshed = service.offerings(provider,receipt,null,0,correlation);
        assertNotEquals(page.generation(),refreshed.generation());
        var blocked = refreshed.items().stream().filter(m -> incomplete.offeringId().equals(m.offeringId()))
                .findFirst().orElseThrow();
        assertEquals("TRIAGE",blocked.outcome());
        assertEquals("INCOMPLETE_TECHNICAL_CONTRACT",blocked.reason());
        assertNull(blocked.reviewId());
        var corrected = refreshed.items().stream().filter(m -> item.offeringId().equals(m.offeringId()))
                .findFirst().orElseThrow();
        assertEquals("ACCEPTANCE",corrected.outcome());
        var id = corrected.reviewId();
        assertEquals(0,registry.processApprovals(8));
        assertPending(journal,id);
        assertTrue(journal.automaticTasks(8).stream().noneMatch(task -> id.equals(task.registration())));
        var qualification = journal.qualification(id).orElseThrow();
        var digest = com.google.gson.JsonParser.parseString(qualification.evidence()).getAsJsonObject()
                .get("digest").getAsString();
        assertThrows(SecurityException.class, () -> registry.confirmNative(author,id,qualification.id(),digest,correlation));
        var independent = service.authenticate(issueHuman(testKey,"reviewer","reviewer-one",
                "registry:read registry:approve"),correlation);
        registry.confirmNative(independent,id,qualification.id(),digest,correlation);
        var confirmed = journal.confirmation(id).orElseThrow();
        assertEquals("HUMAN",confirmed.audit().mode());
        assertEquals("reviewer-one",confirmed.reviewerSubject());
        return id;
    }

    @Test void populatedFourOriginAdministrativeListing() throws Exception {
        var key = new RSAKeyGenerator(2048).keyID("listing").algorithm(JWSAlgorithm.RS256)
                .keyUse(KeyUse.SIGNATURE).generate();
        Files.writeString(directory.resolve("keys.json"),new JWKSet(key.toPublicJWK()).toString());
        var sources = new LinkedHashMap<String,ContractSource>();
        var hiddenSources = new LinkedHashMap<String,ContractSource>();
        var config = YAML.replace("resources: ['urn:fixture:native:asset','urn:fixture:native:asset:v1']",
                "resources: ['urn:fixture:native:asset','urn:fixture:native:asset:v1',"
                        + "'urn:fixture:openapi:source','urn:fixture:mcp:source','urn:fixture:a2a:source']")
                .replace("allowed-resource-namespaces: ['urn:fixture:native:']",
                        "allowed-resource-namespaces: ['urn:fixture:native:', 'urn:fixture:openapi:',"
                                + " 'urn:fixture:mcp:', 'urn:fixture:a2a:']")
                .replace("native: {principal: native, enabled: true, permissions: ['registration:submit','registration:read','registration:context:read']",
                        "native: {principal: native, enabled: true, permissions: ['registration:submit','registration:read','registration:context:read','integration:write','integration:read']")
                .replace("other: {principal: other, enabled: true, permissions: ['registration:read']",
                        "other: {principal: other, enabled: true, permissions: ['registration:submit','registration:read','integration:write','integration:read']")
                .replace("'urn:fixture:other:asset': other,",
                        "'urn:fixture:other:asset': other, 'urn:fixture:other:asset:v1': other,")
                .replace("    assignments:", "    max-pending: 128\n    assignments:");
        var sourceEntries = new ArrayList<String>();
        var pinEntries = new ArrayList<String>();
        var assignments = new ArrayList<String>();
        for (String origin : List.of("openapi","mcp","a2a")) {
            var adapter = switch (origin) {
                case "openapi" -> new org.karabakom.integration.OpenApiAdapter();
                case "mcp" -> new org.karabakom.integration.McpCatalogAdapter();
                default -> new org.karabakom.integration.A2aCardAdapter();
            };
            var source = new ContractSource(UUID.randomUUID(),"https://provider.example/"+origin,
                    new IntegrationAdapter.Format(origin,"application/json",switch (origin) {
                        case "openapi" -> "3.1.1";
                        case "mcp" -> "2026-07-28";
                        default -> "1.0.1";
                    }),adapter.identity());
            sources.put(origin,source);
            var pin = java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256")
                    .digest(new com.google.gson.Gson().toJson(source).getBytes(StandardCharsets.UTF_8)));
            sourceEntries.add("'urn:fixture:"+origin+":source': '"+source.id()+"'");
            pinEntries.add("'"+source.id()+"': '"+pin+"'");
            assignments.add("'urn:fixture:"+origin+":source': native");
            var hiddenSource = new ContractSource(UUID.randomUUID(),"https://other.example/"+origin,
                    source.format(),adapter.identity());
            hiddenSources.put(origin,hiddenSource);
            var hiddenPin = java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256")
                    .digest(new com.google.gson.Gson().toJson(hiddenSource).getBytes(StandardCharsets.UTF_8)));
            sourceEntries.add("'urn:fixture:other:"+origin+":source': '"+hiddenSource.id()+"'");
            pinEntries.add("'"+hiddenSource.id()+"': '"+hiddenPin+"'");
            assignments.add("'urn:fixture:other:"+origin+":source': other");
        }
        config = config.replace("    assignments:", "    import-sources: {"+String.join(", ",sourceEntries)
                +"}\n    import-configurations: {"+String.join(", ",pinEntries)+"}\n    assignments:")
                .replace("    assignments: {", "    assignments: {"+String.join(", ",assignments)+", ");
        Files.writeString(directory.resolve("karabakom.yaml"),config);
        var installation = new Installation(directory);
        installation.apply();
        String composition;
        try (var store = Tdb2KnowledgeStore.create(installation)) {
            composition = store.current().metadata().composition();
        }
        var documents = Map.of(
                "openapi", """
                        {"openapi":"3.1.1","info":{"title":"Listing","version":"1"},
                        "paths":{"/work":{"get":{"operationId":"work","responses":{"200":{"description":"ok"}}}}}}
                        """,
                "mcp", new com.google.gson.Gson().toJson(Map.of(
                        "discover", """
                                {"jsonrpc":"2.0","id":1,"result":{"supportedVersions":["2026-07-28"],
                                "capabilities":{"tools":{}},"ttlMs":0,"cacheScope":"private","resultType":"complete"}}
                                """,
                        "page0", """
                                {"jsonrpc":"2.0","id":1,"result":{"tools":[{"name":"work",
                                "description":"Perform work","inputSchema":{"type":"object"},
                                "outputSchema":{"type":"object"}}],"ttlMs":0,"cacheScope":"private"}}
                                """)),
                "a2a", """
                        {"name":"Agent","description":"Perform work","version":"7","capabilities":{},
                        "securitySchemes":{"bearer":{"type":"http","scheme":"bearer"}},
                        "securityRequirements":[{"schemes":{"bearer":{"list":[]}}}],
                        "supportedInterfaces":[{"url":"https://agent.example/a2a","protocolBinding":"JSONRPC",
                        "protocolVersion":"1.0"}],"defaultInputModes":["application/json"],
                        "defaultOutputModes":["application/json"],
                        "skills":[{"id":"work","name":"Work","description":"Perform work","tags":[]}]}
                        """);
        var expected = new TreeSet<UUID>();
        var hidden = new TreeSet<UUID>();
        try (var service = RegistrationService.open(directory)) {
            var correlation = UUID.randomUUID();
            var nativeProvider = service.authenticate(issue(key,"native","registration:submit registration:read"
                    + " integration:write integration:read"),correlation);
            var otherProvider = service.authenticate(issue(key,"other","registration:submit registration:read"
                    + " integration:write integration:read"),correlation);
            var reader = service.authenticate(issue(key,"reviewer","registry:read"),correlation);
            var registry = service.attach(SemanticRegistry::new);
            for (int i = 0; i < 9; i++) {
                expected.add(service.submit(nativeProvider,"1",composition,"native-"+i,
                        BODY.getBytes(StandardCharsets.UTF_8),correlation).receipt().registrationId());
                for (String origin : sources.keySet()) {
                    var source = sources.get(origin);
                    String revision = switch (origin) {
                        case "openapi" -> "1";
                        case "mcp" -> "2026-07-28";
                        default -> "7";
                    };
                    expected.add(service.submitTechnical(nativeProvider,source,UUID.randomUUID(),revision,
                            origin+"-"+i,documents.get(origin).getBytes(StandardCharsets.UTF_8),correlation)
                            .receipt().registrationId());
                }
                hidden.add(service.submit(otherProvider,"1",composition,"other-"+i,
                        BODY.replace("urn:fixture:native:asset","urn:fixture:other:asset")
                                .getBytes(StandardCharsets.UTF_8),correlation).receipt().registrationId());
                if (i == 0) for (String origin : hiddenSources.keySet()) {
                    var source = hiddenSources.get(origin);
                    String revision = switch (origin) {
                        case "openapi" -> "1";
                        case "mcp" -> "2026-07-28";
                        default -> "7";
                    };
                    hidden.add(service.submitTechnical(otherProvider,source,UUID.randomUUID(),revision,
                            "hidden-"+origin,documents.get(origin).getBytes(StandardCharsets.UTF_8),correlation)
                            .receipt().registrationId());
                }
            }
            var all = new ArrayList<UUID>();
            String cursor = null;
            int fullPages = 0;
            do {
                var page = (List<UUID>)registry.execute(reader,Operation.READ,null,cursor,correlation);
                assertEquals(page.stream().sorted().toList(),page);
                assertTrue(page.size() <= 16);
                if (page.size() == 16) fullPages++;
                if (!page.isEmpty()) {
                    if (cursor != null) assertTrue(page.getFirst().compareTo(UUID.fromString(cursor)) > 0);
                    cursor = page.getLast().toString();
                    all.addAll(page);
                }
                if (page.size() < 16) break;
            } while (true);
            assertTrue(fullPages >= 2);
            assertEquals(new ArrayList<>(expected),all);
            assertEquals(all.size(),new HashSet<>(all).size());
            assertTrue(all.stream().noneMatch(hidden::contains));
            assertTrue(hidden.stream().anyMatch(id -> id.compareTo(expected.first()) > 0
                    && id.compareTo(expected.last()) < 0));
            var ordered = new ArrayList<>(expected);
            benchmark("four-origin-populated-list",() -> {
                registry.execute(reader,Operation.READ,null,null,UUID.randomUUID());
                registry.execute(reader,Operation.READ,null,ordered.get(15).toString(),UUID.randomUUID());
                registry.execute(reader,Operation.READ,null,ordered.get(31).toString(),UUID.randomUUID());
            });
        }
    }

    @org.junit.jupiter.params.ParameterizedTest(name = "{0} production publication and discovery")
    @org.junit.jupiter.params.provider.ValueSource(strings = {"MCP", "A2A"})
    void externalProductionPublicationAndDiscovery(String origin) throws Exception {
        externalOriginPublication(origin, false);
    }

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(strings = {"MCP", "A2A"})
    void protocolNativePublication(String origin) throws Exception {
        externalOriginPublication(origin, true);
    }

    private static void benchmark(String name, Runnable request) {
        for (int i = 0; i < 3; i++) request.run();
        var times = new long[12];
        int timeouts = 0;
        var process = (com.sun.management.OperatingSystemMXBean)
                java.lang.management.ManagementFactory.getOperatingSystemMXBean();
        long cpu = process.getProcessCpuTime();
        long heap = java.lang.management.ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed();
        for (int i = 0; i < times.length; i++) {
            long start = System.nanoTime();
            try { request.run(); }
            catch (IllegalStateException failure) {
                if (!"DISCOVERY_TIMEOUT".equals(failure.getMessage())) throw failure;
                timeouts++;
            }
            times[i] = System.nanoTime() - start;
        }
        java.util.Arrays.sort(times);
        System.out.printf(java.util.Locale.ROOT,
                "AR7_BENCH %s median=%.3f p95=%.3f max=%.3f timeouts=%d cpuMs=%.3f heapDeltaBytes=%d%n",
                name,(times[5]+times[6])/2e6,times[11]/1e6,times[11]/1e6,timeouts,
                (process.getProcessCpuTime()-cpu)/1e6,
                java.lang.management.ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed()-heap);
    }

    private static void concurrentReplay(UUID registration, java.util.concurrent.Callable<UUID> submit)
            throws Exception {
        try (var pool = java.util.concurrent.Executors.newVirtualThreadPerTaskExecutor()) {
            var barrier = new java.util.concurrent.CyclicBarrier(2);
            java.util.concurrent.Callable<UUID> task = () -> {
                barrier.await(10, java.util.concurrent.TimeUnit.SECONDS);
                return submit.call();
            };
            var first = pool.submit(task);
            var second = pool.submit(task);
            assertEquals(registration, first.get());
            assertEquals(registration, second.get());
        }
    }

    private static void retrySupplement(RegistrationService service, ResourceServer.Principal actor, String origin,
            UUID registration, String skill, String evidence) {
        byte[] bytes = evidence.getBytes(StandardCharsets.UTF_8);
        if ("MCP".equals(origin))
            service.supplementMcp(actor,registration,skill,UUID.randomUUID(),bytes,UUID.randomUUID());
        else service.supplementA2a(actor,registration,skill,UUID.randomUUID(),bytes,UUID.randomUUID());
    }

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(strings = {"MCP", "A2A"})
    void assistedRegistrationRestart(String origin) throws Exception {
        externalOriginPublication(origin,true,true);
    }

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(strings = {"retire","revise","inflight","low","missing"})
    void assistedDependencyChange(String change) throws Exception {
        externalOriginPublication("MCP",true,true,change);
    }

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(strings = {"MCP", "A2A"})
    void uncalibratedExternal(String origin) throws Exception {
        externalOriginPublication(origin,true,true,"bound");
    }

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(strings = {"MCP", "A2A"})
    void wrongCertainExternal(String origin) throws Exception {
        externalOriginPublication(origin,true,true,"wrong");
    }

    private static void enableAutomaticReview(SemanticRegistry registry) {
        var policy = registry.approvalPolicy();
        if (!policy.automaticApprovals())
            registry.configureApprovals(policy.revision(),true,UUID.randomUUID(),() -> {});
        assertTrue(registry.approvalPolicy().automaticApprovals());
    }

    // Cancellation and orchestration are different operations even when the words overlap.
    // The test oracle knows this independently of the model's explanation and score.
    private void verifyWrongProposal(Tdb2KnowledgeStore store, Installation installation, RSAKey key,
            UUID id, UUID originalHead, String composition, String capability, String sourceResource) throws Exception {
        var security = configuredVerifier(directory.resolve("karabakom.yaml"));
        var registry = SemanticRegistry.fromStorage(security,store,installation.registrationAssignments());
        var q = store.qualification(id).orElseThrow();
        assertEquals("EXCEPTION_TRIAGE",q.state());
        assertTrue(registry.approvalPolicy().automaticApprovals());
        assertTrue(store.automaticTasks(8).isEmpty());
        assertEquals(0,registry.processApprovals(8));
        var reviewer = security.authenticate(issueHuman(key,"reviewer","independent-reviewer",
                "registry:read registry:approve"),UUID.randomUUID());
        var detail = (Map<?,?>)registry.approvals(reviewer,Map.of("queue","triage",
                "registration",id.toString(),"qualificationRevision",q.id().toString()),
                UUID.randomUUID(),new ProviderReadBudget());
        assertEquals("CALIBRATION_UNAVAILABLE",detail.get("category"));
        var item = (Map<?,?>)((List<?>)detail.get("items")).getFirst();
        assertEquals("AI",item.get("matchingSource"));
        var proof = (SemanticClassification.Evidence)item.get("assistance");
        assertEquals(SemanticClassification.Outcome.MATCH,proof.outcome());
        assertEquals(capability,proof.selected().iri());
        assertEquals(0,java.math.BigDecimal.ONE.compareTo(proof.confidence()));
        assertTrue(item.get("description").toString().toLowerCase(Locale.ROOT).contains("cancel"));
        var correlation = UUID.randomUUID();
        assertEquals("QUALIFICATION_STALE",assertThrows(IllegalStateException.class,() ->
                registry.confirmNative(reviewer,id,q.id(),"0".repeat(64),correlation)).getMessage());
        assertEquals("QUALIFICATION_STALE",assertThrows(IllegalStateException.class,() ->
                registry.confirmAssisted(reviewer,id,q.id(),"0".repeat(64),null,null,UUID.randomUUID(),
                        UUID.randomUUID())).getMessage());
        assertEquals(q.id(),store.qualification(id).orElseThrow().id());
        assertTrue(store.confirmation(id).isEmpty());
        assertTrue(store.latest(id).filter(d -> d.state().equals("PUBLISHED")).isEmpty());
        assertEquals(originalHead,store.current().id());
        var search = security.authenticate(issue(key,"search","discovery:read describe:read"),UUID.randomUUID());
        var grants = security.discoveryGrant(search,true,UUID.randomUUID()).resources();
        assertTrue(grants.containsAll(List.of(sourceResource,capability)));
        try (var runtime = new org.karabakom.runtime.RuntimeRegistry(store,security,
                installation.registrationAssignments(),
                new org.karabakom.setup.RuntimePolicy(true,90,30,16,16,8,8,64,4096,10,60))) {
            var discovery = new org.karabakom.discovery.DiscoveryService(store,security,runtime,
                    installation.registrationAssignments(),installation.discoveryPolicy().orElseThrow(),registry);
            var results = discovery.search(search,new org.karabakom.discovery.DiscoveryService.Request(
                    composition,capability,16,List.of(),List.of(),Set.of(),true,null,
                    new org.karabakom.discovery.UsageEligibility.Requirement(null,null),null,true),UUID.randomUUID());
            assertTrue(results.compatible().isEmpty());
            assertTrue(results.conditional().isEmpty());
            assertTrue(results.rejected().isEmpty());
        }
    }

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(strings = {"MCP", "A2A"})
    void externalOfferingIsolation(String origin) throws Exception {
        externalOriginPublication(origin,false,false,"isolation");
    }

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(strings = {"NATIVE","OPENAPI","MCP","A2A"})
    void removedOutputCorrection(String origin) throws Exception {
        if (origin.equals("NATIVE") || origin.equals("OPENAPI"))
            nativeAndOpenApi(false,false,false,false,origin);
        else externalOriginPublication(origin,false,false,"archive");
    }

    private void checkOutputRemoval(String origin, RSAKey key, ContractSource source, String revision,
            String document, String supplement, String concept, String edition) throws Exception {
        boolean nativeContract = origin.equals("NATIVE");
        String client = nativeContract ? "native" : origin.equals("OPENAPI") ? "api" : "external";
        String offering = null;
        RegistryJournal.Correction original = null;
        var receipts = new HashSet<UUID>();
        for (int step = 0; step < 3; step++) {
            String field = step == 1 ? "newReceipt" : "garagePaint";
            String payload = unknownReceipt(document).replace("garagePaint",field);
            try (var service = RegistrationService.open(directory)) {
                var correlation = UUID.randomUUID();
                var provider = service.authenticate(issue(key,client,"registration:submit registration:read"
                        + (nativeContract ? "" : " integration:write integration:read")),correlation);
                var registry = (SemanticRegistry)service.attach(SemanticRegistry::new);
                var journal = attachedJournal(service,registry);
                if (step == 1) assertEquals(List.of(original),List.copyOf(journal.corrections(Set.of(offering)).values()));
                if (step == 2) assertTrue(journal.corrections(Set.of(offering)).isEmpty());
                String version = "archive-" + step;
                byte[] bytes = payload.getBytes(StandardCharsets.UTF_8);
                var receipt = nativeContract
                        ? service.submit(provider,"1",revision,version,bytes,correlation).receipt().registrationId()
                        : service.submitTechnical(provider,source,UUID.randomUUID(),revision,version,bytes,correlation)
                                .receipt().registrationId();
                assertTrue(receipts.add(receipt),"Expected a fresh inventory receipt");
                if (origin.equals("A2A")) retrySupplement(service,provider,origin,receipt,"OrchestrateInternalWork",
                        unknownReceipt(supplement).replace("garagePaint",field));
                if (nativeContract) registry.qualifyNative(provider,receipt,correlation);
                else registry.qualifyTechnical(provider,receipt,correlation);
                var page = journal.offeringPage(receipt,null,0);
                assertEquals(1,page.items().size());
                var item = page.items().getFirst();
                if (step == 0) offering = item.offeringId();
                assertEquals(offering,item.offeringId());
                assertNotNull(item.assessmentId(),item.reason());
                assertEquals("TRIAGE",item.outcome(),item.reason());
                assertNull(item.reviewId());
                var author = service.authenticate(issueHuman(key,"reviewer","independent-reviewer",
                        "registry:read registry:approve"),correlation);
                var request = new HashMap<>(Map.of("action","TARGETS","generation",page.generation().toString(),
                        "offset","0","offering",offering,"revision",item.revisionId(),"assessment",item.assessmentId()));
                var detail = (Map<?,?>)registry.triage(author,receipt,request,correlation);
                var outputs = ((List<?>)detail.get("targets")).stream().map(t -> (Map<?,?>)t)
                        .filter(t -> "OUTPUT".equals(t.get("category"))).toList();
                assertEquals(1,outputs.size());
                var output = outputs.getFirst();
                assertTrue(output.get("path").toString().contains(field),output::toString);
                if (step == 0) {
                    request.putAll(Map.of("action","SET_OVERRIDE","selector",output.get("selector").toString(),
                            "concept",concept,"edition",edition,"version","NONE","reason","Reviewed receipt meaning"));
                    original = (RegistryJournal.Correction)registry.triage(author,receipt,request,correlation);
                    assertEquals(output.get("selector"),original.selector());
                } else {
                    assertEquals(step == 2,original.selector().equals(output.get("selector")));
                    assertTrue(journal.corrections(Set.of(offering)).isEmpty());
                }
            }
        }
    }

    private void checkExternalIsolation(String origin, ContractSource source, RSAKey key,
            String document, String revision, String skill, String supplement) throws Exception {
        boolean mcp = origin.equals("MCP");
        var root = com.google.gson.JsonParser.parseString(document).getAsJsonObject();
        var page = mcp ? com.google.gson.JsonParser.parseString(root.get("page0").getAsString())
                .getAsJsonObject() : root;
        var operations = mcp ? page.getAsJsonObject("result").getAsJsonArray("tools")
                : page.getAsJsonArray("skills");
        var sibling = operations.get(0).getAsJsonObject().deepCopy();
        sibling.addProperty("name","PaintGarage");
        sibling.addProperty("description","Paint a garage.");
        if (!mcp) sibling.addProperty("id","PaintGarage");
        operations.add(sibling);
        if (mcp) root.addProperty("page0",page.toString());
        String expected = mcp ? skill : "skill-" + SemanticRegistry.digest(skill.getBytes(StandardCharsets.UTF_8));
        try (var service = RegistrationService.open(directory)) {
            var provider = service.authenticate(issue(key,"external",
                    "registration:submit registration:read integration:write integration:read"),UUID.randomUUID());
            var registry = (SemanticRegistry)service.attach(SemanticRegistry::new);
            for (boolean shared : List.of(false,true)) {
                String payload = root.toString();
                String schema = supplement;
                if (shared) {
                    payload = unknownReceipt(payload);
                    schema = unknownReceipt(schema);
                }
                var attempt = UUID.randomUUID();
                var bytes = payload.getBytes(StandardCharsets.UTF_8);
                var id = service.submitTechnical(provider,source,attempt,revision,"pair-"+shared,
                        bytes,UUID.randomUUID()).receipt().registrationId();
                if (!mcp) for (String name : List.of(skill,"PaintGarage"))
                    retrySupplement(service,provider,origin,id,name,schema.replace(skill,name));
                assertEquals(shared ? "EXCEPTION_TRIAGE" : "OFFERING_RESULTS",registry.qualifyTechnical(provider,id,UUID.randomUUID()));
                var items = service.offerings(provider,id,null,0,UUID.randomUUID()).items();
                assertEquals(2,items.size());
                assertEquals(1,items.stream().filter(item -> expected.equals(item.selector())).count());
                for (var item : items) {
                    boolean ready = !shared && expected.equals(item.selector());
                    assertEquals(ready ? "ACCEPTANCE" : "TRIAGE",item.outcome(),item.selector());
                    assertEquals(ready,item.reviewId()!=null);
                }
                assertEquals(id,service.submitTechnical(provider,source,attempt,revision,"pair-"+shared,
                        bytes,UUID.randomUUID()).receipt().registrationId());
            }
        }
    }

    private static String unknownReceipt(String schema) {
        return schema.replace("workReceipt","garagePaint").replace("work receipt","garage paint")
                .replace("Recorded completion of governed internal work.","Paint for a garage.");
    }

    private void externalOriginPublication(String origin, boolean minimal) throws Exception {
        externalOriginPublication(origin,minimal,false);
    }

    private void externalOriginPublication(String origin, boolean minimal, boolean assisted) throws Exception {
        externalOriginPublication(origin,minimal,assisted,null);
    }

    private void externalOriginPublication(String origin, boolean minimal, boolean assisted, String change) throws Exception {
        String sourceResource = "urn:fixture:external:source";
        String namespace = "urn:fixture:work:";
        String grant = EnterpriseSemanticCatalog.namespaceGrant(namespace);
        var adapter = origin.equals("MCP") ? new org.karabakom.integration.McpCatalogAdapter()
                : new org.karabakom.integration.A2aCardAdapter();
        var format = new IntegrationAdapter.Format(origin.toLowerCase(Locale.ROOT), "application/json",
                origin.equals("MCP") ? "2026-07-28" : "1.0.1");
        var source = new ContractSource(gateway == null ? UUID.randomUUID()
                : UUID.fromString("00000000-0000-0000-0000-000000000033"),
                origin.equals("MCP") ? "https://provider.example/mcp" : "https://agent.example/a2a",
                format, adapter.identity());
        String pin = java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256")
                .digest(new com.google.gson.Gson().toJson(source).getBytes(StandardCharsets.UTF_8)));
        String config = """
                karabakom:
                  setup: {version: 1}
                  persistence: {version: 1, type: tdb2, directory: db}
                  discovery: {version: 1, enabled: true, deadline-millis: 2000}
                  security:
                    version: 1
                    authentication: {type: oauth2-jwt, issuer-uri: https://issuer.example, audience: test, principal-claim: client_id, jwks-file: keys.json, web-public-client-id: studio-web, required-scopes: [openid]}
                    authorization:
                      operators:
                        steward: {permissions: ['registry:read','registry:declaration'], resources: ['%s','urn:karabakom:catalog:standard-read']}
                        application-uniqueness: {permissions: ['registry:read'], resources: ['%s','urn:karabakom:catalog:standard-read']}
                        application-assessor: {permissions: ['registry:read','registry:validate'], resources: ['%s','%s','urn:karabakom:catalog:standard-read']}
                        application-publisher: {permissions: ['registry:publish'], resources: ['%s','%s','urn:karabakom:catalog:standard-read']}
                        reviewer: {permissions: ['registry:read','registry:approve'], resources: ['%s','%s','urn:karabakom:catalog:standard-read']}
                      human-operators:
                        independent-reviewer: {permissions: ['registry:read','registry:approve'], resources: ['%s','%s','urn:karabakom:catalog:standard-read']}
                      consumers:
                        search: {enabled: true, permissions: ['discovery:read','describe:read'], allow-unavailable: true, resources: ['%s','%sOrchestrateInternalWork']}
                      providers:
                        external: {principal: external, enabled: true, permissions: ['registration:submit','registration:read','integration:write','integration:read'], allowed-resource-namespaces: ['urn:fixture:external:']}
                        other: {principal: other, enabled: true, permissions: ['registration:submit','registration:read','integration:write','integration:read'], allowed-resource-namespaces: ['urn:fixture:other:']}
                  registration:
                    version: 1
                    import-sources: {'%s': '%s'}
                    import-configurations: {'%s': '%s'}
                    assignments: {'%s': external}
                """.formatted(grant, grant, sourceResource, grant, sourceResource, grant, sourceResource, grant,
                sourceResource, grant, sourceResource, namespace, sourceResource, source.id(), source.id(), pin, sourceResource);
        boolean wrong = "wrong".equals(change);
        if (wrong) config = config.replace("      operators:\n","      operators:\n"
                + "        application-approver: {permissions: ['registry:read','registry:approve'], resources: ['"
                + sourceResource + "','" + grant + "','urn:karabakom:catalog:standard-read']}\n");
        var key = new RSAKeyGenerator(2048).keyID("external").algorithm(JWSAlgorithm.RS256)
                .keyUse(KeyUse.SIGNATURE).generate();
        Files.writeString(directory.resolve("keys.json"), new JWKSet(key.toPublicJWK()).toString());
        Files.writeString(directory.resolve("karabakom.yaml"), config);
        var installation = new Installation(directory);
        installation.apply();
        var capability = new EnterpriseSemanticCatalog.Definition(namespace, "OrchestrateInternalWork",
                EnterpriseSemanticCatalog.Kind.CAPABILITY, "Orchestrate internal work",
                "Coordinate a governed internal work sequence.", null, null);
        var outputMeaning = new EnterpriseSemanticCatalog.Definition(namespace, "WorkReceipt",
                EnterpriseSemanticCatalog.Kind.OWL_CLASS, "work receipt",
                "Recorded completion of governed internal work.", null, null);
        String outputEdition;
        UUID externalHead;
        String composition;
        try (var store = Tdb2KnowledgeStore.create(installation)) {
            composition = store.current().metadata().composition();
            var security = configuredVerifier(directory.resolve("karabakom.yaml"));
            var steward = security.authenticate(issue(key,"steward","registry:read registry:declaration"),UUID.randomUUID());
            var catalog = new EnterpriseSemanticCatalog(store,security);
            var head = store.current().id();
            catalog.resolve(steward,head,capability,new EnterpriseSemanticCatalog.Adjudication(
                    EnterpriseSemanticCatalog.MeaningDecision.ESTABLISHED_NEW_MEANING,null,null,Set.of(),
                    "Steward confirms a distinct internal work capability.",
                    new EnterpriseSemanticCatalog.NoveltyEvidence(head,capability,
                            "Coordinate governed internal work.","Produce the requested coordinated outcome.",
                            "Enterprise internal work context.","Distinct governed sequence of work.",
                            Set.of(),Set.of(),Set.of())),null,UUID.randomUUID());
            head = store.current().id();
            outputEdition = catalog.resolve(steward,head,outputMeaning,new EnterpriseSemanticCatalog.Adjudication(
                    EnterpriseSemanticCatalog.MeaningDecision.ESTABLISHED_NEW_MEANING,null,null,Set.of(),
                    "Steward confirms a distinct work receipt meaning.",
                    new EnterpriseSemanticCatalog.NoveltyEvidence(head,outputMeaning,
                            "Represent a completed work receipt.","Return its structured outcome.",
                            "Governed work result context.","Distinct result record meaning.",
                            Set.of(),Set.of(),Set.of())),null,UUID.randomUUID()).graph();
            externalHead = store.current().id();
        }
        String input = """
                {"type":"object","properties":{"minimumCardinality":{"type":"integer","title":"minimum cardinality",
                "description":"Specifies the least number of occurrences of this slot in a conforming exchange."}},
                "required":["minimumCardinality"],"additionalProperties":false}
                """.trim();
        String output = """
                {"type":"object","properties":{"workReceipt":{"type":"object","title":"work receipt",
                "description":"Recorded completion of governed internal work.","additionalProperties":false}},
                "required":["workReceipt"],"additionalProperties":false}
                """.trim();
        String skill = "OrchestrateInternalWork";
        String description = "Coordinate a governed internal work sequence.";
        String document;
        String incompleteMcp = null;
        String supplement = """
                {"skillId":"%s","schemaDialect":"json-schema-2020-12","inputSchema":%s,"outputSchema":%s}
                """.formatted(skill,input,output);
        if (origin.equals("MCP")) {
            String discover = """
                    {"jsonrpc":"2.0","id":1,"result":{"supportedVersions":["2026-07-28"],
                    "capabilities":{"tools":{}},"ttlMs":0,"cacheScope":"private","resultType":"complete"}}
                    """;
            String page = """
                    {"jsonrpc":"2.0","id":1,"result":{"tools":[{"name":"%s","description":"%s",
                    "inputSchema":%s,"outputSchema":%s}],"ttlMs":0,"cacheScope":"private"}}
                    """.formatted(skill,description,input,output);
            if (minimal) page = page.replace(",\"outputSchema\":" + output,"");
            document = new com.google.gson.Gson().toJson(Map.of("discover",discover,"page0",page));
            incompleteMcp = new com.google.gson.Gson().toJson(Map.of("discover",discover,
                    "page0",page.replace(",\"outputSchema\":" + output,"")));
        } else document = """
                {"name":"Agent","description":"Coordinate governed work","version":"7","capabilities":{},
                "securitySchemes":{"bearer":{"type":"http","scheme":"bearer"}},
                "securityRequirements":[{"schemes":{"bearer":{"list":[]}}}],
                "supportedInterfaces":[{"url":"https://agent.example/a2a","protocolBinding":"JSONRPC","protocolVersion":"1.0"}],
                "defaultInputModes":["application/json"],"defaultOutputModes":["application/json"],
                "skills":[{"id":"%s","name":"Orchestrate internal work","description":"%s","tags":[]}]}
                """.formatted(skill,description);
        String revision = origin.equals("MCP") ? format.version() : "7";
        if ("archive".equals(change)) {
            checkOutputRemoval(origin,key,source,revision,document,supplement,outputMeaning.iri(),outputEdition);
            return;
        }
        if ("isolation".equals(change)) {
            checkExternalIsolation(origin,source,key,document,revision,skill,supplement);
            return;
        }
        UUID attempt = UUID.randomUUID();
        if (assisted) {
            var alternative = document.replace(skill,wrong ? "CancelTasks" : "ArrangeTasks")
                    .replace("Orchestrate internal work",wrong ? "Cancel tasks" : "Arrange tasks")
                    .replace(description,wrong ? "Cancel scheduled work." : "Schedule work.");
            UUID id;
            var inferenceGate = "inflight".equals(change) ? new java.util.concurrent.CountDownLatch(1) : null;
            try (var service = RegistrationService.open(directory);
                 var jobs = gateway == null ? simulatedCapability(inferenceGate,simulatedDelay,change) : null) {
                var provider = service.authenticate(issue(key,"external",
                        "registration:submit registration:read integration:write integration:read"),UUID.randomUUID());
                var registry = syntheticCatalog == null ? QualificationCrashTest.attach(service)
                        : (SemanticRegistry)service.attach(syntheticCatalog);
                try (var binding = bindGateway(service,registry)) {
                    if (wrong) enableAutomaticReview(registry);
                    if (jobs != null) registry.isolatedAssistance(jobs);
                    var bean = (com.sun.management.ThreadMXBean)java.lang.management.ManagementFactory.getThreadMXBean();
                    var process = (com.sun.management.OperatingSystemMXBean)
                            java.lang.management.ManagementFactory.getOperatingSystemMXBean();
                    long allocated = bean.getTotalThreadAllocatedBytes();
                    long cpu = process.getProcessCpuTime();
                    long start = System.nanoTime();
                    var payload = new com.google.gson.Gson().toJson(Map.of("source",source,"attempt",attempt,
                            "revision",revision,"key","assisted","documentBase64",Base64.getEncoder()
                                    .encodeToString(alternative.getBytes(StandardCharsets.UTF_8))));
                    id = org.karabakom.registration.QualificationListener.submit(service,registry,issue(key,"external",
                            "registration:submit registration:read integration:write integration:read"),
                            "/" + format.sourceType(),null,payload.getBytes(StandardCharsets.UTF_8));
                    if (inferenceGate != null) {
                        assertTrue(inferenceGate.await(10,java.util.concurrent.TimeUnit.SECONDS));
                        var steward = service.authenticate(issue(key,"steward","registry:read registry:declaration"),
                                UUID.randomUUID());
                        var owner = new java.util.concurrent.atomic.AtomicReference<Tdb2KnowledgeStore>();
                        service.attach((RegistrationService.ManagementFactory)(security,store,owners) -> {
                            owner.set((Tdb2KnowledgeStore)store);
                            new EnterpriseSemanticCatalog(store,security).retire(steward,store.current().id(),
                                    capability.iri(),UUID.randomUUID());
                            return registry;
                        });
                        long stop = System.nanoTime()+10_000_000_000L;
                        while (jobs.active(id) && System.nanoTime()<stop) Thread.sleep(10);
                        assertFalse(jobs.active(id));
                        assertEquals(1,jobs.metrics().calls());
                        assertEquals("EXCEPTION_TRIAGE",owner.get().qualification(id).orElseThrow().state());
                        assertTrue(owner.get().confirmation(id).isEmpty());
                        assertFalse(owner.get().latest(id).filter(d -> d.state().equals("PUBLISHED")).isPresent());
                        return;
                    }
                    if (jobs == null) {
                        // A bounded test watchdog only. Observe the worker without replaying the registration.
                        long until = System.nanoTime()+120_000_000_000L;
                        while (gatewayStore.qualification(id).filter(q -> q.evidence().contains("\"CLASSIFIED\""))
                                .isEmpty() && System.nanoTime() < until) Thread.sleep(100);
                        var classified = gatewayStore.qualification(id).orElseThrow();
                        assertEquals("EXCEPTION_TRIAGE",classified.state());
                        assertTrue(classified.evidence().contains("CALIBRATION_UNAVAILABLE"));
                    } else {
                        awaitAssisted(jobs,id);
                        if (wrong || "bound".equals(change) || "low".equals(change) || "missing".equals(change)) {
                            assertEquals("EXCEPTION_TRIAGE",registry.qualifyTechnical(provider,id,UUID.randomUUID()));
                            assertEquals(1,jobs.metrics().calls());
                        } else {
                            System.out.printf(Locale.ROOT,"D34J %s elapsedMs=%.3f cpuMs=%.3f allocated=%d %s%n",origin,
                                    (System.nanoTime()-start)/1e6,(process.getProcessCpuTime()-cpu)/1e6,
                                    bean.getTotalThreadAllocatedBytes()-allocated,jobs.metrics());
                            long retry = System.nanoTime();
                            assertEquals("PENDING_CONFIRMATION",registry.qualifyTechnical(provider,id,UUID.randomUUID()));
                            System.out.printf(Locale.ROOT,"D34J %s replayMs=%.3f%n",origin,(System.nanoTime()-retry)/1e6);
                            assertEquals(1,jobs.metrics().calls());
                        }
                    }
                }
            }
            try (var reopened = Tdb2KnowledgeStore.openOwned(installation)) {
                if (wrong) {
                    verifyWrongProposal(reopened,installation,key,id,externalHead,composition,capability.iri(),sourceResource);
                    return;
                }
                var q = reopened.qualification(id).orElseThrow();
                if ("bound".equals(change) || "low".equals(change) || "missing".equals(change)) {
                    assertEquals("EXCEPTION_TRIAGE",q.state());
                    String reason = "bound".equals(change) ? "CALIBRATION_UNAVAILABLE"
                            : "low".equals(change) ? "LOW_CONFIDENCE" : "CONFIDENCE_UNAVAILABLE";
                    assertTrue(q.evidence().contains(reason));
                    assertTrue(reopened.confirmation(id).isEmpty());
                    assertTrue(reopened.latest(id).filter(d -> d.state().equals("PUBLISHED")).isEmpty());
                    var security = configuredVerifier(directory.resolve("karabakom.yaml"));
                    var registry = SemanticRegistry.fromStorage(security,reopened,installation.registrationAssignments());
                    var actor = security.authenticate(issue(key,"external",
                            "registration:submit registration:read integration:write integration:read"),UUID.randomUUID());
                    assertEquals("EXCEPTION_TRIAGE",registry.qualifyTechnical(actor,id,UUID.randomUUID()));
                    assertEquals(q.id(),reopened.qualification(id).orElseThrow().id());
                    var reviewer = security.authenticate(issueHuman(key,"reviewer","independent-reviewer",
                            "registry:read registry:approve"),UUID.randomUUID());
                    var detail = (Map<?,?>)registry.approvals(reviewer,Map.of("queue","triage",
                            "registration",id.toString(),"qualificationRevision",q.id().toString()),
                            UUID.randomUUID(),new ProviderReadBudget());
                    assertEquals(reason,detail.get("category"));
                    var item = (Map<?,?>)((List<?>)detail.get("items")).getFirst();
                    assertEquals("CAPABILITY",item.get("category"));
                    assertEquals("AI",item.get("matchingSource"));
                    assertEquals(1,((List<?>)item.get("meanings")).size());
                    return;
                }
                if (gateway != null) {
                    var security = configuredVerifier(directory.resolve("karabakom.yaml"));
                    var registry = SemanticRegistry.fromStorage(security,reopened,installation.registrationAssignments());
                    try (var restored = gateway.bind(reopened,registry)) {
                        assertEquals("EXCEPTION_TRIAGE",q.state());
                        assertTrue(q.evidence().contains("CALIBRATION_UNAVAILABLE"));
                        assertTrue(q.evidence().contains("Schedules work."));
                        assertTrue(reopened.confirmation(id).isEmpty());
                        assertTrue(reopened.latest(id).filter(d -> d.state().equals("PUBLISHED")).isEmpty());
                    }
                    return;
                }
                assertEquals("PENDING_CONFIRMATION",q.state(),q.evidence());
                assertTrue(q.evidence().contains(SemanticClassification.VERSION));
                assertTrue(reopened.confirmation(id).isEmpty());
                assertTrue(reopened.latest(id).filter(d -> d.state().equals("PUBLISHED")).isEmpty());
                var approval = new java.util.concurrent.atomic.AtomicBoolean(true);
                var catalogVisible = new java.util.concurrent.atomic.AtomicBoolean(true);
                var security = configuredVerifier(directory.resolve("karabakom.yaml"),() -> true,
                        approval::get,catalogVisible::get);
                var registry = SemanticRegistry.fromStorage(security,reopened,installation.registrationAssignments());
                try (var restored = gateway == null ? null : gateway.bind(reopened,registry)) {
                    var actor = security.authenticate(issue(key,"external",
                            "registration:submit registration:read integration:write integration:read"),UUID.randomUUID());
                    assertEquals("PENDING_CONFIRMATION",registry.qualifyTechnical(actor,id,UUID.randomUUID()));
                    assertEquals(q.id(),reopened.qualification(id).orElseThrow().id());
                    var reviewer = security.authenticate(issueHuman(key,"reviewer","independent-reviewer",
                            "registry:read registry:approve"),UUID.randomUUID());
                    String digest = com.google.gson.JsonParser.parseString(q.evidence()).getAsJsonObject()
                            .get("digest").getAsString();
                    var details = (Map<?,?>)registry.approvals(reviewer,Map.of("registration",id.toString(),
                            "qualificationRevision",q.id().toString(),"associationDigest",digest,"section","proposal"),
                            UUID.randomUUID(),new ProviderReadBudget());
                    assertEquals(false,details.get("canApprove"));
                    assertTrue(new com.google.gson.Gson().toJson(details).contains("Schedules work."));
                    assertEquals("ASSISTED_REVIEW_REQUIRED",assertThrows(IllegalStateException.class,() ->
                            registry.confirmNative(reviewer,id,q.id(),digest,UUID.randomUUID())).getMessage());
                    assertTrue(reopened.confirmation(id).isEmpty());
                    assertEquals(false,details.get("canConfirmAssisted"));
                    assertFalse(details.containsKey("inspection"));
                    registry.isolatedAssistedReview();
                    details = (Map<?,?>)registry.approvals(reviewer,Map.of("registration",id.toString(),
                            "qualificationRevision",q.id().toString(),"associationDigest",digest,"section","proposal"),
                            UUID.randomUUID(),new ProviderReadBudget());
                    assertEquals(true,details.get("canConfirmAssisted"));
                    assertTrue(((Number)details.get("assistedCount")).longValue() > 0);
                    assertTrue(new com.google.gson.Gson().toJson(details).contains("providerDescription"));
                    String matchFilter = ((Number)details.get("deterministicCount")).longValue() > 0 ? "MIXED" : "ASSISTED";
                    for (String filter : List.of(matchFilter,"AUTOMATIC")) {
                        var filtered = (Map<?,?>)registry.approvals(reviewer,Map.of("matchSource",filter),
                                UUID.randomUUID(),new ProviderReadBudget());
                        assertEquals(filter.equals(matchFilter),((List<?>)filtered.get("items")).stream()
                                .anyMatch(row -> id.equals(((Map<?,?>)row).get("registration"))));
                    }
                    assertTrue(new com.google.gson.Gson().toJson(details).contains("matchingSource"));
                    assertThrows(IllegalStateException.class,() -> registry.confirmAssisted(reviewer,id,q.id(),
                            digest,null,null,UUID.randomUUID(),UUID.randomUUID()));
                    assertEquals(false,details.get("more"));
                    var rows = new ArrayList<Object>();
                    var pageRequest = new HashMap<>(Map.of("registration",id.toString(),"qualificationRevision",
                            q.id().toString(),"associationDigest",digest,"section","proposal","pageSize","1"));
                    UUID next;
                    do {
                        pageRequest.put("offset",Integer.toString(rows.size()));
                        var page = (Map<?,?>)registry.approvals(reviewer,pageRequest,UUID.randomUUID(),new ProviderReadBudget());
                        var items = (List<?>)page.get("items");
                        assertEquals(1,items.size());
                        rows.addAll(items);
                        next = (UUID)page.get("inspection");
                        assertNotNull(next);
                        if (!Boolean.TRUE.equals(page.get("more"))) break;
                        // A continuation must still use the correct offset.
                        var skipped = new HashMap<>(pageRequest);
                        skipped.put("offset",Integer.toString(rows.size()+1));
                        skipped.put("inspection",next.toString());
                        if (rows.size()+1 < ((List<?>)details.get("items")).size())
                            assertThrows(IllegalStateException.class,() -> registry.approvals(reviewer,skipped,
                                    UUID.randomUUID(),new ProviderReadBudget()));
                        pageRequest.put("inspection",next.toString());
                    } while (rows.size() < 64);
                    assertEquals(details.get("items"),rows);
                    UUID inspection = next;
                    var reviewPin = Map.of("registration",id.toString(),"qualificationRevision",q.id().toString(),
                            "associationDigest",digest,"section","proposal");
                    approval.set(false);
                    var readOnly = (Map<?,?>)registry.approvals(reviewer,reviewPin,UUID.randomUUID(),new ProviderReadBudget());
                    assertEquals(rows,readOnly.get("items"));
                    assertEquals(false,readOnly.get("canConfirmAssisted"));
                    assertFalse(readOnly.containsKey("inspection"));
                    assertThrows(SecurityException.class,() -> registry.confirmAssisted(reviewer,id,q.id(),
                            digest,null,null,inspection,UUID.randomUUID()));
                    approval.set(true);
                    catalogVisible.set(false);
                    var hidden = (Map<?,?>)registry.approvals(reviewer,Map.of(),UUID.randomUUID(),new ProviderReadBudget());
                    assertEquals(List.of(),hidden.get("items"));
                    var hiddenFiltered = (Map<?,?>)registry.approvals(reviewer,Map.of("matchSource",matchFilter),
                            UUID.randomUUID(),new ProviderReadBudget());
                    assertEquals(List.of(),hiddenFiltered.get("items"));
                    assertEquals(false,hiddenFiltered.get("more"));
                    for (String section : List.of("proposal","evidence","validation","overview")) {
                        var denied = new HashMap<>(reviewPin);
                        denied.put("section",section);
                        assertThrows(SecurityException.class,() -> registry.approvals(reviewer,denied,
                                UUID.randomUUID(),new ProviderReadBudget()));
                    }
                    assertThrows(SecurityException.class,() -> registry.confirmAssisted(reviewer,id,q.id(),
                            digest,null,null,inspection,UUID.randomUUID()));
                    assertTrue(reopened.confirmation(id).isEmpty());
                    catalogVisible.set(true);
                    var firstPage = new HashMap<>(reviewPin);
                    firstPage.put("pageSize","1");
                    var refreshed = (Map<?,?>)registry.approvals(reviewer,firstPage,UUID.randomUUID(),new ProviderReadBudget());
                    UUID currentInspection = (UUID)refreshed.get("inspection");
                    if (change != null) {
                        var steward = security.authenticate(issue(key,"steward","registry:read registry:declaration"),
                                UUID.randomUUID());
                        var catalog = new EnterpriseSemanticCatalog(reopened,security);
                        UUID head = reopened.current().id();
                        if (change.equals("retire")) {
                            catalog.retire(steward,head,capability.iri(),UUID.randomUUID());
                        } else {
                            String graph = catalog.find(steward,head,capability.iri(),UUID.randomUUID()).orElseThrow().graph();
                            var revised = new EnterpriseSemanticCatalog.Definition(namespace,"OrchestrateInternalWork",
                                    EnterpriseSemanticCatalog.Kind.CAPABILITY,"Orchestrate internal work",
                                    "Coordinate a revised internal work sequence.",null,null);
                            catalog.revise(steward,head,graph,revised,UUID.randomUUID());
                        }
                        var queue = (Map<?,?>)registry.approvals(reviewer,Map.of(),UUID.randomUUID(),new ProviderReadBudget());
                        assertEquals(List.of(),queue.get("items"));
                        assertThrows(IllegalStateException.class,() -> registry.approvals(reviewer,reviewPin,
                                UUID.randomUUID(),new ProviderReadBudget()));
                        assertThrows(IllegalStateException.class,() -> registry.confirmAssisted(reviewer,id,q.id(),
                                digest,null,null,currentInspection,UUID.randomUUID()));
                        assertTrue(reopened.confirmation(id).isEmpty());
                        assertFalse(reopened.latest(id).filter(d -> d.state().equals("PUBLISHED")).isPresent());
                        return;
                    }
                    var startReview = new java.util.concurrent.CyclicBarrier(2);
                    java.util.concurrent.Callable<Boolean> confirm = () -> {
                        startReview.await(10,java.util.concurrent.TimeUnit.SECONDS);
                        try {
                            registry.confirmAssisted(reviewer,id,q.id(),digest,null,null,currentInspection,UUID.randomUUID());
                            return true;
                        } catch (IllegalStateException stale) {
                            assertEquals("QUALIFICATION_STALE",stale.getMessage());
                            return false;
                        }
                    };
                    try (var pool = java.util.concurrent.Executors.newVirtualThreadPerTaskExecutor()) {
                        var first = pool.submit(confirm);
                        var second = pool.submit(confirm);
                        assertNotEquals(first.get(),second.get());
                    }
                    assertTrue(reopened.confirmation(id).isPresent());
                    assertEquals("PUBLISHED",reopened.latest(id).orElseThrow().state());
                    String triples = com.google.gson.JsonParser.parseString(q.evidence()).getAsJsonObject()
                            .getAsJsonObject("publication").get("triples").getAsString();
                    String offering = triples.lines().filter(line -> line.contains("capability/realizesCapability"))
                            .map(line -> line.substring(1,line.indexOf('>'))).findFirst().orElseThrow();
                    UUID publishedHead = reopened.current().id();
                    assertTrue(registry.nativePublicationEligible(offering,publishedHead));
                    while (!reopened.backfillJournalEffects(256)) { /* cold-open derived verification */ }
                    var projections = new ProviderRegistry(reopened,registry,security,
                            installation.registrationAssignments(),null);
                    var mappings = projections.lightSectionPage(reviewer,"external",offering,
                            "MAPPING",null,16,null,"en",UUID.randomUUID(),new ProviderReadBudget());
                    assertTrue(mappings.items().stream().map(row -> (ProviderRegistry.Mapping)row.item())
                            .anyMatch(mapping -> "ASSISTED".equals(mapping.matchSource())
                                    && Boolean.TRUE.equals(mapping.humanConfirmed())));
                    String publicJson = new com.google.gson.Gson().toJson(mappings);
                    assertFalse(publicJson.contains("Schedules work.") || publicJson.contains("returnedModel"));
                    var published = reopened.latest(id).orElseThrow();
                    var confirmation = reopened.confirmation(id).orElseThrow();
                    long replayStart = System.nanoTime();
                    assertEquals("PUBLISHED",registry.qualifyTechnical(actor,id,UUID.randomUUID()));
                    System.out.printf(Locale.ROOT,"D34JB %s confirmedReplayMs=%.3f%n",origin,
                            (System.nanoTime()-replayStart)/1e6);
                    assertEquals(publishedHead,reopened.currentHead());
                    assertEquals(published,reopened.latest(id).orElseThrow());
                    assertEquals(confirmation,reopened.confirmation(id).orElseThrow());
                    assertEquals(q.id(),reopened.qualification(id).orElseThrow().id());
                    catalogVisible.set(false);
                    assertFalse(registry.nativePublicationEligible(offering,publishedHead));
                    catalogVisible.set(true);
                    assertTrue(registry.nativePublicationEligible(offering,publishedHead));
                }
            }
            return;
        }
        int port;
        try (var socket = new java.net.ServerSocket(0,1,java.net.InetAddress.getLoopbackAddress())) {
            port = socket.getLocalPort();
        }
        var child = new ProcessBuilder(Path.of(System.getProperty("java.home"),"bin","java").toString(),
                "-cp",System.getProperty("java.class.path"),RegistrationHttp.class.getName(),
                directory.toString(),Integer.toString(port),"local-reference")
                .redirectErrorStream(true).redirectOutput(directory.resolve("external-startup-child.log").toFile())
                .start();
        UUID registration;
        UUID missingTool = null;
        UUID retryAttempt = UUID.randomUUID();
        UUID supplementedMcpRegistration = null;
        UUID incompleteMcpAttempt = null;
        UUID mcpSupplementAttempt = null;
        try {
            var client = HttpClient.newHttpClient();
            var uri = URI.create("http://127.0.0.1:" + port + "/api/v1/registrations/"
                    + origin.toLowerCase(Locale.ROOT));
            awaitListener(child, client, uri);
            String body = new com.google.gson.Gson().toJson(Map.of(
                    "source",source,"attempt",attempt.toString(),"revision",revision,"key","startup",
                    "documentBase64",Base64.getEncoder().encodeToString(document.getBytes(StandardCharsets.UTF_8))));
            var request = HttpRequest.newBuilder(uri)
                    .header("Authorization","Bearer " + issue(key,"external",
                            "registration:submit registration:read integration:write integration:read"))
                    .header("Content-Type","application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body)).build();
            if (!minimal && origin.equals("MCP")) {
                String original = new com.google.gson.Gson().toJson(Map.of("source",source,"attempt",UUID.randomUUID(),
                        "revision",revision,"key","missing-tool","documentBase64",Base64.getEncoder()
                                .encodeToString(incompleteMcp.getBytes(StandardCharsets.UTF_8))));
                var missing = client.send(HttpRequest.newBuilder(request,(name,value) -> true)
                        .POST(HttpRequest.BodyPublishers.ofString(original)).build(),HttpResponse.BodyHandlers.ofString());
                assertEquals(202,missing.statusCode(),missing.body());
                missingTool = UUID.fromString(com.google.gson.JsonParser.parseString(missing.body())
                        .getAsJsonObject().get("registrationId").getAsString());
            }
            var response = client.send(request,HttpResponse.BodyHandlers.ofString());
            assertEquals(202,response.statusCode(),response.body());
            var receipt = com.google.gson.JsonParser.parseString(response.body()).getAsJsonObject();
            assertEquals("PRIVATE_QUALIFICATION",receipt.get("status").getAsString());
            registration = UUID.fromString(receipt.get("registrationId").getAsString());
            checkOfferingResponse(client, request, registration, key);
            var replay = client.send(request,HttpResponse.BodyHandlers.ofString());
            assertEquals(200,replay.statusCode(),replay.body());
            assertEquals(registration.toString(),com.google.gson.JsonParser.parseString(replay.body())
                    .getAsJsonObject().get("registrationId").getAsString());
            if (!minimal && origin.equals("A2A")) {
                var supplementUri = URI.create("http://127.0.0.1:" + port + "/api/v1/registrations/a2a/supplement");
                var supplementBody = new com.google.gson.Gson().toJson(Map.of(
                        "registration",registration.toString(),"skillId",skill,"attempt",UUID.randomUUID().toString(),
                        "documentBase64",Base64.getEncoder().encodeToString(supplement.getBytes(StandardCharsets.UTF_8))));
                var denied = client.send(HttpRequest.newBuilder(supplementUri)
                        .header("Authorization","Bearer " + issue(key,"other","registration:read"))
                        .header("Content-Type","application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(supplementBody)).build(),HttpResponse.BodyHandlers.ofString());
                assertEquals(403,denied.statusCode(),denied.body());
                var corrected = client.send(HttpRequest.newBuilder(supplementUri)
                        .header("Authorization","Bearer " + issue(key,"external",
                                "registration:submit registration:read integration:write integration:read"))
                        .header("Content-Type","application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(supplementBody)).build(),HttpResponse.BodyHandlers.ofString());
                assertEquals(202,corrected.statusCode(),corrected.body());
                assertEquals("PENDING_CONFIRMATION",com.google.gson.JsonParser.parseString(corrected.body())
                        .getAsJsonObject().get("state").getAsString());
            }
        } finally {
            child.destroy();
            if (!child.waitFor(15,java.util.concurrent.TimeUnit.SECONDS)) child.destroyForcibly();
        }
        var exceptions = new TreeSet<UUID>();
        if (missingTool != null) {
            try (var reopened = Tdb2KnowledgeStore.openOwned(installation)) {
                var old = reopened.qualification(missingTool).orElseThrow();
                assertEquals("PENDING_CONFIRMATION",old.state());
                assertFalse(old.evidence().contains("MISSING_OUTPUT_SCHEMA"));
                assertEquals("PENDING_CONFIRMATION",reopened.qualification(registration).orElseThrow().state());
                assertTrue(reopened.confirmation(registration).isEmpty());
            }
        }
        try (var service = RegistrationService.open(directory)) {
            var provider = service.authenticate(issue(key,"external",
                    "registration:submit registration:read integration:write integration:read"),UUID.randomUUID());
            var registry = (SemanticRegistry)service.attach(SemanticRegistry::new);
            var submitted = service.submitTechnical(provider,source,attempt,revision,"startup",
                    document.getBytes(StandardCharsets.UTF_8),UUID.randomUUID());
            assertFalse(submitted.created());
            assertEquals(registration,submitted.receipt().registrationId());
            assertEquals("PENDING_CONFIRMATION",registry.qualifyTechnical(provider,registration,UUID.randomUUID()));
            if (!minimal && origin.equals("A2A")) {
                var foreign = service.authenticate(issue(key,"other","registration:read"),UUID.randomUUID());
                assertThrows(SecurityException.class,() -> service.supplementA2a(foreign,registration,skill,
                        UUID.randomUUID(),supplement.getBytes(StandardCharsets.UTF_8),UUID.randomUUID()));
                assertThrows(IllegalArgumentException.class,() -> service.supplementA2a(provider,registration,
                        "wrong-skill",UUID.randomUUID(),supplement.getBytes(StandardCharsets.UTF_8),UUID.randomUUID()));
            } else if (!minimal) {
                incompleteMcpAttempt = UUID.randomUUID();
                var incomplete = service.submitTechnical(provider,source,incompleteMcpAttempt,revision,
                        "incomplete-output",incompleteMcp.getBytes(StandardCharsets.UTF_8),UUID.randomUUID());
                supplementedMcpRegistration = incomplete.receipt().registrationId();
                assertEquals("PENDING_CONFIRMATION",registry.qualifyTechnical(provider,
                        incomplete.receipt().registrationId(),UUID.randomUUID()));
                var foreign = service.authenticate(issue(key,"other","registration:read"),UUID.randomUUID());
                assertThrows(SecurityException.class, () -> service.supplementMcp(foreign,
                        incomplete.receipt().registrationId(),skill,UUID.randomUUID(),
                        supplement.getBytes(StandardCharsets.UTF_8),UUID.randomUUID()));
                assertThrows(IllegalArgumentException.class, () -> service.supplementMcp(provider,
                        incomplete.receipt().registrationId(),"wrong-tool",UUID.randomUUID(),
                        supplement.getBytes(StandardCharsets.UTF_8),UUID.randomUUID()));
                mcpSupplementAttempt = UUID.randomUUID();
                try (var pool = java.util.concurrent.Executors.newVirtualThreadPerTaskExecutor()) {
                    var start = new java.util.concurrent.CyclicBarrier(2);
                    var submissions = List.of(mcpSupplementAttempt, retryAttempt).stream().map(id -> pool.submit(() -> {
                        start.await(10, java.util.concurrent.TimeUnit.SECONDS);
                        return service.supplementMcp(provider, incomplete.receipt().registrationId(), skill, id,
                                supplement.getBytes(StandardCharsets.UTF_8), UUID.randomUUID());
                    })).toList();
                    for (var result : submissions) assertEquals("PENDING_CONFIRMATION", result.get());
                }
            }
        }
        try (var reopened = Tdb2KnowledgeStore.openOwned(installation)) {
            var q = ((RegistryJournal)reopened).qualification(registration).orElseThrow();
            assertEquals("PENDING_CONFIRMATION",q.state(),q.evidence());
            var evidence = com.google.gson.JsonParser.parseString(q.evidence()).getAsJsonObject();
            var targets = evidence.getAsJsonObject("identity").getAsJsonArray("targets");
            assertEquals(minimal ? origin.equals("MCP") ? 2 : 1 : 3,targets.size(),q.evidence());
            assertTrue(targets.asList().stream().anyMatch(t -> t.getAsJsonObject().get("canonical")
                    .getAsString().equals(capability.iri())));
            assertEquals(!minimal, targets.asList().stream().anyMatch(t -> t.getAsJsonObject().get("canonical")
                    .getAsString().equals(outputMeaning.iri())));
            String triples = evidence.getAsJsonObject("publication").get("triples").getAsString();
            var model = org.apache.jena.rdf.model.ModelFactory.createDefaultModel();
            try {
                org.apache.jena.riot.RDFDataMgr.read(model,new java.io.ByteArrayInputStream(
                        triples.getBytes(StandardCharsets.UTF_8)),org.apache.jena.riot.Lang.NTRIPLES);
                assertFalse(model.isEmpty());
            } finally { model.close(); }
            var security = configuredVerifier(directory.resolve("karabakom.yaml"));
            var actor = security.authenticate(issue(key,"external",
                    "registration:submit registration:read integration:write integration:read"),UUID.randomUUID());
            var acquisition = new org.karabakom.registry.acquisition.AuthorizedAcquisition(reopened,security,
                    List.of(new org.karabakom.registry.acquisition.AuthorizedAcquisition.Assignment("external",source)));
            assertArrayEquals(document.getBytes(StandardCharsets.UTF_8),acquisition.originalEvidence(actor,source.id(),attempt));
            if (!minimal && origin.equals("MCP")) {
                assertArrayEquals(incompleteMcp.getBytes(StandardCharsets.UTF_8),
                        acquisition.originalEvidence(actor,source.id(),incompleteMcpAttempt));
                var ownerGrant = acquisition.owner(actor, ResourceServer.Operation.IMPORT_READ, source.id());
                assertEquals(1,reopened.effectiveSupplements(ownerGrant,source.id(),incompleteMcpAttempt).size());
                assertEquals(Set.of(mcpSupplementAttempt,retryAttempt),Set.copyOf(reopened.supplementAttempts(ownerGrant,source.id(),
                        incompleteMcpAttempt)));
                var proof = com.google.gson.JsonParser.parseString(reopened.readReceipt(ownerGrant,source.id(),
                        mcpSupplementAttempt)).getAsJsonObject();
                assertEquals(skill,proof.get("skillId").getAsString());
                assertEquals(revision,proof.get("cardRevision").getAsString());
                assertEquals(java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256")
                        .digest(incompleteMcp.getBytes(StandardCharsets.UTF_8))),
                        proof.get("originalDigest").getAsString());
                assertArrayEquals(supplement.getBytes(StandardCharsets.UTF_8),reopened.readEvidence(ownerGrant,
                        source.id(),mcpSupplementAttempt,proof.get("supplementDigest").getAsString()));
            }
            String supplementalTriples = !minimal && origin.equals("MCP")
                    ? com.google.gson.JsonParser.parseString(((RegistryJournal)reopened)
                            .qualification(supplementedMcpRegistration).orElseThrow().evidence())
                            .getAsJsonObject().getAsJsonObject("publication").get("triples").getAsString()
                    : "";
            String generated = (triples + supplementalTriples).lines().filter(line -> line.startsWith("<"))
                    .map(line -> line.substring(1,line.indexOf('>'))).distinct()
                    .map(iri -> "'" + iri + "'").collect(java.util.stream.Collectors.joining(","));
            config = config.replace("resources: ['" + sourceResource + "','" + grant
                            + "','urn:karabakom:catalog:standard-read']}",
                    "resources: ['" + sourceResource + "','" + grant
                            + "','urn:karabakom:catalog:standard-read'," + generated + "]}");
            config = config.replace("'" + capability.iri() + "']}",
                    "'" + capability.iri() + "'," + generated + "]}");
        }
        Files.writeString(directory.resolve("karabakom.yaml"),config);
        try (var service = RegistrationService.open(directory)) {
            var provider = service.authenticate(issue(key,"external",
                    "registration:submit registration:read integration:write integration:read"),UUID.randomUUID());
            var registry = (SemanticRegistry)service.attach(SemanticRegistry::new);
            assertEquals("PENDING_CONFIRMATION",registry.qualifyTechnical(provider,registration,UUID.randomUUID()),
                    origin);
            if (!minimal && origin.equals("MCP"))
                assertEquals("PENDING_CONFIRMATION",registry.qualifyTechnical(provider,
                        supplementedMcpRegistration,UUID.randomUUID()));
        }
        try (var reopened = Tdb2KnowledgeStore.openOwned(installation)) {
            var security = configuredVerifier(directory.resolve("karabakom.yaml"));
            var registry = SemanticRegistry.fromStorage(security,reopened,installation.registrationAssignments());
            var reviewer = security.authenticate(issueHuman(key,"reviewer","independent-reviewer",
                    "registry:read registry:approve"),UUID.randomUUID());
            var q = ((RegistryJournal)reopened).qualification(registration).orElseThrow();
            String digest = com.google.gson.JsonParser.parseString(q.evidence()).getAsJsonObject().get("digest").getAsString();
            checkPending(registry,reviewer,registration,q.id(),digest);
            if (!minimal && origin.equals("MCP")) {
                var filters = new HashMap<>(Map.of("pageSize","1","matchSource","AUTOMATIC"));
                var expected = new TreeSet<>(List.of(registration,supplementedMcpRegistration));
                while (!expected.isEmpty()) {
                    var page = (Map<?,?>)registry.approvals(reviewer,filters,UUID.randomUUID(),new ProviderReadBudget());
                    var rows = (List<?>)page.get("items");
                    assertEquals(1,rows.size());
                    var returned = ((Map<?,?>)rows.getFirst()).get("registration");
                    assertEquals(expected.pollFirst(),returned);
                    assertEquals(!expected.isEmpty(),page.get("more"));
                    filters.put("head",page.get("head").toString());
                    filters.put("after",returned.toString());
                }
                var excluded = (Map<?,?>)registry.approvals(reviewer,Map.of("pageSize","1","matchSource","ASSISTED"),
                        UUID.randomUUID(),new ProviderReadBudget());
                assertEquals(List.of(),excluded.get("items"));
                assertEquals(false,excluded.get("more"));
            }
            assertEquals("PUBLISHED",((RegistryJournal.Decision)registry.confirmNative(reviewer,registration,
                    q.id(),digest,UUID.randomUUID())).state());
            String triples = com.google.gson.JsonParser.parseString(q.evidence()).getAsJsonObject()
                    .getAsJsonObject("publication").get("triples").getAsString();
            String offering = triples.lines().filter(line -> line.contains("capability/realizesCapability"))
                    .map(line -> line.substring(1,line.indexOf('>'))).findFirst().orElseThrow();
            assertTrue(registry.nativePublicationEligible(offering,reopened.current().id()));
            var listingReader = security.authenticate(issue(key,"reviewer","registry:read"),UUID.randomUUID());
            benchmark(origin + "-single-list", () -> registry.execute(listingReader,Operation.READ,
                    null,null,UUID.randomUUID()));
            var search = security.authenticate(issue(key,"search","discovery:read describe:read"),UUID.randomUUID());
            try (var runtime = new org.karabakom.runtime.RuntimeRegistry(reopened,security,
                    installation.registrationAssignments(),
                    new org.karabakom.setup.RuntimePolicy(true,90,30,16,16,8,8,64,4096,10,60))) {
                var discovery = new org.karabakom.discovery.DiscoveryService(reopened,security,runtime,
                        installation.registrationAssignments(),installation.discoveryPolicy().orElseThrow(),registry);
                assertThrows(SecurityException.class,() -> discovery.statistics(search,24,UUID.randomUUID()));
                var choices = discovery.choices(search,UUID.randomUUID());
                assertEquals(composition,choices.composition());
                assertThrows(SecurityException.class,() -> discovery.choices(listingReader,UUID.randomUUID()));
                if (!minimal) {
                    assertFalse(choices.inputs().isEmpty(),choices.toString());
                    assertFalse(choices.outputs().isEmpty(),choices.toString());
                    var lab = discovery.search(search,new org.karabakom.discovery.DiscoveryService.Request(
                            choices.composition(),null,choices.maxResults(),
                            List.of(new org.karabakom.discovery.ContractCompatibility.Field(
                                    choices.inputs().keySet().iterator().next(),null,null,null,null,null)),
                            List.of(new org.karabakom.discovery.ContractCompatibility.Field(
                                    choices.outputs().keySet().iterator().next(),null,null,null,null,null)),
                            Set.of(),true,null),UUID.randomUUID());
                    assertTrue(lab.compatible().stream().anyMatch(row -> row.offering().equals(offering)),lab.toString());
                }
                var inputMeaning = new org.karabakom.discovery.ContractCompatibility.Field(
                        offering.replace(":offering",":slot:0:meaning"),null,null,null,null,null);
                var outputField = new org.karabakom.discovery.ContractCompatibility.Field(
                        offering.replace(":offering",":slot:1:meaning"),null,null,null,null,null);
                var found = discovery.search(search,new org.karabakom.discovery.DiscoveryService.Request(
                        composition,capability.iri(),16,
                        minimal && origin.equals("A2A") ? List.of() : List.of(inputMeaning),
                        minimal ? List.of() : List.of(outputField),Set.of(),true,null),
                        UUID.randomUUID());
                var activeSession = new java.util.concurrent.atomic.AtomicBoolean(true);
                security.installAdministratorSessions(secret -> activeSession.get(),Set.of());
                var admin = security.authenticateAdministrator("statistics-test",UUID.randomUUID());
                var observed = new com.google.gson.Gson().toJsonTree(discovery.statistics(admin,24,UUID.randomUUID())).getAsJsonObject();
                assertEquals(minimal?1:2,observed.getAsJsonObject("all").getAsJsonObject("total").get("count").getAsInt());
                assertEquals(minimal?1:2,observed.getAsJsonArray("top").size(),observed.toString());
                activeSession.set(false);
                assertThrows(SecurityException.class,() -> discovery.statistics(admin,24,UUID.randomUUID()));
                var category = minimal && origin.equals("A2A") ? found.conditional() : found.compatible();
                assertTrue(category.stream().anyMatch(row -> row.offering().equals(offering)),found.toString());
                for (boolean needInput : List.of(false,true)) for (boolean needOutput : List.of(false,true)) {
                    var query = new org.karabakom.discovery.DiscoveryService.Request(
                            composition,capability.iri(),16,List.of(),List.of(),Set.of(),true,null,
                            new org.karabakom.discovery.UsageEligibility.Requirement(null,null),null,false,null,
                            needInput,needOutput);
                    var result = discovery.search(search,query,UUID.randomUUID());
                    boolean expected = !minimal || !needOutput && (!needInput || origin.equals("MCP"));
                    assertEquals(expected,java.util.stream.Stream.of(result.compatible(),result.conditional(),result.rejected())
                            .flatMap(List::stream).anyMatch(row -> row.offering().equals(offering)),
                            origin+" minimal="+minimal+" input="+needInput+" output="+needOutput);
                }
                if (minimal && origin.equals("A2A")) {
                    var requested = discovery.search(search,new org.karabakom.discovery.DiscoveryService.Request(
                            composition,capability.iri(),16,List.of(inputMeaning),List.of(),Set.of(),true,null),
                            UUID.randomUUID());
                    assertTrue(requested.compatible().isEmpty());
                    assertTrue(requested.conditional().stream().anyMatch(row -> row.offering().equals(offering)));
                }
                assertEquals(offering,discovery.describe(search,
                        org.karabakom.discovery.DiscoveryService.Kind.OFFERING,offering,
                        UUID.randomUUID()).iri());
                if (minimal) {
                    var provider = security.authenticate(issue(key,"external",
                            "registration:submit integration:write integration:read"),UUID.randomUUID());
                    var authority = new org.karabakom.registry.acquisition.AuthorizedAcquisition(reopened,security,
                            List.of(new org.karabakom.registry.acquisition.AuthorizedAcquisition.Assignment("external",source)));
                    assertThrows(IllegalStateException.class, () -> authority.supplement(provider,source,attempt,
                            revision,skill,UUID.randomUUID(),supplement.getBytes(StandardCharsets.UTF_8)));
                    assertTrue(registry.nativePublicationEligible(offering,reopened.current().id()));
                    return;
                }
                Runnable lookup = () -> discovery.search(search,
                        new org.karabakom.discovery.DiscoveryService.Request(
                                composition,capability.iri(),16,List.of(inputMeaning),List.of(outputField),
                                Set.of(),true,null),UUID.randomUUID());
                benchmark(origin + "-search",lookup);
                if (discoveryLoad != null) discoveryLoad.accept(Map.of(
                        "search",lookup,
                        "describe",() -> discovery.describe(search,
                                org.karabakom.discovery.DiscoveryService.Kind.OFFERING,offering,UUID.randomUUID()),
                        "registry",() -> registry.execute(listingReader,Operation.READ,null,null,UUID.randomUUID()),
                        "approvals",() -> registry.approvals(reviewer,Map.of(),UUID.randomUUID(),new ProviderReadBudget()),
                        "triage",() -> registry.approvals(reviewer,Map.of("queue","triage"),UUID.randomUUID(),new ProviderReadBudget())));
                benchmark(origin + "-describe", () -> discovery.describe(search,
                        org.karabakom.discovery.DiscoveryService.Kind.OFFERING,offering,UUID.randomUUID()));
            }
        }
        if (!minimal && origin.equals("MCP")) {
            try (var reopened = Tdb2KnowledgeStore.openOwned(installation)) {
                var security = configuredVerifier(directory.resolve("karabakom.yaml"));
                var registry = SemanticRegistry.fromStorage(security,reopened,installation.registrationAssignments());
                var reviewer = security.authenticate(issueHuman(key,"reviewer","independent-reviewer",
                        "registry:read registry:approve"),UUID.randomUUID());
                coexist(reopened,supplementedMcpRegistration,registration);
                var q = ((RegistryJournal)reopened).qualification(supplementedMcpRegistration).orElseThrow();
                String evidence = com.google.gson.JsonParser.parseString(q.evidence()).getAsJsonObject()
                        .get("digest").getAsString();
                assertEquals("PUBLISHED",((RegistryJournal.Decision)registry.confirmNative(reviewer,
                        supplementedMcpRegistration,q.id(),evidence,UUID.randomUUID())).state());
                String triples = com.google.gson.JsonParser.parseString(q.evidence()).getAsJsonObject()
                        .getAsJsonObject("publication").get("triples").getAsString();
                String offering = triples.lines().filter(line -> line.contains("capability/realizesCapability"))
                        .map(line -> line.substring(1,line.indexOf('>'))).findFirst().orElseThrow();
                assertTrue(registry.nativePublicationEligible(offering,reopened.current().id()));
                var original = ((RegistryJournal)reopened).qualification(registration).orElseThrow();
                String originalTriples = com.google.gson.JsonParser.parseString(original.evidence())
                        .getAsJsonObject().getAsJsonObject("publication").get("triples").getAsString();
                String originalOffering = originalTriples.lines()
                        .filter(line -> line.contains("capability/realizesCapability"))
                        .map(line -> line.substring(1,line.indexOf('>'))).findFirst().orElseThrow();
                var indexVisits = new java.util.concurrent.atomic.AtomicInteger();
                var observedImports = (ImportStorage)java.lang.reflect.Proxy.newProxyInstance(
                        ImportStorage.class.getClassLoader(),new Class<?>[]{ImportStorage.class},
                        (proxy,method,args) -> {
                            if (method.getName().equals("visitMatchingVocabulary")) indexVisits.incrementAndGet();
                            try { return method.invoke(reopened,args); }
                            catch (java.lang.reflect.InvocationTargetException wrapped) { throw wrapped.getCause(); }
                        });
                var observed = new SemanticRegistry(security,reopened,reopened,reopened,observedImports,
                        reopened,installation.registrationAssignments());
                assertTrue(observed.nativePublicationEligible(originalOffering,reopened.current().id()));
                assertEquals(0,indexVisits.get(),"unrelated publication must not rebuild English-3");
            }
        }
        String publishedOffering;
        UUID publishedHead;
        UUID publishedReceipt;
        UUID publishedConfirmation;
        UUID publishedQualification;
        UUID retainedRegistration = origin.equals("MCP") ? supplementedMcpRegistration : registration;
        try (var reopened = Tdb2KnowledgeStore.openOwned(installation)) {
            publishedQualification = reopened.qualification(retainedRegistration).orElseThrow().id();
            publishedOffering = com.google.gson.JsonParser.parseString(reopened.qualification(retainedRegistration)
                    .orElseThrow().evidence()).getAsJsonObject().getAsJsonObject("publication")
                    .get("triples").getAsString().lines().filter(line -> line.contains("capability/realizesCapability"))
                    .map(line -> line.substring(1,line.indexOf('>'))).findFirst().orElseThrow();
            publishedHead = reopened.current().id();
            publishedReceipt = ((RegistryJournal)reopened).latest(registration).orElseThrow().id();
            publishedConfirmation = ((RegistryJournal)reopened).confirmation(registration).orElseThrow().id();
            if (!assisted && !minimal && origin.equals("A2A")) {
                var latePage = reopened.offeringPage(registration,null,0);
                var lateMember = latePage.items().getFirst();
                var latePin = new RegistryJournal.TriagePin(registration,latePage.generation(),0,lateMember.offeringId(),
                        lateMember.revisionId(),lateMember.assessmentId());
                var lateOffered = Set.of(lateMember.offeringId());
                var lateBefore = reopened.corrections(lateOffered);
                var lateEdit = new RegistryJournal.Correction(UUID.randomUUID(),null,latePin,"context","selector",
                        "urn:test:concept","urn:test:edition","issuer","client","author","late edit",
                        java.time.Instant.now().toString(),UUID.randomUUID(),false);
                var lateTerminal = assertThrows(IllegalStateException.class,
                        () -> reopened.correct(lateEdit,publishedHead,() -> fail("late write")));
                assertEquals("TERMINAL_REGISTRATION",lateTerminal.getMessage());
                assertEquals(lateBefore,reopened.corrections(lateOffered));
                assertEquals(publishedHead,reopened.current().id());
            }
        }
        UUID duplicateRegistration;
        try (var service = RegistrationService.open(directory)) {
            var provider = service.authenticate(issue(key,"external",
                    "registration:submit registration:read integration:write integration:read"),UUID.randomUUID());
            var registry = (SemanticRegistry)service.attach(SemanticRegistry::new);
            var replay = service.submitTechnical(provider,source,attempt,revision,"startup",
                    document.getBytes(StandardCharsets.UTF_8),UUID.randomUUID());
            assertFalse(replay.created());
            assertEquals(registration,replay.receipt().registrationId());
            var otherProvider = service.authenticate(issue(key,"other",
                    "registration:submit registration:read integration:write integration:read"),UUID.randomUUID());
            assertThrows(SecurityException.class, () -> retrySupplement(service,otherProvider,origin,
                    retainedRegistration,skill,supplement));
            var revoked = service.authenticate(issue(key,"external",
                    "registration:submit integration:read"),UUID.randomUUID());
            assertThrows(SecurityException.class, () -> retrySupplement(service,revoked,origin,retainedRegistration,
                    skill,supplement));
            try (var pool = java.util.concurrent.Executors.newVirtualThreadPerTaskExecutor()) {
                var start = new java.util.concurrent.CyclicBarrier(2);
                var retries = java.util.stream.IntStream.range(0,2).mapToObj(index -> pool.submit(() -> {
                    start.await(10, java.util.concurrent.TimeUnit.SECONDS);
                    retrySupplement(service,provider,origin,retainedRegistration,skill,supplement);
                    return registry.qualifyTechnical(provider,retainedRegistration,UUID.randomUUID());
                })).toList();
                for (var retry : retries) assertEquals("PUBLISHED",retry.get());
            }
            var conflict = assertThrows(IllegalStateException.class, () -> retrySupplement(service,provider,origin,
                    retainedRegistration,skill,supplement + " "));
            assertEquals("IDEMPOTENCY_CONFLICT",conflict.getMessage());
            assertTrue(registry.nativePublicationEligible(publishedOffering, publishedHead));
            assertEquals("PUBLISHED",registry.qualifyTechnical(provider,registration,UUID.randomUUID()));
            var foreign = service.authenticate(issue(key,"other","registration:read"),UUID.randomUUID());
            assertTrue(service.status(foreign,registration,UUID.randomUUID()).isEmpty());
            var duplicate = service.submitTechnical(provider,source,UUID.randomUUID(),revision,"second-attempt",
                    document.getBytes(StandardCharsets.UTF_8),UUID.randomUUID());
            duplicateRegistration = duplicate.receipt().registrationId();
            assertTrue(duplicate.created());
            if (origin.equals("A2A")) {
                assertEquals("PENDING_CONFIRMATION",registry.qualifyTechnical(provider,
                        duplicate.receipt().registrationId(),UUID.randomUUID()));
                service.supplementA2a(provider,duplicate.receipt().registrationId(),skill,UUID.randomUUID(),
                        supplement.getBytes(StandardCharsets.UTF_8),UUID.randomUUID());
            }
            assertEquals("PUBLISHED",registry.qualifyTechnical(provider,
                    duplicate.receipt().registrationId(),UUID.randomUUID()),
                    registry.execute(service.authenticate(issue(key,"reviewer","registry:read"),UUID.randomUUID()),
                            Operation.READ,duplicate.receipt().registrationId(),null,UUID.randomUUID()).toString());
            var inspection = (Map<?,?>)registry.execute(
                    service.authenticate(issue(key,"reviewer","registry:read"),UUID.randomUUID()),
                    Operation.READ,duplicateRegistration,null,UUID.randomUUID());
            assertEquals("PUBLISHED",inspection.get("state"));
            assertEquals(publishedConfirmation,
                    ((RegistryJournal.Confirmation)inspection.get("confirmation")).id());
            var reader = service.authenticate(issue(key,"reviewer","registry:read"),UUID.randomUUID());
            var listed = (List<?>)registry.execute(reader,Operation.READ,null,null,UUID.randomUUID());
            assertTrue(listed.contains(registration));
            assertTrue(listed.contains(duplicateRegistration));
            var afterFirst = (List<?>)registry.execute(reader,Operation.READ,null,
                    Collections.min(List.of(registration,duplicateRegistration)).toString(),UUID.randomUUID());
            assertTrue(afterFirst.contains(Collections.max(List.of(registration,duplicateRegistration))));
            benchmark(origin + "-list", () -> registry.execute(reader,Operation.READ,null,null,UUID.randomUUID()));
            if (origin.equals("MCP")) {
                // Keep failures on separate immutable attempts, alongside a corrected tool.
                for (int n = 0; n < 65; n++) {
                    var packet = com.google.gson.JsonParser.parseString(incompleteMcp).getAsJsonObject();
                    var toolsPage = com.google.gson.JsonParser.parseString(packet.get("page0").getAsString()).getAsJsonObject();
                    var tools = toolsPage.getAsJsonObject("result").getAsJsonArray("tools");
                    tools.get(0).getAsJsonObject().addProperty("outputSchema","invalid");
                    var second = tools.get(0).getAsJsonObject().deepCopy();
                    second.addProperty("name","AdditionalTool" + n);
                    tools.add(second);
                    packet.addProperty("page0",toolsPage.toString());
                    var id = service.submitTechnical(provider,source,UUID.randomUUID(),revision,"triage-" + n,
                            packet.toString().getBytes(StandardCharsets.UTF_8),UUID.randomUUID()).receipt().registrationId();
                    assertEquals("EXCEPTION_TRIAGE",registry.qualifyTechnical(provider,id,UUID.randomUUID()));
                    exceptions.add(id);
                }
            }
        }
        try (var reopened = Tdb2KnowledgeStore.openOwned(installation)) {
            if (origin.equals("MCP")) {
                var security = configuredVerifier(directory.resolve("karabakom.yaml"));
                var registry = SemanticRegistry.fromStorage(security,reopened,installation.registrationAssignments());
                var reviewer = security.authenticate(issueHuman(key,"reviewer","independent-reviewer",
                        "registry:read"),UUID.randomUUID());
                var filters = new HashMap<>(Map.of("queue","triage","origin","MCP","severity","BLOCKING",
                        "category","UNSUPPORTED_OUTPUT_SCHEMA","pageSize","16","group","BUSINESS"));
                var actual = new ArrayList<UUID>();
                while (true) {
                    var page = (Map<?,?>)registry.approvals(reviewer,filters,UUID.randomUUID(),
                            new org.karabakom.persistence.ProviderReadBudget());
                    var rows = (List<?>)page.get("items");
                    assertTrue(rows.size() <= 16);
                    for (var value : rows) {
                        var row = (Map<?,?>)value;
                        var id = (UUID)row.get("registration");
                        assertEquals(2,row.get("count"));
                        assertEquals(reopened.qualification(id).orElseThrow().id(),row.get("qualificationRevision"));
                        actual.add(id);
                    }
                    if (!Boolean.TRUE.equals(page.get("more"))) break;
                    assertEquals(16,rows.size());
                    assertTrue(actual.size() < exceptions.size());
                    filters.put("after",actual.getLast().toString());
                    filters.put("head",page.get("head").toString());
                }
                assertEquals(new ArrayList<>(exceptions),actual);
                assertFalse(actual.contains(supplementedMcpRegistration));
            }
            assertEquals(publishedQualification,reopened.qualification(retainedRegistration).orElseThrow().id());
            assertEquals(publishedHead,reopened.current().id());
            assertEquals(publishedReceipt,((RegistryJournal)reopened).latest(registration).orElseThrow().id());
            assertEquals(publishedConfirmation,((RegistryJournal)reopened).confirmation(duplicateRegistration)
                    .orElseThrow().id());
            assertEquals("PUBLISHED",((RegistryJournal)reopened).latest(duplicateRegistration)
                    .orElseThrow().state());
        }
        // Restore a closed installation into a separate directory, including its workspace and journal.
        Path restore = directory.resolve("restored");
        try (var paths = Files.walk(directory)) {
            for (var path : paths.toList()) {
                var copy = restore.resolve(directory.relativize(path));
                if (Files.isDirectory(path)) Files.createDirectories(copy);
                else Files.copy(path,copy);
            }
        }
        try (var service = RegistrationService.open(restore)) {
            var provider = service.authenticate(issue(key,"external",
                    "registration:submit registration:read integration:write integration:read"),UUID.randomUUID());
            retrySupplement(service,provider,origin,retainedRegistration,skill,supplement);
            var registry = (SemanticRegistry)service.attach(SemanticRegistry::new);
            assertEquals("PUBLISHED",registry.qualifyTechnical(provider,retainedRegistration,UUID.randomUUID()));
            assertTrue(registry.nativePublicationEligible(publishedOffering,publishedHead));
        }
        try (var restored = Tdb2KnowledgeStore.openOwned(new Installation(restore))) {
            assertEquals(publishedQualification,restored.qualification(retainedRegistration).orElseThrow().id());
            assertEquals(publishedHead,restored.current().id());
        }
        String restricted = config.replace("allowed-resource-namespaces: ['urn:fixture:external:']",
                "allowed-resource-namespaces: ['urn:fixture:restricted:']");
        assertNotEquals(config,restricted);
        Files.writeString(restore.resolve("karabakom.yaml"),restricted);
        try (var service = RegistrationService.open(restore)) {
            var restrictedProvider = service.authenticate(issue(key,"external",
                    "registration:submit registration:read integration:write integration:read"),UUID.randomUUID());
            assertThrows(SecurityException.class, () -> retrySupplement(service,restrictedProvider,origin,
                    retainedRegistration,skill,supplement));
            assertThrows(SecurityException.class, () -> service.submitTechnical(restrictedProvider,source,attempt,
                    revision,"startup",document.getBytes(StandardCharsets.UTF_8),UUID.randomUUID()));
        }
        if (origin.equals("A2A")) {
            String changedSupplement = supplement.replace("\"required\":[\"minimumCardinality\"]",
                    "\"required\":[]");
            assertNotEquals(supplement,changedSupplement);
            UUID revised;
            try (var service = RegistrationService.open(directory)) {
                var provider = service.authenticate(issue(key,"external",
                        "registration:submit registration:read integration:write integration:read"),UUID.randomUUID());
                var registry = (SemanticRegistry)service.attach(SemanticRegistry::new);
                revised = service.submitTechnical(provider,source,UUID.randomUUID(),revision,"supplement-revision",
                        document.getBytes(StandardCharsets.UTF_8),UUID.randomUUID()).receipt().registrationId();
                assertEquals("PENDING_CONFIRMATION",registry.qualifyTechnical(provider,revised,UUID.randomUUID()));
                service.supplementA2a(provider,revised,skill,UUID.randomUUID(),
                        changedSupplement.getBytes(StandardCharsets.UTF_8),UUID.randomUUID());
                assertEquals("PENDING_CONFIRMATION",registry.qualifyTechnical(provider,revised,UUID.randomUUID()));
            }
            try (var reopened = Tdb2KnowledgeStore.openOwned(installation)) {
                var journal = (RegistryJournal)reopened;
                String first = com.google.gson.JsonParser.parseString(journal.qualification(registration)
                        .orElseThrow().evidence()).getAsJsonObject().getAsJsonObject("publication")
                        .get("triples").getAsString();
                String changed = com.google.gson.JsonParser.parseString(journal.qualification(revised)
                        .orElseThrow().evidence()).getAsJsonObject().getAsJsonObject("publication")
                        .get("triples").getAsString();
                String oldOffering = first.lines().filter(line -> line.contains("capability/realizesCapability"))
                        .map(line -> line.substring(1,line.indexOf('>'))).findFirst().orElseThrow();
                String newOffering = changed.lines().filter(line -> line.contains("capability/realizesCapability"))
                        .map(line -> line.substring(1,line.indexOf('>'))).findFirst().orElseThrow();
                assertNotEquals(oldOffering,newOffering);
                assertEquals(publishedHead,reopened.current().id());
            }
            var multi = com.google.gson.JsonParser.parseString(document).getAsJsonObject();
            var interfaces = multi.getAsJsonArray("supportedInterfaces");
            var additional = interfaces.get(0).getAsJsonObject().deepCopy();
            additional.addProperty("url","https://agent.example/alternate");
            interfaces.add(additional);
            UUID multiRegistration;
            try (var service = RegistrationService.open(directory)) {
                var provider = service.authenticate(issue(key,"external",
                        "registration:submit registration:read integration:write integration:read"),UUID.randomUUID());
                var registry = (SemanticRegistry)service.attach(SemanticRegistry::new);
                multiRegistration = service.submitTechnical(provider,source,UUID.randomUUID(),revision,
                        "multi-interface",multi.toString().getBytes(StandardCharsets.UTF_8),UUID.randomUUID())
                        .receipt().registrationId();
                service.supplementA2a(provider,multiRegistration,skill,UUID.randomUUID(),
                        supplement.getBytes(StandardCharsets.UTF_8),UUID.randomUUID());
                assertEquals("PENDING_CONFIRMATION",registry.qualifyTechnical(provider,multiRegistration,UUID.randomUUID()),
                        registry.execute(service.authenticate(issue(key,"reviewer","registry:read"),UUID.randomUUID()),
                                Operation.READ,multiRegistration,null,UUID.randomUUID()).toString());
            }
            try (var reopened = Tdb2KnowledgeStore.openOwned(installation)) {
                var multiQualification = ((RegistryJournal)reopened).qualification(multiRegistration).orElseThrow();
                assertEquals("PENDING_CONFIRMATION",multiQualification.state());
                String multiTriples = com.google.gson.JsonParser.parseString(multiQualification.evidence())
                        .getAsJsonObject().getAsJsonObject("publication").get("triples").getAsString();
                assertEquals(2,multiTriples.lines().filter(line -> line.contains("ontology/interface/TechnicalInterface>"))
                        .count());
                assertEquals(2,multiTriples.lines().filter(line -> line.contains("ontology/interface/ProtocolBinding>"))
                        .count());
                assertEquals(2,multiTriples.lines().filter(line -> line.contains("ontology/interface/securityMetadata>"))
                        .count());
                assertEquals(1,multiTriples.lines().filter(line -> line.contains("ontology/capability/CapabilityOffering>"))
                        .count());
                assertEquals(publishedHead,reopened.current().id());
            }
            var contradictory = multi.deepCopy();
            contradictory.getAsJsonArray("supportedInterfaces").add(interfaces.get(0).deepCopy());
            try (var service = RegistrationService.open(directory)) {
                var provider = service.authenticate(issue(key,"external",
                        "registration:submit registration:read integration:write integration:read"),UUID.randomUUID());
                var registry = (SemanticRegistry)service.attach(SemanticRegistry::new);
                var rejected = service.submitTechnical(provider,source,UUID.randomUUID(),revision,
                        "duplicate-interface",contradictory.toString().getBytes(StandardCharsets.UTF_8),
                        UUID.randomUUID()).receipt().registrationId();
                service.supplementA2a(provider,rejected,skill,UUID.randomUUID(),
                        supplement.getBytes(StandardCharsets.UTF_8),UUID.randomUUID());
                assertEquals("EXCEPTION_TRIAGE",registry.qualifyTechnical(provider,rejected,UUID.randomUUID()));
            }
        }
        String changedDocument = origin.equals("MCP")
                ? document.replace("\\\"ttlMs\\\":0", "\\\"ttlMs\\\":1")
                : document.replace("Coordinate governed work", "Coordinate governed work securely");
        assertNotEquals(document,changedDocument);
        UUID interrupted;
        try (var service = RegistrationService.open(directory)) {
            var provider = service.authenticate(issue(key,"external",
                    "registration:submit registration:read integration:write integration:read"),UUID.randomUUID());
            var registry = (SemanticRegistry)service.attach(SemanticRegistry::new);
            interrupted = service.submitTechnical(provider,source,UUID.randomUUID(),revision,"interrupted",
                    changedDocument.getBytes(StandardCharsets.UTF_8),UUID.randomUUID()).receipt().registrationId();
            if (origin.equals("A2A")) {
                assertEquals("PENDING_CONFIRMATION",registry.qualifyTechnical(provider,interrupted,UUID.randomUUID()));
                service.supplementA2a(provider,interrupted,skill,UUID.randomUUID(),
                        supplement.getBytes(StandardCharsets.UTF_8),UUID.randomUUID());
            }
            assertEquals("PENDING_CONFIRMATION",registry.qualifyTechnical(provider,interrupted,UUID.randomUUID()),
                    registry.execute(service.authenticate(issue(key,"reviewer","registry:read"),UUID.randomUUID()),
                            Operation.READ,interrupted,null,UUID.randomUUID()).toString());
        }
        try (var reopened = Tdb2KnowledgeStore.openOwned(installation)) {
            var old = ((RegistryJournal)reopened).qualification(registration).orElseThrow();
            var next = ((RegistryJournal)reopened).qualification(interrupted).orElseThrow();
            String oldTriples = com.google.gson.JsonParser.parseString(old.evidence()).getAsJsonObject()
                    .getAsJsonObject("publication").get("triples").getAsString();
            String nextTriples = com.google.gson.JsonParser.parseString(next.evidence()).getAsJsonObject()
                    .getAsJsonObject("publication").get("triples").getAsString();
            String oldOffering = oldTriples.lines().filter(line -> line.contains("capability/realizesCapability"))
                    .map(line -> line.substring(1,line.indexOf('>'))).findFirst().orElseThrow();
            String nextOffering = nextTriples.lines().filter(line -> line.contains("capability/realizesCapability"))
                    .map(line -> line.substring(1,line.indexOf('>'))).findFirst().orElseThrow();
            assertNotEquals(oldOffering,nextOffering);
            String existingPolicy = config;
            String additionalGrants = nextTriples.lines().filter(line -> line.startsWith("<"))
                    .map(line -> line.substring(1,line.indexOf('>'))).distinct()
                    .filter(iri -> !existingPolicy.contains("'" + iri + "'"))
                    .map(iri -> "'" + iri + "'").collect(java.util.stream.Collectors.joining(","));
            config = config.replace("'" + capability.iri() + "',",
                    "'" + capability.iri() + "'," + additionalGrants + ",");
            config = config.replace("'urn:karabakom:catalog:standard-read',",
                    "'urn:karabakom:catalog:standard-read'," + additionalGrants + ",");
        }
        Files.writeString(directory.resolve("karabakom.yaml"),config);
        try (var service = RegistrationService.open(directory)) {
            var provider = service.authenticate(issue(key,"external",
                    "registration:submit registration:read integration:write integration:read"),UUID.randomUUID());
            assertEquals("PENDING_CONFIRMATION",((SemanticRegistry)service.attach(SemanticRegistry::new))
                    .qualifyTechnical(provider,interrupted,UUID.randomUUID()));
        }
        try (var reopened = Tdb2KnowledgeStore.openOwned(installation)) {
            var security = configuredVerifier(directory.resolve("karabakom.yaml"));
            var reviewer = security.authenticate(issueHuman(key,"reviewer","independent-reviewer",
                    "registry:read registry:approve"),UUID.randomUUID());
            coexist(reopened,interrupted,registration);
            var q = ((RegistryJournal)reopened).qualification(interrupted).orElseThrow();
            var fault = (RegistryJournal)java.lang.reflect.Proxy.newProxyInstance(
                    RegistryJournal.class.getClassLoader(),new Class<?>[]{RegistryJournal.class},
                    (proxy,method,args) -> {
                        if (method.getName().equals("publishConfirmedNative"))
                            throw new IllegalStateException("INJECTED_INTERRUPTION");
                        try { return method.invoke(reopened,args); }
                        catch (java.lang.reflect.InvocationTargetException wrapped) { throw wrapped.getCause(); }
                    });
            var registry = new SemanticRegistry(security,reopened,reopened,fault,reopened,reopened,
                    installation.registrationAssignments());
            String digest = com.google.gson.JsonParser.parseString(q.evidence()).getAsJsonObject().get("digest").getAsString();
            assertEquals("INJECTED_INTERRUPTION",assertThrows(IllegalStateException.class,
                    () -> registry.confirmNative(reviewer,interrupted,q.id(),digest,UUID.randomUUID())).getMessage());
            assertTrue(((RegistryJournal)reopened).confirmation(interrupted).isPresent());
        }
        try (var reopened = Tdb2KnowledgeStore.openOwned(installation)) {
            var security = configuredVerifier(directory.resolve("karabakom.yaml"));
            var registry = SemanticRegistry.fromStorage(security,reopened,installation.registrationAssignments());
            assertEquals(1,registry.reconcileNative(16));
            assertEquals("PUBLISHED",((RegistryJournal)reopened).latest(interrupted).orElseThrow().state());
            assertEquals(0,registry.reconcileNative(16));
        }
        String originalPolicy = config;
        Files.writeString(directory.resolve("karabakom.yaml"),config.replace(
                "reviewer: {permissions: ['registry:read','registry:approve']",
                "reviewer: {permissions: ['registry:read']"));
        try (var reopened = Tdb2KnowledgeStore.openOwned(installation)) {
            var security = configuredVerifier(directory.resolve("karabakom.yaml"));
            var registry = SemanticRegistry.fromStorage(security,reopened,installation.registrationAssignments());
            String triples = com.google.gson.JsonParser.parseString(((RegistryJournal)reopened)
                    .qualification(registration).orElseThrow().evidence()).getAsJsonObject()
                    .getAsJsonObject("publication").get("triples").getAsString();
            String offering = triples.lines().filter(line -> line.contains("capability/realizesCapability"))
                    .map(line -> line.substring(1,line.indexOf('>'))).findFirst().orElseThrow();
            assertFalse(registry.nativePublicationEligible(offering,reopened.current().id()));
        }
        Files.writeString(directory.resolve("karabakom.yaml"),originalPolicy);
        try (var reopened = Tdb2KnowledgeStore.openOwned(installation)) {
            var security = configuredVerifier(directory.resolve("karabakom.yaml"));
            var steward = security.authenticate(issue(key,"steward","registry:read registry:declaration"),
                    UUID.randomUUID());
            var catalog = new EnterpriseSemanticCatalog(reopened,security);
            catalog.retire(steward,reopened.current().id(),outputMeaning.iri(),UUID.randomUUID());
            var registry = SemanticRegistry.fromStorage(security,reopened,installation.registrationAssignments());
            String triples = com.google.gson.JsonParser.parseString(((RegistryJournal)reopened)
                    .qualification(registration).orElseThrow().evidence()).getAsJsonObject()
                    .getAsJsonObject("publication").get("triples").getAsString();
            String offering = triples.lines().filter(line -> line.contains("capability/realizesCapability"))
                    .map(line -> line.substring(1,line.indexOf('>'))).findFirst().orElseThrow();
            assertFalse(registry.nativePublicationEligible(offering,reopened.current().id()));
        }
    }

    private static void coexist(RegistryJournal journal, UUID id, UUID prior) {
        var publication = journal.latest(prior).orElseThrow().id();
        journal.declare(id,new RegistryJournal.Intent("COEXIST",prior,publication,null,"fixture provider"),() -> {});
    }

    private static void checkPending(SemanticRegistry registry, org.karabakom.security.ResourceServer.Principal reviewer,
            UUID id, UUID revision, String digest) {
        var page = (Map<?,?>)registry.approvals(reviewer,Map.of("pageSize","16","matchSource","AUTOMATIC"),UUID.randomUUID(),
                new org.karabakom.persistence.ProviderReadBudget());
        assertTrue(((List<?>)page.get("items")).stream().anyMatch(row -> id.equals(((Map<?,?>)row).get("registration"))));
        var details = (Map<?,?>)registry.approvals(reviewer, Map.of("registration",id.toString(),
                "qualificationRevision",revision.toString(),"associationDigest",digest,"section","proposal"),
                UUID.randomUUID(),new org.karabakom.persistence.ProviderReadBudget());
        assertFalse(((List<?>)details.get("items")).isEmpty());
        assertEquals(true,details.get("canApprove"));
        assertFalse(details.containsKey("checks"));
        var validation = (Map<?,?>)registry.approvals(reviewer,Map.of("registration",id.toString(),
                "qualificationRevision",revision.toString(),"associationDigest",digest,"section","validation"),
                UUID.randomUUID(),new org.karabakom.persistence.ProviderReadBudget());
        var checks = (Map<?,?>)validation.get("checks");
        assertEquals("PASSED",checks.get("qualification"));
        assertEquals("PASSED",checks.get("shacl"));
        assertFalse(checks.containsKey("schema"));
        assertThrows(IllegalStateException.class, () -> registry.approvals(reviewer,Map.of(
                "registration",id.toString(),"qualificationRevision",UUID.randomUUID().toString(),
                "associationDigest",digest,"section","validation"),UUID.randomUUID(),
                new org.karabakom.persistence.ProviderReadBudget()));
    }

    @Test void nativeHttpAdmissionReachesDurablePendingConfirmation() throws Exception {
        nativeAndOpenApi(false,false);
    }

    @Test void nativeAndOpenApiAssistedQualification() throws Exception {
        nativeAndOpenApi(true,false);
    }

    static SemanticJobs simulatedCapability() {
        return simulatedCapability(null,0);
    }

    private static SemanticJobs simulatedCapability(java.util.concurrent.CountDownLatch gate, long delay) {
        return simulatedCapability(gate,delay,null);
    }

    private static SemanticJobs simulatedCapability(java.util.concurrent.CountDownLatch gate, long delay, String change) {
        var provider = new SemanticClassification.Provider(UUID.randomUUID(),1,"local");
        return new SemanticJobs(new SemanticClassification.Policy(true,true,false,1,10,30,512,1),
                provider, request -> {
                    QualificationCrashTest.checkpoint("inference");
                    if (delay > 0) {
                        try { Thread.sleep(delay); }
                        catch (InterruptedException stopped) { throw new java.util.concurrent.CancellationException(); }
                    }
                    if (gate != null) {
                        gate.countDown();
                        try { Thread.sleep(30_000); }
                        catch (InterruptedException cancelled) {
                            // Even a simulator returning a late, valid answer cannot settle the obsolete proposal.
                            Thread.currentThread().interrupt();
                        }
                    }
                    var data = com.google.gson.JsonParser.parseString(request.data()).getAsJsonArray();
                    assertEquals(1,data.size());
                    assertEquals("CAPABILITY",data.get(0).getAsJsonObject().get("role").getAsString());
                    var reply = new SemanticClassification.Reply("local","""
                            [{"target":"t0","candidate":"t0c0","outcome":"MATCH","confidence":0.99,"explanation":"Schedules work."}]
                            """.replace("\"confidence\":0.99,", "missing".equals(change) ? ""
                                    : "low".equals(change) ? "\"confidence\":0.9499," : "\"confidence\":1.00,"),true,80,20);
                    QualificationCrashTest.checkpoint("response");
                    return reply;
                }, () -> Optional.of(provider),4,"bound".equals(change) || "wrong".equals(change) ? 1 : 0,() -> {});
    }

    // A response (including a denial) establishes readiness. The real request checks policy.
    private static void awaitListener(Process process, HttpClient client, URI uri) throws InterruptedException {
        var probe = HttpRequest.newBuilder(uri).GET().build();
        for (int attempt = 1; attempt <= 100; attempt++) {
            if (!process.isAlive()) fail("Listener exited before responding at " + uri);
            try {
                client.send(probe, HttpResponse.BodyHandlers.discarding());
                return;
            } catch (java.io.IOException starting) {
                if (attempt == 100) fail("Listener did not respond at " + uri, starting);
                Thread.sleep(100);
            }
        }
    }

    private static void awaitAssisted(SemanticJobs jobs, UUID id) throws InterruptedException {
        long until = System.nanoTime()+30_000_000_000L;
        while (jobs.active(id) && System.nanoTime()<until) Thread.sleep(10);
        assertFalse(jobs.active(id));
        assertEquals(1,jobs.metrics().calls(),jobs.metrics().toString());
        assertEquals(0,jobs.metrics().failures(),jobs.metrics().toString());
    }

    @Test void nativeOfferingClosure() throws Exception {
        nativeAndOpenApi(false,true);
    }

    @Test void uncalibratedNativeAndOpenApi() throws Exception {
        nativeAndOpenApi(true,false,true,false);
    }

    @Test void wrongCertainNativeAndOpenApi() throws Exception {
        nativeAndOpenApi(true,false,true,true);
    }

    private void nativeAndOpenApi(boolean assisted, boolean mixedNative) throws Exception {
        nativeAndOpenApi(assisted,mixedNative,false,false);
    }

    private void nativeAndOpenApi(boolean assisted, boolean mixedNative, boolean bound, boolean wrong) throws Exception {
        nativeAndOpenApi(assisted,mixedNative,bound,wrong,null);
    }

    private void nativeAndOpenApi(boolean assisted, boolean mixedNative, boolean bound, boolean wrong,
            String archive) throws Exception {
        String prefix = "urn:fixture:native:";
        String namespace = "urn:fixture:work:";
        var names = List.of("asset", "asset1", "role", "cap", "offer", "offer1", "policy", "policy1", "contract",
                "contract1", "in", "out", "inputSelector", "outputSelector", "iface", "iface1",
                "op", "endpoint", "spec", "spec1", "binding", "binding1");
        var allNames = java.util.stream.Stream.of(names.stream(),names.stream().map(name -> "second-" + name),
                        names.stream().map(name -> "repair-" + name), java.util.stream.Stream.of("repair-binding2"),
                        names.stream().map(name -> "third-" + name)).flatMap(java.util.function.Function.identity())
                .toList();
        String resources = allNames.stream().map(name -> "'" + prefix + name + "'")
                .collect(java.util.stream.Collectors.joining(","));
        String assignments = allNames.stream().map(name -> "'" + prefix + name + "': native")
                .collect(java.util.stream.Collectors.joining(", "));
        String grant = EnterpriseSemanticCatalog.namespaceGrant(namespace);
        String configuration = YAML.replace("  security:\n",
                        "  discovery: {version: 1, enabled: true, deadline-millis: 2000}\n  security:\n")
                .replace("      providers:\n", "      consumers:\n"
                        + "        search: {enabled: true, permissions: ['discovery:read','describe:read'], allow-unavailable: true, resources: ["
                        + resources + ",'" + namespace + "OrchestrateInternalWork']}\n      providers:\n")
                .replace("resources: ['urn:fixture:native:asset','urn:fixture:native:asset:v1']",
                        "resources: [" + resources + ",'" + grant + "','urn:karabakom:catalog:standard-read','urn:fixture:openapi:source']")
                .replace("'urn:fixture:native:asset': native, 'urn:fixture:native:asset:v1': native, 'urn:fixture:native:asset:v2': native, 'urn:fixture:other:asset': other, 'urn:fixture:nativeX:new': native",
                        assignments)
                .replace("\n        reviewer: {permissions:",
                         "\n        steward: {permissions: ['registry:read','registry:declaration'], resources: ['"
                                + grant + "','urn:karabakom:catalog:standard-read']}\n"
                                + "        application-uniqueness: {permissions: ['registry:read'], resources: ['"
                                + grant + "','urn:karabakom:catalog:standard-read']}\n"
                                + "        application-publisher: {permissions: ['registry:publish'], resources: ["
                                + resources + "]}\n"
                                + "        application-assessor: {permissions: ['registry:read','registry:validate'], resources: ["
                                + resources + ",'" + grant + "','urn:karabakom:catalog:standard-read']}\n"
                                + "        reviewer: {permissions:");
        UUID openApiSource = UUID.nameUUIDFromBytes("openapi-startup-source".getBytes(StandardCharsets.UTF_8));
        var source = new ContractSource(openApiSource, "openapi-startup",
                new IntegrationAdapter.Format("openapi", "application/json", "3.1.1"),
                new IntegrationAdapter.Identity("openapi", "1"));
        String sourceConfiguration = new com.google.gson.Gson().toJson(source);
        String sourcePin = java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256")
                .digest(sourceConfiguration.getBytes(StandardCharsets.UTF_8)));
        configuration = configuration.replace("        other: {principal:",
                "        api: {principal: api, enabled: true, permissions: ['registration:submit','registration:read','integration:write','integration:read'], allowed-resource-namespaces: ['urn:fixture:openapi:']}\n"
                        + "        other: {principal:")
                .replace("    assignments: {", "    import-sources: {'urn:fixture:openapi:source': '" + openApiSource + "'}\n"
                        + "    import-configurations: {'" + openApiSource + "': '" + sourcePin + "'}\n"
                        + "    assignments: {'urn:fixture:openapi:source': api, ")
                .replace("application-assessor: {permissions: ['registry:read','registry:validate'], resources: ["
                        + resources,
                        "application-assessor: {permissions: ['registry:read','registry:validate'], resources: ['urn:fixture:openapi:source',"
                        + resources);
        // The assisted fixture publishes both origins. The deterministic fixture below
        // separately verifies the initially denied OpenAPI publisher and subsequent grant.
        if (assisted) configuration = configuration.replace(
                "application-publisher: {permissions: ['registry:publish'], resources: [",
                "application-publisher: {permissions: ['registry:publish'], resources: ['urn:fixture:openapi:source',");
        if (wrong) configuration = configuration.replace("allow-unavailable: true, resources: [",
                "allow-unavailable: true, resources: ['urn:fixture:openapi:source',")
                .replace("      operators:\n","      operators:\n"
                + "        application-approver: {permissions: ['registry:read','registry:approve'], resources: ["
                + resources + ",'" + grant + "','urn:karabakom:catalog:standard-read','urn:fixture:openapi:source']}\n");
        var key = new RSAKeyGenerator(2048).keyID("pending").algorithm(JWSAlgorithm.RS256)
                .keyUse(KeyUse.SIGNATURE).generate();
        Files.writeString(directory.resolve("keys.json"), new JWKSet(key.toPublicJWK()).toString());
        Files.writeString(directory.resolve("karabakom.yaml"), configuration);
        var installation = new Installation(directory);
        installation.apply();
        String outputEdition;
        String composition;
        UUID catalogHead;
        var definition = new EnterpriseSemanticCatalog.Definition(namespace, "OrchestrateInternalWork",
                EnterpriseSemanticCatalog.Kind.CAPABILITY, "Orchestrate internal work",
                "Coordinate a governed internal work sequence.", null, null);
        var outputMeaning = new EnterpriseSemanticCatalog.Definition(namespace, "WorkReceipt",
                EnterpriseSemanticCatalog.Kind.OWL_CLASS, "work receipt",
                "Recorded completion of governed internal work.", null, null);
        try (var store = Tdb2KnowledgeStore.create(installation)) {
            composition = store.current().metadata().composition();
            var security = configuredVerifier(directory.resolve("karabakom.yaml"));
            var steward = security.authenticate(issue(key,"steward","registry:read registry:declaration"),
                    UUID.randomUUID());
            var catalog = new EnterpriseSemanticCatalog(store, security);
            var base = store.current().id();
            var novelty = new EnterpriseSemanticCatalog.NoveltyEvidence(base, definition,
                    "Coordinate governed internal work.", "Produce the requested coordinated outcome.",
                    "Enterprise internal work context.", "Distinct governed sequence of work.",
                    Set.of(), Set.of(), Set.of());
            catalog.resolve(steward, base, definition, new EnterpriseSemanticCatalog.Adjudication(
                    EnterpriseSemanticCatalog.MeaningDecision.ESTABLISHED_NEW_MEANING,
                    null, null, Set.of(), "Steward confirms a distinct internal work capability.", novelty),
                    null, UUID.randomUUID());
            var next = store.current().id();
            outputEdition = catalog.resolve(steward, next, outputMeaning, new EnterpriseSemanticCatalog.Adjudication(
                    EnterpriseSemanticCatalog.MeaningDecision.ESTABLISHED_NEW_MEANING,
                    null, null, Set.of(), "Steward confirms a distinct work receipt meaning.",
                    new EnterpriseSemanticCatalog.NoveltyEvidence(next, outputMeaning,
                            "Represent a completed work receipt.", "Return its structured outcome.",
                            "Governed work result context.", "Distinct result record meaning.",
                            Set.of(), Set.of(), Set.of())), null, UUID.randomUUID()).graph();
            catalogHead = store.current().id();
            var correlation = UUID.randomUUID();
            var denied = security.authenticate(issue(key,"native","registration:read"),correlation);
            var budget = new ProviderReadBudget();
            ((RegistryJournal)store).readApprovals(budget, () -> {
                for (String iri : List.of(definition.iri(),outputMeaning.iri())) {
                    var entry = catalog.find(steward,catalogHead,iri,correlation).orElseThrow();
                    assertEquals(entry.kind() == EnterpriseSemanticCatalog.Kind.CAPABILITY,
                            catalog.activeCapability(steward,catalogHead,iri,entry.graph(),correlation,budget));
                    assertFalse(catalog.activeCapability(steward,catalogHead,iri,entry.graph()+"-old",correlation,budget));
                    assertThrows(SecurityException.class, () ->
                            catalog.activeCapability(denied,catalogHead,iri,entry.graph(),correlation,budget));
                }
                return null;
            });
        }
        String openApi = """
                {"openapi":"3.1.1","info":{"title":"Internal Work","version":"1"},
                 "servers":[{"url":"https://provider.example"}],
                 "paths":{"/work":{"post":{"operationId":"OrchestrateInternalWork",
                   "summary":"Orchestrate internal work","description":"Coordinate a governed internal work sequence.",
                   "requestBody":{"required":true,"content":{"application/json":{"schema":{
                     "type":"object","properties":{"minimumCardinality":{"type":"integer",
                     "title":"minimum cardinality","description":"Specifies the least number of occurrences of this slot in a conforming exchange."}},
                     "required":["minimumCardinality"],"additionalProperties":false}}}},
                   "responses":{"200":{"description":"Work receipt","content":{"application/json":{"schema":{
                     "type":"object","properties":{"workReceipt":{"type":"object","title":"work receipt",
                     "description":"Recorded completion of governed internal work.","additionalProperties":false}},
                     "required":["workReceipt"],"additionalProperties":false}}}}}}}}}
                """;
        if ("OPENAPI".equals(archive)) {
            checkOutputRemoval(archive,key,source,"1",openApi,null,outputMeaning.iri(),outputEdition);
            return;
        }
        UUID openApiRegistration;
        UUID openApiQualification;
        UUID openApiTriage;
        UUID openApiCorrection;
        UUID openApiAttempt = UUID.randomUUID();
        var parsedOpenApi = new org.karabakom.integration.OpenApiAdapter().normalize(source.format(), openApi);
        assertNotNull(parsedOpenApi.candidate(), parsedOpenApi.diagnostics().toString());
        try (var service = RegistrationService.open(directory)) {
            var correlation = UUID.randomUUID();
            var provider = service.authenticate(issue(key,"api",
                    "registration:submit registration:read integration:write integration:read"), correlation);
            var admitted = service.submitOpenApi(provider, source, openApiAttempt, "1", "openapi-startup",
                    openApi.getBytes(StandardCharsets.UTF_8), correlation);
            assertTrue(admitted.created());
            openApiRegistration = admitted.receipt().registrationId();
            var registry = (SemanticRegistry)service.attach(SemanticRegistry::new);
            String openApiState = registry.qualifyTechnical(provider, openApiRegistration, correlation);
            var reviewer = service.authenticate(issue(key, "reviewer", "registry:read"),
                    UUID.randomUUID());
            var inspection = (Map<?,?>)registry.execute(reviewer, Operation.READ,
                    openApiRegistration, null, correlation);
            assertEquals("PENDING_CONFIRMATION", openApiState, inspection.toString());
            assertEquals("PENDING_CONFIRMATION", inspection.get("state"));
            assertNotNull(((Map<?,?>)inspection.get("qualification")).get("revision"));
            assertTrue(((Map<?,?>)inspection.get("source")).containsKey("configuration"));
            assertThrows(SecurityException.class, () -> registry.execute(provider, Operation.READ,
                    openApiRegistration, null, correlation));
        }
        try (var reopened = Tdb2KnowledgeStore.openOwned(installation)) {
            var qualified = ((RegistryJournal)reopened).qualification(openApiRegistration).orElseThrow();
            assertEquals("PENDING_CONFIRMATION", qualified.state(), qualified.evidence());
            var targets = com.google.gson.JsonParser.parseString(qualified.evidence()).getAsJsonObject()
                    .getAsJsonObject("identity").getAsJsonArray("targets");
            assertEquals(3, targets.size());
            assertTrue(targets.asList().stream().anyMatch(target -> target.getAsJsonObject()
                    .get("canonical").getAsString().equals(definition.iri())));
            assertTrue(targets.asList().stream().anyMatch(target -> target.getAsJsonObject()
                    .get("canonical").getAsString().equals(outputMeaning.iri())));
            var compiledTriples = com.google.gson.JsonParser.parseString(qualified.evidence()).getAsJsonObject()
                    .getAsJsonObject("publication").get("triples").getAsString();
            var assertions = org.apache.jena.rdf.model.ModelFactory.createDefaultModel();
            var foreignDefinition = org.apache.jena.rdf.model.ModelFactory.createDefaultModel();
            try {
                org.apache.jena.riot.RDFDataMgr.read(assertions,new java.io.ByteArrayInputStream(
                        compiledTriples.getBytes(StandardCharsets.UTF_8)),org.apache.jena.riot.Lang.NTRIPLES);
                foreignDefinition.add(foreignDefinition.createResource("urn:foreign:offering"),
                        org.apache.jena.vocabulary.RDF.type,foreignDefinition.createResource(ROOT + "capability/CapabilityOffering"));
                assertThrows(SecurityException.class, () -> ((RegistryJournal)reopened).validateCompiled(
                        openApiRegistration,reopened.current().id(),assertions,
                        Map.of("urn:karabakom:graph:registry:foreign",foreignDefinition),() -> {}));
            } finally { assertions.close(); foreignDefinition.close(); }
            openApiQualification = qualified.id();
            assertEquals(catalogHead, reopened.current().id());
            assertEquals(List.of(openApiRegistration), ((RegistryJournal)reopened)
                    .list(Optional.empty(), envelope -> true));
            var security = configuredVerifier(directory.resolve("karabakom.yaml"));
            var actor = security.authenticate(issue(key,"api",
                    "registration:submit registration:read integration:write integration:read"), UUID.randomUUID());
            var acquisition = new org.karabakom.registry.acquisition.AuthorizedAcquisition(reopened, security,
                    List.of(new org.karabakom.registry.acquisition.AuthorizedAcquisition.Assignment("api", source)));
            assertArrayEquals(openApi.getBytes(StandardCharsets.UTF_8),
                    acquisition.originalEvidence(actor, source.id(), openApiAttempt));
        }
        try (var service = RegistrationService.open(directory)) {
            var correlation = UUID.randomUUID();
            var provider = service.authenticate(issue(key,"api",
                    "registration:submit registration:read integration:write integration:read"), correlation);
            var replay = service.submitOpenApi(provider, source, openApiAttempt, "1", "openapi-startup",
                    openApi.getBytes(StandardCharsets.UTF_8), correlation);
            assertFalse(replay.created());
            assertEquals(openApiRegistration, replay.receipt().registrationId());
            var registry = (SemanticRegistry)service.attach(SemanticRegistry::new);
            assertEquals("PENDING_CONFIRMATION", registry.qualifyTechnical(provider, openApiRegistration, correlation));
            var foreign = service.authenticate(issue(key,"other","registration:read"), UUID.randomUUID());
            assertTrue(service.status(foreign, openApiRegistration, UUID.randomUUID()).isEmpty());
            String incomplete = openApi.replace("OrchestrateInternalWork", "UnknownCapabilityForTriage");
            var triage = service.submitOpenApi(provider, source, UUID.randomUUID(), "1", "openapi-triage",
                    incomplete.getBytes(StandardCharsets.UTF_8), UUID.randomUUID());
            openApiTriage = triage.receipt().registrationId();
            assertEquals("EXCEPTION_TRIAGE", registry.qualifyTechnical(provider,
                    openApiTriage, UUID.randomUUID()));
            var corrected = service.submitOpenApi(provider, source, UUID.randomUUID(), "1", "openapi-correction",
                    openApi.getBytes(StandardCharsets.UTF_8), UUID.randomUUID());
            openApiCorrection = corrected.receipt().registrationId();
            assertEquals("PENDING_CONFIRMATION", registry.qualifyTechnical(provider,
                    openApiCorrection, UUID.randomUUID()));
        }
        try (var reopened = Tdb2KnowledgeStore.openOwned(installation)) {
            assertEquals(openApiQualification, ((RegistryJournal)reopened).qualification(openApiRegistration)
                    .orElseThrow().id());
            assertEquals("EXCEPTION_TRIAGE", ((RegistryJournal)reopened).qualification(openApiTriage)
                    .orElseThrow().state());
            assertEquals("PENDING_CONFIRMATION", ((RegistryJournal)reopened).qualification(openApiCorrection)
                    .orElseThrow().state());
            assertEquals(catalogHead, reopened.current().id());
        }
        int openApiPort;
        try (var socket = new java.net.ServerSocket(0, 1, java.net.InetAddress.getLoopbackAddress())) {
            openApiPort = socket.getLocalPort();
        }
        var openApiChild = new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                "-cp", System.getProperty("java.class.path"), RegistrationHttp.class.getName(),
                directory.toString(), Integer.toString(openApiPort), "local-reference")
                .redirectErrorStream(true).redirectOutput(directory.resolve("openapi-startup-child.log").toFile())
                .start();
        UUID httpOpenApiRegistration;
        try {
            var client = HttpClient.newHttpClient();
            var uri = URI.create("http://127.0.0.1:" + openApiPort + "/api/v1/registrations/openapi");
            awaitListener(openApiChild, client, uri);
            String requestBody = new com.google.gson.Gson().toJson(Map.of(
                    "source", source, "attempt", UUID.randomUUID().toString(), "revision", "1",
                    "key", "openapi-http", "documentBase64", Base64.getEncoder().encodeToString(
                            openApi.getBytes(StandardCharsets.UTF_8))));
            var request = HttpRequest.newBuilder(uri)
                    .header("Authorization", "Bearer " + issue(key,"api",
                            "registration:submit registration:read integration:write integration:read"))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(requestBody)).build();
            var admitted = client.send(request, HttpResponse.BodyHandlers.ofString());
            assertEquals(202, admitted.statusCode(), admitted.body());
            var result = com.google.gson.JsonParser.parseString(admitted.body()).getAsJsonObject();
            assertEquals("PRIVATE_QUALIFICATION", result.get("status").getAsString());
            httpOpenApiRegistration = UUID.fromString(result.get("registrationId").getAsString());
            checkOfferingResponse(client, request, httpOpenApiRegistration, key);
            var foreign = client.send(HttpRequest.newBuilder(URI.create(
                            "http://127.0.0.1:" + openApiPort + "/api/v1/registrations/" + httpOpenApiRegistration))
                    .header("Authorization", "Bearer " + issue(key,"other","registration:read"))
                    .GET().build(), HttpResponse.BodyHandlers.ofString());
            assertEquals(404, foreign.statusCode());
            var replay = client.send(request, HttpResponse.BodyHandlers.ofString());
            assertEquals(200, replay.statusCode(), replay.body());
            assertEquals(httpOpenApiRegistration.toString(), com.google.gson.JsonParser.parseString(replay.body())
                    .getAsJsonObject().get("registrationId").getAsString());
        } finally {
            openApiChild.destroy();
            if (!openApiChild.waitFor(15, java.util.concurrent.TimeUnit.SECONDS)) openApiChild.destroyForcibly();
        }
        try (var reopened = Tdb2KnowledgeStore.openOwned(installation)) {
            assertEquals("PENDING_CONFIRMATION", ((RegistryJournal)reopened)
                    .qualification(httpOpenApiRegistration).orElseThrow().state());
            assertTrue(((RegistryJournal)reopened).latest(httpOpenApiRegistration).isEmpty());
            assertEquals(catalogHead, reopened.current().id());
        }
        UUID historicalQualification;
        try (var reopened = Tdb2KnowledgeStore.openOwned(installation)) {
            var journal = (RegistryJournal)reopened;
            var current = journal.qualification(openApiRegistration).orElseThrow();
            String legacy = current.evidence().replaceAll(",\\\"selectorPath\\\":\\[[^]]*\\]", "");
            assertNotEquals(current.evidence(), legacy);
            var historical = journal.recordQualification(openApiRegistration, current.packetDigest(),
                    current.base(), current.policy(), "PENDING_CONFIRMATION", legacy, () -> {});
            historicalQualification = historical.id();
        }
        try (var service = RegistrationService.open(directory)) {
            var provider = service.authenticate(issue(key,"api",
                    "registration:submit registration:read integration:write integration:read"), UUID.randomUUID());
            var registry = (SemanticRegistry)service.attach(SemanticRegistry::new);
            assertEquals("PENDING_CONFIRMATION",registry.qualifyTechnical(provider,openApiRegistration,
                    UUID.randomUUID()));
        }
        try (var reopened = Tdb2KnowledgeStore.openOwned(installation)) {
            var repaired = ((RegistryJournal)reopened).qualification(openApiRegistration).orElseThrow();
            assertNotEquals(historicalQualification,repaired.id());
            assertTrue(repaired.evidence().contains("selectorPath"));
            assertEquals(catalogHead,reopened.current().id());
        }
        var g = SemanticDescriptionBuilder.Graph.ASSERTIONS;
        var builder = new SemanticDescriptionBuilder()
                .type(g,prefix+"asset","asset/Application")
                .type(g,prefix+"asset1","core/ResourceVersion")
                .link(g,prefix+"asset1","core/isVersionOf",prefix+"asset")
                .literal(g,prefix+"asset1","core/versionIdentifier","1","string")
                .type(g,prefix+"role","asset/ProviderRole")
                .link(g,prefix+"asset1","asset/hasProviderRole",prefix+"role")
                .type(g,prefix+"cap","capability/Capability")
                .type(g,prefix+"offer","capability/CapabilityOffering")
                .type(g,prefix+"offer1","core/ResourceVersion")
                .link(g,prefix+"offer1","core/isVersionOf",prefix+"offer")
                .literal(g,prefix+"offer1","core/versionIdentifier","1","string")
                .link(g,prefix+"offer1","capability/providerDeclaration",prefix+"role")
                .link(g,prefix+"offer1","capability/realizesCapability",prefix+"cap")
                .link(g,prefix+"offer1","capability/commitsToContractRevision",prefix+"contract1")
                .type(g,prefix+"contract","capability/CapabilityContract")
                .type(g,prefix+"contract1","core/ResourceVersion")
                .link(g,prefix+"contract1","core/isVersionOf",prefix+"contract")
                .literal(g,prefix+"contract1","core/versionIdentifier","1","string")
                .link(g,prefix+"contract1","capability/hasParameter",prefix+"in")
                .link(g,prefix+"contract1","capability/hasParameter",prefix+"out")
                .type(g,prefix+"in","capability/ContractParameter").label(g,prefix+"in","minimum cardinality","")
                .link(g,prefix+"in","capability/direction",ROOT+"capability/INPUT")
                .literal(g,prefix+"in","capability/minimumCardinality","1","integer")
                .literal(g,prefix+"in","capability/valueDatatype","http://www.w3.org/2001/XMLSchema#integer","anyURI")
                .type(g,prefix+"out","capability/ContractParameter").label(g,prefix+"out","work receipt","")
                .link(g,prefix+"out","capability/direction",ROOT+"capability/OUTPUT")
                .literal(g,prefix+"out","capability/minimumCardinality","1","integer")
                .type(g,prefix+"iface","interface/TechnicalInterface")
                .type(g,prefix+"iface1","core/ResourceVersion")
                .link(g,prefix+"iface1","core/isVersionOf",prefix+"iface")
                .literal(g,prefix+"iface1","core/versionIdentifier","1","string")
                .type(g,prefix+"op","interface/InterfaceOperation")
                .link(g,prefix+"iface1","interface/hasOperation",prefix+"op")
                .literal(g,prefix+"op","interface/operationIdentifier","OrchestrateInternalWork","string")
                .comment(g,prefix+"op","Coordinate a governed internal work sequence.")
                .link(g,prefix+"op","interface/protocol",ROOT+"interface/REST")
                .literal(g,prefix+"op","interface/protocolVersion","1","string")
                .link(g,prefix+"op","interface/usesEndpoint",prefix+"endpoint")
                .type(g,prefix+"endpoint","interface/Endpoint")
                .literal(g,prefix+"endpoint","interface/accessLocation","https://provider.example","anyURI")
                .literal(g,prefix+"endpoint","interface/transport","HTTPS","string")
                .type(g,prefix+"spec","interface/InterfaceSpecification")
                .type(g,prefix+"spec1","core/ResourceVersion")
                .link(g,prefix+"spec1","core/isVersionOf",prefix+"spec")
                .literal(g,prefix+"spec1","core/versionIdentifier","1","string")
                .link(g,prefix+"op","interface/specifiedBy",prefix+"spec1")
                .literal(g,prefix+"spec1","interface/artifactLocation","https://provider.example/schema","anyURI")
                .literal(g,prefix+"spec1","interface/artifactKind","Native","string")
                .literal(g,prefix+"spec1","interface/dialectVersion","json-schema-2020-12","string")
                .type(g,prefix+"binding","interface/ProtocolBinding")
                .type(g,prefix+"binding1","core/ResourceVersion")
                .link(g,prefix+"binding1","core/isVersionOf",prefix+"binding")
                .literal(g,prefix+"binding1","core/versionIdentifier","1","string")
                .link(g,prefix+"binding1","interface/exposesOfferingRevision",prefix+"offer1")
                .link(g,prefix+"binding1","interface/implementsContractRevision",prefix+"contract1")
                .link(g,prefix+"binding1","interface/usesOperation",prefix+"op")
                .link(g,prefix+"binding1","interface/interactionMode",ROOT+"interface/REQUEST_RESPONSE")
                .technicalSchema(prefix+"binding1",true,"json-schema-2020-12",
                        "{\"type\":\"object\",\"additionalProperties\":false,\"properties\":{\"minimumCardinality\":{\"type\":\"integer\",\"title\":\"minimum cardinality\",\"description\":\"Specifies the least number of occurrences of this slot in a conforming exchange.\"}},\"required\":[\"minimumCardinality\"]}")
                .technicalSchema(prefix+"binding1",false,"json-schema-2020-12",
                        "{\"type\":\"object\",\"additionalProperties\":false,\"properties\":{\"workReceipt\":{\"type\":\"object\",\"title\":\"work receipt\",\"description\":\"Recorded completion of governed internal work.\",\"additionalProperties\":false}},\"required\":[\"workReceipt\"]}")
                .technicalCorrespondence(prefix+"binding1",prefix+"inputSelector",prefix+"in","ARGUMENT","/minimumCardinality","JSON Pointer")
                .technicalCorrespondence(prefix+"binding1",prefix+"outputSelector",prefix+"out","RESULT","/workReceipt","JSON Pointer");
        byte[] bytes = (new String(builder.prepare(composition,"native-pending").payload(),
                StandardCharsets.UTF_8) + quad("urn:fixture:native:spec1",
                "<http://www.w3.org/2000/01/rdf-schema#comment>",
                "\"Example literal <" + ROOT + "governance/GovernancePolicy>\"")).getBytes(StandardCharsets.UTF_8);
        if ("NATIVE".equals(archive)) {
            checkOutputRemoval(archive,key,null,composition,new String(bytes,StandardCharsets.UTF_8),null,
                    outputMeaning.iri(),outputEdition);
            return;
        }
        if (mixedNative) {
            var original = new String(bytes,StandardCharsets.UTF_8);
            var neighbour = original.replace(prefix,prefix+"second-")
                    .replace("OrchestrateInternalWork","PaintGarage")
                    .replace("Coordinate a governed internal work sequence.","Paint a garage.");
            var combined = (original+"\n"+neighbour).getBytes(StandardCharsets.UTF_8);
            try (var service = RegistrationService.open(directory)) {
                var provider = service.authenticate(issue(key,"native","registration:submit registration:read"),UUID.randomUUID());
                var registry = (SemanticRegistry)service.attach(SemanticRegistry::new);
                var id = service.submit(provider,"1",composition,"two",combined,UUID.randomUUID()).receipt().registrationId();
                assertEquals("OFFERING_RESULTS",registry.qualifyNative(provider,id,UUID.randomUUID()));
                var children = service.offerings(provider,id,null,0,UUID.randomUUID()).items();
                assertEquals(2,children.size());
                assertEquals(1,children.stream().filter(c -> "TRIAGE".equals(c.outcome())).count());
                var child = children.stream().filter(c -> c.reviewId()!=null).findFirst().orElseThrow().reviewId();
                var ref = new java.util.concurrent.atomic.AtomicReference<Tdb2KnowledgeStore>();
                service.attach((RegistrationService.ManagementFactory)(security,store,owners)->{
                    ref.set((Tdb2KnowledgeStore)store);return registry;
                });
                var q = ref.get().qualification(child).orElseThrow();
                var evidence = com.google.gson.JsonParser.parseString(q.evidence()).getAsJsonObject();
                var triples = evidence.getAsJsonObject("publication").get("triples").getAsString();
                assertFalse(triples.contains("second-"));
                var reviewer = service.authenticate(issueHuman(key,"reviewer","independent-reviewer",
                        "registry:read registry:approve"),UUID.randomUUID());
                var decision = (RegistryJournal.Decision)registry.confirmNative(reviewer,child,q.id(),
                        evidence.get("digest").getAsString(),UUID.randomUUID());
                assertEquals("PUBLISHED",decision.state());
                assertTrue(triples.contains(prefix+"asset1>"));
                assertTrue(triples.contains(prefix+"iface1>"));
                assertTrue(registry.nativePublicationEligible(prefix+"offer1",ref.get().current().id()));
                assertTrue(ref.get().confirmation(id).isEmpty());
                assertEquals("VALIDATED",ref.get().latest(id).orElseThrow().state());
                assertTrue(ref.get().nativeOfferingRegistration(prefix+"second-offer1").isEmpty());
                var security = configuredVerifier(directory.resolve("karabakom.yaml"));
                var steward = security.authenticate(issue(key,"steward","registry:read registry:declaration"),
                        UUID.randomUUID());
                new EnterpriseSemanticCatalog(ref.get(),security).retire(steward,ref.get().current().id(),
                        outputMeaning.iri(),UUID.randomUUID());
                var siblings = original.replace(prefix,prefix+"third-") + "\n"
                        + original.replace(prefix,prefix+"repair-");
                var next = service.submit(provider,"1",composition,"shared",
                        siblings.getBytes(StandardCharsets.UTF_8),UUID.randomUUID())
                        .receipt().registrationId();
                assertEquals("EXCEPTION_TRIAGE",registry.qualifyNative(provider,next,UUID.randomUUID()));
                var blocked = service.offerings(provider,next,null,0,UUID.randomUUID()).items();
                assertEquals(2,blocked.size());
                assertTrue(blocked.stream().allMatch(item -> "TRIAGE".equals(item.outcome())
                        && item.reviewId()==null));
            }
            return;
        }
        if (assisted) {
            for (boolean nativeOrigin : List.of(false,true)) {
                UUID id;
                try (var service = RegistrationService.open(directory);
                     var jobs = simulatedCapability(null,0,wrong ? "wrong" : bound ? "bound" : null)) {
                    var provider = service.authenticate(nativeOrigin
                            ? issue(key,"native","registration:submit registration:read")
                            : issue(key,"api","registration:submit registration:read integration:write integration:read"),
                            UUID.randomUUID());
                    var registry = (SemanticRegistry)service.attach(SemanticRegistry::new);
                    if (wrong) enableAutomaticReview(registry);
                    registry.isolatedAssistance(jobs);
                    var document = (nativeOrigin ? new String(bytes,StandardCharsets.UTF_8) : openApi)
                            .replace("OrchestrateInternalWork",wrong ? "CancelTasks" : "ArrangeTasks")
                            .replace("Orchestrate internal work",wrong ? "Cancel tasks" : "Arrange tasks")
                            .replace("Coordinate a governed internal work sequence.",wrong ? "Cancel scheduled work." : "Schedule work.")
                            .getBytes(StandardCharsets.UTF_8);
                    var payload = nativeOrigin ? document : new com.google.gson.Gson().toJson(Map.of(
                            "source",source,"attempt",UUID.randomUUID(),"revision","1","key","gap",
                            "documentBase64",Base64.getEncoder().encodeToString(document))).getBytes(StandardCharsets.UTF_8);
                    id = org.karabakom.registration.QualificationListener.submit(service,registry,nativeOrigin
                            ? issue(key,"native","registration:submit registration:read")
                            : issue(key,"api","registration:submit registration:read integration:write integration:read"),
                            nativeOrigin ? "" : "/openapi",composition,payload);
                    java.util.function.Supplier<String> qualify = () -> nativeOrigin
                            ? registry.qualifyNative(provider,id,UUID.randomUUID())
                            : registry.qualifyTechnical(provider,id,UUID.randomUUID());
                    awaitAssisted(jobs,id);
                    assertEquals(bound ? "EXCEPTION_TRIAGE" : "PENDING_CONFIRMATION",qualify.get());
                    assertEquals(1,jobs.metrics().calls());
                }
                try (var reopened = Tdb2KnowledgeStore.openOwned(installation)) {
                    if (wrong) {
                        verifyWrongProposal(reopened,installation,key,id,catalogHead,composition,definition.iri(),
                                nativeOrigin ? "urn:fixture:native:asset" : "urn:fixture:openapi:source");
                        continue;
                    }
                    if (bound) {
                        var stored = reopened.qualification(id).orElseThrow();
                        assertEquals("EXCEPTION_TRIAGE",stored.state());
                        assertTrue(stored.evidence().contains("CALIBRATION_UNAVAILABLE"));
                        assertTrue(reopened.confirmation(id).isEmpty());
                        assertTrue(reopened.latest(id).filter(d -> d.state().equals("PUBLISHED")).isEmpty());
                        continue;
                    }
                    var security = configuredVerifier(directory.resolve("karabakom.yaml"));
                    var reviewer = security.authenticate(issueHuman(key,"reviewer","independent-reviewer",
                            "registry:read registry:approve"),UUID.randomUUID());
                    var registry = SemanticRegistry.fromStorage(security,reopened,installation.registrationAssignments());
                    registry.isolatedAssistedReview();
                    var q = reopened.qualification(id).orElseThrow();
                    var digest = com.google.gson.JsonParser.parseString(q.evidence()).getAsJsonObject()
                            .get("digest").getAsString();
                    var details = (Map<?,?>)registry.approvals(reviewer,Map.of("registration",id.toString(),
                            "qualificationRevision",q.id().toString(),"associationDigest",digest,"section","proposal"),
                            UUID.randomUUID(),new ProviderReadBudget());
                    assertEquals(true,details.get("canConfirmAssisted"));
                    assertEquals(false,details.get("more"));
                    assertTrue(reopened.confirmation(id).isEmpty());
                    var inspected = (UUID)details.get("inspection");
                    assertNotNull(inspected);
                    registry.confirmAssisted(reviewer,id,q.id(),digest,null,null,inspected,UUID.randomUUID());
                    assertEquals(q.id(),reopened.confirmation(id).orElseThrow().qualification());
                    assertEquals("PUBLISHED",reopened.latest(id).orElseThrow().state());
                    assertThrows(IllegalStateException.class,() -> registry.confirmAssisted(reviewer,id,
                            q.id(),digest,null,null,inspected,UUID.randomUUID()));
                }
            }
            return;
        }
        int port;
        try (var socket = new java.net.ServerSocket(0, 1, java.net.InetAddress.getLoopbackAddress())) {
            port = socket.getLocalPort();
        }
        var child = new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                "-cp", System.getProperty("java.class.path"), RegistrationHttp.class.getName(),
                directory.toString(), Integer.toString(port), "local-reference")
                .redirectErrorStream(true).redirectOutput(directory.resolve("native-pending-child.log").toFile())
                .start();
        UUID pendingId;
        UUID governedId;
        try {
            var client = HttpClient.newHttpClient();
            var uri = URI.create("http://127.0.0.1:" + port + "/api/v1/registrations");
            awaitListener(child, client, uri);
            var request = HttpRequest.newBuilder(uri)
                    .header("Authorization", "Bearer " + issue(key,"native","registration:submit registration:read"))
                    .header("Content-Type", "application/n-quads")
                    .header("Registration-Version", "1")
                    .header("Ontology-Composition", composition)
                    .header("Idempotency-Key", "native-pending")
                    .POST(HttpRequest.BodyPublishers.ofByteArray(bytes)).build();
            var admitted = client.send(request, HttpResponse.BodyHandlers.ofString());
            assertEquals(202, admitted.statusCode(), admitted.body());
            var json = com.google.gson.JsonParser.parseString(admitted.body()).getAsJsonObject();
            assertEquals("PRIVATE_QUALIFICATION", json.get("status").getAsString());
            pendingId = UUID.fromString(json.get("registrationId").getAsString());
            checkOfferingResponse(client, request, pendingId, key);
            var otherReceipt = client.send(HttpRequest.newBuilder(URI.create(
                            "http://127.0.0.1:" + port + "/api/v1/registrations/" + pendingId))
                    .header("Authorization", "Bearer " + issue(key,"other","registration:read"))
                    .GET().build(), HttpResponse.BodyHandlers.ofString());
            assertEquals(404, otherReceipt.statusCode());
            var privateRoute = client.send(HttpRequest.newBuilder(URI.create(
                            "http://127.0.0.1:" + port + "/api/v1/registry/registrations/" + pendingId))
                    .header("Authorization", "Bearer " + issue(key,"application-assessor","registry:read"))
                    .GET().build(), HttpResponse.BodyHandlers.ofString());
            assertEquals(404, privateRoute.statusCode());
            var replay = client.send(request, HttpResponse.BodyHandlers.ofString());
            assertEquals(200, replay.statusCode(), replay.body());
            assertEquals(pendingId.toString(), com.google.gson.JsonParser.parseString(replay.body())
                    .getAsJsonObject().get("registrationId").getAsString());
            byte[] declared = (new String(bytes,StandardCharsets.UTF_8)
                    + quad("urn:fixture:native:policy", TYPE, "<" + ROOT + "governance/GovernancePolicy>")
                    + quad("urn:fixture:native:policy1", TYPE, "<" + ROOT + "core/ResourceVersion>")
                    + quad("urn:fixture:native:policy1", "<" + ROOT + "core/isVersionOf>",
                            "<urn:fixture:native:policy>")
                    + quad("urn:fixture:native:policy1", "<" + ROOT + "core/versionIdentifier>", "\"1\""))
                    .getBytes(StandardCharsets.UTF_8);
            var governed = client.send(HttpRequest.newBuilder(uri)
                    .header("Authorization", "Bearer " + issue(key,"native","registration:submit registration:read"))
                    .header("Content-Type", "application/n-quads")
                    .header("Registration-Version", "1")
                    .header("Ontology-Composition", composition)
                    .header("Idempotency-Key", "native-governed")
                    .POST(HttpRequest.BodyPublishers.ofByteArray(declared)).build(),
                    HttpResponse.BodyHandlers.ofString());
            assertEquals(202, governed.statusCode(), governed.body());
            governedId = UUID.fromString(com.google.gson.JsonParser.parseString(governed.body())
                    .getAsJsonObject().get("registrationId").getAsString());
        } finally {
            child.destroy();
            if (!child.waitFor(15, java.util.concurrent.TimeUnit.SECONDS)) child.destroyForcibly();
        }
        UUID qualificationRevision;
        try (var reopened = Tdb2KnowledgeStore.openOwned(installation)) {
            var result = ((RegistryJournal)reopened).qualification(pendingId).orElseThrow();
            qualificationRevision = result.id();
            assertEquals("PENDING_CONFIRMATION", result.state(), result.evidence());
            var qualified = com.google.gson.JsonParser.parseString(result.evidence()).getAsJsonObject();
            var association = qualified.getAsJsonObject("identity").getAsJsonArray("targets");
            assertEquals(3, association.size());
            assertTrue(association.asList().stream().anyMatch(target ->
                    target.getAsJsonObject().get("canonical").getAsString().equals(definition.iri())
                            && target.getAsJsonObject().getAsJsonArray("selector").asList().stream()
                                    .map(com.google.gson.JsonElement::getAsString)
                                    .toList().equals(List.of("operations",prefix+"binding1"))));
            assertTrue(association.asList().stream().anyMatch(target ->
                    target.getAsJsonObject().getAsJsonArray("selector").asList().stream()
                            .map(com.google.gson.JsonElement::getAsString).toList().equals(List.of(
                                    "operations",prefix+"binding1","outputSchema","properties","workReceipt"))
                            && target.getAsJsonObject().get("canonical").getAsString().equals(outputMeaning.iri())));
            assertEquals(64, qualified.get("digest").getAsString().length());
            assertEquals(catalogHead, reopened.current().id());
            assertEquals("VALIDATED", ((RegistryJournal)reopened).latest(pendingId).orElseThrow().state());
            var security = configuredVerifier(directory.resolve("karabakom.yaml"));
            var registry = SemanticRegistry.fromStorage(security, reopened, installation.registrationAssignments());
            var projection = (Map<?,?>)registry.execute(security.applicationAssessor(), Operation.READ,
                    pendingId, null, UUID.randomUUID());
            assertEquals("PENDING_CONFIRMATION", projection.get("state"));
            assertTrue(projection.containsKey("qualification"));
            var search = security.authenticate(issue(key,"search","discovery:read describe:read"), UUID.randomUUID());
            try (var runtime = new org.karabakom.runtime.RuntimeRegistry(reopened,security,
                    installation.registrationAssignments(),
                    new org.karabakom.setup.RuntimePolicy(true,90,30,16,16,8,8,64,4096,10,60))) {
                var discovery = new org.karabakom.discovery.DiscoveryService(reopened,security,runtime,
                        installation.registrationAssignments(),installation.discoveryPolicy().orElseThrow(),registry);
                assertTrue(discovery.search(search,new org.karabakom.discovery.DiscoveryService.Request(
                        composition,definition.iri(),16,List.of(),List.of(),Set.of(),true,null),
                        UUID.randomUUID()).conditional().isEmpty());
            }
        }
        try (var service = RegistrationService.open(directory)) {
            var correlation = UUID.randomUUID();
            var provider = service.authenticate(issue(key,"native","registration:submit registration:read"), correlation);
            var registry = (SemanticRegistry)service.attach(SemanticRegistry::new);
            concurrentReplay(pendingId, () -> service.submit(provider,"1",composition,"native-pending",
                    bytes,UUID.randomUUID()).receipt().registrationId());
            var replay = service.submit(provider,"1",composition,"native-pending",bytes,correlation);
            assertFalse(replay.created());
            assertEquals(pendingId, replay.receipt().registrationId());
            assertEquals("PENDING_CONFIRMATION", registry.qualifyNative(provider,pendingId,correlation));
        }
        UUID rejectedProposal;
        byte[] obsolete = new String(bytes,StandardCharsets.UTF_8).replace("Example literal","Obsolete literal")
                .getBytes(StandardCharsets.UTF_8);
        try (var service = RegistrationService.open(directory)) {
            var correlation = UUID.randomUUID();
            var provider = service.authenticate(issue(key,"native","registration:submit registration:read"),correlation);
            var registry = (SemanticRegistry)service.attach(SemanticRegistry::new);
            rejectedProposal = service.submit(provider,"1",composition,"obsolete",obsolete,correlation).receipt().registrationId();
            assertEquals("PENDING_CONFIRMATION",registry.qualifyNative(provider,rejectedProposal,correlation));
        }
        try (var reopened = Tdb2KnowledgeStore.openOwned(installation)) {
            var security = configuredVerifier(directory.resolve("karabakom.yaml"));
            var registry = SemanticRegistry.fromStorage(security,reopened,installation.registrationAssignments());
            var reviewer = security.authenticate(issueHuman(key,"reviewer","independent-reviewer",
                    "registry:read registry:approve registry:reject"), UUID.randomUUID());
            assertThrows(IllegalArgumentException.class, () -> reopened.declare(rejectedProposal,
                    new RegistryJournal.Intent("COEXIST",null,null,null,"fixture provider"),() -> {}));
            var q = ((RegistryJournal)reopened).qualification(rejectedProposal).orElseThrow();
            var digest = com.google.gson.JsonParser.parseString(q.evidence()).getAsJsonObject().get("digest").getAsString();
            assertThrows(IllegalArgumentException.class, () -> registry.rejectQualification(reviewer,rejectedProposal,
                    q.id(),digest," ",UUID.randomUUID()));
            assertThrows(IllegalArgumentException.class, () -> registry.rejectQualification(reviewer,rejectedProposal,
                    q.id(),digest,"\u00a0",UUID.randomUUID()));
            assertThrows(IllegalStateException.class, () -> registry.rejectQualification(reviewer,rejectedProposal,
                    UUID.randomUUID(),digest,"Correct description",UUID.randomUUID()));
            var observer = security.authenticate(issueHuman(key,"reviewer","independent-reviewer","registry:read"),UUID.randomUUID());
            var detail = (Map<?,?>)registry.approvals(observer,Map.of("registration",rejectedProposal.toString(),
                    "qualificationRevision",q.id().toString(),"associationDigest",digest),UUID.randomUUID(),
                    new org.karabakom.persistence.ProviderReadBudget());
            assertEquals(false,detail.get("canReject"));
            assertEquals(false,detail.get("canApprove"));
            assertThrows(SecurityException.class, () -> registry.rejectQualification(observer,rejectedProposal,
                    q.id(),digest,"Correct description",UUID.randomUUID()));
            var self = security.authenticate(issueHuman(key,"reviewer","native","registry:read registry:reject"),UUID.randomUUID());
            assertThrows(SecurityException.class, () -> registry.rejectQualification(self,rejectedProposal,
                    q.id(),digest,"Correct description",UUID.randomUUID()));
            var rejected = registry.rejectQualification(reviewer,rejectedProposal,q.id(),digest,"Correct description",UUID.randomUUID());
            assertEquals(rejected,registry.rejectQualification(reviewer,rejectedProposal,q.id(),digest,"Correct description",UUID.randomUUID()));
            assertThrows(IllegalStateException.class, () -> registry.confirmNative(reviewer,rejectedProposal,q.id(),digest,UUID.randomUUID()));
            assertEquals(catalogHead,reopened.current().id());
        }
        try (var service = RegistrationService.open(directory)) {
            var correlation = UUID.randomUUID();
            var provider = service.authenticate(issue(key,"native","registration:submit registration:read"),correlation);
            assertEquals("Correct description",service.status(provider,rejectedProposal,correlation).orElseThrow().remediationReason());
            var duplicate = service.submit(provider,"1",composition,"obsolete-again",obsolete,correlation);
            var registry = (SemanticRegistry)service.attach(SemanticRegistry::new);
            assertEquals("REJECTED_DUPLICATE",registry.qualifyNative(provider,duplicate.receipt().registrationId(),correlation));
            assertEquals("REJECTED_DUPLICATE",service.status(provider,duplicate.receipt().registrationId(),correlation).orElseThrow().status());
        }
        UUID publishedHead;
        UUID publicationReceipt;
        String confirmedDigest;
        try (var reopened = Tdb2KnowledgeStore.openOwned(installation)) {
            assertEquals(qualificationRevision, ((RegistryJournal)reopened)
                    .qualification(pendingId).orElseThrow().id());
            assertEquals("VALIDATED", ((RegistryJournal)reopened).inspect(governedId)
                    .validation().orElseThrow().state());
            assertEquals("EXCEPTION_TRIAGE", ((RegistryJournal)reopened).qualification(governedId)
                    .orElseThrow().state());
            assertEquals(catalogHead, reopened.current().id());
            var security = configuredVerifier(directory.resolve("karabakom.yaml"));
            var registry = SemanticRegistry.fromStorage(security, reopened, installation.registrationAssignments());
            var reviewer = security.authenticate(issueHuman(key,"reviewer","independent-reviewer",
                    "registry:read registry:approve"), UUID.randomUUID());
            var evidence = com.google.gson.JsonParser.parseString(((RegistryJournal)reopened)
                    .qualification(pendingId).orElseThrow().evidence()).getAsJsonObject();
            String associationDigest = evidence.get("digest").getAsString();
            checkPending(registry,reviewer,pendingId,qualificationRevision,associationDigest);
            confirmedDigest = associationDigest;
            var machineReviewer = security.authenticate(issue(key,"reviewer","registry:read registry:approve"),
                    UUID.randomUUID());
            assertThrows(SecurityException.class, () -> registry.confirmNative(machineReviewer,pendingId,
                    qualificationRevision,associationDigest,UUID.randomUUID()));
            var relatedReviewer = security.authenticate(issueHuman(key,"reviewer","native",
                    "registry:read registry:approve"),UUID.randomUUID());
            assertThrows(SecurityException.class, () -> registry.confirmNative(relatedReviewer,pendingId,
                    qualificationRevision,associationDigest,UUID.randomUUID()));
            assertEquals("QUALIFICATION_STALE", assertThrows(IllegalStateException.class,
                    () -> registry.confirmNative(reviewer,pendingId,UUID.randomUUID(),associationDigest,
                            UUID.randomUUID())).getMessage());
            assertEquals("ASSOCIATION_CHANGED", assertThrows(IllegalStateException.class,
                    () -> registry.confirmNative(reviewer,pendingId,qualificationRevision,"0".repeat(64),
                            UUID.randomUUID())).getMessage());
            assertTrue(((RegistryJournal)reopened).confirmation(pendingId).isEmpty());
            assertEquals(catalogHead,reopened.current().id());
            var steward = security.authenticate(issue(key,"steward","registry:read registry:declaration"),
                    UUID.randomUUID());
            var unrelatedCalls = new java.util.concurrent.atomic.AtomicInteger();
            var unrelated = (RegistryJournal)java.lang.reflect.Proxy.newProxyInstance(
                    RegistryJournal.class.getClassLoader(),new Class<?>[]{RegistryJournal.class},
                    (proxy,method,args) -> {
                        if (method.getName().equals("publishConfirmedNative")
                                && unrelatedCalls.getAndIncrement() == 0)
                            reopened.advanceCanonicalResolution(reopened.current().id(), () -> {});
                        try { return method.invoke(reopened,args); }
                        catch (java.lang.reflect.InvocationTargetException wrapped) { throw wrapped.getCause(); }
                    });
            var retryRegistry = new SemanticRegistry(security,reopened,reopened,unrelated,reopened,reopened,
                    installation.registrationAssignments());
            var published = (RegistryJournal.Decision)retryRegistry.confirmNative(reviewer,pendingId,
                    qualificationRevision,associationDigest,UUID.randomUUID());
            assertEquals(2,unrelatedCalls.get());
            assertEquals("PUBLISHED", published.state());
            assertNotEquals(catalogHead, reopened.current().id());
            publicationReceipt = published.id();
            publishedHead = reopened.current().id();
            assertFalse(reopened.current().active().contains(SemanticRegistry.graphFor(prefix + "cap")));
            assertTrue(registry.catalog().find(steward,publishedHead,definition.iri(),UUID.randomUUID()).isPresent());
            assertEquals(qualificationRevision, ((RegistryJournal)reopened)
                    .confirmation(pendingId).orElseThrow().qualification());
            var search = security.authenticate(issue(key,"search","discovery:read describe:read"), UUID.randomUUID());
            try (var runtime = new org.karabakom.runtime.RuntimeRegistry(reopened,security,
                    installation.registrationAssignments(),
                    new org.karabakom.setup.RuntimePolicy(true,90,30,16,16,8,8,64,4096,10,60))) {
                var discovery = new org.karabakom.discovery.DiscoveryService(reopened,security,runtime,
                        installation.registrationAssignments(),installation.discoveryPolicy().orElseThrow(),registry);
                var response = discovery.search(search,new org.karabakom.discovery.DiscoveryService.Request(
                        composition,definition.iri(),16,List.of(),List.of(),Set.of(),true,null),UUID.randomUUID());
                assertTrue(response.conditional().stream().anyMatch(candidate ->
                        candidate.offering().equals(prefix + "offer1")
                                && candidate.capability().equals(definition.iri())));
                assertEquals(prefix + "offer1",discovery.describe(search,
                        org.karabakom.discovery.DiscoveryService.Kind.OFFERING,prefix + "offer1",
                        UUID.randomUUID()).iri());
            }
        }
        // A live reviewer grant change makes the published Native offering ineligible.
        Files.writeString(directory.resolve("karabakom.yaml"), configuration.replace(
                "reviewer: {permissions: ['registry:read','registry:approve'",
                "reviewer: {permissions: ['registry:read'"));
        try (var reopened = Tdb2KnowledgeStore.openOwned(installation)) {
            var security = configuredVerifier(directory.resolve("karabakom.yaml"));
            var registry = SemanticRegistry.fromStorage(security,reopened,installation.registrationAssignments());
            var search = security.authenticate(issue(key,"search","discovery:read describe:read"),UUID.randomUUID());
            try (var runtime = new org.karabakom.runtime.RuntimeRegistry(reopened,security,
                    installation.registrationAssignments(),
                    new org.karabakom.setup.RuntimePolicy(true,90,30,16,16,8,8,64,4096,10,60))) {
                var discovery = new org.karabakom.discovery.DiscoveryService(reopened,security,runtime,
                        installation.registrationAssignments(),installation.discoveryPolicy().orElseThrow(),registry);
                assertTrue(discovery.search(search,new org.karabakom.discovery.DiscoveryService.Request(
                        composition,definition.iri(),16,List.of(),List.of(),Set.of(),true,null),
                        UUID.randomUUID()).conditional().isEmpty());
            }
        } finally { Files.writeString(directory.resolve("karabakom.yaml"), configuration); }
        var password = directory.resolve("native-tls-password");
        Files.writeString(password,UUID.randomUUID().toString());
        var serverKeys = directory.resolve("native-server.p12");
        var keytool = Path.of(System.getProperty("java.home"),"bin","keytool").toString();
        assertEquals(0,new ProcessBuilder(keytool,"-genkeypair","-alias","server","-keyalg","RSA",
                "-keysize","2048","-storetype","PKCS12","-keystore",serverKeys.toString(),
                "-storepass:file",password.toString(),"-dname","CN=localhost","-ext","SAN=dns:localhost",
                "-validity","2").redirectErrorStream(true)
                .redirectOutput(directory.resolve("native-keytool.log").toFile()).start().waitFor());
        var keys = java.security.KeyStore.getInstance(serverKeys.toFile(),Files.readString(password).toCharArray());
        var anchors = java.security.KeyStore.getInstance("PKCS12");
        anchors.load(null,null);
        anchors.setCertificateEntry("native-server",keys.getCertificate("server"));
        var trust = javax.net.ssl.TrustManagerFactory.getInstance(javax.net.ssl.TrustManagerFactory.getDefaultAlgorithm());
        trust.init(anchors);
        var tls = javax.net.ssl.SSLContext.getInstance("TLS");
        tls.init(null,trust.getTrustManagers(),null);
        var tlsClient = HttpClient.newBuilder().sslContext(tls).build();
        int tlsPort;
        try (var socket = new java.net.ServerSocket(0,1,java.net.InetAddress.getLoopbackAddress())) {
            tlsPort = socket.getLocalPort();
        }
        var launch = new ProcessBuilder(Path.of(System.getProperty("java.home"),"bin","java").toString(),
                "-cp",System.getProperty("java.class.path"),RegistryHttpTestServer.class.getName(),
                directory.toString(),Integer.toString(tlsPort),"https");
        launch.environment().put("KARABAKOM_TLS_BIND","127.0.0.1");
        launch.environment().put("KARABAKOM_TLS_KEYSTORE",serverKeys.toString());
        launch.environment().put("KARABAKOM_TLS_PASSWORD_FILE",password.toString());
        var repairs = new ArrayList<UUID>();
        var tlsServer = launch.redirectErrorStream(true)
                .redirectOutput(directory.resolve("native-confirm-child.log").toFile()).start();
        try {
            var uri = URI.create("https://localhost:" + tlsPort + "/api/v1/registry/registrations/"
                    + pendingId + "/confirm");
            awaitListener(tlsServer, tlsClient, uri);
            String body = "{\"qualificationRevision\":\"" + qualificationRevision
                    + "\",\"associationDigest\":\"" + confirmedDigest + "\"}";
            var denied = tlsClient.send(HttpRequest.newBuilder(uri)
                    .header("Authorization","Bearer " + issue(key,"reviewer","registry:read registry:approve"))
                    .header("Content-Type","application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body)).build(),HttpResponse.BodyHandlers.ofString());
            assertEquals(403,denied.statusCode(),denied.body());
            var confirmed = tlsClient.send(HttpRequest.newBuilder(uri)
                    .header("Authorization","Bearer " + issueHuman(key,"reviewer","independent-reviewer",
                            "registry:read registry:approve"))
                    .header("Content-Type","application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body)).build(),HttpResponse.BodyHandlers.ofString());
            assertEquals(200,confirmed.statusCode(),confirmed.body());
            assertTrue(confirmed.body().contains(publicationReceipt.toString()));
            // Keep the published offering immutable. Revise only a new provider binding.
            String complete = new String(bytes,StandardCharsets.UTF_8).replace(prefix,prefix+"repair-");
            String incomplete = complete.lines().filter(line -> !line.contains("interface/technicalOutputSchema>")
                    && !line.contains(prefix+"repair-outputSelector>")).collect(java.util.stream.Collectors.joining("\n","","\n"));
            String corrected = complete.replace(prefix+"repair-binding1>",prefix+"repair-binding2>")
                    .replace("repair-binding2> <"+ROOT+"core/versionIdentifier> \"1\"",
                            "repair-binding2> <"+ROOT+"core/versionIdentifier> \"2\"");
            assertTrue(corrected.contains("repair-binding2> <"+ROOT+"core/versionIdentifier> \"2\""));
            for (String packet : List.of(incomplete,corrected)) {
                var response = tlsClient.send(HttpRequest.newBuilder(uri.resolve("/api/v1/registrations"))
                        .header("Authorization","Bearer " + issue(key,"native","registration:submit registration:read"))
                        .header("Content-Type","application/n-quads").header("Registration-Version","1")
                        .header("Ontology-Composition",composition).header("Idempotency-Key","repair-"+repairs.size())
                        .POST(HttpRequest.BodyPublishers.ofString(packet)).build(),HttpResponse.BodyHandlers.ofString());
                assertEquals(202,response.statusCode(),response.body());
                repairs.add(UUID.fromString(com.google.gson.JsonParser.parseString(response.body())
                        .getAsJsonObject().get("registrationId").getAsString()));
            }
            var intent = tlsClient.send(HttpRequest.newBuilder(uri.resolve("/api/v1/registrations/"
                    + repairs.getLast() + "/intent"))
                    .header("Authorization","Bearer " + issue(key,"native","registration:submit registration:read"))
                    .header("Content-Type","application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(new com.google.gson.Gson().toJson(Map.of(
                            "effect","COEXIST","predecessorRegistration",pendingId,
                            "predecessorPublication",publicationReceipt)))).build(),HttpResponse.BodyHandlers.ofString());
            assertEquals(200,intent.statusCode(),intent.body());
        } finally {
            tlsServer.destroy();
            if (!tlsServer.waitFor(15,java.util.concurrent.TimeUnit.SECONDS)) tlsServer.destroyForcibly();
        }
        try (var service = RegistrationService.open(directory)) {
            var correlation = UUID.randomUUID();
            var provider = service.authenticate(issue(key,"native","registration:submit registration:read"),correlation);
            var registry = (SemanticRegistry)service.attach(SemanticRegistry::new);
            concurrentReplay(pendingId, () -> service.submit(provider,"1",composition,"native-pending",
                    bytes,UUID.randomUUID()).receipt().registrationId());
            var replay = service.submit(provider,"1",composition,"native-pending",bytes,correlation);
            assertFalse(replay.created());
            assertEquals("PUBLISHED",registry.qualifyNative(provider,pendingId,correlation));
            assertEquals("PUBLISHED",service.status(provider,pendingId,correlation).orElseThrow().status());
        }
        try (var reopened = Tdb2KnowledgeStore.openOwned(installation)) {
            assertEquals(publishedHead,reopened.current().id());
            assertEquals(publicationReceipt,((RegistryJournal)reopened).latest(pendingId).orElseThrow().id());
            var broken = repairs.getFirst();
            var fixed = repairs.getLast();
            var failure = reopened.qualification(broken).orElseThrow();
            assertEquals("EXCEPTION_TRIAGE",failure.state());
            assertEquals("PENDING_CONFIRMATION",reopened.qualification(fixed).orElseThrow().state());
            assertTrue(reopened.confirmation(fixed).isEmpty());
            var security = configuredVerifier(directory.resolve("karabakom.yaml"));
            var reviewer = security.authenticate(issueHuman(key,"reviewer","independent-reviewer",
                    "registry:read"),UUID.randomUUID());
            var registry = SemanticRegistry.fromStorage(security,reopened,installation.registrationAssignments());
            var issues = (Map<?,?>)registry.approvals(reviewer,Map.of("queue","triage","registration",broken.toString(),
                    "qualificationRevision",failure.id().toString()),UUID.randomUUID(),new ProviderReadBudget());
            assertEquals("INCOMPLETE_TECHNICAL_CONTRACT",issues.get("category"));
            assertEquals(prefix+"repair-binding1",((Map<?,?>)((List<?>)issues.get("items")).getFirst()).get("contract"));
            var validation = (Map<?,?>)registry.approvals(reviewer,Map.of("queue","triage","section","validation",
                    "registration",broken.toString(),"qualificationRevision",failure.id().toString()),
                    UUID.randomUUID(),new ProviderReadBudget());
            var checks = (Map<?,?>)validation.get("checks");
            assertEquals("FAILED",checks.get("contract"));
            for (String gate : List.of("coverage","matching","identity","graph","shacl","dependencies"))
                assertEquals("NOT_EXECUTED",checks.get(gate),gate);
            assertFalse(checks.containsKey("schema"));
            var page = (Map<?,?>)registry.approvals(reviewer,Map.of("origin","NATIVE"),
                    UUID.randomUUID(),new ProviderReadBudget());
            var ids = ((List<?>)page.get("items")).stream().map(row -> ((Map<?,?>)row).get("registration")).toList();
            assertTrue(ids.contains(fixed));
            assertFalse(ids.contains(broken));
            assertEquals(publishedHead,reopened.current().id());
            assertEquals(publicationReceipt,reopened.latest(pendingId).orElseThrow().id());
        }
        byte[] interruptedBytes = new String(bytes,StandardCharsets.UTF_8)
                .replace(prefix,prefix + "second-").getBytes(StandardCharsets.UTF_8);
        UUID interruptedId;
        Files.writeString(directory.resolve("karabakom.yaml"), configuration.replace(
                "application-uniqueness: {permissions: ['registry:read']",
                "application-uniqueness: {permissions: ['registry:validate']"));
        try (var service = RegistrationService.open(directory)) {
            var correlation = UUID.randomUUID();
            var provider = service.authenticate(issue(key,"native","registration:submit registration:read"),correlation);
            var registry = (SemanticRegistry)service.attach(SemanticRegistry::new);
            interruptedId = service.submit(provider,"1",composition,"native-interrupted",interruptedBytes,
                    correlation).receipt().registrationId();
            assertEquals("EXCEPTION_TRIAGE",registry.qualifyNative(provider,interruptedId,correlation));
            assertEquals("PRIVATE_QUALIFICATION",service.status(provider,interruptedId,correlation).orElseThrow().status());
        } finally { Files.writeString(directory.resolve("karabakom.yaml"), configuration); }
        try (var reopened = Tdb2KnowledgeStore.openOwned(installation)) {
            var privateEvidence = ((RegistryJournal)reopened).qualification(interruptedId).orElseThrow().evidence();
            assertTrue(privateEvidence.contains("STEWARDSHIP_REQUIRED"));
            assertFalse(privateEvidence.contains(definition.iri()));
            assertEquals(publishedHead,reopened.current().id());
        }
        try (var service = RegistrationService.open(directory)) {
            var correlation = UUID.randomUUID();
            var provider = service.authenticate(issue(key,"native","registration:submit registration:read"),correlation);
            var registry = (SemanticRegistry)service.attach(SemanticRegistry::new);
            assertFalse(service.submit(provider,"1",composition,"native-interrupted",interruptedBytes,
                    correlation).created());
            assertEquals("PENDING_CONFIRMATION",registry.qualifyNative(provider,interruptedId,correlation));
        }
        try (var reopened = Tdb2KnowledgeStore.openOwned(installation)) {
            reopened.declare(interruptedId,new RegistryJournal.Intent("COEXIST",null,null,rejectedProposal,
                    "fixture provider"),() -> {});
            var q = ((RegistryJournal)reopened).qualification(interruptedId).orElseThrow();
            var security = configuredVerifier(directory.resolve("karabakom.yaml"));
            var reviewer = security.authenticate(issueHuman(key,"reviewer","independent-reviewer",
                    "registry:read registry:approve"),UUID.randomUUID());
            var fault = (RegistryJournal)java.lang.reflect.Proxy.newProxyInstance(
                    RegistryJournal.class.getClassLoader(),new Class<?>[]{RegistryJournal.class},
                    (proxy,method,args) -> {
                        if (method.getName().equals("publishConfirmedNative"))
                            throw new IllegalStateException("INJECTED_INTERRUPTION");
                        try { return method.invoke(reopened,args); }
                        catch (java.lang.reflect.InvocationTargetException wrapped) { throw wrapped.getCause(); }
                    });
            var registry = new SemanticRegistry(security,reopened,reopened,fault,reopened,reopened,
                    installation.registrationAssignments());
            String associationDigest = com.google.gson.JsonParser.parseString(q.evidence()).getAsJsonObject()
                    .get("digest").getAsString();
            assertEquals("INJECTED_INTERRUPTION",assertThrows(IllegalStateException.class,
                    () -> registry.confirmNative(reviewer,interruptedId,q.id(),associationDigest,
                            UUID.randomUUID())).getMessage());
            assertEquals(q.id(),((RegistryJournal)reopened).confirmation(interruptedId).orElseThrow().qualification());
            assertEquals("CONFIRMED",((RegistryJournal)reopened).latest(interruptedId).orElseThrow().state());
            assertEquals(publishedHead,reopened.current().id());
        }
        // Revoke only access to the rejected comparison, keeping the corrected resources authorized.
        String restricted = configuration.lines().map(line -> line.contains("independent-reviewer: {permissions:")
                ? line.replace("'" + prefix + "asset',","") : line).collect(java.util.stream.Collectors.joining("\n"));
        Files.writeString(directory.resolve("karabakom.yaml"),restricted);
        try (var reopened = Tdb2KnowledgeStore.openOwned(installation)) {
            var security = configuredVerifier(directory.resolve("karabakom.yaml"));
            var registry = SemanticRegistry.fromStorage(security,reopened,installation.registrationAssignments());
            assertEquals(0,registry.reconcileNative(16));
            assertEquals("CONFIRMED",reopened.latest(interruptedId).orElseThrow().state());
            assertEquals(publishedHead,reopened.current().id());
        } finally { Files.writeString(directory.resolve("karabakom.yaml"),configuration); }
        UUID recoveredReceipt;
        UUID recoveredHead;
        try (var reopened = Tdb2KnowledgeStore.openOwned(installation)) {
            var security = configuredVerifier(directory.resolve("karabakom.yaml"));
            var registry = SemanticRegistry.fromStorage(security,reopened,installation.registrationAssignments());
            assertEquals(1,registry.reconcileNative(16));
            recoveredReceipt = ((RegistryJournal)reopened).latest(interruptedId).orElseThrow().id();
            recoveredHead = reopened.current().id();
            assertNotEquals(publishedHead,recoveredHead);
            assertEquals(0,registry.reconcileNative(16));
        }
        try (var service = RegistrationService.open(directory)) {
            var correlation = UUID.randomUUID();
            var provider = service.authenticate(issue(key,"native","registration:submit registration:read"),correlation);
            var registry = (SemanticRegistry)service.attach(SemanticRegistry::new);
            assertFalse(service.submit(provider,"1",composition,"native-interrupted",interruptedBytes,
                    correlation).created());
            assertEquals("PUBLISHED",registry.qualifyNative(provider,interruptedId,correlation));
        }
        try (var reopened = Tdb2KnowledgeStore.openOwned(installation)) {
            assertEquals(recoveredHead,reopened.current().id());
            assertEquals(recoveredReceipt,((RegistryJournal)reopened).latest(interruptedId).orElseThrow().id());
            assertFalse(reopened.current().active().contains(SemanticRegistry.graphFor(prefix + "second-cap")));
        }
        String generatedGrants;
        try (var reopened = Tdb2KnowledgeStore.openOwned(installation)) {
            var compiled = com.google.gson.JsonParser.parseString(((RegistryJournal)reopened)
                    .qualification(openApiRegistration).orElseThrow().evidence()).getAsJsonObject()
                    .getAsJsonObject("publication").get("triples").getAsString();
            generatedGrants = compiled.lines().filter(line -> line.startsWith("<"))
                    .map(line -> line.substring(1,line.indexOf('>'))).distinct()
                    .map(iri -> "'" + iri + "'").collect(java.util.stream.Collectors.joining(","));
        }
        String openApiPolicy = configuration.replace(
                "application-publisher: {permissions: ['registry:publish'], resources: [",
                "application-publisher: {permissions: ['registry:publish'], resources: ['urn:fixture:openapi:source',")
                .replace("'" + definition.iri() + "']", "'" + definition.iri() + "'," + generatedGrants + "]");
        Files.writeString(directory.resolve("karabakom.yaml"), openApiPolicy);
        try (var service = RegistrationService.open(directory)) {
            var provider = service.authenticate(issue(key,"api",
                    "registration:submit registration:read integration:write integration:read"),UUID.randomUUID());
            var registry = (SemanticRegistry)service.attach(SemanticRegistry::new);
            assertEquals("PENDING_CONFIRMATION",registry.qualifyTechnical(provider,openApiRegistration,UUID.randomUUID()));
        }
        try {
        try (var reopened = Tdb2KnowledgeStore.openOwned(installation)) {
            var security = configuredVerifier(directory.resolve("karabakom.yaml"));
            var registry = SemanticRegistry.fromStorage(security,reopened,installation.registrationAssignments());
            var reviewer = security.authenticate(issueHuman(key,"reviewer","independent-reviewer",
                    "registry:read registry:approve"),UUID.randomUUID());
            var q = ((RegistryJournal)reopened).qualification(openApiRegistration).orElseThrow();
            String associationDigest = com.google.gson.JsonParser.parseString(q.evidence()).getAsJsonObject()
                    .get("digest").getAsString();
            checkPending(registry,reviewer,openApiRegistration,q.id(),associationDigest);
            assertEquals("PUBLISHED",((RegistryJournal.Decision)registry.confirmNative(reviewer,
                    openApiRegistration,q.id(),associationDigest,UUID.randomUUID())).state());
            while (!reopened.backfillJournalEffects(256)) { /* cold-open derived verification */ }
            var importedProviders = new ProviderRegistry(reopened,registry,security,
                    installation.registrationAssignments(),null);
            assertEquals(List.of("api"),importedProviders.lightProviderPage(reviewer,null,16,"",
                    ProviderRegistry.Origin.OPENAPI,null,null,UUID.randomUUID(),
                    new org.karabakom.persistence.ProviderReadBudget()).providerIds());
            var compiled = com.google.gson.JsonParser.parseString(q.evidence()).getAsJsonObject()
                    .getAsJsonObject("publication").get("triples").getAsString();
            assertTrue(compiled.lines().noneMatch(line -> line.startsWith("<" + definition.iri() + ">")));
            assertTrue(compiled.contains("application~1json"), compiled);
            assertTrue(compiled.contains("http://purl.org/dc/terms/source"), compiled);
            String generatedOffering = compiled.lines().filter(line -> line.contains("capability/realizesCapability"))
                    .map(line -> line.substring(1,line.indexOf('>'))).findFirst().orElseThrow();
            assertTrue(registry.nativePublicationEligible(generatedOffering,reopened.current().id()),generatedOffering);
            UUID openApiHead = reopened.current().id();
            var firstReceipt = ((RegistryJournal)reopened).latest(openApiRegistration).orElseThrow().id();
            assertEquals(firstReceipt,((RegistryJournal.Decision)registry.confirmNative(reviewer,
                    openApiRegistration,q.id(),associationDigest,UUID.randomUUID())).id());
            assertEquals(openApiHead,reopened.current().id());
            assertEquals("api",installation.registrationAssignments().get("urn:fixture:openapi:source"));
            var search = security.authenticate(issue(key,"search","discovery:read describe:read"),UUID.randomUUID());
            assertTrue(security.discoveryGrant(search,true,UUID.randomUUID()).resources().contains(generatedOffering));
            try (var visible = reopened.describe(security.discoveryGrant(search,true,UUID.randomUUID()).resources(),8192,
                    System.nanoTime() + java.time.Duration.ofSeconds(30).toNanos())) {
                assertTrue(visible.model().contains(visible.model().getResource(generatedOffering),
                        visible.model().getProperty(ROOT + "capability/realizesCapability"),
                        visible.model().getResource(definition.iri())),visible.model().size() + " triples");
            }
            try (var runtime = new org.karabakom.runtime.RuntimeRegistry(reopened,security,
                    installation.registrationAssignments(),
                    new org.karabakom.setup.RuntimePolicy(true,90,30,16,16,8,8,64,4096,10,60))) {
                var discovery = new org.karabakom.discovery.DiscoveryService(reopened,security,runtime,
                        installation.registrationAssignments(),installation.discoveryPolicy().orElseThrow(),registry);
                var result = discovery.search(search,new org.karabakom.discovery.DiscoveryService.Request(
                        composition,definition.iri(),16,List.of(),List.of(),Set.of(),true,null),UUID.randomUUID());
                assertTrue(result.conditional().stream().anyMatch(candidate -> candidate.offering()
                        .startsWith("urn:fixture:openapi:source:published:")), result.toString());
                var input = new org.karabakom.discovery.ContractCompatibility.Field(
                        generatedOffering.replace(":offering", ":slot:0:meaning"),null,null,null,null,null);
                var output = new org.karabakom.discovery.ContractCompatibility.Field(
                        generatedOffering.replace(":offering", ":slot:1:meaning"),null,null,null,null,null);
                var options = discovery.choices(search,UUID.randomUUID());
                assertFalse(options.outputs().isEmpty());
                assertFalse(options.inputs().isEmpty());
                var semantic = discovery.search(search,new org.karabakom.discovery.DiscoveryService.Request(
                        composition,definition.iri(),16,List.of(input),List.of(output),Set.of(),true,null),
                        UUID.randomUUID());
                assertTrue(semantic.compatible().stream().anyMatch(candidate ->
                        candidate.offering().equals(generatedOffering)),semantic.toString());
                assertEquals(generatedOffering,discovery.describe(search,
                        org.karabakom.discovery.DiscoveryService.Kind.OFFERING,generatedOffering,
                        UUID.randomUUID()).iri());
            }
        }
        String alternateOpenApi = openApi.replace("\"/work\":", "\"/work2\":");
        UUID interruptedOpenApiId;
        try (var service = RegistrationService.open(directory)) {
            var provider = service.authenticate(issue(key,"api",
                    "registration:submit registration:read integration:write integration:read"),UUID.randomUUID());
            concurrentReplay(openApiRegistration, () -> service.submitOpenApi(provider,source,openApiAttempt,"1",
                    "openapi-startup",openApi.getBytes(StandardCharsets.UTF_8),UUID.randomUUID()).receipt().registrationId());
            var another = service.submitOpenApi(provider,source,UUID.randomUUID(),"1","openapi-repeat",
                    openApi.getBytes(StandardCharsets.UTF_8),UUID.randomUUID()).receipt().registrationId();
            var resumed = (SemanticRegistry)service.attach(SemanticRegistry::new);
            assertEquals("PUBLISHED",resumed.qualifyTechnical(provider,another,UUID.randomUUID()));
            var repeated = service.offerings(provider, another, null, 0, UUID.randomUUID());
            assertEquals(1, repeated.total());
            assertEquals(service.offerings(provider, openApiRegistration, null, 0, UUID.randomUUID())
                    .items().getFirst().revisionId(), repeated.items().getFirst().revisionId());
            interruptedOpenApiId = service.submitOpenApi(provider,source,UUID.randomUUID(),"1",
                    "openapi-interrupted",alternateOpenApi.getBytes(StandardCharsets.UTF_8),UUID.randomUUID())
                    .receipt().registrationId();
            var registry = (SemanticRegistry)service.attach(SemanticRegistry::new);
            assertEquals("PENDING_CONFIRMATION",registry.qualifyTechnical(provider,interruptedOpenApiId,
                    UUID.randomUUID()));
        }
        try (var reopened = Tdb2KnowledgeStore.openOwned(installation)) {
            var security = configuredVerifier(directory.resolve("karabakom.yaml"));
            var reviewer = security.authenticate(issueHuman(key,"reviewer","independent-reviewer",
                    "registry:read registry:approve"),UUID.randomUUID());
            assertThrows(IllegalArgumentException.class, () -> reopened.declare(interruptedOpenApiId,
                    new RegistryJournal.Intent("COEXIST",null,null,null,"fixture provider"),() -> {}));
            coexist(reopened,interruptedOpenApiId,openApiRegistration);
            var q = ((RegistryJournal)reopened).qualification(interruptedOpenApiId).orElseThrow();
            var fault = (RegistryJournal)java.lang.reflect.Proxy.newProxyInstance(
                    RegistryJournal.class.getClassLoader(),new Class<?>[]{RegistryJournal.class},
                    (proxy,method,args) -> {
                        if (method.getName().equals("publishConfirmedNative"))
                            throw new IllegalStateException("INJECTED_INTERRUPTION");
                        try { return method.invoke(reopened,args); }
                        catch (java.lang.reflect.InvocationTargetException wrapped) { throw wrapped.getCause(); }
                    });
            var registry = new SemanticRegistry(security,reopened,reopened,fault,reopened,reopened,
                    installation.registrationAssignments());
            String associationDigest = com.google.gson.JsonParser.parseString(q.evidence()).getAsJsonObject()
                    .get("digest").getAsString();
            assertEquals("INJECTED_INTERRUPTION",assertThrows(IllegalStateException.class,
                    () -> registry.confirmNative(reviewer,interruptedOpenApiId,q.id(),associationDigest,
                            UUID.randomUUID())).getMessage());
            assertTrue(((RegistryJournal)reopened).confirmation(interruptedOpenApiId).isPresent());
        }
        try (var reopened = Tdb2KnowledgeStore.openOwned(installation)) {
            var security = configuredVerifier(directory.resolve("karabakom.yaml"));
            var registry = SemanticRegistry.fromStorage(security,reopened,installation.registrationAssignments());
            assertEquals(1,registry.reconcileNative(16));
            assertEquals("PUBLISHED",((RegistryJournal)reopened).latest(interruptedOpenApiId)
                    .orElseThrow().state());
            assertEquals(0,registry.reconcileNative(16));
        }
        Files.writeString(directory.resolve("karabakom.yaml"),openApiPolicy.replace(
                "reviewer: {permissions: ['registry:read','registry:approve'",
                "reviewer: {permissions: ['registry:read'"));
        try (var reopened = Tdb2KnowledgeStore.openOwned(installation)) {
            var security = configuredVerifier(directory.resolve("karabakom.yaml"));
            var registry = SemanticRegistry.fromStorage(security,reopened,installation.registrationAssignments());
            var compiled = com.google.gson.JsonParser.parseString(((RegistryJournal)reopened)
                    .qualification(openApiRegistration).orElseThrow().evidence()).getAsJsonObject()
                    .getAsJsonObject("publication").get("triples").getAsString();
            String offering = compiled.lines().filter(line -> line.contains("capability/realizesCapability"))
                    .map(line -> line.substring(1,line.indexOf('>'))).findFirst().orElseThrow();
            assertFalse(registry.nativePublicationEligible(offering,reopened.current().id()));
        }
        } finally { Files.writeString(directory.resolve("karabakom.yaml"),configuration); }
        UUID racedId;
        try (var service = RegistrationService.open(directory)) {
            var correlation = UUID.randomUUID();
            var provider = service.authenticate(issue(key,"native","registration:submit registration:read"),correlation);
            var registry = (SemanticRegistry)service.attach(SemanticRegistry::new);
            byte[] thirdBytes = new String(bytes,StandardCharsets.UTF_8)
                    .replace(prefix,prefix + "third-").getBytes(StandardCharsets.UTF_8);
            racedId = service.submit(provider,"1",composition,"native-relevant-race",thirdBytes,
                    correlation).receipt().registrationId();
            assertEquals("PENDING_CONFIRMATION",registry.qualifyNative(provider,racedId,correlation));
        }
        byte[] rejectedBytes;
        try (var reopened = Tdb2KnowledgeStore.openOwned(installation)) {
            var security = configuredVerifier(directory.resolve("karabakom.yaml"));
            var steward = security.authenticate(issue(key,"steward","registry:read registry:declaration"),
                    UUID.randomUUID());
            var reviewer = security.authenticate(issueHuman(key,"reviewer","independent-reviewer",
                    "registry:read registry:approve"),UUID.randomUUID());
            coexist(reopened,racedId,pendingId);
            var q = ((RegistryJournal)reopened).qualification(racedId).orElseThrow();
            String associationDigest = com.google.gson.JsonParser.parseString(q.evidence()).getAsJsonObject()
                    .get("digest").getAsString();
            var relevantCalls = new java.util.concurrent.atomic.AtomicInteger();
            var relevant = (RegistryJournal)java.lang.reflect.Proxy.newProxyInstance(
                    RegistryJournal.class.getClassLoader(),new Class<?>[]{RegistryJournal.class},
                    (proxy,method,args) -> {
                        if (method.getName().equals("publishConfirmedNative")
                                && relevantCalls.getAndIncrement() == 0)
                            new EnterpriseSemanticCatalog(reopened,security).retire(steward,reopened.current().id(),
                                    outputMeaning.iri(),UUID.randomUUID());
                        try { return method.invoke(reopened,args); }
                        catch (java.lang.reflect.InvocationTargetException wrapped) { throw wrapped.getCause(); }
                    });
            var registry = new SemanticRegistry(security,reopened,reopened,relevant,reopened,reopened,
                    installation.registrationAssignments());
            assertThrows(IllegalStateException.class, () -> registry.confirmNative(reviewer,racedId,q.id(),
                    associationDigest,UUID.randomUUID()));
            assertEquals(1,relevantCalls.get());
            assertEquals("CONFIRMED",((RegistryJournal)reopened).latest(racedId).orElseThrow().state());
            assertTrue(((RegistryJournal)reopened).nativeOfferingRegistration(prefix + "third-offer1").isEmpty());
            assertFalse(reopened.current().active().contains(SemanticRegistry.graphFor(prefix + "third-offer1")));
            assertTrue(((RegistryJournal)reopened).nativeOfferingRegistration(prefix + "offer1")
                    .filter(pendingId::equals).isPresent());
            assertEquals(publicationReceipt,((RegistryJournal)reopened).latest(pendingId).orElseThrow().id());
            assertEquals(recoveredReceipt,((RegistryJournal)reopened).latest(interruptedId).orElseThrow().id());
            rejectedBytes = java.util.Base64.getDecoder().decode(((RegistrationInbox)reopened)
                    .pending(governedId).orElseThrow().packet().payloadBase64());
            var rejecting = security.authenticate(issue(key,"reviewer","registry:reject"),UUID.randomUUID());
            registry.execute(rejecting,Operation.REJECT,governedId,null,UUID.randomUUID());
            assertEquals("REJECTED",((RegistryJournal)reopened).latest(governedId).orElseThrow().state());
        }
        try (var service = RegistrationService.open(directory)) {
            var correlation = UUID.randomUUID();
            var provider = service.authenticate(issue(key,"native","registration:submit registration:read"),correlation);
            assertEquals("REJECTED",service.status(provider,governedId,correlation).orElseThrow().status());
            var replay = service.submit(provider,"1",composition,"native-governed",rejectedBytes,correlation);
            assertFalse(replay.created());
            assertEquals(governedId,replay.receipt().registrationId());
            assertEquals("REJECTED",replay.receipt().status());
        }
    }

    @Test void retainedSdkNativeDeclarationProducesAuthorizedTechnicalContract() throws Exception {
        String prefix = "urn:fixture:native:";
        var names = List.of("asset", "asset1", "role", "cap", "offer", "offer1", "contract", "contract1",
                "in", "out", "iface", "iface1", "op", "endpoint", "spec", "spec1", "binding", "binding1",
                "inputSelector", "outputSelector", "emptyBinding", "emptyBinding1", "emptyOutputSelector",
                "legacyBinding", "legacyBinding1", "rowsContainer", "rowSelector");
        String resources = names.stream().map(name -> "'" + prefix + name + "'").collect(java.util.stream.Collectors.joining(","));
        String assignments = names.stream().map(name -> "'" + prefix + name + "': native")
                .collect(java.util.stream.Collectors.joining(", "));
        String configuration = YAML.replace("resources: ['urn:fixture:native:asset','urn:fixture:native:asset:v1']",
                        "resources: [" + resources + ",'urn:karabakom:catalog:standard-read']")
                .replace("'urn:fixture:native:asset': native, 'urn:fixture:native:asset:v1': native, 'urn:fixture:native:asset:v2': native, 'urn:fixture:other:asset': other, 'urn:fixture:nativeX:new': native",
                        assignments)
                .replace("        reviewer: {permissions:",
                        "        application-assessor: {permissions: ['registry:read','registry:validate'], resources: ["
                                + resources + ",'urn:karabakom:catalog:standard-read']}\n"
                                + "        reviewer: {permissions:");
        configuration = configuration.replace("        reviewer-one: {permissions:",
                "        resource-only: {permissions: ['registry:read'], resources: [" + resources + "]}\n"
                        + "        catalog-only: {permissions: ['registry:read'], resources: ['urn:karabakom:catalog:standard-read']}\n"
                        + "        reviewer-one: {permissions:");
        var key = new RSAKeyGenerator(2048).keyID("native").algorithm(JWSAlgorithm.RS256).keyUse(KeyUse.SIGNATURE).generate();
        Files.writeString(directory.resolve("keys.json"), new JWKSet(key.toPublicJWK()).toString());
        Files.writeString(directory.resolve("karabakom.yaml"), configuration);
        var installation = new Installation(directory);
        installation.apply();
        String composition;
        UUID semanticHead;
        try (var store = Tdb2KnowledgeStore.create(installation)) {
            composition = store.current().metadata().composition();
            semanticHead = store.current().id();
        }
        var g = SemanticDescriptionBuilder.Graph.ASSERTIONS;
        var b = new SemanticDescriptionBuilder()
                .type(g,prefix+"asset","asset/Application")
                .type(g,prefix+"asset1","core/ResourceVersion").link(g,prefix+"asset1","core/isVersionOf",prefix+"asset")
                .literal(g,prefix+"asset1","core/versionIdentifier","1","string")
                .type(g,prefix+"role","asset/ProviderRole").link(g,prefix+"asset1","asset/hasProviderRole",prefix+"role")
                .type(g,prefix+"cap","capability/Capability")
                .type(g,prefix+"offer","capability/CapabilityOffering")
                .type(g,prefix+"offer1","core/ResourceVersion").link(g,prefix+"offer1","core/isVersionOf",prefix+"offer")
                .literal(g,prefix+"offer1","core/versionIdentifier","1","string")
                .link(g,prefix+"offer1","capability/providerDeclaration",prefix+"role")
                .link(g,prefix+"offer1","capability/realizesCapability",prefix+"cap")
                .link(g,prefix+"offer1","capability/commitsToContractRevision",prefix+"contract1")
                .type(g,prefix+"contract","capability/CapabilityContract")
                .type(g,prefix+"contract1","core/ResourceVersion").link(g,prefix+"contract1","core/isVersionOf",prefix+"contract")
                .literal(g,prefix+"contract1","core/versionIdentifier","1","string")
                .link(g,prefix+"contract1","capability/hasParameter",prefix+"in")
                .link(g,prefix+"contract1","capability/hasParameter",prefix+"out")
                .type(g,prefix+"in","capability/ContractParameter").label(g,prefix+"in","input","")
                .link(g,prefix+"in","capability/direction",ROOT+"capability/INPUT")
                .literal(g,prefix+"in","capability/minimumCardinality","0","integer")
                .type(g,prefix+"out","capability/ContractParameter").label(g,prefix+"out","output","")
                .link(g,prefix+"out","capability/direction",ROOT+"capability/OUTPUT")
                .literal(g,prefix+"out","capability/minimumCardinality","1","integer")
                .literal(g,prefix+"out","capability/valueDatatype","http://www.w3.org/2001/XMLSchema#string","anyURI")
                .type(g,prefix+"iface","interface/TechnicalInterface")
                .type(g,prefix+"iface1","core/ResourceVersion").link(g,prefix+"iface1","core/isVersionOf",prefix+"iface")
                .literal(g,prefix+"iface1","core/versionIdentifier","1","string")
                .type(g,prefix+"op","interface/InterfaceOperation")
                .link(g,prefix+"iface1","interface/hasOperation",prefix+"op")
                .literal(g,prefix+"op","interface/operationIdentifier","lookup","string")
                .link(g,prefix+"op","interface/protocol",ROOT+"interface/REST")
                .literal(g,prefix+"op","interface/protocolVersion","1","string")
                .link(g,prefix+"op","interface/usesEndpoint",prefix+"endpoint")
                .link(g,prefix+"op","interface/specifiedBy",prefix+"spec1")
                .type(g,prefix+"endpoint","interface/Endpoint")
                .literal(g,prefix+"endpoint","interface/accessLocation","https://provider.example","anyURI")
                .literal(g,prefix+"endpoint","interface/transport","HTTPS","string")
                .type(g,prefix+"spec","interface/InterfaceSpecification")
                .type(g,prefix+"spec1","core/ResourceVersion").link(g,prefix+"spec1","core/isVersionOf",prefix+"spec")
                .literal(g,prefix+"spec1","core/versionIdentifier","1","string")
                .literal(g,prefix+"spec1","interface/artifactLocation","https://provider.example/schema","anyURI")
                .literal(g,prefix+"spec1","interface/artifactKind","Native","string")
                .literal(g,prefix+"spec1","interface/dialectVersion","json-schema-2020-12","string")
                .type(g,prefix+"binding","interface/ProtocolBinding")
                .type(g,prefix+"binding1","core/ResourceVersion").link(g,prefix+"binding1","core/isVersionOf",prefix+"binding")
                .literal(g,prefix+"binding1","core/versionIdentifier","1","string")
                .link(g,prefix+"binding1","interface/exposesOfferingRevision",prefix+"offer1")
                .link(g,prefix+"binding1","interface/implementsContractRevision",prefix+"contract1")
                .link(g,prefix+"binding1","interface/usesOperation",prefix+"op")
                .link(g,prefix+"binding1","interface/interactionMode",ROOT+"interface/REQUEST_RESPONSE")
                .technicalSchema(prefix+"binding1",true,"json-schema-2020-12",
                        "{\"type\":\"object\",\"additionalProperties\":false,\"properties\":{\"query\":{\"type\":\"string\"}}}")
                .technicalSchema(prefix+"binding1",false,"json-schema-2020-12",
                        "{\"type\":\"object\",\"additionalProperties\":false,\"properties\":{\"count\":{\"type\":\"integer\"},\"rows\":{\"type\":\"array\",\"items\":{\"type\":\"object\",\"additionalProperties\":false,\"properties\":{\"id\":{\"type\":\"string\"}},\"required\":[\"id\"]}}},\"required\":[\"count\"]}")
                .technicalCorrespondence(prefix+"binding1",prefix+"inputSelector",prefix+"in","ARGUMENT","/query","JSON Pointer")
                .technicalCorrespondence(prefix+"binding1",prefix+"outputSelector",prefix+"out","RESULT","/count","JSON Pointer")
                .technicalContainer(prefix+"binding1",prefix+"rowsContainer","RESULT","/rows","JSON Pointer")
                .technicalCorrespondenceWithinContainer(prefix+"binding1",prefix+"rowSelector",prefix+"out",
                        prefix+"rowsContainer","RESULT","/id","JSON Pointer")
                .type(g,prefix+"emptyBinding","interface/ProtocolBinding")
                .type(g,prefix+"emptyBinding1","core/ResourceVersion")
                .link(g,prefix+"emptyBinding1","core/isVersionOf",prefix+"emptyBinding")
                .literal(g,prefix+"emptyBinding1","core/versionIdentifier","1","string")
                .link(g,prefix+"emptyBinding1","interface/exposesOfferingRevision",prefix+"offer1")
                .link(g,prefix+"emptyBinding1","interface/implementsContractRevision",prefix+"contract1")
                .link(g,prefix+"emptyBinding1","interface/usesOperation",prefix+"op")
                .link(g,prefix+"emptyBinding1","interface/interactionMode",ROOT+"interface/REQUEST_RESPONSE")
                .emptyTechnicalDirection(prefix+"emptyBinding1",true)
                .technicalSchema(prefix+"emptyBinding1",false,"json-schema-2020-12",
                        "{\"type\":\"object\",\"additionalProperties\":false,\"properties\":{\"count\":{\"type\":\"integer\"}},\"required\":[\"count\"]}")
                .technicalCorrespondence(prefix+"emptyBinding1",prefix+"emptyOutputSelector",prefix+"out","RESULT","/count","JSON Pointer")
                .type(g,prefix+"legacyBinding","interface/ProtocolBinding")
                .type(g,prefix+"legacyBinding1","core/ResourceVersion")
                .link(g,prefix+"legacyBinding1","core/isVersionOf",prefix+"legacyBinding")
                .literal(g,prefix+"legacyBinding1","core/versionIdentifier","1","string")
                .link(g,prefix+"legacyBinding1","interface/exposesOfferingRevision",prefix+"offer1")
                .link(g,prefix+"legacyBinding1","interface/implementsContractRevision",prefix+"contract1")
                .link(g,prefix+"legacyBinding1","interface/usesOperation",prefix+"op")
                .link(g,prefix+"legacyBinding1","interface/interactionMode",ROOT+"interface/REQUEST_RESPONSE");
        byte[] bytes = b.prepare(composition,"native-technical").payload();
        UUID qualifiedId;
        try (var service = RegistrationService.open(directory)) {
            var correlation = UUID.randomUUID();
            var provider = service.authenticate(issue(key,"native","registration:submit registration:read"),correlation);
            var reviewer = service.authenticate(issue(key,"reviewer","registry:validate"),correlation);
            var registry = (SemanticRegistry)service.attach(SemanticRegistry::new);
            var receipt = service.submit(provider,"1",composition,"native-technical",bytes,correlation).receipt();
            qualifiedId = receipt.registrationId();
            registry.qualifyNative(provider,receipt.registrationId(),correlation);
            assertEquals("PRIVATE_QUALIFICATION", service.status(provider,receipt.registrationId(),correlation)
                    .orElseThrow().status());
            var publisher = service.authenticate(issue(key,"reviewer","registry:publish"),correlation);
            assertEquals("ASSOCIATION_CONFIRMATION_REQUIRED", assertThrows(IllegalStateException.class,
                    () -> registry.execute(publisher, Operation.PUBLISH, receipt.registrationId(),
                            "irrelevant", correlation)).getMessage());
            var replay = service.submit(provider,"1",composition,"native-technical",bytes,correlation);
            assertFalse(replay.created());
            assertEquals(qualifiedId,replay.receipt().registrationId());
            registry.qualifyNative(provider,qualifiedId,correlation);
            var contract = registry.nativeTechnical(provider,receipt.registrationId(),prefix+"binding1",correlation);
            assertEquals(NormalizedTechnicalContract.Completeness.COMPLETE, contract.completeness());
            assertEquals(receipt.digest(), contract.documentDigest());
            assertEquals(prefix+"binding1", contract.revision());
            assertEquals(prefix+"binding", contract.operations().getFirst().attributes().get("stableBinding"));
            assertNotEquals(receipt.registrationId(), contract.source().id());
            assertEquals(prefix+"binding1", contract.operations().getFirst().identity());
            var observations = org.karabakom.integration.MatchingSelectorAdapter.inputs(contract);
            int positionTargets = contract.operations().stream().mapToInt(op ->
                    op.input().positions().size() + op.output().positions().size() + 1).sum();
            assertTrue(observations.size() >= positionTargets);
            assertEquals(prefix+"binding1", observations.getFirst().path().getLast());
            assertEquals("lookup", observations.getFirst().technical().name());
            assertTrue(observations.stream().anyMatch(input -> input.path().getLast().equals("query")
                    && input.category() == org.karabakom.engine.matching.MatchingInput.Category.PARAMETER));
            assertTrue(observations.stream().anyMatch(input -> input.path().getLast().equals("count")
                    && input.category() == org.karabakom.engine.matching.MatchingInput.Category.OUTPUT));
            assertTrue(observations.stream().anyMatch(input -> input.path().getLast().equals("id")
                    && input.path().contains("items")));
            assertEquals(prefix+"op", contract.operations().getFirst().attributes().get("operation"));
            assertEquals(prefix+"offer1", contract.operations().getFirst().attributes().get("offeringRevision"));
            assertEquals(prefix+"contract1", contract.operations().getFirst().attributes().get("contractRevision"));
            assertEquals(ROOT+"interface/REST", contract.operations().getFirst().attributes().get("protocol"));
            assertTrue(contract.operations().getFirst().invocationBinding().contains("https://provider.example"));
            assertEquals("integer", contract.operations().getFirst().output().positions().getFirst().dataType());
            assertEquals("/count", contract.operations().getFirst().output().positions().getFirst().sourceSelector());
            assertTrue(contract.operations().getFirst().attributes().get("containers").contains("/rows"));
            assertTrue(contract.operations().getFirst().output().positions().stream()
                    .anyMatch(p -> p.dataType().equals("array") && p.constraints().containsKey("items")));
            var empty = registry.nativeTechnical(provider,receipt.registrationId(),prefix+"emptyBinding1",correlation);
            assertNotEquals(contract.revision(), empty.revision());
            assertEquals(contract.operations().getFirst().attributes().get("operation"),
                    empty.operations().getFirst().attributes().get("operation"));
            assertEquals(NormalizedTechnicalContract.Completeness.COMPLETE, empty.completeness());
            assertEquals(NormalizedTechnicalContract.Completeness.EMPTY, empty.operations().getFirst().input().completeness());
            var legacy = registry.nativeTechnical(provider,receipt.registrationId(),prefix+"legacyBinding1",correlation);
            assertEquals(NormalizedTechnicalContract.Completeness.MISSING, legacy.completeness());
            assertThrows(IllegalArgumentException.class,
                    () -> registry.nativeTechnical(provider,receipt.registrationId(),prefix+"absentRevision",correlation));
            String contradictory = new String(bytes,StandardCharsets.UTF_8)
                    + "<" + prefix + "binding1> <" + ROOT + "interface/emptyTechnicalInput> "
                    + "\"true\"^^<http://www.w3.org/2001/XMLSchema#boolean> <urn:registration:assertions> .\n";
            assertThrows(IllegalArgumentException.class, () -> service.submit(provider,"1",composition,
                    "contradictory-technical",contradictory.getBytes(StandardCharsets.UTF_8),correlation));
            String wrongSelector = new String(bytes,StandardCharsets.UTF_8)
                    .replace("interface/selector> \"/count\"", "interface/selector> \"/absent\"");
            assertNotEquals(new String(bytes,StandardCharsets.UTF_8),wrongSelector);
            var wrongReceipt = service.submit(provider,"1",composition,"wrong-selector",
                    wrongSelector.getBytes(StandardCharsets.UTF_8),correlation).receipt();
            registry.execute(reviewer,Operation.VALIDATE,wrongReceipt.registrationId(),null,correlation);
            assertThrows(IllegalArgumentException.class, () -> registry.nativeTechnical(provider,
                    wrongReceipt.registrationId(),prefix+"binding1",correlation));
            var other = service.authenticate(issue(key,"other","registration:read"),correlation);
            assertTrue(service.status(other,receipt.registrationId(),correlation).isEmpty());
            assertThrows(RuntimeException.class, () -> registry.nativeTechnical(other,receipt.registrationId(),prefix+"binding1",correlation));
        }
        try (var reopened = Tdb2KnowledgeStore.openOwned(installation)) {
            var correlation = UUID.randomUUID();
            var enabled = new java.util.concurrent.atomic.AtomicBoolean(true);
            var security = configuredVerifier(directory.resolve("karabakom.yaml"),enabled::get);
            var triage = SemanticRegistry.fromStorage(security,reopened,installation.registrationAssignments());
            var provider = security.authenticate(issue(key,"native","registration:submit registration:read"),correlation);
            var reader = security.authenticate(issueHuman(key,"reviewer","independent-reviewer",
                    "registry:read"),correlation);
            var page = (Map<?,?>)triage.approvals(reader,Map.of("queue","triage","origin","NATIVE",
                    "pageSize","1","query","native"),correlation,new org.karabakom.persistence.ProviderReadBudget());
            var item = (Map<?,?>)((List<?>)page.get("items")).getFirst();
            assertEquals(qualifiedId,item.get("registration"));
            var pins = new HashMap<>(Map.of("queue","triage","registration",qualifiedId.toString(),
                    "qualificationRevision",item.get("qualificationRevision").toString(),"head",page.get("head").toString()));
            var issues = (Map<?,?>)triage.approvals(reader,pins,correlation,new org.karabakom.persistence.ProviderReadBudget());
            assertFalse(((List<?>)issues.get("items")).isEmpty());
            pins.put("section","validation");
            var validation = (Map<?,?>)triage.approvals(reader,pins,correlation,new org.karabakom.persistence.ProviderReadBudget());
            assertEquals("FAILED",((Map<?,?>)validation.get("checks")).get("qualification"));
            pins.put("qualificationRevision",UUID.randomUUID().toString());
            assertThrows(IllegalStateException.class,()->triage.approvals(reader,pins,correlation,new org.karabakom.persistence.ProviderReadBudget()));
            assertThrows(SecurityException.class,()->triage.approvals(provider,pins,correlation,new org.karabakom.persistence.ProviderReadBudget()));
            var next = (Map<?,?>)triage.approvals(reader,Map.of("queue","triage","after",qualifiedId.toString()),
                    correlation,new org.karabakom.persistence.ProviderReadBudget());
            assertTrue(((List<?>)next.get("items")).isEmpty());
            for (String subject : List.of("resource-only","catalog-only")) {
                var limited = security.authenticate(issueHuman(key,"reviewer",subject,"registry:read"),correlation);
                var invisible = (Map<?,?>)triage.approvals(limited,Map.of("queue","triage","query","native"),
                        correlation,new org.karabakom.persistence.ProviderReadBudget());
                assertEquals(List.of(),invisible.get("items"));
                assertEquals(false,invisible.get("more"));
                assertThrows(SecurityException.class, () -> triage.approvals(limited,pins,correlation,
                        new org.karabakom.persistence.ProviderReadBudget()));
            }
            var legacy = (Map<?,?>)triage.execute(reader,Operation.READ,qualifiedId,null,correlation);
            var projected = (com.google.gson.JsonObject)((Map<?,?>)legacy.get("qualification")).get("evidence");
            assertFalse(projected.has("issues"));
            enabled.set(false);
            assertThrows(SecurityException.class, () -> triage.approvals(reader,Map.of("queue","triage"),
                    correlation,new org.karabakom.persistence.ProviderReadBudget()));
            var persisted = ((RegistryJournal)reopened).qualification(qualifiedId).orElseThrow();
            assertEquals("EXCEPTION_TRIAGE", persisted.state());
            assertTrue(Set.of("INCOMPLETE_TECHNICAL_CONTRACT", "UNRESOLVED_SEMANTIC_TARGET")
                    .contains(com.google.gson.JsonParser.parseString(persisted.evidence()).getAsJsonObject()
                            .get("diagnostic").getAsString()));
            assertFalse(com.google.gson.JsonParser.parseString(persisted.evidence()).getAsJsonObject()
                    .get("target").getAsString().isBlank());
            assertEquals(org.karabakom.registration.RegistrationService.publicationPolicyIdentity(
                    configuredVerifier(directory.resolve("karabakom.yaml")), installation.registrationAssignments(),
                    ((RegistrationInbox)reopened).envelope(qualifiedId).orElseThrow().client()),
                    persisted.policy());
        }
        int port;
        try (var socket = new java.net.ServerSocket(0, 1, java.net.InetAddress.getLoopbackAddress())) {
            port = socket.getLocalPort();
        }
        var child = new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                "-cp", System.getProperty("java.class.path"), RegistrationHttp.class.getName(),
                directory.toString(), Integer.toString(port), "local-reference")
                .redirectErrorStream(true).redirectOutput(directory.resolve("native-qualification-child.log").toFile())
                .start();
        UUID httpQualifiedId;
        try {
            var client = HttpClient.newHttpClient();
            var uri = URI.create("http://127.0.0.1:" + port + "/api/v1/registrations");
            awaitListener(child, client, uri);
            var request = HttpRequest.newBuilder(uri)
                    .header("Authorization", "Bearer " + issue(key,"native","registration:submit registration:read"))
                    .header("Content-Type", "application/n-quads")
                    .header("Registration-Version", "1")
                    .header("Ontology-Composition", composition)
                    .header("Idempotency-Key", "native-technical")
                    .POST(HttpRequest.BodyPublishers.ofByteArray(bytes)).build();
            var replay = client.send(request, HttpResponse.BodyHandlers.ofString());
            assertEquals(200, replay.statusCode(), replay.body());
            assertEquals("PRIVATE_QUALIFICATION", com.google.gson.JsonParser.parseString(replay.body())
                    .getAsJsonObject().get("status").getAsString());
            var newRequest = HttpRequest.newBuilder(uri)
                    .header("Authorization", "Bearer " + issue(key,"native","registration:submit registration:read"))
                    .header("Content-Type", "application/n-quads")
                    .header("Registration-Version", "1")
                    .header("Ontology-Composition", composition)
                    .header("Idempotency-Key", "native-http-new")
                    .POST(HttpRequest.BodyPublishers.ofByteArray(bytes)).build();
            var admitted = client.send(newRequest, HttpResponse.BodyHandlers.ofString());
            assertEquals(202, admitted.statusCode(), admitted.body());
            var admittedJson = com.google.gson.JsonParser.parseString(admitted.body()).getAsJsonObject();
            assertEquals("PRIVATE_QUALIFICATION", admittedJson.get("status").getAsString());
            httpQualifiedId = UUID.fromString(admittedJson.get("registrationId").getAsString());
            var repeated = client.send(newRequest, HttpResponse.BodyHandlers.ofString());
            assertEquals(200, repeated.statusCode(), repeated.body());
            assertEquals(httpQualifiedId.toString(), com.google.gson.JsonParser.parseString(repeated.body())
                    .getAsJsonObject().get("registrationId").getAsString());
        } finally {
            child.destroy();
            if (!child.waitFor(15, java.util.concurrent.TimeUnit.SECONDS)) child.destroyForcibly();
        }
        try (var reopened = Tdb2KnowledgeStore.openOwned(installation)) {
            var persisted = ((RegistryJournal)reopened).qualification(httpQualifiedId).orElseThrow();
            assertEquals("EXCEPTION_TRIAGE", persisted.state());
            assertEquals(composition, reopened.current().metadata().composition());
            assertEquals(semanticHead, reopened.current().id());
        }
    }
    String issue(RSAKey key, String client, String scope) throws Exception {
        return issue(key, client, scope, "https://issuer.example","test",Instant.now());
    }

    private String issue(RSAKey key, String client, String scope, String issuer, String audience, Instant now) throws Exception {
        var jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).type(new JOSEObjectType("at+jwt"))
                .keyID(key.getKeyID()).build(), new JWTClaimsSet.Builder().issuer(issuer)
                .audience(audience).subject(client).claim("client_id",client).claim("gty","client_credentials")
                .claim("scope",scope).issueTime(Date.from(now)).expirationTime(Date.from(now.plusSeconds(600))).build());
        jwt.sign(new RSASSASigner(key));
        return jwt.serialize();
    }

    String issueHuman(RSAKey key, String client, String subject, String scope) throws Exception {
        if ("reviewer".equals(client)) client = "studio-web";
        var now = Instant.now();
        var jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).type(new JOSEObjectType("at+jwt"))
                .keyID(key.getKeyID()).build(), new JWTClaimsSet.Builder().issuer("https://issuer.example")
                .audience("test").subject(subject).claim("client_id",client).claim("azp",client)
                .claim("gty","authorization_code").claim("scope","openid " + scope).issueTime(Date.from(now))
                .expirationTime(Date.from(now.plusSeconds(600))).build());
        jwt.sign(new RSASSASigner(key));
        return jwt.serialize();
    }

    @Test void interactiveConfirmationInvokesGovernedPublisher() throws Exception {
        var key = testKey;
        Files.writeString(directory.resolve("keys.json"),new JWKSet(key.toPublicJWK()).toString());
        String configuration = YAML.replace("'registry:validate','registry:publish','registry:reject'",
                "'registry:validate','registry:reject'").replace("      human-operators:",
                "        application-publisher: {permissions: ['registry:publish'], resources: ['urn:fixture:native:asset','urn:fixture:native:asset:v1']}\n"
                         + "      human-operators:");
        Files.writeString(directory.resolve("karabakom.yaml"),configuration);
        var installation = new Installation(directory);
        installation.apply();
        String composition;
        try (var store = Tdb2KnowledgeStore.create(installation)) {
            composition = store.current().metadata().composition();
        }
        try (var service = RegistrationService.open(directory)) {
            var correlation = UUID.randomUUID();
            var provider = service.authenticate(issue(key,"native","registration:submit registration:read"),correlation);
            var reviewer = service.authenticate(issueHuman(key,"reviewer","reviewer-one",
                    "registry:read registry:validate registry:approve"),correlation);
            var registry = service.attach(SemanticRegistry::new);
            var id = service.submit(provider,"1",composition,"human-confirmed",BODY.getBytes(StandardCharsets.UTF_8),
                    correlation).receipt().registrationId();
            var validation = (RegistryJournal.Decision)registry.execute(reviewer,Operation.VALIDATE,id,null,correlation);
            var self = service.authenticate(issueHuman(key,"native","provider-owner",
                    "registry:approve registry:publish"),correlation);
            assertThrows(SecurityException.class, () -> registry.execute(self,Operation.APPROVE,id,
                    validation.plan(),correlation));
            assertThrows(IllegalStateException.class, () -> registry.execute(reviewer,Operation.APPROVE,id,
                    "stale-plan",correlation));
            var published = (RegistryJournal.Decision)registry.execute(reviewer,Operation.APPROVE,id,
                    validation.plan(),correlation);
            assertEquals("PUBLISHED",published.state());
            @SuppressWarnings("unchecked")
            var inspection = (Map<String,Object>)registry.execute(reviewer,Operation.READ,id,null,correlation);
            var approval = (RegistryJournal.Decision)((List<?>)inspection.get("approval")).getFirst();
            assertTrue(approval.evidence().endsWith(" HUMAN_AUTHORIZATION_CODE"));
            assertEquals(published,registry.execute(reviewer,Operation.APPROVE,id,
                    validation.plan(),correlation));
            assertEquals("PUBLISHED",service.status(provider,id,correlation).orElseThrow().status());
        }
    }

    @Test void catalogFailsClosedWithoutTrustedAssessment() throws Exception {
        var key = testKey;
        Files.writeString(directory.resolve("keys.json"),new JWKSet(key.toPublicJWK()).toString());
        String namespace = "https://example.org/guard/";
        Files.writeString(directory.resolve("karabakom.yaml"), YAML.replace("      operators:\n",
                "      operators:\n        steward: {permissions: ['registry:read','registry:declaration'], resources: ['"
                        + EnterpriseSemanticCatalog.namespaceGrant(namespace)
                        + "','urn:karabakom:catalog:standard-read']}\n"));
        var installation = new Installation(directory);
        installation.apply();
        var security = configuredVerifier(directory.resolve("karabakom.yaml"));
        var correlation = UUID.randomUUID();
        var steward = security.authenticate(issue(key,"steward","registry:read registry:declaration"),correlation);
        try (var store = Tdb2KnowledgeStore.create(installation)) {
            var catalog = new EnterpriseSemanticCatalog(store,security,null);
            var base = store.current().id();
            var definition = new EnterpriseSemanticCatalog.Definition(namespace,"NovelBoundaryTerm",
                    EnterpriseSemanticCatalog.Kind.OWL_CLASS,"Novel boundary term",
                    "A steward-defined boundary term.",null,null);
            var failure = assertThrows(IllegalStateException.class, () -> catalog.author(steward,base,
                    definition,correlation,"I reviewed this novel meaning as the authorized steward."));
            assertEquals("GOVERNED_DECISION_REQUIRED",failure.getMessage());
            failure = assertThrows(IllegalStateException.class, () -> catalog.resolve(steward,base,
                    definition,new EnterpriseSemanticCatalog.Adjudication(
                            EnterpriseSemanticCatalog.MeaningDecision.ESTABLISHED_NEW_MEANING,
                            null,null,Set.of(),"The steward reviewed this exact boundary meaning.",
                            new EnterpriseSemanticCatalog.NoveltyEvidence(base,definition,
                                    "Define an internal boundary meaning.",
                                    "Establish a governed boundary outcome.",
                                    "Enterprise guard namespace context.",
                                    "This boundary has a distinct described purpose.",
                                    Set.of(),Set.of(),Set.of())),null,correlation));
            assertEquals("SEMANTIC_ASSESSMENT_UNAVAILABLE",failure.getMessage());
            assertEquals(base,store.current().id());
        }
    }


    @Test void validationDistinguishesMissingEvidenceAndMixedBindings() {
        var old = QualificationChecks.exception("UNRESOLVED_SEMANTIC_TARGET",List.of("UNRESOLVED_SEMANTIC_TARGET"),false);
        assertFalse(old.containsKey("coverage"));
        var mixed = QualificationChecks.exception("UNRESOLVED_SEMANTIC_TARGET",
                List.of("UNMATCHED","MISSING_OUTPUT_SCHEMA"),true);
        assertEquals("FAILED",mixed.get("contract"));
        assertEquals("FAILED",mixed.get("matching"));
        assertEquals("PASSED",mixed.get("coverage"));
        assertEquals("NOT_EXECUTED",mixed.get("shacl"));
        assertFalse(mixed.containsKey("schema"));
        assertFalse(QualificationChecks.exception("PUBLICATION_VALIDATION_FAILED",
                List.of("PUBLICATION_VALIDATION_FAILED"),false).containsKey("shacl"));
    }

    @Test void reviewIntervalIncludesOnlyItsLowerBoundary() {
        var start = Instant.parse("2026-01-01T00:00:00Z");
        var end = start.plusSeconds(5);
        assertFalse(MappingReviews.within(start.toString(),end.toString(),start.minusNanos(1)));
        assertTrue(MappingReviews.within(start.toString(),end.toString(),start));
        assertTrue(MappingReviews.within(start.toString(),end.toString(),end.minusNanos(1)));
        assertFalse(MappingReviews.within(start.toString(),end.toString(),end));
    }

    @Test void governedPublicationAndRecovery() throws Exception {
        run(false,false);
    }

    @Test void explicitlyEnabledAutomaticApplication() throws Exception {
        run(true,true);
    }

    @Test void explicitlyDisabledRuleRequiresManualApproval() throws Exception {
        run(false,true);
    }

    @Test void independentHumanApprovalCanPrecedeApplicationPublication() throws Exception {
        var key = testKey;
        Files.writeString(directory.resolve("keys.json"),new JWKSet(key.toPublicJWK()).toString());
        String configuration = YAML.replace("      human-operators:",
                "        application-publisher: {permissions: ['registry:publish'], resources: ['urn:fixture:native:asset','urn:fixture:native:asset:v1']}\n"
                         + "      human-operators:");
        Files.writeString(directory.resolve("karabakom.yaml"),configuration);
        var installation = new Installation(directory);
        installation.apply();
        String composition;
        try (var store = Tdb2KnowledgeStore.create(installation)) {
            composition = store.current().metadata().composition();
        }
        try (var service = RegistrationService.open(directory)) {
            var correlation = UUID.randomUUID();
            var provider = service.authenticate(issue(key,"native","registration:submit"),correlation);
            var reviewer = service.authenticate(issue(key,"reviewer","registry:validate registry:approve"),correlation);
            var application = service.authenticate(issue(key,"application-publisher","registry:publish"),correlation);
            var registry = service.attach(SemanticRegistry::new);
            var id = service.submit(provider,"1",composition,"automatic-candidate",BODY.getBytes(StandardCharsets.UTF_8),
                    correlation).receipt().registrationId();
            var validation = (RegistryJournal.Decision)registry.execute(reviewer,Operation.VALIDATE,id,null,correlation);
            assertThrows(SecurityException.class, () -> registry.execute(application,Operation.APPROVE,id,
                    validation.plan(),correlation));
            assertThrows(IllegalStateException.class, () -> registry.execute(application,Operation.PUBLISH,id,
                    validation.plan(),correlation));
            registry.execute(reviewer,Operation.APPROVE,id,validation.plan(),correlation);
            var published = (RegistryJournal.Decision)registry.execute(application,Operation.PUBLISH,id,
                    validation.plan(),correlation);
            assertEquals("PUBLISHED",published.state());
            assertEquals(published,registry.execute(application,Operation.PUBLISH,id,validation.plan(),correlation));
        }
    }

    @Test void internalPublicationPreservesTypedAndLanguageLiteralsAndApprovalDigest() throws Exception {
        var key = testKey;
        Files.writeString(directory.resolve("keys.json"),new JWKSet(key.toPublicJWK()).toString());
        Files.writeString(directory.resolve("karabakom.yaml"),YAML.replace("      human-operators:",
                "        application-publisher: {permissions: ['registry:publish'], resources: ['urn:fixture:native:asset','urn:fixture:native:asset:v1']}\n"
                        + "      human-operators:"));
        var installation = new Installation(directory);
        installation.apply();
        try (var initialized = Tdb2KnowledgeStore.create(installation)) { assertNotNull(initialized.current()); }
        try (var service = RegistrationService.open(directory)) {
            var correlation = UUID.randomUUID();
            var human = service.authenticate(issueHuman(key,"reviewer","independent-reviewer",
                    "registry:read registry:approve"),correlation);
            var provider = service.authenticate(issue(key,"native","registration:submit"),correlation);
            var reviewer = service.authenticate(issue(key,"reviewer","registry:validate registry:approve registry:publish"),correlation);
            var registry = service.attach(SemanticRegistry::new);
            String body = BODY.replace("\"1\"", "\"1\"^^<http://www.w3.org/2001/XMLSchema#string>")
                    + quad(ASSET,"<http://www.w3.org/2000/01/rdf-schema#label>","\"Asset\"@en");
            var storeField = RegistrationService.class.getDeclaredField("store");
            storeField.setAccessible(true);
            var store = (Tdb2KnowledgeStore)storeField.get(service);
            var id = service.submit(provider,"1",store.current().metadata().composition(),"literal-identity",
                    body.getBytes(StandardCharsets.UTF_8),correlation).receipt().registrationId();
            var validation = (RegistryJournal.Decision)registry.execute(reviewer,Operation.VALIDATE,id,null,correlation);
            assertThrows(SecurityException.class, () -> registry.execute(reviewer,Operation.APPROVE,id,validation.plan(),correlation));
            registry.execute(human,Operation.APPROVE,id,validation.plan(),correlation);
            var published = (RegistryJournal.Decision)registry.execute(reviewer,Operation.PUBLISH,id,validation.plan(),correlation);
            try (var view = store.view(published.snapshot(),false);
                    var result = view.sparql().execute("ASK { <" + ASSET + "> <http://www.w3.org/2000/01/rdf-schema#label> \"Asset\"@en . "
                            + "<" + REV + "> <" + ROOT + "core/versionIdentifier> \"1\"^^<http://www.w3.org/2001/XMLSchema#string> }",
                            org.karabakom.engine.query.QueryScope.semanticUnion(),
                            org.karabakom.engine.query.QueryOptions.defaults())) {
                assertTrue(((org.karabakom.engine.query.AskQueryResult)result).answer());
                try (var named = view.sparql().execute("ASK { GRAPH <" + SemanticRegistry.graphFor(ASSET)
                                + "> { <" + ASSET + "> <http://www.w3.org/2000/01/rdf-schema#label> \"Asset\"@en } "
                                + "GRAPH <" + SemanticRegistry.graphFor(REV) + "> { <" + REV + "> <" + ROOT
                                + "core/versionIdentifier> \"1\"^^<http://www.w3.org/2001/XMLSchema#string> } }",
                        org.karabakom.engine.query.QueryScope.selectedGraphs(List.of(
                                SemanticRegistry.graphFor(ASSET), SemanticRegistry.graphFor(REV))),
                        org.karabakom.engine.query.QueryOptions.defaults())) {
                    assertTrue(((org.karabakom.engine.query.AskQueryResult)named).answer());
                }
            }
        }
    }

    private static byte[] description(String domain, String body) {
        String prefixes = "@prefix ex: <urn:fixture:" + domain + ":> .\n"
                + "@prefix k: <" + ROOT + "core/> . @prefix a: <" + ROOT + "asset/> . "
                + "@prefix c: <" + ROOT + "capability/> . ";
        var dataset = org.apache.jena.query.DatasetFactory.create();
        try {
            var model = dataset.getNamedModel("urn:registration:assertions");
            org.apache.jena.riot.RDFParser.fromString(prefixes + body, org.apache.jena.riot.Lang.TTL).parse(model);
            var bytes = new java.io.ByteArrayOutputStream();
            org.apache.jena.riot.RDFDataMgr.write(bytes,dataset,org.apache.jena.riot.Lang.NQUADS);
            return bytes.toByteArray();
        } finally { dataset.close(); }
    }

    @Test void interruptedRegistryValidationKeepsModelsUntilProtectedUseCompletes() throws Exception {
        runAbandonedRegistryModelUse(Operation.VALIDATE, true);
    }

    @Test @Tag("extended-timeout")
    void timedOutRegistryPublicationKeepsModelsUntilProtectedUseCompletes() throws Exception {
        runAbandonedRegistryModelUse(Operation.PUBLISH, false);
    }

    private void runAbandonedRegistryModelUse(Operation operation, boolean interrupt) throws Exception {
        var key = testKey;
        Files.writeString(directory.resolve("keys.json"),new JWKSet(key.toPublicJWK()).toString());
        Files.writeString(directory.resolve("karabakom.yaml"),YAML);
        var installation = new Installation(directory);
        installation.apply();
        try (var initialized = Tdb2KnowledgeStore.create(installation)) { assertNotNull(initialized.current()); }
        var models = new java.util.concurrent.CopyOnWriteArrayList<org.apache.jena.rdf.model.Model>();
        try (var service = RegistrationService.open(directory)) {
            var correlation = UUID.randomUUID();
            var provider = service.authenticate(issue(key,"native","registration:submit"),correlation);
            var reviewer = service.authenticate(issue(key,"reviewer","registry:validate registry:approve registry:publish"),correlation);
            var storeField = RegistrationService.class.getDeclaredField("store");
            storeField.setAccessible(true);
            var store = (Tdb2KnowledgeStore)storeField.get(service);
            var id = service.submit(provider,"1",store.current().metadata().composition(),"lifetime",
                    BODY.getBytes(StandardCharsets.UTF_8),correlation).receipt().registrationId();
            var registry = service.attach((security, owned, owners) ->
                    new SemanticRegistry(security, owned, owners, models::add));
            String plan = null;
            if (operation == Operation.PUBLISH) {
                plan = ((RegistryJournal.Decision)registry.execute(reviewer,Operation.VALIDATE,id,null,correlation)).plan();
                registry.execute(reviewer,Operation.APPROVE,id,plan,correlation);
                models.clear();
            }
            String expected = plan;
            var datasetField = Tdb2KnowledgeStore.class.getDeclaredField("dataset");
            datasetField.setAccessible(true);
            var original = (org.apache.jena.query.Dataset)datasetField.get(store);
            var entered = new java.util.concurrent.CountDownLatch(1);
            var release = new java.util.concurrent.CountDownLatch(1);
            var ended = new java.util.concurrent.CountDownLatch(1);
            var blocked = new java.util.concurrent.atomic.AtomicBoolean();
            var observed = (org.apache.jena.query.Dataset)java.lang.reflect.Proxy.newProxyInstance(
                    org.apache.jena.query.Dataset.class.getClassLoader(),
                    new Class<?>[]{org.apache.jena.query.Dataset.class}, (proxy, method, args) -> {
                        if (method.getName().equals("begin") && args != null && args.length == 1
                                && args[0] == org.apache.jena.query.ReadWrite.WRITE && blocked.compareAndSet(false,true)) {
                            entered.countDown();
                            if (!release.await(145,java.util.concurrent.TimeUnit.SECONDS)) throw new AssertionError("worker barrier expired");
                        }
                        try { return method.invoke(original,args); }
                        catch (java.lang.reflect.InvocationTargetException failure) { throw failure.getCause(); }
                        finally { if (method.getName().equals("end") && blocked.get()) ended.countDown(); }
                    });
            datasetField.set(store,observed);
            var failure = new java.util.concurrent.atomic.AtomicReference<Throwable>();
            var caller = new Thread(() -> {
                try { registry.execute(reviewer,operation,id,expected,correlation); }
                catch (Throwable thrown) { failure.set(thrown); }
            });
            try {
                caller.start();
                assertTrue(entered.await(10,java.util.concurrent.TimeUnit.SECONDS));
                assertTrue(models.size() >= 2, "registry created the parsed and definition models");
                if (interrupt) caller.interrupt();
                caller.join(interrupt ? 10_000 : 135_000);
                assertFalse(caller.isAlive());
                assertNotNull(failure.get());
                assertEquals(interrupt ? "PERSISTENCE_CALLER_INTERRUPTED_OUTCOME_UNKNOWN"
                        : "PERSISTENCE_DEADLINE_OUTCOME_UNKNOWN", failure.get().getMessage());
                if (operation == Operation.PUBLISH) assertTrue(models.getFirst().isClosed(),
                        "the parsed model has no publication worker use");
                assertTrue(models.stream().skip(operation == Operation.PUBLISH ? 1 : 0)
                        .noneMatch(org.apache.jena.rdf.model.Model::isClosed),
                        "transferred models remain open while protected execution is paused");
            } finally { release.countDown(); }
            assertTrue(ended.await(10,java.util.concurrent.TimeUnit.SECONDS));
            assertTrue(blocked.get());
            assertNotNull(registry.execute(reviewer,operation,id,expected,correlation),
                    "a later valid request must succeed after abandoned work drains");
        }
        assertTrue(models.stream().allMatch(org.apache.jena.rdf.model.Model::isClosed));
    }

    @Test void semanticSharingUsesOneScreenForBothCatalogs() {
        var base = blockedGap();
        assertFalse(SemanticClassification.permitted(base.withOrigin("MCP")));
        for (String edition : List.of("urn:karabakom:graph:ontology:fixture",
                "urn:karabakom:enterprise:vocabulary:v-fixture")) {
            for (String alias : List.of("lookup","confidential")) {
                var candidate = new SemanticCandidates.Candidate("local",edition,"query","Read a collection",
                        List.of(alias),"Lookup records",List.of("CAPABILITY"));
                var gap = new SemanticCandidates.Gap("binding",base.input(),base.purpose(),List.of(),
                        List.of(candidate),"MCP");
                assertEquals(alias.equals("lookup"),SemanticClassification.permitted(gap));
            }
        }
    }

    private static SemanticCandidates.Gap blockedGap() {
        var input = new org.karabakom.engine.matching.MatchingInput(
                org.karabakom.engine.matching.MatchingInput.Category.CAPABILITY,List.of("operations","query"),
                new org.karabakom.engine.matching.TechnicalEvidence("fetch","","Look up a collection record",
                        "","","","","operation","","",Map.of(),List.of(),false,false),false);
        return new SemanticCandidates.Gap("binding",input,"Look up a collection record",List.of(),
                List.of(new SemanticCandidates.Candidate("s30114","v1","collection query","Read a collection")));
    }

    private static RegistryJournal.Decision whileQualifying(EnterpriseKnowledgeStore store, UUID receipt,
            java.util.concurrent.Callable<RegistryJournal.Decision> mutation) throws Exception {
        var gate = new java.util.concurrent.CountDownLatch(1);
        var settled = new java.util.concurrent.atomic.AtomicBoolean();
        var gap = blockedGap();
        try (var jobs = simulatedCapability(gate,0)) {
            UUID head = store.currentHead();
            jobs.watch(store::currentHead);
            assertTrue(jobs.submit(receipt,head,() -> true,deadline -> List.of(List.of(gap)),
                    answers -> settled.set(true),() -> {}));
            assertTrue(gate.await(10,java.util.concurrent.TimeUnit.SECONDS));
            var outcome = mutation.call();
            assertNotEquals(head,store.currentHead());
            long stop = System.nanoTime()+10_000_000_000L;
            while (jobs.active(receipt) && System.nanoTime()<stop) Thread.sleep(10);
            assertFalse(jobs.active(receipt));
            assertEquals(1,jobs.metrics().calls());
            assertFalse(settled.get());
            return outcome;
        }
    }

    @Test void fourthProviderAndOfferingWithdrawalPreserveExactHistory() throws Exception {
        var key = testKey;
        Files.writeString(directory.resolve("keys.json"),new JWKSet(key.toPublicJWK()).toString());
        var providers = new StringBuilder();
        var assignments = new StringBuilder();
        var resources = new ArrayList<String>();
        for (String domain : List.of("one","two","three","four")) {
            String prefix = "urn:fixture:" + domain + ":";
            providers.append("        " + domain + ": {principal: " + domain + ", enabled: true, permissions: ['registration:submit','runtime:register','runtime:heartbeat'], allowed-resource-namespaces: ['" + prefix + "']}\n");
            for (String local : List.of("app","app1","role","cap","offer","offer1","offer2","offer3","contract","contract1","contract2","slot","slot2")) {
                resources.add("'" + prefix + local + "'");
                assignments.append("      '" + prefix + local + "': " + domain + "\n");
            }
        }
        String permissions = "registry:read registry:validate registry:approve registry:publish registry:withdraw";
        String predecessorScope = String.join(",",resources.stream()
                .filter(resource -> resource.startsWith("'urn:fixture:four:") && !resource.endsWith("2'")
                        && !resource.endsWith("3'")).toList());
        String yaml = YAML.substring(0,YAML.indexOf("      operators:"))
                .replace("  security:\n", "  discovery: {version: 1, enabled: true, deadline-millis: 2000}\n  security:\n")
                + "      consumers:\n        search: {enabled: true, permissions: ['discovery:read','describe:read'], allow-unavailable: true, resources: ["
                + String.join(",",resources) + "]}\n      providers:\n" + providers
                + "      operators:\n        reviewer: {permissions: ['" + permissions.replace(" ","','")
                + "'], resources: [" + String.join(",",resources) + "]}\n"
                + "        application-publisher: {permissions: ['registry:publish'], resources: [" + String.join(",",resources) + "]}\n"
                + "        predecessor: {permissions: ['registry:read'], resources: [" + predecessorScope + "]}\n"
                + "      human-operators:\n        independent-reviewer: {permissions: ['registry:read','registry:approve'], resources: ["
                + String.join(",",resources) + "]}\n"
                + "  registration:\n    version: 1\n    assignments:\n" + assignments;
        Files.writeString(directory.resolve("karabakom.yaml"),yaml);
        var installation = new Installation(directory);
        installation.apply();
        String composition;
        try (var store = Tdb2KnowledgeStore.create(installation)) { composition = store.current().metadata().composition(); }
        var snapshots = new ArrayList<UUID>();
        var registrations = new ArrayList<UUID>();
        var activeStore = new java.util.concurrent.atomic.AtomicReference<EnterpriseKnowledgeStore>();
        var correlation = UUID.randomUUID();
        try (var service = RegistrationService.open(directory)) {
            var registry = (SemanticRegistry)service.attach((security,store,owners) -> {
                activeStore.set(store);
                return new SemanticRegistry(security,store,owners);
            });
            var operator = service.authenticate(issue(key,"reviewer",permissions),correlation);
            var approver = service.authenticate(issueHuman(key,"reviewer","independent-reviewer",
                    "registry:read registry:approve"),correlation);
            UUID fourth = null;
            byte[] fourthPacket = null;
            for (String domain : List.of("one","two","three","four","four")) {
                boolean successor = snapshots.size() == 4;
                String body = successor ? """
                        ex:contract2 a k:ResourceVersion ; k:isVersionOf ex:contract ; k:versionIdentifier "2" ;
                            k:supersedesVersion ex:contract1 ; c:hasOperationKind c:READ ; c:hasParameter ex:slot2 .
                        ex:slot2 a c:ContractParameter ; <http://www.w3.org/2000/01/rdf-schema#label> "updated output" ; c:direction c:OUTPUT ; c:minimumCardinality 0 .
                        ex:offer2 a k:ResourceVersion ; k:isVersionOf ex:offer ; k:versionIdentifier "2" ;
                            k:supersedesVersion ex:offer1 ;
                            <http://www.w3.org/2000/01/rdf-schema#label> "Revised offering" ;
                            c:providerDeclaration ex:role ; c:realizesCapability ex:cap ;
                            c:commitsToContractRevision ex:contract2 .
                        """ : """
                        ex:app a a:Application . ex:role a a:ProviderRole .
                        ex:app1 a k:ResourceVersion ; k:isVersionOf ex:app ; k:versionIdentifier "1" ; a:hasProviderRole ex:role ;
                            <http://www.w3.org/2000/01/rdf-schema#label> "Published provider asset" ;
                            <http://www.w3.org/2000/01/rdf-schema#comment> "Exact asset description." .
                        ex:cap a c:Capability . ex:contract a c:CapabilityContract . ex:offer a c:CapabilityOffering .
                        ex:contract1 a k:ResourceVersion ; k:isVersionOf ex:contract ; k:versionIdentifier "1" ;
                            c:hasOperationKind c:READ ; c:hasParameter ex:slot ;
                            <http://www.w3.org/2000/01/rdf-schema#label> "Published interaction" ;
                            <http://www.w3.org/2000/01/rdf-schema#comment> "Declared exchange description." .
                        ex:slot a c:ContractParameter ; <http://www.w3.org/2000/01/rdf-schema#label> "output" ; c:direction c:OUTPUT ; c:minimumCardinality 0 .
                        ex:offer1 a k:ResourceVersion ; k:isVersionOf ex:offer ; k:versionIdentifier "1" ;
                            <http://www.w3.org/2000/01/rdf-schema#label> "Published offering" ;
                            c:providerDeclaration ex:role ; c:realizesCapability ex:cap ; c:commitsToContractRevision ex:contract1 .
                        """;
                var provider = service.authenticate(issue(key,domain,"registration:submit"),correlation);
                var packet = description(domain,body);
                UUID id;
                if (successor) {
                    var previousPacket = fourthPacket;
                    var race = new java.util.concurrent.CyclicBarrier(2);
                    try (var pool = java.util.concurrent.Executors.newVirtualThreadPerTaskExecutor()) {
                        var replay = pool.submit(() -> {
                            race.await(10,java.util.concurrent.TimeUnit.SECONDS);
                            return service.submit(provider,"1",composition,"first",previousPacket,UUID.randomUUID());
                        });
                        race.await(10,java.util.concurrent.TimeUnit.SECONDS);
                        var admitted = service.submit(provider,"1",composition,"next",packet,correlation);
                        assertTrue(admitted.created());
                        id = admitted.receipt().registrationId();
                        assertFalse(replay.get().created());
                        assertEquals(fourth,replay.get().receipt().registrationId());
                        assertNotEquals(fourth,id);
                    }
                } else {
                    id = service.submit(provider,"1",composition,"first",packet,correlation).receipt().registrationId();
                    if (domain.equals("four")) fourthPacket = packet;
                }
                registrations.add(id);
                var valid = (RegistryJournal.Decision)registry.execute(operator,Operation.VALIDATE,id,null,correlation);
                java.util.concurrent.Callable<RegistryJournal.Decision> publish = () ->
                        (RegistryJournal.Decision)registry.execute(approver,Operation.APPROVE,id,valid.plan(),correlation);
                var outcome = successor ? whileQualifying(activeStore.get(),fourth,publish) : publish.call();
                snapshots.add(outcome.snapshot());
                if (snapshots.size() == 4) fourth = id;
                if (successor) {
                    UUID original = fourth;
                    var journal = (RegistryJournal)activeStore.get();
                    var storage = (Tdb2KnowledgeStore)activeStore.get();
                    while (!storage.backfillJournalEffects(256)) { /* cold-open derived witness verification */ }
                    var chronological = new ArrayList<RegistryJournal.Decision>();
                    String historyAfter = null;
                    while (true) {
                        var page = storage.journalProviderHistoryPage("four",historyAfter,1,
                                new org.karabakom.persistence.ProviderReadBudget());
                        if (page.decisions().isEmpty()) break;
                        var event = page.decisions().getFirst();
                        chronological.add(event);
                        historyAfter = page.positions().get(event.id());
                    }
                    assertEquals(2,chronological.size());
                    assertEquals(chronological.stream().sorted(Comparator
                            .comparing((RegistryJournal.Decision item) -> java.time.Instant.parse(item.time()),Comparator.reverseOrder())
                            .thenComparing(item -> item.id().toString())).toList(),chronological);
                    String offering = "urn:fixture:four:offer";
                    String firstOffering = "urn:fixture:four:offer1";
                    String nextOffering = "urn:fixture:four:offer2";
                    String asset = "urn:fixture:four:app1";
                    var introducingEvents = storage.journalEffectsForRevision(nextOffering,
                            new org.karabakom.persistence.ProviderReadBudget());
                    assertEquals(List.of(outcome),introducingEvents);
                    assertEquals(Set.of(new Tdb2KnowledgeStore.ActiveOffering(offering,firstOffering),
                                    new Tdb2KnowledgeStore.ActiveOffering(offering,nextOffering)),
                            Set.copyOf(storage.activeProviderOfferings(Optional.of(Set.of(offering)),
                                    new org.karabakom.persistence.ProviderReadBudget())));
                    assertEquals(List.of(firstOffering,nextOffering),
                            storage.journalProviderOrderedCandidates("four",null,16,
                                    new org.karabakom.persistence.ProviderReadBudget()).stream()
                                    .map(Tdb2KnowledgeStore.OrderedOfferingCandidate::revisionIri).toList());
                    assertEquals(List.of(firstOffering),storage.journalProviderOrderedCandidates("four",null,1,
                            new org.karabakom.persistence.ProviderReadBudget()).stream()
                            .map(Tdb2KnowledgeStore.OrderedOfferingCandidate::revisionIri).toList());
                    assertEquals(List.of(nextOffering),storage.journalProviderOrderedCandidates("four",firstOffering,1,
                            new org.karabakom.persistence.ProviderReadBudget()).stream()
                            .map(Tdb2KnowledgeStore.OrderedOfferingCandidate::revisionIri).toList());
                    var chainDatasetField = Tdb2KnowledgeStore.class.getDeclaredField("dataset");
                    chainDatasetField.setAccessible(true);
                    var chainDataset = (org.apache.jena.query.Dataset)chainDatasetField.get(storage);
                    String chainGraph = "urn:karabakom:storage:registration-inbox";
                    for (String linkName : List.of("orderHead","historyOrderHead")) {
                        var link = org.apache.jena.rdf.model.ResourceFactory
                                .createProperty("urn:karabakom:storage:"+linkName);
                        String headIri;
                        String firstIri;
                        chainDataset.begin(org.apache.jena.query.ReadWrite.WRITE);
                        try {
                            var graph = chainDataset.getNamedModel(chainGraph);
                            var heads = graph.listResourcesWithProperty(link);
                            org.apache.jena.rdf.model.Resource head = null;
                            try {
                                while (heads.hasNext()) {
                                    var row = heads.next();
                                    if (row.hasLiteral(org.apache.jena.rdf.model.ResourceFactory
                                            .createProperty("urn:karabakom:storage:"+
                                                    (linkName.equals("orderHead")?"orderProvider":"historyOrderProvider")),
                                            "four")) { head = row; break; }
                                }
                            } finally { heads.close(); }
                            assertNotNull(head);
                            headIri = head.getURI();
                            firstIri = head.getPropertyResourceValue(link).getURI();
                            head.removeAll(link);
                            chainDataset.commit();
                        } finally { chainDataset.end(); }
                        if (linkName.equals("orderHead"))
                            assertEquals("JOURNAL_EFFECT_INCONSISTENT",assertThrows(IllegalStateException.class,
                                    () -> storage.journalProviderOrderedCandidates("four",null,1,
                                            new org.karabakom.persistence.ProviderReadBudget())).getMessage());
                        else
                            assertEquals("JOURNAL_EFFECT_INCONSISTENT",assertThrows(IllegalStateException.class,
                                    () -> storage.journalProviderHistoryPage("four",null,1,
                                            new org.karabakom.persistence.ProviderReadBudget())).getMessage());
                        chainDataset.begin(org.apache.jena.query.ReadWrite.WRITE);
                        try {
                            var graph = chainDataset.getNamedModel(chainGraph);
                            graph.getResource(headIri).addProperty(link,graph.getResource(firstIri));
                            chainDataset.commit();
                        } finally { chainDataset.end(); }
                        var nextLink = org.apache.jena.rdf.model.ResourceFactory
                                .createProperty("urn:karabakom:storage:"+
                                        (linkName.equals("orderHead")?"orderNext":"historyOrderNext"));
                        String secondIri;
                        chainDataset.begin(org.apache.jena.query.ReadWrite.WRITE);
                        try {
                            var first = chainDataset.getNamedModel(chainGraph).getResource(firstIri);
                            secondIri = first.getPropertyResourceValue(nextLink).getURI();
                            first.removeAll(nextLink);
                            chainDataset.commit();
                        } finally { chainDataset.end(); }
                        if (linkName.equals("orderHead"))
                            assertEquals("JOURNAL_EFFECT_INCONSISTENT",assertThrows(IllegalStateException.class,
                                    () -> storage.journalProviderOrderedCandidates("four",firstOffering,1,
                                            new org.karabakom.persistence.ProviderReadBudget())).getMessage());
                        else
                            assertEquals("JOURNAL_EFFECT_INCONSISTENT",assertThrows(IllegalStateException.class,
                                    () -> storage.journalProviderHistoryPage("four",
                                            chronological.getFirst().id().toString(),1,
                                            new org.karabakom.persistence.ProviderReadBudget())).getMessage());
                        chainDataset.begin(org.apache.jena.query.ReadWrite.WRITE);
                        try {
                            var graph = chainDataset.getNamedModel(chainGraph);
                            graph.getResource(firstIri).addProperty(nextLink,graph.getResource(secondIri));
                            chainDataset.commit();
                        } finally { chainDataset.end(); }
                        chainDataset.begin(org.apache.jena.query.ReadWrite.WRITE);
                        try {
                            var graph = chainDataset.getNamedModel(chainGraph);
                            graph.getResource(headIri).removeAll(link).addProperty(link,graph.getResource(secondIri));
                            chainDataset.commit();
                        } finally { chainDataset.end(); }
                        if (linkName.equals("orderHead"))
                            assertEquals("JOURNAL_EFFECT_INCONSISTENT",assertThrows(IllegalStateException.class,
                                    () -> storage.journalProviderOrderedCandidates("four",null,1,
                                            new org.karabakom.persistence.ProviderReadBudget())).getMessage());
                        else
                            assertEquals("JOURNAL_EFFECT_INCONSISTENT",assertThrows(IllegalStateException.class,
                                    () -> storage.journalProviderHistoryPage("four",null,1,
                                            new org.karabakom.persistence.ProviderReadBudget())).getMessage());
                        chainDataset.begin(org.apache.jena.query.ReadWrite.WRITE);
                        try {
                            var graph = chainDataset.getNamedModel(chainGraph);
                            graph.getResource(headIri).removeAll(link).addProperty(link,graph.getResource(firstIri));
                            chainDataset.commit();
                        } finally { chainDataset.end(); }
                    }
                    var historyAtProperty = org.apache.jena.rdf.model.ResourceFactory
                            .createProperty("urn:karabakom:storage:historyOrderAt");
                    chainDataset.begin(org.apache.jena.query.ReadWrite.WRITE);
                    try {
                        chainDataset.getNamedModel(chainGraph)
                                .getResource(chainGraph+":history-order:"+outcome.id())
                                .removeAll(historyAtProperty).addLiteral(historyAtProperty,"1900-01-01T00:00:00Z");
                        chainDataset.commit();
                    } finally { chainDataset.end(); }
                    assertEquals("JOURNAL_EFFECT_INCONSISTENT",assertThrows(IllegalStateException.class,
                            () -> storage.journalProviderHistoryPage("four",chronological.getFirst().id().toString(),1,
                                    new org.karabakom.persistence.ProviderReadBudget())).getMessage());
                    chainDataset.begin(org.apache.jena.query.ReadWrite.WRITE);
                    try {
                        chainDataset.getNamedModel(chainGraph)
                                .getResource(chainGraph+":history-order:"+outcome.id())
                                .removeAll(historyAtProperty).addLiteral(historyAtProperty,outcome.time());
                        chainDataset.commit();
                    } finally { chainDataset.end(); }
                    var revisionProperty = org.apache.jena.rdf.model.ResourceFactory
                            .createProperty("urn:karabakom:storage:orderRevision");
                    var offeringProperty = org.apache.jena.rdf.model.ResourceFactory
                            .createProperty("urn:karabakom:storage:orderOffering");
                    chainDataset.begin(org.apache.jena.query.ReadWrite.WRITE);
                    try {
                        var index = chainDataset.getNamedModel(chainGraph);
                        var candidates = index.listResourcesWithProperty(revisionProperty,nextOffering);
                        try {
                            var candidate = candidates.next();
                            assertFalse(candidates.hasNext());
                            candidate.removeAll(offeringProperty)
                                    .addLiteral(offeringProperty,"urn:fixture:four:aaa");
                        } finally { candidates.close(); }
                        chainDataset.commit();
                    } finally { chainDataset.end(); }
                    assertEquals("JOURNAL_EFFECT_INCONSISTENT",assertThrows(IllegalStateException.class,
                            () -> storage.journalProviderOrderedCandidates("four",null,16,
                                    new org.karabakom.persistence.ProviderReadBudget())).getMessage());
                    chainDataset.begin(org.apache.jena.query.ReadWrite.WRITE);
                    try {
                        var index = chainDataset.getNamedModel(chainGraph);
                        var candidates = index.listResourcesWithProperty(revisionProperty,nextOffering);
                        try {
                            candidates.next().removeAll(offeringProperty)
                                    .addLiteral(offeringProperty,offering);
                        } finally { candidates.close(); }
                        chainDataset.commit();
                    } finally { chainDataset.end(); }
                    var runtimeSecurity = configuredVerifier(directory.resolve("karabakom.yaml"));
                    var providerReader = runtimeSecurity.authenticate(issue(key,"reviewer","registry:read"),correlation);
                    var providersView = new ProviderRegistry(storage,
                            SemanticRegistry.fromStorage(runtimeSecurity,storage,installation.registrationAssignments()),
                            runtimeSecurity,installation.registrationAssignments(),null);
                    assertEquals(List.of("four","one","three","two"),providersView.lightProviderPage(
                            providerReader,null,16,"",ProviderRegistry.Origin.NATIVE,null,null,
                            correlation,new org.karabakom.persistence.ProviderReadBudget()).providerIds());
                    var cancelled=new org.karabakom.persistence.ProviderReadBudget();
                    cancelled.cancelForDeadline();
                    assertEquals("PROVIDER_READ_TIMEOUT",assertThrows(IllegalStateException.class,() ->
                            providersView.publications(providerReader,"four",null,16,null,correlation,cancelled)).getMessage());
                    assertThrows(IllegalArgumentException.class,() -> providersView.publications(providerReader,
                            "four",null,17,null,correlation,new org.karabakom.persistence.ProviderReadBudget()));
                    var extra=new StringBuilder();
                    for (int i=0;i<256;i++) extra.append("        empty"+i+": {principal: empty"+i+
                            ", enabled: true, permissions: ['registration:submit'], allowed-resource-namespaces: ['urn:empty:"+i+":']}\n");
                    var sparseConfig=directory.resolve("sparse.yaml");
                    Files.writeString(sparseConfig,yaml.replace("      providers:\n","      providers:\n"+extra));
                    var sparseSecurity=configuredVerifier(sparseConfig);
                    var sparseReader=sparseSecurity.authenticate(issue(key,"reviewer","registry:read"),correlation);
                    var sparseView=new ProviderRegistry(storage,SemanticRegistry.fromStorage(sparseSecurity,storage,
                            installation.registrationAssignments()),sparseSecurity,installation.registrationAssignments(),null);
                    var sparsePage=sparseView.lightProviderPage(sparseReader,null,2,"",null,correlation,
                            new org.karabakom.persistence.ProviderReadBudget());
                    assertTrue(sparsePage.examinedProviders()>256);
                    assertEquals(List.of("four","one"),sparsePage.providerIds());
                    assertEquals(List.of("three","two"),sparseView.lightProviderPage(sparseReader,sparsePage.next(),
                            2,"",sparsePage.snapshot(),correlation,new org.karabakom.persistence.ProviderReadBudget()).providerIds());
                    for (var query:List.of("published provider asset","exact asset description.","one","missing")) {
                        var exact=providersView.search(providerReader,new ProviderRegistry.SearchCriteria(query,
                                ProviderRegistry.Visibility.CURRENT,null,null,null,null,16),correlation,
                                new org.karabakom.persistence.ProviderReadBudget());
                        assertEquals(List.copyOf(exact.providers().keySet()),providersView.lightProviderPage(providerReader,
                                null,16,query,null,correlation,new org.karabakom.persistence.ProviderReadBudget()).providerIds());
                    }
                    var manufacturingCollectionBudget = new org.karabakom.persistence.ProviderReadBudget();
                    for (int work = 0; work < 25_636; work++) manufacturingCollectionBudget.examine();
                    assertEquals(List.of("four","one","three","two"),providersView.lightProviderPage(
                            providerReader,null,16,"",ProviderRegistry.Origin.NATIVE,null,null,
                            correlation,manufacturingCollectionBudget).providerIds());
                    assertTrue(providersView.lightProviderPage(providerReader,null,16,"",
                            ProviderRegistry.Origin.MCP,null,null,correlation,
                            new org.karabakom.persistence.ProviderReadBudget()).providerIds().isEmpty());
                    var singleProvider=providersView.lightProviderPage(providerReader,null,16,"one",
                            ProviderRegistry.Origin.NATIVE,null,null,correlation,
                            new org.karabakom.persistence.ProviderReadBudget()).identities().get("one");
                    assertEquals("Published provider asset",singleProvider.displayName());
                    assertEquals("Exact asset description.",singleProvider.description());
                    assertEquals("http://www.w3.org/2000/01/rdf-schema#comment",
                            singleProvider.provenance().get("providerDescription").get("role"));
                    assertEquals("urn:fixture:one:app1",
                            singleProvider.provenance().get("providerName").get("sourceRevision"));
                    assertEquals(List.of(ProviderRegistry.Origin.NATIVE),singleProvider.origins());
                    assertNotNull(singleProvider.lastUpdated());
                    assertTrue(providersView.lightProviderPage(providerReader,null,16,"published provider asset",
                            ProviderRegistry.Origin.NATIVE,null,null,correlation,
                            new org.karabakom.persistence.ProviderReadBudget()).providerIds().contains("one"));
                    var multiProvider=providersView.lightProviderPage(providerReader,null,16,"four",
                            ProviderRegistry.Origin.NATIVE,null,null,correlation,
                            new org.karabakom.persistence.ProviderReadBudget()).identities().get("four");
                    assertEquals(List.of(ProviderRegistry.Origin.NATIVE),multiProvider.origins());
                    assertNotNull(multiProvider.lastUpdated());
                    assertNull(multiProvider.displayName());
                    var lightCapabilities=providersView.lightCapabilityPage(providerReader,"four",null,16,
                            storage.current().id(),correlation,new org.karabakom.persistence.ProviderReadBudget());
                    var superseded = providersView.read(providerReader,"four",Optional.empty(),true,false,
                            correlation,new org.karabakom.persistence.ProviderReadBudget()).providers().get("four");
                    assertEquals(Set.of(firstOffering,nextOffering),superseded.capabilities().stream()
                            .map(ProviderRegistry.Capability::offeringRevisionIri).collect(java.util.stream.Collectors.toSet()));
                    var releasePage=providersView.publications(providerReader,"four",null,1,null,correlation,
                            new org.karabakom.persistence.ProviderReadBudget());
                    assertNotNull(releasePage.next());
                    var otherRelease=providersView.publications(providerReader,"four",releasePage.next(),1,
                            releasePage.snapshot(),correlation,new org.karabakom.persistence.ProviderReadBudget());
                    assertNull(otherRelease.next());
                    assertEquals(new java.util.HashSet<>(superseded.anchors().values()),Set.of(
                            releasePage.items().getFirst().publicationId(),otherRelease.items().getFirst().publicationId()));
                    assertThrows(java.util.NoSuchElementException.class, () -> providersView.publicationValidation(
                            providerReader,"four",UUID.randomUUID(),correlation,
                            new org.karabakom.persistence.ProviderReadBudget()));
                    for (var entry:superseded.anchors().entrySet()) {
                        var validation=providersView.publicationValidation(providerReader,"four",entry.getValue(),
                                correlation,new org.karabakom.persistence.ProviderReadBudget());
                        assertEquals(releasePage.snapshot(),validation.snapshot());
                        assertEquals(entry.getValue(),validation.publicationId());
                        assertEquals("PASSED",validation.checks().get("shacl"));
                        assertFalse(validation.checks().containsKey("qualification"));
                        assertFalse(validation.checks().containsKey("matching"));
                        var scoped=providersView.lightCapabilityPage(providerReader,"four",null,1,"",entry.getValue(),
                                releasePage.snapshot(),correlation,new org.karabakom.persistence.ProviderReadBudget());
                        assertEquals(entry.getKey(),scoped.items().getFirst().offeringRevisionIri());
                        assertNull(scoped.next());
                    }
                    var search = providersView.search(providerReader,
                            new ProviderRegistry.SearchCriteria("four",ProviderRegistry.Visibility.CURRENT,
                                    null,null,null,null,16),correlation,
                            new org.karabakom.persistence.ProviderReadBudget()).providers().get("four");
                    assertEquals(superseded.summary(),search.summary());
                    assertEquals(superseded.anchors(),search.anchors());
                    assertEquals(superseded.runtimePins(),search.runtimePins());
                    assertTrue(search.semanticMapping().isEmpty());
                    assertTrue(search.history().isEmpty());
                    assertTrue(search.instances().isEmpty());
                    assertEquals(Set.of("urn:fixture:four:contract1","urn:fixture:four:contract2"),superseded.contracts().stream()
                            .map(ProviderRegistry.Contract::contractRevisionIri).collect(java.util.stream.Collectors.toSet()));
                    var contractPage=providersView.lightSectionPage(providerReader,"four",firstOffering,
                            "CONTRACT",null,1,null,"en",correlation,
                            new org.karabakom.persistence.ProviderReadBudget());
                    assertEquals(1,contractPage.items().size());
                    assertEquals("urn:fixture:four:contract1",
                            ((ProviderRegistry.ContractIdentity)contractPage.items().getFirst().item())
                                    .contractRevisionIri());
                    var contractIdentity=(ProviderRegistry.ContractIdentity)contractPage.items().getFirst().item();
                    assertEquals("Published interaction",contractIdentity.name());
                    assertEquals("Declared exchange description.",contractIdentity.description());
                    assertEquals("1",contractIdentity.version());
                    var sectionHeadLink=org.apache.jena.rdf.model.ResourceFactory
                            .createProperty("urn:karabakom:storage:sectionOrderHead");
                    String sectionHeadIri;
                    String sectionFirstIri=contractPage.items().getFirst().position();
                    chainDataset.begin(org.apache.jena.query.ReadWrite.WRITE);
                    try {
                        var index=chainDataset.getNamedModel(chainGraph);
                        var predecessors=index.listStatements(null,sectionHeadLink,index.getResource(sectionFirstIri));
                        try {
                            assertTrue(predecessors.hasNext());
                            sectionHeadIri=predecessors.next().getSubject().getURI();
                            assertFalse(predecessors.hasNext());
                        } finally { predecessors.close(); }
                        index.getResource(sectionHeadIri).removeAll(sectionHeadLink);
                        chainDataset.commit();
                    } finally { chainDataset.end(); }
                    assertEquals("JOURNAL_EFFECT_INCONSISTENT",assertThrows(IllegalStateException.class,
                            () -> storage.journalSectionCandidates("four",firstOffering,"CONTRACT",null,1,
                                    new org.karabakom.persistence.ProviderReadBudget())).getMessage());
                    chainDataset.begin(org.apache.jena.query.ReadWrite.WRITE);
                    try {
                        var index=chainDataset.getNamedModel(chainGraph);
                        index.getResource(sectionHeadIri).addProperty(sectionHeadLink,
                                index.getResource(sectionFirstIri));
                        chainDataset.commit();
                    } finally { chainDataset.end(); }
                    assertEquals("RESOURCE_DENIED",assertThrows(SecurityException.class,
                            () -> providersView.lightSectionDetail(providerReader,"four",firstOffering,
                                    "CONTRACT","urn:fixture:four:contract1",null,
                                    contractPage.items().getFirst().position(),"en",correlation,
                                    new org.karabakom.persistence.ProviderReadBudget())).getMessage());
                    var expectedMappings=superseded.semanticMapping().stream().filter(item ->
                            firstOffering.equals(item.offeringRevisionIri())).map(ProviderRegistry.Mapping::evidenceId)
                            .toList();
                    var actualMappings=new java.util.ArrayList<String>();
                    String mappingAfter=null;
                    do {
                        var mappingPage=providersView.lightSectionPage(providerReader,"four",firstOffering,
                                "MAPPING",mappingAfter,1,null,"en",correlation,
                                new org.karabakom.persistence.ProviderReadBudget());
                          for (var item:mappingPage.items()) {
                            actualMappings.add(((ProviderRegistry.Mapping)item.item()).evidenceId());
                             var row=(ProviderRegistry.Mapping)item.item();
                             var described=(ProviderRegistry.Mapping)providersView.lightSectionDetail(
                                     providerReader,"four",firstOffering,"MAPPING",row.evidenceId(),null,
                                     item.position(),"en",correlation,
                                     new org.karabakom.persistence.ProviderReadBudget()).item();
                             assertEquals(row.conceptLabel(),described.conceptLabel());
                             assertEquals(row.edition(),described.edition());
                             assertEquals(null,row.definition());
                             assertEquals(null,row.conceptDescription());
                             assertEquals(row.targetIri(),described.targetIri());
                             assertEquals(row.category(),described.category());
                             assertEquals(row.targetSelector(),described.targetSelector());
                             assertEquals("AUTOMATIC",row.matchSource());
                             assertEquals(Boolean.TRUE,row.humanConfirmed());
                             assertEquals(row.matchSource(),described.matchSource());
                             assertEquals(row.humanConfirmed(),described.humanConfirmed());
                             assertEquals("MALFORMED_REQUEST",assertThrows(IllegalArgumentException.class,
                                     () -> providersView.lightSectionDetail(providerReader,"four",firstOffering,
                                             "MAPPING",row.evidenceId(),null,null,"en",correlation,
                                             new org.karabakom.persistence.ProviderReadBudget())).getMessage());
                          }
                        mappingAfter=mappingPage.next();
                    } while (mappingAfter!=null);
                    assertEquals(new java.util.HashSet<>(expectedMappings),
                            new java.util.HashSet<>(actualMappings));
                    assertEquals(expectedMappings.size(),actualMappings.size());
                    assertTrue(providersView.read(providerReader,null,Optional.of(Set.of(firstOffering)),false,false,
                            correlation,new org.karabakom.persistence.ProviderReadBudget()).providers().containsKey("four"));
                    var predecessorReader = runtimeSecurity.authenticate(issue(key,"predecessor","registry:read"),correlation);
                    var predecessor = providersView.read(predecessorReader,"four",Optional.empty(),false,false,
                            correlation,new org.karabakom.persistence.ProviderReadBudget()).providers().get("four");
                    assertEquals(List.of(firstOffering),predecessor.capabilities().stream()
                            .map(ProviderRegistry.Capability::offeringRevisionIri).toList());
                    try (var runtime = new org.karabakom.runtime.RuntimeRegistry(storage, runtimeSecurity,
                            installation.registrationAssignments(),
                            new org.karabakom.setup.RuntimePolicy(true,90,30,64,64,8,8,64,4096,60,30), registry)) {
                        var runtimeProvider = runtimeSecurity.authenticate(issue(key,"four","runtime:register runtime:heartbeat"),correlation);
                        var pins = new org.karabakom.runtime.RuntimeInstance("replica",composition,asset,
                                Set.of(firstOffering,nextOffering),Set.of());
                        var lease = runtime.register(runtimeProvider,pins,correlation);
                        var waiting = new java.util.concurrent.CountDownLatch(1);
                        try (var jobs = simulatedCapability(waiting,0)) {
                            var work = UUID.randomUUID();
                            assertTrue(jobs.submit(work,() -> true,deadline -> List.of(List.of(blockedGap())),
                                    answers -> fail()));
                            assertTrue(waiting.await(5,java.util.concurrent.TimeUnit.SECONDS));
                            long before = System.nanoTime();
                            assertEquals(lease.generation(),runtime.renew(runtimeProvider,"replica",lease.generation(),correlation).generation());
                            System.out.printf(Locale.ROOT,"D34JB renewMs=%.3f%n",(System.nanoTime()-before)/1e6);
                            assertTrue(jobs.active(work));
                        }
                        var facts = storage.publishedFacts(pins.revisions());
                        var eligible = Map.of(firstOffering,true,nextOffering,true);
                        assertTrue(runtime.observeProviderPins(facts,Map.of("four",Set.of(asset,firstOffering)),
                                eligible,new org.karabakom.persistence.ProviderReadBudget()).items().isEmpty());
                        var budget = new org.karabakom.persistence.ProviderReadBudget();
                        assertEquals(Map.of("four",org.karabakom.runtime.RuntimeRegistry.LeaseStatus.ACTIVE),
                                runtime.observeProviderPins(facts,Map.of("four",pins.revisions()),eligible,budget)
                                        .providerStatuses(budget));
                        var runtimeProviders = new ProviderRegistry(storage,
                                SemanticRegistry.fromStorage(runtimeSecurity,storage,installation.registrationAssignments()),
                                runtimeSecurity,installation.registrationAssignments(),runtime);
                        assertEquals(List.of("four"),runtimeProviders.lightProviderPage(providerReader,null,16,
                                "four",null,null,org.karabakom.runtime.RuntimeRegistry.LeaseStatus.ACTIVE,
                                null,correlation,new org.karabakom.persistence.ProviderReadBudget()).providerIds());
                        assertTrue(runtimeProviders.lightProviderPage(predecessorReader,null,16,"four",
                                null,null,org.karabakom.runtime.RuntimeRegistry.LeaseStatus.ACTIVE,
                                null,correlation,new org.karabakom.persistence.ProviderReadBudget())
                                .providerIds().isEmpty());
                        var observed = runtimeProviders.read(providerReader,"four",Optional.empty(),false,true,correlation,
                                new org.karabakom.persistence.ProviderReadBudget()).providers().get("four");
                        assertEquals(1,observed.instances().size());
                        assertEquals(org.karabakom.runtime.RuntimeRegistry.LeaseStatus.ACTIVE,observed.summary().leaseStatus());
                        var selectedInstances = runtimeProviders.projectSelectedInstances(providerReader,"four",
                                firstOffering,correlation,new org.karabakom.persistence.ProviderReadBudget(),
                                (view,metadata) -> view.providers().get("four").instances());
                        assertEquals(1,selectedInstances.size());
                        assertEquals(Set.of(firstOffering,nextOffering),
                                selectedInstances.getFirst().offeringRevisionIris());
                        var restrictedObservation = runtimeProviders.read(predecessorReader,"four",Optional.empty(),false,true,
                                correlation,new org.karabakom.persistence.ProviderReadBudget()).providers().get("four");
                        assertTrue(restrictedObservation.instances().isEmpty());
                        var restrictedSelected = runtimeProviders.projectSelectedInstances(predecessorReader,"four",
                                firstOffering,correlation,new org.karabakom.persistence.ProviderReadBudget(),
                                (view,metadata) -> view.providers().get("four").instances());
                        assertTrue(restrictedSelected.isEmpty());
                        runtime.register(runtimeProvider,new org.karabakom.runtime.RuntimeInstance("replica-2",
                                composition,asset,Set.of(firstOffering,nextOffering),Set.of()),correlation);
                        var firstPage=runtimeProviders.lightInstancePage(providerReader,"four",firstOffering,
                                null,1,null,null,correlation,new org.karabakom.persistence.ProviderReadBudget());
                        var manufacturingInstanceBudget = new org.karabakom.persistence.ProviderReadBudget();
                        for (int work = 0; work < 32_498; work++) manufacturingInstanceBudget.examine();
                        assertEquals(List.of("replica","replica-2"),runtimeProviders.lightInstancePage(
                                providerReader,"four",firstOffering,null,16,null,null,correlation,
                                manufacturingInstanceBudget).items().stream()
                                .map(org.karabakom.runtime.RuntimeRegistry.ProviderLease::instanceId).toList());
                        assertEquals(List.of("replica"),firstPage.items().stream()
                                .map(org.karabakom.runtime.RuntimeRegistry.ProviderLease::instanceId).toList());
                        assertNotNull(firstPage.items().getFirst().lastHeartbeatAt());
                        assertNotNull(firstPage.items().getFirst().expiresAt());
                        assertEquals("replica",firstPage.next());
                        var secondPage=runtimeProviders.lightInstancePage(providerReader,"four",firstOffering,
                                firstPage.next(),1,firstPage.epoch(),firstPage.snapshot(),correlation,
                                new org.karabakom.persistence.ProviderReadBudget());
                        assertEquals(List.of("replica-2"),secondPage.items().stream()
                                .map(org.karabakom.runtime.RuntimeRegistry.ProviderLease::instanceId).toList());
                        assertNull(secondPage.next());
                        assertTrue(runtimeProviders.lightInstancePage(predecessorReader,"four",firstOffering,
                                null,1,null,null,correlation,new org.karabakom.persistence.ProviderReadBudget())
                                .items().isEmpty());
                        runtime.register(runtimeProvider,new org.karabakom.runtime.RuntimeInstance("replica-3",
                                composition,asset,Set.of(firstOffering,nextOffering),Set.of()),correlation);
                        assertEquals("PROVIDER_RUNTIME_CHANGED",assertThrows(IllegalStateException.class,
                                () -> runtimeProviders.lightInstancePage(providerReader,"four",firstOffering,
                                        firstPage.next(),1,firstPage.epoch(),firstPage.snapshot(),correlation,
                                        new org.karabakom.persistence.ProviderReadBudget())).getMessage());
                        for (int replica=4;replica<=20;replica++)
                            runtime.register(runtimeProvider,new org.karabakom.runtime.RuntimeInstance(
                                    "replica-"+replica,composition,asset,Set.of(firstOffering,nextOffering),Set.of()),
                                    correlation);
                        var wideBudget=new org.karabakom.persistence.ProviderReadBudget();
                        var widePage=runtimeProviders.lightInstancePage(providerReader,"four",firstOffering,
                                null,16,null,null,correlation,wideBudget);
                        assertEquals(16,widePage.items().size());
                        assertNotNull(widePage.next());
                        assertTrue(wideBudget.examined()<10_000);
                        var finalPage=runtimeProviders.lightInstancePage(providerReader,"four",firstOffering,
                                widePage.next(),16,widePage.epoch(),widePage.snapshot(),correlation,
                                new org.karabakom.persistence.ProviderReadBudget());
                        assertEquals(4,finalPage.items().size());
                        assertNull(finalPage.next());
                        runtime.register(runtimeProvider,new org.karabakom.runtime.RuntimeInstance("zz-asset",
                                composition,asset,Set.of(),Set.of()),correlation);
                        var assetPage=runtimeProviders.lightInstancePage(predecessorReader,"four",null,
                                null,1,null,null,correlation,new org.karabakom.persistence.ProviderReadBudget());
                        assertEquals("zz-asset",assetPage.items().getFirst().instanceId());
                        assertTrue(assetPage.items().getFirst().offeringRevisionIris().isEmpty());
                        assertTrue(runtimeProviders.lightInstancePage(predecessorReader,"four",firstOffering,
                                null,1,null,null,correlation,new org.karabakom.persistence.ProviderReadBudget())
                                .items().isEmpty());
                        for (var status:org.karabakom.runtime.RuntimeRegistry.LeaseStatus.values())
                            for (String query:List.of("four","missing",""))
                                for (var origin:java.util.Arrays.asList(null,ProviderRegistry.Origin.NATIVE,ProviderRegistry.Origin.MCP)) {
                                    var criteria=new ProviderRegistry.SearchCriteria(query,ProviderRegistry.Visibility.CURRENT,
                                            origin,status,null,null,16);
                                    var expected=runtimeProviders.search(predecessorReader,criteria,correlation,
                                            new org.karabakom.persistence.ProviderReadBudget()).providers().keySet();
                                    var actual=runtimeProviders.lightProviderPage(predecessorReader,null,16,query,
                                            origin,null,status,null,correlation,new org.karabakom.persistence.ProviderReadBudget());
                                    assertEquals(List.copyOf(expected),actual.providerIds());
                                }
                    }
                    UUID beforeRejection = activeStore.get().current().id();
                    var activeDefinitions = Set.copyOf(activeStore.get().current().active());
                    var publications = new java.util.HashMap<UUID,UUID>();
                    for (UUID registration : registrations)
                        publications.put(registration,journal.latest(registration).orElseThrow().id());
                    var blocked = assertThrows(IllegalArgumentException.class, () -> registry.withdraw(operator,original,
                            "urn:fixture:four:offer1","dependency test",correlation));
                    assertEquals("REQUIRED_CURRENT_DEPENDENCY",blocked.getMessage());
                    assertEquals(beforeRejection,activeStore.get().current().id());
                    assertEquals(activeDefinitions,activeStore.get().current().active());
                    for (var entry : publications.entrySet())
                        assertEquals(entry.getValue(),journal.latest(entry.getKey()).orElseThrow().id());
                    assertThrows(SecurityException.class, () -> registry.withdraw(provider,id,
                            "urn:fixture:four:offer2","unauthorized",correlation));
                    var partial = whileQualifying(storage,id,() -> (RegistryJournal.Decision)registry.withdraw(
                            operator,id,"urn:fixture:four:offer2","retired",correlation));
                    var visible = providersView.read(providerReader,"four",Optional.empty(),true,false,
                            correlation,new org.karabakom.persistence.ProviderReadBudget()).providers().get("four");
                    assertEquals(ProviderRegistry.Visibility.CURRENT,visible.summary().publicationState());
                    assertEquals(partial.time(),visible.summary().lastUpdated());
                    assertEquals(List.of(firstOffering),visible.capabilities().stream()
                            .map(ProviderRegistry.Capability::offeringRevisionIri).toList());
                    var recovered = service.submit(provider,"1",composition,"next",description(domain,body),correlation);
                    assertFalse(recovered.created());
                    assertEquals(id,recovered.receipt().registrationId());
                    assertEquals("PUBLISHED",recovered.receipt().status());
                    var removed = (RegistryJournal.Decision)registry.withdraw(operator,original,"urn:fixture:four:offer1","retired",correlation);
                    assertEquals("WITHDRAWN",storage.providerPublicationEvents(original,
                            new org.karabakom.persistence.ProviderReadBudget()).getFirst().state());
                    assertEquals(List.of("PUBLISHED","WITHDRAWN"),storage.journalEffectsForRevision(firstOffering,
                            new org.karabakom.persistence.ProviderReadBudget()).stream()
                            .map(RegistryJournal.Decision::state).toList());
                    var retired = providersView.read(providerReader,"four",Optional.empty(),true,false,
                            correlation,new org.karabakom.persistence.ProviderReadBudget()).providers().get("four");
                    assertEquals(ProviderRegistry.Visibility.WITHDRAWN,retired.summary().publicationState());
                    for (var publication:superseded.anchors().values())
                        assertThrows(java.util.NoSuchElementException.class, () -> providersView.publicationValidation(
                                providerReader,"four",publication,correlation,
                                new org.karabakom.persistence.ProviderReadBudget()));
                    assertTrue(providersView.lightProviderPage(providerReader,null,16,"four",
                            null,correlation,new org.karabakom.persistence.ProviderReadBudget())
                            .providerIds().isEmpty());
                    assertEquals(List.of("four"),providersView.lightProviderPage(providerReader,null,16,"four",
                            null,null,null,ProviderRegistry.Visibility.WITHDRAWN,null,correlation,
                            new org.karabakom.persistence.ProviderReadBudget()).providerIds());
                    var withdrawnIdentity=providersView.lightProviderPage(providerReader,null,16,"four",
                            null,null,null,ProviderRegistry.Visibility.WITHDRAWN,null,correlation,
                            new org.karabakom.persistence.ProviderReadBudget()).identities().get("four");
                    assertEquals(removed.time(),withdrawnIdentity.lastUpdated());
                    for (var state:org.karabakom.runtime.RuntimeRegistry.LeaseStatus.values())
                        for (var origin:List.of(ProviderRegistry.Origin.NATIVE,ProviderRegistry.Origin.A2A)) {
                            var criteria=new ProviderRegistry.SearchCriteria("four",ProviderRegistry.Visibility.WITHDRAWN,
                                    origin,state,"UNCLASSIFIED",null,16);
                            var expected=providersView.search(providerReader,criteria,correlation,
                                    new org.karabakom.persistence.ProviderReadBudget()).providers().keySet();
                            assertEquals(List.copyOf(expected),providersView.lightProviderPage(providerReader,null,16,
                                    "four",origin,"UNCLASSIFIED",state,ProviderRegistry.Visibility.WITHDRAWN,
                                    null,correlation,new org.karabakom.persistence.ProviderReadBudget()).providerIds());
                        }
                    var withdrawnHistory=providersView.lightHistoryPage(providerReader,"four",null,16,
                            null,correlation,new org.karabakom.persistence.ProviderReadBudget());
                    assertTrue(withdrawnHistory.items().stream().anyMatch(item ->
                            firstOffering.equals(item.affectedReference())));
                    assertFalse(providersView.search(providerReader,
                            new ProviderRegistry.SearchCriteria("",ProviderRegistry.Visibility.CURRENT,
                                    null,null,null,null,16),correlation,
                            new org.karabakom.persistence.ProviderReadBudget()).providers().containsKey("four"));
                    assertEquals(retired.summary(),providersView.search(providerReader,
                            new ProviderRegistry.SearchCriteria("",ProviderRegistry.Visibility.WITHDRAWN,
                                    null,null,null,null,16),correlation,
                            new org.karabakom.persistence.ProviderReadBudget()).providers().get("four").summary());
                    assertEquals(removed.time(),retired.summary().lastUpdated());
                    assertTrue(retired.capabilities().isEmpty());
                    assertEquals(2,retired.history().stream().filter(event -> event.type().equals("WITHDRAWAL")).count());
                    snapshots.add(removed.snapshot());
                    String pinned = """
                            ex:offer3 a k:ResourceVersion ; k:isVersionOf ex:offer ; k:versionIdentifier "3" ;
                                k:supersedesVersion ex:offer1 ; c:providerDeclaration ex:role ; c:realizesCapability ex:cap ;
                                c:commitsToContractRevision ex:contract1 .
                            """;
                    assertThrows(IllegalArgumentException.class, () -> service.submit(provider,"1",composition,"broken",
                            description(domain,pinned.replace("supersedesVersion ex:offer1","supersedesVersion ex:missing")),correlation));
                    var later = service.submit(provider,"1",composition,"historical",description(domain,pinned),correlation).receipt().registrationId();
                    var plan = (RegistryJournal.Decision)registry.execute(operator,Operation.VALIDATE,later,null,correlation);
                    registry.execute(approver,Operation.APPROVE,later,plan.plan(),correlation);
                    registry.execute(operator,Operation.PUBLISH,later,plan.plan(),correlation);
                }
            }
        }
        var query = Files.readString(Path.of("../../libraries/karabakom-engine/src/test/resources/integration/provider-slots.rq"));
        try (var store = Tdb2KnowledgeStore.open(installation)) {
            assertEquals(1,store.current().references().size());
            assertEquals(List.of(new Tdb2KnowledgeStore.ActiveOffering("urn:fixture:four:offer","urn:fixture:four:offer3")),
                    ((Tdb2KnowledgeStore)store).activeProviderOfferings(Optional.of(Set.of("urn:fixture:four:offer")),
                            new org.karabakom.persistence.ProviderReadBudget()));
            providersRejectRevocationDuringRead((Tdb2KnowledgeStore)store,installation,key);
            var security = configuredVerifier(directory.resolve("karabakom.yaml"));
            var registry = SemanticRegistry.fromStorage(security,store,installation.registrationAssignments());
            String legacyOffering = "urn:fixture:one:offer1";
            assertTrue(((RegistryJournal)store).nativeOfferingRegistration(legacyOffering).isEmpty());
            assertTrue(registry.nativePublicationEligible(legacyOffering,store.current().id()));
            assertEquals(Map.of(legacyOffering,true),registry.publicationEligibilityBatch(
                    Set.of(legacyOffering),store.current().id(),System.nanoTime()+2_000_000_000L));
            var consumer = security.authenticate(issue(key,"search","discovery:read describe:read"),UUID.randomUUID());
            try (var runtime = new org.karabakom.runtime.RuntimeRegistry((PublishedMembership)store,security,
                    installation.registrationAssignments(),
                    new org.karabakom.setup.RuntimePolicy(true,90,30,16,16,8,8,64,4096,10,60))) {
                var discovery = new org.karabakom.discovery.DiscoveryService((PublishedDescription)store,security,runtime,
                        installation.registrationAssignments(),installation.discoveryPolicy().orElseThrow(),registry);
                var response = discovery.search(consumer,new org.karabakom.discovery.DiscoveryService.Request(
                        composition,"urn:fixture:one:cap",16,List.of(),List.of(),Set.of(),true,null,
                        new org.karabakom.discovery.UsageEligibility.Requirement(null,null),null,true),UUID.randomUUID());
                assertTrue(response.conditional().stream().anyMatch(candidate ->
                        candidate.offering().equals(legacyOffering)));
            }
            for (var entry : Map.of(snapshots.get(2),3,snapshots.get(3),4,snapshots.get(4),4,snapshots.get(5),3,store.current().id(),4).entrySet()) {
                try (var view = store.view(entry.getKey(),false);
                     var result = view.sparql().execute(query,org.karabakom.engine.query.QueryScope.semanticUnion(),
                             org.karabakom.engine.query.QueryOptions.defaults())) {
                    var rows = ((org.karabakom.engine.query.SelectQueryResult)result).rows();
                    assertEquals(entry.getValue().longValue(),rows.stream().map(row -> row.get("asset")).distinct().count());
                    var contracts = rows.stream().filter(row -> row.get("asset").getURI().equals("urn:fixture:four:app"))
                            .map(row -> row.get("contract").getURI()).collect(java.util.stream.Collectors.toSet());
                    var firstContract = "urn:fixture:four:contract1";
                    if (entry.getKey().equals(snapshots.get(4)))
                        assertEquals(Set.of(firstContract,"urn:fixture:four:contract2"),contracts);
                    else if (entry.getValue() == 4) assertEquals(Set.of(firstContract),contracts);
                    else assertTrue(contracts.isEmpty());
                }
            }
        }
    }

    private void providersRejectRevocationDuringRead(Tdb2KnowledgeStore store,Installation installation,RSAKey key)
            throws Exception {
        // Direct store opens skip server startup. Verify the provider index before unrestricted reads.
        assertTrue(store.backfillJournalEffects(256));
        var paused = new java.util.concurrent.CountDownLatch(1);
        var release = new java.util.concurrent.CountDownLatch(1);
        UUID controlled = UUID.randomUUID();
        var security = ResourceServer.open(directory.resolve("karabakom.yaml"),event -> {
            if (controlled.equals(event.correlation()) && event.operation() == Operation.READ
                    && "AUTHORIZED".equals(event.code()) && paused.getCount() != 0) {
                paused.countDown();
                try {
                    if (!release.await(1500,java.util.concurrent.TimeUnit.MILLISECONDS))
                        throw new AssertionError("Reader did not resume");
                } catch (InterruptedException cancelled) {
                    Thread.currentThread().interrupt();
                    throw new AssertionError(cancelled);
                }
            }
        });
        org.karabakom.registration.HumanAuthorizationBinding.bind(security,store);
        var caller = security.authenticate(issueHuman(key,"studio-web","provider-reader","registry:read"),UUID.randomUUID());
        var user = store.registerHuman(caller.issuer(),caller.subject(),null,null,Instant.now());
        var owners = installation.registrationAssignments();
        var scope = new TreeSet<String>();
        owners.forEach((iri,owner) -> { if ("four".equals(owner)) scope.add(iri); });
        var managed = new org.karabakom.persistence.HumanUser.ManagedJurisdiction(scope,Set.of(),Map.of(),false,
                null,null,Set.of());
        var allowed = new org.karabakom.persistence.HumanUser(user.id(),user.issuer(),user.subject(),null,null,false,
                Set.of("REGISTRY_OPERATOR"),Set.of(),Set.of(),Set.of(),Map.of(),false,null,null,Set.of(),
                user.registeredAt(),user.lastLoginAt(),Instant.now(),"fixture",1,managed);
        store.updateHuman(allowed,0);
        var providers = new ProviderRegistry(store,SemanticRegistry.fromStorage(security,store,owners),security,owners,null);
        // The pre-upgrade selection covers only four. Role access now covers the entire Registry.
        assertFalse(scope.isEmpty());
        assertEquals(Set.of("one","two","three","four"),providers.read(caller,null,Optional.empty(),false,false,
                UUID.randomUUID(),new org.karabakom.persistence.ProviderReadBudget()).providers().keySet());
        try (var executor = java.util.concurrent.Executors.newVirtualThreadPerTaskExecutor()) {
            var result = executor.submit(() -> providers.read(caller,"four",Optional.empty(),false,false,
                    controlled,new org.karabakom.persistence.ProviderReadBudget()));
            try {
                assertTrue(paused.await(1500,java.util.concurrent.TimeUnit.MILLISECONDS));
                var disabled = new org.karabakom.persistence.HumanUser(user.id(),user.issuer(),user.subject(),null,null,true,
                        allowed.roles(),Set.of(),Set.of(),Set.of(),Map.of(),false,null,null,Set.of(),
                        user.registeredAt(),user.lastLoginAt(),Instant.now(),"fixture",2,managed);
                store.updateHuman(disabled,1);
            } finally { release.countDown(); }
            var rejected = assertThrows(java.util.concurrent.ExecutionException.class,
                    () -> result.get(5,java.util.concurrent.TimeUnit.SECONDS));
            assertInstanceOf(SecurityException.class,rejected.getCause());
            assertEquals("RESOURCE_DENIED",rejected.getCause().getMessage());
        }
    }

    @Test void restartRechecksProviderAndPolicyBeforePublication() throws Exception {
        var key = testKey;
        Files.writeString(directory.resolve("keys.json"),new JWKSet(key.toPublicJWK()).toString());
        var yaml = directory.resolve("karabakom.yaml");
        Files.writeString(yaml,YAML);
        var installation = new Installation(directory);
        installation.apply();
        EnterpriseKnowledgeStore.Snapshot original;
        try (var store = Tdb2KnowledgeStore.create(installation)) { original = store.current(); }
        UUID id;
        String plan;
        UUID corr = UUID.randomUUID();
        String grants = "registry:read registry:approve registry:publish registry:validate";
        try (var service = RegistrationService.open(directory)) {
            var provider = service.authenticate(issue(key,"native","registration:submit"),corr);
            var caller = service.authenticate(issue(key,"reviewer",grants),corr);
            var registry = service.attach(SemanticRegistry::new);
            id = service.submit(provider,"1",original.metadata().composition(),"key",BODY.getBytes(StandardCharsets.UTF_8),corr)
                    .receipt().registrationId();
            plan = ((RegistryJournal.Decision)registry.execute(caller,Operation.VALIDATE,id,null,corr)).plan();
            registry.execute(caller,Operation.APPROVE,id,plan,corr);
        }
        for (String config : List.of(YAML.replace("principal: native, enabled: true","principal: native, enabled: false"),
                YAML.replace("principal: native,", "principal: remapped,"),
                YAML.replace("'urn:fixture:native:asset:v1': native,", ""),
                YAML.replace("'registry:reject'", "'registry:withdraw'"))) {
            Files.writeString(yaml,config);
            try (var service = RegistrationService.open(directory)) {
                var caller = service.authenticate(issue(key,"reviewer",grants),corr);
                var registry = service.attach(SemanticRegistry::new);
                assertThrows(RuntimeException.class, () -> registry.execute(caller,Operation.PUBLISH,id,plan,corr));
            }
            try (var store = Tdb2KnowledgeStore.open(installation)) {
                assertEquals(original.id(),store.current().id());
                assertEquals("APPROVED",((RegistryJournal)store).latest(id).orElseThrow().state());
            }
        }
    }

    @Test void tlsManagementUsesSeparateGrantsAndProtectsExistence() throws Exception {
        var password=directory.resolve("password");
        Files.writeString(password,UUID.randomUUID().toString());
        var serverKeys=directory.resolve("server.p12");
        var keytool=Path.of(System.getProperty("java.home"),"bin","keytool").toString();
        int generated=new ProcessBuilder(keytool,"-genkeypair","-alias","server","-keyalg","RSA","-keysize","2048",
                "-storetype","PKCS12","-keystore",serverKeys.toString(),"-storepass:file",password.toString(),
                "-dname","CN=localhost","-ext","SAN=dns:localhost","-validity","2")
                .redirectErrorStream(true).redirectOutput(directory.resolve("keytool.log").toFile()).start().waitFor();
        assertEquals(0,generated);
        var keys=java.security.KeyStore.getInstance(serverKeys.toFile(),Files.readString(password).toCharArray());
        var anchors=java.security.KeyStore.getInstance("PKCS12");
        anchors.load(null,null);
        anchors.setCertificateEntry("test-server",keys.getCertificate("server"));
        var trust=javax.net.ssl.TrustManagerFactory.getInstance(javax.net.ssl.TrustManagerFactory.getDefaultAlgorithm());
        trust.init(anchors);
        var tls=javax.net.ssl.SSLContext.getInstance("TLS");
        tls.init(null,trust.getTrustManagers(),null);
        var client = HttpClient.newBuilder().sslContext(tls).build();
        var key = testKey;
        Files.writeString(directory.resolve("keys.json"),new JWKSet(key.toPublicJWK()).toString());
        Files.writeString(directory.resolve("karabakom.yaml"),YAML.replace("  persistence:",
                "  administration: {version: 1, bootstrap: false, verifier-file: admin-verifier.json}\n  persistence:")
                .replace("      operators:", "      operators:\n        restricted: {permissions: ['registry:read'], resources: ['" + ASSET + "']}"));
        var installation = new Installation(directory);
        installation.apply();
        var administratorAcl = Files.getFileAttributeView(directory, java.nio.file.attribute.AclFileAttributeView.class);
        if (administratorAcl != null) {
            var ownerEntry = java.nio.file.attribute.AclEntry.newBuilder()
                    .setType(java.nio.file.attribute.AclEntryType.ALLOW)
                    .setPrincipal(administratorAcl.getOwner())
                    .setPermissions(java.nio.file.attribute.AclEntryPermission.values()).build();
            administratorAcl.setAcl(List.of(ownerEntry));
        }
        org.karabakom.setup.LocalAdministrator.recover(directory);
        String administratorSecret = org.karabakom.setup.LocalAdministrator.takeSecret(directory).strip();
        String composition;
        try (var store = Tdb2KnowledgeStore.create(installation)) { composition = store.current().metadata().composition(); }
        UUID id;
        try (var admission = RegistrationService.open(directory)) {
            var correlation = UUID.randomUUID();
            var provider = admission.authenticate(issue(key,"native","registration:submit"),correlation);
            id = admission.submit(provider,"1",composition,"test",BODY.getBytes(StandardCharsets.UTF_8),correlation).receipt().registrationId();
        }
        int port;
        try (var socket = new java.net.ServerSocket(0,1,java.net.InetAddress.getLoopbackAddress())) { port = socket.getLocalPort(); }
        var launch = new ProcessBuilder(Path.of(System.getProperty("java.home"),"bin","java").toString(),
                "-cp",System.getProperty("java.class.path"),RegistryHttpTestServer.class.getName(),directory.toString(),""+port,"https");
        launch.environment().put("KARABAKOM_TLS_BIND","127.0.0.1");
        launch.environment().put("KARABAKOM_TLS_KEYSTORE",serverKeys.toString());
        launch.environment().put("KARABAKOM_TLS_PASSWORD_FILE",password.toString());
        var process = launch.redirectErrorStream(true).redirectOutput(directory.resolve("registry-child.log").toFile()).start();
        try {
            var uri = URI.create("https://localhost:"+port+"/api/v1/registry/registrations");
            HttpResponse<String> denied = null;
            for (int attempt=0; attempt<300 && process.isAlive(); attempt++) {
                try {
                    denied = client.send(HttpRequest.newBuilder(uri).header("Authorization","Bearer invalid").build(),HttpResponse.BodyHandlers.ofString());
                    break;
                } catch (java.io.IOException starting) { Thread.sleep(100); }
            }
            assertNotNull(denied);
            assertEquals(401,denied.statusCode());
            var login = client.send(HttpRequest.newBuilder(URI.create("https://localhost:"+port+"/api/v1/admin/login"))
                    .header("Content-Type","text/plain").POST(HttpRequest.BodyPublishers.ofString(administratorSecret))
                    .build(),HttpResponse.BodyHandlers.ofString());
            assertEquals(200,login.statusCode());
            String administratorSession = com.google.gson.JsonParser.parseString(login.body())
                    .getAsJsonObject().get("session").getAsString();
            var administratorList = client.send(HttpRequest.newBuilder(uri)
                    .header("Authorization","Bearer "+administratorSession).build(),HttpResponse.BodyHandlers.ofString());
            assertEquals(200,administratorList.statusCode(),administratorList.body());
            assertTrue(administratorList.body().contains(id.toString()));
            var quality = HttpRequest.newBuilder(uri.resolve("providers/quality"))
                    .header("Authorization","Bearer "+administratorSession).header("Content-Type","application/json");
            var overview = client.send(quality.POST(HttpRequest.BodyPublishers.ofString("{}")).build(),
                    HttpResponse.BodyHandlers.ofString());
            assertEquals(200,overview.statusCode(),overview.body());
            var summary = com.google.gson.JsonParser.parseString(overview.body()).getAsJsonObject();
            assertFalse(summary.get("steward").getAsBoolean());
            assertTrue(summary.getAsJsonArray("scopes").isEmpty());
            assertEquals(403,client.send(quality.POST(HttpRequest.BodyPublishers.ofString("{\"filter\":\"groups\"}"))
                    .build(),HttpResponse.BodyHandlers.ofString()).statusCode());
            var editor = HttpRequest.newBuilder(uri.resolve("catalog"))
                    .header("Content-Type","application/json")
                    .POST(HttpRequest.BodyPublishers.ofString("{\"action\":\"list\"}"));
            var catalogPage = client.send(editor.setHeader("Authorization","Bearer "+administratorSession).build(),
                    HttpResponse.BodyHandlers.ofString());
            assertEquals(200,catalogPage.statusCode(),catalogPage.body());
            var projected = com.google.gson.JsonParser.parseString(catalogPage.body()).getAsJsonObject();
            assertTrue(projected.getAsJsonArray("collections").isEmpty());
            assertTrue(projected.getAsJsonArray("rows").size() <= 6);
            var administratorDetail = client.send(HttpRequest.newBuilder(URI.create(uri+"/"+id))
                    .header("Authorization","Bearer "+administratorSession).build(),HttpResponse.BodyHandlers.ofString());
            assertEquals(200,administratorDetail.statusCode(),administratorDetail.body());
            // Management access never establishes independent human review authority.
            for (var action : java.util.List.of("confirm","reject")) {
                var decision = new com.google.gson.JsonObject();
                decision.addProperty("qualificationRevision", UUID.randomUUID().toString());
                decision.addProperty("associationDigest", "a".repeat(64));
                if (action.equals("reject")) decision.addProperty("reason", "Review required");
                var forbidden = client.send(HttpRequest.newBuilder(URI.create(uri+"/"+id+"/"+action))
                        .header("Authorization","Bearer "+administratorSession)
                        .header("Content-Type","application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(decision.toString())).build(),
                        HttpResponse.BodyHandlers.ofString());
                assertEquals(403,forbidden.statusCode(),action);
            }
            var machineOnly = client.send(HttpRequest.newBuilder(URI.create("https://localhost:"+port+"/api/v1/registration-context"))
                    .header("Authorization","Bearer "+administratorSession).build(),HttpResponse.BodyHandlers.ofString());
            assertEquals(401,machineOnly.statusCode());
            var logout = client.send(HttpRequest.newBuilder(URI.create("https://localhost:"+port+"/api/v1/admin/logout"))
                    .header("Authorization","Bearer "+administratorSession)
                    .POST(HttpRequest.BodyPublishers.noBody()).build(),HttpResponse.BodyHandlers.ofString());
            assertEquals(204,logout.statusCode());
            var expiredAdministrator = client.send(HttpRequest.newBuilder(uri)
                    .header("Authorization","Bearer "+administratorSession).build(),HttpResponse.BodyHandlers.ofString());
            assertEquals(401,expiredAdministrator.statusCode());
            var restricted = issue(key,"restricted","registry:read");
            var hidden = client.send(editor.setHeader("Authorization","Bearer "+restricted).build(),
                    HttpResponse.BodyHandlers.ofString());
            assertEquals(200,hidden.statusCode(),hidden.body());
            var invisible = com.google.gson.JsonParser.parseString(hidden.body()).getAsJsonObject();
            assertTrue(invisible.getAsJsonArray("rows").isEmpty());
            assertTrue(invisible.getAsJsonArray("collections").isEmpty());
            var list = client.send(HttpRequest.newBuilder(uri).header("Authorization","Bearer "+restricted).build(),HttpResponse.BodyHandlers.ofString());
            assertEquals(200,list.statusCode());
            assertEquals("[]",list.body());
            var detail = URI.create(uri+"/"+id);
            var missing = client.send(HttpRequest.newBuilder(detail).header("Authorization","Bearer "+restricted).build(),HttpResponse.BodyHandlers.ofString());
            assertEquals(404,missing.statusCode());
            assertFalse(missing.body().contains(ASSET));
            var reader = issue(key,"reviewer","registry:read");
            var visible = client.send(HttpRequest.newBuilder(detail).header("Authorization","Bearer "+reader).build(),HttpResponse.BodyHandlers.ofString());
            assertEquals(200,visible.statusCode());
            assertTrue(visible.body().contains(ASSET));
            var forbidden = client.send(HttpRequest.newBuilder(URI.create(detail+"/publish")).header("Authorization","Bearer "+reader)
                    .POST(HttpRequest.BodyPublishers.noBody()).build(),HttpResponse.BodyHandlers.ofString());
            assertEquals(403,forbidden.statusCode());
            var manipulation = client.send(HttpRequest.newBuilder(URI.create(detail+"/state")).header("Authorization","Bearer "+reader)
                    .POST(HttpRequest.BodyPublishers.ofString("PUBLISHED")).build(),HttpResponse.BodyHandlers.ofString());
            assertEquals(404,manipulation.statusCode());
        } finally {
            process.destroy();
            if (!process.waitFor(15,java.util.concurrent.TimeUnit.SECONDS)) { process.destroyForcibly(); process.waitFor(); }
        }
    }

    @Test void equivalentDefinitionsInLegacyPacketProduceNoOp() throws Exception {
        var key = testKey;
        Files.writeString(directory.resolve("keys.json"),new JWKSet(key.toPublicJWK()).toString());
        Files.writeString(directory.resolve("karabakom.yaml"),YAML);
        var installation = new Installation(directory);
        installation.apply();
        EnterpriseKnowledgeStore.Snapshot published;
        var bytes = BODY.getBytes(StandardCharsets.UTF_8);
        try (var store = Tdb2KnowledgeStore.create(installation)) {
            var packet = org.apache.jena.rdf.model.ModelFactory.createDefaultModel();
            try {
                new SubmissionPolicy().parse(bytes,packet);
                String legacy = "urn:karabakom:enterprise:assertions:legacy";
                published = store.commit(store.current().id(),Map.of(legacy,packet),Set.of(legacy),Set.of()).snapshot();
            } finally { packet.close(); }
        }
        try (var service = RegistrationService.open(directory)) {
            var corr = UUID.randomUUID();
            var provider = service.authenticate(issue(key,"native","registration:submit"),corr);
            var caller = service.authenticate(issue(key,"reviewer","registry:validate registry:approve registry:publish"),corr);
            var registry = service.attach(SemanticRegistry::new);
            var id = service.submit(provider,"1",published.metadata().composition(),"legacy",bytes,corr).receipt().registrationId();
            var valid = (RegistryJournal.Decision)registry.execute(caller,Operation.VALIDATE,id,null,corr);
            registry.execute(caller,Operation.APPROVE,id,valid.plan(),corr);
            var noop = (RegistryJournal.Decision)registry.execute(caller,Operation.PUBLISH,id,valid.plan(),corr);
            assertEquals(published.id(),noop.snapshot());
        }
    }

    @Test void corruptRetainedBytesCannotEnterAPlan() throws Exception {
        var key = testKey;
        Files.writeString(directory.resolve("keys.json"),new JWKSet(key.toPublicJWK()).toString());
        Files.writeString(directory.resolve("karabakom.yaml"),YAML);
        var installation = new Installation(directory);
        installation.apply();
        UUID id;
        var corr = UUID.randomUUID();
        try (var store = Tdb2KnowledgeStore.create(installation)) {
            var head = store.current();
            var model = org.apache.jena.rdf.model.ModelFactory.createDefaultModel();
            try {
                byte[] original = BODY.getBytes(StandardCharsets.UTF_8);
                new SubmissionPolicy().parse(original,model);
                var packet = new RegistrationInbox.Packet("https://issuer.example","native","native","native","1",
                        head.metadata().composition(),"key","fixture","0".repeat(64),Base64.getEncoder().encodeToString(original),
                        corr,head.id());
                id = ((RegistrationInbox)store).admit(packet,model,() -> {}).pending().id();
            } finally { model.close(); }
        }
        try (var service = RegistrationService.open(directory)) {
            var registry = service.attach(SemanticRegistry::new);
            var caller = service.authenticate(issue(key,"reviewer","registry:validate"),corr);
            var failure = assertThrows(IllegalArgumentException.class, () -> registry.execute(caller,Operation.VALIDATE,id,null,corr));
            assertEquals("PAYLOAD_INTEGRITY",failure.getMessage());
        }
        try (var store = Tdb2KnowledgeStore.open(installation)) {
            var inspected = ((RegistryJournal)store).inspect(id);
            assertTrue(inspected.latest().isEmpty());
            assertEquals("PAYLOAD_INTEGRITY",inspected.recent().getFirst().evidence());
            assertTrue(store.current().active().isEmpty());
        }
    }

    @Test void incompatibleConcurrentPublicationsPreserveOneDefinition() throws Exception {
        var key = testKey;
        Files.writeString(directory.resolve("keys.json"),new JWKSet(key.toPublicJWK()).toString());
        Files.writeString(directory.resolve("karabakom.yaml"),YAML.replace("      human-operators:",
                "        application-publisher: {permissions: ['registry:publish'], resources: ['urn:fixture:native:asset','urn:fixture:native:asset:v1']}\n"
                        + "      human-operators:"));
        var installation = new Installation(directory);
        installation.apply();
        String composition;
        try (var store = Tdb2KnowledgeStore.create(installation)) { composition = store.current().metadata().composition(); }
        var correlation = UUID.randomUUID();
        try (var service = RegistrationService.open(directory)) {
            var human = service.authenticate(issueHuman(key,"reviewer","independent-reviewer",
                    "registry:read registry:approve"),correlation);
            var provider = service.authenticate(issue(key,"native","registration:submit"),correlation);
            var caller = service.authenticate(issue(key,"reviewer","registry:approve registry:publish registry:validate"),correlation);
            var registry = service.attach(SemanticRegistry::new);
            var plans = new ArrayList<RegistryJournal.Decision>();
            for (String label : List.of("first","second")) {
                var bytes = (BODY + quad(ASSET,"<http://www.w3.org/2000/01/rdf-schema#label>","\"" + label + "\"")).getBytes(StandardCharsets.UTF_8);
                var id = service.submit(provider,"1",composition,label,bytes,correlation).receipt().registrationId();
                var plan = (RegistryJournal.Decision)registry.execute(caller,Operation.VALIDATE,id,null,correlation);
                plans.add(plan);
            }
            try (var pool = java.util.concurrent.Executors.newFixedThreadPool(2)) {
                var futures = plans.stream().map(plan -> pool.submit(() -> {
                    try {
                        registry.execute(human,Operation.APPROVE,plan.registration(),plan.plan(),correlation);
                        return true;
                    } catch (IllegalArgumentException conflict) {
                        assertEquals("IMMUTABLE_REVISION_CONFLICT",conflict.getMessage());
                        return false;
                    }
                })).toList();
                assertNotEquals(futures.getFirst().get(),futures.getLast().get());
            }
        }
        try (var store = Tdb2KnowledgeStore.open(installation)) { assertEquals(2,store.snapshots().size()); }
    }

    private void run(boolean automatic, boolean configured) throws Exception {
        var key = testKey;
        Files.writeString(directory.resolve("keys.json"),new JWKSet(key.toPublicJWK()).toString());
        var yaml = directory.resolve("karabakom.yaml");
        String config = YAML.replace("resources: ['urn:fixture:native:asset','urn:fixture:native:asset:v1']",
                "resources: ['urn:fixture:native:asset','urn:fixture:native:asset:v1','urn:fixture:native:asset:v2']").replace("    assignments:", "    max-pending: " + (automatic ? 7 : 3) + "\n    assignments:");
        Files.writeString(yaml,config);
        var installation = new Installation(directory);
        installation.apply();
        String composition;
        try (var store = Tdb2KnowledgeStore.create(installation)) { composition = store.current().metadata().composition(); }
        if (configured) Files.writeString(yaml,config.replace("      operators:", "      automatic-application-v1: {enabled: " + automatic + ", provider: native, composition: '" +
                composition + "', resources: ['" + ASSET + "','" + REV + "']}\n      operators:"));
        var corr = UUID.randomUUID();
        UUID first;
        UUID second;
        String reviewed;
        var scope = "registry:read registry:approve registry:validate registry:publish registry:reject";
        try (var service = RegistrationService.open(directory)) {
            var provider = service.authenticate(issue(key,"native","registration:submit registration:read "+scope),corr);
            var caller = service.authenticate(issue(key,"reviewer",scope),corr);
            var registry = service.attach(SemanticRegistry::new);
            first = service.submit(provider,"1",composition,"first",BODY.getBytes(StandardCharsets.UTF_8),corr).receipt().registrationId();
            second = service.submit(provider,"1",composition,"second",BODY.getBytes(StandardCharsets.UTF_8),corr).receipt().registrationId();
            assertThrows(SecurityException.class, () -> registry.execute(provider,Operation.APPROVE,first,"x",corr));
            assertThrows(SecurityException.class, () -> registry.execute(provider,Operation.READ,null,null,corr));
            assertEquals(Set.of(first,second),new HashSet<>((List<?>)registry.execute(caller,Operation.READ,null,null,corr)));
            var rejected = service.submit(provider,"1",composition,"rejected",BODY.getBytes(StandardCharsets.UTF_8),corr).receipt().registrationId();
            registry.execute(caller,Operation.REJECT,rejected,null,corr);
            assertThrows(IllegalStateException.class, () -> registry.execute(caller,Operation.VALIDATE,rejected,null,corr));
            var check = (RegistryJournal.Decision)registry.execute(caller,Operation.VALIDATE,first,null,corr);
            var next = (RegistryJournal.Decision)registry.execute(caller,Operation.VALIDATE,second,null,corr);
            reviewed = check.plan();
            if (automatic) {
                assertEquals("system:automatic-application-v1",check.actor());
                var outsideScope = service.submit(provider,"1",composition,"outside-scope",
                        BODY.replace(REV,ASSET+":v2").getBytes(StandardCharsets.UTF_8),corr).receipt().registrationId();
                assertEquals("VALIDATED",((RegistryJournal.Decision)registry.execute(caller,Operation.VALIDATE,
                        outsideScope,null,corr)).state());
                var declaration = (BODY + quad(ASSET,TYPE,"<"+ROOT+"governance/GovernancePolicy>")).getBytes(StandardCharsets.UTF_8);
                var privileged = service.submit(provider,"1",composition,"policy",declaration,corr).receipt().registrationId();
                assertThrows(SecurityException.class, () -> registry.execute(caller,Operation.VALIDATE,privileged,null,corr));
                var review = (BODY + quad(ASSET,TYPE,"<"+ROOT+"mapping/ReviewOutcome>")).getBytes(StandardCharsets.UTF_8);
                var prohibited = assertThrows(IllegalArgumentException.class,
                        () -> service.submit(provider,"1",composition,"mapping",review,corr));
                assertEquals("PROHIBITED_ASSERTION",prohibited.getMessage());
                // Rejected intake consumes no receipt. Fill the remaining inbox slot
                // with a valid packet so the capacity assertion below still exercises the boundary.
                assertTrue(service.submit(provider,"1",composition,"after-denial",BODY.getBytes(StandardCharsets.UTF_8),corr).created());
                var extra = (BODY + quad(ASSET,"<http://www.w3.org/2000/01/rdf-schema#label>","\"other\"")).getBytes(StandardCharsets.UTF_8);
                var outside = service.submit(provider,"1",composition,"unclassified",extra,corr).receipt().registrationId();
                var decision = (RegistryJournal.Decision)registry.execute(caller,Operation.VALIDATE,outside,null,corr);
                assertEquals("VALIDATED",decision.state());
                assertThrows(SecurityException.class, () -> registry.execute(caller,Operation.APPROVE,outside,decision.plan(),corr));
                assertThrows(IllegalStateException.class, () -> registry.execute(caller,Operation.PUBLISH,outside,decision.plan(),corr));
            }
            else {
                assertThrows(IllegalStateException.class, () -> registry.execute(caller,Operation.PUBLISH,first,reviewed,corr));
                assertThrows(IllegalStateException.class, () -> registry.execute(caller,Operation.APPROVE,second,reviewed,corr));
                registry.execute(caller,Operation.APPROVE,first,reviewed,corr);
                registry.execute(caller,Operation.APPROVE,second,next.plan(),corr);
            }
            assertEquals("APPROVED",service.status(provider,first,corr).orElseThrow().status());
            assertEquals("APPROVED",service.submit(provider,"1",composition,"first",
                    BODY.getBytes(StandardCharsets.UTF_8),corr).receipt().status());
            Object published;
            try (var executor = java.util.concurrent.Executors.newFixedThreadPool(2)) {
                var one = executor.submit(() -> registry.execute(caller,Operation.PUBLISH,first,reviewed,corr));
                var two = executor.submit(() -> registry.execute(caller,Operation.PUBLISH,first,reviewed,corr));
                published = one.get();
                assertEquals(published,two.get());
            }
            assertEquals(published,registry.execute(caller,Operation.PUBLISH,first,reviewed,corr));
            assertThrows(IllegalStateException.class, () -> registry.execute(caller,Operation.PUBLISH,second,next.plan(),corr));
            var full = assertThrows(IllegalStateException.class, () -> service.submit(provider,"1",composition,
                    "capacity",BODY.getBytes(StandardCharsets.UTF_8),corr));
            assertEquals("INBOX_CAPACITY",full.getMessage());
            assertEquals("PUBLISHED",service.status(provider,first,corr).orElseThrow().status());
            assertEquals("PUBLISHED",service.submit(provider,"1",composition,"first",BODY.getBytes(StandardCharsets.UTF_8),corr).receipt().status());
        }
        try (var service = RegistrationService.open(directory)) {
            var caller = service.authenticate(issue(key,"reviewer",scope),corr);
            var registry = service.attach(SemanticRegistry::new);
            var last = (RegistryJournal.Decision)registry.execute(caller,Operation.PUBLISH,first,reviewed,corr);
            var valid = (RegistryJournal.Decision)registry.execute(caller,Operation.VALIDATE,second,null,corr);
            registry.execute(caller,Operation.APPROVE,second,valid.plan(),corr);
            var noop = (RegistryJournal.Decision)registry.execute(caller,Operation.PUBLISH,second,valid.plan(),corr);
            assertEquals(last.snapshot(),noop.snapshot());
        }
    }
}
