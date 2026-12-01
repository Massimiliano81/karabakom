// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.graph;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import org.apache.jena.atlas.json.JSON;
import org.karabakom.engine.exception.OntologyClassificationException;
import org.karabakom.engine.ontology.LoadedOntology;

/**
 * Immutable declarative classifier using physical classpath and catalog provenance.
 * A rule matches a directory prefix (ending in slash) or an exact document path,
 * together with the exact declaring catalog. Importers and logical IRI prefixes
 * play no role. Exactly one rule must match: overlapping rules are not resolved
 * through accidental ordering or longest-prefix guesses.
 *
 * <p>Configuration may be supplied programmatically or read from the existing
 * sources.json schema with an added graphIri field. Parsing consumes a caller-owned
 * stream and performs no classpath or network access. Instances are thread safe.
 * Manifest checksums are recorded provenance, not hashes recomputed from parsed RDF.
 */
public final class OntologySourceClassifier {
    private final List<Rule> rules;
    private final List<GraphDescriptor> additionalGraphs;

    /** Combines selected source inventories while enforcing unique family and graph identities. */
    public static OntologySourceClassifier combine(List<OntologySourceClassifier> inventories) {
        return combine(inventories, List.of());
    }

    /** Adds explicitly selected supplementary resources under the same uniqueness
     * and graph-role constraints as source-manifest declarations. */
    public static OntologySourceClassifier combine(List<OntologySourceClassifier> inventories,
            List<GraphDescriptor> attachments) {
        var graphs = new ArrayList<GraphDescriptor>();
        inventories.forEach(i -> graphs.addAll(i.additionalGraphs));
        graphs.addAll(attachments);
        return new OntologySourceClassifier(inventories.stream().flatMap(i -> i.rules.stream()).toList(), graphs);
    }

    /** Returns immutable supplementary resource declarations in configuration order. */
    public List<GraphDescriptor> additionalGraphs() { return additionalGraphs; }

    /**
     * An immutable family matching rule and optional original-byte hash inventory.
     * Paths use the same classpath namespace as the resolver. A directory prefix
     * must end in slash; an exact path cannot match sibling documents.
     * @param graph family identity
     * @param resourcePath directory prefix or exact document path
     * @param catalogPath exact declaring catalog path
     * @param checksums original-byte SHA-256 values keyed by full classpath path
     */
    public record Rule(GraphDescriptor graph, String resourcePath, String catalogPath,
            Map<String, String> checksums) {
        /** Copies configuration and validates local paths and SHA-256 syntax. */
        public Rule {
            Objects.requireNonNull(graph);
            if (graph.role() != GraphRole.ONTOLOGY) { throw new IllegalArgumentException("Family rule requires ONTOLOGY role"); }
            validatePath(resourcePath, true);
            validatePath(catalogPath, false);
            checksums = Map.copyOf(checksums);
            checksums.forEach((path, hash) -> {
                validatePath(path, false);
                if (!hash.matches("[0-9a-f]{64}")) { throw new IllegalArgumentException("Invalid SHA-256 for " + path); }
                if (!(path.equals(resourcePath) || (resourcePath.endsWith("/") && path.startsWith(resourcePath)))) {
                    throw new IllegalArgumentException("Checksum lies outside source location: " + path);
                }
            });
        }
    }

    /**
     * Creates a classifier, rejecting duplicate family or graph identities.
     * @param rules immutable rule snapshots to use
     * @throws OntologyClassificationException if configured identities conflict
     */
    public OntologySourceClassifier(List<Rule> rules) {
        this(rules, List.of());
    }

    private OntologySourceClassifier(List<Rule> rules, List<GraphDescriptor> additionalGraphs) {
        this.additionalGraphs = List.copyOf(additionalGraphs);
        this.rules = List.copyOf(rules);
        var families = new HashSet<String>();
        var graphs = new HashSet<String>();
        for (var rule : rules) {
            if (!families.add(rule.graph().familyId()) || !graphs.add(rule.graph().graphIri())) {
                throw new OntologyClassificationException("Duplicate family or graph identity: " + rule.graph());
            }
        }
        for (var graph : additionalGraphs) {
            if (graph.resourcePath().isEmpty()) throw new OntologyClassificationException("Missing packaged graph path " + graph);
            if (!graphs.add(graph.graphIri())) {
                throw new OntologyClassificationException("Duplicate graph IRI: " + graph.graphIri());
            }
        }
    }

    /**
     * Reads enabled sources, retaining existing inventory fields and graphIri.
     * Each enabled entry must declare id, location, catalog and graphIri. catalogPath
     * may override location + catalog for sources whose catalog lives elsewhere.
     * @param input caller-owned UTF-8 JSON stream; never fetched remotely
     * @return immutable classifier
     */
    public static OntologySourceClassifier fromSources(InputStream input) {
        var rules = new ArrayList<Rule>();
        var additions = new ArrayList<GraphDescriptor>();
        for (var value : JSON.parse(Objects.requireNonNull(input)).get("sources").getAsArray()) {
            var source = value.getAsObject();
            if (source.hasKey("enabled") && !source.getBoolean("enabled")) { continue; }
            String location = required(source, "location");
            String catalog = source.hasKey("catalogPath") ? required(source, "catalogPath")
                    : location + required(source, "catalog");
            var hashes = new LinkedHashMap<String, String>();
            if (source.hasKey("artifacts")) {
                for (var artifact : source.get("artifacts").getAsArray()) {
                    var entry = artifact.getAsObject();
                    if (entry.hasKey("sha256")) {
                        String previous = hashes.putIfAbsent(entry.getString("location"), entry.getString("sha256"));
                        if (previous != null) { throw new OntologyClassificationException("Duplicate artifact checksum entry"); }
                    }
                }
            }
            rules.add(new Rule(new GraphDescriptor(required(source, "id"), required(source, "graphIri"),
                    source.hasKey("version") ? Optional.of(required(source, "version")) : Optional.empty()),
                    location, catalog, hashes));
            if (source.hasKey("additionalGraphs")) {
                var family = rules.getLast().graph();
                if (!source.get("additionalGraphs").isArray()) {
                    throw new OntologyClassificationException("additionalGraphs must be an array for " + family.familyId());
                }
                for (var item : source.get("additionalGraphs").getAsArray()) {
                    var graph = item.getAsObject();
                    additions.add(new GraphDescriptor(family.familyId(), required(graph, "graphIri"), family.version(),
                            GraphRole.valueOf(required(graph, "role")), Optional.of(required(graph, "resourcePath"))));
                }
            }
        }
        return new OntologySourceClassifier(rules, additions);
    }

    /**
     * Finds the one family matching the document's physical provenance.
     * @param document successfully parsed document metadata
     * @return exact matching rule, including recorded hash metadata
     * @throws OntologyClassificationException if zero or multiple rules match
     */
    public Rule classify(LoadedOntology document) {
        var resource = document.resource();
        var matches = rules.stream().filter(rule -> rule.catalogPath().equals(resource.sourceCatalogPath()))
                .filter(rule -> resource.resourcePath().equals(rule.resourcePath())
                        || (rule.resourcePath().endsWith("/") && resource.resourcePath().startsWith(rule.resourcePath())))
                .toList();
        if (matches.size() != 1) {
            throw new OntologyClassificationException("Expected one source family, found " + matches.size()
                    + " for " + resource.resourcePath() + " via " + resource.sourceCatalogPath());
        }
        return matches.getFirst();
    }

    /** Gives missing configuration fields a classification-specific diagnostic. */
    private static String required(org.apache.jena.atlas.json.JsonObject object, String field) {
        if (!object.hasKey(field) || !object.get(field).isString() || object.getString(field).isBlank()) {
            throw new OntologyClassificationException("Missing or invalid source configuration field: " + field);
        }
        return object.getString(field);
    }

    /** Rejects URL-like or traversing configuration paths instead of silently normalizing them. */
    public static void validatePath(String path, boolean directoryAllowed) {
        if (path == null || path.isBlank() || !path.equals(path.strip()) || path.startsWith("/")
                || path.contains(":") || path.contains("\\") || path.contains("#") || path.contains("?")
                || path.chars().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException("Invalid classpath rule path: " + path);
        }
        String checked = directoryAllowed && path.endsWith("/") ? path.substring(0, path.length() - 1) : path;
        for (String segment : checked.split("/", -1)) {
            if (segment.isEmpty() || segment.equals(".") || segment.equals("..")) {
                throw new IllegalArgumentException("Invalid classpath rule path: " + path);
            }
        }
    }
}
