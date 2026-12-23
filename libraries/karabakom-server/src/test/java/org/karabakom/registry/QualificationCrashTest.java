// SPDX-License-Identifier: Apache-2.0
package org.karabakom.registry;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.nio.file.*;
import java.util.UUID;
import java.util.Set;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.karabakom.persistence.*;
import org.karabakom.registration.RegistrationService;
import org.karabakom.setup.Installation;
import static org.junit.jupiter.api.Assertions.*;

/** Abruptly halt a disposable JVM at the real TDB2 journal boundary. Only the
 * isolated child selects a checkpoint. The parent never runs an inference adapter. */
class QualificationCrashTest {
    private static String phase;
    private static Path receipt;

    static void checkpoint(String point) {
        if (point.equals(phase)) Runtime.getRuntime().halt(74);
    }

    static SemanticRegistry attach(RegistrationService service) {
        if (phase == null) return (SemanticRegistry)service.attach(SemanticRegistry::new);
        return (SemanticRegistry)service.attach((security, storage, owners) -> {
            var store = (Tdb2KnowledgeStore)storage;
            var journal = (RegistryJournal)Proxy.newProxyInstance(RegistryJournal.class.getClassLoader(),
                    new Class<?>[]{RegistryJournal.class}, (proxy, method, args) -> {
                boolean batch = method.getName().equals("recordOfferings");
                boolean proposal = (batch || method.getName().equals("advanceQualification"))
                        && args[0] != null && "PENDING_CONFIRMATION".equals(args[5]);
                if (proposal) {
                    checkpoint("before");
                    int callback = args.length - 1;
                    var verify = (Runnable)args[callback];
                    args[callback] = (Runnable)() -> {
                        verify.run();
                        checkpoint("during");
                    };
                }
                Object result;
                try { result = method.invoke(store,args); }
                catch (InvocationTargetException failed) { throw failed.getCause(); }
                if (batch && args[0] == null) {
                    Files.writeString(receipt,args[1].toString());
                    checkpoint("queued");
                }
                if (proposal) checkpoint("after");
                return result;
            });
            return new SemanticRegistry(security,store,store,journal,store,store,owners);
        });
    }

    /** Child entry point, using a fresh synthetic MCP registration in the JUnit directory. */
    public static void main(String[] args) throws Exception {
        var fixture = new RegistryTest();
        fixture.directory = Path.of(args[0]);
        phase = args[1];
        receipt = fixture.directory.resolve("receipt.txt");
        fixture.assistedRegistrationRestart("MCP");
        throw new AssertionError("Checkpoint not reached");
    }

    @ParameterizedTest
    @ValueSource(strings = {"queued","inference","response","before","during","after"})
    void restart(String point, @TempDir Path directory) throws Exception {
        recover(point,directory);
    }

    private UUID recover(String point, Path directory) throws Exception {
        var child = new ProcessBuilder(ProcessHandle.current().info().command().orElseThrow(), "-cp",
                System.getProperty("java.class.path"), getClass().getName(),directory.toString(),point)
                .inheritIO().start();
        try {
            assertTrue(child.waitFor(120,TimeUnit.SECONDS));
            assertEquals(74,child.exitValue());
        } finally {
            if (child.isAlive()) child.destroyForcibly().waitFor();
        }
        var id = UUID.fromString(Files.readString(directory.resolve("receipt.txt")));
        var installation = new Installation(directory);
        UUID recovered = null;
        RegistryJournal.OfferingPage recoveredPage = null;
        for (int i = 0; i < 2; i++) {
            try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
                var revision = store.qualification(id).orElseThrow();
                assertEquals(id,revision.registration());
                if (recovered != null) assertEquals(recovered,revision.id());
                recovered = revision.id();
                var page = store.offeringPage(id,null,0);
                assertEquals(id,page.registrationId());
                assertTrue(page.total() > 0);
                if (recoveredPage != null) assertEquals(recoveredPage,page);
                recoveredPage = page;
                assertTrue(store.latest(id).isEmpty());
                if (point.equals("after")) {
                    assertEquals("PENDING_CONFIRMATION",revision.state());
                    assertTrue(revision.evidence().contains(SemanticClassification.VERSION));
                } else {
                    assertEquals("EXCEPTION_TRIAGE",revision.state());
                    assertEquals(point.equals("queued") ? "QUEUED" : "DISPATCHED",
                            com.google.gson.JsonParser.parseString(revision.evidence())
                                    .getAsJsonObject().get("work").getAsString());
                }
            }
        }
        return id;
    }

    @ParameterizedTest
    @ValueSource(strings = {"resume","unavailable","revoked","changed","unknown","unknownChanged"})
    void queuedRecovery(String mode, @TempDir Path directory) throws Exception {
        var id = recover(mode.startsWith("unknown") ? "inference" : "queued",directory);
        var fixture = new RegistryTest();
        var key = new RSAKeyGenerator(2048).keyID("restart").algorithm(com.nimbusds.jose.JWSAlgorithm.RS256)
                .keyUse(com.nimbusds.jose.jwk.KeyUse.SIGNATURE).generate();
        Files.writeString(directory.resolve("keys.json"),new JWKSet(key.toPublicJWK()).toString());
        var installation = new Installation(directory);
        UUID before;
        try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
            before = store.current().id();
            if (mode.equals("changed") || mode.equals("unknownChanged")) {
                var verifier = org.karabakom.security.ResourceServer.open(directory.resolve("karabakom.yaml"));
                var actor = verifier.authenticate(fixture.issue(key,"steward","registry:read registry:declaration"),
                        UUID.randomUUID());
                var term = new EnterpriseSemanticCatalog.Definition("urn:fixture:work:","ParcelTracking",
                        EnterpriseSemanticCatalog.Kind.OWL_CLASS,"Parcel tracking","Physical consignment tracking.",null,null);
                new EnterpriseSemanticCatalog(store,verifier).resolve(actor,before,term,
                        new EnterpriseSemanticCatalog.Adjudication(
                                EnterpriseSemanticCatalog.MeaningDecision.ESTABLISHED_NEW_MEANING,null,null,Set.of(),
                                "Steward records a distinct logistics term.",
                                new EnterpriseSemanticCatalog.NoveltyEvidence(before,term,
                                        "Track parcel movement.","Locate a physical parcel.",
                                        "Outbound logistics.","Physical consignment tracking.",
                                        Set.of(),Set.of(),Set.of())),null,UUID.randomUUID());
                assertNotEquals(before,store.current().id());
            }
        }
        try (var service = RegistrationService.open(directory);
             var jobs = switch (mode) {
                 case "revoked" -> new SemanticJobs(SemanticClassification.Policy.OFF,
                         new SemanticClassification.Provider(UUID.randomUUID(),1,"local"),request -> fail());
                 case "unavailable" -> new SemanticJobs(
                         new SemanticClassification.Policy(true,true,false,1,10,30,512,1),
                         new SemanticClassification.Provider(UUID.randomUUID(),1,"local"),
                         request -> { throw new IllegalStateException("UNAVAILABLE"); });
                 default -> RegistryTest.simulatedCapability();
             }) {
            var actor = service.authenticate(fixture.issue(key,"external",
                    "registration:submit registration:read integration:write integration:read"),UUID.randomUUID());
            var registry = (SemanticRegistry)service.attach(SemanticRegistry::new);
            registry.isolatedAssistance(jobs);
            assertEquals("EXCEPTION_TRIAGE",registry.qualifyTechnical(actor,id,UUID.randomUUID()));
            long end = System.nanoTime()+TimeUnit.SECONDS.toNanos(30);
            while (jobs.active(id) && System.nanoTime()<end) Thread.sleep(10);
            assertFalse(jobs.active(id));
            if (Set.of("unknown","unknownChanged","unavailable").contains(mode)) {
                assertEquals("EXCEPTION_TRIAGE",registry.qualifyTechnical(actor,id,UUID.randomUUID()));
                assertFalse(jobs.active(id));
            }
            assertEquals(Set.of("revoked","unknown","unknownChanged").contains(mode) ? 0 : 1,jobs.metrics().calls());
        }
        try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
            var q = store.qualification(id).orElseThrow();
            assertEquals(store.current().id(),q.base());
            assertTrue(store.latest(id).isEmpty());
            assertTrue(store.confirmation(id).isEmpty());
            if (Set.of("unavailable","revoked","unknown","unknownChanged").contains(mode)) {
                assertEquals("EXCEPTION_TRIAGE",q.state());
                if (mode.startsWith("unknown")) {
                    var work = com.google.gson.JsonParser.parseString(q.evidence()).getAsJsonObject().get("work").getAsString();
                    assertTrue(Set.of("DISPATCHED","DELIVERY_UNKNOWN").contains(work));
                    var visible = new java.util.concurrent.atomic.AtomicBoolean(true);
                    var verifier = RegistryTest.configuredVerifier(directory.resolve("karabakom.yaml"),
                            () -> true,() -> true,visible::get);
                    var registry = SemanticRegistry.fromStorage(verifier,store,installation.registrationAssignments());
                    var reviewer = verifier.authenticate(fixture.issueHuman(key,"reviewer","independent-reviewer",
                            "registry:read"),UUID.randomUUID());
                    var filter = java.util.Map.of("queue","triage","origin","MCP");
                    var page = (java.util.Map<?,?>)registry.approvals(reviewer,filter,UUID.randomUUID(),new ProviderReadBudget());
                    var rows = (java.util.List<?>)page.get("items");
                    assertEquals(1,rows.size());
                    var row = (java.util.Map<?,?>)rows.getFirst();
                    assertEquals(id,row.get("registration"));
                    assertEquals(q.id(),row.get("qualificationRevision"));
                    assertEquals("DELIVERY_UNKNOWN",row.get("assistanceStatus"));
                    assertEquals(false,row.get("recoverable"));
                    var detail = java.util.Map.of("queue","triage","registration",id.toString(),
                            "qualificationRevision",q.id().toString());
                    var issues = (java.util.Map<?,?>)registry.approvals(reviewer,detail,UUID.randomUUID(),new ProviderReadBudget());
                    assertEquals(row.get("assistanceStatus"),issues.get("assistanceStatus"));
                    visible.set(false);
                    var denied = (java.util.Map<?,?>)registry.approvals(reviewer,filter,UUID.randomUUID(),new ProviderReadBudget());
                    assertEquals(java.util.List.of(),denied.get("items"));
                    assertThrows(SecurityException.class,() -> registry.approvals(reviewer,detail,
                            UUID.randomUUID(),new ProviderReadBudget()));
                }
                if (mode.equals("unavailable")) {
                    assertTrue(q.evidence().contains("INFRASTRUCTURE_FAILURE"));
                    assertTrue(q.evidence().contains("DELIVERY_UNKNOWN"));
                }
            } else assertEquals("PENDING_CONFIRMATION",q.state());
        }
    }
}
