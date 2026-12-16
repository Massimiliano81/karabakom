// SPDX-License-Identifier: Apache-2.0
package org.karabakom.registry;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import org.apache.jena.rdf.model.ModelFactory;
import org.junit.jupiter.api.Test;

class NativeAssociationOwnerTest {
    @Test
    void nestedTargetsStayWithTheirDeclaredContainer() {
        var model = ModelFactory.createDefaultModel();
        try {
            String ns = "https://karabakom.org/karabakom/ontology/interface/";
            var binding = model.createResource("urn:test:binding1");
            binding.addLiteral(model.getProperty(ns + "technicalOutputSchema"), """
                    {"type":"object","properties":{"left":{"type":"array","items":{"type":"object",\
                    "properties":{"record":{"type":"object"},"unmappedScalar":{"type":"string"}}}},\
                    "right":{"type":"array","items":{"type":"object","properties":{"record":{"type":"object"}}}}}}
                    """);
            var slot = model.createResource("urn:test:slot");
            var scalar = model.createResource("urn:test:scalar");
            binding.addProperty(model.getProperty(ns + "hasCorrespondence"), scalar);
            scalar.addProperty(model.getProperty(ns + "selector"), "/value")
                    .addProperty(model.getProperty(ns + "location"), model.getResource(ns + "RESULT"))
                    .addProperty(model.getProperty(ns + "contractSlot"), slot);
            var inputSlot = model.createResource("urn:test:inputSlot");
            var input = model.createResource("urn:test:input");
            binding.addProperty(model.getProperty(ns + "hasCorrespondence"), input);
            input.addProperty(model.getProperty(ns + "selector"), "/value")
                    .addProperty(model.getProperty(ns + "location"), model.getResource(ns + "ARGUMENT"))
                    .addProperty(model.getProperty(ns + "contractSlot"), inputSlot);
            var left = model.createResource("urn:test:left");
            var right = model.createResource("urn:test:right");
            for (var group : List.of(left, right)) {
                binding.addProperty(model.getProperty(ns + "hasContainer"), group);
                group.addProperty(model.getProperty(ns + "selector"),
                        group.equals(left) ? "/left" : "/right")
                        .addProperty(model.getProperty(ns + "location"), model.getResource(ns + "RESULT"));
            }
            var leftMember = model.createResource("urn:test:leftMember");
            var rightMember = model.createResource("urn:test:rightMember");
            for (var member : List.of(leftMember, rightMember)) {
                binding.addProperty(model.getProperty(ns + "hasCorrespondence"), member);
                member.addProperty(model.getProperty(ns + "selector"), "/record/value")
                        .addProperty(model.getProperty(ns + "location"), model.getResource(ns + "RESULT"))
                        .addProperty(model.getProperty(ns + "withinContainer"),
                                member.equals(leftMember) ? left : right);
            }
            assertEquals(slot, SemanticRegistry.nativeAssociationOwner(model, binding,
                    List.of("operations", binding.getURI(), "outputSchema", "properties", "value")));
            assertEquals(inputSlot, SemanticRegistry.nativeAssociationOwner(model, binding,
                    List.of("operations", binding.getURI(), "inputSchema", "properties", "value")));
            assertEquals(left, SemanticRegistry.nativeAssociationOwner(model, binding,
                    List.of("operations", binding.getURI(), "outputSchema", "properties", "left")));
            assertEquals(left, SemanticRegistry.nativeAssociationOwner(model, binding,
                    List.of("operations", binding.getURI(), "outputSchema", "properties", "left",
                            "items", "properties", "record")));
            assertEquals(right, SemanticRegistry.nativeAssociationOwner(model, binding,
                    List.of("operations", binding.getURI(), "outputSchema", "properties", "right",
                            "items", "properties", "record")));
            assertEquals(leftMember, SemanticRegistry.nativeAssociationOwner(model, binding,
                    List.of("operations", binding.getURI(), "outputSchema", "properties", "left",
                            "items", "properties", "record", "properties", "value")));
            assertEquals(rightMember, SemanticRegistry.nativeAssociationOwner(model, binding,
                    List.of("operations", binding.getURI(), "outputSchema", "properties", "right",
                            "items", "properties", "record", "properties", "value")));
            assertThrows(IllegalStateException.class, () -> SemanticRegistry.nativeAssociationOwner(model, binding,
                    List.of("operations", binding.getURI(), "outputSchema", "properties", "left",
                            "items", "properties", "unmappedScalar")));
            assertThrows(IllegalStateException.class, () -> SemanticRegistry.nativeAssociationOwner(model, binding,
                    List.of("operations", binding.getURI(), "outputSchema", "properties", "left",
                            "items", "properties", "record", "properties", "missing")));
        } finally { model.close(); }
    }
}
