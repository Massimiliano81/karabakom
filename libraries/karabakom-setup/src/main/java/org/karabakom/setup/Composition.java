// SPDX-License-Identifier: Apache-2.0
package org.karabakom.setup;

import com.google.gson.*;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.karabakom.engine.ontology.OntologyResolver;
import org.karabakom.engine.ontology.SemanticReferenceVerifier;
import org.karabakom.engine.*;
import org.karabakom.engine.catalog.OntologyCatalogLoader;
import org.karabakom.engine.graph.*;
import org.karabakom.engine.validation.*;
import org.karabakom.engine.query.QueryScope;
import static org.karabakom.setup.Inventory.*;

/** One isolated resolution attempt. Distribution dependencies supply catalogs,
 * while only explicit roots and their OWL imports contribute ontology documents.
 * Metadata and original bytes are checked against the engine's completed index
 * before the caller can publish a lock or use the engine. */
final class Composition {
    private final Intent intent;
    private final Map<String, Distribution> available;
    private final Map<String, Distribution> selected = new TreeMap<>();
    private final Set<String> explicit = new TreeSet<>(), roots = new TreeSet<>();
    private final Map<String, String> hashes = new TreeMap<>(), owners = new TreeMap<>();
    private final List<String> catalogs = new ArrayList<>(), sources = new ArrayList<>();
    private final List<GraphDescriptor> attachments = new ArrayList<>();
    private final Map<String, JsonObject> profiles = new TreeMap<>(), alignments = new TreeMap<>();
    private final Map<String, String> shapePins = new TreeMap<>();
    private final SemanticEngineConfiguration nativeConfig = SemanticEngineConfiguration.defaults();

    private final JsonObject recipes = new JsonObject();

    Composition(Intent intent) throws IOException {
        this.intent = intent;
        available = discover();
        intent.ontologies().forEach((id, s) -> select(id, s, false));
        intent.alignments().forEach((id, s) -> select(id, s, true));
        for (String id : explicit) require(id);
        for (var d : selected.values()) prepare(d, recipes);
        if (!roots.remove(nativeConfig.rootIri())) throw new IllegalArgumentException("Expected native entry point");
        for (String profile : intent.profiles()) {
            if (!recipes.has(profile)) throw new IllegalArgumentException("Unknown profile " + profile);
            includeProfile(profile, recipes, new HashSet<>());
        }
    }

    org.karabakom.engine.validation.ShapeSet enterpriseShapes() throws IOException {
        var paths = new TreeSet<String>();
        var recipesToApply = new ArrayList<>(profiles.values());
        recipesToApply.add(recipes.getAsJsonObject("complete-native"));
        for (var recipe : recipesToApply)
            recipe.getAsJsonArray("shapePaths").forEach(value -> paths.add(value.getAsString()));
        for (var edition : alignments.values())
            edition.getAsJsonArray("profiles").forEach(value -> paths.add(value.getAsString()));
        var array = new JsonArray();
        paths.forEach(array::add);
        return shapes(array);
    }

    private Distribution distribution(String id) {
        var d = available.get(id);
        if (d == null) throw new IllegalArgumentException("Missing local distribution " + id);
        return d;
    }

    static boolean hasSelectedRoot(JsonObject lock, String id, String entry) {
        var descriptor = lock.getAsJsonObject("distributions").getAsJsonObject(id);
        if (descriptor == null) return false;
        var distribution = JSON.fromJson(descriptor, Distribution.class);
        var root = distribution.entries().get(entry);
        if (root == null || !lock.getAsJsonArray("entryPoints").contains(new JsonPrimitive(root.root()))) return false;
        var document = lock.getAsJsonObject("documents").getAsJsonObject(root.root());
        return document != null && new JsonPrimitive(distribution.artifact()).equals(document.get("artifact"))
                && document.getAsJsonArray("ontologyIris").contains(new JsonPrimitive(root.ontologyIri()))
                && (root.versionIri() == null
                        || document.getAsJsonArray("versionIris").contains(new JsonPrimitive(root.versionIri())));
    }

    /** Limit a sector to its explicit root when the same artifact also owns shared imports. */
    static Map<String,String> selectedRoot(JsonObject lock, String id, String entry) {
        var roots = sectorRoots(lock,Map.of(id,entry));
        var selected = JSON.fromJson(lock.getAsJsonObject("distributions").get(id),Distribution.class);
        var iri = selected.entries().get(entry).ontologyIri();
        return roots.containsKey(iri) ? Map.of(iri,roots.get(iri)) : Map.of();
    }

    static Map<String,String> sectorRoots(JsonObject lock, Map<String,String> entries) {
        var result = new HashMap<String,String>();
        var documents = lock.getAsJsonObject("documents");
        entries.forEach((id,entry) -> {
            if (!hasSelectedRoot(lock,id,entry)) return;
            var descriptor = JSON.fromJson(lock.getAsJsonObject("distributions").get(id),Distribution.class);
            var root = descriptor.entries().get(entry);
            var pending = new ArrayDeque<String>();
            var visited = new HashSet<String>();
            pending.add(root.root());
            while (!pending.isEmpty()) {
                String iri = pending.removeFirst();
                if (!visited.add(iri)) continue;
                var document = documents.getAsJsonObject(iri);
                if (document == null) continue;
                for (var imported : document.getAsJsonArray("imports")) pending.add(imported.getAsString());
                if (!descriptor.artifact().equals(document.get("artifact").getAsString())) continue;
                var identities = document.getAsJsonArray("ontologyIris");
                if (identities.size() == 1)
                    result.put(identities.get(0).getAsString(),document.get("graph").getAsString());
            }
        });
        return Map.copyOf(result);
    }

    private void select(String id, Intent.Selection s, boolean alignment) {
        var d = distribution(id);
        if (alignment != (d.alignment() != null)) throw new IllegalArgumentException("Wrong selection section for " + id);
        var entry = d.entries().get(s.entry());
        s.pins().forEach((key, pin) -> {
            String actual = switch (key) {
                case "artifact-version" -> d.artifactVersion();
                case "version-iri" -> entry == null ? null : entry.versionIri();
                default -> d.coordinates().get(key);
            };
            if (!pin.equals(actual)) throw new IllegalArgumentException(id + "." + key + " requested " + pin + ", available " + actual);
        });
        if (entry == null && !(alignment && s.entry().equals("default")))
            throw new IllegalArgumentException("Unsupported entry " + id + "." + s.entry());
        if (s.enabled()) {
            explicit.add(id);
            if (entry != null) roots.add(entry.root());
        }
    }

    private void require(String id) {
        var d = distribution(id);
        if (selected.putIfAbsent(id, d) != null) return;
        if (d.prerequisites() != null && !explicit.containsAll(d.prerequisites()))
            throw new IllegalArgumentException(id + " requires explicit selections " + d.prerequisites());
        if (d.requires() != null) for (String required : d.requires()) {
            var choice = intent.ontologies().get(required);
            if (choice != null && !choice.enabled()) throw new IllegalArgumentException("Disabled dependency " + required);
            require(required);
        }
    }

    private String pin(String path) throws IOException {
        String hash = hashes.get(path);
        if (hash == null) {
            hash = digest(bytes(path));
            hashes.put(path, hash);
        }
        return hash;
    }

    private void check(String path, String expected) throws IOException {
        if (!pin(path).equals(expected)) throw new IOException("SHA-256 mismatch for " + path);
    }

    private JsonObject manifest(String path) throws IOException {
        byte[] data = bytes(path);
        hashes.put(path, digest(data));
        return JsonParser.parseString(new String(data, StandardCharsets.UTF_8)).getAsJsonObject();
    }

    private void prepare(Distribution d, JsonObject recipes) throws IOException {
        pin("META-INF/karabakom/" + d.id() + ".json");
        if (d.support() != null) for (String path : d.support()) pin(path);
        if (d.catalog() != null) {
            catalogs.add(d.catalog());
            sources.add(d.sources());
            for (var item : manifest(d.sources()).getAsJsonArray("sources"))
                owners.put(item.getAsJsonObject().get("id").getAsString(), d.artifact());
        }
        if (d.checksums() != null) {
            String prefix = d.checksums().substring(0, d.checksums().lastIndexOf('/') + 1);
            pin(d.checksums());
            for (String line : content(d.checksums()).lines().toList()) {
                var parts = line.split("  ", 2);
                if (parts.length != 2) throw new IOException("Malformed checksum index " + d.checksums());
                check(prefix + parts[1], parts[0]);
            }
        }
        if (d.profiles() != null) {
            var m = manifest(d.profiles());
            for (var entry : m.getAsJsonObject("shapeResources").entrySet()) {
                var hash = entry.getValue().getAsString();
                var previous = shapePins.putIfAbsent(entry.getKey(), hash);
                if (previous != null && !previous.equals(hash))
                    throw new IOException("Conflicting shape pin " + entry.getKey());
            }
            for (var entry : m.getAsJsonObject("compositions").entrySet()) {
                if (recipes.has(entry.getKey()) && !recipes.get(entry.getKey()).equals(entry.getValue()))
                    throw new IOException("Ambiguous profile " + entry.getKey());
                recipes.add(entry.getKey(), entry.getValue());
            }
        }
        if (d.alignment() != null) {
            var m = manifest(d.alignment());
            alignments.put(d.id(), m);
            if (!m.get("release").getAsString().equals(d.coordinates().get("edition")))
                throw new IOException("Alignment edition mismatch " + d.id());
            for (var resource : m.getAsJsonArray("resources")) {
                var file = resource.getAsJsonObject();
                String path = file.get("path").getAsString();
                check(path, file.get("sha256").getAsString());
                attachments.add(new GraphDescriptor("karabakom-native", m.get("releaseIdentity").getAsString(),
                        Optional.of(m.get("release").getAsString()), GraphRole.ASSERTIONS, Optional.of(path)));
            }
        }
    }

    private void includeProfile(String id, JsonObject recipes, Set<String> visiting) throws IOException {
        if (!visiting.add(id)) throw new IOException("Cyclic profile dependency " + id);
        var recipe = recipes.getAsJsonObject(id);
        if (recipe == null) throw new IOException("Missing profile prerequisite " + id);
        if (profiles.putIfAbsent(id, recipe) == null)
            for (var dependency : recipe.getAsJsonArray("prerequisites"))
                includeProfile(dependency.getAsString(), recipes, visiting);
        visiting.remove(id);
    }

    Installation.Loaded open() throws IOException {
        var catalog = new OntologyCatalogLoader().loadSelected(catalogs);
        for (String path : catalog.sourceCatalogs()) pin(path);
        var engine = SemanticEngine.openSelected(nativeConfig.rootIri(), List.copyOf(roots), catalog, sources, attachments);
        try {
            for (var selection : intent.ontologies().entrySet()) {
                if (!selection.getValue().enabled()) continue;
                var entry = selected.get(selection.getKey()).entries().get(selection.getValue().entry());
                var doc = engine.sparql().documents().find(entry.root()).orElseThrow().document();
                if (!doc.ontologyIris().contains(entry.ontologyIri())
                        || entry.versionIri() != null && !doc.versionIris().contains(entry.versionIri()))
                    throw new IOException("Wrong ontology identity for " + entry.root());
            }
            var documents = new TreeMap<String, Object>();
            var identities = new TreeSet<String>();
            var releases = new TreeMap<String, String>();
            for (var entry : engine.sparql().documents().entries().values()) {
                var doc = entry.document();
                var r = doc.resource();
                String path = r.resourcePath();
                var declared = new ArrayList<>(doc.ontologyIris());
                declared.addAll(doc.versionIris());
                if (!declared.contains(r.requestedIri())) throw new IOException("Wrong ontology identity for " + r.requestedIri() + " in " + path);
                identities.addAll(declared);
                if (entry.sha256().isPresent()) check(path, entry.sha256().get());
                pin(path);
                releases.put(path, entry.graph().version().orElse(""));
                documents.put(r.requestedIri(), Map.of("path", path, "catalog", r.sourceCatalogPath(), "ontologyIris", doc.ontologyIris(),
                    "versionIris", doc.versionIris(), "imports", doc.directImports(), "artifact", owners.get(entry.graph().familyId()),
                    "graph", entry.graph().graphIri()));
            }
            var graphs = new TreeMap<String, Object>();
            for (var g : engine.sparql().graphs()) {
                if (g.resourcePath().isPresent()) pin(g.resourcePath().get());
                graphs.put(g.graphIri(), Map.of("family", g.familyId(), "role", g.role(), "sourceVersion", g.version().orElse(""),
                        "resource", g.resourcePath().orElse("")));
            }
            validateProfiles(engine, identities);
            validateAlignments(engine, new OntologyResolver(catalog), releases, graphs.keySet());
            var required = new TreeSet<>(selected.keySet());
            required.removeAll(explicit);
            var body = new TreeMap<String, Object>();
            body.put("lockVersion", 1);
            body.put("configurationVersion", 1);
            body.put("distributions", selected);
            body.put("required", required);
            var entryPoints = new ArrayList<>(roots);
            entryPoints.addFirst(nativeConfig.rootIri());
            body.put("entryPoints", entryPoints);
            body.put("documents", documents);
            body.put("graphs", graphs);
            body.put("profiles", profiles);
            body.put("alignmentEditions", alignments);
            body.put("resources", hashes);
            String identity = identity(JSON.toJsonTree(body));
            body.put("intent", intent);
            body.put("configurationDigest", identity(JSON.toJsonTree(intent)));
            body.put("compositionIdentity", identity);
            return new Installation.Loaded(engine, identity, JSON.toJson(canonical(JSON.toJsonTree(body))) + "\n",
                    intent.validationOptions());
        } catch (IOException | RuntimeException | Error failure) {
            engine.close();
            throw failure;
        }
    }

    private void validateProfiles(SemanticEngine engine, Set<String> identities) throws IOException {
        for (var profile : profiles.values()) {
            for (var iri : profile.getAsJsonArray("ontologyClosure"))
                if (!identities.contains(iri.getAsString())) throw new IOException("Missing profile ontology " + iri);
            var shapes = shapes(profile.getAsJsonArray("shapePaths"));
            // Edition-specific shapes target assertions supplied by the selected edition.
            var scope = "edition-specific".equals(profile.get("scope").getAsString())
                    ? QueryScope.semanticUnion() : QueryScope.ontologyUnion();
            var result = engine.validate(scope, shapes, intent.validationOptions());
            conformant(result, profile.get("identity").getAsString());
        }
    }

    private void validateAlignments(SemanticEngine engine, OntologyResolver resolver, Map<String, String> releases,
            Set<String> graphIris) throws IOException {
        for (var m : alignments.values()) {
            if (!m.get("nativeVersion").getAsString().equals(selected.get("native").coordinates().get("vocabulary-version")))
                throw new IOException("Incompatible alignment native version");
            var shapes = shapes(m.getAsJsonArray("profiles"));
            String editionIri = m.get("releaseIdentity").getAsString();
            if (!graphIris.contains(editionIri)) throw new IOException("Missing alignment graph " + editionIri);
            for (var file : m.getAsJsonArray("resources")) {
                var edition = RESOURCES.load(file.getAsJsonObject().get("path").getAsString());
                try {
                    conformant(engine.validate(edition, shapes, intent.validationOptions()), m.get("releaseIdentity").getAsString());
                    var citations = edition.listSubjectsWithProperty(org.apache.jena.vocabulary.RDF.type,
                            edition.getResource("https://karabakom.org/karabakom/ontology/core/SemanticReference")).toSet();
                    for (var item : m.getAsJsonArray("sources")) {
                        var fields = new TreeMap<String, String>();
                        item.getAsJsonObject().entrySet().forEach(e -> fields.put(e.getKey(), e.getValue().getAsString()));
                        var ref = edition.getResource(fields.get("reference"));
                        if (!citations.remove(ref)) throw new IOException("Undeclared or repeated citation " + ref);
                        SemanticReferenceVerifier.verify(resolver, RESOURCES, ref, fields, releases.get(fields.get("path")));
                    }
                    if (!citations.isEmpty()) throw new IOException("Missing alignment citation pins " + citations);
                } finally { edition.close(); }
            }
        }
    }

    static String identity(JsonElement value) {
        return digest(JSON.toJson(canonical(value)).getBytes(StandardCharsets.UTF_8));
    }

    private ShapeSet shapes(JsonArray paths) throws IOException {
        var selectedPaths = new ArrayList<String>();
        for (var value : paths) {
            String path = value.getAsString();
            check(path, shapePins.get(path));
            selectedPaths.add(path);
        }
        return ShapeSet.load(3000, selectedPaths.toArray(String[]::new));
    }

    private static void conformant(ValidationResult result, String name) throws IOException {
        if (result.status() != ValidationResult.Status.COMPLETE || result.outcome() != ValidationResult.Outcome.CONFORMANT)
            throw new IOException("Validation failed for " + name + ": " + result.status() + "/" + result.outcome());
    }
}
