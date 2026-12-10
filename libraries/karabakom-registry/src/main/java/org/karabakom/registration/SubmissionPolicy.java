// SPDX-License-Identifier: Apache-2.0
package org.karabakom.registration;

import java.io.ByteArrayInputStream;
import java.nio.ByteBuffer;
import java.nio.charset.*;
import java.util.*;
import org.apache.jena.graph.Node;
import org.apache.jena.rdf.model.*;
import org.apache.jena.riot.*;
import org.apache.jena.riot.system.*;
import org.apache.jena.sparql.core.Quad;
import org.apache.jena.vocabulary.*;
import org.karabakom.engine.ontology.OntologyResourceLoader;

/** Positive instance admission vocabulary derived only from the seven packaged native
 * modules. External input is an in-memory N-Quads stream with absolute names. Each
 * request owns its model. Effects include subjects and ownership-sensitive relationship endpoints.
 * Only explicit read-only references and designation predicates can omit an object grant. */
public final class SubmissionPolicy {
    static final int MAX_BYTES = 131072, MAX_QUADS = 512;
    static final String MEDIA = "application/n-quads";
    static final String ROOT = "https://karabakom.org/karabakom/ontology/";
    // These predicates qualify the subject using a designation. Their object occurrence
    // never defines the designation, authorizes its issuer, or changes its membership.
    private static final Set<String> DESIGNATIONS = Set.of(
            "capability/identifierScheme","capability/subjectKind","capability/informationRole","capability/temporalBasis",
            "capability/unit","data/observedSubject","data/observationGrain","data/temporalBasis","data/elementRole",
            "data/identifierScheme","data/namingAuthority","data/fixedUnit","mapping/designation","mapping/businessPurpose",
            "mapping/informationRole","mapping/identifierScheme","mapping/unit","mapping/observationDate",
            "mapping/observationGrain","mapping/temporalBasis","mapping/observedSubject",
            "governance/purpose","governance/authorityRole","governance/responsibilityRole","governance/scope",
            "governance/requiredPermission","governance/securityScheme","governance/classification",
            "governance/classificationScheme","governance/consumerCategory","governance/representation");
    private static final String MAPPING = "https://karabakom.org/karabakom/ontology/mapping/";
    private static final Set<String> MAPPING_DESCRIPTION = Set.of("source","target","relation","context",
            "stableResource","resourceRevision","ownedElement","ownerRevision","designation","endpointRole",
            "businessPurpose","observedSubject","informationRole","identifierScheme","namingAuthority","unit",
            "observationDate","observationGrain","temporalBasis","organization");
    private static final Set<String> MAPPING_TERMS = Set.of("SemanticMapping","MappingRevision","MappingEndpoint",
            "MappingContext","MappingRelation","EXACT","CLOSE","BROADER","NARROWER","RELATED");
    private static final Set<String> classes = new HashSet<>(), relations = new HashSet<>(),
            properties = new HashSet<>(), individuals = new HashSet<>();

    /** Whether the object identifies a semantic qualifier without importing its definition. */
    public static boolean designationPredicate(String predicate) {
        return predicate.startsWith(ROOT) && DESIGNATIONS.contains(predicate.substring(ROOT.length()));
    }

    private static final Set<String> stableTypes;
    static {
        var stable=new HashSet<String>();
        stable.add(ROOT+"core/SemanticResource");
        var parents=new HashMap<String,Set<String>>();
        var loader = new OntologyResourceLoader();
        for (String module : List.of("core","asset","capability","data","governance","interface","mapping")) {
            var model = loader.load("ontologies/metamodel/karabakom-" + module + ".ttl");
            try {
                for (var row : model.listStatements(null,RDFS.subClassOf,(RDFNode)null).toList()) {
                    if (row.getSubject().isURIResource() && row.getObject().isURIResource())
                        parents.computeIfAbsent(row.getResource().getURI(),ignored -> new HashSet<>()).add(row.getSubject().getURI());
                }
                for (var row : model.listStatements(null, RDF.type, (RDFNode)null).toList()) {
                    String id = row.getSubject().getURI();
                    if (OWL.Class.equals(row.getObject())) classes.add(id);
                    else if (OWL.ObjectProperty.equals(row.getObject())) relations.add(id);
                    else if (OWL.DatatypeProperty.equals(row.getObject())) properties.add(id);
                    else if (row.getObject().isURIResource() && row.getResource().getURI().startsWith(ROOT)) individuals.add(id);
                }
            } finally { model.close(); }
        }
        var pending=new ArrayDeque<>(stable);
        while (!pending.isEmpty()) {
            for (String subtype : parents.getOrDefault(pending.remove(),Set.of()))
                if (stable.add(subtype)) pending.add(subtype);
        }
        stableTypes=Set.copyOf(stable);
    }

    /** Check the admitted native hierarchy without choosing a revision of the resource. */
    public static boolean stableType(String type) { return stableTypes.contains(type); }

    /** Parse a bounded payload into a fresh caller-owned model and return its complete ownership scope. */
    public Set<String> parse(byte[] bytes, Model model) {
        if (bytes.length > MAX_BYTES) throw new IllegalArgumentException("BODY_TOO_LARGE");
        try {
            var utf8 = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString();
            if (utf8.contains("<<") || utf8.lines().anyMatch(line -> line.length() > 8192))
                throw new IllegalArgumentException("EXCESSIVE_COMPLEXITY");
        } catch (CharacterCodingException invalid) { throw new IllegalArgumentException("MALFORMED_RDF"); }
        var subjects = new HashMap<Node,String>();
        RDFParser.source(new ByteArrayInputStream(bytes)).lang(Lang.NQUADS).strict(true)
                .resolveURIs(false).canonicalValues(false)
                .errorHandler(ErrorHandlerFactory.errorHandlerStrictNoLogging).parse(new StreamRDFBase() {
            int count;
            @Override public void version(String version) { throw prohibited(); }
            @Override public void triple(org.apache.jena.graph.Triple triple) { throw prohibited(); }
            @Override public void quad(Quad q) {
                if (++count > MAX_QUADS) throw new IllegalArgumentException("EXCESSIVE_COMPLEXITY");
                if (!q.getGraph().isURI() || !Set.of("urn:registration:assertions","urn:registration:governance")
                        .contains(q.getGraph().getURI())) throw prohibited();
                var s = q.getSubject();
                var p = q.getPredicate();
                var o = q.getObject();
                if (!s.isURI() || !s.getURI().startsWith("urn:") || s.getURI().startsWith("urn:karabakom:")
                        || s.getURI().length() > 512 || !p.isURI()) throw prohibited();
                String graph = q.getGraph().getURI();
                if (!graph.equals(subjects.getOrDefault(s, graph))) throw prohibited();
                subjects.put(s, graph);
                if (o.isURI() && (o.getURI().length() > 1024 || !java.net.URI.create(o.getURI()).isAbsolute())) throw prohibited();
                if (RDF.type.asNode().equals(p)) {
                    if (!o.isURI() || !classes.contains(o.getURI())) throw prohibited();
                } else if (relations.contains(p.getURI())) {
                    if (!o.isURI()) throw prohibited();
                } else if (properties.contains(p.getURI()) && (ROOT+"data/aggregationDuration").equals(p.getURI())) {
                    if (!o.isLiteral() || !org.karabakom.data.AggregationDuration.DATATYPE.equals(o.getLiteralDatatypeURI()))
                        throw prohibited();
                    org.karabakom.data.AggregationDuration.parse(o.getLiteralLexicalForm());
                } else if (properties.contains(p.getURI()) || RDFS.label.asNode().equals(p)
                        || RDFS.comment.asNode().equals(p)) {
                    if (!o.isLiteral() || o.getLiteralLexicalForm().length() > 2048 ||
                            !o.getLiteralLanguage().isEmpty() && !RDFS.label.asNode().equals(p)
                                    && !RDFS.comment.asNode().equals(p) ||
                            !Set.of(XSD.getURI()+"string", XSD.getURI()+"integer", XSD.getURI()+"decimal",
                                    XSD.getURI()+"boolean", XSD.getURI()+"dateTimeStamp", XSD.getURI()+"anyURI",
                                    XSD.getURI()+"nonNegativeInteger", RDF.langString.getURI()).contains(o.getLiteralDatatypeURI()))
                        throw prohibited();
                } else throw prohibited();
                model.getGraph().add(q.asTriple());
            }
        });
        if (model.isEmpty() || !model.contains(null, model.getProperty(ROOT+"core/isVersionOf")))
            throw new IllegalArgumentException("SEMANTIC_ADMISSION_FAILED");
        if (model.listSubjectsWithProperty(RDF.type,model.getResource(ROOT+"core/SemanticReference")).toList().size() > 16)
            throw new IllegalArgumentException("EXCESSIVE_COMPLEXITY");
        var affected = new TreeSet<String>();
        for (var row : model.listStatements().toList()) {
            affected.add(row.getSubject().getURI());
            if (!row.getSubject().hasProperty(RDF.type) && !row.getPredicate().getURI().equals(ROOT+"core/hasSemanticReference"))
                throw prohibited();
            if (row.getPredicate().getURI().startsWith(ROOT+"core/referenced") &&
                    !row.getSubject().hasProperty(RDF.type,model.getResource(ROOT+"core/SemanticReference")))
                throw prohibited();
            if (row.getPredicate().getURI().equals(ROOT+"core/isVersionOf") &&
                    !(row.getSubject().hasProperty(RDF.type,model.getResource(ROOT+"core/ResourceVersion")) ||
                      row.getSubject().hasProperty(RDF.type,model.getResource(ROOT+"mapping/MappingRevision"))))
                throw prohibited();
            if (row.getObject().isURIResource() && !RDF.type.equals(row.getPredicate())
                    && !Set.of(ROOT+"core/hasSemanticReference",ROOT+"core/supersedesVersion",ROOT+"asset/dependsOnAsset",
                            ROOT+"capability/commitsToContractRevision",ROOT+"interface/implementsContractRevision")
                            .contains(row.getPredicate().getURI())
                    && !individuals.contains(row.getResource().getURI()) && !subjects.containsKey(row.getResource().asNode())
                    && !(row.getResource().getURI().startsWith("urn:") && designationPredicate(row.getPredicate().getURI()))) {
                if (!row.getResource().getURI().startsWith("urn:")
                        && !qualifiedCanonicalCapability(model,row)) throw prohibited();
                if (qualifiedCanonicalCapability(model,row)) continue;
                affected.add(row.getResource().getURI());
            }
        }
        return Collections.unmodifiableSet(affected);
    }

    private static boolean qualifiedCanonicalCapability(Model model, org.apache.jena.rdf.model.Statement row) {
        if (!row.getPredicate().getURI().equals(ROOT+"capability/realizesCapability")
                || !row.getObject().isURIResource()) return false;
        var references = model.listObjectsOfProperty(row.getSubject(),
                model.getProperty(ROOT+"core/hasSemanticReference"));
        try {
            while (references.hasNext()) {
                var ref = references.next();
                if (!ref.isResource()) continue;
                var resource = ref.asResource();
                if (resource.hasProperty(model.getProperty(ROOT+"core/referencedTermIRI"),
                            model.createTypedLiteral(row.getResource().getURI(),
                                    org.apache.jena.datatypes.xsd.XSDDatatype.XSDanyURI))
                        && resource.hasProperty(model.getProperty(ROOT+"core/referencedTermKind"),
                                model.getResource(ROOT+"core/CAPABILITY"))
                        && resource.hasProperty(model.getProperty(ROOT+"core/referencedVocabularyGraphIRI"))
                        && resource.hasProperty(model.getProperty(ROOT+"core/referencedVocabularySnapshotIRI")))
                    return true;
            }
            return false;
        } finally { references.close(); }
    }

    /** Check the provider mapping vocabulary at intake and again before publication.
     * Retained submissions can still be parsed for authorized inspection and rejection. */
    public static void requireMappingProposal(Model assertions) {
        for (var statement : assertions.listStatements().toList()) {
            String predicate = statement.getPredicate().getURI();
            String object = statement.getObject().isURIResource() ? statement.getResource().getURI() : "";
            if (predicate.startsWith(MAPPING) && !MAPPING_DESCRIPTION.contains(predicate.substring(MAPPING.length()))
                    || object.startsWith(MAPPING) && !MAPPING_TERMS.contains(object.substring(MAPPING.length())))
                throw prohibited();
        }
    }

    private static IllegalArgumentException prohibited() { return new IllegalArgumentException("PROHIBITED_ASSERTION"); }
}
