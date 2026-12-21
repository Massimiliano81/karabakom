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
import java.util.Set;

/** Immutable private view of one technical revision. Positions are derived from the retained
 * normalized adapter document; this value neither authorizes a source nor publishes a packet. */
public record NormalizedTechnicalContract(Origin origin, ContractSource source, String documentDigest,
        String revision, TechnicalMetadata technical, List<Operation> operations,
        List<IntegrationAdapter.Diagnostic> diagnostics, Completeness completeness) {
    /** Supported acquisition origins. */
    public enum Origin { NATIVE, OPENAPI, MCP, A2A }
    /** Structure evidence is distinct from an explicitly empty direction. */
    public enum Completeness { COMPLETE, EMPTY, UNDECLARED, UNKNOWN, MISSING, UNSUPPORTED, CONTRADICTORY }
    /** Position direction. */
    public enum Direction { INPUT, OUTPUT }

    /** One source-local position. The normalized operation path identifies the matcher target;
     * the source selector retains the original document reference, including a schema ref. */
    public record Position(Direction direction, String identity, boolean required, String cardinality,
            String dataType, String format, List<String> selectorPath, String sourceSelector, String semanticContext,
            String schemaDialect, Map<String, String> constraints) {
        public Position {
            Objects.requireNonNull(direction); Objects.requireNonNull(identity);
            selectorPath = List.copyOf(selectorPath);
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
            if ((completeness == Completeness.EMPTY || completeness == Completeness.UNDECLARED) && !positions.isEmpty())
                throw new IllegalArgumentException("Contradictory empty direction");
            if (completeness == Completeness.COMPLETE && positions.isEmpty())
                throw new IllegalArgumentException("Complete direction has no positions");
            if (completeness == Completeness.COMPLETE && positions.stream().anyMatch(p -> p.dataType().isBlank()))
                throw new IllegalArgumentException("Complete direction lacks technical type");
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
        if (completeness == Completeness.COMPLETE && (operations.isEmpty() || !diagnostics.isEmpty()
                || operations.stream().anyMatch(op -> op.identity().isBlank() || op.invocationBinding().isBlank()
                        || !supportedDirection(op.input(), origin == Origin.A2A)
                        || !supportedDirection(op.output(), origin == Origin.A2A || origin == Origin.MCP))))
            throw new IllegalArgumentException("Unsupported complete contract");
    }

    /** Distinguish a declared empty object schema from a no-payload marker or absent direction. */
    public boolean declaresSchema(Operation operation, boolean input) {
        var state = (input ? operation.input() : operation.output()).completeness();
        if (state == Completeness.COMPLETE) return true;
        if (state != Completeness.EMPTY || technical.contractJson() == null) return false;
        // OpenAPI generates a position for every declared schema. MCP and A2A
        // reach EMPTY only through a schema, whereas Native also has empty markers.
        return switch (origin) {
            case OPENAPI -> false;
            case MCP, A2A -> true;
            case NATIVE -> JsonParser.parseString(technical.contractJson()).getAsJsonObject()
                    .getAsJsonObject("operations").getAsJsonObject(operation.identity())
                    .has(input ? "inputSchema" : "outputSchema");
        };
    }

    private static boolean supportedDirection(DirectionEvidence direction, boolean optional) {
        return direction.completeness() == Completeness.COMPLETE || direction.completeness() == Completeness.EMPTY
                || optional && direction.completeness() == Completeness.UNDECLARED;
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

    private static Completeness worse(Completeness a, Completeness b) {
        if (b == Completeness.EMPTY || b == Completeness.UNDECLARED) return a;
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
                case NATIVE -> value(op, "protocol") + ":" + value(op, "accessLocation");
            };
            Map<String,String> attributes = new LinkedHashMap<>();
            for (String key : switch (origin) {
                case OPENAPI -> List.of("method", "path", "operationId");
                case MCP -> List.of("name");
                case A2A -> List.of("advertisedSkillId", "selector", "supplementDigest");
                case NATIVE -> List.of("stableBinding", "bindingRevision", "operation", "name",
                        "offeringRevision", "contractRevision", "protocol", "protocolVersion",
                        "interactionMode", "endpoint", "accessLocation", "transport");
            }) if (op.has(key)) attributes.put(key, value(op, key));
            if (origin == Origin.NATIVE && op.has("containers"))
                attributes.put("containers", op.get("containers").toString());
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
                    input = schemaDirection(op, legacy.key(), "inputSchema", Direction.INPUT,
                            "operations/" + legacy.key() + "/inputSchema", "json-schema-2020-12");
                    output = !op.has("outputSchema") ? new DirectionEvidence(Completeness.UNDECLARED, List.of())
                            : schemaDirection(op, legacy.key(), "outputSchema", Direction.OUTPUT,
                            "operations/" + legacy.key() + "/outputSchema", "json-schema-2020-12");
                }
                case NATIVE -> {
                    String schemaDialect = value(op, "schemaDialect");
                    input = bool(op, "emptyInput")
                            ? new DirectionEvidence(Completeness.EMPTY, List.of())
                            : schemaDirection(op, legacy.key(), "inputSchema", Direction.INPUT,
                                    "operations/" + legacy.key() + "/inputSchema", schemaDialect);
                    output = bool(op, "emptyOutput")
                            ? new DirectionEvidence(Completeness.EMPTY, List.of())
                            : schemaDirection(op, legacy.key(), "outputSchema", Direction.OUTPUT,
                                    "operations/" + legacy.key() + "/outputSchema", schemaDialect);
                    JsonObject selectors = object(op, "selectors");
                    input = nativeSelectors(input, object(selectors, "input"));
                    output = nativeSelectors(output, object(selectors, "output"));
                    if (bool(op, "emptyInput") && op.has("inputSchema"))
                        input = new DirectionEvidence(Completeness.CONTRADICTORY, List.of());
                    if (bool(op, "emptyOutput") && op.has("outputSchema"))
                        output = new DirectionEvidence(Completeness.CONTRADICTORY, List.of());
                    if (schemaDialect.isEmpty() && (op.has("inputSchema") || op.has("outputSchema"))) {
                        input = new DirectionEvidence(worse(input.completeness(), Completeness.MISSING), input.positions());
                        output = new DirectionEvidence(worse(output.completeness(), Completeness.MISSING), output.positions());
                    } else if (!schemaDialect.isEmpty() && !"json-schema-2020-12".equals(schemaDialect)) {
                        input = new DirectionEvidence(worse(input.completeness(), Completeness.UNSUPPORTED), input.positions());
                        output = new DirectionEvidence(worse(output.completeness(), Completeness.UNSUPPORTED), output.positions());
                    }
                }
                case A2A -> {
                    if (!op.has("inputSchema") && !op.has("outputSchema")) {
                        input = output = new DirectionEvidence(Completeness.UNDECLARED, List.of());
                        break;
                    }
                    String supplementSelector = op.has("supplementDigest")
                            ? "sha256:" + value(op, "supplementDigest") + "#/" : "operations/" + legacy.key() + "/";
                    input = schemaDirection(op, legacy.key(), "inputSchema", Direction.INPUT,
                            supplementSelector + "inputSchema", value(op, "schemaDialect"));
                    output = schemaDirection(op, legacy.key(), "outputSchema", Direction.OUTPUT,
                            supplementSelector + "outputSchema", value(op, "schemaDialect"));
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
            state = worse(state, schemaStructure(root, schema, false, 0));
            String selector = key + "/parameters/" + entry.getKey() + "/schema";
            positions.add(position(Direction.INPUT, entry.getKey(), bool(p, "required"),
                    List.of("operations", key, "parameters", entry.getKey(), "schema"),
                    sourceSelector(schema, selector), resolve(root, schema), dialect));
        }
        if (op.has("requestBody")) {
            JsonObject body = op.getAsJsonObject("requestBody");
            JsonObject media = object(body, "content");
            if (media.size() == 0) return new DirectionEvidence(Completeness.MISSING, positions);
            for (var entry : media.entrySet()) {
                JsonObject content = entry.getValue().getAsJsonObject();
                if (!content.has("schema")) return new DirectionEvidence(Completeness.MISSING, positions);
                state = worse(state, schemaStructure(root, content.getAsJsonObject("schema"), false, 0));
                addSchemaPositions(root, positions, Direction.INPUT, entry.getKey(), bool(body, "required"),
                        List.of("operations", key, "requestBody", "content", entry.getKey(), "schema"),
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
                state = worse(state, schemaStructure(root, content.getAsJsonObject("schema"), false, 0));
                addSchemaPositions(root, positions, Direction.OUTPUT, entry.getKey() + "/" + alternative.getKey(), true,
                        List.of("operations", key, "responses", entry.getKey(), "content", alternative.getKey(), "schema"),
                        key + "/responses/" + entry.getKey() + "/content/" + alternative.getKey() + "/schema",
                        content.getAsJsonObject("schema"), dialect);
            }
        }
        return new DirectionEvidence(positions.isEmpty() && state == Completeness.COMPLETE
                ? Completeness.EMPTY : worse(state, structure(positions)), positions);
    }

    private static DirectionEvidence schemaDirection(JsonObject op, String operation, String field, Direction direction,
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
            var member = position(direction, entry.getKey(), required,
                    List.of("operations", operation, field, "properties", entry.getKey()),
                    selector + "/properties/" + pointerSegment(entry.getKey()), entry.getValue().getAsJsonObject(), dialect);
            positions.add(withParent(member, schema, selector));
        }
        Completeness state = schemaStructure(null, schema, positions.isEmpty(), 0);
        return new DirectionEvidence(positions.isEmpty() && state == Completeness.COMPLETE
                ? Completeness.EMPTY : worse(state, structure(positions)), positions);
    }

    private static DirectionEvidence nativeSelectors(DirectionEvidence evidence, JsonObject selectors) {
        if (selectors.isEmpty()) return evidence;
        var positions = evidence.positions().stream().map(position -> {
            if (!selectors.has(position.identity())) return position;
            return new Position(position.direction(), position.identity(), position.required(), position.cardinality(),
                    position.dataType(), position.format(), position.selectorPath(), selectors.get(position.identity()).getAsString(),
                    position.semanticContext(), position.schemaDialect(), position.constraints());
        }).toList();
        return new DirectionEvidence(evidence.completeness(), positions);
    }

    private static void addSchemaPositions(JsonObject root, List<Position> positions, Direction direction, String identity,
            boolean required, List<String> path, String selector, JsonObject schema, String dialect) {
        selector = sourceSelector(schema, selector);
        schema = resolve(root, schema);
        JsonObject properties = object(schema, "properties");
        if ("object".equals(value(schema, "type")) && properties.size() > 0) {
            for (var entry : properties.entrySet()) {
                boolean memberRequired = schema.has("required") && schema.getAsJsonArray("required").asList()
                        .stream().anyMatch(item -> item.getAsString().equals(entry.getKey()));
                var memberSchema = entry.getValue().getAsJsonObject();
                var memberPath = new ArrayList<>(path);
                memberPath.add("properties");
                memberPath.add(entry.getKey());
                var member = position(direction, identity + "/" + entry.getKey(), required && memberRequired,
                        memberPath,
                        sourceSelector(memberSchema, selector + "/properties/" + pointerSegment(entry.getKey())),
                        resolve(root, entry.getValue().getAsJsonObject()), dialect);
                positions.add(withParent(member, schema, selector));
            }
        } else positions.add(position(direction, identity, required, path, selector, schema, dialect));
    }

    private static String sourceSelector(JsonObject schema, String fallback) {
        String reference = value(schema, "$ref");
        return reference.isEmpty() ? fallback : reference;
    }

    private static String pointerSegment(String value) { return value.replace("~", "~0").replace("/", "~1"); }

    private static Position withParent(Position member, JsonObject schema, String selector) {
        var parent = new JsonObject();
        for (var fact : schema.entrySet()) if (!"properties".equals(fact.getKey()))
            parent.add(fact.getKey(), fact.getValue().deepCopy());
        var constraints = new LinkedHashMap<>(member.constraints());
        constraints.put("parent", parent.toString());
        return new Position(member.direction(), member.identity(), member.required(), member.cardinality(),
                member.dataType(), member.format(), member.selectorPath(), member.sourceSelector(), selector,
                member.schemaDialect(), constraints);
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

    /** Walk only the retained bounded schema subset; the source contract JSON remains authoritative. */
    private static Completeness schemaStructure(JsonObject root, JsonObject schema, boolean noPositions, int depth) {
        if (depth > 8) return Completeness.UNSUPPORTED;
        if (!Set.of("type", "properties", "required", "description", "title", "items", "additionalProperties",
                "annotationDigests",
                "enum", "const", "format", "minimum", "maximum", "minLength", "maxLength", "pattern",
                "minItems", "maxItems", "minProperties", "maxProperties", "nullable", "$ref",
                "allOf", "anyOf", "oneOf", "not", "if", "then", "else", "patternProperties",
                "unevaluatedProperties", "dependentSchemas", "prefixItems").containsAll(schema.keySet()))
            return Completeness.UNSUPPORTED;
        for (String key : List.of("allOf", "anyOf", "oneOf", "not", "if", "then", "else",
                "patternProperties", "unevaluatedProperties", "dependentSchemas", "prefixItems"))
            if (schema.has(key)) return Completeness.UNSUPPORTED;
        if (schema.has("annotationDigests")) {
            if (!schema.get("annotationDigests").isJsonArray()
                    || schema.getAsJsonArray("annotationDigests").isEmpty()
                    || schema.getAsJsonArray("annotationDigests").size()>8)
                return Completeness.UNSUPPORTED;
            for (var item:schema.getAsJsonArray("annotationDigests"))
                if (!item.isJsonPrimitive() || !item.getAsJsonPrimitive().isString()
                        || !item.getAsString().matches("[0-9a-f]{64}")) return Completeness.UNSUPPORTED;
        }
        if (schema.has("$ref")) {
            JsonObject resolved = root == null ? schema : resolve(root, schema);
            return resolved == schema ? Completeness.UNKNOWN : schemaStructure(root, resolved, noPositions, depth + 1);
        }
        if (schema.has("additionalProperties")
                && (!schema.get("additionalProperties").isJsonPrimitive()
                    || !schema.get("additionalProperties").getAsJsonPrimitive().isBoolean()
                    || schema.get("additionalProperties").getAsBoolean()))
            return Completeness.UNSUPPORTED;
        for (String key : List.of("minimum", "maximum")) if (schema.has(key)) {
            try {
                if (!schema.get(key).getAsJsonPrimitive().isNumber()) return Completeness.CONTRADICTORY;
                schema.get(key).getAsBigDecimal();
            } catch (RuntimeException invalid) { return Completeness.CONTRADICTORY; }
        }
        if (schema.has("pattern")) {
            try {
                if (!schema.get("pattern").getAsJsonPrimitive().isString()) return Completeness.CONTRADICTORY;
                java.util.regex.Pattern.compile(schema.get("pattern").getAsString());
            }
            catch (RuntimeException invalid) { return Completeness.CONTRADICTORY; }
        }
        String type = value(schema, "type");
        if (schema.has("enum")) {
            if (!schema.get("enum").isJsonArray() || schema.getAsJsonArray("enum").isEmpty()
                    || schema.getAsJsonArray("enum").size() > 32) return Completeness.CONTRADICTORY;
            for (var item : schema.getAsJsonArray("enum"))
                if (!literalFits(type, item)) return Completeness.UNSUPPORTED;
        }
        if (schema.has("const") && !literalFits(type, schema.get("const"))) return Completeness.UNSUPPORTED;
        if (!"object".equals(type) && (schema.has("properties") || schema.has("required")
                || schema.has("additionalProperties") || schema.has("minProperties") || schema.has("maxProperties")))
            return Completeness.CONTRADICTORY;
        if (!"array".equals(type) && (schema.has("minItems") || schema.has("maxItems")))
            return Completeness.CONTRADICTORY;
        if (!Set.of("integer", "number").contains(type)
                && (schema.has("minimum") || schema.has("maximum"))) return Completeness.CONTRADICTORY;
        if (!"string".equals(type)
                && (schema.has("minLength") || schema.has("maxLength") || schema.has("pattern")))
            return Completeness.CONTRADICTORY;
        if ("array".equals(type)) {
            if (!schema.has("items") || !schema.get("items").isJsonObject()) return Completeness.MISSING;
            Completeness itemBounds = bounds(schema, "minItems", "maxItems");
            return worse(itemBounds, schemaStructure(root, schema.getAsJsonObject("items"), false, depth + 1));
        }
        if (schema.has("items")) return Completeness.CONTRADICTORY;
        if ("object".equals(type)) {
            JsonObject properties = object(schema, "properties");
            if (properties.size() > 64) return Completeness.UNSUPPORTED;
            try {
                if (schema.has("required"))
                    for (var item : schema.getAsJsonArray("required"))
                        if (!properties.has(item.getAsString())) return Completeness.CONTRADICTORY;
            } catch (RuntimeException invalid) { return Completeness.CONTRADICTORY; }
            if (!schema.has("additionalProperties")) return Completeness.UNKNOWN;
            Completeness state = bounds(schema, "minProperties", "maxProperties");
            for (var entry : properties.entrySet()) {
                if (!entry.getValue().isJsonObject()) return Completeness.UNSUPPORTED;
                state = worse(state, schemaStructure(root, entry.getValue().getAsJsonObject(), false, depth + 1));
            }
            return noPositions && !properties.isEmpty() ? worse(state, Completeness.UNKNOWN) : state;
        }
        if (!Set.of("string", "integer", "number", "boolean").contains(type)) return Completeness.UNKNOWN;
        if ("string".equals(type) && bounds(schema, "minLength", "maxLength") != Completeness.COMPLETE)
            return Completeness.CONTRADICTORY;
        if (Set.of("integer", "number").contains(type) && schema.has("minimum") && schema.has("maximum")) {
            try {
                if (schema.get("minimum").getAsBigDecimal().compareTo(schema.get("maximum").getAsBigDecimal()) > 0)
                    return Completeness.CONTRADICTORY;
            } catch (RuntimeException invalid) { return Completeness.CONTRADICTORY; }
        }
        return noPositions ? Completeness.UNKNOWN : Completeness.COMPLETE;
    }

    private static Completeness bounds(JsonObject schema, String lower, String upper) {
        try {
            if (schema.has(lower) && !schema.get(lower).getAsString().matches("0|[1-9][0-9]{0,8}")
                    || schema.has(upper) && !schema.get(upper).getAsString().matches("0|[1-9][0-9]{0,8}"))
                return Completeness.CONTRADICTORY;
            int min = schema.has(lower) ? schema.get(lower).getAsInt() : 0;
            int max = schema.has(upper) ? schema.get(upper).getAsInt() : Integer.MAX_VALUE;
            return min < 0 || max < min ? Completeness.CONTRADICTORY : Completeness.COMPLETE;
        } catch (RuntimeException invalid) { return Completeness.CONTRADICTORY; }
    }

    private static boolean literalFits(String type, com.google.gson.JsonElement value) {
        if (!value.isJsonPrimitive()) return false;
        var literal = value.getAsJsonPrimitive();
        return switch (type) {
            case "string" -> literal.isString();
            case "integer" -> literal.isNumber() && literal.getAsString().matches("-?(0|[1-9][0-9]*)");
            case "number" -> literal.isNumber();
            case "boolean" -> literal.isBoolean();
            default -> false;
        };
    }

    private static Position position(Direction direction, String identity, boolean required, List<String> path, String selector,
            JsonObject schema, String dialect) {
        Map<String,String> constraints = new LinkedHashMap<>();
        for (String key : List.of("minimum", "maximum", "minLength", "maxLength", "pattern",
                "minItems", "maxItems", "enum", "const", "nullable", "items", "additionalProperties",
                "allOf", "oneOf", "anyOf", "not", "minProperties", "maxProperties"))
            if (schema.has(key)) constraints.put(key, schema.get(key).toString());
        if (schema.has("properties")) constraints.put("structure", schema.toString());
        String cardinality = "array".equals(value(schema, "type"))
                ? (schema.has("minItems") ? schema.get("minItems").getAsString() : "0")
                    + ".." + (schema.has("maxItems") ? schema.get("maxItems").getAsString() : "*")
                : required ? "1..1" : "0..1";
        return new Position(direction, identity, required, cardinality,
                value(schema, "type"), value(schema, "format"), path, selector, "", dialect, constraints);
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
