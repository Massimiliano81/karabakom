// SPDX-License-Identifier: Apache-2.0
package org.karabakom.discovery;

import java.util.*;
import org.apache.jena.rdf.model.*;

/** Authorized asserted technical metadata for one exact binding. Operation and endpoint subjects
 * require separate grants. A correspondence survives projection only when both the correspondence
 * and its pinned contract slot are visible. Literal values are data; discovery never resolves,
 * probes or invokes an address. Absence of a published field leaves its value unknown. */
public record TechnicalBinding(String operation, String protocol, String operationIdentifier,
                               String method, String routeTemplate, String endpoint,
                               List<Field> fields, List<String> unsupportedSlots,String inputMediaType,String outputMediaType,
                               String advertisedSkill,String advertisedAgent,String transport,String declarationStatus,
                               String securityMetadata) {
    /** Preserve the A2A projection constructor before security metadata was added. */
    public TechnicalBinding(String operation,String protocol,String operationIdentifier,String method,String routeTemplate,
                            String endpoint,List<Field> fields,List<String> unsupportedSlots,String inputMediaType,
                            String outputMediaType,String advertisedSkill,String advertisedAgent,String transport,
                            String declarationStatus) {
        this(operation,protocol,operationIdentifier,method,routeTemplate,endpoint,fields,unsupportedSlots,
                inputMediaType,outputMediaType,advertisedSkill,advertisedAgent,transport,declarationStatus,null);
    }
    /** Preserve the previously published projection constructor. */
    public TechnicalBinding(String operation,String protocol,String operationIdentifier,String method,String routeTemplate,
                            String endpoint,List<Field> fields,List<String> unsupportedSlots,String inputMediaType,
                            String outputMediaType) {
        this(operation,protocol,operationIdentifier,method,routeTemplate,endpoint,fields,unsupportedSlots,
                inputMediaType,outputMediaType,null,null,null,null,null);
    }
    /** Retain the initial projection constructor. */
    public TechnicalBinding(String operation,String protocol,String operationIdentifier,String method,String routeTemplate,
                            String endpoint,List<Field> fields,List<String> unsupportedSlots) {
        this(operation,protocol,operationIdentifier,method,routeTemplate,endpoint,fields,unsupportedSlots,null,null);
    }
    private static final String I = "https://karabakom.org/karabakom/ontology/interface/";
    /** A published selector scoped to its exact correspondence and contract parameter. */
    public record Field(String correspondence,String slot,String location,String notation,String selector,boolean grouped,Container container) {
        /** Retain the grouped-field projection where the container was opaque. */
        public Field(String correspondence,String slot,String location,String notation,String selector,boolean grouped) {
            this(correspondence,slot,location,notation,selector,grouped,null);
        }
        public Field(String correspondence,String slot,String location,String notation,String selector) {
            this(correspondence,slot,location,notation,selector,false);
        }
    }
    /** The exact binding-owned repeating container. Member selectors are relative to one occurrence. */
    public record Container(String identity,String location,String notation,String selector) {}

    public TechnicalBinding { fields = List.copyOf(fields); unsupportedSlots = List.copyOf(unsupportedSlots); }

    static TechnicalBinding inspect(Model model,String binding,Set<String> grants) {
        var subject = model.getResource(binding);
        var operation = granted(subject,"usesOperation",grants);
        if (operation == null) return null;
        var endpoint = granted(operation,"usesEndpoint",grants);
        var specification = granted(operation,"specifiedBy",grants);
        String protocol = term(operation,"protocol");
        if (!Set.of(I+"REST",I+"MCP",I+"A2A").contains(Objects.toString(protocol,""))) protocol = null;
        var fields = new ArrayList<Field>();
        for (String id : visible(subject,"hasCorrespondence",grants)) {
            if (fields.size()>=32) throw new IllegalStateException("DISCOVERY_LIMIT");
            var field = model.getResource(id);
            var slot = granted(field,"contractSlot",grants);
            if (slot != null) {
                String location = term(field,"location");
                if (!Set.of(I+"PATH",I+"QUERY",I+"ARGUMENT",I+"RESULT",I+"MESSAGE_INPUT",I+"MESSAGE_OUTPUT")
                        .contains(Objects.toString(location,""))) location = null;
                boolean grouped=field.hasProperty(model.getProperty(I+"withinContainer"));
                var owner=granted(field,"withinContainer",grants);
                Container container=null;
                if (owner!=null && location!=null && subject.hasProperty(model.getProperty(I+"hasContainer"),owner)
                        && owner.hasProperty(org.apache.jena.vocabulary.RDF.type,model.getResource(I+"ObservationContainer"))
                        && location.equals(term(owner,"location"))) {
                    container=new Container(owner.getURI(),location,literal(owner,"selectorNotation"),literal(owner,"selector"));
                }
                fields.add(new Field(id,slot.getURI(),location,literal(field,"selectorNotation"),literal(field,"selector"),grouped,container));
            }
        }
        return new TechnicalBinding(operation.getURI(),protocol,literal(operation,"operationIdentifier"),
                literal(operation,"httpMethod"),literal(operation,"routeTemplate"),endpoint==null ? null : literal(endpoint,"accessLocation"),
                fields,visible(subject,"unsupportedSlot",grants),literal(operation,"inputMediaType"),literal(operation,"outputMediaType"),
                literal(operation,"advertisedSkill"),specification==null ? null : label(specification),
                endpoint==null ? null : literal(endpoint,"transport"),
                I.concat("A2A").equals(protocol) ? "PUBLISHED_DECLARATION_UNVERIFIED" : null,
                literal(operation,"securityMetadata"));
    }

    private static Resource granted(Resource subject,String predicate,Set<String> grants) {
        String id = term(subject,predicate);
        return id != null && grants.contains(id) ? subject.getModel().getResource(id) : null;
    }

    private static List<String> visible(Resource subject,String predicate,Set<String> grants) {
        return subject.getModel().listObjectsOfProperty(subject,subject.getModel().getProperty(I+predicate)).toList().stream()
                .filter(RDFNode::isURIResource).map(node -> node.asResource().getURI()).filter(grants::contains).sorted().toList();
    }

    private static RDFNode single(Resource subject,String predicate) {
        var nodes = subject.getModel().listObjectsOfProperty(subject,subject.getModel().getProperty(I+predicate)).toList();
        return nodes.size()==1 ? nodes.getFirst() : null;
    }

    private static String term(Resource subject,String predicate) {
        var value = single(subject,predicate);
        return value != null && value.isURIResource() ? value.asResource().getURI() : null;
    }

    private static String literal(Resource subject,String predicate) {
        var value = single(subject,predicate);
        return value != null && value.isLiteral() ? value.asLiteral().getLexicalForm() : null;
    }

    private static String label(Resource subject) {
        var labels=subject.getModel().listObjectsOfProperty(subject,org.apache.jena.vocabulary.RDFS.label).toList();
        return labels.size()==1 && labels.getFirst().isLiteral() ? labels.getFirst().asLiteral().getLexicalForm() : null;
    }
}
