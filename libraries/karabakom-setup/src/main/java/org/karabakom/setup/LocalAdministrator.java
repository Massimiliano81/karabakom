// SPDX-License-Identifier: Apache-2.0
package org.karabakom.setup;

import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.file.attribute.PosixFilePermission;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.*;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/** Owns one local credential verifier and protected, one-time installation delivery.
 * No credential is created by application startup. Its files must be backed up together. */
public final class LocalAdministrator {
    private static final int ITERATIONS = 310_000;
    private static final SecureRandom RANDOM = new SecureRandom();
    private final Path directory, verifier, delivery;

    /** Resolves the explicitly configured credential files in one installation. */
    public LocalAdministrator(Path directory, AdminPolicy policy) {
        this.directory = directory.toAbsolutePath().normalize();
        verifier = this.directory.resolve(policy.verifierFile());
        delivery = this.directory.resolve("initial-admin-secret.txt");
    }

    /** Creates the sole initial credential only when installation state is absent. */
    public static void initialize(Path directory) throws IOException {
        checkDirectory(directory);
        var config = Intent.configuration(directory.resolve("karabakom.yaml"));
        var policy = config.administration().orElseThrow(() -> new IOException("Missing administration policy"));
        if (!policy.bootstrap() || config.security().isPresent() ||
                config.directory().filter(Files::exists).isPresent())
            throw new IOException("Initial administration requires an unused bootstrap installation");
        var admin = new LocalAdministrator(directory, policy);
        try (var guard = admin.claimRuntime()) {
            if (Files.exists(admin.verifier) || Files.exists(admin.delivery))
                throw new IOException("Administrative credential state already exists");
            admin.generate(false);
        }
    }

    /** Explicit offline recovery; the server must be stopped and the owner must protect the directory. */
    public static void recover(Path directory) throws IOException {
        checkDirectory(directory);
        var config = Intent.configuration(directory.resolve("karabakom.yaml"));
        var admin = new LocalAdministrator(directory, config.administration()
                .orElseThrow(() -> new IOException("Missing administration policy")));
        if (Files.exists(admin.delivery)) throw new IOException("Unclaimed credential delivery exists");
        try (var guard = admin.claimRuntime()) { admin.generate(true); }
    }

    /** Retrieves and removes the delivery artifact exactly once from a local setup terminal. */
    public static String takeSecret(Path directory) throws IOException {
        checkDirectory(directory);
        var config = Intent.configuration(directory.resolve("karabakom.yaml"));
        var admin = new LocalAdministrator(directory, config.administration()
                .orElseThrow(() -> new IOException("Missing administration policy")));
        if (!Files.isRegularFile(admin.verifier, LinkOption.NOFOLLOW_LINKS)) throw new IOException("Missing credential verifier");
        if (!Files.isRegularFile(admin.delivery, LinkOption.NOFOLLOW_LINKS) || Files.size(admin.delivery) > 128)
            throw new IOException("Invalid credential delivery state");
        checkProtection(admin.delivery);
        String secret = Files.readString(admin.delivery);
        Files.delete(admin.delivery);
        return secret;
    }

    /** Fails closed for missing, malformed or tampered verifier state. */
    public void validate() throws IOException { read(); }

    /** A non-secret generation identity used to reject sessions after offline file replacement. */
    public byte[] generation() throws IOException {
        validate();
        try { return MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(verifier)); }
        catch (java.security.NoSuchAlgorithmException unavailable) { throw new IllegalStateException(unavailable); }
    }

    /** Verifies one bounded supplied secret with the installed PBKDF2 verifier. */
    public boolean verify(String supplied) throws IOException {
        var parts = read();
        if (supplied == null || supplied.length() > 128) return false;
        byte[] calculated = derive(supplied.toCharArray(), parts[0]);
        return MessageDigest.isEqual(calculated, parts[1]);
    }

    /** Rotates after authentication; writes a protected one-time delivery artifact. */
    public synchronized void rotate(String oldSecret) throws IOException {
        if (!verify(oldSecret)) throw new SecurityException("Administrative authentication failed");
        if (Files.exists(delivery)) throw new IOException("Unclaimed credential delivery exists");
        generate(true);
    }

    /** Claims exclusive process ownership of this local credential state. */
    public RuntimeGuard claimRuntime() throws IOException {
        Path path = directory.resolve("admin-runtime.lock");
        if (!Files.exists(path)) { Files.createFile(path); protect(path); }
        checkProtection(path);
        var channel = FileChannel.open(path, StandardOpenOption.WRITE);
        try {
            FileLock lock = channel.tryLock();
            if (lock == null) throw new IOException("Administrative credential state is in use");
            return new RuntimeGuard(channel, lock);
        } catch (IOException | RuntimeException failure) {
            channel.close();
            throw new IOException("Administrative credential state is in use", failure);
        }
    }

    /** A local process ownership lock retained until listener shutdown. */
    public record RuntimeGuard(FileChannel channel, FileLock lock) implements AutoCloseable {
        /** Releases the lock and its channel. */
        @Override public void close() throws IOException { try { lock.release(); } finally { channel.close(); } }
    }

    private void generate(boolean replace) throws IOException {
        if (!Files.isDirectory(directory, LinkOption.NOFOLLOW_LINKS)) throw new IOException("Missing installation directory");
        byte[] random = new byte[32], salt = new byte[16];
        RANDOM.nextBytes(random); RANDOM.nextBytes(salt);
        String secret = Base64.getUrlEncoder().withoutPadding().encodeToString(random);
        String json = "{\"version\":1,\"iterations\":" + ITERATIONS + ",\"salt\":\"" +
                Base64.getEncoder().encodeToString(salt) + "\",\"hash\":\"" +
                Base64.getEncoder().encodeToString(derive(secret.toCharArray(), salt)) + "\"}";
        Path temp = Files.createTempFile(directory, "admin-verifier-", ".tmp");
        try {
            protect(temp);
            Files.writeString(temp, json, StandardCharsets.US_ASCII);
            Files.createFile(delivery);
            protect(delivery);
            Files.writeString(delivery, secret + System.lineSeparator(), StandardCharsets.US_ASCII);
            if (replace) Files.move(temp, verifier, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            else Files.move(temp, verifier, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException | RuntimeException failure) {
            Files.deleteIfExists(delivery);
            throw failure;
        } finally { Files.deleteIfExists(temp); Arrays.fill(random, (byte) 0); }
    }

    private byte[][] read() throws IOException {
        checkDirectory(directory);
        if (!Files.isRegularFile(verifier, LinkOption.NOFOLLOW_LINKS) || Files.size(verifier) > 512)
            throw new IOException("Missing or invalid administrative credential state");
        checkProtection(verifier);
        try {
            var data = JsonParser.parseString(Files.readString(verifier)).getAsJsonObject();
            if (data.size() != 4 || data.get("version").getAsInt() != 1 || data.get("iterations").getAsInt() != ITERATIONS)
                throw new IllegalArgumentException();
            byte[] salt = Base64.getDecoder().decode(data.get("salt").getAsString());
            byte[] hash = Base64.getDecoder().decode(data.get("hash").getAsString());
            if (salt.length != 16 || hash.length != 32) throw new IllegalArgumentException();
            return new byte[][]{salt, hash};
        } catch (RuntimeException invalid) { throw new IOException("Invalid administrative credential state"); }
    }

    private static byte[] derive(char[] secret, byte[] salt) {
        var spec = new PBEKeySpec(secret, salt, ITERATIONS, 256);
        try { return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded(); }
        catch (Exception failure) { throw new IllegalStateException("PBKDF2 unavailable", failure); }
        finally { spec.clearPassword(); Arrays.fill(secret, '\0'); }
    }

    private static void protect(Path path) throws IOException {
        var view = Files.getFileAttributeView(path, java.nio.file.attribute.PosixFileAttributeView.class);
        if (view != null) Files.setPosixFilePermissions(path, EnumSet.of(PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE));
        else {
            var acl = Files.getFileAttributeView(path, java.nio.file.attribute.AclFileAttributeView.class);
            if (acl == null) throw new IOException("Cannot protect credential file");
            var owner = acl.getOwner();
            var entry = java.nio.file.attribute.AclEntry.newBuilder().setType(java.nio.file.attribute.AclEntryType.ALLOW)
                    .setPrincipal(owner).setPermissions(java.nio.file.attribute.AclEntryPermission.values()).build();
            acl.setAcl(List.of(entry));
        }
    }

    private static void checkDirectory(Path path) throws IOException {
        if (!Files.isDirectory(path, LinkOption.NOFOLLOW_LINKS)) throw new IOException("Missing installation directory");
        var posix = Files.getFileAttributeView(path, java.nio.file.attribute.PosixFileAttributeView.class);
        if (posix != null) {
            var permissions = Files.getPosixFilePermissions(path);
            if (permissions.contains(PosixFilePermission.GROUP_WRITE) || permissions.contains(PosixFilePermission.OTHERS_WRITE))
                throw new IOException("Installation directory is writable by other users");
        } else {
            var acl = Files.getFileAttributeView(path, java.nio.file.attribute.AclFileAttributeView.class);
            if (acl == null) throw new IOException("Cannot inspect installation directory permissions");
            var owner = acl.getOwner();
            for (var entry : acl.getAcl()) {
                String principal = entry.principal().getName().toUpperCase(java.util.Locale.ROOT);
                if (entry.type() == java.nio.file.attribute.AclEntryType.ALLOW && !entry.principal().equals(owner)
                        && !principal.endsWith("\\SYSTEM") && !principal.endsWith("\\ADMINISTRATORS")
                        && (entry.permissions().contains(java.nio.file.attribute.AclEntryPermission.ADD_FILE)
                            || entry.permissions().contains(java.nio.file.attribute.AclEntryPermission.DELETE_CHILD)))
                    throw new IOException("Installation directory is writable by other users");
            }
        }
    }

    private static void checkProtection(Path path) throws IOException {
        var posix = Files.getFileAttributeView(path, java.nio.file.attribute.PosixFileAttributeView.class);
        if (posix != null) {
            if (!EnumSet.of(PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE)
                    .containsAll(Files.getPosixFilePermissions(path)) ||
                    Files.getPosixFilePermissions(path).stream().anyMatch(value ->
                            value != PosixFilePermission.OWNER_READ && value != PosixFilePermission.OWNER_WRITE))
                throw new IOException("Insecure credential file permissions");
        } else {
            var acl = Files.getFileAttributeView(path, java.nio.file.attribute.AclFileAttributeView.class);
            if (acl == null) throw new IOException("Cannot inspect credential permissions");
            var owner = acl.getOwner();
            if (acl.getAcl().stream().anyMatch(entry ->
                    entry.type() == java.nio.file.attribute.AclEntryType.ALLOW && !entry.principal().equals(owner)))
                throw new IOException("Insecure credential file permissions");
        }
    }
}
