// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.catalog;

import java.net.URI;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Immutable snapshot of an eagerly loaded XML catalog closure.
 *
 * <p>Exact mappings in the current catalog precede all its {@code nextCatalog}
 * alternatives. Alternatives are visited in document order, recursively.
 * The first declaration of an identifier wins, even when later targets differ.
 * All declarations remain available for auditing shadowed mappings.
 *
 * <p>Lookup performs no I/O, loads no RDF, and returns no fallback for unknown
 * identifiers. This component supplies mappings to a future ontology resolver;
 * it does not resolve imports or infer ontology/version relationships.
 * Collections and entries are immutable and safe for concurrent readers.
 * No resource needs closing.
 */
public final class OntologyCatalog {
    private final Map<String, OntologyCatalogEntry> entries;
    private final List<OntologyCatalogEntry> declarations;
    private final List<String> sourceCatalogs;

    OntologyCatalog(List<OntologyCatalogEntry> declarations, List<String> sourceCatalogs) {
        this.declarations = List.copyOf(declarations);
        this.sourceCatalogs = List.copyOf(sourceCatalogs);
        Map<String, OntologyCatalogEntry> effective = new LinkedHashMap<>();
        declarations.forEach(entry -> effective.putIfAbsent(entry.iri(), entry));
        this.entries = Collections.unmodifiableMap(effective);
    }

    /**
     * Looks up an absolute identifier by exact string equality.
     * @param iri ontology or version IRI
     * @return winning association, or empty if unknown
     * @throws IllegalArgumentException if the identifier is null, malformed or relative
     */
    public Optional<OntologyCatalogEntry> find(String iri) {
        validateIri(iri);
        return Optional.ofNullable(entries.get(iri));
    }

    /**
     * Tests whether an exact association exists, without dereferencing the IRI.
     * @param iri ontology or version IRI
     * @return whether the catalog contains the identifier
     * @throws IllegalArgumentException if the identifier is null, malformed or relative
     */
    public boolean contains(String iri) {
        return find(iri).isPresent();
    }

    /**
     * Returns effective associations in deterministic precedence order.
     * @return immutable map keyed by exact identifier
     */
    public Map<String, OntologyCatalogEntry> entries() {
        return entries;
    }

    /**
     * Returns declarations, including duplicates, in precedence order.
     * @return immutable list preserving each declaration's provenance
     */
    public List<OntologyCatalogEntry> declarations() {
        return declarations;
    }

    /**
     * Lists catalogs in first-visit order, with the entry point first.
     * @return immutable, nonempty list of classpath catalog paths
     */
    public List<String> sourceCatalogs() {
        return sourceCatalogs;
    }

    static void validateIri(String iri) {
        if (iri == null || iri.isBlank() || !URI.create(iri).isAbsolute()) {
            throw new IllegalArgumentException("Catalog identifier must be an absolute IRI");
        }
    }
}
