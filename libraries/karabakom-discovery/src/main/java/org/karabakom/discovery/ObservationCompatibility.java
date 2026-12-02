// SPDX-License-Identifier: Apache-2.0
package org.karabakom.discovery;

import java.util.*;
import org.apache.jena.rdf.model.*;
import org.apache.jena.vocabulary.RDF;
import org.karabakom.discovery.ContractCompatibility.*;

/** Evaluates collection-valued parameters against exact observation and member citations.
 * Member bounds apply separately inside each observation. The accepted vocabulary supplies no
 * lower bound on array length. The caller supplies the authorized active and historical views
 * from one read. Relative pointers describe fields and never create another logical group. */
final class ObservationCompatibility {
    private static final String ROOT="https://karabakom.org/karabakom/ontology/";
    private static final String K=ROOT+"core/", C=ROOT+"capability/", D=ROOT+"data/";
    private ObservationCompatibility() {}

    static boolean pointer(String value) {
        return value!=null && value.length()<=512 && value.matches("(?:/(?:[^/~\\p{Cntrl}]|~[01])+){1,16}");
    }

    private record Scope(String slot,String schema,String dataset) {}

    static List<Condition> evaluate(Model active,Model definitions,String asset,String contract,Set<String> grants,
            List<Field> requests,TechnicalBinding binding,List<Resource> slots,MappingCompatibility mappings,boolean input) {
        if (requests.size()>16 && requests.stream().anyMatch(f -> f.member()!=null)) throw new IllegalStateException("DISCOVERY_LIMIT");
        String prefix=input ? "INPUT_" : "OUTPUT_";
        var conditions=new ArrayList<Condition>();
        var groups=new LinkedHashMap<String,List<Integer>>();
        for (int i=0;i<requests.size();i++) {
            var member=requests.get(i).member();
            if (member!=null) groups.computeIfAbsent(member.slot(),unused -> new ArrayList<>()).add(i);
        }
        for (var indices : groups.values()) {
            var relevant=indices.stream().filter(i -> input || requests.get(i).member().minimum()>0).toList();
            if (relevant.isEmpty()) {
                conditions.add(unresolved(indices.getFirst(),"OUTPUT_GROUP_NO_REQUIRED_MEMBER"));
                continue;
            }
            var first=requests.get(relevant.getFirst());
            var scope=new Scope(first.member().slot(),first.data().schema(),first.data().dataset());
            var containers=new TreeSet<String>();
            boolean conflict=false;
            int minimumCollections=1,minimumObservations=0;
            for (int index : relevant) {
                var field=requests.get(index);
                minimumCollections=Math.max(minimumCollections,field.member().minimumCollections());
                minimumObservations=Math.max(minimumObservations,field.member().minimumObservations());
                if (!scope.schema().equals(field.data().schema()) || !Objects.equals(scope.dataset(),field.data().dataset())) conflict=true;
                if (field.member().container()!=null) containers.add(field.member().container());
            }
            if (input && indices.stream().map(index -> requests.get(index).data().element()).distinct().count()!=indices.size()) conflict=true;
            if (input && indices.stream().map(index -> requests.get(index).member().minimumCollections()).distinct().count()!=1) conflict=true;
            if (conflict || containers.size()>1) {
                conditions.add(unresolved(indices.getFirst(),prefix+"GROUP_SCOPE_CONFLICT"));
                continue;
            }
            if (containers.isEmpty() && binding!=null) {
                for (var f : binding.fields()) if (f.slot().equals(scope.slot()) && f.container()!=null) containers.add(f.container().identity());
            }
            List<Condition> best=null;
            Compatibility bestOutcome=null;
            for (String container : containers) {
                var attempt=new ArrayList<Condition>();
                var allocated=new HashMap<String,Integer>();
                Compatibility outcome=Compatibility.ESTABLISHED;
                for (int index : relevant) {
                    var field=requests.get(index);
                    int demand=allocated.merge(field.data().element(),field.member().minimum(),Integer::sum);
                    var candidate=member(active,definitions,asset,contract,grants,binding,slots,mappings,input,field,index,demand,container,minimumCollections,minimumObservations);
                    attempt.add(candidate);
                    outcome=outcome.and(candidate.outcome());
                }
                if (!attempt.isEmpty() && (bestOutcome==null || outcome.ordinal()<bestOutcome.ordinal())) {
                    best=attempt;
                    bestOutcome=outcome;
                }
                if (bestOutcome==Compatibility.ESTABLISHED) break;
            }
            if (input && bestOutcome==Compatibility.ESTABLISHED) {
                var schema=definitions.getResource(scope.schema());
                var supplied=new HashSet<String>();
                for (int index : indices) supplied.add(requests.get(index).data().element());
                var members=schema.listProperties(definitions.getProperty(D+"hasElement"));
                try {
                    int scanned=0;
                    while (members.hasNext()) {
                        var node=members.next().getObject();
                        if (++scanned>64) throw new IllegalStateException("DISCOVERY_LIMIT");
                        if (!node.isURIResource() || !grants.contains(node.asResource().getURI())
                                || !validBounds(node.asResource(),D+"minimumOccurrences",D+"maximumOccurrences")) {
                            conditions.add(unresolved(-1,"INPUT_GROUP_PROJECTION_INCOMPLETE"));
                            break;
                        }
                        if (!supplied.contains(node.asResource().getURI()) && bound(node.asResource(),D+"minimumOccurrences")>0) {
                            conditions.add(new Condition(scope.slot(),-1,Compatibility.INCOMPATIBLE,"INPUT_GROUP_MEMBER_MISSING",null));
                            break;
                        }
                    }
                } finally { members.close(); }
            }
            if (best==null) conditions.add(unresolved(indices.getFirst(),prefix+"GROUP_UNESTABLISHED"));
            else conditions.addAll(best);
        }
        return conditions;
    }

    private static Condition member(Model active,Model definitions,String asset,String contract,Set<String> grants,
            TechnicalBinding binding,List<Resource> slots,MappingCompatibility mappings,boolean input,Field field,int index,int demand,String containerId,int minimumCollections,int minimumObservations) {
        String prefix=input ? "INPUT_" : "OUTPUT_";
        var member=field.member();
        var pin=field.data();
        if (binding==null || !grants.containsAll(List.of(member.slot(),containerId,pin.schema(),pin.element()))
                || slots.stream().noneMatch(slot -> slot.getURI().equals(member.slot())))
            return unresolved(index,prefix+"GROUP_UNESTABLISHED");
        var slot=active.getResource(member.slot());
        if (!validBounds(slot,C+"minimumCardinality",C+"maximumCardinality"))
            return unresolved(index,prefix+"SLOT_CARDINALITY_UNKNOWN");
        if (input && (slot.hasProperty(active.getProperty(C+"qualifiesParameter"))
                || slot.hasProperty(active.getProperty(K+"hasSemanticReference")) || List.of("identifierScheme","valueDatatype","informationRole",
                        "temporalBasis","unit","subjectKind").stream().anyMatch(p -> slot.hasProperty(active.getProperty(C+p)))))
            return new Condition(member.slot(),index,Compatibility.UNSUPPORTED,"INPUT_STRUCTURED_SLOT_CONSTRAINT",null);
        if (input && !slot.hasProperty(active.getProperty(C+"maximumCardinality")) && minimumCollections>bound(slot,C+"minimumCardinality"))
            return unresolved(index,"INPUT_COLLECTION_MAXIMUM_UNKNOWN");
        if (input && (minimumCollections<bound(slot,C+"minimumCardinality") || slot.hasProperty(active.getProperty(C+"maximumCardinality"))
                && minimumCollections>bound(slot,C+"maximumCardinality")))
            return new Condition(member.slot(),index,Compatibility.INCOMPATIBLE,"INPUT_COLLECTION_COUNT_DIFFERS",null);
        if (!input && bound(slot,C+"minimumCardinality")<minimumCollections)
            return new Condition(member.slot(),index,Compatibility.INCOMPATIBLE,"OUTPUT_COLLECTION_MINIMUM_INSUFFICIENT",null);
        if (minimumObservations>0) return unresolved(index,prefix+"OBSERVATION_COUNT_UNKNOWN");
        if (binding.unsupportedSlots().contains(member.slot()))
            return new Condition(member.slot(),index,Compatibility.INCOMPATIBLE,prefix+"EXPLICITLY_UNSUPPORTED",null);
        if (!cites(active.getResource(containerId),pin.schema(),definitions,grants))
            return unresolved(index,prefix+"GROUP_SCHEMA_UNESTABLISHED");
        if (asset!=null) {
            var revision=active.getResource(asset);
            if (revision.hasProperty(active.getProperty(D+"describedBySchemaRevision"))
                    && !pin.schema().equals(ContractCompatibility.single(revision,D+"describedBySchemaRevision")))
                return unresolved(index,prefix+"GROUP_DATASET_SCHEMA_DIFFERS");
        }
        var schema=definitions.getResource(pin.schema());
        var element=definitions.getResource(pin.element());
        if (ContractCompatibility.single(schema,D+"observationGrain")==null || ContractCompatibility.single(schema,D+"observedSubject")==null
                || ContractCompatibility.single(element,D+"elementRole")==null || !schema.hasProperty(definitions.getProperty(D+"hasElement"),element)
                || !validBounds(element,D+"minimumOccurrences",D+"maximumOccurrences"))
            return unresolved(index,prefix+"MEMBER_DEFINITION_UNESTABLISHED");
        for (String id : new String[]{field.meaning(),field.identifierScheme(),field.temporalBasis(),field.subjectKind(),field.unit()})
            if (id!=null && id.startsWith("urn:") && !grants.contains(id)) return unresolved(index,prefix+"MEMBER_PROJECTION_INCOMPLETE");
        if (!input && member.maximumValues()!=null) {
            int maximum=bound(element,D+"maximumOccurrences");
            if (maximum<0) return unresolved(index,"OUTPUT_MEMBER_MAXIMUM_UNKNOWN");
            if (maximum>member.maximumValues()) return new Condition(member.slot(),index,Compatibility.INCOMPATIBLE,"OUTPUT_MEMBER_MAXIMUM_EXCEEDED",null);
        }
        int minimum=bound(element,D+"minimumOccurrences");
        if (input) {
            if (demand<minimum) return new Condition(member.slot(),index,Compatibility.INCOMPATIBLE,"INPUT_MEMBER_MINIMUM_INSUFFICIENT",null);
            int maximum=bound(element,D+"maximumOccurrences");
            if (member.maximumValues()==null || maximum<0 && member.maximumValues()>minimum) return unresolved(index,"INPUT_MEMBER_MAXIMUM_UNKNOWN");
            if (maximum>=0 && member.maximumValues()>maximum)
                return new Condition(member.slot(),index,Compatibility.INCOMPATIBLE,"INPUT_MEMBER_MAXIMUM_EXCEEDED",null);
        }
        if (!input && minimum<demand) return new Condition(member.slot(),index,Compatibility.INCOMPATIBLE,"OUTPUT_MEMBER_MINIMUM_INSUFFICIENT",null);
        Condition best=null;
        Compatibility representationOutcome=Compatibility.INSUFFICIENT_EVIDENCE;
        for (var representation : binding.fields()) {
            var container=representation.container();
            if (container==null || !containerId.equals(container.identity()) || !member.slot().equals(representation.slot())
                    || !(input ? Set.of(ROOT+"interface/ARGUMENT",ROOT+"interface/MESSAGE_INPUT",ROOT+"interface/QUERY",ROOT+"interface/PATH")
                            : Set.of(ROOT+"interface/RESULT",ROOT+"interface/MESSAGE_OUTPUT")).contains(container.location())) continue;
            var correspondence=active.getResource(representation.correspondence());
            if (!correspondence.hasProperty(RDF.type,active.getResource(ROOT+"interface/ParameterCorrespondence")) || !cites(correspondence,pin.element(),definitions,grants)) continue;
            if (container.notation()==null || representation.notation()==null) continue;
            if (!"JSON Pointer".equals(container.notation()) || !"JSON Pointer".equals(representation.notation())) {
                representationOutcome=Compatibility.UNSUPPORTED;
                continue;
            }
            if (!pointer(container.selector()) || !pointer(representation.selector())) continue;
            if (member.selector()!=null && !member.selector().equals(representation.selector())) continue;
            // A visible alias of the same technical position cannot independently establish a
            // different value. Opaque competing citations leave the position unresolved.
            boolean ambiguous=binding.fields().stream().anyMatch(other -> container.equals(other.container())
                    && representation.selector().equals(other.selector()) && !cites(active.getResource(other.correspondence()),pin.element(),definitions,grants));
            if (ambiguous) continue;
            // Normalize Data attributes for the shared directional scalar comparator. This private
            // model never enters a snapshot. Keep the correspondence identity for endpoint checks.
            var normalized=ModelFactory.createDefaultModel();
            try {
                var value=normalized.getResource(correspondence.getURI());
                copy(correspondence,K+"hasSemanticReference",value,K+"hasSemanticReference");
                copy(element,D+"elementRole",value,C+"informationRole");
                copy(element,D+"logicalDatatype",value,C+"valueDatatype");
                copy(element,D+"identifierScheme",value,C+"identifierScheme");
                copy(element,D+"fixedUnit",value,C+"unit");
                copy(schema,D+"observedSubject",value,C+"subjectKind");
                copy(schema,D+"temporalBasis",value,C+"temporalBasis");
                for (var statement : value.listProperties().toList()) {
                    if (statement.getObject().isURIResource() && statement.getResource().getURI().startsWith("urn:")
                            && !grants.contains(statement.getResource().getURI())) return unresolved(index,prefix+"MEMBER_PROJECTION_INCOMPLETE");
                }
                var match=ContractCompatibility.compare(value,field,input,index,definitions,asset,grants,null,mappings,contract);
                var candidate=new Condition(member.slot(),index,match.outcome(),match.code(),match.data(),match.mapping(),
                        new MemberWitness(container.identity(),representation.correspondence(),representation.selector(),minimum,demand,
                                bound(slot,C+"minimumCardinality"),optionalBound(slot,C+"maximumCardinality"),
                                optionalBound(element,D+"maximumOccurrences")),match.duration());
                if (candidate.outcome()==Compatibility.ESTABLISHED) return candidate;
                if (best==null || candidate.outcome().ordinal()<best.outcome().ordinal()) best=candidate;
            } finally { normalized.close(); }
        }
        if (best!=null) return best;
        return new Condition(member.slot(),index,representationOutcome,representationOutcome==Compatibility.UNSUPPORTED
                ? prefix+"MEMBER_NOTATION_UNSUPPORTED" : prefix+"GROUP_CORRESPONDENCE_UNESTABLISHED",null);
    }

    private static void copy(Resource from,String property,Resource to,String destination) {
        for (var value : from.listProperties(from.getModel().getProperty(property)).toList())
            to.addProperty(to.getModel().getProperty(destination),value.getObject());
    }

    private static boolean cites(Resource owner,String target,Model definitions,Set<String> grants) {
        String id=ContractCompatibility.single(owner,K+"hasSemanticReference");
        if (id==null || !grants.contains(id)) return false;
        var ref=definitions.getResource(id);
        return ref.hasProperty(RDF.type,definitions.getResource(K+"SemanticReference"))
                && (K+"NAMED_INDIVIDUAL").equals(ContractCompatibility.single(ref,K+"referencedTermKind"))
                && target.equals(ContractCompatibility.single(ref,K+"referencedTermIRI"));
    }

    private static int bound(Resource subject,String property) {
        var value=ContractCompatibility.single(subject,property);
        return value!=null && value.matches("[0-9]{1,9}") ? Integer.parseInt(value) : -1;
    }

    private static Integer optionalBound(Resource subject,String property) {
        int value=bound(subject,property);
        return value<0 ? null : value;
    }

    static boolean validBounds(Resource subject,String min,String max) {
        int minimum=bound(subject,min);
        return minimum>=0 && (!subject.hasProperty(subject.getModel().getProperty(max)) || bound(subject,max)>=minimum);
    }

    private static Condition unresolved(int index,String code) {
        return new Condition(null,index,Compatibility.INSUFFICIENT_EVIDENCE,code,null);
    }
}
