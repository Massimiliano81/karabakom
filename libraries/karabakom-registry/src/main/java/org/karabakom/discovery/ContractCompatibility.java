// SPDX-License-Identifier: Apache-2.0
package org.karabakom.discovery;

import java.util.*;
import org.apache.jena.rdf.model.*;
import org.apache.jena.vocabulary.RDF;

/** Conservative evaluation of asserted contract parameters within an authorized active
 * description. A requirement groups its semantic role, identifier scheme, temporal basis,
 * datatype and unit on one field. A reviewed mapping can establish the semantic position
 * only after the other supplied attributes agree. Missing slot descriptions leave
 * the result open. The evaluator performs no numeric conversion or cross-field joins.
 * Exact Data pins can resolve against the authorized historical definition view.
 * Collection members use a binding-owned observation scope. Identifier-valued intervals remain unsupported. */
public final class ContractCompatibility {
    private static final String C = "https://karabakom.org/karabakom/ontology/capability/";
    private static final String K = "https://karabakom.org/karabakom/ontology/core/";
    private ContractCompatibility() {}

    /** Exact local designations or cited semantic reference identity and contextual constraints.
     * Each non-null criterion is mandatory. The aggregation window, when requested, is a positive elapsed duration. */
    public record Field(String meaning, String identifierScheme, String temporalBasis, String datatype, String unit, String subjectKind, DataPin data, MappingPin mapping,String offeredClass, Member member, String aggregationDuration) {
        /** Legacy scalar and grouped requests impose no quantitative duration requirement. */
        public Field(String meaning,String identifierScheme,String temporalBasis,String datatype,String unit,String subjectKind,
                     DataPin data,MappingPin mapping,String offeredClass,Member member) {
            this(meaning,identifierScheme,temporalBasis,datatype,unit,subjectKind,data,mapping,offeredClass,member,null);
        }
        /** Preserve the scalar field request, including directional class requirements. */
        public Field(String meaning,String identifierScheme,String temporalBasis,String datatype,String unit,String subjectKind,DataPin data,MappingPin mapping,String offeredClass) {
            this(meaning,identifierScheme,temporalBasis,datatype,unit,subjectKind,data,mapping,offeredClass,null);
        }
        /** Preserve the original field form for direct and mapped designations. */
        public Field(String meaning,String identifierScheme,String temporalBasis,String datatype,String unit,String subjectKind,DataPin data,MappingPin mapping) {
            this(meaning,identifierScheme,temporalBasis,datatype,unit,subjectKind,data,mapping,null);
        }
        /** A field can optionally pin its exact Data definition. */
        public Field(String meaning,String identifierScheme,String temporalBasis,String datatype,String unit,String subjectKind,DataPin data) {
            this(meaning,identifierScheme,temporalBasis,datatype,unit,subjectKind,data,null);
        }
        /** Preserve the version-one field constructor for requests without a data pin. */
        public Field(String meaning,String identifierScheme,String temporalBasis,String datatype,String unit,String subjectKind) {
            this(meaning,identifierScheme,temporalBasis,datatype,unit,subjectKind,null);
        }
        public Field {
            if (aggregationDuration!=null) org.karabakom.data.AggregationDuration.parse(aggregationDuration);
            if (meaning == null && identifierScheme == null && data == null && offeredClass == null) throw new IllegalArgumentException("INVALID_REFERENCE");
            if (member!=null && offeredClass!=null) throw new IllegalArgumentException("UNSUPPORTED_CRITERION");
            if (member!=null && data==null) throw new IllegalArgumentException("INVALID_REFERENCE");
            if (mapping!=null && meaning==null) throw new IllegalArgumentException("INVALID_REFERENCE");
            identifiers(meaning,identifierScheme,temporalBasis,datatype,unit,subjectKind,offeredClass);
        }
    }

    /** Collection scope on one pinned parameter. An omitted container allows a bounded search. A minimum counts values within each observation.
     * Zero makes an output member optional. Input bounds describe available values. A selector, when supplied, is relative to that observation. */
    public record Member(String container,String slot,int minimum,String selector,int minimumCollections,int minimumObservations,Integer maximumValues) {
        /** Require one collection value and independently constrain each observation it contains. */
        public Member(String container,String slot,int minimum,String selector) {
            this(container,slot,minimum,selector,1,0,null);
        }
        public Member {
            if (slot==null || minimum<0 || minimum>65535 || minimumCollections<1 || minimumCollections>65535
                    || minimumObservations<0 || minimumObservations>65535 || maximumValues!=null && maximumValues<minimum
                    || selector!=null && !ObservationCompatibility.pointer(selector))
                throw new IllegalArgumentException("INVALID_REFERENCE");
            identifiers(container,slot);
        }
    }

    /** Authorized evidence for the selected relative field and guaranteed per-row multiplicity. */
    public record MemberWitness(String container,String correspondence,String selector,int minimum,int allocatedThrough,int slotMinimum,Integer slotMaximum,Integer memberMaximum) {}

    private static void identifiers(String... ids) {
            for (String id : ids) {
                if (id != null && (id.length()>512 || !id.matches("(?:urn:|https?://)[A-Za-z0-9._:/#%-]+")))
                    throw new IllegalArgumentException("INVALID_REFERENCE");
            }
    }

    /** Select one mapping revision and its required context without implying approval. */
    public record MappingPin(String revision,String context,String selectorKind,String ownerRevision,String endpointRole) {
        /** Most local field comparisons use a designation without an additional endpoint role. */
        public MappingPin(String revision,String context) { this(revision,context,null,null,null); }
        public MappingPin {
            if (revision==null || context==null) throw new IllegalArgumentException("INVALID_REFERENCE");
            identifiers(revision,context,ownerRevision,endpointRole);
            if (selectorKind!=null && !Set.of("designation","citation","stableResource","resourceRevision","ownedElement").contains(selectorKind)
                    || ("ownedElement".equals(selectorKind))!=(ownerRevision!=null)) throw new IllegalArgumentException("INVALID_REFERENCE");
        }
    }

    /** Evidence per mandatory slot or requested output. Opaque or ungranted slot IDs are omitted. */
    public record Finding(String slot, String code) {}

    /** Exact dataset/schema revision and element selection. Grain is an enterprise designation.
     * The legacy interval identifier has no quantitative meaning and remains unsupported. */
    public record DataPin(String dataset,String schema,String element,String grain,String interval) {
        public DataPin {
            if (schema==null || element==null) throw new IllegalArgumentException("INVALID_REFERENCE");
            identifiers(dataset,schema,element,grain,interval);
        }
    }

    /** Original lexical evidence from the request and its authorized exact schema definition. */
    public record DurationEvidence(String requested,String declared,String observationGrain,String temporalBasis) {
        private DurationEvidence withDeclared(String value) {
            return new DurationEvidence(requested,value,observationGrain,temporalBasis);
        }
    }

    /** Evidence for one input requirement or consumer output, with its zero-based request index. */
    public record Condition(String slot,int requestIndex,Compatibility outcome,String code,DataPin data,MappingWitness mapping,MemberWitness member,DurationEvidence duration) {
        /** Preserve conditions without quantitative duration evidence. */
        public Condition(String slot,int requestIndex,Compatibility outcome,String code,DataPin data,MappingWitness mapping,MemberWitness member) {
            this(slot,requestIndex,outcome,code,data,mapping,member,null);
        }
        /** Preserve scalar conditions and authenticated mapping witnesses. */
        public Condition(String slot,int requestIndex,Compatibility outcome,String code,DataPin data,MappingWitness mapping) {
            this(slot,requestIndex,outcome,code,data,mapping,null);
        }
        /** Preserve conditions constructed for direct contract and ontology witnesses. */
        public Condition(String slot,int requestIndex,Compatibility outcome,String code,DataPin data) {
            this(slot,requestIndex,outcome,code,data,null);
        }
    }

    /** Exact selected endpoint and any authenticated scope qualification. */
    public record Selector(String endpoint,String kind,String value,String ownerRevision,String role,Citation citation) {
        /** A selector without an external ontology citation. */
        public Selector(String endpoint,String kind,String value,String ownerRevision,String role) {
            this(endpoint,kind,value,ownerRevision,role,null);
        }
    }

    /** Source document and RDF declaration bound to the reviewed citation identity. */
    public record Citation(String term,String termKind,String ontology,String version,String release,String documentDigest) {}

    /** One directed correspondence and the authorized public evidence for its use. */
    public record MappingWitness(String position,String requested,String offered,Selector source,Selector target,
            org.karabakom.registry.EffectiveMappingReviews.Approval approval) {}
    /** Includes the exact slots that need a technical representation. */
    public record Assessment(Compatibility outcome,List<Condition> conditions) {
        public Assessment { conditions = List.copyOf(conditions); }
    }

    /** Legacy asserted observations. New consumers receive independently typed outcomes. */
    public static List<Finding> evaluate(Model model,String contract,Set<String> grants,List<Field> available,List<Field> required) {
        return observations(assess(model,model,null,contract,grants,available,required,null));
    }

    static List<Finding> observations(Assessment assessment) {
        return assessment.conditions().stream().map(c -> new Finding(c.slot(),c.member()!=null ? c.code() : switch (c.code()) {
            case "INPUT_ATTRIBUTES_MATCH","OUTPUT_ATTRIBUTES_MATCH","INPUT_REVIEWED_DIRECTIONAL_EXACT",
                    "OUTPUT_REVIEWED_DIRECTIONAL_EXACT","CONTRACT_PROJECTION_INCOMPLETE" -> c.code();
            default -> c.code().startsWith("OUTPUT_") ? "REQUIRED_OUTPUT_UNESTABLISHED"
                    : c.code().startsWith("INPUT_") ? "MISSING_OR_INCOMPATIBLE_INPUT" : c.code();
        })).sorted(Comparator.comparing(Finding::code).thenComparing(f -> Objects.toString(f.slot(),""))).toList();
    }

    /** Evaluate mandatory inputs and guaranteed outputs on a single authorized contract.
     * All comparisons stay on the same slot. A binding can influence the choice among
     * semantically equivalent output witnesses, but cannot create a semantic witness. */
    static Assessment assess(Model model,Model definitions,String asset,String contract,Set<String> grants,
                             List<Field> available,List<Field> required,TechnicalBinding binding) {
        return assess(model,definitions,asset,contract,grants,available,required,binding,java.time.Instant.now());
    }

    static Assessment assess(Model model,Model definitions,String asset,String contract,Set<String> grants,
                             List<Field> available,List<Field> required,TechnicalBinding binding,java.time.Instant at) {
        return assess(model,definitions,asset,contract,grants,available,required,binding,at,null);
    }

    static Assessment assess(Model model,Model definitions,String asset,String contract,Set<String> grants,
                             List<Field> available,List<Field> required,TechnicalBinding binding,java.time.Instant at,
                             java.util.function.BiPredicate<String,String> classMatch) {
        return assess(model,definitions,asset,contract,grants,available,required,binding,at,classMatch,null);
    }

    static Assessment assess(Model model,Model definitions,String asset,String contract,Set<String> grants,
                             List<Field> available,List<Field> required,TechnicalBinding binding,java.time.Instant at,
                             java.util.function.BiPredicate<String,String> classMatch,MappingCompatibility mappings) {
        var conditions = new ArrayList<Condition>();
        var groupedInputs = new ArrayList<Resource>();
        var outputs = new ArrayList<Resource>();
        var optionalOutputs = new ArrayList<Resource>();
        var parameters = objects(model.getResource(contract),C+"hasParameter");
        // A public card can advertise a skill without establishing a structured input contract.
        if (parameters.isEmpty() && !available.isEmpty() && binding != null && binding.advertisedSkill() != null)
            conditions.add(new Condition(null, -1, Compatibility.INSUFFICIENT_EVIDENCE,
                    "INPUT_NO_DECLARED_POSITION", null));
        if (parameters.size()>64) throw new IllegalStateException("DISCOVERY_LIMIT");
        var inputChoices = new ArrayList<List<Condition>>();
        for (var object : parameters.stream().sorted(Comparator.comparing(RDFNode::toString)).toList()) {
            if (!object.isURIResource() || !grants.contains(object.asResource().getURI()))
                return unknownProjection();
            var slot = object.asResource();
            for (String property : List.of(C+"identifierScheme",C+"subjectKind",C+"temporalBasis",C+"unit",C+"informationRole",K+"hasSemanticReference")) {
                if (objects(slot,property).stream().anyMatch(value -> value.isURIResource()
                        && (property.equals(K+"hasSemanticReference") || value.asResource().getURI().startsWith("urn:"))
                        && !grants.contains(value.asResource().getURI())))
                    return unknownProjection();
            }
            String id = slot.getURI();
            String minimum = single(slot,C+"minimumCardinality");
            if (slot.hasProperty(model.getProperty(C+"maximumCardinality")) && !ObservationCompatibility.validBounds(slot,C+"minimumCardinality",C+"maximumCardinality")) {
                conditions.add(new Condition(id,-1,Compatibility.INSUFFICIENT_EVIDENCE,"UNKNOWN_SLOT_OR_CARDINALITY",null));
                continue;
            }
            String direction = single(slot,C+"direction");
            if (!slot.hasProperty(RDF.type,model.getResource(C+"ContractParameter")) || minimum==null || !minimum.matches("[0-9]{1,9}")) {
                conditions.add(new Condition(id,-1,Compatibility.INSUFFICIENT_EVIDENCE,"UNKNOWN_SLOT_OR_CARDINALITY",null));
            } else if ((C+"OUTPUT").equals(direction)) {
                if (Integer.parseInt(minimum)>0) outputs.add(slot);
                else optionalOutputs.add(slot);
            } else if ((C+"INPUT").equals(direction)) {
                if (available.stream().anyMatch(f -> f.member()!=null && id.equals(f.member().slot()))) {
                    groupedInputs.add(slot);
                    continue;
                }
                if (Integer.parseInt(minimum)==0) continue;
                if (slot.hasProperty(model.getProperty(C+"qualifiesParameter"))) {
                    conditions.add(new Condition(id,-1,Compatibility.UNSUPPORTED,"INPUT_CARDINALITY_OR_GROUP",null));
                    continue;
                }
                int occurrences = Integer.parseInt(minimum);
                if (occurrences > available.size()) {
                    conditions.add(new Condition(id,-1,Compatibility.INCOMPATIBLE,"INPUT_MISSING",null));
                    continue;
                }
                var choices = new ArrayList<Condition>();
                for (int i=0;i<available.size();i++)
                    if (available.get(i).member()==null) choices.add(compare(slot,available.get(i),true,i,definitions,asset,grants,classMatch,mappings,contract));
                for (int i=0;i<occurrences;i++) inputChoices.add(choices);
            } else conditions.add(new Condition(id,-1,Compatibility.INSUFFICIENT_EVIDENCE,"UNKNOWN_DIRECTION",null));
        }
        allocateInputs(inputChoices,(int) available.stream().filter(f -> f.member()==null).count(),available.size(),conditions);
        conditions.addAll(ObservationCompatibility.evaluate(model,definitions,asset,contract,grants,available,binding,groupedInputs,mappings,true));
        for (int i=0;i<required.size();i++) {
            var field = required.get(i);
            if (field.member()!=null) continue;
            Condition best = null;
            for (var slot : outputs) {
                var candidate = compare(slot,field,false,i,definitions,asset,grants,null,mappings,contract);
                if (best==null || candidate.outcome().ordinal()<best.outcome().ordinal()
                        || candidate.outcome()==best.outcome() && candidate.duration()!=null && best.duration()==null
                        || candidate.outcome()==best.outcome() && (candidate.duration()==null)==(best.duration()==null)
                        && representation(binding,slot.getURI())<representation(binding,best.slot()))
                    best=candidate;
            }
            if (binding!=null && (best==null || best.outcome()!=Compatibility.ESTABLISHED)) {
                for (var slot : optionalOutputs) {
                    if (binding.unsupportedSlots().contains(slot.getURI())
                            && compare(slot,field,false,i,definitions,asset,grants,null,mappings,contract).outcome()==Compatibility.ESTABLISHED) {
                        best=new Condition(slot.getURI(),i,Compatibility.INCOMPATIBLE,"OUTPUT_EXPLICITLY_UNSUPPORTED",null);
                        break;
                    }
                }
            }
            conditions.add(best==null ? new Condition(null,i,Compatibility.INSUFFICIENT_EVIDENCE,"OUTPUT_NO_GUARANTEE",null) : best);
        }
        conditions.addAll(ObservationCompatibility.evaluate(model,definitions,asset,contract,grants,required,binding,outputs,mappings,false));
        Compatibility outcome = Compatibility.ESTABLISHED;
        for (var condition : conditions) outcome=outcome.and(condition.outcome());
        return new Assessment(outcome,conditions);
    }

    // One occurrence can supply one independent input. Augmenting paths let a more
    // specific requirement displace an earlier flexible choice. Each search visits
    // at most the 16 available request fields and never expands a declared maximum.
    private static void allocateInputs(List<List<Condition>> choices,int available,int requestSize,List<Condition> conditions) {
        if (choices.size()>available) {
            conditions.add(new Condition(null,-1,Compatibility.INCOMPATIBLE,"INPUT_OCCURRENCES_INSUFFICIENT",null));
            return;
        }
        int[] owner = new int[requestSize];
        Arrays.fill(owner,-1);
        for (int i=0;i<choices.size();i++) {
            if (assignInput(i,choices,owner,new boolean[requestSize])) continue;
            var row = choices.get(i);
            var unresolved = row.stream().filter(c -> c.outcome()!=Compatibility.ESTABLISHED)
                    .min(Comparator.comparing(Condition::outcome));
            conditions.add(unresolved.orElseGet(() -> new Condition(row.getFirst().slot(),-1,
                    Compatibility.INCOMPATIBLE,"INPUT_OCCURRENCES_INSUFFICIENT",null)));
        }
        for (int i=0;i<requestSize;i++)
            if (owner[i]>=0) conditions.add(choices.get(owner[i]).get(i));
    }

    private static boolean assignInput(int occurrence,List<List<Condition>> choices,int[] owner,boolean[] visited) {
        for (Condition candidate : choices.get(occurrence)) {
            int index = candidate.requestIndex();
            if (candidate.outcome()!=Compatibility.ESTABLISHED || visited[index]) continue;
            visited[index] = true;
            if (owner[index]<0 || assignInput(owner[index],choices,owner,visited)) {
                owner[index] = occurrence;
                return true;
            }
        }
        return false;
    }

    private static int representation(TechnicalBinding binding,String slot) {
        if (binding==null) return 1;
        if (binding.unsupportedSlots().contains(slot)) return 2;
        return binding.fields().stream().anyMatch(f -> f.slot().equals(slot)) ? 0 : 1;
    }

    private static Assessment unknownProjection() {
        return new Assessment(Compatibility.INSUFFICIENT_EVIDENCE,List.of(new Condition(null,-1,
                Compatibility.INSUFFICIENT_EVIDENCE,"CONTRACT_PROJECTION_INCOMPLETE",null)));
    }

    static Condition compare(Resource slot,Field field,boolean input,int index,Model definitions,String asset,Set<String> grants,
                                     java.util.function.BiPredicate<String,String> classMatch,MappingCompatibility mappings,String contract) {
        String prefix = input ? "INPUT_" : "OUTPUT_";
        String[] predicates = {C+"identifierScheme",C+"temporalBasis",C+"subjectKind",C+"valueDatatype",C+"unit",
                slot.hasProperty(slot.getModel().getProperty(C+"informationRole")) ? C+"informationRole" : K+"hasSemanticReference"};
        String[] values = {field.identifierScheme(),field.temporalBasis(),field.subjectKind(),field.datatype(),field.unit(),field.meaning()};
        String[] codes = {"IDENTIFIER_SCHEME","TEMPORAL_BASIS","SUBJECT_KIND","DATATYPE","UNIT","MEANING"};
        Condition result = new Condition(slot.getURI(),index,Compatibility.ESTABLISHED,prefix+"ATTRIBUTES_MATCH",null);
        boolean selectedInputMeaning=false;
        if (field.offeredClass()!=null) {
            String id = single(slot,K+"hasSemanticReference");
            if (!input || classMatch==null || id==null || !grants.contains(id))
                return new Condition(slot.getURI(),index,Compatibility.INSUFFICIENT_EVIDENCE,"INPUT_CLASS_UNESTABLISHED",null);
            var citation = slot.getModel().getResource(id);
            String requiredClass = single(citation,K+"referencedTermIRI");
            if (!citation.hasProperty(RDF.type,slot.getModel().getResource(K+"SemanticReference"))
                    || !(K+"CLASS").equals(single(citation,K+"referencedTermKind")) || requiredClass==null
                    || !classMatch.test(field.offeredClass(),requiredClass))
                return new Condition(slot.getURI(),index,Compatibility.INSUFFICIENT_EVIDENCE,"INPUT_CLASS_UNESTABLISHED",null);
            result = new Condition(slot.getURI(),index,Compatibility.ESTABLISHED,"INPUT_CLASS_MATCH",null);
        }
        for (int i=0;i<predicates.length;i++) {
            if (input && field.offeredClass()!=null && values[i]==null && predicates[i].equals(K+"hasSemanticReference")) continue;
            if (!input && values[i]==null) {
                if (predicates[i].equals(K+"hasSemanticReference")) {
                    for (var node:objects(slot,predicates[i])) {
                        if (!node.isURIResource() || !grants.contains(node.asResource().getURI())
                                || !node.asResource().hasProperty(RDF.type,slot.getModel().getResource(K+"SemanticReference"))
                                || single(node.asResource(),K+"referencedTermIRI")==null
                                || single(node.asResource(),K+"referencedTermKind")==null)
                            return new Condition(slot.getURI(),index,Compatibility.INSUFFICIENT_EVIDENCE,
                                    prefix+"MEANING_UNKNOWN",null);
                    }
                }
                continue;
            }
            boolean equivalent=predicates[i].equals(K+"hasSemanticReference") && field.mapping()==null
                    && objects(slot,predicates[i]).size()>1;
            String asserted=equivalent ? equivalentMeaning(slot,grants,field.meaning()) : single(slot,predicates[i]);
            if (equivalent && asserted==null)
                return new Condition(slot.getURI(),index,Compatibility.INSUFFICIENT_EVIDENCE,
                        prefix+"MEANING_UNKNOWN",null);
            if (!equivalent && predicates[i].equals(K+"hasSemanticReference") && asserted!=null
                    && !grants.contains(asserted))
                return new Condition(slot.getURI(),index,Compatibility.INSUFFICIENT_EVIDENCE,
                        prefix+"MEANING_UNKNOWN",null);
            if (!equivalent && predicates[i].equals(K+"hasSemanticReference") && asserted!=null
                    && field.mapping()==null && !asserted.equals(values[i])) {
                var reference=slot.getModel().getResource(asserted);
                if (!reference.hasProperty(RDF.type,slot.getModel().getResource(K+"SemanticReference"))
                        || single(reference,K+"referencedTermKind")==null)
                    return new Condition(slot.getURI(),index,Compatibility.INSUFFICIENT_EVIDENCE,
                            prefix+"MEANING_UNKNOWN",null);
                asserted=single(reference,K+"referencedTermIRI");
            }
            if (input && !slot.hasProperty(slot.getModel().getProperty(predicates[i]))) continue;
            if (asserted==null || values[i]==null) {
                result=new Condition(slot.getURI(),index,Compatibility.INSUFFICIENT_EVIDENCE,prefix+codes[i]+"_UNKNOWN",null);
            } else if (!values[i].equals(asserted) || codes[i].equals("MEANING") && field.mapping()!=null
                    && field.mapping().selectorKind()!=null && !field.mapping().selectorKind().equals(
                            predicates[i].equals(K+"hasSemanticReference") ? "citation" : "designation")) {
                if (codes[i].equals("MEANING") && field.mapping()!=null) {
                    if (result.outcome()!=Compatibility.ESTABLISHED) return result;
                    var match = mappings==null ? null : mappings.match(field.mapping(),input ? "INPUT" : "OUTPUT",
                            field.meaning(),asserted,slot,contract,field);
                    if (match==null || match.witness()==null) return new Condition(slot.getURI(),index,
                            match==null ? Compatibility.INSUFFICIENT_EVIDENCE : match.outcome(),
                            prefix+(match==null ? "MAPPING_EVIDENCE_UNESTABLISHED" : match.code()),null);
                    result = new Condition(slot.getURI(),index,Compatibility.ESTABLISHED,prefix+match.code(),null,match.witness());
                    continue;
                }
                return new Condition(slot.getURI(),index,Compatibility.INCOMPATIBLE,prefix+codes[i]+"_DIFFERS",null);
            }
            if (input && i==5 && asserted!=null && values[i]!=null) selectedInputMeaning=true;
        }
        if (input && single(slot,predicates[0])==null && single(slot,predicates[5])==null && !selectedInputMeaning)
            return new Condition(slot.getURI(),index,Compatibility.INSUFFICIENT_EVIDENCE,"INPUT_MEANING_UNKNOWN",null);
        if (result.outcome()!=Compatibility.ESTABLISHED || field.data()==null && field.aggregationDuration()==null) return result;
        var pin = field.data();
        String data="https://karabakom.org/karabakom/ontology/data/";
        if (pin==null) {
            // Derive the observation only through the offered dataset and this slot's exact citation.
            String schemaId=asset==null || !grants.contains(asset) ? null :
                    single(definitions.getResource(asset),data+"describedBySchemaRevision");
            String reference=dataReference(slot,definitions,grants);
            String elementId=reference==null || !grants.contains(reference) ? null :
                    single(definitions.getResource(reference),K+"referencedTermIRI");
            if (schemaId==null || elementId==null)
                return new Condition(null,index,Compatibility.INSUFFICIENT_EVIDENCE,"DATA_PIN_UNESTABLISHED",null);
            pin=new DataPin(asset,schemaId,elementId,null,null);
        }
        for (String id : new String[]{pin.dataset(),pin.schema(),pin.element(),pin.grain()})
            if (id!=null && !grants.contains(id)) return new Condition(null,index,Compatibility.INSUFFICIENT_EVIDENCE,"DATA_PROJECTION_INCOMPLETE",null);
        var schema=definitions.getResource(pin.schema());
        var element=definitions.getResource(pin.element());
        var ref=dataReference(slot,definitions,grants);
        if (ref==null || !grants.contains(ref) || !definitions.getResource(ref).hasProperty(RDF.type,definitions.getResource(K+"SemanticReference"))
                || !(K+"NAMED_INDIVIDUAL").equals(single(definitions.getResource(ref),K+"referencedTermKind"))
                || !pin.element().equals(single(definitions.getResource(ref),K+"referencedTermIRI"))
                || !schema.hasProperty(definitions.getProperty(data+"hasElement"),element)
                || !element.hasProperty(RDF.type,definitions.getResource(data+"DataElement"))
                || !revision(schema,data+"DataSchema"))
            return new Condition(slot.getURI(),index,Compatibility.INSUFFICIENT_EVIDENCE,"DATA_PIN_UNESTABLISHED",null);
        // Both the slot and the exact Data definition can constrain a field. A
        // conflicting schema assertion prevents substitution even when slot attributes match.
        String elementDatatype=single(element,data+"logicalDatatype");
        if (field.datatype()!=null && elementDatatype!=null && !field.datatype().equals(elementDatatype))
            return new Condition(slot.getURI(),index,Compatibility.INCOMPATIBLE,"DATA_DATATYPE_DIFFERS",null);
        String[] assertedContext={single(element,data+"elementRole"),single(element,data+"identifierScheme"),
                single(element,data+"fixedUnit"),single(schema,data+"temporalBasis"),single(schema,data+"observedSubject")};
        String[] expected={field.meaning(),field.identifierScheme(),field.unit(),field.temporalBasis(),field.subjectKind()};
        if (result.mapping()!=null) {
            var provider=input ? result.mapping().target() : result.mapping().source();
            if ("ownedElement".equals(provider.kind()) && pin.element().equals(provider.value())
                    && pin.schema().equals(provider.ownerRevision())) expected[0]=single(slot,C+"informationRole");
            if (expected[0]==null && assertedContext[0]!=null)
                return new Condition(slot.getURI(),index,Compatibility.INSUFFICIENT_EVIDENCE,"DATA_ROLE_UNKNOWN",null);
        }
        for (int i=0;i<expected.length;i++) {
            if (expected[i]!=null && assertedContext[i]!=null && !expected[i].equals(assertedContext[i]))
                return new Condition(slot.getURI(),index,Compatibility.INCOMPATIBLE,"DATA_CONTEXT_DIFFERS",null);
        }
        if (pin.dataset()!=null) {
            var dataset=definitions.getResource(pin.dataset());
            if (!revision(dataset,data+"Dataset") || !pin.schema().equals(single(dataset,data+"describedBySchemaRevision")))
                return new Condition(slot.getURI(),index,Compatibility.INSUFFICIENT_EVIDENCE,"DATASET_SCHEMA_PIN_UNESTABLISHED",null);
            if (!pin.dataset().equals(asset)) return new Condition(slot.getURI(),index,Compatibility.INCOMPATIBLE,"DATASET_REVISION_DIFFERS",null);
        }
        if (pin.interval()!=null) return new Condition(slot.getURI(),index,Compatibility.UNSUPPORTED,"AGGREGATION_INTERVAL_UNSUPPORTED",pin);
        String grain=single(schema,data+"observationGrain");
        if (pin.grain()!=null && !pin.grain().equals(grain))
            return new Condition(slot.getURI(),index,grain==null ? Compatibility.INSUFFICIENT_EVIDENCE : Compatibility.INCOMPATIBLE,
                    grain==null ? "OBSERVATION_GRAIN_UNKNOWN" : "OBSERVATION_GRAIN_DIFFERS",pin);
        if (field.aggregationDuration()!=null) {
            String basis=single(schema,data+"temporalBasis");
            var evidence=new DurationEvidence(field.aggregationDuration(),null,
                    grain!=null && grants.contains(grain) ? grain : null, basis!=null && grants.contains(basis) ? basis : null);
            var valuesOnSchema=objects(schema,data+"aggregationDuration");
            if (valuesOnSchema.isEmpty()) return new Condition(slot.getURI(),index,Compatibility.INSUFFICIENT_EVIDENCE,
                    prefix+"AGGREGATION_DURATION_MISSING",pin,result.mapping(),null,evidence);
            if (valuesOnSchema.size()==1 && valuesOnSchema.getFirst().isLiteral()) {
                var literal=valuesOnSchema.getFirst().asLiteral();
                if (org.karabakom.data.AggregationDuration.DATATYPE.equals(literal.getDatatypeURI())) {
                    try {
                        var declared=org.karabakom.data.AggregationDuration.parse(literal.getLexicalForm());
                        boolean equal=declared.equals(org.karabakom.data.AggregationDuration.parse(field.aggregationDuration()));
                        return new Condition(slot.getURI(),index,equal ? Compatibility.ESTABLISHED : Compatibility.INCOMPATIBLE,
                                equal ? prefix+"AGGREGATION_DURATION_EQUAL" : prefix+"AGGREGATION_DURATION_DIFFERS",pin,result.mapping(),null,
                                evidence.withDeclared(literal.getLexicalForm()));
                    } catch (IllegalArgumentException invalid) {
                        // A corrupt retained assertion cannot establish compatibility.
                    }
                }
            }
            return new Condition(slot.getURI(),index,Compatibility.INSUFFICIENT_EVIDENCE,prefix+"AGGREGATION_DURATION_INVALID",pin,result.mapping(),null,evidence);
        }
        // Keep the directed semantic explanation when this same slot also satisfies its historical pin.
        String code=result.mapping()==null ? prefix+"DATA_PIN_MATCH" : result.code();
        return new Condition(slot.getURI(),index,Compatibility.ESTABLISHED,code,pin,result.mapping());
    }

    private static boolean revision(Resource revision,String type) {
        String stable=single(revision,K+"isVersionOf");
        return stable!=null && revision.hasProperty(RDF.type,revision.getModel().getResource(K+"ResourceVersion"))
                && revision.getModel().getResource(stable).hasProperty(RDF.type,revision.getModel().getResource(type));
    }

    static String dataReference(Resource slot,Model definitions,Set<String> grants) {
        String found=null;
        for (var node : objects(slot,K+"hasSemanticReference")) {
            if (!node.isURIResource()) continue;
            String id=node.asResource().getURI();
            if (!grants.contains(id) || !(K+"NAMED_INDIVIDUAL").equals(single(definitions.getResource(id),K+"referencedTermKind"))) continue;
            if (found!=null) return null;
            found=id;
        }
        return found;
    }

    private static List<RDFNode> objects(Resource resource,String property) {
        return resource.getModel().listObjectsOfProperty(resource,resource.getModel().getProperty(property)).toList();
    }

    /** Use the same priority and canonical reference resolution as field comparison. */
    static void choices(Resource contract,Set<String> grants,Map<String,String> inputs,Map<String,String> outputs) {
        var parameters = objects(contract,C+"hasParameter");
        if (parameters.size()>64) throw new IllegalStateException("DISCOVERY_LIMIT");
        for (var node : parameters) {
            if (!node.isURIResource() || !grants.contains(node.asResource().getURI())) continue;
            var slot = node.asResource();
            if (!slot.hasProperty(RDF.type,contract.getModel().getResource(C+"ContractParameter"))) continue;
            String direction = single(slot,C+"direction");
            var target = (C+"INPUT").equals(direction) ? inputs : (C+"OUTPUT").equals(direction) ? outputs : null;
            if (target==null) continue;
            String meaning=publishedMeaning(slot,grants);
            if (meaning==null) continue;
            try { identifiers(meaning); } catch (IllegalArgumentException unsupported) { continue; }
            String label = single(slot,org.apache.jena.vocabulary.RDFS.label.getURI());
            if (label==null || label.isBlank() || label.length()>160)
                label = meaning.replaceFirst("^.*[:/#]","");
            if (label.isBlank()) label = meaning;
            target.merge(meaning,label,(a,b) -> a.compareTo(b)<=0 ? a : b);
            if (inputs.size()+outputs.size()>512) throw new IllegalStateException("DISCOVERY_LIMIT");
        }
    }

    static String publishedMeaning(Resource slot,Set<String> grants) {
        if (!slot.hasProperty(slot.getModel().getProperty(C+"informationRole")))
            return equivalentMeaning(slot,grants,null);
        var meaning=single(slot,C+"informationRole");
        return meaning!=null && grants.contains(meaning) ? meaning : null;
    }

    /** Resolve an exact citation or agreeing canonical meaning. Every citation must
     * be visible and typed; an unselected conflict remains unresolved. */
    private static String equivalentMeaning(Resource slot,Set<String> grants,String requested) {
        String term=null, kind=null, ontology=null;
        var citations=objects(slot,K+"hasSemanticReference");
        boolean exactCitation=requested!=null && citations.stream().anyMatch(node ->
                node.isURIResource() && node.asResource().getURI().equals(requested));
        for (var node:citations) {
            if (!node.isURIResource() || !grants.contains(node.asResource().getURI())) return null;
            var reference=node.asResource();
            String foundTerm=single(reference,K+"referencedTermIRI");
            String foundKind=single(reference,K+"referencedTermKind");
            String foundOntology=single(reference,K+"referencedOntologyIRI");
            if (!reference.hasProperty(RDF.type,slot.getModel().getResource(K+"SemanticReference"))
                    || foundTerm==null || foundKind==null) return null;
            if (!exactCitation && (term!=null && !term.equals(foundTerm)
                    || kind!=null && !kind.equals(foundKind)
                    || ontology!=null && foundOntology!=null && !ontology.equals(foundOntology))) return null;
            term=foundTerm;
            kind=foundKind;
            if (foundOntology!=null) ontology=foundOntology;
        }
        return exactCitation ? requested : term;
    }

    static String single(Resource resource,String property) {
        var nodes = objects(resource,property);
        if (nodes.size()!=1) return null;
        var node = nodes.getFirst();
        if (node.isURIResource()) return node.asResource().getURI();
        return node.isLiteral() ? node.asLiteral().getLexicalForm() : null;
    }
}
