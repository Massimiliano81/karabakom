// SPDX-License-Identifier: Apache-2.0
package org.karabakom.integration;

import com.google.gson.*;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.*;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.Duration;
import java.util.*;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.karabakom.engine.explorer.OntologyLookup;
import org.karabakom.persistence.*;
import org.karabakom.security.ResourceServer;
import org.karabakom.setup.Installation;
import static org.junit.jupiter.api.Assertions.*;
import static org.karabakom.integration.SemanticMappingManifest.*;

/**
 * Exercises the frozen oracle through the private OpenAPI import and manifest-validation paths.
 * Each acceptable identity must resolve in its asserted edition and pass DENOTES validation for
 * the real normalized selector. Captures asserted annotations for independent rationale review.
 */
class OracleFeasibilityBenchmark {
    private static final Gson JSON = new GsonBuilder().setPrettyPrinting().create();
    @TempDir Path directory;

    private static UUID id(String text) {
        return UUID.nameUUIDFromBytes(text.getBytes(StandardCharsets.UTF_8));
    }

    private Path configure(String profile) throws Exception {
        String config = Files.readString(Path.of("../../config/security.example.yaml"))
                .replace("registration:submit", "integration:write")
                .replace("registration:read", "integration:read");
        if (profile.equals("Combined")) {
            config = config.replace("setup: {version: 1}",
                    "setup: {version: 1, ontologies: {iof: {}, saref: {}, ssn: {}, insurance: {}, fibo: {}}}");
        } else if (!profile.equals("Native")) {
            var pack = Files.readString(Path.of("../../config", profile.toLowerCase(Locale.ROOT) + ".yaml"));
            config = pack.stripTrailing() + "\n" + config.substring(config.indexOf("  security:"));
        }
        Path yaml = directory.resolve("karabakom.yaml");
        Files.writeString(yaml, config + "\n      consumers:\n"
                + "        native-client: {enabled: true, permissions: ['concepts:read'], resources: ['urn:fixture:native:read']}\n"
                + "  persistence: {version: 1, type: tdb2, directory: db}\n");
        return yaml;
    }

    @ParameterizedTest
    @ValueSource(strings = {"Native", "Banking", "Insurance", "Manufacturing", "Combined"})
    void verify(String profile) throws Exception {
        var fixture = Path.of(System.getProperty("oracle.fixture",
                "../../tests/semantic-matching/comparative/independent.json"));
        var rows = JsonParser.parseString(Files.readString(fixture)).getAsJsonArray();
        Path yaml = configure(profile);
        var installation = new Installation(directory);
        installation.apply();
        var key = new RSAKeyGenerator(2048).keyID("test").algorithm(JWSAlgorithm.RS256)
                .keyUse(KeyUse.SIGNATURE).generate();
        Files.writeString(directory.resolve("public-keys.json"), new JWKSet(key.toPublicJWK()).toString());
        var auth = ResourceServer.open(yaml, event -> {});
        var owner = WorkspaceTest.actor(auth, key, "native-client", "integration:write integration:read concepts:read");
        var adapter = new OpenApiAdapter(true);
        var source = new ImportWorkspace.Source(id(profile), "mapping-fixture",
                new IntegrationAdapter.Format("openapi", "application/json", "3.2.0"), adapter.identity());
        var evidence = new JsonArray();
        var errors = new ArrayList<String>();
        try (var store = Tdb2KnowledgeStore.create(installation)) {
            var storage = (ImportStorage) store;
            var ws = new ImportWorkspace(storage, auth, List.of(new ImportWorkspace.Assignment("native", source)),
                    List.of(adapter));
            ws.create(owner, source);
            var grant = new AcquisitionGrant(source, URI.create("https://fixture.test/doc"),
                    Set.of(AcquisitionTest.fixtureAddress()), null, null);
            try (var acq = new SecureAcquisition(ws, List.of(grant), SecureAcquisition.Limits.defaults(), event -> {})) {
                String head = null;
                for (var item : rows) {
                    var row = item.getAsJsonObject();
                    if (!profile.equals(row.get("profile").getAsString())) continue;
                    String caseId = row.get("id").getAsString();
                    var result = new JsonObject();
                    result.addProperty("id", caseId);
                    result.addProperty("profile", profile);
                    evidence.add(result);
                    try {
                        var doc = JsonParser.parseString(OpenApiAdapterTest.fixture("3.2.0", caseId, "{}")).getAsJsonObject();
                        var components = new JsonObject();
                        components.add("schemas", row.get("schemas"));
                        doc.add("components", components);
                        var member = id(caseId + "member");
                        var supplied = acq.supplied(owner, source.id(), member,
                                new Gson().toJson(doc).getBytes(StandardCharsets.UTF_8));
                        var draft = ws.submitAcquired(owner, source, head, id(caseId + "draft"), "root",
                                Map.of("root", member), Map.of("root", supplied));
                        head = draft.revision();
                        var selector = JSON.fromJson(row.get("selector"), Selector.class);
                        var contract = JsonParser.parseString(draft.result().candidate().contractJson());
                        var composition = store.current().metadata().composition();
                        result.addProperty("composition", composition);
                        result.addProperty("draft", head);
                        result.addProperty("content", draft.contentFingerprint());
                        result.add("importDiagnostics", JSON.toJsonTree(draft.result().diagnostics()));
                        var checked = new JsonArray();
                        result.add("identities", checked);
                        if ("UNSUPPORTED".equals(row.getAsJsonObject("expected").get("kind").getAsString())) {
                            var failure = assertThrows(OpenApiInput.Fault.class,
                                    () -> MappingTarget.resolve(contract, selector));
                            assertEquals("INVALID_SELECTOR", failure.getMessage());
                            result.addProperty("selectorRejection", failure.getMessage());
                            continue;
                        }
                        result.add("node", MappingTarget.resolve(contract, selector));
                        for (var expected : row.getAsJsonObject("expected").getAsJsonArray("acceptable")) {
                            var ref = expected.getAsJsonObject();
                            String concept = ref.get("concept").getAsString();
                            String edition = ref.get("edition").getAsString();
                            var entry = new Entry(id(caseId + edition + concept), selector, Meaning.DENOTES, concept, edition);
                            var manifest = new SemanticMappingManifest("1", id(entry.id() + "manifest"), 1,
                                    source.id(), head, draft.contentFingerprint(), composition, List.of(entry));
                            var candidate = ws.mappings().submit(owner, source.id(), "application/json", manifest.canonical());
                            assertEquals(manifest, candidate.manifest());
                            assertEquals(SemanticMappingService.Origin.MANIFEST, candidate.origin());
                            var lookup = storage.concepts(new OntologyLookup.Request(OntologyLookup.Mode.EXACT,
                                    concept, edition, null, null, 1, 0), Duration.ofSeconds(2));
                            assertEquals(composition, lookup.composition());
                            var installed = lookup.concepts().getFirst();
                            assertEquals(concept, installed.iri());
                            var pair = new JsonObject();
                            pair.addProperty("concept", concept);
                            pair.addProperty("edition", edition);
                            pair.add("types", JSON.toJsonTree(installed.types()));
                            pair.add("annotations", JSON.toJsonTree(installed.annotations()));
                            pair.addProperty("validatedManifest", candidate.fingerprint());
                            checked.add(pair);
                        }
                    } catch (RuntimeException | AssertionError failure) {
                        String code = failure instanceof ImportWorkspace.Rejected rejected
                                ? rejected.diagnostics().toString() : failure.toString();
                        result.addProperty("failure", code);
                        errors.add(caseId + " " + code);
                    }
                }
            }
        }
        Files.writeString(Path.of("target", "feasibility-" + profile + ".json"), JSON.toJson(evidence));
        assertTrue(errors.isEmpty(), errors.toString());
    }
}
