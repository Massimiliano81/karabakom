// SPDX-License-Identifier: Apache-2.0
package org.karabakom.discovery;

import java.time.*;
import java.util.*;
import org.apache.jena.rdf.model.*;
import org.apache.jena.vocabulary.RDF;
import org.karabakom.persistence.PublishedDescription.Description;

/** Evaluates purpose and locally attested consumer qualifiers in usage declarations on the candidate and its pinned resources.
 * The persistent projection separately records targets with invisible incoming declarations.
 * Those targets cannot establish eligibility. A private registry lookup can confirm an independent endorsement for
 * the requested purpose, role and scope. Governance grants neither Discovery nor invocation rights. This evaluator
 * has no mutable state and uses the one evaluation instant supplied by the caller. */
public final class UsageEligibility {
    private static final String G="https://karabakom.org/karabakom/ontology/governance/";
    private static final String K="https://karabakom.org/karabakom/ontology/core/";
    private UsageEligibility() {}

    /** An optional exact policy edition applies to every matching usage constraint. Authority selects a provider declaration. */
    public record Requirement(String purpose,String authority,String policyRevision,String role,String scope,String actor,String issuer) {
        /** Preserve callers selecting only purpose and declared authority. */
        public Requirement(String purpose,String authority) { this(purpose,authority,null); }
        /** Select the exact policy edition without requiring an independent authority. */
        public Requirement(String purpose,String authority,String policyRevision) { this(purpose,authority,policyRevision,null,null,null,null); }
        public Requirement {
            if ((role==null)!=(scope==null) || role!=null && purpose==null || role==null && (actor!=null || issuer!=null)) throw new IllegalArgumentException("INVALID_AUTHORITY_REQUIREMENT");
            for (String id : new String[]{purpose,authority,policyRevision,role,scope,actor,issuer})
                if (id!=null && (id.length()>512 || !id.matches("urn:[A-Za-z0-9:_-]+")))
                    throw new IllegalArgumentException("INVALID_REFERENCE");
        }
    }

    /** Evidence IDs come exclusively from the consumer's projection. */
    public record Decision(Compatibility outcome,String code,List<String> evidence,List<Access> providerAccess,
                           AuthorityEvidence attestation,List<Responsibility> responsibilities,List<UsageCondition> conditions) {
        /** Legacy decision without an independently authenticated endorsement. */
        public Decision(Compatibility outcome,String code,List<String> evidence,List<Access> providerAccess) {
            this(outcome,code,evidence,providerAccess,null,List.of(),List.of());
        }
        public Decision { evidence=List.copyOf(evidence); providerAccess=List.copyOf(providerAccess); responsibilities=List.copyOf(responsibilities); conditions=List.copyOf(conditions); }
        private Decision(Compatibility outcome,String code,List<String> evidence) { this(outcome,code,evidence,List.of()); }
    }
    /** Visible usage declaration and the exact policy and interval that qualified it.
     * Exactly one of resource and revision identifies the governed subject. */
    public record UsageCondition(String declaration,String resource,String revision,String purpose,String policyRevision,
                                 String organization,String consumerCategory,String validFrom,String validUntil,
                                 String effectiveFrom,String effectiveUntil) {}

    /** Authorized business context for a specific private endorsement at the captured head. */
    public record AuthorityEvidence(String status,UUID attestation,String issuer,UUID publication,String declaration,
                                    String actor,String role,String scope,String purpose,String policyRevision,
                                    String subject,String validFrom,String validUntil,List<String> supportingEvidence) {
        public AuthorityEvidence { supportingEvidence=List.copyOf(supportingEvidence); }
    }

    /** Visible duty declared by the provider for a single governed subject. */
    public record Responsibility(String declaration,String actor,String role,String scope,String subject) {}

    /** Declared provider authentication requirement. Invocation credentials are never included. */
    public record Access(String declaration,String scheme,String permission,String policyRevision) {
    }

    static Decision evaluate(Description description,Set<String> grants,Collection<String> pins,Requirement request,Instant at) {
        return evaluate(description,grants,pins,request,at,null,null);
    }

    static Decision evaluate(Description description,Set<String> grants,Collection<String> pins,Requirement request,
                             Instant at,String organization,String category) {
        return evaluate(description,grants,pins,request,at,organization,category,null);
    }

    static Decision evaluate(Description description,Set<String> grants,Collection<String> pins,Requirement request,
                             Instant at,String organization,String category,
                             java.util.function.Function<String,org.karabakom.registry.EffectiveAuthority.Result> lookup) {
        var model=description.model();
        AuthorityEvidence endorsement=null;
        String endorsedActor=null;
        var targets=new TreeSet<>(pins);
        var authorityTargets=new HashSet<>(pins);
        for (String id : pins) {
            for (var graph : List.of(model,description.references())) {
                String history=ContractCompatibility.single(graph.getResource(id),K+"isVersionOf");
                if (history!=null) authorityTargets.add(history);
            }
        }
        var queue=new ArrayDeque<>(targets);
        while (!queue.isEmpty()) {
            String id=queue.removeFirst();
            if (description.withheldPolicyTargets().contains(id)) return unknown();
            if (!grants.contains(id)) return unknown();
            for (var graph : List.of(model,description.references())) {
                for (var row : graph.getResource(id).listProperties().toList()) {
                    // A predecessor is history, not part of this candidate's operational content.
                    if (row.getPredicate().getURI().equals(K+"supersedesVersion") || !row.getObject().isURIResource()) continue;
                    String next=row.getResource().getURI();
                    if (next.startsWith("urn:") && targets.add(next)) queue.add(next);
                }
            }
        }
        var claims=new TreeSet<String>();
        for (String id : targets) for (String link : List.of("aboutResource","aboutRevision"))
            model.listSubjectsWithProperty(model.getProperty(G+link),model.getResource(id)).forEachRemaining(r -> claims.add(r.getURI()));
        var access=new ArrayList<Access>();
        var responsibilities=new ArrayList<Responsibility>();
        var conditions=new ArrayList<UsageCondition>();
        boolean usage=false, authority=false;
        var evidence=new TreeSet<String>();
        var editionsByPolicy=new HashMap<String,String>();
        for (String id : claims) {
            if (!grants.contains(id)) return unknown();
            var claim=model.getResource(id);
            // A declaration with two governance roles could otherwise enter the
            // informational branch while masking a mandatory usage constraint.
            var types=claim.listProperties(RDF.type).toList().stream().map(Statement::getObject)
                    .filter(RDFNode::isURIResource).map(node -> node.asResource().getURI())
                    .filter(type -> type.startsWith(G) && !type.equals(G+"GovernanceDeclaration")).distinct().toList();
            if (types.size()!=1) return new Decision(Compatibility.UNSUPPORTED,"GOVERNANCE_TYPE_UNSUPPORTED",List.of());
            if (types.getFirst().equals(G+"FreshnessRequirement"))
                return new Decision(Compatibility.INSUFFICIENT_EVIDENCE,"OBSERVATION_FRESHNESS_UNESTABLISHED",List.of(id));
            String revision=ContractCompatibility.single(claim,G+"aboutRevision");
            String resource=ContractCompatibility.single(claim,G+"aboutResource");
            if (claim.listProperties(model.getProperty(G+"aboutResource")).toList().size()
                    +claim.listProperties(model.getProperty(G+"aboutRevision")).toList().size()!=1
                    || (revision==null)==(resource==null)) return unknown();
            if (types.getFirst().equals(G+"ResponsibilityAssignment")) {
                String actor=ContractCompatibility.single(claim,G+"actor");
                String role=ContractCompatibility.single(claim,G+"responsibilityRole");
                String scope=ContractCompatibility.single(claim,G+"scope");
                if (actor!=null && role!=null && scope!=null && grants.containsAll(List.of(actor,role,scope)) && valid(claim,at))
                    responsibilities.add(new Responsibility(id,actor,role,scope,revision==null ? resource : revision));
                continue;
            }
            boolean requestedAuthority=id.equals(request.authority());
            boolean authorityClaim=claim.hasProperty(RDF.type,model.getResource(G+"AuthorityAssertion"));
            if (authorityClaim && !(revision!=null ? pins.contains(revision) : authorityTargets.contains(resource))) continue;
            boolean applicable=false;
            if (authorityClaim && request.role()!=null) {
                // Both the qualification and returned witness concern the same exact business purpose and scope.
                for (String p : List.of("authorityRole","scope","purpose","actor","issuer","policyRevision")) {
                    String value=ContractCompatibility.single(claim,G+p);
                    if (value==null || !grants.contains(value)) return unknown();
                }
                applicable=request.role().equals(ContractCompatibility.single(claim,G+"authorityRole"))
                        && request.scope().equals(ContractCompatibility.single(claim,G+"scope"))
                        && request.purpose().equals(ContractCompatibility.single(claim,G+"purpose"))
                        && (request.policyRevision()==null || request.policyRevision().equals(ContractCompatibility.single(claim,G+"policyRevision")));
            }
            if (authorityClaim && !requestedAuthority && !applicable) continue;
            if (description.withheldPolicyTargets().contains(id)) return unknown();
            if (claim.hasProperty(RDF.type,model.getResource(G+"AccessRequirement"))) {
                // Provider-side access is separate. Only a fully visible, named scheme can
                // be described; it never becomes a permission decision in this component.
                String scheme=ContractCompatibility.single(claim,G+"securityScheme");
                String permission=ContractCompatibility.single(claim,G+"requiredPermission");
                String policy=ContractCompatibility.single(claim,G+"policyRevision");
                if (scheme==null || permission==null || policy==null || !grants.containsAll(List.of(scheme,permission,policy))
                        || !policyEdition(model,policy,grants,at) || !valid(claim,at)) return unknown();
                access.add(new Access(id,scheme,permission,policy));
                continue;
            }
            boolean purposeCondition=claim.hasProperty(RDF.type,model.getResource(G+"UsageConstraint"));
            if (!purposeCondition && !((requestedAuthority || applicable) && authorityClaim))
                return new Decision(Compatibility.UNSUPPORTED,"GOVERNANCE_TYPE_UNSUPPORTED",List.of());
            if (!valid(claim,at)) {
                if (authorityClaim) {
                    String end=ContractCompatibility.single(claim,G+"validUntil");
                    try {
                        if (end!=null && !at.isBefore(Instant.parse(end)))
                            return new Decision(Compatibility.INSUFFICIENT_EVIDENCE,"AUTHORITY_EXPIRED",List.of(id));
                    } catch (DateTimeException malformed) {
                        // An unreadable bound supplies no end instant.
                    }
                }
                return new Decision(Compatibility.INSUFFICIENT_EVIDENCE,"DECLARATION_VALIDITY_UNESTABLISHED",List.of());
            }
            String purpose=ContractCompatibility.single(claim,G+"purpose");
            String policy=ContractCompatibility.single(claim,G+"policyRevision");
            if (purpose==null || !grants.contains(purpose) || policy==null || !grants.contains(policy)) return unknown();
            if (!policyEdition(model,policy,grants,at)) return unknown();
            if (request.purpose()==null) return new Decision(Compatibility.INSUFFICIENT_EVIDENCE,"USAGE_PURPOSE_REQUIRED",List.of());
            if (!purpose.equals(request.purpose())) return new Decision(Compatibility.INCOMPATIBLE,"USAGE_PURPOSE_DIFFERS",List.of(id));
            if (purposeCondition) {
                if (request.policyRevision()!=null && !request.policyRevision().equals(policy))
                    return new Decision(Compatibility.INCOMPATIBLE,"USAGE_POLICY_EDITION_DIFFERS",List.of(id));
                String history=ContractCompatibility.single(model.getResource(policy),K+"isVersionOf");
                String previous=editionsByPolicy.putIfAbsent(history,policy);
                if (previous!=null && !previous.equals(policy))
                    return new Decision(Compatibility.INSUFFICIENT_EVIDENCE,"USAGE_POLICY_EDITION_CONFLICT",List.of());
                evidence.add(policy);
                for (var row : claim.listProperties().toList()) {
                    String p=row.getPredicate().getURI();
                    if (p.equals(G+"organization") || p.equals(G+"consumerCategory")) {
                        String expected = ContractCompatibility.single(claim,p);
                        String actual = p.equals(G+"organization") ? organization : category;
                        if (expected==null || !row.getObject().isURIResource() || !grants.contains(expected))
                            return unknown();
                        if (actual==null)
                            return new Decision(Compatibility.INSUFFICIENT_EVIDENCE,p.equals(G+"organization")
                                    ? "TRUSTED_ORGANIZATION_MISSING" : "TRUSTED_CONSUMER_CATEGORY_MISSING",List.of(id));
                        if (!expected.equals(actual))
                            return new Decision(Compatibility.INCOMPATIBLE,"USAGE_CONSUMER_DIFFERS",List.of(id));
                    } else if (p.equals(G+"evidence")) {
                        if (!row.getObject().isURIResource()) return unknown();
                        var support=row.getResource();
                        if (!support.hasProperty(RDF.type,model.getResource(G+"EvidenceReference"))
                                || !grants.contains(support.getURI())) return unknown();
                        for (String link : List.of("issuer","representation")) {
                            var ref=support.getPropertyResourceValue(model.getProperty(G+link));
                            if (ref==null || !ref.isURIResource() || !grants.contains(ref.getURI())) return unknown();
                        }
                        if (ContractCompatibility.single(support,G+"observedAt")==null) return unknown();
                        evidence.add(support.getURI());
                    } else if (p.startsWith(G) && !Set.of("purpose","aboutRevision","aboutResource","policyRevision","validFrom","validUntil",
                            "issuer","declaredAt").contains(p.substring(G.length())))
                        return new Decision(Compatibility.UNSUPPORTED,"USAGE_QUALIFIER_UNSUPPORTED",List.of(id));
                }
                var edition=model.getResource(policy);
                conditions.add(new UsageCondition(id,resource,revision,purpose,policy,
                        ContractCompatibility.single(claim,G+"organization"),ContractCompatibility.single(claim,G+"consumerCategory"),
                        ContractCompatibility.single(claim,G+"validFrom"),ContractCompatibility.single(claim,G+"validUntil"),
                        ContractCompatibility.single(edition,K+"effectiveFrom"),ContractCompatibility.single(edition,K+"effectiveUntil")));
                usage=true;
            } else {
                if (model.contains(null,model.getProperty(G+"withdrawsAuthority"),claim))
                    return unknown();
                for (String p : List.of("actor","issuer","authorityRole","scope")) {
                    String object=ContractCompatibility.single(claim,G+p);
                    if (object==null || !grants.contains(object)) return unknown();
                }
                if (applicable) {
                    String actor=ContractCompatibility.single(claim,G+"actor");
                    if (request.actor()!=null && !request.actor().equals(actor))
                        return new Decision(Compatibility.INCOMPATIBLE,"AUTHORITY_ACTOR_DIFFERS",List.of(id));
                    if (endorsedActor!=null && !endorsedActor.equals(actor))
                        return new Decision(Compatibility.INSUFFICIENT_EVIDENCE,"AUTHORITY_CONFLICT",List.of());
                    endorsedActor=actor;
                    if (lookup==null || !claim.hasProperty(model.getProperty(G+"evidence"))) return unknown();
                    for (var link : claim.listProperties(model.getProperty(G+"evidence")).toList()) {
                        if (!link.getObject().isURIResource() || !grants.contains(link.getResource().getURI()) ||
                                !link.getResource().hasProperty(RDF.type,model.getResource(G+"EvidenceReference"))) return unknown();
                    }
                    var result=lookup.apply(id);
                    if (result.attestation()==null) return new Decision(Compatibility.INSUFFICIENT_EVIDENCE,result.status(),List.of(id));
                    var support=claim.listProperties(model.getProperty(G+"evidence")).toList().stream()
                            .map(row -> row.getResource().getURI()).sorted().toList();
                    endorsement=new AuthorityEvidence(result.status(),result.attestation(),result.issuer(),result.publication(),
                            id,actor,request.role(),request.scope(),purpose,policy,revision==null ? resource : revision,
                            ContractCompatibility.single(claim,G+"validFrom"),ContractCompatibility.single(claim,G+"validUntil"),support);
                    for (String p : List.of("actor","issuer","authorityRole","scope","purpose","policyRevision","aboutRevision","aboutResource","evidence"))
                        for (var row : claim.listProperties(model.getProperty(G+p)).toList()) {
                            if (!row.getObject().isURIResource() || !grants.contains(row.getResource().getURI())) return unknown();
                            evidence.add(row.getResource().getURI());
                        }
                }
                authority |= requestedAuthority;
            }
            evidence.add(id);
        }
        if (request.role()!=null && endorsement==null) return unknown();
        if ((request.purpose()!=null || request.policyRevision()!=null) && !usage || request.authority()!=null && !authority) return unknown();
        return new Decision(Compatibility.ESTABLISHED,usage ? "USAGE_PURPOSE_ESTABLISHED" : "NO_APPLICABLE_USAGE_CONDITION",List.copyOf(evidence),access,endorsement,responsibilities,conditions);
    }

    private static boolean policyEdition(Model model,String id,Set<String> grants,Instant at) {
        var edition=model.getResource(id);
        String stable=ContractCompatibility.single(edition,K+"isVersionOf");
        return within(edition,at,K+"effectiveFrom",K+"effectiveUntil") && stable!=null && grants.contains(stable) && edition.hasProperty(RDF.type,model.getResource(K+"ResourceVersion"))
                && model.getResource(stable).hasProperty(RDF.type,model.getResource(G+"GovernancePolicy"));
    }

    private static boolean valid(Resource claim,Instant at) {
        return within(claim,at,G+"validFrom",G+"validUntil");
    }

    private static boolean within(Resource claim,Instant at,String from,String until) {
        try {
            for (String p : List.of(from,until)) {
                if (!claim.hasProperty(claim.getModel().getProperty(p))) continue;
                String value=ContractCompatibility.single(claim,p);
                if (value==null) return false;
                Instant bound=Instant.parse(value);
                if (p.equals(from) ? at.isBefore(bound) : !at.isBefore(bound)) return false;
            }
            return true;
        } catch (DateTimeException malformed) { return false; }
    }

    private static Decision unknown() {
        return new Decision(Compatibility.INSUFFICIENT_EVIDENCE,"GOVERNANCE_EVIDENCE_UNESTABLISHED",List.of());
    }
}
