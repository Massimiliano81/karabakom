// SPDX-License-Identifier: Apache-2.0
package org.karabakom.mcp;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.ToNumberPolicy;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.reflect.TypeToken;
import java.io.IOException;
import java.util.Map;
import java.util.Objects;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;

/** Bundles schemas from versioned semantic contracts packaged in the jar.
 * The only permitted references address named components of this trusted resource.
 * Bundling preserves sibling keywords and introduces no runtime filesystem or network
 * resolution. A broken contract aborts catalog construction before Jetty accepts calls. */
final class SearchSchemas {
    private static final String PREFIX = "#/components/schemas/";
    private static final Gson JSON = new GsonBuilder().setObjectToNumberStrategy(ToNumberPolicy.LONG_OR_DOUBLE).create();
    private final JsonObject components;

    SearchSchemas() throws IOException {
        this("/discovery-v1.yaml");
    }

    SearchSchemas(String resource) throws IOException {
        try (var source = Objects.requireNonNull(getClass().getResourceAsStream(resource))) {
            var yaml = new Yaml(new SafeConstructor(new LoaderOptions()));
            Object document = yaml.load(source);
            components = JSON.toJsonTree(document).getAsJsonObject()
                    .getAsJsonObject("components").getAsJsonObject("schemas");
        }
    }

    Map<String,Object> bundle(String name) {
        var root = components.getAsJsonObject(name).deepCopy();
        var definitions = new JsonObject();
        rewrite(root, definitions);
        root.add("$defs", definitions);
        return JSON.fromJson(root, new TypeToken<Map<String,Object>>() {});
    }

    private void rewrite(JsonElement node, JsonObject definitions) {
        if (node.isJsonArray()) {
            node.getAsJsonArray().forEach(item -> rewrite(item, definitions));
        } else if (node.isJsonObject()) {
            var object = node.getAsJsonObject();
            if (object.has("$ref")) {
                String ref = object.get("$ref").getAsString();
                if (!ref.startsWith(PREFIX)) throw new IllegalStateException("Unsupported discovery schema reference");
                String name = ref.substring(PREFIX.length());
                object.addProperty("$ref", "#/$defs/" + name);
                if (!definitions.has(name)) {
                    var schema = components.getAsJsonObject(name).deepCopy();
                    definitions.add(name, schema);
                    rewrite(schema, definitions);
                }
            }
            object.entrySet().forEach(entry -> rewrite(entry.getValue(), definitions));
        }
    }
}
