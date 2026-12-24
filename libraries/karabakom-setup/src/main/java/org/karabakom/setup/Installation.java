// SPDX-License-Identifier: Apache-2.0
package org.karabakom.setup;

import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.*;
import java.util.Map;
import org.karabakom.engine.validation.ValidationOptions;
import org.karabakom.engine.SemanticEngine;

/** File-based installation service. Each operation reads fresh intent from its
 * explicit directory. Apply publishes a fully validated candidate in one atomic
 * move. Startup owns an independent engine snapshot until the caller closes it.
 * The local classpath must remain stable during an operation. */
public final class Installation {
    private final Path yaml;
    private final Path lock;

    /** Binds this service to an existing administrator-owned directory. */
    public Installation(Path directory) {
        yaml = directory.resolve("karabakom.yaml");
        lock = directory.resolve("karabakom.lock.json");
    }

    /** Local configuration directory used for verified lifecycle rebuilds. */
    public Path directory() { return yaml.toAbsolutePath().getParent(); }

    /** Returns advertised local metadata without opening an ontology. */
    public String list() throws IOException {
        return Inventory.JSON.toJson(Inventory.advertised());
    }

    /** Resolves and validates the proposed composition without writing either file. */
    public String plan() throws IOException {
        try (var loaded = new Composition(Intent.read(yaml)).open()) { return loaded.lockJson(); }
    }

    /** Returns the accepted lock after checking its format. */
    public String show() throws IOException {
        if (!Files.exists(lock)) throw new IOException("Missing " + lock + ". Apply the setup configuration first.");
        String text = Files.readString(lock);
        var object = JsonParser.parseString(text).getAsJsonObject();
        if (!object.has("lockVersion") || !object.get("lockVersion").toString().equals("1"))
            throw new IOException("Unsupported lock format in " + lock);
        return text;
    }

    /** Replaces the lock only after a same-directory candidate round trip. */
    public String apply() throws IOException {
        String candidate = plan();
        Path temp = Files.createTempFile(lock.toAbsolutePath().getParent(), "karabakom-lock-", ".tmp");
        try {
            Files.writeString(temp, candidate);
            String read = Files.readString(temp);
            if (!candidate.equals(read) || !JsonParser.parseString(read).getAsJsonObject().has("compositionIdentity"))
                throw new IOException("Incomplete candidate lock");
            Files.move(temp, lock, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            return candidate;
        } finally { Files.deleteIfExists(temp); }
    }

    /** Verifies all pinned inputs and returns the verified composition identity. */
    public String verify() throws IOException {
        try (var result = startup()) { return result.identity(); }
    }

    /** Opens the accepted snapshot, failing closed on stale intent or resources. */
    public Loaded startup() throws IOException {
        String accepted = show();
        var intent = Intent.read(yaml);
        return startup(verifyIntent(intent, accepted), accepted);
    }

    /** Exact resource owners or prospective owners assigned by the local administrator.
     * Pending intake never modifies this startup policy. */
    public Map<String,String> registrationAssignments() throws IOException {
        return Intent.configuration(yaml).assignments();
    }

    /** Approved source ownership for technical registration intake. */
    public Map<java.util.UUID,String> technicalSourceOwners() throws IOException {
        var config = Intent.configuration(yaml);
        var owners = new java.util.HashMap<java.util.UUID,String>();
        config.importSources().forEach((resource, source) -> {
            String owner = config.assignments().get(resource);
            String previous = owners.putIfAbsent(source, owner);
            if (previous != null && !previous.equals(owner))
                throw new IllegalArgumentException("SOURCE_OWNER_CONFLICT");
        });
        return Map.copyOf(owners);
    }

    /** One stable assigned resource for each installed technical source. */
    public Map<java.util.UUID,String> technicalSourceResources() throws IOException {
        var resources = new java.util.TreeMap<java.util.UUID,String>();
        Intent.configuration(yaml).importSources().entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .forEach(entry -> resources.putIfAbsent(entry.getValue(), entry.getKey()));
        return Map.copyOf(resources);
    }

    /** Accepted exact configuration digests for technical sources. */
    public Map<java.util.UUID,String> technicalSourcePins() throws IOException {
        return Intent.configuration(yaml).importConfigurations();
    }

    /** Optional administrator-owned outbound acquisition grants, read at application startup. */
    public Path acquisitionSourcesFile() { return yaml.resolveSibling("acquisition-sources.json"); }

    /** Reads storage and ontology intent together, then verifies the accepted composition.
     * The caller owns the returned engine. This operation never touches the storage directory. */
    public ConfiguredStorage configuredStorage() throws IOException {
        var config = Intent.configuration(yaml);
        Path path = config.directory().orElseThrow(() -> new IOException("Missing persistence configuration in " + yaml));
        String accepted = show();
        var composition = verifyIntent(config.intent(), accepted);
        var loaded = startup(composition, accepted);
        try { return new ConfiguredStorage(path, loaded, composition.enterpriseShapes(), config.maxPending(), config.importSources(), config.importConfigurations()); }
        catch (IOException | RuntimeException | Error failure) { loaded.close(); throw failure; }
    }

    /** Runtime service policy, present only in explicitly configured installations. */
    public java.util.Optional<RuntimePolicy> runtimePolicy() throws IOException {
        return Intent.configuration(yaml).runtime();
    }

    /** Return the explicit discovery activation flag from installation intent. */
    public boolean discoveryEnabled() throws IOException { return discoveryPolicy().filter(DiscoveryPolicy::enabled).isPresent(); }

    /** Return the startup budgets for the optional consumer listener extension. */
    public java.util.Optional<DiscoveryPolicy> discoveryPolicy() throws IOException { return Intent.configuration(yaml).discovery(); }

    static final int DEFAULT_MAX_PENDING = 10_000;

    /** Filesystem location paired with the verified ontology handle for the same configuration read. */
    public record ConfiguredStorage(Path directory, Loaded ontology, org.karabakom.engine.validation.ShapeSet shapes, int maxPending,
            Map<String,java.util.UUID> importSources, Map<java.util.UUID,String> importConfigurations) {
        public ConfiguredStorage {
            importSources = Map.copyOf(importSources);
            importConfigurations = Map.copyOf(importConfigurations);
        }
        /** Construct an installation with native-only resource assignments. */
        public ConfiguredStorage(Path directory, Loaded ontology, org.karabakom.engine.validation.ShapeSet shapes, int maxPending) {
            this(directory, ontology, shapes, maxPending, Map.of(), Map.of());
        }
        /** Retains the default bounded inbox for callers constructing a storage configuration directly. */
        public ConfiguredStorage(Path directory, Loaded ontology, org.karabakom.engine.validation.ShapeSet shapes) {
            this(directory, ontology, shapes, DEFAULT_MAX_PENDING);
        }
    }

    /** Returns the validated outer listener settings, including defaults for earlier installations. */
    public McpPolicy mcpPolicy() throws IOException { return Intent.configuration(yaml).mcp(); }

    /** Optional local administration policy, validated with the authoritative YAML. */
    public java.util.Optional<AdminPolicy> administrationPolicy() throws IOException {
        return Intent.configuration(yaml).administration();
    }

    /** Whether a normal external resource-server policy is configured. */
    public boolean hasSecurityPolicy() throws IOException { return Intent.configuration(yaml).security().isPresent(); }

    /** Detects an existing persistent installation before admitting bootstrap. */
    public boolean hasPersistenceState() throws IOException {
        return Intent.configuration(yaml).directory().filter(Files::exists).isPresent();
    }

    private Composition verifyIntent(Intent intent, String accepted) throws IOException {
        var metadata = JsonParser.parseString(accepted).getAsJsonObject();
        if (!metadata.has("configurationDigest") || !metadata.get("configurationDigest").getAsString()
                .equals(Composition.identity(Inventory.JSON.toJsonTree(intent))))
            throw new IOException("YAML differs from accepted intent. Apply the desired configuration first.");
        return new Composition(intent);
    }

    private Loaded startup(Composition composition, String accepted) throws IOException {
        var loaded = composition.open();
        if (accepted.equals(loaded.lockJson())) return loaded;
        loaded.close();
        var pinned = JsonParser.parseString(accepted).getAsJsonObject().getAsJsonObject("resources");
        var current = JsonParser.parseString(loaded.lockJson()).getAsJsonObject().getAsJsonObject("resources");
        if (pinned != null) {
            for (var entry : pinned.entrySet())
                if (!entry.getValue().equals(current.get(entry.getKey())))
                    throw new IOException(entry.getKey() + " differs from accepted resource digest");
        }
        throw new IOException("Composition differs from accepted lock. Restore pinned resources or explicitly apply the desired configuration.");
    }

    /** Sectors with a supported verified installation recipe. Native is the common baseline. */
    public enum Sector { BANKING, INSURANCE, MANUFACTURING, RETAIL, ENERGY, IOT, SMART_BUILDINGS, HEALTHCARE }

    /** Owns the engine produced by verification and its deterministic composition
     * identity. Closing this handle releases the underlying Knowledge Graph. */
    public record Loaded(SemanticEngine engine, String identity, String lockJson,
                         ValidationOptions validationOptions) implements AutoCloseable {
        /** Retain the default validation limits for directly constructed snapshots. */
        public Loaded(SemanticEngine engine, String identity, String lockJson) {
            this(engine, identity, lockJson, ValidationOptions.defaults());
        }

        /** Report selected sector recipes using the verified lock. Installed context
         * alone conveys no sector association for any provider or published resource. */
        public java.util.List<Sector> installedSectors() {
            var lock = JsonParser.parseString(lockJson).getAsJsonObject();
            var sectors = new java.util.ArrayList<Sector>();
            boolean fibo = Composition.hasSelectedRoot(lock, "fibo", "default");
            if (fibo && Composition.hasSelectedRoot(lock, "bian", "default")
                    && lock.getAsJsonObject("alignmentEditions").has("banking")) sectors.add(Sector.BANKING);
            if (fibo && Composition.hasSelectedRoot(lock, "insurance", "iro-core")) sectors.add(Sector.INSURANCE);
            if (Composition.hasSelectedRoot(lock, "iof", "supplychain")
                    && Composition.hasSelectedRoot(lock, "saref", "saref4inma")
                    && Composition.hasSelectedRoot(lock, "ssn", "ssn")) sectors.add(Sector.MANUFACTURING);
            if (Composition.hasSelectedRoot(lock, "gs1", "default")
                    || Composition.hasSelectedRoot(lock, "goodrelations", "default")) sectors.add(Sector.RETAIL);
            if (Composition.hasSelectedRoot(lock, "saref4ener", "default")
                    || Composition.hasSelectedRoot(lock, "saref4grid", "default")) sectors.add(Sector.ENERGY);
            // Manufacturing already selects SSN as infrastructure. Preserve its existing attribution.
            if (!sectors.contains(Sector.MANUFACTURING) && (Composition.hasSelectedRoot(lock, "ssn", "ssn")
                    || Composition.hasSelectedRoot(lock, "ssn", "sosa"))) sectors.add(Sector.IOT);
            if (Composition.hasSelectedRoot(lock, "saref", "saref4bldg")) sectors.add(Sector.SMART_BUILDINGS);
            if (Composition.hasSelectedRoot(lock, "fhir", "default")) sectors.add(Sector.HEALTHCARE);
            return java.util.List.copyOf(sectors);
        }

        /** Selected sector roots and their exact loaded graph identities. Shared
         * dependencies such as FIBO contribute no witness by themselves. */
        public Map<Sector,Map<String,String>> sectorOntologyRoots() {
            var lock = JsonParser.parseString(lockJson).getAsJsonObject();
            var result = new java.util.EnumMap<Sector,Map<String,String>>(Sector.class);
            for (var sector : installedSectors()) {
                var roots = switch (sector) {
                    case BANKING -> Composition.sectorRoots(lock,Map.of("bian","default"));
                    case INSURANCE -> Composition.sectorRoots(lock,Map.of("insurance","iro-core"));
                    case RETAIL -> Composition.sectorRoots(lock,Map.of("gs1","default","goodrelations","default"));
                    case HEALTHCARE -> Composition.sectorRoots(lock,Map.of("fhir","default"));
                    case ENERGY -> Composition.sectorRoots(lock,Map.of("saref4ener","default","saref4grid","default"));
                    case IOT -> Composition.sectorRoots(lock,Map.of("ssn",
                            Composition.hasSelectedRoot(lock,"ssn","ssn") ? "ssn" : "sosa"));
                    case SMART_BUILDINGS -> Composition.selectedRoot(lock,"saref","saref4bldg");
                    case MANUFACTURING -> Composition.sectorRoots(lock,Map.of("iof","supplychain","saref","saref4inma"));
                };
                result.put(sector,roots);
            }
            return Map.copyOf(result);
        }

        /** Releases the engine snapshot. */
        @Override public void close() { engine.close(); }
    }
}
