// SPDX-License-Identifier: Apache-2.0
package org.karabakom.discovery;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Set;
import org.apache.jena.rdf.model.ModelFactory;
import org.apache.jena.vocabulary.RDF;
import org.junit.jupiter.api.Test;

class ObservationCompatibilityTest {
    @Test
    void groupedCitationSelectsOneVisibleDataReferenceAmongQualifiedMeanings() {
        var model=ModelFactory.createDefaultModel();
        try {
            String core="https://karabakom.org/karabakom/ontology/core/";
            var container=model.createResource("urn:test:rows");
            var schema=model.createResource("urn:test:schema1");
            var dataRef=model.createResource("urn:test:dataReference");
            var meaning=model.createResource("urn:test:qualifiedMeaning");
            container.addProperty(model.getProperty(core+"hasSemanticReference"),dataRef)
                    .addProperty(model.getProperty(core+"hasSemanticReference"),meaning);
            dataRef.addProperty(RDF.type,model.getResource(core+"SemanticReference"))
                    .addProperty(model.getProperty(core+"referencedTermKind"),model.getResource(core+"NAMED_INDIVIDUAL"))
                    .addProperty(model.getProperty(core+"referencedTermIRI"),schema.getURI());
            meaning.addProperty(RDF.type,model.getResource(core+"SemanticReference"))
                    .addProperty(model.getProperty(core+"referencedTermKind"),model.getResource(core+"CLASS"));
            assertTrue(ObservationCompatibility.cites(container,schema.getURI(),model,
                    Set.of(dataRef.getURI(),meaning.getURI())));
            assertFalse(ObservationCompatibility.cites(container,schema.getURI(),model,Set.of(meaning.getURI())));
            var duplicate=model.createResource("urn:test:duplicateDataReference");
            container.addProperty(model.getProperty(core+"hasSemanticReference"),duplicate);
            duplicate.addProperty(RDF.type,model.getResource(core+"SemanticReference"))
                    .addProperty(model.getProperty(core+"referencedTermKind"),model.getResource(core+"NAMED_INDIVIDUAL"));
            assertFalse(ObservationCompatibility.cites(container,schema.getURI(),model,
                    Set.of(dataRef.getURI(),meaning.getURI(),duplicate.getURI())));
        } finally { model.close(); }
    }
}
