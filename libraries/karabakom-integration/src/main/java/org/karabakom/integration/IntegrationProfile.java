// SPDX-License-Identifier: Apache-2.0
package org.karabakom.integration;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.net.InetAddress;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyStore;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.karabakom.setup.Installation;

/** Reads the administrator-owned, digest-pinned source profile at installation startup.
 * Remote destinations and credentials never enter a management request or response. */
public final class IntegrationProfile {
    private static final Gson JSON = new Gson();
    private final List<ImportWorkspace.Assignment> assignments;
    private final List<AcquisitionGrant> grants;
    private final List<IntegrationAdapter> adapters;

    private IntegrationProfile(List<ImportWorkspace.Assignment> assignments, List<AcquisitionGrant> grants,
            List<IntegrationAdapter> adapters) {
        this.assignments = List.copyOf(assignments);
        this.grants = List.copyOf(grants);
        this.adapters = List.copyOf(adapters);
    }

    /** Read a profile whose exact bytes are pinned in installation YAML. Missing pin disables integration routes. */
    public static IntegrationProfile load(Path directory) throws IOException {
        var config = new Installation(directory).integrationConfiguration();
        if (config.profileDigest().isEmpty()) return null;
        byte[] bytes = Files.readAllBytes(directory.resolve("integration-sources.json"));
        if (bytes.length > 65536 || !config.profileDigest().get().equals(sha256(bytes)))
            throw new IOException("Invalid integration profile digest");
        try {
            var root = JSON.toJsonTree(new OpenApiInput().read("application/json",
                    new String(bytes, java.nio.charset.StandardCharsets.UTF_8))).getAsJsonObject();
            fields(root, Set.of("version", "sources"));
            if (!"1".equals(string(root,"version")) || !root.get("sources").isJsonArray()
                    || root.getAsJsonArray("sources").size() > 64) throw new IllegalArgumentException();
            var assignments = new ArrayList<ImportWorkspace.Assignment>();
            var grants = new ArrayList<AcquisitionGrant>();
            var adapters = new ArrayList<IntegrationAdapter>();
            var seen = new HashSet<UUID>();
            for (var item : root.getAsJsonArray("sources")) {
                var row = item.getAsJsonObject();
                fields(row, Set.of("id","configuration","type","mediaType","formatVersion","destination",
                        "peers","credentialEnvironment","credentialMountRoot","credentialMountKey",
                        "trustStore","trustPasswordFile","requireVerifiedSignature"));
                UUID id = UUID.fromString(string(row,"id"));
                if (!seen.add(id)) throw new IllegalArgumentException();
                IntegrationAdapter adapter = switch (string(row,"type")) {
                    case "openapi" -> new OpenApiAdapter();
                    case "mcp" -> new McpCatalogAdapter();
                    case "a2a" -> new A2aCardAdapter();
                    default -> throw new IllegalArgumentException();
                };
                var format = new IntegrationAdapter.Format(string(row,"type"), string(row,"mediaType"),
                        string(row,"formatVersion"));
                if (!adapter.formats().contains(format)) throw new IllegalArgumentException();
                var source = new ImportWorkspace.Source(id,string(row,"configuration"),format,adapter.identity());
                if (!sha256(JSON.toJson(source).getBytes(java.nio.charset.StandardCharsets.UTF_8))
                        .equals(config.configurations().get(id))) throw new IllegalArgumentException();
                String provider = null;
                for (Map.Entry<String,UUID> entry : config.sources().entrySet()) if (id.equals(entry.getValue())) {
                    String owner = config.assignments().get(entry.getKey());
                    if (provider != null && !provider.equals(owner)) throw new IllegalArgumentException();
                    provider = owner;
                }
                if (provider == null) throw new IllegalArgumentException();
                var peers = new HashSet<InetAddress>();
                if (!row.get("peers").isJsonArray() || row.getAsJsonArray("peers").size() < 1
                        || row.getAsJsonArray("peers").size() > 16) throw new IllegalArgumentException();
                for (var peer : row.getAsJsonArray("peers")) peers.add(InetAddress.ofLiteral(peer.getAsString()));
                CredentialReference credential = null;
                if (row.has("credentialEnvironment"))
                    credential = new CredentialReference.Environment(string(row,"credentialEnvironment"));
                if (row.has("credentialMountRoot") || row.has("credentialMountKey")) {
                    if (credential != null) throw new IllegalArgumentException();
                    credential = new CredentialReference.Mounted(Path.of(string(row,"credentialMountRoot")),
                            string(row,"credentialMountKey"));
                }
                KeyStore anchors = null;
                if (row.has("trustStore") || row.has("trustPasswordFile")) {
                    char[] password = Files.readString(Path.of(string(row,"trustPasswordFile"))).trim().toCharArray();
                    try { anchors = KeyStore.getInstance(Path.of(string(row,"trustStore")).toFile(),password); }
                    finally { Arrays.fill(password,'\0'); }
                }
                boolean signed = row.has("requireVerifiedSignature") && row.get("requireVerifiedSignature").getAsBoolean();
                assignments.add(new ImportWorkspace.Assignment(provider,source));
                grants.add(new AcquisitionGrant(source,URI.create(string(row,"destination")),Set.copyOf(peers),
                        credential,anchors,signed));
                if (adapters.stream().noneMatch(a -> a.identity().equals(adapter.identity()))) adapters.add(adapter);
            }
            return new IntegrationProfile(assignments,grants,adapters);
        } catch (Exception invalid) {
            throw new IOException("Invalid integration source profile",invalid);
        }
    }

    /** Exact source assignments for the verified host. */
    public List<ImportWorkspace.Assignment> assignments() { return assignments; }
    /** Existing bounded acquisition grants, never serialized into HTTP responses. */
    public List<AcquisitionGrant> grants() { return grants; }
    /** Protocol adapters installed for these sources. */
    public List<IntegrationAdapter> adapters() { return adapters; }

    private static void fields(JsonObject object, Set<String> allowed) {
        if (!allowed.containsAll(object.keySet())) throw new IllegalArgumentException();
    }
    private static String string(JsonObject object, String field) {
        if (!object.has(field) || !object.get(field).isJsonPrimitive()
                || !object.getAsJsonPrimitive(field).isString()) throw new IllegalArgumentException();
        return object.get(field).getAsString();
    }
    private static String sha256(byte[] input) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(input)); }
        catch (java.security.NoSuchAlgorithmException impossible) { throw new AssertionError(impossible); }
    }
}
