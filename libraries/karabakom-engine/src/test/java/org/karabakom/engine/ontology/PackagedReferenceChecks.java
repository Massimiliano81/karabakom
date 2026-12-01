// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.ontology;

import static org.junit.jupiter.api.Assertions.*;

import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Objects;
import org.apache.jena.atlas.json.JSON;
import org.apache.jena.atlas.json.JsonObject;
import org.apache.jena.rdf.model.Resource;

/**
 * Test-side verification of edition-pinned external references. Checks the declared
 * family release and both catalog aliases against the actual declaring document.
 * Callers supply the citation and its independent manifest entry. Local member
 * citations instead require the owning description graph and its exact revision.
 */
final class PackagedReferenceChecks {
    private static final String CORE = "https://karabakom.org/karabakom/ontology/core/";

    private PackagedReferenceChecks() {}

    static String digest(String path) throws Exception {
        try (var input = Objects.requireNonNull(PackagedReferenceChecks.class.getResourceAsStream("/" + path), path)) {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(input.readAllBytes()));
        }
    }

    static String literal(Resource reference, String name) {
        return reference.getRequiredProperty(reference.getModel().getProperty(CORE + name)).getString();
    }

    static void verify(OntologyResolver resolver, OntologyResourceLoader resources, Resource ref, JsonObject pin) throws Exception {
        var fields = new java.util.HashMap<String,String>();
        pin.keys().forEach(key -> fields.put(key,pin.getString(key)));
        String path = fields.get("path");
        try (var input = PackagedReferenceChecks.class.getResourceAsStream("/catalog/sources.json")) {
            var families = JSON.parse(input).get("sources").getAsArray().stream().map(entry -> entry.getAsObject())
                    .filter(entry -> path.startsWith(entry.getString("location"))).toList();
            assertEquals(1, families.size(), path);
            SemanticReferenceVerifier.verify(resolver,resources,ref,fields,families.getFirst().getString("version"));
        }
    }
}
