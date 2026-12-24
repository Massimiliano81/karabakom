// SPDX-License-Identifier: Apache-2.0
package org.karabakom.setup;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.nio.file.attribute.PosixFilePermission;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.nodes.*;

/** Edits only installation authentication intent and stages it for explicit offline activation.
 * The active YAML and composition lock are never changed by a running server. */
public final class IdentityProviderConfiguration {
    private static final String PENDING = "karabakom.pending.yaml";
    private final Path directory, yaml, pending;

    /** Bind to an existing installation directory. */
    public IdentityProviderConfiguration(Path directory) {
        this.directory = directory.toAbsolutePath().normalize();
        yaml = this.directory.resolve("karabakom.yaml");
        pending = this.directory.resolve(PENDING);
    }

    /** Values exposed to the Local Administrator; no grants or credential data. */
    public record Fields(String providerName, String issuer, String audience, String webClient,
            String desktopClient, List<String> requiredScopes, String jwksFile) {
        public Fields {
            requiredScopes = requiredScopes == null ? List.of() : List.copyOf(requiredScopes);
        }
    }

    /** Active file version and any separately staged candidate. */
    public record Snapshot(String revision, Fields active, Fields pending, boolean bootstrap,
            boolean readOnly, boolean conflict, boolean cleanupRequired) {}

    /** Read fresh authoritative and pending state. */
    public synchronized Snapshot read() throws IOException {
        byte[] source = readYaml(yaml);
        var config = Intent.configuration(yaml);
        Fields active = config.security().map(IdentityProviderConfiguration::fields).orElse(null);
        Fields staged = null;
        boolean conflict = false;
        boolean cleanupRequired = false;
        if (Files.exists(pending, LinkOption.NOFOLLOW_LINKS)) {
            try {
                String text = new String(readYaml(pending), StandardCharsets.UTF_8);
                var header = text.lines().findFirst().orElse("");
                if (!header.equals("# base-sha256: " + digest(source))) {
                    if (text.indexOf('\n') >= 0
                            && text.substring(text.indexOf('\n') + 1).equals(new String(source, StandardCharsets.UTF_8)))
                        cleanupRequired = true;
                    else conflict = true;
                }
                if (!cleanupRequired)
                    staged = Intent.configuration(pending).security().map(IdentityProviderConfiguration::fields).orElse(null);
            } catch (IOException | RuntimeException invalid) { conflict = true; }
        }
        return new Snapshot(revision(source), active, staged, config.administration().map(AdminPolicy::bootstrap).orElse(false),
                !Files.isWritable(yaml) || !Files.isWritable(directory), conflict, cleanupRequired);
    }

    /** Prerequisites for the packaged MCP server, without opening or creating a store. */
    public synchronized List<String> mcpBlockers(boolean staged) throws IOException {
        var config = Intent.configuration(staged ? pending : yaml);
        var blockers = new ArrayList<String>();
        if (config.runtime().filter(RuntimePolicy::enabled).isEmpty()) blockers.add("RUNTIME_DISABLED");
        if (config.discovery().filter(DiscoveryPolicy::enabled).isEmpty()) blockers.add("DISCOVERY_DISABLED");
        if (config.directory().isEmpty()) blockers.add("TDB2_NOT_CONFIGURED");
        return List.copyOf(blockers);
    }

    /** Validate a proposed edit against the same authoritative YAML parser without publishing it. */
    public synchronized Fields validate(Fields fields) throws IOException {
        return Intent.configurationText(render(readYaml(yaml), fields), yaml).security()
                .map(IdentityProviderConfiguration::fields)
                .orElseThrow(() -> new IllegalArgumentException("Missing security"));
    }

    /** Stage a version-bound candidate. A conflicting external edit is rejected. */
    public synchronized Snapshot save(String revision, Fields fields) throws IOException {
        if (read().conflict()) throw new ConcurrentModificationException("Pending configuration conflicts with authoritative YAML");
        byte[] source = readYaml(yaml);
        if (!revision(source).equals(revision)) throw new ConcurrentModificationException("Configuration changed");
        if (!Files.isWritable(yaml) || !Files.isWritable(directory))
            throw new AccessDeniedException("Installation configuration is read-only");
        var current = Intent.configuration(yaml).security();
        if (current.isPresent() && !current.get().issuer().equals(fields.issuer()))
            throw new IllegalArgumentException("Existing issuer replacement requires identity migration and governance requalification");
        // The preexisting audience also binds machine and retained authorization decisions.
        if (current.isPresent() && !current.get().audience().equals(fields.audience()))
            throw new IllegalArgumentException("Existing audience replacement requires governance requalification");
        validate(fields);
        String candidate = "# base-sha256: " + digest(source) + "\n" + render(source, fields);
        Path temp = Files.createTempFile(directory, "karabakom-idp-", ".tmp");
        try {
            protect(temp);
            Files.writeString(temp, candidate, StandardCharsets.UTF_8);
            Intent.configuration(temp);
            if (!revision(readYaml(yaml)).equals(revision))
                throw new ConcurrentModificationException("Configuration changed");
            Files.move(temp, pending, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally { Files.deleteIfExists(temp); }
        return read();
    }

    /** Activate only with the server stopped; roll back the YAML if setup apply fails. */
    public synchronized void activate() throws IOException {
        try (var guard = claimRuntime()) { activateWithLock(guard); }
    }

    /** Claim exclusive offline ownership before inspecting or moving activation material. */
    public LocalAdministrator.RuntimeGuard claimRuntime() throws IOException {
        var current = Intent.configuration(yaml);
        return new LocalAdministrator(directory, current.administration()
                .orElseThrow(() -> new IOException("Missing administration policy"))).claimRuntime();
    }

    /** Activate while the caller retains exclusive offline ownership. */
    public synchronized void activateWithLock(LocalAdministrator.RuntimeGuard guard) throws IOException {
        if (guard == null || !guard.lock().isValid()) throw new IOException("Missing offline ownership lock");
        if (!Files.isRegularFile(pending, LinkOption.NOFOLLOW_LINKS) || Files.size(pending) > 262144)
            throw new IOException("No valid pending configuration");
        byte[] source = readYaml(yaml);
        String candidate = new String(readYaml(pending), StandardCharsets.UTF_8);
        if (!candidate.startsWith("# base-sha256: " + digest(source) + "\n"))
            throw new ConcurrentModificationException("Pending configuration conflicts with authoritative YAML");
        var current = Intent.configuration(yaml);
        {
            Path replacement = Files.createTempFile(directory, "karabakom-activation-", ".tmp");
            Path backup = Files.createTempFile(directory, "karabakom-previous-", ".yaml");
            boolean retainBackup = false;
            try {
                protect(replacement); protect(backup);
                Files.write(backup, source);
                Files.writeString(replacement, candidate.substring(candidate.indexOf('\n') + 1), StandardCharsets.UTF_8);
                var proposed = Intent.configuration(replacement);
                if (proposed.security().isEmpty() || proposed.administration().isEmpty()
                        || proposed.administration().get().bootstrap())
                    throw new IOException("Pending configuration cannot enter normal operation");
                if (current.security().isPresent() && (!current.security().get().issuer().equals(proposed.security().get().issuer())
                        || !current.security().get().audience().equals(proposed.security().get().audience())))
                    throw new IOException("Issuer or audience replacement requires separate migration and governance requalification");
                if (!digest(readYaml(yaml)).equals(digest(source)))
                    throw new ConcurrentModificationException("Configuration changed");
                Files.move(replacement, yaml, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
                try { new Installation(directory).apply(); }
                catch (Exception failure) {
                    try { Files.move(backup, yaml, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING); }
                    catch (IOException restoration) {
                        retainBackup = true;
                        failure.addSuppressed(restoration);
                        throw new IOException("Activation failed and protected YAML backup must be restored from " + backup, failure);
                    }
                    throw new IOException("Activation failed; previous YAML restored", failure);
                }
                try { Files.delete(pending); }
                catch (IOException cleanup) { System.err.println("IDP_ACTIVATION_PENDING_CLEANUP_REQUIRED"); }
            } finally {
                Files.deleteIfExists(replacement);
                if (!retainBackup) Files.deleteIfExists(backup);
            }
        }
    }

    private static Fields fields(ProviderPolicy p) {
        return new Fields(p.displayName().orElse(""), p.issuer(), p.audience(),
                p.webClient().orElse(""), p.desktopClient().orElse(""),
                p.requiredScopes().stream().sorted().toList(), p.jwks().getFileName().toString());
    }

    private static byte[] readYaml(Path path) throws IOException {
        if (!Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS) || Files.size(path) > 262144)
            throw new IOException("Invalid installation YAML");
        try (var input = Files.newInputStream(path, LinkOption.NOFOLLOW_LINKS)) {
            byte[] bytes = input.readNBytes(262145);
            if (bytes.length > 262144) throw new IOException("Oversized installation YAML");
            return bytes;
        }
    }

    private static String render(byte[] source, Fields f) {
        String original = new String(source, StandardCharsets.UTF_8);
        var options = new LoaderOptions();
        options.setCodePointLimit(65536);
        options.setMaxAliasesForCollections(0);
        options.setNestingDepthLimit(12);
        var root = Intent.mapping(new Yaml(options).compose(new java.io.StringReader(original)), "configuration", "karabakom");
        var product = Intent.mapping(root.get("karabakom"), "karabakom");
        String[] lines = original.split("\n", -1);
        var output = new ArrayList<>(Arrays.asList(lines));
        if (product.containsKey("security")) {
            var security = Intent.mapping(product.get("security"), "security");
            Node auth = security.get("authentication");
            if (auth == null)
                throw new IllegalArgumentException("Unsupported authentication layout");
            int begin = auth.getStartMark().getLine();
            // Replace the mapping value while retaining all unrelated YAML text.
            int keyLine = begin;
            if (!lines[keyLine].stripLeading().startsWith("authentication:"))
                keyLine--;
            if (keyLine < 0 || !lines[keyLine].stripLeading().startsWith("authentication:"))
                throw new IllegalArgumentException("Unsupported authentication layout");
            int indent = lines[keyLine].indexOf("authentication:");
            int after = keyLine + 1;
            while (after < lines.length && (lines[after].isBlank() || indentation(lines[after]) > indent)) after++;
            output.subList(keyLine, after).clear();
            var oldAuth = Intent.mapping(auth, "authentication");
            String skew = oldAuth.containsKey("clock-skew-seconds")
                    ? Intent.scalar(oldAuth.get("clock-skew-seconds"), Tag.INT, "clock-skew-seconds") : null;
            output.addAll(keyLine, authentication(indent, f, skew));
        } else {
            int insert = lines.length - 1;
            for (int i = 0; i < lines.length; i++)
                if (lines[i].startsWith("  administration:")) { insert = i; break; }
            int indent = 2;
            output.add(insert, "  security:");
            output.add(insert + 1, "    version: 1");
            var authLines = authentication(4, f, null);
            output.addAll(insert + 2, authLines);
            output.add(insert + 2 + authLines.size(), "    authorization:");
            output.add(insert + 3 + authLines.size(), "      providers: {}");
        }
        // Bootstrap can only be left by the offline activation command.
        if (product.containsKey("administration")) {
            int admin = -1;
            for (int i = 0; i < output.size(); i++)
                if (output.get(i).startsWith("  administration:")) { admin = i; break; }
            if (admin < 0) throw new IllegalArgumentException("Unsupported administration layout");
            for (int i = admin; i < output.size() && (i == admin || output.get(i).isBlank()
                    || indentation(output.get(i)) > 2); i++)
                output.set(i, output.get(i).replace("bootstrap: true", "bootstrap: false"));
        }
        return String.join("\n", output);
    }

    private static List<String> authentication(int indent, Fields f, String skew) {
        String i = " ".repeat(indent), v = i + "  ";
        var lines = new ArrayList<String>();
        lines.add(i + "authentication:");
        lines.add(v + "type: oauth2-jwt");
        lines.add(v + "issuer-uri: " + quoted(f.issuer()));
        lines.add(v + "audience: " + quoted(f.audience()));
        lines.add(v + "principal-claim: client_id");
        lines.add(v + "jwks-file: " + quoted(f.jwksFile()));
        if (skew != null) lines.add(v + "clock-skew-seconds: " + skew);
        if (f.providerName() != null && !f.providerName().isBlank())
            lines.add(v + "provider-display-name: " + quoted(f.providerName()));
        if (f.webClient() != null && !f.webClient().isBlank())
            lines.add(v + "web-public-client-id: " + quoted(f.webClient()));
        if (f.desktopClient() != null && !f.desktopClient().isBlank())
            lines.add(v + "desktop-public-client-id: " + quoted(f.desktopClient()));
        lines.add(v + "required-scopes: [" + String.join(", ", f.requiredScopes().stream().map(IdentityProviderConfiguration::quoted).toList()) + "]");
        return lines;
    }

    private static String quoted(String value) {
        if (value == null || value.length() > 1024 || value.chars().anyMatch(c -> c < 32 || c == 127))
            throw new IllegalArgumentException("Invalid configuration field");
        return "'" + value.replace("'", "''") + "'";
    }

    private static int indentation(String line) { return line.length() - line.stripLeading().length(); }

    private static String digest(byte[] bytes) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)); }
        catch (NoSuchAlgorithmException impossible) { throw new AssertionError(impossible); }
    }

    private String revision(byte[] source) throws IOException {
        String result = digest(source);
        for (Path path : List.of(pending, directory.resolve("karabakom.pending-jwks.json"))) {
            if (Files.exists(path, LinkOption.NOFOLLOW_LINKS)) result += "." + digest(readYaml(path));
        }
        return result;
    }

    private static void protect(Path path) throws IOException {
        try { Files.setPosixFilePermissions(path, Set.of(PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE)); }
        catch (UnsupportedOperationException ignored) { /* Windows ACLs are inherited from the protected directory. */ }
    }
}
