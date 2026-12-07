// SPDX-License-Identifier: Apache-2.0
package org.karabakom.integration;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonArray;
import java.net.URI;
import java.util.*;

/** Version-one private annotation document. Ordered selector segments address exact keys in the
 * normalized inventory. Canonical bytes exclude actor and transport. */
public record SemanticMappingManifest(String version, UUID id, int revision, UUID source, String artifact,
        String content, String composition, List<Entry> entries) {
    private static final Gson JSON = new Gson();
    public SemanticMappingManifest {
        if (!"1".equals(version)) throw invalid("UNSUPPORTED_VERSION");
        Objects.requireNonNull(id);
        Objects.requireNonNull(source);
        if (revision < 1 || entries.isEmpty() || entries.size() > 32) throw invalid("MANIFEST_LIMIT");
        for (String digest : List.of(artifact, content, composition))
            if (!digest.matches("[0-9a-f]{64}")) throw invalid("INVALID_FINGERPRINT");
        entries = entries.stream().sorted(Comparator.comparing(Entry::id)).toList();
        if (entries.stream().map(Entry::id).distinct().count() != entries.size()) throw invalid("DUPLICATE_ID");
    }

    /** TOPIC is additive. DENOTES proposes a primary meaning. */
    public enum Meaning { TOPIC, DENOTES }

    /** Technical target verified against the selector grammar. */
    public enum Target { CAPABILITY, PARAMETER, INPUT, OUTPUT, SCHEMA, PROPERTY }

    /** Property names and media types occupy individual exact structural segments. */
    public record Selector(Target target, List<String> path) {
        public Selector {
            Objects.requireNonNull(target);
            path = List.copyOf(path);
            if (path.size() < 2 || path.size() > 24 || path.stream().anyMatch(
                    s -> s.isEmpty() || s.length() > 256 || s.chars().anyMatch(Character::isISOControl)))
                throw invalid("INVALID_SELECTOR");
        }
    }

    /** Edition identifies the exact installed graph or enterprise packet. Enterprise entries also
     * pin the snapshot that admitted that packet. */
    public record Entry(UUID id, Selector selector, Meaning meaning, String concept, String edition,
            UUID vocabularySnapshot) {
        public Entry(UUID id, Selector selector, Meaning meaning, String concept, String edition) {
            this(id,selector,meaning,concept,edition,null);
        }
        public Entry {
            Objects.requireNonNull(id);
            Objects.requireNonNull(selector);
            Objects.requireNonNull(meaning);
            for (String iri : List.of(concept, edition))
                if (iri.length() > 512 || !absolute(iri)) throw invalid("INVALID_IRI");
            if (edition.startsWith("urn:karabakom:enterprise:vocabulary:v-") != (vocabularySnapshot != null))
                throw invalid("INVALID_VOCABULARY_SNAPSHOT");
        }
        private static boolean absolute(String value) {
            try { return URI.create(value).isAbsolute(); }
            catch (IllegalArgumentException ex) { return false; }
        }
    }

    /** Parse one bounded JSON or YAML document. Reject extra members at every level. */
    public static SemanticMappingManifest parse(String media, String document) {
        if (!Set.of("application/json","application/yaml").contains(media)) throw invalid("UNSUPPORTED_MEDIA");
        try {
            var root = fields(new OpenApiInput().read(media, document),
                    "version id revision source artifact content composition entries");
            if (!"1".equals(root.get("version"))) throw invalid("UNSUPPORTED_VERSION");
            var list = (List<?>) root.get("entries");
            if (list.size() > 32) throw invalid("MANIFEST_LIMIT");
            List<Entry> entries = new ArrayList<>();
            for (Object value : list) {
                var raw = (Map<?,?>) value;
                var e = fields(value,raw.containsKey("vocabularySnapshot")
                        ? "id selector meaning concept edition vocabularySnapshot" : "id selector meaning concept edition");
                var s = fields(e.get("selector"),"target path");
                var selector = new Selector(Target.valueOf((String)s.get("target")),
                        ((List<?>)s.get("path")).stream().map(String.class::cast).toList());
                entries.add(new Entry(uuid(e.get("id")),selector,Meaning.valueOf((String)e.get("meaning")),
                        (String)e.get("concept"),(String)e.get("edition"),
                        e.containsKey("vocabularySnapshot") && e.get("vocabularySnapshot") != null
                                ? uuid(e.get("vocabularySnapshot")) : null));
            }
            return new SemanticMappingManifest("1",uuid(root.get("id")),
                    ((java.math.BigDecimal)root.get("revision")).intValueExact(),uuid(root.get("source")),
                    (String)root.get("artifact"),(String)root.get("content"),(String)root.get("composition"),entries);
        } catch (OpenApiInput.Fault ex) { throw ex; }
        catch (RuntimeException ex) { throw invalid("INVALID_MANIFEST"); }
    }

    private static UUID uuid(Object value) {
        UUID id = UUID.fromString((String)value);
        if (!id.toString().equals(value)) throw invalid("INVALID_UUID");
        return id;
    }

    private static Map<?,?> fields(Object value, String keys) {
        if (!(value instanceof Map<?,?> map) || !map.keySet().equals(Set.of(keys.split(" "))))
            throw invalid("INVALID_FIELDS");
        return map;
    }

    /** Compact JSON with lexicographically sorted object keys and entries sorted by Java UUID order. */
    public String canonical() { return JSON.toJson(ordered(JSON.toJsonTree(this))); }

    private static JsonElement ordered(JsonElement value) {
        if (value.isJsonObject()) {
            var object = new JsonObject();
            new TreeMap<>(value.getAsJsonObject().asMap()).forEach((key, member) -> object.add(key, ordered(member)));
            return object;
        }
        if (value.isJsonArray()) {
            var array = new JsonArray();
            value.getAsJsonArray().forEach(member -> array.add(ordered(member)));
            return array;
        }
        return value;
    }

    /** SHA-256 of UTF-8 canonical JSON, lower-case hexadecimal. */
    public String fingerprint() { return digest(canonical()); }

    static String digest(String value) {
        return OpenApiAdapter.fingerprint(value.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    static OpenApiInput.Fault invalid(String code) { return OpenApiInput.failure(code); }
}
