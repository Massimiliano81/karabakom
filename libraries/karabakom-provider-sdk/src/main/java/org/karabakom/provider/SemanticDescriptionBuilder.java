// SPDX-License-Identifier: Apache-2.0
package org.karabakom.provider;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.*;
import javax.xml.datatype.DatatypeConstants;
import javax.xml.datatype.DatatypeFactory;

/** Single-threaded authoring of explicit native instance statements. All subjects and
 * historical pins are caller assigned. This bounded writer emits one named-graph quad per
 * line and accepts only absolute ASCII URI spellings and selected literal forms. Build
 * a fresh envelope after deliberate edits. Server-side ontology, ownership, citation
 * and publication checks still apply to every generated description. */
public final class SemanticDescriptionBuilder {
    /** Namespace of the seven native ontology modules. */
    public static final String ROOT = "https://karabakom.org/karabakom/ontology/";
    private static final String TYPE = "http://www.w3.org/1999/02/22-rdf-syntax-ns#type";
    private static final String LABEL = "http://www.w3.org/2000/01/rdf-schema#label";
    private static final String COMMENT = "http://www.w3.org/2000/01/rdf-schema#comment";
    private static final Properties VOCABULARY = vocabulary();
    private final StringBuilder document = new StringBuilder();
    private final Map<String,Graph> roles = new HashMap<>();
    private final Map<String,String> versions = new HashMap<>();
    private final Map<String,String> identifiers = new HashMap<>();
    private final Set<String> revisions = new HashSet<>();
    private final Set<String> references = new HashSet<>();
    private final Set<String> typed = new HashSet<>();
    private final Set<String> requireType = new HashSet<>();
    private int count;

    /** Named graph roles admitted by the v1 envelope. */
    public enum Graph { ASSERTIONS, GOVERNANCE }

    private static Properties vocabulary() {
        var terms = new Properties();
        try (var stream = SemanticDescriptionBuilder.class.getResourceAsStream("native-terms.properties")) {
            terms.load(stream);
        } catch (java.io.IOException failure) { throw new ExceptionInInitializerError(failure); }
        return terms;
    }

    private static String term(String name, String kind) {
        if (!kind.equals(VOCABULARY.getProperty(name))) throw new IllegalArgumentException("Unknown native " + kind);
        return ROOT + name;
    }

    private static String iri(String value) {
        URI uri;
        try { uri = URI.create(value); }
        catch (IllegalArgumentException invalid) { throw new IllegalArgumentException("Invalid IRI"); }
        if (!uri.isAbsolute() || !uri.toASCIIString().equals(value) || value.length() > 1024)
            throw new IllegalArgumentException("Expected a bounded absolute ASCII URI");
        return "<" + value + ">";
    }

    /** Assert an explicit native class using its module/localName. */
    public SemanticDescriptionBuilder type(Graph graph, String subject, String nativeClass) {
        if (nativeClass.equals("core/SemanticReference") && !references.contains(subject) && references.size() >= 16)
            throw new IllegalArgumentException("Too many semantic references");
        add(graph,subject,TYPE,iri(term(nativeClass,"Class")));
        typed.add(subject);
        if (nativeClass.equals("core/SemanticReference")) references.add(subject);
        if (Set.of("core/ResourceVersion","mapping/MappingRevision").contains(nativeClass)) revisions.add(subject);
        return this;
    }

    /** Link resources through a native object property, preserving the exact object IRI. */
    public SemanticDescriptionBuilder link(Graph graph, String subject, String property, String target) {
        if (property.equals("core/isVersionOf") && !versions.getOrDefault(subject,target).equals(target))
            throw new IllegalArgumentException("Revision has conflicting stable identities");
        add(graph,subject,term(property,"ObjectProperty"),iri(target));
        if (property.equals("core/isVersionOf")) versions.put(subject,target);
        return this;
    }

    /** Declare a bounded technical JSON schema on an existing binding revision. A schema
     * describes the whole direction, including nested structure and required properties.
     * The server validates its content and its correspondence selectors before qualification. */
    public SemanticDescriptionBuilder technicalSchema(String bindingRevision, boolean input,
            String dialect, String schemaJson) {
        if (schemaJson == null || schemaJson.isBlank() || schemaJson.length() > 2048)
            throw new IllegalArgumentException("Invalid technical schema");
        literal(Graph.ASSERTIONS,bindingRevision,"interface/technicalSchemaDialect",dialect,"string");
        return literal(Graph.ASSERTIONS,bindingRevision,
                input ? "interface/technicalInputSchema" : "interface/technicalOutputSchema",schemaJson,"string");
    }

    /** Explicitly declare that one technical direction has no positions. */
    public SemanticDescriptionBuilder emptyTechnicalDirection(String bindingRevision, boolean input) {
        return literal(Graph.ASSERTIONS,bindingRevision,
                input ? "interface/emptyTechnicalInput" : "interface/emptyTechnicalOutput","true","boolean");
    }

    /** Bind a technical selector to a semantic slot without borrowing the slot's datatype
     * as technical schema evidence. The selector is interpreted under the direction schema. */
    public SemanticDescriptionBuilder technicalCorrespondence(String bindingRevision, String correspondence,
            String contractSlot, String location, String selector, String notation) {
        if (!Set.of("PATH","QUERY","ARGUMENT","RESULT","MESSAGE_INPUT","MESSAGE_OUTPUT").contains(location))
            throw new IllegalArgumentException("Invalid technical location");
        return type(Graph.ASSERTIONS,correspondence,"interface/ParameterCorrespondence")
                .link(Graph.ASSERTIONS,bindingRevision,"interface/hasCorrespondence",correspondence)
                .link(Graph.ASSERTIONS,correspondence,"interface/contractSlot",contractSlot)
                .link(Graph.ASSERTIONS,correspondence,"interface/location",ROOT+"interface/"+location)
                .literal(Graph.ASSERTIONS,correspondence,"interface/selector",selector,"string")
                .literal(Graph.ASSERTIONS,correspondence,"interface/selectorNotation",notation,"string");
    }

    /** Name a repeated technical container whose selector points to an array schema. */
    public SemanticDescriptionBuilder technicalContainer(String bindingRevision, String container,
            String location, String selector, String notation) {
        if (!Set.of("PATH","QUERY","ARGUMENT","RESULT","MESSAGE_INPUT","MESSAGE_OUTPUT").contains(location))
            throw new IllegalArgumentException("Invalid technical location");
        return type(Graph.ASSERTIONS,container,"interface/ObservationContainer")
                .link(Graph.ASSERTIONS,bindingRevision,"interface/hasContainer",container)
                .link(Graph.ASSERTIONS,container,"interface/location",ROOT+"interface/"+location)
                .literal(Graph.ASSERTIONS,container,"interface/selector",selector,"string")
                .literal(Graph.ASSERTIONS,container,"interface/selectorNotation",notation,"string");
    }

    /** Bind a slot to a selector relative to one declared repeated container occurrence. */
    public SemanticDescriptionBuilder technicalCorrespondenceWithinContainer(String bindingRevision,
            String correspondence, String contractSlot, String container, String location,
            String selector, String notation) {
        return technicalCorrespondence(bindingRevision,correspondence,contractSlot,location,selector,notation)
                .link(Graph.ASSERTIONS,correspondence,"interface/withinContainer",container);
    }

    /** Declare the fixed elapsed window of one immutable Data schema revision. Retains the
     * lexical form, including fractional seconds. Scope and immutability are checked at publication. */
    public SemanticDescriptionBuilder aggregationDuration(String schemaRevision, String lexical) {
        return literal(Graph.ASSERTIONS,schemaRevision,"data/aggregationDuration",lexical,"dayTimeDuration");
    }

    /** Add an explicit native datatype property with a supported XSD local datatype name. */
    public SemanticDescriptionBuilder literal(Graph graph, String subject, String property, String value, String datatype) {
        if (property.equals("data/aggregationDuration") != datatype.equals("dayTimeDuration"))
            throw new IllegalArgumentException("Unsupported typed literal");
        boolean valid = switch (datatype) {
            case "dayTimeDuration" -> {
                org.karabakom.data.AggregationDuration.parse(value);
                yield true;
            }
            case "string" -> true;
            case "integer" -> value.matches("[+-]?[0-9]+");
            case "nonNegativeInteger" -> value.matches("[+]?[0-9]+");
            case "decimal" -> value.matches("[+-]?(?:[0-9]+(?:\\.[0-9]*)?|\\.[0-9]+)");
            case "boolean" -> Set.of("true","false","1","0").contains(value);
            case "dateTimeStamp" -> {
                var date = DatatypeFactory.newDefaultInstance().newXMLGregorianCalendar(value);
                yield date.isValid() && date.getTimezone() != DatatypeConstants.FIELD_UNDEFINED
                        && DatatypeConstants.DATETIME.equals(date.getXMLSchemaType());
            }
            case "anyURI" -> { iri(value); yield true; }
            default -> false;
        };
        if (!valid) throw new IllegalArgumentException("Unsupported typed literal");
        if (property.equals("core/versionIdentifier") && !identifiers.getOrDefault(subject,value).equals(value))
            throw new IllegalArgumentException("Revision has conflicting version identifiers");
        add(graph,subject,term(property,"DatatypeProperty"),quote(value)
                + "^^<http://www.w3.org/2001/XMLSchema#" + datatype + ">");
        if (property.equals("core/versionIdentifier")) identifiers.put(subject,value);
        return this;
    }

    /** Add an RDFS label with an optional language tag. */
    public SemanticDescriptionBuilder label(Graph graph, String subject, String value, String language) {
        if (language.length() > 8192 || !language.isEmpty() && !language.matches("[a-zA-Z]++(?:-[a-zA-Z0-9]++)*+"))
            throw new IllegalArgumentException("Invalid language tag");
        return add(graph,subject,LABEL,quote(value) + (language.isEmpty() ? "" : "@" + language));
    }

    /** Add a bounded English technical description to the Native operation evidence. */
    public SemanticDescriptionBuilder comment(Graph graph, String subject, String value) {
        return add(graph, subject, COMMENT, quote(value) + "@en");
    }

    private static String quote(String value) {
        if (value.length() > 2048) throw new IllegalArgumentException("Literal too long");
        var out = new StringBuilder("\"");
        value.codePoints().forEach(cp -> {
            switch (cp) {
                case '\\' -> out.append("\\\\");
                case '"' -> out.append("\\\"");
                case '\n' -> out.append("\\n");
                case '\r' -> out.append("\\r");
                case '\t' -> out.append("\\t");
                default -> {
                    if (cp >= 0xd800 && cp <= 0xdfff) throw new IllegalArgumentException("Unpaired surrogate");
                    if (cp < 32 || cp == 127) out.append("\\u%04X".formatted(cp));
                    else out.appendCodePoint(cp);
                }
            }
        });
        return out.append('"').toString();
    }

    private SemanticDescriptionBuilder add(Graph graph, String subject, String predicate, String object) {
        Objects.requireNonNull(graph);
        String line = iri(subject) + " " + iri(predicate) + " " + object + " <urn:registration:"
                + graph.name().toLowerCase(Locale.ROOT) + "> .\n";
        if (!subject.startsWith("urn:") || subject.startsWith("urn:karabakom:") || subject.length() > 512
                || roles.getOrDefault(subject,graph) != graph || count >= 512 || line.length() > 8193
                || document.length() + line.length() > 131072 || line.contains("<<"))
            throw new IllegalArgumentException("Unsupported registration quad");
        roles.put(subject,graph);
        if (!predicate.equals(ROOT+"core/hasSemanticReference")) requireType.add(subject);
        document.append(line);
        count++;
        return this;
    }

    /** Snapshot the statements and bind them to one exact composition and idempotency key. */
    public PreparedRegistration prepare(String composition, String key) {
        if (!typed.containsAll(requireType)) throw new IllegalArgumentException("Expected explicit subject type");
        if (versions.isEmpty() || !revisions.containsAll(versions.keySet()))
            throw new IllegalArgumentException("Expected explicitly typed resource revision");
        var seen = new HashSet<List<String>>();
        for (var entry : versions.entrySet()) {
            String version = identifiers.get(entry.getKey());
            if (version != null && !seen.add(List.of(entry.getValue(),version)))
                throw new IllegalArgumentException("Conflicting revision identity");
        }
        return new PreparedRegistration(composition,key,document.toString().getBytes(StandardCharsets.UTF_8));
    }
}
