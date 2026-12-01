// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine;

import java.net.URI;
import org.karabakom.engine.graph.OntologySourceClassifier;

/** Immutable selection of local bootstrap resources. Catalog resolution translates the
 * absolute root identifier into a classpath document. The source inventory assigns
 * graph names and roles. Each open builds an independent snapshot. Operation budgets
 * and scope policies remain with their original components. This value owns no resources. */
public record SemanticEngineConfiguration(String rootIri, String catalogResource, String sourcesResource) {
    /** Checks identifier and classpath syntax before any resource access. */
    public SemanticEngineConfiguration {
        if (rootIri == null || !URI.create(rootIri).isAbsolute())
            throw new IllegalArgumentException("Expected an absolute root ontology IRI");
        OntologySourceClassifier.validatePath(catalogResource, false);
        OntologySourceClassifier.validatePath(sourcesResource, false);
    }
    /** Selects the native composition and the seven universal ontology modules. */
    public static SemanticEngineConfiguration defaults() {
        return new SemanticEngineConfiguration("https://karabakom.org/karabakom/ontology/native/",
                "catalog/native.xml", "catalog/native-sources.json");
    }

    /** Selects the historical aggregate supplied by the optional banking-alignments artifact. */
    public static SemanticEngineConfiguration banking() {
        return new SemanticEngineConfiguration("https://karabakom.org/karabakom/ontology/",
                "catalog/catalog-v001.xml", "catalog/sources.json");
    }
}
