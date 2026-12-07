// SPDX-License-Identifier: Apache-2.0
package org.karabakom.integration;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.karabakom.persistence.ImportStorage;
import org.karabakom.persistence.Tdb2KnowledgeStore;
import org.karabakom.setup.Installation;
import static org.junit.jupiter.api.Assertions.*;
import static org.karabakom.integration.SemanticMappingManifest.*;

/** Experimental qualification boundary consuming real English-3 decisions and an independent
 * reusable semantic profile. It does not issue registry approvals or publish anything. */
class AutomaticQualificationFeasibilityTest {
    private static InstalledConceptIndex index;
    private static final String CROSS_BORDER = "https://gov.tesseract.academy/def/insurance#CrossBorderOperation";
    private static final String INSURANCE_EDITION = "urn:karabakom:graph:ontology:insurance";

    @BeforeAll static void install(@TempDir Path root) throws Exception {
        Files.writeString(root.resolve("karabakom.yaml"), """
                karabakom:
                  setup: {version: 1, ontologies: {insurance: {}}}
                  persistence: {version: 1, type: tdb2, directory: db}
                """);
        var installation = new Installation(root);
        installation.apply();
        try (var store = Tdb2KnowledgeStore.create(installation)) {
            index = new InstalledConceptIndex((ImportStorage) store, deadline());
        }
    }

    private static long deadline() { return System.nanoTime() + Duration.ofSeconds(30).toNanos(); }

    private static DeterministicMatching.Decision match(String name, String schema) {
        var schemas = new JsonObject();
        String key = "root#/components/schemas/" + name;
        schemas.add(key, JsonParser.parseString(schema));
        var contract = new JsonObject();
        contract.add("schemas", schemas);
        return DeterministicMatching.decide(index, contract,
                new Selector(Target.SCHEMA, List.of("schemas", key)), deadline(), new long[1]);
    }

    /** Steward-owned, edition-bound knowledge, deliberately independent of a provider identity. */
    private record Profile(String concept, String edition, String context, String input, String output,
                           String policy, boolean current) {}
    /** Authenticated technical declaration from one exact immutable source revision. */
    private record Offering(String protocol, String context, String input, String output,
                            String sourceRevision, String policy) {}
    private enum Verdict { QUALIFIED, ABSTAIN, REJECT }

    private static Verdict qualify(DeterministicMatching.Decision match, Profile governed, Offering source) {
        if (source.sourceRevision() == null || source.sourceRevision().isBlank()
                || !governed.current() || !governed.policy().equals(source.policy())) return Verdict.REJECT;
        if (match.outcome() != DeterministicMatching.Outcome.STRONG_EVIDENCE
                || match.proposals().size() != 1) return Verdict.ABSTAIN;
        var candidate = match.proposals().getFirst();
        if (!candidate.concept().equals(governed.concept()) || !candidate.edition().equals(governed.edition()))
            return Verdict.ABSTAIN;
        if (candidate.evidence().stream().anyMatch(e -> e.status()
                == DeterministicMatching.Status.CONTRADICTORY_EVIDENCE)) return Verdict.REJECT;
        if (!governed.context().equals(source.context()) || !governed.input().equals(source.input())
                || !governed.output().equals(source.output())) return Verdict.REJECT;
        return Verdict.QUALIFIED;
    }

    @Test void matcherAndReusableGovernedProfileHaveSeparateDecisions() {
        var match = match("CrossBorderOperation", """
                {"type":"object","properties":{"operationMode":{"type":"object"}}}
                """);
        assertEquals(DeterministicMatching.Outcome.STRONG_EVIDENCE, match.outcome());
        var candidate = match.proposals().getFirst();
        assertEquals(CROSS_BORDER, candidate.concept());
        assertEquals(INSURANCE_EDITION, candidate.edition());
        var governed = new Profile(CROSS_BORDER, INSURANCE_EDITION, "cross-border", "operation",
                "classification", "edition-1", true);
        var nativeOffer = new Offering("Native", "cross-border", "operation", "classification", "sha256:a", "edition-1");
        var mcpOffer = new Offering("MCP", "cross-border", "operation", "classification", "sha256:b", "edition-1");
        assertEquals(Verdict.QUALIFIED, qualify(match, governed, nativeOffer));
        assertEquals(Verdict.QUALIFIED, qualify(match, governed, mcpOffer));
        assertEquals(Verdict.REJECT, qualify(match, governed,
                new Offering("A2A", "domestic", "operation", "classification", "sha256:c", "edition-1")));
        assertEquals(Verdict.REJECT, qualify(match,
                new Profile(CROSS_BORDER, INSURANCE_EDITION, "cross-border", "operation",
                        "classification", "edition-1", false), nativeOffer));
        assertEquals(Verdict.REJECT, qualify(match, governed,
                new Offering("REST", "cross-border", "operation", "classification", "sha256:d", "edition-0")));
    }

    @Test void differentTechnicalNameCanStillMatchButNeedsGovernedContext() {
        var match = match("Opaque", """
                {"type":"object","description":"Cross-border operation conducted between jurisdictions.",
                 "properties":{"operationMode":{"type":"object"}}}
                """);
        var governed = new Profile(CROSS_BORDER, INSURANCE_EDITION, "cross-border", "operation",
                "classification", "edition-1", true);
        var source = new Offering("REST", "cross-border", "operation", "classification", "sha256:f", "edition-1");
        assertEquals(DeterministicMatching.Outcome.STRONG_EVIDENCE, match.outcome());
        assertEquals(Verdict.QUALIFIED, qualify(match, governed, source));
    }

    @Test void lexicalAndContradictoryMatcherOutputsCannotQualify() {
        var lexical = match("InsuranceUndertaking", """
                {"type":"object","title":"Insurance Undertaking","description":"Insurance undertaking record for audit."}
                """);
        var candidate = lexical.proposals().getFirst();
        var governed = new Profile(candidate.concept(), candidate.edition(), "insurance", "entity", "record", "edition-1", true);
        var source = new Offering("REST", "insurance", "entity", "record", "sha256:e", "edition-1");
        assertEquals(Verdict.ABSTAIN, qualify(lexical, governed, source));
        var contradiction = match("CrossBorderOperation", """
                {"type":"object","description":"Not a cross-border operation.",
                 "properties":{"operationMode":{"type":"string"}}}
                """);
        assertNotEquals(DeterministicMatching.Outcome.STRONG_EVIDENCE, contradiction.outcome());
        assertNotEquals(Verdict.QUALIFIED, qualify(contradiction, governed, source));
    }
}
