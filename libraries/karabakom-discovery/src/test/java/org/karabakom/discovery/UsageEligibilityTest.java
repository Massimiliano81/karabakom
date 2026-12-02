// SPDX-License-Identifier: Apache-2.0
package org.karabakom.discovery;

import java.time.Instant;
import java.util.*;
import org.apache.jena.rdf.model.*;
import org.apache.jena.riot.*;
import org.junit.jupiter.api.Test;
import org.karabakom.persistence.PublishedDescription.Description;
import static org.junit.jupiter.api.Assertions.*;

/** Exercises purpose, visibility and half-open validity against the same fixed instant.
 * Policy tests construct already-authorized projections. They do not issue security grants. */
class UsageEligibilityTest {
    private static final String NS="urn:policy:";
    private static final String G="https://karabakom.org/karabakom/ontology/governance/";
    private static final Instant AT=Instant.parse("2026-12-01T00:00:00Z");
    private static final Set<String> GRANTS=Set.of(NS+"offer",NS+"use",NS+"review",NS+"office",NS+"loan",
            NS+"policy",NS+"v1",NS+"operations",NS+"main",NS+"read");

    @Test void declaredPurposeDoesNotGrantAuthorityOrDiscoveryAccess() {
        try (var description=description(Set.of())) {
            assertEquals(Compatibility.ESTABLISHED,decision(description,"loan",null).outcome());
            assertEquals(Compatibility.INCOMPATIBLE,decision(description,"marketing",null).outcome());
            assertEquals("USAGE_PURPOSE_REQUIRED",decision(description,null,null).code());
            assertEquals(Compatibility.INSUFFICIENT_EVIDENCE,decision(description,"loan","missing").outcome());
            assertEquals(Compatibility.ESTABLISHED,decision(description,"loan","review").outcome());
            description.model().getResource(NS+"review").addLiteral(description.model().getProperty(G+"validUntil"),AT.toString());
            assertEquals(Compatibility.INSUFFICIENT_EVIDENCE,decision(description,"loan","review").outcome());
            description.model().getResource(NS+"use").addProperty(description.model().getProperty(G+"organization"),
                    description.model().getResource(NS+"main"));
            assertEquals(Compatibility.INSUFFICIENT_EVIDENCE,decision(description,"loan",null).outcome());
            var request = new UsageEligibility.Requirement(NS+"loan",null);
            assertEquals(Compatibility.ESTABLISHED,UsageEligibility.evaluate(description,GRANTS,List.of(NS+"offer"),
                    request,AT,NS+"main",null).outcome());
            assertEquals(Compatibility.INCOMPATIBLE,UsageEligibility.evaluate(description,GRANTS,List.of(NS+"offer"),
                    request,AT,NS+"operations",null).outcome());
            description.model().getResource(NS+"use").addProperty(description.model().getProperty(G+"consumerCategory"),
                    description.model().getResource(NS+"operations"));
            assertEquals(Compatibility.INSUFFICIENT_EVIDENCE,UsageEligibility.evaluate(description,GRANTS,List.of(NS+"offer"),
                    request,AT,NS+"main",null).outcome());
            assertEquals(Compatibility.ESTABLISHED,UsageEligibility.evaluate(description,GRANTS,List.of(NS+"offer"),
                    request,AT,NS+"main",NS+"operations").outcome());
        }
    }

    @Test void usageEvidenceRetainsExactScopeAndDeclinesAnExpiredOrDifferentAudience() {
        try (var description=description(Set.of())) {
            var model=description.model();
            var use=model.getResource(NS+"use");
            use.addProperty(model.getProperty(G+"consumerCategory"),model.getResource(NS+"operations"));
            var request=new UsageEligibility.Requirement(NS+"loan",null,NS+"v1");
            var pins=List.of(NS+"offer");
            assertEquals("TRUSTED_CONSUMER_CATEGORY_MISSING",UsageEligibility.evaluate(description,GRANTS,pins,request,AT).code());
            assertEquals(Compatibility.INCOMPATIBLE,UsageEligibility.evaluate(description,GRANTS,pins,request,AT,null,NS+"office").outcome());
            var accepted=UsageEligibility.evaluate(description,GRANTS,pins,request,AT,null,NS+"operations").conditions().getFirst();
            assertEquals(NS+"offer",accepted.revision());
            assertNull(accepted.resource());
            assertEquals(NS+"operations",accepted.consumerCategory());
            assertEquals(NS+"v1",accepted.policyRevision());
            use.addLiteral(model.getProperty(G+"validUntil"),AT.toString());
            assertEquals(Compatibility.INSUFFICIENT_EVIDENCE,UsageEligibility.evaluate(description,GRANTS,pins,request,AT,null,NS+"operations").outcome());
        }
    }

    @Test void exactPolicyEditionMustBeEffectiveAtEvaluation() {
        try (var description=description(Set.of())) {
            var model=description.model();
            var edition=model.getResource(NS+"v1");
            String core="https://karabakom.org/karabakom/ontology/core/";
            edition.addLiteral(model.getProperty(core+"effectiveFrom"),AT.toString());
            var exact=new UsageEligibility.Requirement(NS+"loan",null,NS+"v1");
            var pins=List.of(NS+"offer");
            assertEquals(Compatibility.ESTABLISHED,UsageEligibility.evaluate(description,GRANTS,pins,exact,AT).outcome());
            var other=new UsageEligibility.Requirement(NS+"loan",null,NS+"other");
            assertEquals("USAGE_POLICY_EDITION_DIFFERS",UsageEligibility.evaluate(description,GRANTS,pins,other,AT).code());
            edition.addLiteral(model.getProperty(core+"effectiveUntil"),AT.plusSeconds(1).toString());
            assertEquals(Compatibility.INSUFFICIENT_EVIDENCE,
                    UsageEligibility.evaluate(description,GRANTS,pins,exact,AT.plusSeconds(1)).outcome());
        }
    }

    @Test void successorCannotInheritAPredecessorsAuthorityDeclaration() {
        try (var description=description(Set.of())) {
            var model=description.model();
            model.getResource(NS+"main").addProperty(model.getProperty(
                    "https://karabakom.org/karabakom/ontology/core/supersedesVersion"),model.getResource(NS+"offer"));
            var request=new UsageEligibility.Requirement(NS+"loan",NS+"review");
            assertEquals(Compatibility.INSUFFICIENT_EVIDENCE,
                    UsageEligibility.evaluate(description,GRANTS,List.of(NS+"main"),request,AT).outcome());
        }
    }

    @Test void declaredMaximumAgeDoesNotEstablishOperationalFreshness() {
        try (var description=description(Set.of())) {
            var model=description.model();
            var requirement=model.getResource(NS+"operations");
            requirement.addProperty(org.apache.jena.vocabulary.RDF.type,model.getResource(G+"FreshnessRequirement"))
                    .addProperty(model.getProperty(G+"aboutRevision"),model.getResource(NS+"offer"))
                    .addLiteral(model.getProperty(G+"maximumAgeSeconds"),300);
            assertEquals("OBSERVATION_FRESHNESS_UNESTABLISHED",decision(description,"loan",null).code());
        }
    }

    @Test void multipleDeclarationRolesCannotHideAPurposeRestriction() {
        try (var description=description(Set.of())) {
            var model=description.model();
            model.getResource(NS+"use").addProperty(org.apache.jena.vocabulary.RDF.type,model.getResource(G+"ResponsibilityAssignment"));
            assertEquals(Compatibility.UNSUPPORTED,decision(description,"marketing",null).outcome());
        }
    }

    @Test void independentEndorsementRequiresVisibleSupportAndUncontestedActor() {
        try (var description=description(Set.of())) {
            var model=description.model();
            var claim=model.getResource(NS+"review");
            var request=new UsageEligibility.Requirement(NS+"loan",null,NS+"v1",NS+"read",NS+"main",null,null);
            var grants=new HashSet<>(GRANTS);
            grants.add(NS+"second");
            var attested=new org.karabakom.registry.EffectiveAuthority.Result("AUTHORITY_ATTESTED",UUID.randomUUID(),
                    NS+"office",UUID.randomUUID());
            java.util.function.Supplier<UsageEligibility.Decision> evaluate=() -> UsageEligibility.evaluate(description,grants,
                    List.of(NS+"offer"),request,AT,null,null,id -> attested);
            assertEquals(Compatibility.INSUFFICIENT_EVIDENCE,evaluate.get().outcome());
            var evidence=model.createResource(NS+"operations",model.getResource(G+"EvidenceReference"));
            claim.addProperty(model.getProperty(G+"evidence"),evidence);
            assertEquals(attested.attestation(),evaluate.get().attestation().attestation());
            var competitor=model.getResource(NS+"second");
            for (var row : claim.listProperties().toList())
                competitor.addProperty(row.getPredicate(),row.getObject());
            competitor.removeAll(model.getProperty(G+"actor")).addProperty(model.getProperty(G+"actor"),model.getResource(NS+"main"));
            assertEquals("AUTHORITY_CONFLICT",evaluate.get().code());
            claim.addLiteral(model.getProperty(G+"validUntil"),AT.toString());
            assertEquals(Compatibility.INSUFFICIENT_EVIDENCE,evaluate.get().outcome());
        }
    }

    @Test void twoEditionsOfOnePolicyRequireAnExplicitResolution() {
        try (var description=description(Set.of())) {
            var model=description.model();
            String core="https://karabakom.org/karabakom/ontology/core/";
            model.createResource(NS+"v2",model.getResource(core+"ResourceVersion"))
                    .addProperty(model.getProperty(core+"isVersionOf"),model.getResource(NS+"policy"));
            var second=model.createResource(NS+"another",model.getResource(G+"UsageConstraint"));
            second.addProperty(model.getProperty(G+"aboutRevision"),model.getResource(NS+"offer"))
                    .addProperty(model.getProperty(G+"policyRevision"),model.getResource(NS+"v2"))
                    .addProperty(model.getProperty(G+"purpose"),model.getResource(NS+"loan"));
            var grants=new HashSet<>(GRANTS);
            grants.addAll(List.of(NS+"v2",NS+"another"));
            var result=UsageEligibility.evaluate(description,grants,List.of(NS+"offer"),
                    new UsageEligibility.Requirement(NS+"loan",null),AT);
            assertEquals("USAGE_POLICY_EDITION_CONFLICT",result.code());
        }
    }

    @Test void hiddenWithdrawalPreventsAnOtherwiseApplicableDeclaration() {
        try (var description=description(Set.of(NS+"review"))) {
            assertEquals(Compatibility.INSUFFICIENT_EVIDENCE,decision(description,"loan","review").outcome());
            assertTrue(decision(description,"loan","review").evidence().isEmpty());
        }
    }

    @Test void conflictingConditionsAtStableResourceScopeCannotEstablishEligibility() {
        try (var description=description(Set.of())) {
            var model=description.model();
            model.getResource(NS+"offer").addProperty(model.getProperty("https://karabakom.org/karabakom/ontology/core/isVersionOf"),
                    model.getResource(NS+"main"));
            var condition=model.getResource(NS+"operations");
            condition.addProperty(org.apache.jena.vocabulary.RDF.type,model.getResource(G+"UsageConstraint"))
                    .addProperty(model.getProperty(G+"aboutResource"),model.getResource(NS+"main"))
                    .addProperty(model.getProperty(G+"policyRevision"),model.getResource(NS+"v1"))
                    .addProperty(model.getProperty(G+"purpose"),model.getResource(NS+"office"));
            assertEquals(Compatibility.INCOMPATIBLE,decision(description,"loan",null).outcome());
            condition.removeAll(model.getProperty(G+"purpose")).addProperty(model.getProperty(G+"purpose"),model.getResource(NS+"loan"));
            assertEquals(Compatibility.ESTABLISHED,decision(description,"loan",null).outcome());
            condition.addProperty(model.getProperty(G+"classification"),model.getResource(NS+"office"));
            assertEquals(Compatibility.UNSUPPORTED,decision(description,"loan",null).outcome());
        }
    }

    @Test void withheldPolicyTargetDoesNotExposeEvidence() {
        try (var description=description(Set.of(NS+"offer"))) {
            var decision=decision(description,"loan",null);
            assertEquals(Compatibility.INSUFFICIENT_EVIDENCE,decision.outcome());
            assertTrue(decision.evidence().isEmpty());
            assertTrue(decision.providerAccess().isEmpty());
        }
    }

    private static UsageEligibility.Decision decision(Description description,String purpose,String authority) {
        return UsageEligibility.evaluate(description,GRANTS,List.of(NS+"offer"),new UsageEligibility.Requirement(
                purpose==null ? null : NS+purpose,authority==null ? null : NS+authority),AT);
    }

    private static Description description(Set<String> withheld) {
        var model=ModelFactory.createDefaultModel();
        RDFParser.fromString("""
                @prefix ex: <urn:policy:> .
                @prefix g: <https://karabakom.org/karabakom/ontology/governance/> .
                @prefix k: <https://karabakom.org/karabakom/ontology/core/> .
                ex:use a g:UsageConstraint ; g:aboutRevision ex:offer ; g:policyRevision ex:v1 ; g:purpose ex:loan .
                ex:policy a g:GovernancePolicy .
                ex:v1 a k:ResourceVersion ; k:isVersionOf ex:policy .
                ex:review a g:AuthorityAssertion ; g:aboutRevision ex:offer ; g:issuer ex:office ; g:actor ex:office ;
                    g:purpose ex:loan ; g:scope ex:main ; g:authorityRole ex:read ; g:policyRevision ex:v1 .
                """,Lang.TURTLE).parse(model);
        return new Description(UUID.randomUUID(),"qualification",model,ModelFactory.createDefaultModel(),withheld);
    }
}
