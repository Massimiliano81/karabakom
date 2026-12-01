// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.ontology;

import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Map;
import org.apache.jena.rdf.model.Resource;
import org.apache.jena.vocabulary.*;

/** Checks an edition-pinned external term citation against the declaring document.
 * The caller supplies the source classification's release and the edition manifest
 * entry. Both ontology aliases must resolve locally to the pinned document. A
 * successful check identifies a declaration, without inferring substitutability,
 * endorsement, or permission to use the referenced term. */
public final class SemanticReferenceVerifier {
    private static final String CORE = "https://karabakom.org/karabakom/ontology/core/";
    private static final Map<String,Resource> TYPES = Map.of("OBJECT_PROPERTY", OWL.ObjectProperty,
            "CLASS", OWL.Class, "DATATYPE_PROPERTY", OWL.DatatypeProperty, "ANNOTATION_PROPERTY", OWL.AnnotationProperty,
            "NAMED_INDIVIDUAL", OWL2.NamedIndividual, "DATATYPE", RDFS.Datatype);

    private SemanticReferenceVerifier() {}

    /** Verifies the manifest fields, original-byte digest, ontology header, source
     * release and term kind. Only the single referenced document is parsed here. */
    public static void verify(OntologyResolver resolver, OntologyResourceLoader resources, Resource reference,
            Map<String,String> pin, String sourceRelease) throws IOException {
        var edition = reference.getModel();
        var fields = Map.of("ontology", "referencedOntologyIRI", "version", "referencedOntologyVersionIRI",
                "release", "referencedOntologyRelease", "term", "referencedTermIRI", "sha256", "sourceDocumentDigest");
        for (var field : fields.entrySet()) {
            var value = reference.getRequiredProperty(edition.getProperty(CORE + field.getValue())).getString();
            require(value.equals(pin.get(field.getKey())), reference, field.getKey());
        }
        String kind = pin.get("kind");
        require(reference.hasProperty(edition.getProperty(CORE + "referencedTermKind"), edition.getResource(CORE + kind)),
                reference, "kind");
        require(pin.get("release").equals(sourceRelease), reference, "release");
        String ontology = pin.get("ontology");
        String version = pin.get("version");
        var document = resolver.resolve(version);
        String path = document.resourcePath();
        require(path.equals(pin.get("path")) && path.equals(resolver.resolve(ontology).resourcePath()), reference, "path");
        try (var stream = resources.openLocalResource(path)) {
            var hash = MessageDigest.getInstance("SHA-256").digest(stream.readAllBytes());
            require(HexFormat.of().formatHex(hash).equals(pin.get("sha256")), reference, "sha256");
        } catch (NoSuchAlgorithmException impossible) { throw new AssertionError(impossible); }
        var source = resources.load(path, document.language().orElseThrow(), version);
        try {
            var header = source.getResource(ontology);
            require(header.hasProperty(RDF.type, OWL.Ontology)
                    && header.hasProperty(OWL2.versionIRI, source.getResource(version)), reference, "ontology/version");
            verifyDeclaration(source, reference, kind, pin.get("term"));
        } finally { source.close(); }
    }

    /** Checks the exact OWL term kind in the declaring document for a selected citation. */
    public static void verifyDeclaration(org.apache.jena.rdf.model.Model source, Resource reference,
            String kind, String term) {
        require(TYPES.containsKey(kind) && source.getResource(term).hasProperty(RDF.type, TYPES.get(kind)),
                reference, "term declaration");
    }

    private static void require(boolean valid, Resource reference, String field) {
        if (!valid) throw new IllegalArgumentException("Invalid citation " + reference + " (" + field + ")");
    }
}
