// SPDX-License-Identifier: Apache-2.0
package org.karabakom.integration;

import com.google.gson.JsonParser;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.karabakom.integration.SemanticMappingManifest.*;

/** Exercises structural rejection before ontology lookup and exact typed selector boundaries. */
class ManifestFormatTest {
    private static final String ID = "00000000-0000-0000-0000-000000000001";
    private static final String HASH = "a".repeat(64);
    private static String yaml() {
        return """
                version: '1'
                source: %s
                revision: 1
                id: %s
                composition: %s
                content: %s
                artifact: %s
                entries:
                  - id: %s
                    meaning: TOPIC
                    selector: {path: [operations, op-a], target: CAPABILITY}
                    concept: urn:test:concept
                    edition: urn:test:edition
                """.formatted(ID,ID,HASH,HASH,HASH,ID);
    }

    @Test void canonicalRepresentationsAgree() {
        var first = parse("application/yaml",yaml());
        var second = parse("application/json",first.canonical());
        assertEquals(first,second);
        assertEquals(first.fingerprint(),second.fingerprint());
    }

    @Test void orderIsIndependentWhileEntryIdentityIsPreserved() {
        var baseline = parse("application/yaml",yaml());
        var first = baseline.entries().getFirst();
        var second = new Entry(UUID.fromString("00000000-0000-0000-0000-000000000002"),
                first.selector(),first.meaning(),first.concept(),first.edition());
        var pair = new SemanticMappingManifest("1",baseline.id(),1,baseline.source(),HASH,HASH,HASH,List.of(first,second));
        var reverse = new SemanticMappingManifest("1",baseline.id(),1,baseline.source(),HASH,HASH,HASH,List.of(second,first));
        assertEquals(pair.fingerprint(),reverse.fingerprint());
        assertNotEquals(pair.fingerprint(),baseline.fingerprint());
        assertThrows(IllegalArgumentException.class,() -> new SemanticMappingManifest("1",baseline.id(),1,
                baseline.source(),HASH,HASH,HASH,List.of(first,first)));
        assertThrows(IllegalArgumentException.class,() -> new SemanticMappingManifest("1",baseline.id(),1,
                baseline.source(),HASH,HASH,HASH,Collections.nCopies(33,first)));
    }

    @Test void strictJsonRejectsRepeatedFieldsAndUnboundedStructure() {
        String doc = parse("application/yaml",yaml()).canonical().replace("\"meaning\":","\"meaning\":\"TOPIC\",\"meaning\":");
        assertThrows(IllegalArgumentException.class,() -> parse("application/json",doc));
        assertThrows(IllegalArgumentException.class,() -> parse("application/json","[".repeat(35) + "0" + "]".repeat(35)));
    }

    @ParameterizedTest
    @ValueSource(strings={"version","entries","actor","approved","alias","duplicate","oversize","malformed","unknownTarget","meaning"})
    void rejectsMalformedContent(String change) {
        String doc = switch (change) {
            case "version" -> yaml().replace("'1'","'2'");
            case "entries" -> yaml().replace("entries:","unrecognized:");
            case "actor","approved" -> yaml() + change + ": true";
            case "alias" -> yaml().replace("TOPIC","&ref TOPIC");
            case "duplicate" -> yaml() + "revision: 2";
            case "oversize" -> "x".repeat(65537);
            case "unknownTarget" -> yaml().replace("CAPABILITY","constructor");
            case "meaning" -> yaml().replace("TOPIC","EQUIVALENT");
            default -> "[[[}";
        };
        assertThrows(IllegalArgumentException.class,() -> parse("application/yaml",doc));
    }

    @ParameterizedTest
    @ValueSource(strings={"{\"approved\":true}", "{\"owner\":\"self\"}", "[\"file:///synthetic\"]", "[]"})
    void rejectsUntrustedSourceAnnotations(String extension) {
        var adapter = new OpenApiAdapter(true);
        var format = new IntegrationAdapter.Format("openapi","application/json","3.2.0");
        var source = OpenApiAdapterTest.fixture("3.2.0","fixture","{}")
                .replace("\"summary\":","\"x-karabakom\":" + extension + ",\"summary\":");
        var result = adapter.normalize(format,source);
        assertTrue(result.diagnostics().stream().anyMatch(d -> d.code().equals("INVALID_CANDIDATE_ANNOTATION")));
        assertFalse(result.candidate().contractJson().contains("annotationDigests"));
    }

    @ParameterizedTest
    @CsvSource({
        "CAPABILITY,operations|op", "INPUT,operations|op|requestBody",
        "OUTPUT,operations|op|responses|201","PARAMETER,operations|op|parameters|query/a",
        "PARAMETER,operations|op|parameters|query/a|schema",
        "OUTPUT,operations|op|responses|201|content|text/plain|schema",
        "INPUT,operations|op|requestBody|content|application/json|schema",
        "PROPERTY,schemas|ref|properties|x/y|items|properties|y",
        "SCHEMA,schemas|ref|properties|x/y|items"
    })
    void exactSelector(Target target,String encoded) {
        var path = List.of(encoded.split("\\|"));
        var root = new com.google.gson.JsonObject();
        var cursor = root;
        for (String segment : path) {
            var next = new com.google.gson.JsonObject();
            cursor.add(segment,next);
            cursor = next;
        }
        var selector = new Selector(target,path);
        assertSame(cursor,MappingTarget.resolve(root,selector));
        assertThrows(IllegalArgumentException.class,() -> MappingTarget.resolve(JsonParser.parseString("{}"),selector));
    }
}
