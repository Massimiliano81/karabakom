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
    private final Set<String> classes = new HashSet<>(), relations = new HashSet<>(),
            properties = new HashSet<>(), individuals = new HashSet<>();

    /** Load the closed instance vocabulary from packaged native modules. */
    public SubmissionPolicy() {
        var loader = new OntologyResourceLoader();
        for (String module : List.of("core","asset","capability","data","governance","interface","mapping")) {
            var model = loader.load("ontologies/metamodel/karabakom-" + module + ".ttl");
            try {
                for (var row : model.listStatements(null, RDF.type, (RDFNode)null).toList()) {
                    String id = row.getSubject().getURI();
                    if (OWL.Class.equals(row.getObject())) classes.add(id);
                    else if (OWL.ObjectProperty.equals(row.getObject())) relations.add(id);
                    else if (OWL.DatatypeProperty.equals(row.getObject())) properties.add(id);
                    else if (row.getObject().isURIResource() && row.getResource().getURI().startsWith(ROOT)) individuals.add(id);
                }
            } finally { model.close(); }
        }
    }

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
                } else if (properties.contains(p.getURI()) || RDFS.label.asNode().equals(p)) {
                    if (!o.isLiteral() || o.getLiteralLexicalForm().length() > 2048 ||
                            !o.getLiteralLanguage().isEmpty() && !RDFS.label.asNode().equals(p) ||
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
                    && !(row.getResource().getURI().startsWith("urn:") && row.getPredicate().getURI().startsWith(ROOT)
                    && DESIGNATIONS.contains(row.getPredicate().getURI().substring(ROOT.length())))) {
                if (!row.getResource().getURI().startsWith("urn:")) throw prohibited();
                affected.add(row.getResource().getURI());
            }
        }
        return Collections.unmodifiableSet(affected);
    }

    private static IllegalArgumentException prohibited() { return new IllegalArgumentException("PROHIBITED_ASSERTION"); }
}
