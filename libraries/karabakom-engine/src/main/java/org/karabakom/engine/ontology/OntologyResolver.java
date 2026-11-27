// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.ontology;

import org.karabakom.engine.catalog.OntologyCatalog;
import org.karabakom.engine.exception.UnknownOntologyIriException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Resolves logical ontology identifiers through an immutable local catalog.
 *
 * <p>The catalog owns identifier validation, exact matching, precedence and path
 * resolution. This adapter preserves those semantics, including version aliases,
 * trailing slashes and fragments. It neither opens resources nor performs RDF
 * parsing, import traversal, remote lookup or fallback. Target existence is
 * checked later by {@link OntologyResourceLoader}.
 *
 * <p>XML catalogs provide no document base or ontology/version classification.
 * The requested identifier therefore supplies the initial parsing base, as the
 * logical retrieval identifier. In-document base declarations take precedence
 * under the RDF syntax rules. Aliases may consequently produce different relative
 * terms in documents without an explicit base; no canonical identity is guessed.
 *
 * <p>Instances are immutable and safe for concurrent use. They own no streams,
 * models or class loaders, and resolution performs no I/O, even for unknown IRIs.
 */
public final class OntologyResolver {
    private static final Logger LOG = LoggerFactory.getLogger(OntologyResolver.class);
    private final OntologyCatalog catalog;

    /**
     * Creates a resolver over an already loaded catalog closure.
     * @param catalog local snapshot including any supported alternative catalogs
     * @throws IllegalArgumentException if the catalog is null
     */
    public OntologyResolver(OntologyCatalog catalog) {
        if (catalog == null) {
            throw new IllegalArgumentException("Ontology catalog must not be null");
        }
        this.catalog = catalog;
    }

    /**
     * Resolves an absolute IRI without changing its lexical identity.
     * @param iri ontology or version IRI, validated by the catalog
     * @return immutable loading metadata; target existence is not asserted
     * @throws IllegalArgumentException if the IRI is null, malformed or relative
     * @throws UnknownOntologyIriException if no catalog mapping exists
     */
    public ResolvedOntologyResource resolve(String iri) {
        var entry = catalog.find(iri).orElseThrow(() -> {
            LOG.debug("No local catalog mapping for ontology IRI {}", iri);
            return new UnknownOntologyIriException("No local catalog mapping for ontology IRI: " + iri);
        });
        LOG.debug("Resolved ontology IRI {} to {} via {}", iri,
                entry.resourcePath(), entry.sourceCatalogPath());
        return new ResolvedOntologyResource(iri, entry.resourcePath(), entry.language(),
                iri, entry.sourceCatalogPath());
    }
}
