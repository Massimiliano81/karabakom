// SPDX-License-Identifier: Apache-2.0
package org.karabakom.integration;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonParser;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Map;
import java.util.stream.Stream;

/** Synthetic version, domain, fidelity and bounded-input cases through the compiled adapter SPI. */
class OpenApiAdapterTest {
    private final OpenApiAdapter adapter = new OpenApiAdapter();
    static final String SCHEMA =
            "{\"type\":\"object\",\"properties\":{\"lines\":{\"type\":\"array\",\"items\":{\"type\":\"integer\",\"minimum\":1}}},\"required\":[\"lines\"]}";

    static String fixture(String version, String domain, String schema) {
        return """
        {"openapi":"%s","info":{"title":"%s","version":"1"},"paths":{"/items":{"get":{
        "summary":"List items","responses":{"200":{"description":"Found","content":{
        "application/json":{"schema":%s,"example":"synthetic-private-example"}}},
        "default":{"description":"Unavailable"}}}}}}
        """
                .formatted(version, domain, schema);
    }

    static Stream<Arguments> profiles() {
        return Stream.of("3.0.4", "3.1.1", "3.2.0")
                .flatMap(
                        v ->
                                Stream.of("Accounts", "Claims", "Equipment", "Items")
                                        .map(d -> Arguments.of(v, d)));
    }

    @ParameterizedTest
    @MethodSource("profiles")
    void preservesNestedContractsAcrossDomains(String version, String domain) {
        var format = new IntegrationAdapter.Format("openapi", "application/json", version);
        var source =
                fixture(version, domain, SCHEMA)
                        .replace("/items", "/" + domain.toLowerCase(java.util.Locale.ROOT));
        var result = adapter.normalize(format, source);
        assertEquals(result, adapter.normalize(format, source));
        assertEquals(java.util.List.of(), result.diagnostics());
        var contract = JsonParser.parseString(result.candidate().contractJson()).getAsJsonObject();
        assertEquals(domain, contract.getAsJsonObject("info").get("title").getAsString());
        var op =
                contract.getAsJsonObject("operations")
                        .entrySet()
                        .iterator()
                        .next()
                        .getValue()
                        .getAsJsonObject();
        assertTrue(op.get("complete").getAsBoolean());
        assertEquals(2, op.getAsJsonObject("responses").size());
        var schema =
                op.getAsJsonObject("responses")
                        .getAsJsonObject("200")
                        .getAsJsonObject("content")
                        .getAsJsonObject("application/json")
                        .get("schema");
        assertEquals(JsonParser.parseString(SCHEMA), schema);
        assertFalse(contract.toString().contains("synthetic-private-example"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"3.0.4", "3.1.1", "3.2.0"})
    void yamlUsesSameOperationSelector(String version) {
        var yaml =
                """
                openapi: %s
                info: {title: Equipment, version: '1'}
                paths:
                  /items:
                    get:
                      responses:
                        '200': {description: Found}
                """
                        .formatted(version);
        var y =
                adapter.normalize(
                        new IntegrationAdapter.Format("openapi", "application/yaml", version),
                        yaml);
        var j =
                adapter.normalize(
                        new IntegrationAdapter.Format("openapi", "application/json", version),
                        fixture(version, "Equipment", SCHEMA));
        assertEquals(
                j.candidate().operations().getFirst().key(),
                y.candidate().operations().getFirst().key());
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "openapi: &a 3.2.0",
                "openapi: !!str 3.2.0",
                "---\n{}\n---\n{}",
                "openapi: 3.2.0\nopenapi: 3.2.0"
            })
    void rejectsAmbiguousYaml(String content) {
        assertNull(
                adapter.normalize(
                                new IntegrationAdapter.Format(
                                        "openapi", "application/yaml", "3.2.0"),
                                content)
                        .candidate());
    }

    @ParameterizedTest
    @ValueSource(strings = {"3.20.0", "2.0", "3.2.1"})
    void checksExactVersion(String version) {
        assertNull(run(fixture(version, "Claims", SCHEMA)).candidate());
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "https://fixture.invalid/model",
                "file:///fixture",
                "//fixture/share",
                "classpath:model"
            })
    void refusesNonMemberAddresses(String ref) {
        var rejected = run(fixture("3.2.0", "Items", "{\"$ref\":\"" + ref + "\"}"));
        assertNull(rejected.candidate());
        assertEquals("REFERENCE_DENIED", rejected.diagnostics().getFirst().code());
    }

    private IntegrationAdapter.Result run(String source) {
        return adapter.normalize(
                new IntegrationAdapter.Format("openapi", "application/json", "3.2.0"), source);
    }

    @Test
    void bundlePreservesEscapedRecursiveSelector() {
        var format = new IntegrationAdapter.Format("openapi", "application/json", "3.2.0");
        var root = fixture("3.2.0", "Items", "{\"$ref\":\"types#/a~1b\"}");
        var result =
                adapter.normalize(
                        format,
                        "root",
                        Map.of(
                                "root",
                                root,
                                "types",
                                "{\"a/b\":{\"properties\":{\"next\":{\"$ref\":\"#/a~1b\"}}}}"));
        assertEquals(java.util.List.of(), result.diagnostics());
        assertTrue(result.candidate().contractJson().contains("types#/a~1b"));
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "{\"$ref\":\"missing#/node\"}",
                "{\"unevaluatedProperties\":false}",
                "{\"const\":\"Bearer synthetic-private\"}"
            })
    void marksLostContractsIncomplete(String schema) {
        var result = run(fixture("3.2.0", "Items", schema));
        assertNotNull(result.candidate());
        assertFalse(result.diagnostics().isEmpty());
        assertTrue(result.candidate().contractJson().contains("\"complete\":false"));
        assertFalse(result.candidate().contractJson().contains("synthetic-private"));
    }

    @Test
    void structuralRejectionsReleasePermit() {
        for (int i = 0; i < 5; i++)
            assertNull(run("[".repeat(50) + "0" + "]".repeat(50)).candidate());
        assertNull(run(" ".repeat(65537)).candidate());
        assertNotNull(run(fixture("3.2.0", "Items", SCHEMA)).candidate());
    }

    @Test
    void preservesCompositionAndDifferentResponseContracts() {
        var schema =
                """
                {"allOf":[{"type":"object"}],"oneOf":[{"const":"cash"},{"const":"credit"}],
                 "anyOf":[{"type":"string"},{"type":"null"}],"not":{"const":"deferred"},
                 "discriminator":{"propertyName":"kind"}}
                """;
        var result = run(fixture("3.2.0", "Payments", schema));
        assertEquals(java.util.List.of(), result.diagnostics());
        var json = JsonParser.parseString(result.candidate().contractJson()).getAsJsonObject();
        var operation =
                json.getAsJsonObject("operations")
                        .entrySet()
                        .iterator()
                        .next()
                        .getValue()
                        .getAsJsonObject();
        assertEquals(
                JsonParser.parseString(schema),
                operation
                        .getAsJsonObject("responses")
                        .getAsJsonObject("200")
                        .getAsJsonObject("content")
                        .getAsJsonObject("application/json")
                        .get("schema"));
        assertEquals(2, result.candidate().operations().getFirst().outputs().size());
    }

    @Test
    void isolatesIncompleteOperationAndKeepsInheritedParameterOverride() {
        String yaml =
                """
                openapi: 3.1.1
                info: {title: Equipment, version: '1'}
                paths:
                  /parts:
                    parameters:
                      - {name: count, in: query, schema: {type: string}}
                    get:
                      operationId: same
                      parameters:
                        - {name: count, in: query, schema: {type: integer}}
                      responses:
                        '200': {description: Found}
                    post:
                      operationId: same
                      callbacks: {}
                      responses:
                        '201': {description: Created}
                """;
        var result =
                adapter.normalize(
                        new IntegrationAdapter.Format("openapi", "application/yaml", "3.1.1"),
                        yaml);
        var ops =
                JsonParser.parseString(result.candidate().contractJson())
                        .getAsJsonObject()
                        .getAsJsonObject("operations");
        assertEquals(2, ops.size());
        for (var item : ops.entrySet()) {
            var op = item.getValue().getAsJsonObject();
            boolean get = op.get("method").getAsString().equals("get");
            assertEquals(get, op.get("complete").getAsBoolean());
            assertEquals(
                    get ? "integer" : "string",
                    op.getAsJsonObject("parameters")
                            .getAsJsonObject("query/count")
                            .getAsJsonObject("schema")
                            .get("type")
                            .getAsString());
        }
    }

    @Test
    void cancellationDoesNotPoisonNextParse() {
        Thread.currentThread().interrupt();
        try {
            assertEquals(
                    "PROCESSING_CANCELLED",
                    run(fixture("3.2.0", "Items", SCHEMA)).diagnostics().getFirst().code());
        } finally {
            Thread.interrupted();
        }
        assertNotNull(run(fixture("3.2.0", "Items", SCHEMA)).candidate());
    }

    @Test
    void excessSchemaKeysStopAtDiagnosticBudget() {
        var keys = new java.util.TreeMap<String, Object>();
        for (int i = 0; i < 129; i++) keys.put("x-unknown-" + i, false);
        var result = run(fixture("3.2.0", "Items", new com.google.gson.Gson().toJson(keys)));
        assertNull(result.candidate());
        assertEquals("DIAGNOSTIC_LIMIT", result.diagnostics().getFirst().code());
    }

    @Test
    void refusesSwaggerAndMalformedJson() {
        for (String bad : java.util.List.of("{", "{}", "{\"swagger\":\"2.0\"}"))
            assertNull(run(bad).candidate());
    }

    @Test
    void declaredBindingsRemainInertTechnicalMetadata() {
        var yaml =
                """
                openapi: 3.2.0
                info: {title: Planning, version: '1'}
                components:
                  securitySchemes:
                    identity: {type: http, scheme: bearer}
                security: [{identity: []}]
                servers: [{url: 'https://fixture.invalid/{region}', variables: {region: {default: synthetic-test}}}]
                paths:
                  /jobs:
                    query:
                      x-semantic-ref: urn:fixture:planning
                      requestBody:
                        required: true
                        content:
                          application/json: {schema: {type: object}}
                          application/xml: {schema: {type: string}}
                      responses:
                        '200':
                          description: Done
                          headers: {Count: {schema: {type: integer}}}
                """;
        var result =
                adapter.normalize(
                        new IntegrationAdapter.Format("openapi", "application/yaml", "3.2.0"),
                        yaml);
        var operation = result.candidate().operations().getFirst();
        assertEquals(java.util.List.of("query"), operation.bindings());
        assertEquals(java.util.List.of("identity"), operation.securitySchemes());
        assertEquals(java.util.List.of("x-semantic-ref"), operation.extensions());
        var contract = result.candidate().contractJson();
        for (String expected :
                java.util.List.of(
                        "application/xml",
                        "application/json",
                        "urn:fixture:planning",
                        "Count",
                        "region")) assertTrue(contract.contains(expected));
        assertFalse(contract.contains("synthetic-test"));
        assertTrue(
                result.diagnostics().stream()
                        .anyMatch(d -> d.code().equals("SERVER_DEFAULT_OMITTED")));
    }

    @Test
    void enforcesReferenceAndOperationCountsBeforeProducingDraft() {
        var refs = new java.util.ArrayList<Object>();
        for (int i = 0; i < 257; i++) refs.add(Map.of("$ref", "#/components/schemas/Node"));
        var result =
                run(
                        fixture(
                                "3.2.0",
                                "Items",
                                new com.google.gson.Gson().toJson(Map.of("allOf", refs))));
        assertEquals("REFERENCE_LIMIT", result.diagnostics().getFirst().code());
        var paths = new java.util.TreeMap<String, Object>();
        for (int i = 0; i < 129; i++)
            paths.put(
                    "/item" + i,
                    Map.of(
                            "get",
                            Map.of("responses", Map.of("200", Map.of("description", "Item")))));
        result =
                run(
                        new com.google.gson.Gson()
                                .toJson(
                                        Map.of(
                                                "openapi",
                                                "3.2.0",
                                                "info",
                                                Map.of("title", "Items", "version", "1"),
                                                "paths",
                                                paths)));
        assertEquals("OPERATION_LIMIT", result.diagnostics().getFirst().code());
    }

    @Test
    void rejectsExcessSchemasAndMarksInvalidConstraintIncomplete() {
        var props = new java.util.TreeMap<String, Object>();
        for (int i = 0; i < 513; i++) props.put("field" + i, Map.of("type", "integer"));
        var result =
                run(
                        fixture(
                                "3.2.0",
                                "Claims",
                                new com.google.gson.Gson().toJson(Map.of("properties", props))));
        assertEquals("SCHEMA_LIMIT", result.diagnostics().getFirst().code());
        result = run(fixture("3.2.0", "Claims", "{\"minimum\":\"small\"}"));
        assertTrue(result.candidate().contractJson().contains("\"complete\":false"));
    }

    @Test
    void qualifiesLegacyNullableAndModernNullType() {
        String legacy = "{\"type\":\"string\",\"nullable\":true}";
        var old =
                adapter.normalize(
                        new IntegrationAdapter.Format("openapi", "application/json", "3.0.4"),
                        fixture("3.0.4", "Claims", legacy));
        assertTrue(old.diagnostics().isEmpty());
        assertTrue(old.candidate().contractJson().contains("\"nullable\":true"));
        assertTrue(
                run(fixture("3.2.0", "Claims", legacy)).diagnostics().stream()
                        .anyMatch(d -> d.code().equals("DIALECT_KEYWORD")));
        assertTrue(
                run(fixture("3.2.0", "Claims", "{\"type\":[\"string\",\"null\"]}"))
                        .diagnostics()
                        .isEmpty());
    }

    @Test
    void forbiddenAddressesCauseNoSocketConnectionOrFileRead(
            @org.junit.jupiter.api.io.TempDir java.nio.file.Path dir) throws Exception {
        var path =
                java.nio.file.Files.writeString(dir.resolve("synthetic.json"), "{}")
                        .toAbsolutePath();
        var control =
                java.nio.file.Files.writeString(dir.resolve("control.json"), "{}").toAbsolutePath();
        try (var listener =
                        new java.net.ServerSocket(0, 1, java.net.InetAddress.getLoopbackAddress());
                var recording = new jdk.jfr.Recording()) {
            recording.enable("jdk.FileRead").withThreshold(java.time.Duration.ZERO);
            recording.start();
            for (String address :
                    java.util.List.of(
                            "http://127.0.0.1:" + listener.getLocalPort() + "/fixture",
                            path.toUri().toASCIIString(),
                            "\\\\fixture\\share")) {
                String schema = new com.google.gson.Gson().toJson(Map.of("$ref", address));
                assertEquals(
                        "REFERENCE_DENIED",
                        run(fixture("3.2.0", "Items", schema)).diagnostics().getFirst().code());
            }
            listener.setSoTimeout(60);
            assertThrows(java.net.SocketTimeoutException.class, listener::accept);
            java.nio.file.Files.readString(control);
            recording.stop();
            var events = dir.resolve("file-events.jfr");
            recording.dump(events);
            var reads =
                    jdk.jfr.consumer.RecordingFile.readAllEvents(events).stream()
                            .filter(e -> e.getEventType().getName().equals("jdk.FileRead"))
                            .map(e -> e.getString("path"))
                            .toList();
            assertTrue(reads.contains(control.toString()));
            assertFalse(reads.contains(path.toString()));
        }
    }

    @Test
    void deadlineRetainsCapacityUntilTimedOutWorkExits() throws Exception {
        var release = new java.util.concurrent.CountDownLatch(1);
        var finished = new java.util.concurrent.CountDownLatch(4);
        try {
            for (int i = 0; i < 4; i++) {
                var result =
                        OpenApiAdapter.bounded(
                                () -> {
                                    try {
                                        while (release.getCount() != 0) {
                                            try {
                                                release.await();
                                            } catch (InterruptedException ignored) {
                                                /* Model a bounded vendor call that finishes later. */
                                            }
                                        }
                                        return OpenApiAdapter.reject("DONE");
                                    } finally {
                                        finished.countDown();
                                    }
                                },
                                50);
                assertEquals("PROCESSING_TIMEOUT", result.diagnostics().getFirst().code());
            }
            assertEquals(
                    "PARSER_BUSY",
                    run(fixture("3.2.0", "Items", SCHEMA)).diagnostics().getFirst().code());
        } finally {
            release.countDown();
        }
        assertTrue(finished.await(2, java.util.concurrent.TimeUnit.SECONDS));
        assertNotNull(run(fixture("3.2.0", "Items", SCHEMA)).candidate());
    }

    @Test
    void failingSharedSchemaCannotMarkLaterOperationComplete() {
        var format = new IntegrationAdapter.Format("openapi", "application/json", "3.2.0");
        var root =
                JsonParser.parseString(fixture("3.2.0", "Items", "{\"$ref\":\"types#/broken\"}"))
                        .getAsJsonObject();
        var paths = root.getAsJsonObject("paths");
        paths.add("/second", paths.get("/items").deepCopy());
        var result =
                adapter.normalize(
                        format,
                        "root",
                        Map.of(
                                "root",
                                root.toString(),
                                "types",
                                "{\"broken\":{\"const\":\"Bearer synthetic-private\"}}"));
        var contracts =
                JsonParser.parseString(result.candidate().contractJson())
                        .getAsJsonObject()
                        .getAsJsonObject("operations");
        assertEquals(2, contracts.size());
        for (var op : contracts.entrySet())
            assertFalse(op.getValue().getAsJsonObject().get("complete").getAsBoolean());
    }
}
