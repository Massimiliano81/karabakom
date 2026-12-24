// SPDX-License-Identifier: Apache-2.0
package org.karabakom.registration;

import com.google.gson.*;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.nio.file.attribute.PosixFilePermission;
import java.util.*;
import org.karabakom.security.ResourceServer;
import org.karabakom.setup.AdminPolicy;
import org.karabakom.setup.IdentityProviderConfiguration;
import org.karabakom.setup.IdentityProviderConfiguration.Fields;

/** Narrow Local Administrator projection and validation of installation OIDC intent. */
final class IdentityProviderAdministration {
    private final Path directory, stagedKeys;
    private final IdentityProviderConfiguration configuration;
    private final AdminPolicy policy;
    private final Fields runtime;
    private final String runtimeRevision;

    IdentityProviderAdministration(Path directory, AdminPolicy policy) throws IOException {
        this.directory = directory.toAbsolutePath().normalize();
        this.configuration = new IdentityProviderConfiguration(this.directory);
        this.stagedKeys = this.directory.resolve("karabakom.pending-jwks.json");
        this.policy = policy;
        var initial = configuration.read();
        this.runtime = initial.active();
        this.runtimeRevision = initial.revision();
    }

    JsonObject inspect() throws IOException {
        IdentityProviderConfiguration.Snapshot state;
        try { state = configuration.read(); }
        catch (IOException | RuntimeException invalid) {
            JsonObject failure = new JsonObject();
            if (runtime != null) failure.add("runtime", json(runtime));
            failure.addProperty("status", "configurationInvalid");
            failure.addProperty("readOnly", true);
            failure.addProperty("pendingActivation", false);
            failure.addProperty("conflict", true);
            return failure;
        }
        JsonObject result = new JsonObject();
        result.addProperty("revision", state.revision());
        result.addProperty("bootstrap", state.bootstrap());
        if (state.bootstrap() && !state.conflict() && !state.cleanupRequired()) {
            var blockers = new com.google.gson.JsonArray();
            configuration.mcpBlockers(state.pending() != null).forEach(blockers::add);
            result.add("mcpBlockers",blockers);
        }
        result.addProperty("readOnly", state.readOnly());
        result.addProperty("pendingActivation", state.pending() != null);
        result.addProperty("conflict", state.conflict());
        result.addProperty("cleanupRequired", state.cleanupRequired());
        if (runtime != null) result.add("runtime", json(runtime));
        if (state.active() != null) result.add("persisted", json(state.active()));
        if (state.pending() != null) result.add("pending", json(state.pending()));
        boolean invalidKeys = false;
        Fields displayed = state.pending() != null ? state.pending() : state.active();
        if (displayed != null) {
            try {
                var ids = ResourceServer.inspectVerificationKeys(keyPath(displayed));
                JsonObject keyStatus = check("passed", "Trusted local public RS256 keys are valid");
                JsonArray keys = new JsonArray();
                ids.stream().sorted().forEach(keys::add);
                keyStatus.add("keyIds", keys);
                result.add("verificationKeys", keyStatus);
            } catch (Exception invalid) {
                invalidKeys = true;
                result.add("verificationKeys", check("failed", "Trusted local public verification keys are missing or invalid"));
            }
        }
        result.addProperty("status", state.conflict() || invalidKeys ? "configurationInvalid"
                : state.readOnly() ? "readOnly"
                : state.pending() != null ? "restartRequired"
                : !state.revision().equals(runtimeRevision) ? "restartRequired"
                : runtime == null ? "notConfigured" : "configured");
        return result;
    }

    JsonObject test(JsonObject input) throws IOException {
        Fields fields = fields(candidate(input));
        JsonObject result = new JsonObject();
        boolean local = false;
        try {
            configuration.validate(fields);
            result.add("configuration", check("passed", "Existing installation schema accepted"));
            local = true;
        } catch (Exception rejected) {
            result.add("configuration", check("failed", "Candidate configuration is invalid"));
        }
        try {
            Path keys = keyPath(fields);
            var ids = ResourceServer.inspectVerificationKeys(keys);
            JsonObject status = check("passed", "Trusted local public RS256 keys are valid");
            JsonArray kids = new JsonArray();
            ids.stream().sorted().forEach(kids::add);
            status.add("keyIds", kids);
            result.add("verificationKeys", status);
        } catch (Exception rejected) {
            result.add("verificationKeys", check("failed", "Trusted local public verification keys are missing or invalid"));
            local = false;
        }
        if (local) {
            try {
                SafeOidcDiscovery.check(fields.issuer(), policy.oidcTestHosts());
                result.add("discovery", check("passed", "TLS, exact issuer and required endpoint metadata verified"));
            } catch (IOException rejected) {
                String reason = rejected.getMessage();
                if (reason == null || !Set.of("Issuer host is not allowed for discovery testing", "Unsafe issuer address",
                        "Discovery issuer does not match configured issuer", "Invalid OIDC endpoint metadata",
                        "Invalid OIDC discovery metadata", "Discovery metadata nesting limit",
                        "Oversized discovery metadata", "Discovery timeout").contains(reason))
                    reason = "OIDC metadata could not be verified over trusted TLS";
                result.add("discovery", check("failed", reason));
            }
        } else result.add("discovery", check("notVerified", "Local candidate validation must pass first"));
        result.add("tokenProfile", check("notVerified", "No access token was issued or accepted by this test"));
        result.add("clientRegistration", check("notVerified", "Public client registration and PKCE were not exercised"));
        result.addProperty("disposition", result.getAsJsonObject("configuration").get("status").getAsString().equals("passed")
                && result.getAsJsonObject("verificationKeys").get("status").getAsString().equals("passed")
                && result.getAsJsonObject("discovery").get("status").getAsString().equals("passed") ? "passed" : "failed");
        return result;
    }

    synchronized JsonObject save(JsonObject input) throws IOException {
        Fields fields = fields(candidate(input));
        String revision = string(input, "revision");
        if (!revision.matches("[0-9a-f]{64}(\\.[0-9a-f]{64}){0,2}")) throw new IllegalArgumentException("Invalid revision");
        try { ResourceServer.inspectVerificationKeys(keyPath(fields)); }
        catch (IOException rejected) { throw new IllegalArgumentException("Invalid trusted public keys"); }
        configuration.save(revision, fields);
        return inspect();
    }

    synchronized JsonObject importKeys(JsonObject input) throws IOException {
        var state = configuration.read();
        if (!state.bootstrap() || state.readOnly())
            throw new AccessDeniedException("Key import is available only during writable bootstrap");
        if (!state.revision().equals(string(input, "revision")) || state.pending() != null || state.conflict()
                || Files.exists(stagedKeys, LinkOption.NOFOLLOW_LINKS))
            throw new ConcurrentModificationException("Refresh before staging public keys");
        String jwks = string(input, "publicJwks");
        byte[] bytes = jwks.getBytes(StandardCharsets.UTF_8);
        if (bytes.length > 65536) throw new IllegalArgumentException("Oversized public JWKS");
        Path temp = Files.createTempFile(directory, "karabakom-key-check-", ".tmp");
        try {
            protect(temp);
            Files.write(temp, bytes);
            Set<String> ids;
            try { ids = ResourceServer.inspectVerificationKeys(temp); }
            catch (IOException rejected) { throw new IllegalArgumentException("Invalid public JWKS"); }
            if (!configuration.read().revision().equals(state.revision()))
                throw new ConcurrentModificationException("Configuration changed");
            Files.move(temp, stagedKeys, StandardCopyOption.ATOMIC_MOVE);
            JsonObject response = check("passed", "Public verification keys staged for offline activation");
            JsonArray array = new JsonArray();
            ids.stream().sorted().forEach(array::add);
            response.add("keyIds", array);
            return response;
        } finally { Files.deleteIfExists(temp); }
    }

    private Path keyPath(Fields fields) {
        if (fields.jwksFile() == null || !fields.jwksFile().matches("[A-Za-z0-9_-]+[.]json"))
            throw new IllegalArgumentException("Invalid JWKS filename");
        var state = configurationSnapshot();
        if (state.bootstrap() && Files.isRegularFile(stagedKeys, LinkOption.NOFOLLOW_LINKS)) return stagedKeys;
        return directory.resolve(fields.jwksFile());
    }

    private IdentityProviderConfiguration.Snapshot configurationSnapshot() {
        try { return configuration.read(); }
        catch (IOException failure) { throw new IllegalStateException(failure); }
    }

    private static Fields fields(JsonObject input) {
        if (input == null || input.size() != 7) throw new IllegalArgumentException("Invalid candidate fields");
        if (!input.has("requiredScopes") || !input.get("requiredScopes").isJsonArray())
            throw new IllegalArgumentException("Invalid scopes");
        var scopes = input.getAsJsonArray("requiredScopes");
        if (scopes == null || scopes.size() > 32) throw new IllegalArgumentException("Invalid scopes");
        List<String> values = new ArrayList<>();
        for (var scope : scopes) {
            if (!scope.isJsonPrimitive() || !scope.getAsJsonPrimitive().isString())
                throw new IllegalArgumentException("Invalid scopes");
            values.add(scope.getAsString());
        }
        return new Fields(string(input, "providerName"), string(input, "issuer"), string(input, "audience"),
                string(input, "webClient"), string(input, "desktopClient"), values, string(input, "jwksFile"));
    }

    private static JsonObject candidate(JsonObject input) {
        if (input == null || !input.has("candidate") || !input.get("candidate").isJsonObject())
            throw new IllegalArgumentException("Invalid candidate");
        return input.getAsJsonObject("candidate");
    }

    private static String string(JsonObject input, String key) {
        if (input == null || !input.has(key) || !input.get(key).isJsonPrimitive()
                || !input.get(key).getAsJsonPrimitive().isString())
            throw new IllegalArgumentException("Invalid " + key);
        return input.get(key).getAsString();
    }

    private static JsonObject json(Fields value) {
        JsonObject object = new JsonObject();
        object.addProperty("providerName", value.providerName());
        object.addProperty("issuer", value.issuer());
        object.addProperty("audience", value.audience());
        object.addProperty("webClient", value.webClient());
        object.addProperty("desktopClient", value.desktopClient());
        object.addProperty("jwksFile", value.jwksFile());
        JsonArray scopes = new JsonArray();
        value.requiredScopes().forEach(scopes::add);
        object.add("requiredScopes", scopes);
        return object;
    }

    private static JsonObject check(String status, String message) {
        JsonObject result = new JsonObject();
        result.addProperty("status", status);
        result.addProperty("message", message);
        return result;
    }

    private static void protect(Path path) throws IOException {
        try { Files.setPosixFilePermissions(path, Set.of(PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE)); }
        catch (UnsupportedOperationException ignored) { /* Protected parent ACL applies on Windows. */ }
    }
}
