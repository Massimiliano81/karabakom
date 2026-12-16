// SPDX-License-Identifier: Apache-2.0
package org.karabakom.persistence;

import java.io.*;
import java.security.*;
import java.util.HexFormat;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import org.apache.jena.query.Dataset;
import org.apache.jena.rdf.model.*;
import org.apache.jena.vocabulary.RDF;
import org.apache.jena.vocabulary.OWL;
import org.apache.jena.vocabulary.RDFS;
import org.karabakom.engine.SemanticEngine;
import org.karabakom.engine.ontology.*;

/** Resolves citations in the proposed membership only. A local citation names a
 * described enterprise subject, optionally pinned to its exact immutable packet and
 * active snapshot. External terms must be declared in their own
 * selected ontology document with matching release and any supplied version or
 * digest. No declaration in an unrelated graph can satisfy that check. */
final class EnterpriseReferences {
    private static final String CORE = "https://karabakom.org/karabakom/ontology/core/";
    private EnterpriseReferences() {}

    static void verify(SemanticEngine engine, Model assertions, Dataset dataset, Set<String> membership,
            Function<UUID,EnterpriseKnowledgeStore.Snapshot> snapshot) {
        var resources = new OntologyResourceLoader();
        for (var ref : assertions.listSubjectsWithProperty(RDF.type, assertions.getResource(CORE + "SemanticReference")).toList()) {
            String term = literal(ref, "referencedTermIRI");
            var source = ref.getProperty(assertions.getProperty(CORE + "referencedOntologyIRI"));
            var graph = ref.getProperty(assertions.getProperty(CORE + "referencedVocabularyGraphIRI"));
            var edition = ref.getProperty(assertions.getProperty(CORE + "referencedVocabularySnapshotIRI"));
            if (graph != null || edition != null) {
                if (source != null || graph == null || edition == null)
                    throw new IllegalArgumentException("Incomplete enterprise citation " + ref);
                for (String external : new String[] {"referencedOntologyVersionIRI", "referencedOntologyRelease",
                        "sourceDocumentDigest"})
                    if (ref.hasProperty(assertions.getProperty(CORE + external)))
                        throw new IllegalArgumentException("Mixed enterprise citation " + ref);
                verifyVocabulary(dataset, membership, snapshot, ref, term, graph.getString(), edition.getString());
                continue;
            }
            if (source == null) {
                if (!assertions.contains(assertions.getResource(term), null, (RDFNode)null))
                    throw new IllegalArgumentException("Unresolved local term " + term);
                verifyContainerMember(assertions, ref, assertions.getResource(term));
                continue;
            }
            var entry = engine.sparql().documents().entries().values().stream()
                    .filter(e -> e.document().ontologyIris().contains(source.getString())).findFirst()
                    .orElseThrow(() -> new IllegalArgumentException("Unselected citation source " + source.getString()));
            var doc = entry.document();
            var version = ref.getProperty(assertions.getProperty(CORE + "referencedOntologyVersionIRI"));
            if (version != null && !doc.versionIris().contains(version.getString()))
                throw new IllegalArgumentException("Wrong citation version on " + ref);
            var release = ref.getProperty(assertions.getProperty(CORE + "referencedOntologyRelease"));
            if (release != null && !entry.graph().version().orElse("").equals(release.getString()))
                throw new IllegalArgumentException("Wrong citation release on " + ref);
            String path = doc.resource().resourcePath();
            var digest = ref.getProperty(assertions.getProperty(CORE + "sourceDocumentDigest"));
            if (digest != null) {
                try (var stream = resources.openLocalResource(path)) {
                    if (!HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(stream.readAllBytes()))
                            .equals(digest.getString())) throw new IllegalArgumentException("Wrong citation digest on " + ref);
                } catch (IOException e) { throw new UncheckedIOException(e); }
                catch (NoSuchAlgorithmException e) { throw new AssertionError(e); }
            }
            var model = resources.load(path, doc.resource().language().orElseThrow(), doc.resource().baseIri());
            try {
                String kind = ref.getRequiredProperty(assertions.getProperty(CORE + "referencedTermKind")).getResource().getURI();
                if (!kind.startsWith(CORE)) throw new IllegalArgumentException("Invalid citation kind " + kind);
                SemanticReferenceVerifier.verifyDeclaration(model, ref, kind.substring(CORE.length()), term);
            } finally { model.close(); }
        }
    }

    private static void verifyVocabulary(Dataset dataset, Set<String> membership,
            Function<UUID,EnterpriseKnowledgeStore.Snapshot> snapshot, Resource reference,
            String term, String graph, String edition) {
        String prefix = "urn:karabakom:enterprise:snapshot:";
        if (!edition.startsWith(prefix) || !Tdb2KnowledgeStore.vocabularyFamily(graph, term)
                || !membership.contains(graph) || !dataset.containsNamedModel(graph))
            throw new IllegalArgumentException("Invalid enterprise citation " + reference);
        UUID id;
        try {
            id = UUID.fromString(edition.substring(prefix.length()));
            if (!edition.equals(prefix + id)) throw new IllegalArgumentException("Noncanonical snapshot IRI");
        }
        catch (IllegalArgumentException invalid) {
            throw new IllegalArgumentException("Invalid enterprise citation snapshot " + reference, invalid);
        }
        if (!snapshot.apply(id).active().contains(graph))
            throw new IllegalArgumentException("Inactive enterprise citation revision " + reference);
        var packet = dataset.getNamedModel(graph);
        var subject = packet.getResource(term);
        String kind = reference.getRequiredProperty(reference.getModel().getProperty(CORE + "referencedTermKind"))
                .getResource().getURI();
        boolean correct = switch (kind) {
            case CORE + "CLASS" -> subject.hasProperty(RDF.type, OWL.Class)
                    || subject.hasProperty(RDF.type, RDFS.Class);
            case CORE + "SKOS_CONCEPT" -> subject.hasProperty(RDF.type,
                    packet.getResource("http://www.w3.org/2004/02/skos/core#Concept"));
            case CORE + "CAPABILITY" -> subject.hasProperty(RDF.type,
                    packet.getResource("https://karabakom.org/karabakom/ontology/capability/Capability"));
            case CORE + "DATATYPE_PROPERTY" -> subject.hasProperty(RDF.type,OWL.DatatypeProperty);
            case CORE + "OBJECT_PROPERTY" -> subject.hasProperty(RDF.type,OWL.ObjectProperty);
            default -> false;
        };
        if (!correct) throw new IllegalArgumentException("Wrong enterprise citation kind " + reference);
        verifyContainerMember(reference.getModel(), reference, reference.getModel().getResource(term));
    }

    // A selector within a cited schema container must point into that exact schema revision.
    private static void verifyContainerMember(Model model, Resource ref, Resource term) {
        var cites = model.getProperty(CORE + "hasSemanticReference");
        var within = model.getProperty("https://karabakom.org/karabakom/ontology/interface/withinContainer");
        var element = model.getProperty("https://karabakom.org/karabakom/ontology/data/hasElement");
        for (var selector : model.listSubjectsWithProperty(cites, ref).toList()) {
            for (var container : selector.listProperties(within).toList()) {
                for (var pin : container.getResource().listProperties(cites).toList()) {
                    if (pin.getResource().hasProperty(model.getProperty(CORE + "referencedOntologyIRI"))) continue;
                    var schema = model.getResource(literal(pin.getResource(), "referencedTermIRI"));
                    if (!schema.hasProperty(element, term))
                        throw new IllegalArgumentException("Unresolved schema member " + term + " in " + schema);
                }
            }
        }
    }

    private static String literal(Resource r, String field) {
        return r.getRequiredProperty(r.getModel().getProperty(CORE + field)).getString();
    }
}
