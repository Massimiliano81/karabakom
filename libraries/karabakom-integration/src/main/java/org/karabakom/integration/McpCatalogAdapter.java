// SPDX-License-Identifier: Apache-2.0
package org.karabakom.integration;

import com.google.gson.*;
import java.util.*;

/** Normalizes a complete, acquired modern MCP tool listing. The endpoint and server identity
 * remain technical evidence; neither supplies a provider assignment or semantic assertion. */
public final class McpCatalogAdapter implements IntegrationAdapter {
    static final Format FORMAT = new Format("mcp", "application/json", "2026-07-28");
    private static final Identity ID = new Identity("mcp", "1");
    private static final Set<String> SCHEMA_KEYS = Set.of("type", "properties", "required", "description", "title",
            "items", "additionalProperties", "enum", "const", "format", "minimum", "maximum",
            "minLength", "maxLength", "pattern", "minItems", "maxItems");

    @Override public Identity identity() { return ID; }
    @Override public Set<Format> formats() { return Set.of(FORMAT); }

    /** A catalog document is an acquired bundle with discover and numbered listing pages. */
    @Override public Result normalize(Format format, String document) {
        return OpenApiAdapter.bounded(() -> {
            if (!FORMAT.equals(format)) return reject("UNSUPPORTED_FORMAT");
            try {
                var bundle = JsonParser.parseString(document).getAsJsonObject();
                var inputs = new TreeMap<String,String>();
                for (var entry : bundle.entrySet()) inputs.put(entry.getKey(),entry.getValue().getAsString());
                return normalize(format, "discover", inputs);
            } catch (RuntimeException invalid) { return reject("INVALID_DOCUMENT"); }
        }, 2000);
    }

    Result normalize(Format format, String root, Map<String,String> pages) {
        if (!FORMAT.equals(format) || !root.equals("discover") || !pages.containsKey(root)
                || pages.size() < 2 || pages.size() > 9) return reject("INCOMPLETE_CATALOG");
        try {
            JsonObject discover = result(pages.get(root));
            if (!versions(discover).contains(FORMAT.version())
                    || !discover.has("capabilities")
                    || !discover.getAsJsonObject("capabilities").has("tools")
                    || !discover.getAsJsonObject("capabilities").get("tools").isJsonObject())
                return reject("UNSUPPORTED_PROTOCOL");
            String serverName = "";
            var operations = new TreeMap<String,JsonObject>();
            var findings = new ArrayList<Diagnostic>();
            var technical = new ArrayList<TechnicalMetadata.Operation>();
            var cursors = new HashSet<String>();
            String pageScope = null;
            int totalBytes = 0;
            int count = pages.size()-1;
            for (int i=0;i<count;i++) {
                String page = pages.get("page"+i);
                if (page == null || (totalBytes += page.length()) > 131072) return reject("CATALOG_LIMIT");
                var listing = result(page);
                String scope = cacheScope(listing);
                if (pageScope != null && !pageScope.equals(scope)) return reject("INCONSISTENT_CATALOG");
                pageScope = scope;
                var tools = listing.getAsJsonArray("tools");
                if (tools == null || tools.size() > 64) return reject("CATALOG_LIMIT");
                for (var item : tools) {
                    if (!item.isJsonObject()) return reject("INVALID_TOOL");
                    var tool = item.getAsJsonObject();
                    String name = string(tool,"name");
                    if (!name.matches("[A-Za-z0-9_.-]{1,96}") || operations.containsKey(name)
                            || operations.size() >= 128) return reject("DUPLICATE_OR_INVALID_TOOL");
                    var input = tool.getAsJsonObject("inputSchema");
                    if (input == null || !schema(input,0)) return reject("UNSUPPORTED_INPUT_SCHEMA");
                    var output = tool.has("outputSchema") && tool.get("outputSchema").isJsonObject()
                            ? tool.getAsJsonObject("outputSchema") : null;
                    boolean supportedOutput = output != null && schema(output,0);
                    if (!supportedOutput) findings.add(new Diagnostic(tool.has("outputSchema") ? Severity.UNSUPPORTED : Severity.MISSING,
                            tool.has("outputSchema") ? "UNSUPPORTED_OUTPUT_SCHEMA" : "MISSING_OUTPUT_SCHEMA",name,false));
                    var op = new JsonObject();
                    op.addProperty("name",name);
                    op.addProperty("description",display(tool,"description"));
                    if (tool.has("title")) op.addProperty("title",display(tool,"title"));
                    op.add("inputSchema",input.deepCopy());
                    if (supportedOutput) op.add("outputSchema",output.deepCopy());
                    if (tool.has("annotations") && tool.get("annotations").isJsonObject()) {
                        var annotations = tool.getAsJsonObject("annotations");
                        var supported = new JsonObject();
                        if (annotations.has("title")) supported.addProperty("title",display(annotations,"title"));
                        for (String key : List.of("readOnlyHint","destructiveHint","idempotentHint","openWorldHint"))
                            if (annotations.has(key) && annotations.get(key).isJsonPrimitive()
                                    && annotations.get(key).getAsJsonPrimitive().isBoolean())
                                supported.add(key,annotations.get(key));
                        op.add("annotations",supported);
                    }
                    operations.put(name,op);
                    technical.add(new TechnicalMetadata.Operation(name,display(tool,"description"),
                            List.of(new TechnicalMetadata.Schema("json-schema-2020-12", "operations/"+name+"/inputSchema")),
                            supportedOutput ? List.of(new TechnicalMetadata.Schema("json-schema-2020-12", "operations/"+name+"/outputSchema")) : List.of(),
                            List.of("MCP"),List.of(),List.of()));
                }
                String next = listing.has("nextCursor") && !listing.get("nextCursor").isJsonNull()
                        ? string(listing,"nextCursor") : null;
                if (next != null && (!cursors.add(next) || next.length() > 512 || next.isBlank()))
                    return reject("REPEATED_CURSOR");
                if (i < count-1 && next == null || i == count-1 && next != null)
                    return reject("INCOMPLETE_CATALOG");
            }
            var contract = new JsonObject();
            contract.addProperty("protocolVersion",FORMAT.version());
            contract.addProperty("serverName",serverName);
            var inventory = new JsonObject();
            operations.forEach(inventory::add);
            contract.add("operations",inventory);
            return new Result(new TechnicalMetadata("MCP tool catalog",serverName,technical,contract.toString()),findings);
        } catch (RuntimeException invalid) { return reject("INVALID_CATALOG"); }
    }

    static JsonObject result(String document) {
        var envelope = new Gson().toJsonTree(new OpenApiInput().read("application/json",document)).getAsJsonObject();
        if (!string(envelope,"jsonrpc").equals("2.0") || !envelope.has("id")
                || !envelope.get("id").isJsonPrimitive()
                || !envelope.getAsJsonPrimitive("id").isNumber()
                || !envelope.get("id").getAsString().equals("1")
                || envelope.has("error") || !envelope.has("result"))
            throw new IllegalArgumentException("INVALID_MCP_RESPONSE");
        var result = envelope.getAsJsonObject("result");
        if (result.has("resultType") && !string(result,"resultType").equals("complete"))
            throw new IllegalArgumentException("UNSUPPORTED_MCP_RESULT");
        return result;
    }

    static List<String> versions(JsonObject discover) {
        var list = discover.getAsJsonArray("supportedVersions");
        if (list == null || list.size()>16) throw new IllegalArgumentException("INVALID_MCP_RESPONSE");
        var versions = new ArrayList<String>();
        for (var item:list) {
            if (!item.isJsonPrimitive() || !item.getAsJsonPrimitive().isString())
                throw new IllegalArgumentException("INVALID_MCP_RESPONSE");
            versions.add(item.getAsString());
        }
        return List.copyOf(versions);
    }

    private static String cacheScope(JsonObject result) {
        String scope = string(result,"cacheScope");
        if (!Set.of("private","public").contains(scope) || !result.has("ttlMs")
                || !result.get("ttlMs").isJsonPrimitive()
                || !result.getAsJsonPrimitive("ttlMs").isNumber()
                || !result.get("ttlMs").getAsString().matches("0|[1-9][0-9]{0,15}"))
            throw new IllegalArgumentException("INVALID_MCP_RESPONSE");
        return scope;
    }

    private static boolean schema(JsonObject value,int depth) {
        if (depth > 4 || value.size() > 32 || !SCHEMA_KEYS.containsAll(value.keySet())) return false;
        if (!value.has("type") || !value.get("type").isJsonPrimitive()) return false;
        String type = value.get("type").getAsString();
        if (!Set.of("object","array","string","integer","number","boolean","null").contains(type)) return false;
        if (depth == 0 && !type.equals("object")) return false;
        if (value.has("properties")) {
            if (!type.equals("object")) return false;
            var properties = value.getAsJsonObject("properties");
            if (properties == null || properties.size() > 32) return false;
            for (var entry : properties.entrySet())
                if (!entry.getKey().matches("[A-Za-z][A-Za-z0-9_-]{0,63}") || !entry.getValue().isJsonObject()
                        || !schema(entry.getValue().getAsJsonObject(),depth+1)) return false;
        }
        if (value.has("items") && (!type.equals("array") || !value.get("items").isJsonObject()
                || !schema(value.getAsJsonObject("items"),depth+1))) return false;
        if (value.has("required")) {
            var required = value.getAsJsonArray("required");
            if (!type.equals("object") || required == null || required.size() > 32) return false;
            for (var member : required) if (!member.isJsonPrimitive() || !value.getAsJsonObject("properties").has(member.getAsString())) return false;
        }
        return true;
    }

    private static String string(JsonObject object,String field) {
        if (object == null || !object.has(field) || !object.get(field).isJsonPrimitive()
                || !object.getAsJsonPrimitive(field).isString()) throw new IllegalArgumentException();
        return object.get(field).getAsString();
    }
    private static String display(JsonObject object,String field) {
        if (object == null || !object.has(field)) return "";
        String value = string(object,field);
        if (value.length()>512 || value.chars().anyMatch(Character::isISOControl)) throw new IllegalArgumentException();
        return value;
    }
    private static Result reject(String code) {
        return new Result(null,List.of(new Diagnostic(Severity.INVALID,code,"source",false)));
    }
}
