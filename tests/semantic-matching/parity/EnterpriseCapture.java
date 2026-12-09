// SPDX-License-Identifier: Apache-2.0
package org.karabakom.registry;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.Map;
import java.util.TreeSet;
import org.karabakom.persistence.EnterpriseKnowledgeStore;
import org.junit.jupiter.api.Test;
import org.karabakom.persistence.Tdb2KnowledgeStore;
import org.karabakom.security.ResourceServer;
import org.karabakom.setup.Installation;

/** Captures actual authorized catalog decisions for isolated parity execution. */
class EnterpriseCaptureTest {
    private static final String NS = "https://example.org/admission/";

    private static String token(RSAKey key, String client) throws Exception {
        var now = Instant.now();
        var jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256)
                .type(new JOSEObjectType("at+jwt")).keyID(key.getKeyID()).build(),
                new JWTClaimsSet.Builder().issuer("https://issuer.example").audience("test")
                        .subject(client).claim("client_id", client).claim("gty", "client_credentials")
                        .claim("scope", "registry:read registry:declaration")
                        .issueTime(Date.from(now)).expirationTime(Date.from(now.plusSeconds(600))).build());
        jwt.sign(new RSASSASigner(key));
        return jwt.serialize();
    }

    private static String description(int length) {
        String lead = "Governed account application records an active customer balance aB ";
        return lead + "aB".repeat((length - lead.length()) / 2)
                + ((length - lead.length()) % 2 == 0 ? "" : "a");
    }

    @Test void capture() throws Exception {
        if (Boolean.getBoolean("parity.history")) {
            captureHistory();
            return;
        }
        var root = Files.createTempDirectory("ar2-enterprise-");
        try {
            var key = new RSAKeyGenerator(2048).keyID("test").algorithm(JWSAlgorithm.RS256)
                    .keyUse(KeyUse.SIGNATURE).generate();
            Files.writeString(root.resolve("keys.json"), new JWKSet(key.toPublicJWK()).toString());
            Files.writeString(root.resolve("karabakom.yaml"), """
                    karabakom:
                      setup: {version: 1}
                      persistence: {version: 1, type: tdb2, directory: db}
                      security:
                        version: 1
                        authentication: {type: oauth2-jwt, issuer-uri: https://issuer.example, audience: test, principal-claim: client_id, jwks-file: keys.json}
                        authorization:
                          operators:
                            steward: {permissions: ['registry:read','registry:declaration'], resources: ['%s','urn:karabakom:catalog:standard-read']}
                            no-standard: {permissions: ['registry:read','registry:declaration'], resources: ['%s']}
                          providers: {}
                    """.formatted(EnterpriseSemanticCatalog.namespaceGrant(NS),
                    EnterpriseSemanticCatalog.namespaceGrant(NS)));
            var installation = new Installation(root);
            installation.apply();
            var security = ResourceServer.open(root.resolve("karabakom.yaml"));
            var correlation = UUID.randomUUID();
            var steward = security.authenticate(token(key, "steward"), correlation);
            var noStandard = security.authenticate(token(key, "no-standard"), correlation);
            var output = new JsonArray();
            var gson = new Gson();
            try (var store = Tdb2KnowledgeStore.create(installation)) {
                var snapshot = store.current().id();
                var assessment = new EnglishCatalogAssessment();
                for (var kind : List.of(EnterpriseSemanticCatalog.Kind.OWL_CLASS,
                        EnterpriseSemanticCatalog.Kind.SKOS_CONCEPT,
                        EnterpriseSemanticCatalog.Kind.CAPABILITY)) {
                    for (int length : List.of(511, 512, 513, 1024)) {
                        var definition = new EnterpriseSemanticCatalog.Definition(NS,
                                "AccountApplication", kind, "Customer account application",
                                description(length), null, null);
                        var result = assessment.assess(store, steward, security, snapshot,
                                definition, correlation);
                        if (!snapshot.equals(result.snapshot()))
                            throw new AssertionError("Assessment lost the local snapshot");
                        var row = new JsonObject();
                        row.addProperty("id", kind + "-" + length);
                        row.addProperty("localSnapshot", snapshot.toString());
                        row.add("assessment", gson.toJsonTree(result));
                        output.add(row);
                    }
                }
                var denied = new EnterpriseSemanticCatalog.Definition(NS, "DeniedAccount",
                        EnterpriseSemanticCatalog.Kind.OWL_CLASS, "Denied account",
                        "Account restricted by the missing standard vocabulary grant.", null, null);
                try {
                    assessment.assess(store, noStandard, security, snapshot, denied, correlation);
                    throw new AssertionError("Missing standard-read authorization was accepted");
                } catch (SecurityException expected) {
                    var row = new JsonObject();
                    row.addProperty("id", "missing-standard-read");
                    row.addProperty("outcome", "DENIED");
                    row.addProperty("localSnapshot", store.current().id().toString());
                    output.add(row);
                }
                var unavailable = new EnterpriseSemanticCatalog.Definition(NS,
                        "UnboundAccount", EnterpriseSemanticCatalog.Kind.OWL_CLASS,
                        "Unbound account", "An account with an unavailable formal parent.",
                        EnterpriseSemanticCatalog.Relation.SUBCLASS, NS + "MissingParent");
                var unavailableResult = assessment.assess(store, steward, security, snapshot,
                        unavailable, correlation);
                var unavailableRow = new JsonObject();
                unavailableRow.addProperty("id", "unavailable-relationship-target");
                unavailableRow.addProperty("localSnapshot", snapshot.toString());
                unavailableRow.add("assessment", gson.toJsonTree(unavailableResult));
                output.add(unavailableRow);
                try {
                    assessment.assess(store, steward, security, UUID.randomUUID(), denied, correlation);
                    throw new AssertionError("Stale expected snapshot was accepted");
                } catch (IllegalStateException expected) {
                    if (!"STALE_SNAPSHOT".equals(expected.getMessage())) throw expected;
                    var row = new JsonObject();
                    row.addProperty("id", "stale-expected-snapshot");
                    row.addProperty("outcome", expected.getMessage());
                    row.addProperty("localSnapshot", store.current().id().toString());
                    output.add(row);
                }
                if (!snapshot.equals(store.current().id()))
                    throw new AssertionError("Assessment changed catalog state");
            }
            Files.writeString(Path.of(System.getProperty("parity.output")), gson.toJson(output));
        } finally {
            try (var paths = Files.walk(root)) {
                paths.sorted(java.util.Comparator.reverseOrder()).forEach(path -> {
                    try { Files.deleteIfExists(path); } catch (Exception ignored) { }
                });
            }
        }
    }

    private static void state(JsonArray output, Gson gson, String id,
            EnterpriseKnowledgeStore store, String canonical, String revision,
            String outcome, Object assessment) {
        var snapshot = store.current();
        var row = new JsonObject();
        row.addProperty("id", id);
        row.addProperty("snapshot", snapshot.id().toString());
        if (snapshot.parent().isPresent()) row.addProperty("previous", snapshot.parent().orElseThrow().toString());
        row.add("active", gson.toJsonTree(new TreeSet<>(snapshot.active())));
        row.add("historical", gson.toJsonTree(new TreeSet<>(snapshot.references())));
        row.addProperty("composition", snapshot.metadata().composition());
        if (canonical != null) row.addProperty("canonical", canonical);
        if (revision != null) {
            row.addProperty("revision", revision);
            var model = store.definition(revision);
            try {
                var statements = model.listStatements().toList().stream()
                        .map(Object::toString).sorted().toList();
                var digest = java.security.MessageDigest.getInstance("SHA-256").digest(
                        String.join("\n", statements).getBytes(java.nio.charset.StandardCharsets.UTF_8));
                row.addProperty("revisionContent", java.util.HexFormat.of().formatHex(digest));
            } catch (java.security.NoSuchAlgorithmException impossible) {
                throw new IllegalStateException(impossible);
            } finally {
                model.close();
            }
        }
        row.addProperty("outcome", outcome);
        if (assessment != null) row.add("assessment", gson.toJsonTree(assessment));
        output.add(row);
    }

    private static EnterpriseKnowledgeStore.Commit admit(EnterpriseSemanticCatalog catalog,
            org.karabakom.security.ResourceServer.Principal actor, UUID expected,
            EnterpriseSemanticCatalog.Definition definition, UUID correlation) {
        return catalog.resolve(actor, expected, definition,
                new EnterpriseSemanticCatalog.Adjudication(
                        EnterpriseSemanticCatalog.MeaningDecision.ESTABLISHED_NEW_MEANING,
                        null, null, Set.of(),
                        "The steward affirms this definition as a distinct business meaning after comparison.",
                        new EnterpriseSemanticCatalog.NoveltyEvidence(expected, definition,
                                "Define " + definition.label() + " as a business meaning.",
                                "Produce the outcome described as " + definition.description(),
                                "Enterprise installation context for this governed namespace.",
                                "The described meaning has a distinct business scope and purpose.",
                                Set.of(), Set.of(), Set.of())), null, correlation).commit();
    }

    private static String controlled(EnterpriseKnowledgeStore store, String iri, String type,
            String label) throws Exception {
        String graph = "urn:karabakom:enterprise:vocabulary:v-" + java.util.HexFormat.of().formatHex(
                java.security.MessageDigest.getInstance("SHA-256").digest(
                        iri.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        var model = org.apache.jena.rdf.model.ModelFactory.createDefaultModel();
        try {
            model.createResource(iri).addProperty(org.apache.jena.vocabulary.RDF.type,
                    model.createResource(type)).addProperty(org.apache.jena.vocabulary.RDFS.label,
                    model.createLiteral(label, "en"));
            var active = new TreeSet<>(store.current().active());
            active.add(graph);
            store.commit(store.current().id(), Map.of(graph, model), active,
                    store.current().references());
            return graph;
        } finally { model.close(); }
    }

    private static void captureHistory() throws Exception {
        var root = Files.createTempDirectory("ar2-enterprise-history-");
        try {
            var key = new RSAKeyGenerator(2048).keyID("test").algorithm(JWSAlgorithm.RS256)
                    .keyUse(KeyUse.SIGNATURE).generate();
            Files.writeString(root.resolve("keys.json"), new JWKSet(key.toPublicJWK()).toString());
            String hiddenNs = "https://example.org/hidden/";
            Files.writeString(root.resolve("karabakom.yaml"), """
                    karabakom:
                      setup: {version: 1}
                      persistence: {version: 1, type: tdb2, directory: db}
                      security:
                        version: 1
                        authentication: {type: oauth2-jwt, issuer-uri: https://issuer.example, audience: test, principal-claim: client_id, jwks-file: keys.json}
                        authorization:
                          operators:
                            steward: {permissions: ['registry:read','registry:declaration'], resources: ['%s','urn:karabakom:catalog:standard-read']}
                            hidden: {permissions: ['registry:read','registry:declaration'], resources: ['%s','urn:karabakom:catalog:standard-read']}
                            outsider: {permissions: ['registry:read','registry:declaration'], resources: ['urn:other:namespace']}
                          providers: {}
                    """.formatted(EnterpriseSemanticCatalog.namespaceGrant(NS),
                    EnterpriseSemanticCatalog.namespaceGrant(hiddenNs)));
            var installation = new Installation(root);
            installation.apply();
            var security = ResourceServer.open(root.resolve("karabakom.yaml"));
            var correlation = UUID.randomUUID();
            var steward = security.authenticate(token(key, "steward"), correlation);
            var hidden = security.authenticate(token(key, "hidden"), correlation);
            var outsider = security.authenticate(token(key, "outsider"), correlation);
            var output = new JsonArray();
            var gson = new Gson();
            try (var store = Tdb2KnowledgeStore.create(installation)) {
                var catalog = new EnterpriseSemanticCatalog(store, security);
                var assessment = new EnglishCatalogAssessment();
                var capability = new EnterpriseSemanticCatalog.Definition(NS, "OrchestrateWork",
                        EnterpriseSemanticCatalog.Kind.CAPABILITY, "Orchestrate internal work",
                        "Coordinate a governed internal work sequence.", null, null);
                var probe = new EnterpriseSemanticCatalog.Definition(NS, "CoordinateWork",
                        EnterpriseSemanticCatalog.Kind.CAPABILITY, "Orchestrate internal work",
                        "Coordinate a governed internal work sequence.", null, null);
                state(output, gson, "initial", store, null, null, "INITIAL", null);
                var admitted = admit(catalog, steward, store.current().id(), capability, correlation);
                var first = catalog.find(steward, admitted.snapshot().id(), capability.iri(), correlation)
                        .orElseThrow().graph();
                state(output, gson, "admitted", store, capability.iri(), first,
                        "ESTABLISHED_NEW_MEANING", assessment.assess(store, steward, security,
                                store.current().id(), probe, correlation));
                var acceptedDecision = catalog.decisions(steward, NS, correlation).getLast();
                if (!"ESTABLISHED_NEW_MEANING".equals(acceptedDecision.outcome())
                        || !admitted.snapshot().id().equals(acceptedDecision.result())
                        || !first.equals(acceptedDecision.revision()))
                    throw new AssertionError("Governed admission record differs from committed state");
                output.get(1).getAsJsonObject().addProperty("governedDecision", acceptedDecision.outcome());
                var beforeRejection = store.current().id();
                int decisionsBeforeRejection = catalog.decisions(steward, NS, correlation).size();
                String rejection;
                try {
                    catalog.resolve(steward, beforeRejection, probe,
                            new EnterpriseSemanticCatalog.Adjudication(
                                    EnterpriseSemanticCatalog.MeaningDecision.ESTABLISHED_NEW_MEANING,
                                    null, null, Set.of(),
                                    "A steward assertion without affirmative meaning evidence is insufficient."),
                            null, correlation);
                    throw new AssertionError("Unsupported governed admission accepted");
                } catch (IllegalStateException expected) { rejection = expected.getMessage(); }
                if (!"AFFIRMATIVE_SEMANTIC_EVIDENCE_REQUIRED".equals(rejection)
                        || !beforeRejection.equals(store.current().id())
                        || decisionsBeforeRejection != catalog.decisions(steward, NS, correlation).size())
                    throw new AssertionError("Rejected governed admission changed catalog state");
                state(output, gson, "rejected", store, capability.iri(), first, rejection,
                        assessment.assess(store, steward, security, beforeRejection, probe, correlation));
                var alternative = new EnterpriseSemanticCatalog.Definition(NS, "AlternativeProbe",
                        EnterpriseSemanticCatalog.Kind.CAPABILITY, "Governed internal orchestration",
                        "Coordinate a governed internal work sequence.", null, null);
                var successorDefinition = new EnterpriseSemanticCatalog.Definition(NS, "OrchestrateWork",
                        EnterpriseSemanticCatalog.Kind.CAPABILITY, "Orchestrate internal work",
                        "Coordinate a governed internal work sequence.", null, null,
                        Set.of("Governed internal orchestration"), Set.of("Internal work coordination"), Set.of());
                var revised = catalog.revise(steward, beforeRejection, first, successorDefinition, correlation);
                var successor = catalog.find(steward, revised.snapshot().id(), capability.iri(), correlation)
                        .orElseThrow().graph();
                if (first.equals(successor) || !revised.snapshot().references().contains(first))
                    throw new AssertionError("Successor did not replace predecessor");
                var current = assessment.assess(store, steward, security, store.current().id(), probe, correlation);
                if (current.comparisons().stream().flatMap(c -> c.evaluated().stream())
                        .noneMatch(c -> c.iri().equals(capability.iri()) && c.revision().equals(successor))
                        || current.comparisons().stream().flatMap(c -> c.evaluated().stream())
                        .anyMatch(c -> c.revision().equals(first)))
                    throw new AssertionError("Revision matching did not select successor only");
                state(output, gson, "successor", store, capability.iri(), successor, "REVISED", current);
                state(output, gson, "alternative", store, capability.iri(), successor, "ASSESSED",
                        assessment.assess(store, steward, security, store.current().id(), alternative, correlation));
                var synonym = new EnterpriseSemanticCatalog.Definition(NS, "SynonymProbe",
                        EnterpriseSemanticCatalog.Kind.CAPABILITY, "Internal work coordination",
                        "Coordinate a governed internal work sequence.", null, null);
                var synonymResult = assessment.assess(store, steward, security,
                        store.current().id(), synonym, correlation);
                if (synonymResult.comparisons().stream().flatMap(c -> c.evaluated().stream())
                        .noneMatch(c -> c.iri().equals(capability.iri()) && c.revision().equals(successor)))
                    throw new AssertionError("Successor synonym was not matched");
                output.get(4).getAsJsonObject().add("synonymAssessment", gson.toJsonTree(synonymResult));
                var hiddenDefinition = new EnterpriseSemanticCatalog.Definition(hiddenNs, "HiddenDispatch",
                        EnterpriseSemanticCatalog.Kind.CAPABILITY, "Hidden factory dispatch",
                        "Coordinate a hidden factory work sequence.", null, null);
                admit(catalog, hidden, store.current().id(), hiddenDefinition, correlation);
                var hiddenProbe = new EnterpriseSemanticCatalog.Definition(NS, "DispatchProbe",
                        EnterpriseSemanticCatalog.Kind.CAPABILITY, "Hidden factory dispatch",
                        "Coordinate a hidden factory work sequence.", null, null);
                var hiddenAuthorizedProbe = new EnterpriseSemanticCatalog.Definition(hiddenNs, "DispatchProbe",
                        EnterpriseSemanticCatalog.Kind.CAPABILITY, "Hidden factory dispatch",
                        "Coordinate a hidden factory work sequence.", null, null);
                var restricted = assessment.assess(store, steward, security, store.current().id(), hiddenProbe, correlation);
                if (restricted.comparisons().stream().flatMap(c -> java.util.stream.Stream.of(
                        c.evaluated().stream(), c.candidates().stream(), c.contradictory().stream())
                        .flatMap(x -> x)).anyMatch(c -> c.iri().equals(hiddenDefinition.iri())))
                    throw new AssertionError("Restricted candidate leaked");
                state(output, gson, "restricted", store, capability.iri(), successor, "RESTRICTED", restricted);
                state(output, gson, "authorized-hidden", store, hiddenDefinition.iri(),
                        catalog.find(hidden, store.current().id(), hiddenDefinition.iri(), correlation)
                                .orElseThrow().graph(), "AUTHORIZED",
                        assessment.assess(store, hidden, security, store.current().id(), hiddenAuthorizedProbe, correlation));
                if (assessment.assess(store, hidden, security, store.current().id(), hiddenAuthorizedProbe, correlation)
                        .comparisons().stream().flatMap(c -> c.evaluated().stream())
                        .noneMatch(c -> c.iri().equals(hiddenDefinition.iri())))
                    throw new AssertionError("Authorized namespace was not matched");
                String denied;
                try {
                    assessment.assess(store, outsider, security, store.current().id(), hiddenAuthorizedProbe, correlation);
                    throw new AssertionError("Outsider assessment accepted");
                } catch (SecurityException expected) { denied = "DENIED"; }
                state(output, gson, "unauthorized", store, null, null, denied, null);
                // FINAL_EVALUATION_BEGIN
                long end = System.nanoTime() + java.time.Duration.ofSeconds(30).toNanos();
                var index = new org.karabakom.engine.matching.InstalledConceptIndex(
                        new org.karabakom.persistence.MatchingVocabularyAccess(
                                (org.karabakom.persistence.ImportStorage) store,
                                iri -> iri.startsWith(NS)), end);
                var evidence = new org.karabakom.engine.matching.TechnicalEvidence(
                        "zephyr lattice", "", "", "", "", "", "", "", "", "",
                        Map.of(), List.of(), false, false);
                var input = new org.karabakom.engine.matching.MatchingInput(
                        org.karabakom.engine.matching.MatchingInput.Category.CAPABILITY,
                        List.of("operations", "UnmatchedZephyr"), evidence);
                var evaluation = org.karabakom.engine.matching.DeterministicMatching.evaluate(
                        index, List.of(input), end);
                if (!store.current().id().equals(evaluation.vocabularySnapshot())
                        || !evaluation.decisions().getFirst().proposals().isEmpty()
                        || !evaluation.decisions().getFirst().rejected().isEmpty()
                        || evaluation.decisions().getFirst().outcome()
                                != org.karabakom.engine.matching.DeterministicMatching.Outcome.UNMATCHED)
                    throw new AssertionError("Neutral unmatched evaluation lost current vocabulary snapshot");
                output.get(7).getAsJsonObject().add("neutralEvaluation", gson.toJsonTree(evaluation));
                // FINAL_EVALUATION_END
                catalog.retire(steward, store.current().id(), capability.iri(), correlation);
                var retiredAssessment = assessment.assess(store, steward, security, store.current().id(), probe, correlation);
                if (retiredAssessment.comparisons().stream().flatMap(c -> c.evaluated().stream())
                        .anyMatch(c -> c.iri().equals(capability.iri())))
                    throw new AssertionError("Retired vocabulary remained visible");
                state(output, gson, "retired", store, capability.iri(), successor, "RETIRED", retiredAssessment);
                var unmatched = new EnterpriseSemanticCatalog.Definition(NS, "NoMatchingEnterpriseMeaning",
                        EnterpriseSemanticCatalog.Kind.CAPABILITY, "Unmatched zephyr lattice",
                        "An unrelated abstract process without matching enterprise vocabulary.", null, null);
                state(output, gson, "unmatched", store, null, null, "UNMATCHED",
                        assessment.assess(store, steward, security, store.current().id(), unmatched, correlation));
                var owl = new EnterpriseSemanticCatalog.Definition(NS, "EnterpriseApplication",
                        EnterpriseSemanticCatalog.Kind.OWL_CLASS, "Qzledgersmith",
                        "A distinctive enterprise application class.", null, null);
                var owlRevision = controlled(store, owl.iri(),
                        org.apache.jena.vocabulary.OWL.Class.getURI(), owl.label());
                var owlProbe = new EnterpriseSemanticCatalog.Definition(NS, "ApplicationProbe",
                        EnterpriseSemanticCatalog.Kind.OWL_CLASS, "Qzledgersmith",
                        "A distinctive enterprise application class.", null, null);
                var owlMatch = assessment.assess(store, steward, security, store.current().id(), owlProbe, correlation);
                if (owlMatch.comparisons().stream().flatMap(c -> c.evaluated().stream())
                        .noneMatch(c -> c.iri().equals(owl.iri()) && c.revision().equals(owlRevision)))
                    throw new AssertionError("Active OWL class was not matched");
                state(output, gson, "owl-active", store, owl.iri(), owlRevision, "CONTROLLED_FIXTURE", owlMatch);
                var skos = new EnterpriseSemanticCatalog.Definition(NS, "EnterpriseCategory",
                        EnterpriseSemanticCatalog.Kind.SKOS_CONCEPT, "Qztaxonomykind",
                        "A distinctive enterprise taxonomy category.", null, null);
                var skosRevision = controlled(store, skos.iri(),
                        "http://www.w3.org/2004/02/skos/core#Concept", skos.label());
                var skosProbe = new EnterpriseSemanticCatalog.Definition(NS, "CategoryProbe",
                        EnterpriseSemanticCatalog.Kind.SKOS_CONCEPT, "Qztaxonomykind",
                        "A distinctive enterprise taxonomy category.", null, null);
                var skosMatch = assessment.assess(store, steward, security, store.current().id(), skosProbe, correlation);
                if (skosMatch.comparisons().stream().flatMap(c -> c.evaluated().stream())
                        .noneMatch(c -> c.iri().equals(skos.iri()) && c.revision().equals(skosRevision)))
                    throw new AssertionError("Active SKOS concept was not matched");
                state(output, gson, "skos-active", store, skos.iri(), skosRevision, "CONTROLLED_FIXTURE", skosMatch);
                catalog.retire(steward, store.current().id(), owl.iri(), correlation);
                state(output, gson, "owl-retired", store, owl.iri(), owlRevision, "RETIRED",
                        assessment.assess(store, steward, security, store.current().id(), owlProbe, correlation));
                catalog.retire(steward, store.current().id(), skos.iri(), correlation);
                var withdrawn = assessment.assess(store, steward, security, store.current().id(), skosProbe, correlation);
                if (withdrawn.comparisons().stream().flatMap(c -> c.evaluated().stream())
                        .anyMatch(c -> c.iri().equals(owl.iri()) || c.iri().equals(skos.iri())))
                    throw new AssertionError("Withdrawn vocabulary remained visible");
                state(output, gson, "withdrawn", store, skos.iri(), skosRevision, "RETIRED", withdrawn);
            }
            Files.writeString(Path.of(System.getProperty("parity.output")), gson.toJson(output));
        } finally {
            try (var paths = Files.walk(root)) {
                paths.sorted(java.util.Comparator.reverseOrder()).forEach(path -> {
                    try { Files.deleteIfExists(path); } catch (Exception ignored) { }
                });
            }
        }
    }
}
