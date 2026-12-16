// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.ontology;

import java.util.List;
import java.util.Objects;

/**
 * Immutable description of one parsed document in an import closure.
 *
 * <p>Resolution metadata retains the requested IRI, physical path, initial base,
 * syntax and catalog provenance. Declared identities are extracted only from
 * named resources typed as owl:Ontology and their IRI-valued owl:versionIRI
 * statements. These lists do not assert that every document has one identity or
 * that every alias is a declared version. Anonymous ontology headers remain in
 * the aggregate RDF model but do not invent named identities here.
 *
 * <p>Lists returned by the loader are immutable, sorted, distinct snapshots. No document model is
 * retained, making instances safe to share independently of the mutable result
 * model. The syntax hint is the explicit format used when present; an empty
 * hint means format selection was delegated to the resource loader.
 *
 * @param resource resolution metadata for this parsing operation
 * @param ontologyIris declared named ontology identities
 * @param versionIris declared version identifiers of ontology headers
 * @param directImports distinct absolute import targets
 * @param definedTerms exact named semantic terms declared in this document
 * @param tripleCount number of distinct triples in this document
 */
public record LoadedOntology(ResolvedOntologyResource resource, List<String> ontologyIris,
        List<String> versionIris, List<String> directImports, List<String> definedTerms, long tripleCount) {
    /** Retains the earlier metadata constructor for callers without term indexing. */
    public LoadedOntology(ResolvedOntologyResource resource, List<String> ontologyIris,
            List<String> versionIris, List<String> directImports, long tripleCount) {
        this(resource,ontologyIris,versionIris,directImports,List.of(),tripleCount);
    }
    /** Creates a snapshot with defensive list copies and no model ownership. */
    public LoadedOntology {
        Objects.requireNonNull(resource, "Resolution metadata must not be null");
        ontologyIris = List.copyOf(ontologyIris);
        versionIris = List.copyOf(versionIris);
        directImports = List.copyOf(directImports);
        definedTerms = List.copyOf(definedTerms);
        if (tripleCount < 0) {
            throw new IllegalArgumentException("Triple count must not be negative");
        }
    }
}
