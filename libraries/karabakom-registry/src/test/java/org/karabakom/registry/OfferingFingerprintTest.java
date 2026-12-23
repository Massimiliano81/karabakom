// SPDX-License-Identifier: Apache-2.0
package org.karabakom.registry;

import java.nio.charset.StandardCharsets;
import java.util.*;
import org.apache.jena.rdf.model.ModelFactory;
import org.junit.jupiter.api.Test;
import org.karabakom.integration.*;
import org.karabakom.persistence.RegistrationInbox.Envelope;
import static org.junit.jupiter.api.Assertions.*;

/** Dependency and identity boundaries independent of the installed vocabulary. */
class OfferingFingerprintTest {
    private static Envelope receipt(String provider, String origin, String source) {
        return new Envelope(UUID.randomUUID(), "issuer", "client", "subject", provider, origin, source,
                "1", "digest", "ref", "composition", "key", "fingerprint", "VALIDATED", "AUTHORIZED");
    }

    @Test void identitiesSeparateIssuerProviderSourceAndOperationFromReceipt() {
        var before = receipt("provider", "MCP", "source");
        var retry = receipt("provider", "MCP", "source");
        String id = OfferingFingerprint.offering(before, "find");
        assertEquals(id, OfferingFingerprint.offering(retry, "find"));
        assertNotEquals(OfferingFingerprint.provider(before),
                org.karabakom.persistence.RegistrationInbox.providerId("different-issuer", "provider"));
        assertNotEquals(id, OfferingFingerprint.offering(receipt("other", "MCP", "source"), "find"));
        assertNotEquals(id, OfferingFingerprint.offering(receipt("provider", "MCP", "other"), "find"));
        assertNotEquals(id, OfferingFingerprint.offering(receipt("provider", "A2A", "source"), "find"));
        assertNotEquals(id, OfferingFingerprint.offering(before, "renamed"));
        assertEquals(OfferingFingerprint.provider(before),
                OfferingFingerprint.provider(receipt("provider", "OPENAPI", "different")));
    }

    @Test void transitiveSchemaChangeInvalidatesOnlyDependentOperations() {
        var source = new ContractSource(UUID.randomUUID(), "example",
                new IntegrationAdapter.Format("openapi", "application/json", "3.1.1"),
                new IntegrationAdapter.Identity("openapi", "1"));
        var receipt = receipt("provider", "OPENAPI", source.id().toString());
        String document = """
                {"openapi":"3.1.1","info":{"title":"Examples","version":"1"},
                 "servers":[{"url":"https://provider.example"}],
                 "tags":[{"name":"topic","description":"Technical label"}],
                 "paths":{
                  "/left":{"get":{"operationId":"left","tags":["topic"],"responses":{"200":{"description":"OK",
                   "content":{"application/json":{"schema":{"$ref":"#/components/schemas/Shared"}}}}}}},
                  "/right":{"get":{"operationId":"right","responses":{"200":{"description":"OK",
                   "content":{"application/json":{"schema":{"$ref":"#/components/schemas/Shared"}}}}}}},
                  "/independent":{"get":{"operationId":"other","responses":{"204":{"description":"Done"}}}}},
                 "components":{"schemas":{
                   "Shared":{"type":"object","properties":{"leaf":{"$ref":"#/components/schemas/Leaf"}}},
                   "Leaf":{"type":"string","maxLength":8},"Unused":{"type":"boolean"}}}}
                """;
        var before = revisions(receipt, source, document);
        assertEquals(3, before.size());
        assertEquals(before, revisions(receipt, source, document.replace("boolean", "integer")));
        var tagged = revisions(receipt, source, document.replace("Technical label", "Changed label"));
        assertEquals(1, before.keySet().stream().filter(k -> !before.get(k).equals(tagged.get(k))).count());
        var after = revisions(receipt, source, document.replace(":8}", ":9}"));
        assertEquals(before.keySet(), after.keySet());
        assertEquals(2, before.keySet().stream().filter(k -> !before.get(k).equals(after.get(k))).count());
    }

    private static Map<String,String> revisions(Envelope receipt, ContractSource source, String document) {
        var contract = new OpenApiAdapter().normalizeContract(source, "1", document.getBytes(StandardCharsets.UTF_8));
        var revisions = new TreeMap<String,String>();
        for (var member : OfferingFingerprint.acquired(receipt, contract))
            revisions.put(member.selector(), member.revision());
        return revisions;
    }

    @Test void sharedNativeBindingsStayTogetherAndConflictingRevisionsFailClosed() {
        var receipt = receipt("owner", "NATIVE", "owner");
        var model = ModelFactory.createDefaultModel();
        try {
            String root = "https://karabakom.org/karabakom/ontology/";
            var exposes = model.createProperty(root + "interface/exposesOfferingRevision");
            var stable = model.createProperty(root + "core/isVersionOf");
            var owner = model.createResource("urn:test:offering");
            var first = model.createResource("urn:test:v1").addProperty(stable, owner);
            var left = model.createResource("urn:test:a").addProperty(exposes, first);
            var right = model.createResource("urn:test:b").addProperty(exposes, first);
            var group = OfferingFingerprint.nativeMembers(receipt, model, List.of(right.getURI(), left.getURI()));
            assertEquals(1, group.size());
            assertEquals(owner.getURI(), group.getFirst().selector());
            assertEquals(List.of(left.getURI(), right.getURI()), group.getFirst().operations());
            assertEquals(group, OfferingFingerprint.nativeMembers(receipt, model, List.of(left.getURI(), right.getURI())));
            right.addProperty(model.createProperty("urn:test:description"), "changed");
            assertNotEquals(group, OfferingFingerprint.nativeMembers(receipt, model, List.of(left.getURI(), right.getURI())));
            right.removeAll(exposes).addProperty(exposes, model.createResource("urn:test:v2").addProperty(stable, owner));
            assertThrows(IllegalStateException.class, () -> OfferingFingerprint.nativeMembers(receipt, model,
                    List.of(left.getURI(), right.getURI())));
        } finally { model.close(); }
    }
}
