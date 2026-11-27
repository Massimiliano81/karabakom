// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.catalog;

import java.util.Locale;
import java.util.Optional;
import org.apache.jena.riot.Lang;

/**
 * An immutable exact IRI-to-classpath association read from a catalog.
 *
 * <p>The catalog's {@code name} is retained as an identifier, without claiming
 * that it is an ontology IRI rather than a version IRI. XML Catalog does not
 * express that distinction or the relationship between the two. Each alias
 * therefore has its own entry. Provenance identifies the declaring catalog,
 * and the resource path is resolved relative to that catalog's XML base.
 *
 * <p>Instances are created by {@link OntologyCatalogLoader}, contain no open
 * resources and can be shared between threads. Format information is an
 * extension-based hint only; no RDF document is inspected.
 */
public final class OntologyCatalogEntry {
    private final String iri;
    private final String resourcePath;
    private final String sourceCatalogPath;

    OntologyCatalogEntry(String iri, String resourcePath, String sourceCatalogPath) {
        this.iri = iri;
        this.resourcePath = resourcePath;
        this.sourceCatalogPath = sourceCatalogPath;
    }

    /**
     * Returns the exact absolute identifier declared by the mapping.
     * @return ontology or version identifier, without inferred classification
     */
    public String iri() {
        return iri;
    }

    /**
     * Returns the normalized classpath path accepted by the RDF resource loader.
     * @return resource path without a leading slash
     */
    public String resourcePath() {
        return resourcePath;
    }

    /**
     * Identifies the catalog containing the original declaration.
     * @return normalized classpath catalog path
     */
    public String sourceCatalogPath() {
        return sourceCatalogPath;
    }

    /**
     * Infers the RDF syntax from the target extension, without opening it.
     * @return Turtle, RDF/XML or N-Triples, or empty for an unknown extension
     */
    public Optional<Lang> language() {
        String path = resourcePath.toLowerCase(Locale.ROOT);
        if (path.endsWith(".ttl")) {
            return Optional.of(Lang.TURTLE);
        }
        if (path.endsWith(".rdf") || path.endsWith(".owl") || path.endsWith(".xml")) {
            return Optional.of(Lang.RDFXML);
        }
        if (path.endsWith(".nt")) {
            return Optional.of(Lang.NTRIPLES);
        }
        return Optional.empty();
    }
}
