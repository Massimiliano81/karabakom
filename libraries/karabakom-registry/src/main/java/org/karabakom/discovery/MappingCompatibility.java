// SPDX-License-Identifier: Apache-2.0
package org.karabakom.discovery;

import java.util.*;
import java.util.function.Function;
import org.apache.jena.rdf.model.*;
import org.apache.jena.vocabulary.RDF;
import org.karabakom.registry.EffectiveMappingReviews.Approval;
import org.karabakom.discovery.ContractCompatibility.*;

/** Evaluates one explicitly directed correspondence between two identified semantic positions.
 * Each instance belongs to a single authorized search. Its detached definitions, review cache,
 * evaluation instant (captured by the lookup) and final head check share the request lifetime.
 * Only the registry can supply approval. Neither a provider-authored review nor graph reachability
 * supplies a witness. Selector identity and all applicable qualifications must independently agree. */
final class MappingCompatibility {
    private static final String ROOT="https://karabakom.org/karabakom/ontology/";
    private static final String M=ROOT+"mapping/", K=ROOT+"core/", C=ROOT+"capability/", D=ROOT+"data/";
    private final Model active, definitions;
    private final Set<String> grants, reviewRevisions;
    private final String purpose, organization, composition;
    private final UUID head;
    private final Function<List<String>,Optional<Approval>> lookup;
    private final Map<List<String>,Optional<Approval>> approvals=new HashMap<>();

    MappingCompatibility(Model active,Model definitions,Set<String> grants,Set<String> reviewRevisions,String purpose,String organization,
            String composition,UUID head,Function<List<String>,Optional<Approval>> lookup) {
        this.active=active;
        this.definitions=definitions;
        this.grants=grants;
        this.reviewRevisions=reviewRevisions;
        this.purpose=purpose;
        this.organization=organization;
        this.composition=composition;
        this.head=head;
        this.lookup=lookup;
    }

    record Observation(Compatibility outcome,String code,MappingWitness witness) {}
    private static Observation unknown() {
        return new Observation(Compatibility.INSUFFICIENT_EVIDENCE,"MAPPING_EVIDENCE_UNESTABLISHED",null);
    }

    /** Resolve at most one alternative before the candidate join, so unrelated offerings
     * cannot consume the capability request's scan budget. Direct identity remains eligible. */
    MappingWitness capability(MappingPin pin,String requested) {
        if (!reviewRevisions.contains(pin.revision()) || !grants.contains(pin.revision())) return null;
        var source=selector(iri(active.getResource(pin.revision()),M+"source"));
        if (source==null || source.value().equals(requested)) return null;
        return match(pin,"CAPABILITY",requested,source.value(),null,null,null).witness();
    }

    Observation match(MappingPin pin,String position,String requested,String offered,Resource slot,String contract,Field field) {
        if (!reviewRevisions.contains(pin.revision()) || requested==null || offered==null || !grants.containsAll(List.of(pin.revision(),pin.context(),requested,offered)))
            return unknown();
        Resource revision=active.getResource(pin.revision());
        String stable=iri(revision,K+"isVersionOf"), context=iri(revision,M+"context");
        if (!type(revision,M+"MappingRevision") || stable==null || !grants.contains(stable)
                || !type(active.getResource(stable),M+"SemanticMapping") || !pin.context().equals(context)) return unknown();
        var qualification=active.getResource(context);
        if (!applicable(qualification,field,slot)) return unknown();
        String relation=iri(revision,M+"relation");
        if (relation==null) return unknown();
        var source=selector(iri(revision,M+"source"));
        var target=selector(iri(revision,M+"target"));
        if (source==null || target==null || !validPosition(source,position) || !validPosition(target,position)) return unknown();
        boolean input=position.equals("INPUT");
        var consumer=input ? source : target;
        var provider=input ? target : source;
        if (position.equals("CAPABILITY") && (!type(active.getResource(requested),C+"Capability")
                || !type(active.getResource(offered),C+"Capability"))) return unknown();
        if (!consumer.value().equals(requested) || !Objects.equals(consumer.ownerRevision(),pin.ownerRevision())
                || !Objects.equals(consumer.role(),pin.endpointRole())
                || !consumer.kind().equals(Objects.requireNonNullElse(pin.selectorKind(),"designation"))) return unknown();
        if (!matchesProvider(provider,offered,slot,contract,field)) return unknown();
        if (!(M+"EXACT").equals(relation))
            return new Observation(Compatibility.UNSUPPORTED,"MAPPING_RELATION_UNSUPPORTED",null);
        var key=List.of(pin.revision(),context);
        if (!approvals.containsKey(key) && approvals.size()>=16) throw new IllegalStateException("DISCOVERY_LIMIT");
        var approved=approvals.computeIfAbsent(key,lookup);
        if (approved.isEmpty()) return unknown();
        var a=approved.get();
        if (!head.equals(a.snapshot())) throw new IllegalStateException("STALE_SNAPSHOT");
        if (!composition.equals(a.composition()) || !stable.equals(a.mapping()) || !pin.revision().equals(a.revision())
                || !context.equals(a.context()) || !relation.equals(a.relation())) return unknown();
        return new Observation(Compatibility.ESTABLISHED,"REVIEWED_DIRECTIONAL_EXACT",
                new MappingWitness(position,requested,provider.value(),source,target,a));
    }

    private boolean validPosition(Selector selector,String position) {
        if (selector.citation()!=null) {
            String kind=selector.citation().termKind();
            if ((K+"CLASS").equals(kind) || (K+"NAMED_INDIVIDUAL").equals(kind)) return true;
            return selector.role()!=null && ((K+"OBJECT_PROPERTY").equals(kind) || (K+"DATATYPE_PROPERTY").equals(kind));
        }
        if (!"ownedElement".equals(selector.kind())) return true;
        var member=definitions.getResource(selector.value());
        if (type(member,ROOT+"interface/ParameterCorrespondence")) return false;
        return !type(member,C+"ContractParameter") || (C+position).equals(iri(member,C+"direction"));
    }

    private boolean matchesProvider(Selector provider,String offered,Resource slot,String contract,Field field) {
        if (provider.role()!=null && (slot==null || !provider.role().equals(iri(slot,C+"informationRole")))) return false;
        String value=provider.value();
        if (slot==null) return value.equals(offered) && Set.of("designation","stableResource").contains(provider.kind());
        String dataCitation=ContractCompatibility.dataReference(slot,definitions,grants);
        return switch (provider.kind()) {
            case "designation" -> value.equals(iri(slot,C+"informationRole"));
            case "citation" -> grants.contains(value) && slot.hasProperty(slot.getModel().getProperty(K+"hasSemanticReference"),
                    slot.getModel().getResource(value));
            case "ownedElement" -> value.equals(slot.getURI()) && provider.ownerRevision().equals(contract)
                    || field!=null && field.data()!=null && value.equals(field.data().element())
                    && provider.ownerRevision().equals(field.data().schema()) && citesIndividual(dataCitation,value);
            case "stableResource","resourceRevision" -> citesIndividual(dataCitation,value);
            default -> false;
        };
    }

    private boolean citesIndividual(String citation,String value) {
        if (citation==null || !grants.contains(citation)) return false;
        var ref=definitions.getResource(citation);
        return type(ref,K+"SemanticReference") && (K+"NAMED_INDIVIDUAL").equals(iri(ref,K+"referencedTermKind"))
                && value.equals(ContractCompatibility.single(ref,K+"referencedTermIRI"));
    }

    private boolean applicable(Resource context, Field field,Resource slot) {
        if (!type(context,M+"MappingContext") || purpose==null || !purpose.equals(iri(context,M+"businessPurpose"))
                || !grants.contains(purpose)) return false;
        for (var row : context.listProperties().toList()) {
            String p=row.getPredicate().getURI();
            if (p.equals(RDF.type.getURI()) || p.equals(M+"businessPurpose") || !p.startsWith(M)) continue;
            String value=iri(context,p);
            if (value==null || !grants.contains(value)) return false;
            String expected=switch (p.substring(M.length())) {
                case "organization" -> organization;
                case "observedSubject" -> field==null ? null : field.subjectKind();
                case "informationRole" -> slot==null ? null : iri(slot,C+"informationRole");
                case "identifierScheme" -> field==null ? null : field.identifierScheme();
                case "namingAuthority" -> field==null || field.identifierScheme()==null || !grants.contains(field.identifierScheme())
                        ? null : iri(definitions.getResource(field.identifierScheme()),D+"namingAuthority");
                case "observationDate" -> field!=null && field.data()!=null
                        && org.karabakom.registry.EndpointSelector.observationDate(definitions,field.data().schema(),field.data().element(),value)
                        ? value : null;
                case "unit" -> field==null ? null : field.unit();
                case "temporalBasis" -> field==null ? null : field.temporalBasis();
                case "observationGrain" -> field==null || field.data()==null ? null : field.data().grain();
                default -> null;
            };
            if (!value.equals(expected)) return false;
        }
        return true;
    }

    Selector selector(String id) {
        if (id==null || !grants.contains(id)) return null;
        var selected=org.karabakom.registry.EndpointSelector.resolve(active.getResource(id),definitions,grants);
        if (selected==null) return null;
        Citation citation=null;
        if ("citation".equals(selected.kind())) {
            var ref=definitions.getResource(selected.value());
            citation=new Citation(ContractCompatibility.single(ref,K+"referencedTermIRI"),iri(ref,K+"referencedTermKind"),
                    ContractCompatibility.single(ref,K+"referencedOntologyIRI"),ContractCompatibility.single(ref,K+"referencedOntologyVersionIRI"),
                    ContractCompatibility.single(ref,K+"referencedOntologyRelease"),ContractCompatibility.single(ref,K+"sourceDocumentDigest"));
        }
        return new Selector(id,selected.kind(),selected.value(),selected.ownerRevision(),selected.role(),citation);
    }
    private static boolean type(Resource r,String type) {
        return r.hasProperty(RDF.type,r.getModel().getResource(type));
    }
    private static String iri(Resource r,String predicate) {
        var rows=r.listProperties(r.getModel().getProperty(predicate)).toList();
        return rows.size()==1 && rows.getFirst().getObject().isURIResource() ? rows.getFirst().getResource().getURI() : null;
    }
}
