// SPDX-License-Identifier: Apache-2.0
package org.karabakom.registry;

import java.util.UUID;
import java.util.List;
import java.util.Set;
import org.karabakom.persistence.EnterpriseKnowledgeStore;
import org.karabakom.security.ResourceServer;

/** Trusted catalog admission port. Implementations compare the exact proposal against the
 * authorized current vocabulary and installed ontology using the installation's matcher. */
public interface CatalogSemanticAssessment {
    /** One actual English-3 observation, including its source and support status. */
    record Evidence(String code, String location, String value, int contribution,
            String family, String status, String origin) {}
    /** Exact active packet or installed ontology edition returned by English-3. */
    record Candidate(String iri, String revision, UUID vocabularySnapshot, String kind,
            List<String> types, List<String> parents, List<String> domains,
            List<String> ranges, List<String> properties, List<String> equivalents,
            String label, String description, Integer score,
            List<Evidence> evidence) {
        public Candidate {
            types = List.copyOf(types);
            parents = List.copyOf(parents);
            domains = List.copyOf(domains);
            ranges = List.copyOf(ranges);
            properties = List.copyOf(properties);
            equivalents = List.copyOf(equivalents);
            evidence = List.copyOf(evidence);
        }
    }
    /** One bounded comparison. Candidates and contradictory entries are the matcher's
     * displayed proposals, not the complete catalog. Evaluated entries retain retrieved
     * identities and revisions only; they have no proposal score or evidence. */
    record Comparison(String label, String disposition, String reason, List<Candidate> candidates,
            List<Candidate> contradictory, List<Candidate> evaluated,
            int omittedAlternatives, int omittedContradictory, boolean evaluationLimited) {
        public Comparison {
            candidates = List.copyOf(candidates);
            contradictory = List.copyOf(contradictory);
            evaluated = List.copyOf(evaluated);
        }
    }
    /** A detached result bound to the compared definition, actor scope and catalog head. */
    record Result(UUID snapshot, EnterpriseSemanticCatalog.Definition definition,
            ResourceServer.Principal actor, Outcome outcome, Set<String> authorizedGrants,
            List<Comparison> comparisons, int proposedLabels, boolean boundedSearch,
            String limitation) {
        public Result {
            authorizedGrants = Set.copyOf(authorizedGrants);
            comparisons = List.copyOf(comparisons);
        }
    }
    /** Conservative classification for catalog admission. */
    enum Outcome { UNMATCHED, COMPETING, INSUFFICIENT }
    /** Assess one proposal. A null result, error or incomplete comparison denies admission. */
    Result assess(EnterpriseKnowledgeStore store, ResourceServer.Principal actor,
            ResourceServer security, UUID snapshot, EnterpriseSemanticCatalog.Definition definition,
            UUID correlation);
}
