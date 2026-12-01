// SPDX-License-Identifier: Apache-2.0
package org.karabakom.setup;

import com.google.gson.*;
import java.io.IOException;
import java.net.JarURLConnection;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.*;
import org.karabakom.engine.ontology.OntologyResourceLoader;

/** Catalogs describe resolution aliases, while distribution descriptors advertise
 * supported choices. Each local index points to a uniquely named descriptor. Only
 * these small metadata resources are opened during discovery. RDF remains unloaded. */
final class Inventory {
    static final Gson JSON = new GsonBuilder().disableHtmlEscaping().setPrettyPrinting().create();
    static final OntologyResourceLoader RESOURCES = new OntologyResourceLoader();

    record Entry(String ontologyIri, String versionIri, boolean selectVersion) {
        String root() { return selectVersion ? versionIri : ontologyIri; }
    }

    record Distribution(int format, String id, String displayName, String artifact, String artifactVersion,
            Map<String, String> coordinates, Map<String, Entry> entries, String catalog, String sources,
            List<String> requires, List<String> prerequisites, String profiles, String alignment,
            List<String> support, String checksums, String license, String coordinateManifest) {}

    static Map<String, Distribution> discover() throws IOException {
        var found = new TreeMap<String, Distribution>();
        var indexes = Inventory.class.getClassLoader().getResources("META-INF/karabakom/distributions");
        while (indexes.hasMoreElements()) {
            var url = indexes.nextElement();
            var connection = url.openConnection();
            if (!(url.getProtocol().equals("file") || connection instanceof JarURLConnection jar
                    && jar.getJarFileURL().getProtocol().equals("file")))
                throw new IOException("Expected local distribution index");
            try (var stream = connection.getInputStream()) {
                for (String path : new String(stream.readAllBytes(), StandardCharsets.UTF_8).lines().toList()) {
                    var descriptor = JsonParser.parseString(content(path)).getAsJsonObject();
                    if (descriptor.has("coordinateManifest")) {
                        var metadata = JsonParser.parseString(content(descriptor.get("coordinateManifest").getAsString())).getAsJsonObject();
                        var coordinates = new JsonObject();
                        for (var field : descriptor.getAsJsonObject("coordinateFields").entrySet()) {
                            var value = metadata.get(field.getValue().getAsString());
                            if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString())
                                throw new IOException("Missing coordinate " + field.getKey() + " for " + path);
                            coordinates.add(field.getKey(), value);
                        }
                        descriptor.add("coordinates", coordinates);
                    }
                    Distribution d = JSON.fromJson(descriptor, Distribution.class);
                    if (d.format != 1 || !path.equals("META-INF/karabakom/" + d.id + ".json"))
                        throw new IOException("Invalid distribution descriptor " + path);
                    if (d.license == null || d.license.isBlank())
                        throw new IOException("Missing license metadata for " + d.id);
                    if (found.putIfAbsent(d.id, d) != null) throw new IOException("Duplicate distribution " + d.id);
                }
            }
        }
        return found;
    }

    static JsonElement advertised() throws IOException {
        var result = new JsonObject();
        for (var d : discover().values()) {
            var entry = JSON.toJsonTree(d).getAsJsonObject();
            if (d.sources != null)
                entry.add("sourceFamilies", JsonParser.parseString(content(d.sources)).getAsJsonObject().get("sources"));
            if (d.profiles != null)
                entry.add("validationProfiles", JsonParser.parseString(content(d.profiles)).getAsJsonObject().get("compositions"));
            if (d.alignment != null)
                entry.add("alignmentEdition", JsonParser.parseString(content(d.alignment)));
            result.add(d.id, entry);
        }
        return canonical(result);
    }

    static byte[] bytes(String path) throws IOException {
        try (var stream = RESOURCES.openLocalResource(path)) { return stream.readAllBytes(); }
    }

    static String content(String path) throws IOException { return new String(bytes(path), StandardCharsets.UTF_8); }

    static String digest(byte[] bytes) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)); }
        catch (NoSuchAlgorithmException impossible) { throw new AssertionError(impossible); }
    }

    /** Sorts object keys recursively. Callers supply sorted sequences for unordered sets. */
    static JsonElement canonical(JsonElement node) {
        if (node.isJsonObject()) {
            var object = new JsonObject();
            new TreeMap<>(node.getAsJsonObject().asMap()).forEach((key, value) -> object.add(key, canonical(value)));
            return object;
        }
        if (node.isJsonArray()) {
            var array = new JsonArray();
            node.getAsJsonArray().forEach(value -> array.add(canonical(value)));
            return array;
        }
        return node;
    }
}
