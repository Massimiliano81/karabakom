// SPDX-License-Identifier: Apache-2.0
package org.karabakom.discovery;

import java.util.*;
import org.apache.jena.rdf.model.*;
import org.apache.jena.vocabulary.RDF;
import org.apache.jena.vocabulary.RDFS;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DiscoveryChoicesTest {
    private static final String C = "https://karabakom.org/karabakom/ontology/capability/";
    private static final String K = "https://karabakom.org/karabakom/ontology/core/";

    @Test void exactMeaningAndDirectionShareOnlyGrantedLabels() {
        var model = ModelFactory.createDefaultModel();
        try {
            var contract = model.createResource("urn:contract");
            var grants = new HashSet<String>();
            var inputs = new TreeMap<String,String>();
            var outputs = new TreeMap<String,String>();
            for (int i=0;i<5;i++) {
                var slot = model.createResource("urn:slot:"+i);
                contract.addProperty(model.createProperty(C+"hasParameter"),slot);
                slot.addProperty(RDF.type,model.createResource(C+"ContractParameter"))
                        .addProperty(model.createProperty(C+"direction"),model.createResource(C+(i==2?"INPUT":"OUTPUT")))
                        .addProperty(RDFS.label,i<3?"Tracking":"Private");
                var reference = model.createResource("urn:ref:"+i);
                slot.addProperty(model.createProperty(K+"hasSemanticReference"),reference);
                reference.addProperty(RDF.type,model.createResource(K+"SemanticReference"))
                        .addProperty(model.createProperty(K+"referencedTermKind"),model.createResource(K+"Class"))
                        .addLiteral(model.createProperty(K+"referencedTermIRI"),i<3?"urn:status":"urn:hidden");
                if (i!=3) grants.add(slot.getURI());
                if (i!=4) grants.add(reference.getURI());
            }
            ContractCompatibility.choices(contract,grants,inputs,outputs);
            assertEquals(Map.of("urn:status","Tracking"),inputs);
            assertEquals(inputs,outputs);
            var slot = model.getResource("urn:slot:2");
            slot.addProperty(model.createProperty(K+"hasSemanticReference"),model.getResource("urn:ref:3"));
            inputs.clear();
            ContractCompatibility.choices(contract,grants,inputs,outputs);
            assertTrue(inputs.isEmpty());
        } finally { model.close(); }
    }
}
