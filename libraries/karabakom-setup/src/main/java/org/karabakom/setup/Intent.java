// SPDX-License-Identifier: Apache-2.0
package org.karabakom.setup;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import org.karabakom.engine.validation.ValidationOptions;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.nodes.*;

/** Reads the small versioned installation language directly from YAML nodes. Only
 * mappings and schema-appropriate scalars are accepted. No constructor is invoked
 * for a tag. Normalized selections retain the administrator's exact coordinate
 * constraints independently of which artifacts happen to be installed. */
record Intent(Map<String, Selection> ontologies, Map<String, Selection> alignments, List<String> profiles, String administrationState,
              Integer maxDataTriples) {
    // Omit the default from serialized intent to preserve existing lock digests.
    private static Integer dataLimit(Node node) {
        if (node == null) return null;
        var raw = scalar(node, Tag.INT, "setup.max-data-triples");
        if (!raw.matches("[1-9][0-9]{0,5}") || Integer.parseInt(raw) > 500_000)
            throw new IllegalArgumentException("setup.max-data-triples must be between 1 and 500000");
        int value = Integer.parseInt(raw);
        return value == ValidationOptions.defaults().maxDataTriples() ? null : value;
    }

    ValidationOptions validationOptions() {
        var defaults = ValidationOptions.defaults();
        return maxDataTriples == null ? defaults : new ValidationOptions(maxDataTriples,
                defaults.maxShapeTriples(), defaults.maxFindings(), defaults.preparationBudget(),
                defaults.validationBudget(), defaults.maxReportTriples());
    }

    Intent withOntologies(Map<String,Selection> choices) {
        return new Intent(choices, alignments, profiles, administrationState, maxDataTriples);
    }

    record Selection(boolean enabled, String entry, Map<String, String> pins) {}
    static final Selection DEFAULT = new Selection(true, "default", Map.of());

    record Configuration(Intent intent, Optional<Path> directory, Optional<ProviderPolicy> security, Map<String,String> assignments, Map<String,UUID> importSources, Map<UUID,String> importConfigurations, int maxPending, Optional<RuntimePolicy> runtime, Optional<DiscoveryPolicy> discovery, McpPolicy mcp, Optional<AdminPolicy> administration) {}

    static Intent read(Path path) throws IOException { return configuration(path).intent(); }

    static Configuration configuration(Path path) throws IOException {
        try (var reader = Files.newBufferedReader(path)) { return configuration(reader, path); }
    }

    static Configuration configurationText(String yaml, Path path) {
        return configuration(new java.io.StringReader(yaml), path);
    }

    private static Configuration configuration(java.io.Reader reader, Path path) {
        var options = new LoaderOptions();
        options.setCodePointLimit(65536);
        options.setMaxAliasesForCollections(0);
        options.setNestingDepthLimit(12);
            var root = mapping(new Yaml(options).compose(reader), "configuration", "karabakom");
            var product = mapping(root.get("karabakom"), "karabakom", "setup", "persistence", "security", "registration", "runtime", "discovery", "mcp", "administration");
            Optional<Path> directory = Optional.empty();
            if (product.containsKey("persistence")) {
                var storage = mapping(product.get("persistence"), "persistence", "version", "type", "directory");
                if (!scalar(storage.get("version"), Tag.INT, "persistence.version").equals("1"))
                    throw new IllegalArgumentException("Unsupported persistence.version");
                if (!scalar(storage.get("type"), Tag.STR, "persistence.type").equals("tdb2"))
                    throw new IllegalArgumentException("Unsupported persistence.type");
                directory = Optional.of(path.toAbsolutePath().resolveSibling(
                        scalar(storage.get("directory"), Tag.STR, "persistence.directory")).normalize());
            }
            var setup = mapping(product.get("setup"), "setup", "version", "ontologies", "alignments", "profiles", "resolution", "max-data-triples");
            if (!scalar(setup.get("version"), Tag.INT, "setup.version").equals("1"))
                throw new IllegalArgumentException("Unsupported setup.version");
            if (setup.containsKey("resolution")) {
                var policy = mapping(setup.get("resolution"), "resolution", "offline", "verify-integrity", "resolve-dependencies");
                policy.forEach((key, node) -> {
                    if (!bool(node, key)) throw new IllegalArgumentException(key + " must be true");
                });
            }
            var ontologies = selections(setup.get("ontologies"));
            ontologies.putIfAbsent("native", DEFAULT);
            if (!ontologies.get("native").enabled()) throw new IllegalArgumentException("Native composition is mandatory");
            var profiles = new TreeSet<String>();
            if (setup.containsKey("profiles")) {
                if (!(setup.get("profiles") instanceof SequenceNode list) || !Tag.SEQ.equals(list.getTag()))
                    throw new IllegalArgumentException("profiles must be a sequence");
                for (var item : list.getValue()) profiles.add(scalar(item, Tag.STR, "profile"));
            }
            int maxPending = Installation.DEFAULT_MAX_PENDING;
            var assignments = new TreeMap<String,String>();
            var importSources = new TreeMap<String,UUID>();
            var importConfigurations = new TreeMap<UUID,String>();
            if (product.containsKey("registration")) {
                var registration = mapping(product.get("registration"), "registration", "version", "assignments", "import-sources", "import-configurations", "max-pending");
                if (!"1".equals(scalar(registration.get("version"), Tag.INT, "registration.version")))
                    throw new IllegalArgumentException("Unsupported registration.version");
                if (registration.containsKey("max-pending")) {
                    maxPending = Integer.parseInt(scalar(registration.get("max-pending"), Tag.INT, "registration.max-pending"));
                    if (maxPending < 1 || maxPending > 1_000_000)
                        throw new IllegalArgumentException("Invalid registration.max-pending");
                }
                mapping(registration.get("assignments"), "assignments").forEach((iri, owner) -> {
                    String provider = scalar(owner, Tag.STR, "owner");
                    if (!iri.startsWith("urn:") || !provider.matches("[A-Za-z0-9_-]{1,128}"))
                        throw new IllegalArgumentException("Invalid registration assignment");
                    assignments.put(iri, provider);
                });
                if (registration.containsKey("import-sources"))
                    mapping(registration.get("import-sources"), "import-sources").forEach((iri, source) -> {
                        if (!assignments.containsKey(iri)) throw new IllegalArgumentException("Unassigned import identity");
                        importSources.put(iri, UUID.fromString(scalar(source, Tag.STR, "source")));
                    });
                if (registration.containsKey("import-configurations"))
                    mapping(registration.get("import-configurations"), "import-configurations").forEach((source, node) -> {
                        UUID id = UUID.fromString(source);
                        String digest = scalar(node, Tag.STR, "configuration digest");
                        if (!importSources.containsValue(id) || !digest.matches("[0-9a-f]{64}"))
                            throw new IllegalArgumentException("Invalid import configuration pin");
                        importConfigurations.put(id,digest);
                    });
            }
            var admin = Optional.ofNullable(product.get("administration")).map(AdminPolicy::parse);
            String adminState = admin.map(value -> value.bootstrap() + "|" + value.verifierFile() + "|" + value.webOrigin().orElse("")
                    + (value.oidcTestHosts().isEmpty() ? "" : "|" + new TreeSet<>(value.oidcTestHosts()))).orElse(null);
            return new Configuration(new Intent(ontologies, selections(setup.get("alignments")), List.copyOf(profiles),
                    adminState, dataLimit(setup.get("max-data-triples"))), directory,
                    Optional.ofNullable(product.get("security")).map(node -> ProviderPolicy.parse(node, path)), Map.copyOf(assignments), Map.copyOf(importSources), Map.copyOf(importConfigurations), maxPending,
                    Optional.ofNullable(product.get("runtime")).map(RuntimePolicy::parse), Optional.ofNullable(product.get("discovery")).map(DiscoveryPolicy::parse),
                    McpPolicy.parse(product.get("mcp")), admin);
    }

    private static TreeMap<String, Selection> selections(Node node) {
        var result = new TreeMap<String, Selection>();
        if (node == null) return result;
        mapping(node, "selections").forEach((id, fields) -> {
            var values = mapping(fields, id, "enabled", "entry", "release", "edition", "vocabulary-version", "artifact-version", "package-version", "version-iri");
            var enabled = values.remove("enabled");
            var entry = values.remove("entry");
            var pins = new TreeMap<String, String>();
            values.forEach((k, v) -> pins.put(k, scalar(v, Tag.STR, id + "." + k)));
            result.put(id, new Selection(enabled == null || bool(enabled, id), entry == null ? "default" : scalar(entry, Tag.STR, id), pins));
        });
        return result;
    }

    static boolean bool(Node node, String field) {
        return switch (scalar(node, Tag.BOOL, field)) {
            case "true" -> true;
            case "false" -> false;
            default -> throw new IllegalArgumentException(field + " requires true or false");
        };
    }

    static String scalar(Node node, Tag tag, String field) {
        if (node instanceof ScalarNode value && tag.equals(node.getTag()) && !value.getValue().isBlank())
            return value.getValue();
        throw new IllegalArgumentException("Missing or invalid " + field + " (expected " + tag.getValue() + ")");
    }

    static Map<String, Node> mapping(Node node, String field, String... allowed) {
        if (!(node instanceof MappingNode map) || !Tag.MAP.equals(node.getTag()))
            throw new IllegalArgumentException(field + " must be a mapping");
        var result = new TreeMap<String, Node>();
        for (var pair : map.getValue()) {
            String key = scalar(pair.getKeyNode(), Tag.STR, field);
            if (allowed.length > 0 && !List.of(allowed).contains(key))
                throw new IllegalArgumentException("Unknown field " + field + "." + key);
            if (result.put(key, pair.getValueNode()) != null)
                throw new IllegalArgumentException("Duplicate key " + field + "." + key);
        }
        return result;
    }
}
