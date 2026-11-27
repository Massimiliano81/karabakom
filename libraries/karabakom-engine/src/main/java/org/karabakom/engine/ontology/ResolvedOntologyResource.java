// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.ontology;

import java.util.Objects;
import java.util.Optional;
import org.apache.jena.riot.Lang;

/**
 * Immutable loading metadata separating a requested identifier from its location.
 *
 * <p>The syntax is a catalog extension hint, not a claim about parsed contents.
 * The base is the initial parser base, not a discovered ontology identity or the
 * effective base after in-document declarations. Ontology IRI and Version IRI
 * fields are deliberately absent: the supported catalogs cannot classify aliases.
 * Provenance identifies the catalog declaring the winning mapping.
 *
 * <p>Instances returned by {@link OntologyResolver} contain loader-compatible
 * paths and absolute bases. This value carrier checks non-null components;
 * manually supplied values remain subject to the loader's input validation.
 * It owns no resources and is safe to share between threads.
 *
 * <pre>{@code
 * var resolved = resolver.resolve(iri);
 * var model = loader.load(resolved.resourcePath(),
 *         resolved.language().orElseThrow(), resolved.baseIri());
 * try {
 *     // Use the single loaded document.
 * } finally {
 *     model.close();
 * }
 * }</pre>
 *
 * @param requestedIri exact identifier supplied to the resolver
 * @param resourcePath classpath-root-relative document path, without leading slash
 * @param language syntax hint, empty when the catalog cannot infer the format;
 *                 callers then need to supply a known syntax to the loader
 * @param baseIri initial parsing base, never dereferenced
 * @param sourceCatalogPath classpath path of the declaring catalog
 */
public record ResolvedOntologyResource(String requestedIri, String resourcePath,
        Optional<Lang> language, String baseIri, String sourceCatalogPath) {

    /**
     * Creates a metadata value without opening or inspecting its target.
     * @throws NullPointerException if any component is null
     */
    public ResolvedOntologyResource {
        Objects.requireNonNull(requestedIri, "Requested IRI must not be null");
        Objects.requireNonNull(resourcePath, "Resource path must not be null");
        Objects.requireNonNull(language, "Language hint must not be null");
        Objects.requireNonNull(baseIri, "Base IRI must not be null");
        Objects.requireNonNull(sourceCatalogPath, "Source catalog path must not be null");
    }
}
