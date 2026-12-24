// SPDX-License-Identifier: Apache-2.0
package org.karabakom.setup;

import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Path;
import java.util.*;

/** Administrator projection of local selectable roots and the verified running lock.
 * Classpath resources are immutable for the lifetime of the installation owner. */
public final class OntologyInventory {
    /** One selectable root. Loading a distribution as a dependency does not select every root. */
    public record Edition(String distribution, String entry, List<String> aliases, String name, String artifact, String version,
            String ontologyIri, String versionIri, Map<String,String> coordinates, String license,
            List<String> requires, List<String> prerequisites, boolean active, boolean protectedRoot,
            boolean loadedDocument) {}

    /** Exact isolated validation result. The preview does not apply the proposed composition. */
    public record Preview(String composition, String candidate, Edition edition, List<String> dependencies,
            int documents, String digest) {
        /** Recompute the review pin before accepting a persisted record. */
        public boolean matches(String inventory) {
            return digest.equals(pin(inventory,composition,candidate,edition,dependencies,documents));
        }
    }

    static String pin(String inventory,String current,String candidate,Edition edition,
                              List<String> dependencies,int documents) {
        return Composition.identity(Inventory.JSON.toJsonTree(
                List.of(inventory,current,candidate,edition,dependencies,documents)));
    }

    private final String lock;
    private final String composition;
    private final List<Edition> entries;
    private final String identity;

    /** Bind metadata to the loaded engine rather than the mutable on-disk configuration. */
    public OntologyInventory(Installation.Loaded loaded) throws IOException {
        lock = loaded.lockJson();
        composition = loaded.identity();
        var accepted = JsonParser.parseString(lock).getAsJsonObject();
        var local = Inventory.discover();
        var rows = new ArrayList<Edition>();
        for (var d : local.values()) {
            if (d.alignment() != null || d.entries() == null) continue;
            var emitted = new HashSet<Inventory.Entry>();
            for (var item : new TreeMap<>(d.entries()).entrySet()) {
                var root = item.getValue();
                if (!emitted.add(root)) continue;
                var aliases = d.entries().entrySet().stream().filter(e -> e.getValue().equals(root))
                        .map(Map.Entry::getKey).sorted().toList();
                var key = aliases.contains("default") ? "default" : item.getKey();
                rows.add(new Edition(d.id(),key,aliases,d.displayName(),d.artifact(),d.artifactVersion(),
                        root.ontologyIri(),root.versionIri(),d.coordinates()==null ? Map.of() : Map.copyOf(d.coordinates()),
                        d.license(),sorted(d.requires()),sorted(d.prerequisites()),
                        Composition.hasSelectedRoot(accepted,d.id(),key),d.id().equals("native"),
                        accepted.getAsJsonObject("documents").has(root.root())));
            }
        }
        rows.sort(Comparator.comparing(Edition::distribution).thenComparing(Edition::entry));
        entries = List.copyOf(rows);
        identity = Composition.identity(Inventory.JSON.toJsonTree(List.of(composition,local)));
    }

    private static List<String> sorted(Collection<String> ids) {
        return ids==null ? List.of() : ids.stream().sorted().toList();
    }

    /** Stable order by distribution and entry for revision-bound paging. */
    public List<Edition> entries() { return entries; }

    /** Identity includes local descriptors even for inactive sources. */
    public String identity() { return identity; }

    /** The effective composition pinned by the running store. */
    public String composition() { return composition; }

    /** Validate one additional root offline, preserving all existing selections and explicit pins. */
    public Preview preview(Path directory, String distribution, String entry) throws IOException {
        var edition = entries.stream().filter(e -> e.distribution().equals(distribution) && e.aliases().contains(entry))
                .findFirst().orElseThrow(NoSuchElementException::new);
        if (edition.protectedRoot() || edition.active()) throw new IllegalStateException("PROTECTED_OR_ACTIVE");
        var intent = verifiedIntent(directory);
        var choices = new TreeMap<>(intent.ontologies());
        if (choices.putIfAbsent(distribution,new Intent.Selection(true,edition.entry(),Map.of())) != null)
            throw new IllegalStateException("EXPLICIT_SELECTION");
        var proposed = new Intent(choices,intent.alignments(),intent.profiles(),intent.administrationState());
        try (var loaded = new Composition(proposed).open()) {
            var result = JsonParser.parseString(loaded.lockJson()).getAsJsonObject();
            if (!Composition.hasSelectedRoot(result,distribution,edition.entry()))
                throw new IllegalStateException("UNVERIFIED_ROOT");
            var dependencies = new TreeSet<String>();
            var pending = new ArrayDeque<String>();
            pending.add(distribution);
            while (!pending.isEmpty()) {
                var d = Inventory.JSON.fromJson(result.getAsJsonObject("distributions").get(pending.remove()),
                        Inventory.Distribution.class);
                for (var ids : List.of(sorted(d.requires()),sorted(d.prerequisites())))
                    for (String id : ids) if (dependencies.add(id)) pending.add(id);
            }
            if (dependencies.contains(distribution)) throw new IllegalStateException("DEPENDENCY_CYCLE");
            int documents = result.getAsJsonObject("documents").size();
            var required = List.copyOf(dependencies);
            return new Preview(composition,loaded.identity(),edition,required,documents,
                    pin(identity,composition,loaded.identity(),edition,required,documents));
        }
    }

    private Intent verifiedIntent(Path directory) throws IOException {
        var intent = Intent.read(directory.resolve("karabakom.yaml"));
        if (!new Installation(directory).show().equals(lock)
                || !Composition.identity(Inventory.JSON.toJsonTree(intent)).equals(
                JsonParser.parseString(lock).getAsJsonObject().get("configurationDigest").getAsString()))
            throw new ConcurrentModificationException();
        return intent;
    }

    Set<String> loadedIdentities(Path directory) throws IOException {
        verifiedIntent(directory);
        var ids = new HashSet<String>();
        var documents = JsonParser.parseString(lock).getAsJsonObject().getAsJsonObject("documents");
        for (var item : documents.entrySet()) {
            var document = item.getValue().getAsJsonObject();
            for (var key : List.of("ontologyIris","versionIris"))
                document.getAsJsonArray(key).forEach(id -> ids.add(id.getAsString()));
        }
        return ids;
    }
}
