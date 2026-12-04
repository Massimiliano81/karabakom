// SPDX-License-Identifier: Apache-2.0
package org.karabakom.integration;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import io.openapiparser.OpenApiParser;
import io.openapiprocessor.jsonschema.schema.DocumentLoader;
import io.openapiprocessor.jsonschema.schema.DocumentStore;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;
import java.util.concurrent.Semaphore;
import java.util.regex.Pattern;

/**
 * Normalizes acquired OpenAPI descriptions into private technical evidence. Each call owns its
 * parser and finite document store. Logical names have no filesystem meaning.
 */
public final class OpenApiAdapter implements IntegrationAdapter {
    static final Identity ID = new Identity("openapi", "1");
    private final boolean annotations;

    /** Preserve normalization version one for existing source assignments. */
    public OpenApiAdapter() { this(false); }

    /** Opt into the version-two annotation inventory for newly configured sources. */
    public OpenApiAdapter(boolean annotations) { this.annotations = annotations; }

    private static final Gson JSON =
            new GsonBuilder().serializeNulls().disableHtmlEscaping().create();
    private static final Set<String> VERSIONS = Set.of("3.0.4", "3.1.1", "3.2.0");
    private static final Set<String> METHODS =
            words("get put post delete options head patch trace");
    private static final Set<String> SCHEMA =
            words(
                    "type format nullable required enum const minimum maximum exclusiveMinimum"
                        + " exclusiveMaximum multipleOf minLength maxLength pattern minItems"
                        + " maxItems uniqueItems minProperties maxProperties readOnly writeOnly"
                        + " additionalProperties allOf oneOf anyOf not items properties"
                        + " discriminator description title deprecated $ref");
    private static final Set<String> OMIT = words("example examples externalDocs");
    private static final Pattern SENSITIVE =
            Pattern.compile(
                    "(?i)(authorization|bearer\\s|password|secret|api[-_ ]?key|token[=: ]|://[^/"
                        + " ]+@|[?&][^ ]+=|-----begin|[a-z0-9_+/=-]{36,})");
    private static final Semaphore SLOTS = new Semaphore(4);

    /** Exact supported parser input types and patch versions. */
    @Override
    public Set<Format> formats() {
        var formats = new HashSet<Format>();
        for (String v : VERSIONS)
            for (String media : List.of("application/json", "application/yaml"))
                formats.add(new Format("openapi", media, v));
        return Set.copyOf(formats);
    }

    /** Stable normalization algorithm identifier. */
    @Override
    public Identity identity() {
        return annotations ? new Identity("openapi","2") : ID;
    }

    /**
     * Normalize one bounded logical document. Workspace admission separately verifies acquisition.
     */
    @Override
    public Result normalize(Format format, String document) {
        return normalize(format, "root", Map.of("root", document));
    }

    Result normalize(Format format, String root, Map<String, String> supplied) {
        return bounded(
                () -> {
                    if (!formats().contains(format)) return reject("UNSUPPORTED_FORMAT");
                    return new Run(format).parse(root, supplied);
                },
                2000);
    }

    /**
     * Hold a permit until the worker exits, including after a caller timeout. The worker can access
     * only its bounded input and cannot commit or publish results.
     */
    static Result bounded(java.util.function.Supplier<Result> work, int millis) {
        if (Thread.currentThread().isInterrupted()) return reject("PROCESSING_CANCELLED");
        if (!SLOTS.tryAcquire()) return reject("PARSER_BUSY");
        var task =
                new java.util.concurrent.FutureTask<Result>(
                        () -> {
                            try {
                                return work.get();
                            } catch (OpenApiInput.Fault e) {
                                return reject(e.getMessage());
                            } catch (RuntimeException invalid) {
                                return reject("INVALID_DOCUMENT");
                            } finally {
                                SLOTS.release();
                            }
                        });
        Thread worker = Thread.ofVirtual().unstarted(task);
        try {
            worker.start();
        } catch (RuntimeException | Error failure) {
            SLOTS.release();
            throw failure;
        }
        try {
            return task.get(millis, java.util.concurrent.TimeUnit.MILLISECONDS);
        } catch (InterruptedException cancelled) {
            worker.interrupt();
            Thread.currentThread().interrupt();
            return reject("PROCESSING_CANCELLED");
        } catch (java.util.concurrent.TimeoutException timeout) {
            worker.interrupt();
            return reject("PROCESSING_TIMEOUT");
        } catch (java.util.concurrent.ExecutionException failure) {
            return reject("PARSER_FAILURE");
        }
    }

    static Result reject(String code) {
        return new Result(
                null,
                List.of(
                        new Diagnostic(
                                Severity.INVALID, code, "source", code.equals("PARSER_BUSY"))));
    }

    static boolean sensitiveIdentifier(String value) {
        return SENSITIVE.matcher(value).find();
    }

    private static Set<String> words(String s) {
        return Set.of(s.split(" "));
    }

    static String fingerprint(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException impossible) {
            throw new AssertionError(impossible);
        }
    }

    private static String hash(String s) {
        return fingerprint(s.getBytes(StandardCharsets.UTF_8));
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> object(Object v) {
        if (!(v instanceof Map<?, ?>)) throw OpenApiInput.failure("EXPECTED_OBJECT");
        return (Map<String, Object>) v;
    }

    private final class Run {
        final Format format;
        final OpenApiInput input = new OpenApiInput();
        final Map<String, Object> docs = new TreeMap<>();
        final List<Diagnostic> findings = new ArrayList<>();
        final List<TechnicalMetadata.Operation> operations = new ArrayList<>();
        final Map<String, Object> contracts = new TreeMap<>();
        final Map<String, Object> definitions = new TreeMap<>();
        final Set<String> operationIds = new HashSet<>();
        final Set<String> visiting = new HashSet<>();
        int refs, schemas, parameters;
        String location = "source";
        String documentId;
        String section = "document";

        Run(Format format) {
            this.format = format;
        }

        Result parse(String root, Map<String, String> supplied) {
            documentId = root;
            if (supplied.isEmpty() || supplied.size() > 8)
                throw OpenApiInput.failure("BUNDLE_LIMIT");
            int total = 0;
            for (var entry : supplied.entrySet()) {
                if (!name(entry.getKey())) throw OpenApiInput.failure("INVALID_DOCUMENT_ID");
                if (entry.getValue().length() > 65536
                        || (total += entry.getValue().getBytes(StandardCharsets.UTF_8).length)
                                > 131072) throw OpenApiInput.failure("BUNDLE_LIMIT");
                docs.put(entry.getKey(), input.read(format.mediaType(), entry.getValue()));
            }
            var api = object(docs.get(root));
            if (!format.version().equals(api.get("openapi")))
                throw OpenApiInput.failure("UNSUPPORTED_VERSION");
            // Screen even unused components before any third-party resolver sees the input.
            for (Object doc : docs.values()) inspect(doc);
            var store = new DocumentStore();
            docs.forEach((id, doc) -> store.addId(URI.create("bundle:/" + id), doc));
            // The private store is populated only from the screened bundle. A missing
            // member is diagnosed by the contract resolver.
            var loader =
                    new DocumentLoader(null, null) {
                        @Override
                        public Object loadDocument(String ignored) {
                            throw OpenApiInput.failure("REFERENCE_DENIED");
                        }

                        @Override
                        public Object loadDocument(URI uri) {
                            throw OpenApiInput.failure("REFERENCE_DENIED");
                        }
                    };
            // The vendor facade reads inline objects. Reference semantics come from the
            // original tree below, including missing members and recursive contracts.
            var result =
                    new OpenApiParser(store, loader)
                            .parse(URI.create("bundle:/" + root), modelView(api));
            var pathNames =
                    switch (result.getVersion()) {
                        case V30 ->
                                result.getModel(io.openapiparser.model.v30.OpenApi.class)
                                        .getPaths()
                                        .getPathItems()
                                        .keySet();
                        case V31 ->
                                result.getModel(io.openapiparser.model.v31.OpenApi.class)
                                        .getPaths()
                                        .getPathItems()
                                        .keySet();
                        case V32 ->
                                result.getModel(io.openapiparser.model.v32.OpenApi.class)
                                        .getPaths()
                                        .getPathItems()
                                        .keySet();
                        default -> throw OpenApiInput.failure("UNSUPPORTED_VERSION");
                    };
            if (!pathNames.equals(object(api.get("paths")).keySet()))
                throw OpenApiInput.failure("INVALID_PATH");
            var out = new TreeMap<String, Object>();
            out.put("openapi", format.version());
            out.put("document", root);
            out.put("info", fields(api.get("info"), "title version description summary", root));
            if (!(object(api.get("info")).get("title") instanceof String)
                    || !(object(api.get("info")).get("version") instanceof String))
                throw OpenApiInput.failure("INVALID_INFO");
            reportExtra(
                    api, words("openapi info paths servers security tags components externalDocs"));
            if (api.containsKey("tags"))
                out.put("tags", arrayFields(api.get("tags"), "name description", root));
            readComponents(api, root, out);
            for (String pathName : new TreeSet<>(pathNames)) {
                var path = Map.entry(pathName, object(api.get("paths")).get(pathName));
                if (!path.getKey().matches("/[a-zA-Z0-9_./{}~-]{0,255}")
                        || sensitive(path.getKey())) throw OpenApiInput.failure("INVALID_PATH");
                var item = object(path.getValue());
                if (item.containsKey("summary") || item.containsKey("description"))
                    warn("PATH_TEXT_UNREPRESENTED");
                for (String member : item.keySet()) {
                    if (!METHODS.contains(member)
                            && !Set.of("summary", "description", "servers", "parameters")
                                    .contains(member)
                            && !(member.equals("query") && format.version().equals("3.2.0")))
                        warn("UNSUPPORTED_PATH_MEMBER");
                }
                for (var op : item.entrySet()) {
                    String method = op.getKey();
                    if (METHODS.contains(method)
                            || method.equals("query") && format.version().equals("3.2.0"))
                        operation(root, api, item, path.getKey(), method, op.getValue());
                }
            }
            if (operations.isEmpty()) throw OpenApiInput.failure("NO_OPERATIONS");
            if (findings.stream().anyMatch(d -> d.pointer().equals("source")))
                for (var operation : contracts.values()) object(operation).put("complete", false);
            out.put("operations", contracts);
            out.put("schemas", definitions);
            var buffer = new StringBuilder();
            JSON.toJson(
                    out,
                    Map.class,
                    new java.io.Writer() {
                        @Override
                        public void write(char[] chars, int offset, int length) {
                            if (length > 131072 - buffer.length())
                                throw OpenApiInput.failure("METADATA_LIMIT");
                            input.check();
                            buffer.append(chars, offset, length);
                        }

                        @Override
                        public void flush() {}

                        @Override
                        public void close() {}
                    });
            String json = buffer.toString();
            if (json.getBytes(StandardCharsets.UTF_8).length > 131072)
                throw OpenApiInput.failure("METADATA_LIMIT");
            input.check();
            return new Result(new TechnicalMetadata("", "", operations, json), findings);
        }

        void readComponents(Map<String, Object> api, String doc, Map<String, Object> out) {
            if (!api.containsKey("components")) return;
            var components = object(api.get("components"));
            reportExtra(
                    components,
                    Set.of(
                            "schemas",
                            "securitySchemes",
                            "parameters",
                            "requestBodies",
                            "responses",
                            "headers"));
            if (components.containsKey("schemas"))
                object(components.get("schemas"))
                        .forEach(
                                (key, value) -> {
                                    if (!name(key) || sensitive(key))
                                        throw OpenApiInput.failure("INVALID_COMPONENT_NAME");
                                    String selector = doc + "#/components/schemas/" + key;
                                    visiting.add(selector);
                                    try {
                                        definitions.put(selector, schema(value, doc));
                                    } finally {
                                        visiting.remove(selector);
                                    }
                                });
            var schemes = new TreeMap<String, Object>();
            if (components.containsKey("securitySchemes"))
                object(components.get("securitySchemes"))
                        .forEach(
                                (key, value) -> {
                                    if (!name(key) || sensitive(key))
                                        throw OpenApiInput.failure("INVALID_SCHEME_NAME");
                                    String keys = "type scheme in name description bearerFormat";
                                    var scheme = fields(value, keys, doc);
                                    if (!Set.of(
                                                            "http",
                                                            "apiKey",
                                                            "mutualTLS",
                                                            "oauth2",
                                                            "openIdConnect")
                                                    .contains(String.valueOf(scheme.get("type")))
                                            || "http".equals(scheme.get("type"))
                                                    && !scheme.containsKey("scheme")
                                            || "apiKey".equals(scheme.get("type"))
                                                    && !(scheme.containsKey("name")
                                                            && Set.of("cookie", "header", "query")
                                                                    .contains(
                                                                            String.valueOf(
                                                                                    scheme.get(
                                                                                            "in")))))
                                        warn("INCOMPLETE_SECURITY_SCHEME");
                                    schemes.put(key, scheme);
                                    reportExtra(object(value), words(keys));
                                });
            out.put("securitySchemes", schemes);
        }

        Object modelView(Object value) {
            input.check();
            if (value instanceof List<?> list) return list.stream().map(this::modelView).toList();
            if (!(value instanceof Map<?, ?>)) return value;
            var model = new TreeMap<String, Object>();
            object(value)
                    .forEach(
                            (key, v) -> {
                                if (!key.equals("$ref")
                                        && !OMIT.contains(key)
                                        && !key.equals("default")) model.put(key, modelView(v));
                            });
            return model;
        }

        void inspect(Object value) {
            input.check();
            if (value instanceof Map<?, ?>) {
                var m = object(value);
                if (m.containsKey("$ref")) {
                    if (++refs > 256) throw OpenApiInput.failure("REFERENCE_LIMIT");
                    reference(m.get("$ref"));
                }
                for (String k :
                        List.of(
                                "$id",
                                "$self",
                                "$dynamicRef",
                                "$recursiveRef",
                                "$schema",
                                "jsonSchemaDialect"))
                    if (m.containsKey(k))
                        throw OpenApiInput.failure("UNSUPPORTED_BASE_OR_DYNAMIC_REFERENCE");
                m.values().forEach(this::inspect);
            } else if (value instanceof List<?> list) list.forEach(this::inspect);
        }

        static boolean name(String s) {
            return s.matches("[A-Za-z0-9_-][A-Za-z0-9_.-]{0,63}") && !s.contains("..");
        }

        static boolean sensitive(String s) {
            return SENSITIVE.matcher(s).find();
        }

        String[] reference(Object raw) {
            if (!(raw instanceof String ref) || ref.length() > 512)
                throw OpenApiInput.failure("INVALID_REFERENCE");
            var parts = ref.split("#", -1);
            if (parts.length > 2 || !parts[0].isEmpty() && !name(parts[0]))
                throw OpenApiInput.failure("REFERENCE_DENIED");
            if (parts.length == 2
                    && !parts[1].isEmpty()
                    && !parts[1].matches("(/[A-Za-z0-9_.~-]*)+"))
                throw OpenApiInput.failure("INVALID_POINTER");
            return parts;
        }

        private record Resolved(String document, Object value, String selector) {}

        private Resolved follow(String document, Object value) {
            var visited = new HashSet<String>();
            String selector = null;
            while (value instanceof Map<?, ?> object && object.containsKey("$ref")) {
                input.check();
                if (object.size() != 1) warn("REFERENCE_SIBLINGS");
                String[] parts = reference(object.get("$ref"));
                if (!parts[0].isEmpty()) document = parts[0];
                String pointer = parts.length == 2 ? parts[1] : "";
                selector = document + "#" + pointer;
                if (sensitive(selector)) throw OpenApiInput.failure("PRIVATE_OR_COMPLEX_VALUE");
                if (!visited.add(selector))
                    throw OpenApiInput.failure("CYCLIC_NON_SCHEMA_REFERENCE");
                if (visited.size() > 16) throw OpenApiInput.failure("REFERENCE_DEPTH_LIMIT");
                value = target(document, pointer);
                if (value == null) throw OpenApiInput.failure("UNRESOLVED_REFERENCE");
            }
            return new Resolved(document, value, selector);
        }

        Object target(String id, String pointer) {
            Object value = docs.get(id);
            if (!pointer.isEmpty())
                for (String token : pointer.substring(1).split("/", -1)) {
                    if (token.matches(".*~(?![01]).*"))
                        throw OpenApiInput.failure("INVALID_POINTER");
                    String key = token.replace("~1", "/").replace("~0", "~");
                    if (OMIT.contains(key) || key.equals("default") || key.startsWith("x-"))
                        throw OpenApiInput.failure("PRIVATE_REFERENCE_TARGET");
                    if (value instanceof Map<?, ?> map) value = map.get(key);
                    else if (value instanceof List<?> list && key.matches("0|[1-9][0-9]{0,5}")) {
                        int i = Integer.parseInt(key);
                        value = i < list.size() ? list.get(i) : null;
                    } else return null;
                }
            return value;
        }

        void operation(
                String doc,
                Map<String, Object> api,
                Map<String, Object> path,
                String template,
                String method,
                Object value) {
            if (operations.size() >= 128) throw OpenApiInput.failure("OPERATION_LIMIT");
            location = "op-" + hash(method + " " + template);
            int start = findings.size();
            var out = new TreeMap<String, Object>();
            out.put("method", method);
            out.put("path", template);
            try {
                var op = object(value);
                annotation(op, out);
                if (op.containsKey("x-semantic-ref")) {
                    Object citation = op.get("x-semantic-ref");
                    if (citation instanceof String text
                            && text.matches("urn:[a-zA-Z0-9._:-]{1,112}")
                            && !sensitive(text)) out.put("x-semantic-ref", text);
                    else warn("INVALID_CANDIDATE_ANNOTATION");
                }
                out.putAll(fields(op, "operationId summary description tags deprecated", doc));
                if (op.get("operationId") instanceof String id && !operationIds.add(id))
                    warn("DUPLICATE_OPERATION_ID");
                reportExtra(
                        op,
                        words(
                                "operationId summary description tags deprecated parameters"
                                    + " responses requestBody security servers x-semantic-ref" + (annotations ? " x-karabakom" : "")));
                var params = new TreeMap<String, Object>();
                section = "parameters";
                for (var layer : List.of(path, op))
                    if (layer.containsKey("parameters")) {
                        var seen = new HashSet<String>();
                        for (Object p : (List<?>) layer.get("parameters")) {
                            if (++parameters > 512) throw OpenApiInput.failure("PARAMETER_LIMIT");
                            var resolved = follow(doc, p);
                            var param =
                                    fields(
                                            resolved.value(),
                                            "name in required description style explode"
                                                + " allowReserved deprecated schema",
                                            resolved.document());
                            if (resolved.selector() != null)
                                param.put("sourceRef", resolved.selector());
                            if (!(param.get("name") instanceof String n)
                                    || !(param.get("in") instanceof String in)
                                    || !Set.of("query", "path", "header", "cookie").contains(in))
                                throw new IllegalArgumentException();
                            if (!seen.add(in + "/" + n)) warn("DUPLICATE_PARAMETER");
                            if (!param.containsKey("schema")
                                    || in.equals("path")
                                            && !Boolean.TRUE.equals(param.get("required")))
                                warn("INCOMPLETE_PARAMETER");
                            reportExtra(
                                    object(resolved.value()),
                                    words(
                                            "name in required description style explode"
                                                + " allowReserved deprecated schema"));
                            params.put(in + "/" + n, param);
                        }
                    }
                out.put("parameters", params);
                var pathVariables = Pattern.compile("\\{([^{}]+)}").matcher(template);
                var pathNames = new HashSet<String>();
                while (pathVariables.find()) {
                    pathNames.add("path/" + pathVariables.group(1));
                    if (!params.containsKey("path/" + pathVariables.group(1)))
                        warn("MISSING_PATH_PARAMETER");
                }
                String literalPath = pathVariables.replaceAll("");
                if (literalPath.contains("{") || literalPath.contains("}"))
                    warn("INVALID_PATH_TEMPLATE");
                if (params.keySet().stream()
                        .anyMatch(k -> k.startsWith("path/") && !pathNames.contains(k)))
                    warn("EXTRANEOUS_PATH_PARAMETER");
                section = "requestBody";
                if (op.containsKey("requestBody"))
                    out.put("requestBody", message(op.get("requestBody"), doc, true));
                section = "responses";
                var responses = new TreeMap<String, Object>();
                object(op.get("responses"))
                        .forEach(
                                (code, response) -> {
                                    if (!code.matches("default|[1-5]([0-9]{2}|XX)"))
                                        throw new IllegalArgumentException();
                                    responses.put(code, message(response, doc, false));
                                });
                if (responses.isEmpty()) warn("MISSING_RESPONSES");
                out.put("responses", responses);
                Object servers =
                        op.getOrDefault(
                                "servers", path.getOrDefault("servers", api.get("servers")));
                if (servers != null) {
                    var declarations = new ArrayList<>();
                    for (Object server : (List<?>) servers) {
                        var declaration = fields(server, "url description", doc);
                        reportExtra(object(server), words("url description variables"));
                        if (!declaration.containsKey("url")) warn("INCOMPLETE_SERVER");
                        if (object(server).containsKey("variables")) {
                            var variables = new TreeMap<String, Object>();
                            object(object(server).get("variables"))
                                    .forEach(
                                            (key, v) -> {
                                                if (!name(key) || sensitive(key))
                                                    throw new IllegalArgumentException();
                                                var details = fields(v, "description", doc);
                                                if (object(v).containsKey("enum"))
                                                    details.put(
                                                            "enum",
                                                            literals(object(v).get("enum")));
                                                reportExtra(
                                                        object(v),
                                                        words("description enum default"));
                                                warn(
                                                        object(v).containsKey("default")
                                                                ? "SERVER_DEFAULT_OMITTED"
                                                                : "MISSING_SERVER_DEFAULT");
                                                variables.put(key, details);
                                            });
                            declaration.put("variables", variables);
                        }
                        declarations.add(declaration);
                    }
                    out.put("servers", declarations);
                }
                Object security = op.getOrDefault("security", api.get("security"));
                if (security != null) {
                    var requirements = new ArrayList<>();
                    for (Object alternative : (List<?>) security) {
                        var names = new TreeMap<String, Object>();
                        object(alternative)
                                .forEach(
                                        (key, scopes) -> {
                                            if (!name(key)
                                                    || sensitive(key)
                                                    || !(scopes instanceof List<?> list)
                                                    || !list.stream()
                                                            .allMatch(String.class::isInstance))
                                                throw new IllegalArgumentException();
                                            var components =
                                                    object(
                                                            api.getOrDefault(
                                                                    "components", Map.of()));
                                            if (!object(
                                                            components.getOrDefault(
                                                                    "securitySchemes", Map.of()))
                                                    .containsKey(key))
                                                warn("UNKNOWN_SECURITY_SCHEME");
                                            names.put(key, literals(scopes));
                                        });
                        requirements.add(names);
                    }
                    out.put("security", requirements);
                }
            } catch (OpenApiInput.Fault f) {
                if (f.getMessage().endsWith("LIMIT")
                        || f.getMessage().equals("PROCESSING_CANCELLED")) throw f;
                warn(f.getMessage());
            } catch (RuntimeException invalid) {
                warn("INCOMPLETE_OPERATION");
            }
            out.put(
                    "complete",
                    start == findings.size()
                            && findings.stream().noneMatch(d -> d.pointer().equals("source")));
            String description =
                    out.get("description") instanceof String text && text.length() <= 512
                            ? text
                            : "";
            var in = new ArrayList<TechnicalMetadata.Schema>();
            for (String field : List.of("parameters", "requestBody"))
                if (out.containsKey(field))
                    in.add(new TechnicalMetadata.Schema(format.version(), location + "/" + field));
            var outputs = new ArrayList<TechnicalMetadata.Schema>();
            if (out.containsKey("responses"))
                for (String status : object(out.get("responses")).keySet()) {
                    if (outputs.size() == 32) throw OpenApiInput.failure("RESPONSE_LIMIT");
                    outputs.add(
                            new TechnicalMetadata.Schema(
                                    format.version(), location + "/responses/" + status));
                }
            var schemeNames = new TreeSet<String>();
            if (out.get("security") instanceof List<?> requirements)
                for (Object requirement : requirements)
                    schemeNames.addAll(object(requirement).keySet());
            if (schemeNames.size() > 32) throw OpenApiInput.failure("SCHEME_LIMIT");
            operations.add(
                    new TechnicalMetadata.Operation(
                            location,
                            description.replaceAll("[\\p{Cntrl}]", " "),
                            in,
                            outputs,
                            List.of(method),
                            List.copyOf(schemeNames),
                            out.containsKey("x-semantic-ref")
                                    ? List.of("x-semantic-ref")
                                    : List.of()));
            contracts.put(location, out);
            location = "source";
            section = "document";
        }

        Object message(Object raw, String doc, boolean request) {
            var resolved = follow(doc, raw);
            String member = resolved.document();
            var obj = object(resolved.value());
            var out = fields(obj, request ? "required description" : "description", member);
            annotation(obj, out);
            if (resolved.selector() != null) out.put("sourceRef", resolved.selector());
            reportExtra(
                    obj,
                    words(
                            request
                                    ? "required description content" + (annotations ? " x-karabakom" : "")
                                    : "description content headers" + (annotations ? " x-karabakom" : "")));
            if (!request && obj.containsKey("headers")) {
                var headers = new TreeMap<String, Object>();
                object(obj.get("headers"))
                        .forEach(
                                (name, header) -> {
                                    if (!name(name) || sensitive(name)) {
                                        warn("PRIVATE_HEADER_OMITTED");
                                        return;
                                    }
                                    String keys =
                                            "description required deprecated style explode schema";
                                    var resolvedHeader = follow(member, header);
                                    headers.put(
                                            name,
                                            fields(
                                                    resolvedHeader.value(),
                                                    keys,
                                                    resolvedHeader.document()));
                                    reportExtra(object(resolvedHeader.value()), words(keys));
                                });
                out.put("headers", headers);
            }
            if (!request && !obj.containsKey("description")) warn("MISSING_RESPONSE_DESCRIPTION");
            if (request && !obj.containsKey("content")) warn("MISSING_CONTENT");
            if (obj.containsKey("content")) {
                var media = new TreeMap<String, Object>();
                object(obj.get("content"))
                        .forEach(
                                (type, v) -> {
                                    if (!type.matches("[a-zA-Z0-9.+*-]+/[a-zA-Z0-9.+*-]+"))
                                        throw new IllegalArgumentException();
                                    media.put(type, fields(v, "schema", member));
                                    reportExtra(object(v), Set.of("schema"));
                                });
                out.put("content", media);
            }
            return out;
        }

        Map<String, Object> fields(Object raw, String keys, String doc) {
            var obj = object(raw);
            var out = new TreeMap<String, Object>();
            for (String key : keys.split(" "))
                if (obj.containsKey(key)) {
                    Object v = obj.get(key);
                    if (key.equals("schema")) out.put(key, schema(v, doc));
                    else if (v instanceof String s
                            && (sensitive(s)
                                    || key.equals("url") && (s.contains("?") || s.contains("@"))))
                        warn("PRIVATE_VALUE_OMITTED");
                    else if (Set.of("deprecated", "required", "explode", "allowReserved")
                                            .contains(key)
                                    && !(v instanceof Boolean)
                            || key.equals("tags")
                                    && (!(v instanceof List<?> tags)
                                            || !tags.stream().allMatch(String.class::isInstance))
                            || !Set.of(
                                                    "deprecated",
                                                    "required",
                                                    "explode",
                                                    "allowReserved",
                                                    "tags",
                                                    "schema")
                                            .contains(key)
                                    && !(v instanceof String)) warn("INVALID_FIELD_TYPE");
                    else out.put(key, literals(v));
                }
            return out;
        }

        List<Object> arrayFields(Object raw, String keys, String doc) {
            var out = new ArrayList<>();
            for (Object v : (List<?>) raw) {
                out.add(fields(v, keys, doc));
                reportExtra(object(v), words(keys));
            }
            return out;
        }

        Object literals(Object raw) {
            if (raw instanceof List<?> list) return list.stream().map(this::literals).toList();
            if (raw instanceof Map<?, ?> || raw instanceof String s && sensitive(s))
                throw OpenApiInput.failure("PRIVATE_OR_COMPLEX_VALUE");
            return raw;
        }

        Object schema(Object raw, String doc) {
            String previous = documentId;
            documentId = doc;
            try {
                return schemaObject(raw, doc);
            } finally {
                documentId = previous;
            }
        }

        boolean validKeyword(String k, Object v) {
            return switch (k) {
                case "required" ->
                        v instanceof List<?> list
                                && list.stream().allMatch(String.class::isInstance)
                                && list.stream().distinct().count() == list.size();
                case "enum" ->
                        v instanceof List<?> list
                                && !list.isEmpty()
                                && list.stream().distinct().count() == list.size();
                case "allOf", "anyOf", "oneOf" -> v instanceof List<?> list && !list.isEmpty();
                case "nullable", "readOnly", "writeOnly", "deprecated", "uniqueItems" ->
                        v instanceof Boolean;
                case "minimum", "maximum" -> v instanceof Number;
                case "exclusiveMinimum", "exclusiveMaximum" ->
                        format.version().equals("3.0.4")
                                ? v instanceof Boolean
                                : v instanceof Number;
                case "multipleOf" -> v instanceof java.math.BigDecimal n && n.signum() > 0;
                case "minLength",
                        "maxLength",
                        "minItems",
                        "maxItems",
                        "minProperties",
                        "maxProperties" ->
                        v instanceof java.math.BigDecimal n
                                && n.signum() >= 0
                                && n.stripTrailingZeros().scale() <= 0;
                case "description", "title", "format", "pattern" -> v instanceof String;
                default -> true;
            };
        }

        Object schemaObject(Object raw, String doc) {
            input.check();
            if (++schemas > 512) throw OpenApiInput.failure("SCHEMA_LIMIT");
            if (raw instanceof Boolean && !format.version().equals("3.0.4")) return raw;
            var obj = object(raw);
            if (format.version().equals("3.0.4") && obj.containsKey("$ref") && obj.size() > 1)
                warn("REFERENCE_SIBLINGS");
            var out = new TreeMap<String, Object>();
            for (var entry : obj.entrySet()) {
                String k = entry.getKey();
                Object v = entry.getValue();
                if (OMIT.contains(k)) continue;
                if (annotations && k.equals("x-karabakom")) {
                    annotation(obj, out);
                    continue;
                }
                if (k.equals("x-semantic-ref")) {
                    if (v instanceof String citation
                            && citation.matches("urn:[a-zA-Z0-9._:-]{1,112}")
                            && !sensitive(citation)) out.put(k, citation);
                    else warn("INVALID_CANDIDATE_ANNOTATION");
                    continue;
                }
                if (!SCHEMA.contains(k)) {
                    warn("UNREPRESENTED_SCHEMA_KEYWORD");
                    continue;
                }
                if (format.version().equals("3.0.4") && k.equals("const")
                        || !format.version().equals("3.0.4") && k.equals("nullable"))
                    warn("DIALECT_KEYWORD");
                if (!validKeyword(k, v)) {
                    warn("INVALID_SCHEMA_KEYWORD");
                    continue;
                }
                switch (k) {
                    case "type" -> {
                        var types =
                                Set.of(
                                        "object", "array", "number", "integer", "string", "boolean",
                                        "null");
                        if (v instanceof String type
                                        && types.contains(type)
                                        && !(format.version().equals("3.0.4")
                                                && type.equals("null"))
                                || !format.version().equals("3.0.4")
                                        && v instanceof List<?> list
                                        && !list.isEmpty()
                                        && list.stream()
                                                .allMatch(
                                                        t ->
                                                                t instanceof String
                                                                        && types.contains(t)))
                            out.put(k, v);
                        else warn("INVALID_SCHEMA_TYPE");
                    }
                    case "properties" -> {
                        var properties = new TreeMap<String, Object>();
                        object(v)
                                .forEach(
                                        (n, s) -> {
                                            if (!name(n) || sensitive(n))
                                                throw new IllegalArgumentException();
                                            properties.put(n, schema(s, doc));
                                        });
                        out.put(k, properties);
                    }
                    case "allOf", "anyOf", "oneOf" ->
                            out.put(k, ((List<?>) v).stream().map(s -> schema(s, doc)).toList());
                    case "items", "not" -> out.put(k, schema(v, doc));
                    case "additionalProperties" ->
                            out.put(k, v instanceof Boolean ? v : schema(v, doc));
                    case "$ref" -> {
                        String[] parts = reference(v);
                        String id = parts[0].isEmpty() ? doc : parts[0];
                        String pointer = parts.length == 2 ? parts[1] : "";
                        String selector = id + "#" + pointer;
                        Object target = target(id, pointer);
                        if (target == null) warn("UNRESOLVED_REFERENCE");
                        else if (!visiting.contains(selector)) {
                            if (visiting.size() >= 16)
                                throw OpenApiInput.failure("REFERENCE_DEPTH_LIMIT");
                            visiting.add(selector);
                            try {
                                definitions.put(selector, schema(target, id));
                            } finally {
                                visiting.remove(selector);
                            }
                        }
                        if (sensitive(selector))
                            throw OpenApiInput.failure("PRIVATE_OR_COMPLEX_VALUE");
                        out.put(k, selector);
                    }
                    case "discriminator" -> {
                        var discriminator = fields(v, "propertyName", doc);
                        if (!discriminator.containsKey("propertyName"))
                            warn("MISSING_DISCRIMINATOR_PROPERTY");
                        out.put(k, discriminator);
                        reportExtra(object(v), Set.of("propertyName"));
                    }
                    default -> out.put(k, literals(v));
                }
            }
            return out;
        }

        void annotation(Map<String, Object> source, Map<String, Object> out) {
            if (!annotations || !source.containsKey("x-karabakom")) return;
            if (!(source.get("x-karabakom") instanceof List<?> values) || values.isEmpty() || values.size() > 8) {
                warn("INVALID_CANDIDATE_ANNOTATION");
                return;
            }
            var digests = new ArrayList<String>();
            for (Object value : values) {
                if (!(value instanceof String iri) || iri.length() > 512 || !iri.matches("(https?://|urn:)[^\\s]+")) {
                    warn("INVALID_CANDIDATE_ANNOTATION");
                    return;
                }
                digests.add(SemanticMappingManifest.digest(iri));
            }
            out.put("annotationDigests", digests);
        }

        void reportExtra(Map<String, Object> obj, Set<String> allowed) {
            for (String k : obj.keySet())
                if (!allowed.contains(k) && !OMIT.contains(k)) warn("UNSUPPORTED_MEMBER");
        }

        void warn(String code) {
            if (findings.size() >= 128) throw OpenApiInput.failure("DIAGNOSTIC_LIMIT");
            findings.add(
                    new Diagnostic(
                            Severity.UNSUPPORTED,
                            code,
                            location,
                            false,
                            documentId,
                            section,
                            "REVIEW_SOURCE_CONTRACT"));
        }
    }
}
