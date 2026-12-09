// SPDX-License-Identifier: Apache-2.0
package org.karabakom.integration;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Immutable private view of one technical revision. Positions are derived from the retained
 * normalized adapter document; this value neither authorizes a source nor publishes a packet. */
public record NormalizedTechnicalContract(Origin origin, ContractSource source, String documentDigest,
        String revision, TechnicalMetadata technical, List<Operation> operations,
        List<IntegrationAdapter.Diagnostic> diagnostics, Completeness completeness) {
    /** Supported acquisition origins. */
    public enum Origin { NATIVE, OPENAPI, MCP, A2A }
    /** Structure evidence is distinct from an explicitly empty direction. */
    public enum Completeness { COMPLETE, EMPTY, UNKNOWN, MISSING, UNSUPPORTED, CONTRADICTORY }
    /** Position direction. */
    public enum Direction { INPUT, OUTPUT }

    /** One source-local position, including its exact selector and supported schema facts. */
    public record Position(Direction direction, String identity, boolean required, String cardinality,
            String dataType, String format, String sourceSelector, String semanticContext,
            String schemaDialect, Map<String, String> constraints) {
        public Position {
            Objects.requireNonNull(direction); Objects.requireNonNull(identity);
            Objects.requireNonNull(sourceSelector); Objects.requireNonNull(schemaDialect);
            cardinality = cardinality == null ? "0..1" : cardinality;
            constraints = Map.copyOf(constraints);
        }
    }
    /** Exact evidence for one direction. An empty list alone never establishes emptiness. */
    public record DirectionEvidence(Completeness completeness, List<Position> positions) {
        public DirectionEvidence {
            Objects.requireNonNull(completeness);
            positions = List.copyOf(positions);
            if (completeness == Completeness.EMPTY && !positions.isEmpty())
                throw new IllegalArgumentException("Contradictory empty direction");
            if (completeness == Completeness.COMPLETE && positions.isEmpty())
                throw new IllegalArgumentException("Complete direction has no positions");
        }
    }
    /** An operation retains source-local identity, binding and origin-specific facts. */
    public record Operation(String identity, String description, String invocationBinding,
            Map<String, String> attributes, DirectionEvidence input, DirectionEvidence output) {
        public Operation {
            Objects.requireNonNull(identity); Objects.requireNonNull(invocationBinding);
            attributes = Map.copyOf(attributes);
            Objects.requireNonNull(input); Objects.requireNonNull(output);
        }
    }

    public NormalizedTechnicalContract {
        Objects.requireNonNull(origin); Objects.requireNonNull(source);
        Objects.requireNonNull(documentDigest); Objects.requireNonNull(revision);
        if (!documentDigest.matches("[0-9a-f]{64}") || revision.isBlank())
            throw new IllegalArgumentException("Invalid technical revision");
        Objects.requireNonNull(technical); Objects.requireNonNull(completeness);
        operations = List.copyOf(operations);
        diagnostics = List.copyOf(diagnostics);
    }

    /** Verify exact acquired bytes before projecting a retained adapter result. */
    public static NormalizedTechnicalContract from(ContractRevision revision, byte[] acquiredBytes) {
        Objects.requireNonNull(revision); Objects.requireNonNull(acquiredBytes);
        if (!revision.source().adapter().equals(revision.adapter()))
            throw new IllegalArgumentException("SOURCE_ADAPTER_CONFLICT");
        String digest = sha256(acquiredBytes);
        if (!digest.equalsIgnoreCase(revision.contentFingerprint()))
            throw new IllegalArgumentException("EVIDENCE_INTEGRITY_FAILURE");
        Origin origin = switch (revision.source().format().sourceType()) {
            case "openapi" -> Origin.OPENAPI;
            case "mcp" -> Origin.MCP;
            case "a2a" -> Origin.A2A;
            case "native" -> Origin.NATIVE;
            default -> throw new IllegalArgumentException("UNSUPPORTED_ORIGIN");
        };
        var result = revision.result();
        if (result.candidate() == null) throw new IllegalArgumentException("REJECTED_TECHNICAL_DOCUMENT");
        var operations = project(origin, result.candidate(), revision.source().format().version());
        Completeness state = operations.isEmpty() ? Completeness.MISSING : Completeness.COMPLETE;
        for (var operation : operations) {
            state = worse(state, operation.input().completeness());
            state = worse(state, operation.output().completeness());
        }
        for (var finding : result.diagnostics()) {
            Completeness impact = switch (finding.severity()) {
                case MISSING -> Completeness.MISSING;
                case UNSUPPORTED -> Completeness.UNSUPPORTED;
                case INVALID -> Completeness.CONTRADICTORY;
            };
            state = worse(state, impact);
        }
        return new NormalizedTechnicalContract(origin, revision.source(), digest, revision.revision(),
                result.candidate(), operations, result.diagnostics(), state);
    }

    /** Authenticated native declarations supply explicit position and empty-direction evidence. */
    public static NormalizedTechnicalContract nativeDeclaration(ContractSource source, byte[] exactBytes,
            String revision, TechnicalMetadata technical, List<Operation> declarations) {
        if (!"native".equals(source.format().sourceType()) || declarations.isEmpty())
            throw new IllegalArgumentException("INVALID_NATIVE_DECLARATION");
        Completeness state = Completeness.COMPLETE;
        for (var operation : declarations) {
            state = worse(state, operation.input().completeness());
            state = worse(state, operation.output().completeness());
        }
        return new NormalizedTechnicalContract(Origin.NATIVE, source, sha256(exactBytes), revision,
                technical, declarations, List.of(), state);
    }

    private static Completeness worse(Completeness a, Completeness b) {
        if (b == Completeness.EMPTY) return a;
        if (a == Completeness.CONTRADICTORY || b == Completeness.CONTRADICTORY) return Completeness.CONTRADICTORY;
        if (a == Completeness.UNSUPPORTED || b == Completeness.UNSUPPORTED) return Completeness.UNSUPPORTED;
        if (a == Completeness.MISSING || b == Completeness.MISSING) return Completeness.MISSING;
        if (a == Completeness.UNKNOWN || b == Completeness.UNKNOWN) return Completeness.UNKNOWN;
        return Completeness.COMPLETE;
    }

    private static List<Operation> project(Origin origin, TechnicalMetadata metadata, String dialect) {
        if (metadata.contractJson() == null) return metadata.operations().stream().map(op ->
                new Operation(op.key(), op.description(), String.join(",", op.bindings()), Map.of(),
                        new DirectionEvidence(Completeness.UNKNOWN, List.of()),
                        new DirectionEvidence(Completeness.UNKNOWN, List.of()))).toList();
        JsonObject root = JsonParser.parseString(metadata.contractJson()).getAsJsonObject();
        JsonObject inventory = object(root, "operations");
        var operations = new ArrayList<Operation>();
        for (var legacy : metadata.operations()) {
            JsonObject op = inventory.has(legacy.key()) ? inventory.getAsJsonObject(legacy.key()) : new JsonObject();
            String binding = switch (origin) {
                case OPENAPI -> value(op, "method") + " " + value(op, "path");
                case MCP -> "MCP:" + value(op, "name");
                case A2A -> "A2A:" + value(op, "advertisedSkillId");
                case NATIVE -> String.join(",", legacy.bindings());
            };
            Map<String,String> attributes = new LinkedHashMap<>();
            for (String key : switch (origin) {
                case OPENAPI -> List.of("method", "path", "operationId");
                case MCP -> List.of("name");
                case A2A -> List.of("advertisedSkillId", "selector");
                case NATIVE -> List.<String>of();
            }) if (op.has(key)) attributes.put(key, value(op, key));
            if (origin == Origin.MCP) {
                for (String key : List.of("protocolVersion", "serverName"))
                    if (root.has(key)) attributes.put(key, value(root, key));
            }
            if (origin == Origin.A2A) {
                for (String key : List.of("name", "agentVersion"))
                    if (root.has(key)) attributes.put(key, value(root, key));
                if (root.has("supportedInterfaces"))
                    attributes.put("supportedInterfaces", root.get("supportedInterfaces").toString());
            }
            DirectionEvidence input, output;
            switch (origin) {
                case OPENAPI -> {
                    input = openApiInput(root, legacy.key(), op, dialect);
                    output = openApiOutput(root, legacy.key(), op, dialect);
                }
                case MCP -> {
                    input = schemaDirection(op, "inputSchema", Direction.INPUT,
                            "operations/" + legacy.key() + "/inputSchema", "json-schema-2020-12");
                    output = schemaDirection(op, "outputSchema", Direction.OUTPUT,
                            "operations/" + legacy.key() + "/outputSchema", "json-schema-2020-12");
                }
                case A2A, NATIVE -> {
                    input = new DirectionEvidence(Completeness.MISSING, List.of());
                    output = new DirectionEvidence(Completeness.MISSING, List.of());
                }
                default -> throw new IllegalStateException();
            }
            if (op.has("complete") && !op.get("complete").getAsBoolean()) {
                input = new DirectionEvidence(worse(input.completeness(), Completeness.UNKNOWN), input.positions());
                output = new DirectionEvidence(worse(output.completeness(), Completeness.UNKNOWN), output.positions());
            }
            operations.add(new Operation(legacy.key(), legacy.description(), binding, attributes, input, output));
        }
        return List.copyOf(operations);
    }

    private static DirectionEvidence openApiInput(JsonObject root, String key, JsonObject op, String dialect) {
        var positions = new ArrayList<Position>();
        Completeness state = Completeness.COMPLETE;
        JsonObject parameters = object(op, "parameters");
        for (var entry : parameters.entrySet()) {
            JsonObject p = entry.getValue().getAsJsonObject();
            if (!p.has("schema")) return new DirectionEvidence(Completeness.MISSING, positions);
            JsonObject schema = p.getAsJsonObject("schema");
            state = worse(state, schemaStructure(resolve(root, schema), false));
            String selector = key + "/parameters/" + entry.getKey() + "/schema";
            positions.add(position(Direction.INPUT, entry.getKey(), bool(p, "required"),
                    sourceSelector(schema, selector), resolve(root, schema), dialect));
        }
        if (op.has("requestBody")) {
            JsonObject body = op.getAsJsonObject("requestBody");
            JsonObject media = object(body, "content");
            if (media.size() == 0) return new DirectionEvidence(Completeness.MISSING, positions);
            for (var entry : media.entrySet()) {
                JsonObject content = entry.getValue().getAsJsonObject();
                if (!content.has("schema")) return new DirectionEvidence(Completeness.MISSING, positions);
                state = worse(state, schemaStructure(resolve(root, content.getAsJsonObject("schema")), false));
                addSchemaPositions(root, positions, Direction.INPUT, entry.getKey(), bool(body, "required"),
                        key + "/requestBody/content/" + entry.getKey() + "/schema",
                        content.getAsJsonObject("schema"), dialect);
            }
        }
        return new DirectionEvidence(positions.isEmpty() && state == Completeness.COMPLETE
                ? Completeness.EMPTY : worse(state, structure(positions)), positions);
    }

    private static DirectionEvidence openApiOutput(JsonObject root, String key, JsonObject op, String dialect) {
        JsonObject responses = object(op, "responses");
        if (responses.size() == 0) return new DirectionEvidence(Completeness.MISSING, List.of());
        var positions = new ArrayList<Position>();
        Completeness state = Completeness.COMPLETE;
        for (var entry : responses.entrySet()) {
            JsonObject media = object(entry.getValue().getAsJsonObject(), "content");
            if (media.size() == 0 && !List.of("204", "205", "304").contains(entry.getKey()))
                state = worse(state, Completeness.MISSING);
            for (var alternative : media.entrySet()) {
                JsonObject content = alternative.getValue().getAsJsonObject();
                if (!content.has("schema")) return new DirectionEvidence(Completeness.MISSING, positions);
                state = worse(state, schemaStructure(resolve(root, content.getAsJsonObject("schema")), false));
                addSchemaPositions(root, positions, Direction.OUTPUT, entry.getKey() + "/" + alternative.getKey(), true,
                        key + "/responses/" + entry.getKey() + "/content/" + alternative.getKey() + "/schema",
                        content.getAsJsonObject("schema"), dialect);
            }
        }
        return new DirectionEvidence(positions.isEmpty() && state == Completeness.COMPLETE
                ? Completeness.EMPTY : worse(state, structure(positions)), positions);
    }

    private static DirectionEvidence schemaDirection(JsonObject op, String field, Direction direction,
            String selector, String dialect) {
        if (!op.has(field)) return new DirectionEvidence(Completeness.MISSING, List.of());
        JsonObject schema = op.getAsJsonObject(field);
        if (!"object".equals(value(schema, "type")))
            return new DirectionEvidence(Completeness.UNSUPPORTED, List.of());
        JsonObject properties = object(schema, "properties");
        if (schema.has("required"))
            for (var item : schema.getAsJsonArray("required"))
                if (!properties.has(item.getAsString()))
                    return new DirectionEvidence(Completeness.CONTRADICTORY, List.of());
        var positions = new ArrayList<Position>();
        for (var entry : properties.entrySet()) {
            if (!entry.getValue().isJsonObject()) return new DirectionEvidence(Completeness.UNSUPPORTED, positions);
            boolean required = schema.has("required") && schema.getAsJsonArray("required").asList().stream()
                    .anyMatch(item -> item.getAsString().equals(entry.getKey()));
            positions.add(position(direction, entry.getKey(), required,
                    selector + "/properties/" + entry.getKey(), entry.getValue().getAsJsonObject(), dialect));
        }
        Completeness state = schemaStructure(schema, positions.isEmpty());
        return new DirectionEvidence(positions.isEmpty() && state == Completeness.COMPLETE
                ? Completeness.EMPTY : worse(state, structure(positions)), positions);
    }

    private static void addSchemaPositions(JsonObject root, List<Position> positions, Direction direction, String identity,
            boolean required, String selector, JsonObject schema, String dialect) {
        selector = sourceSelector(schema, selector);
        schema = resolve(root, schema);
        JsonObject properties = object(schema, "properties");
        if ("object".equals(value(schema, "type")) && properties.size() > 0) {
            for (var entry : properties.entrySet()) {
                boolean memberRequired = schema.has("required") && schema.getAsJsonArray("required").asList()
                        .stream().anyMatch(item -> item.getAsString().equals(entry.getKey()));
                positions.add(position(direction, identity + "/" + entry.getKey(), required && memberRequired,
                        selector + "/properties/" + entry.getKey(), entry.getValue().getAsJsonObject(), dialect));
            }
        } else positions.add(position(direction, identity, required, selector, schema, dialect));
    }

    private static String sourceSelector(JsonObject schema, String fallback) {
        String reference = value(schema, "$ref");
        return reference.isEmpty() ? fallback : reference;
    }

    private static JsonObject resolve(JsonObject root, JsonObject schema) {
        String reference = value(schema, "$ref");
        if (reference.isEmpty()) return schema;
        JsonObject definitions = object(root, "schemas");
        return definitions.has(reference) && definitions.get(reference).isJsonObject()
                ? definitions.getAsJsonObject(reference) : schema;
    }

    private static Completeness structure(List<Position> positions) {
        return positions.stream().anyMatch(position -> position.dataType().isEmpty())
                ? Completeness.UNKNOWN : Completeness.COMPLETE;
    }

    /** The bounded position view cannot claim to cover JSON Schema structures it does not model. */
    private static Completeness schemaStructure(JsonObject schema, boolean noPositions) {
        for (String key : List.of("allOf", "anyOf", "oneOf", "not", "if", "then", "else",
                "patternProperties", "unevaluatedProperties", "dependentSchemas", "prefixItems"))
            if (schema.has(key)) return Completeness.UNSUPPORTED;
        if (schema.has("$ref")) return Completeness.UNKNOWN;
        if (schema.has("additionalProperties")
                && (!schema.get("additionalProperties").isJsonPrimitive()
                    || schema.get("additionalProperties").getAsBoolean()))
            return Completeness.UNSUPPORTED;
        if ("array".equals(value(schema, "type")) || schema.has("items"))
            return Completeness.UNSUPPORTED;
        if ("object".equals(value(schema, "type"))) {
            JsonObject properties = object(schema, "properties");
            if (schema.has("required"))
                for (var item : schema.getAsJsonArray("required"))
                    if (!properties.has(item.getAsString())) return Completeness.CONTRADICTORY;
            if (!schema.has("additionalProperties")) return Completeness.UNKNOWN;
            if (schema.has("minProperties") || schema.has("maxProperties"))
                return Completeness.UNSUPPORTED;
            for (var entry : properties.entrySet()) {
                if (!entry.getValue().isJsonObject()) return Completeness.UNSUPPORTED;
                JsonObject member = entry.getValue().getAsJsonObject();
                if ("object".equals(value(member, "type")) || "array".equals(value(member, "type")))
                    return Completeness.UNSUPPORTED;
                for (String key : List.of("$ref", "allOf", "anyOf", "oneOf", "not", "items"))
                    if (member.has(key)) return Completeness.UNSUPPORTED;
            }
            return noPositions && !properties.isEmpty() ? Completeness.UNKNOWN : Completeness.COMPLETE;
        }
        return noPositions ? Completeness.UNKNOWN : Completeness.COMPLETE;
    }

    private static Position position(Direction direction, String identity, boolean required, String selector,
            JsonObject schema, String dialect) {
        Map<String,String> constraints = new LinkedHashMap<>();
        for (String key : List.of("minimum", "maximum", "minLength", "maxLength", "pattern",
                "minItems", "maxItems", "enum", "const", "nullable", "items", "additionalProperties",
                "allOf", "oneOf", "anyOf", "not", "minProperties", "maxProperties"))
            if (schema.has(key)) constraints.put(key, schema.get(key).toString());
        return new Position(direction, identity, required, required ? "1..1" : "0..1",
                value(schema, "type"), value(schema, "format"), selector, "", dialect, constraints);
    }

    private static JsonObject object(JsonObject parent, String key) {
        return parent.has(key) && parent.get(key).isJsonObject() ? parent.getAsJsonObject(key) : new JsonObject();
    }
    private static String value(JsonObject parent, String key) {
        return parent.has(key) && parent.get(key).isJsonPrimitive() ? parent.get(key).getAsString() : "";
    }
    private static boolean bool(JsonObject parent, String key) {
        return parent.has(key) && parent.get(key).isJsonPrimitive() && parent.get(key).getAsBoolean();
    }
    static String sha256(byte[] bytes) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)); }
        catch (NoSuchAlgorithmException impossible) { throw new IllegalStateException(impossible); }
    }
}
