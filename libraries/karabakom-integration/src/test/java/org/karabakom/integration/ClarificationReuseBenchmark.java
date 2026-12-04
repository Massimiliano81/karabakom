// SPDX-License-Identifier: Apache-2.0
package org.karabakom.integration;

import com.google.gson.*;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.*;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.karabakom.persistence.*;
import org.karabakom.security.ResourceServer;
import org.karabakom.setup.Installation;
import static org.karabakom.integration.SemanticMappingManifest.*;

/**
 * Observes private workflow decisions under synthetic grants and records their exact inputs for
 * the external acceptance scorer. The business oracle supplies the steward's answer only after
 * the application has returned its question. Each target has its own immutable source.
 */
class ClarificationReuseBenchmark {
    @TempDir Path directory;
    private static final Gson JSON = new GsonBuilder().serializeNulls().setPrettyPrinting().create();

    private static UUID id(String text) {
        return UUID.nameUUIDFromBytes(text.getBytes(StandardCharsets.UTF_8));
    }

    private Path configure(String profile) throws Exception {
        String config = Files.readString(Path.of("../../config/security.example.yaml"))
                .replace("registration:submit", "integration:write").replace("registration:read", "integration:read");
        if (profile.equals("Combined")) {
            config = config.replace("setup: {version: 1}",
                    "setup: {version: 1, ontologies: {iof: {}, saref: {}, ssn: {}, insurance: {}, fibo: {}}}");
        } else if (!profile.equals("Native")) {
            config = Files.readString(Path.of("../../config", profile.toLowerCase(Locale.ROOT) + ".yaml"))
                    .stripTrailing() + "\n" + config.substring(config.indexOf("  security:"));
        }
        Path yaml = directory.resolve("karabakom.yaml");
        Files.writeString(yaml, config + "\n        outsider:\n          principal: outsider\n          enabled: true\n"
                + "          permissions: ['integration:read', 'integration:write']\n"
                + "          allowed-resource-namespaces: ['urn:fixture:outsider:']\n      consumers:\n"
                + "        native-client: {enabled: true, permissions: ['concepts:read'], resources: ['urn:fixture:native:read']}\n"
                + "        outsider: {enabled: true, permissions: ['concepts:read'], resources: ['urn:fixture:outsider:read']}\n"
                + "  persistence: {version: 1, type: tdb2, directory: db}\n");
        return yaml;
    }

    private static String disposition(Runnable operation) {
        try {
            operation.run();
            return "ACCEPTED";
        } catch (RuntimeException e) {
            return e.getClass().getSimpleName() + "/" + e.getMessage();
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"Native", "Banking", "Insurance", "Manufacturing", "Combined"})
    void observe(String profile) throws Exception {
        var rows = JsonParser.parseString(Files.readString(Path.of(
                "../../tests/semantic-matching/clarification-reuse/independent.json"))).getAsJsonArray();
        Path yaml = configure(profile);
        var installation = new Installation(directory);
        installation.apply();
        var key = new RSAKeyGenerator(2048).keyID("test").algorithm(JWSAlgorithm.RS256)
                .keyUse(KeyUse.SIGNATURE).generate();
        Files.writeString(directory.resolve("public-keys.json"), new JWKSet(key.toPublicJWK()).toString());
        var auth = ResourceServer.open(yaml, event -> {});
        String scope = "integration:write integration:read concepts:read";
        var owner = WorkspaceTest.actor(auth, key, "native-client", scope);
        var outsider = WorkspaceTest.actor(auth, key, "outsider", scope);
        var adapter = new OpenApiAdapter(true);

        for (boolean reopen : List.of(false, true)) {
            var observations = new JsonArray();
            try (var store = reopen ? Tdb2KnowledgeStore.open(installation) : Tdb2KnowledgeStore.create(installation)) {
                for (var item : rows) {
                    var row = item.getAsJsonObject();
                    if (!profile.equals(row.get("profile").getAsString())) continue;
                    String caseId = row.get("id").getAsString();
                    var out = new JsonObject();
                    observations.add(out);
                    out.addProperty("id", caseId);
                    var source = new ImportWorkspace.Source(id(caseId), "case-" + caseId,
                            new IntegrationAdapter.Format("openapi","application/json","3.2.0"), adapter.identity());
                    var ws = new ImportWorkspace((ImportStorage) store, auth,
                            List.of(new ImportWorkspace.Assignment("native", source)), List.of(adapter));
                    try {
                        ws.create(owner, source);
                        if (!reopen) {
                            var doc = JsonParser.parseString(OpenApiAdapterTest.fixture("3.2.0", caseId, "{}")).getAsJsonObject();
                            var components = new JsonObject();
                            components.add("schemas", row.get("schemas"));
                            doc.add("components", components);
                            var grant = new AcquisitionGrant(source, URI.create("https://fixture.test/doc"),
                                    Set.of(AcquisitionTest.fixtureAddress()), null, null);
                            try (var acq = new SecureAcquisition(ws, List.of(grant), SecureAcquisition.Limits.defaults(), e -> {})) {
                                var member = id(caseId + "-member");
                                var receipt = acq.supplied(owner, source.id(), member,
                                        JSON.toJson(doc).getBytes(StandardCharsets.UTF_8));
                                ws.submitAcquired(owner, source, null, id(caseId + "-draft"), "root",
                                        Map.of("root", member), Map.of("root", receipt));
                            }
                        }
                        String revision = ws.state(owner, source.id()).head();
                        var selector = JSON.fromJson(row.get("selector"), Selector.class);
                        long start = System.nanoTime();
                        var lookup = ApprovedMappingReuse.lookup(ws, owner, source.id(), revision, List.of(selector));
                        out.addProperty("lookupNanos", System.nanoTime() - start);
                        out.add("lookup", JSON.toJsonTree(lookup));
                        out.addProperty("knownSourceDenial", disposition(() ->
                                ApprovedMappingReuse.lookup(ws, outsider, source.id(), revision, List.of(selector))));
                        out.addProperty("absentSourceDenial", disposition(() ->
                                ApprovedMappingReuse.lookup(ws, outsider, id("absent"), revision, List.of(selector))));
                        start = System.nanoTime();
                        var q = ws.clarifications().request(owner, source.id(), revision, selector);
                        out.addProperty("requestNanos", System.nanoTime() - start);
                        out.add("question", JSON.toJsonTree(q));
                        var expected = row.getAsJsonObject("expected");
                        String action = expected.get("answer").getAsString();
                        var proposals = new ArrayList<>(q.decision().proposals());
                        proposals.addAll(q.additional());
                        var alternatives = expected.getAsJsonArray("acceptable");
                        String concept = null, edition = null;
                        if (action.startsWith("SELECT")) {
                            var pair = alternatives.get(action.contains("FIRST") ? 0 : alternatives.size()-1).getAsJsonObject();
                            boolean present = proposals.stream().anyMatch(p -> p.concept().equals(pair.get("concept").getAsString())
                                    && p.edition().equals(pair.get("edition").getAsString()));
                            action = present ? "SELECT" : "REJECT_ALL";
                            if (present) {
                                concept = pair.get("concept").getAsString();
                                edition = pair.get("edition").getAsString();
                            }
                        }
                        if (action.equals("REJECT_ALL") && proposals.isEmpty()) action = "LEAVE_UNRESOLVED";
                        var answer = new ClarificationService.Answer(ClarificationService.Choice.valueOf(action), concept, edition, null);
                        if (!reopen) {
                            out.addProperty("foreignAnswer", disposition(() -> ws.clarifications().submit(
                                    outsider, source.id(), q.id(), q.revision(), answer)));
                            out.addProperty("wrongRevision", disposition(() -> ws.clarifications().submit(
                                    owner, source.id(), q.id(), q.revision()+1, answer)));
                            out.addProperty("unverifiedSelection", disposition(() -> ws.clarifications().submit(
                                    owner, source.id(), q.id(), q.revision(),
                                    new ClarificationService.Answer(ClarificationService.Choice.SELECT,
                                            "urn:fixture:absent", "urn:fixture:absent-edition", null))));
                            out.addProperty("submission", disposition(() ->
                                    ws.clarifications().submit(owner, source.id(), q.id(), q.revision(), answer)));
                        }
                        var history = ws.clarifications().history(owner, source.id(), q.id());
                        out.add("history", JSON.toJsonTree(history));
                        if (!history.isEmpty() && history.getFirst().candidate() != null) {
                            var candidate = ws.mappings().read(owner, source.id(), history.getFirst().candidate(), 1);
                            out.add("candidate", JSON.toJsonTree(candidate.manifest()));
                            out.addProperty("origin", candidate.origin().name());
                        }
                        out.addProperty("replay", disposition(() ->
                                ws.clarifications().submit(owner, source.id(), q.id(), q.revision(), answer)));
                        out.addProperty("afterReplayCount", ws.clarifications().history(owner, source.id(), q.id()).size());
                        if (reopen && action.equals("SELECT")) {
                            out.addProperty("counterAnswer", disposition(() -> ws.clarifications().submit(owner, source.id(),
                                    q.id(), q.revision(), new ClarificationService.Answer(
                                            ClarificationService.Choice.REJECT_ALL, null, null, null))));
                            out.addProperty("conflict", ws.clarifications().conflicting(owner, source.id(), q.id()));
                            out.addProperty("afterConflictCount", ws.clarifications().history(owner, source.id(), q.id()).size());
                        }
                        out.add("lookupAfter", JSON.toJsonTree(ApprovedMappingReuse.lookup(ws, owner, source.id(),
                                revision, List.of(selector))));
                    } catch (RuntimeException exception) {
                        out.addProperty("failure", exception.getClass().getSimpleName() + "/" + exception.getMessage());
                    }
                }
            }
            Files.writeString(Path.of("target", "workflow-" + profile + (reopen ? "-reopen" : "") + ".json"),
                    JSON.toJson(observations));
        }
    }
}
