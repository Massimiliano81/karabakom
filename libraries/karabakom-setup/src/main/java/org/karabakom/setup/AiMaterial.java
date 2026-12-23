// SPDX-License-Identifier: Apache-2.0
package org.karabakom.setup;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.*;
import java.nio.file.attribute.*;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.UUID;
import static java.nio.file.StandardOpenOption.*;

/** Filesystem custody for local wrapping epochs. Requires operator-protected
 * directories on dedicated stable storage, with no inherited access for peers. */
public final class AiMaterial {
    private AiMaterial() {}

    /** Returns the validated private storage root for one custody role. */
    public static Path directory(String role) throws IOException {
        var path = Path.of(System.getProperty("karabakom.ai." + role, ""));
        if (!path.isAbsolute() || !Files.isDirectory(path)) throw new IOException("Missing AI directory");
        check(path);
        return path;
    }

    /** Rejects links, peer access, unexpected owners and hard-linked local files. */
    public static void check(Path path) throws IOException {
        if (!path.isAbsolute() || !path.equals(path.toRealPath()) || Files.isSymbolicLink(path))
            throw new IOException("Unsafe AI path");
        var owner = Files.getOwner(path);
        var current = path.getFileSystem().getUserPrincipalLookupService()
                .lookupPrincipalByName(System.getProperty("user.name"));
        if (!owner.equals(current)) throw new IOException("Unsafe AI owner");
        if (Files.getFileAttributeView(path, PosixFileAttributeView.class) != null) {
            if (Files.getPosixFilePermissions(path).stream().anyMatch(p -> !p.name().startsWith("OWNER_"))
                    || (!Files.isDirectory(path) && (int) Files.getAttribute(path,"unix:nlink") != 1))
                throw new IOException("Unsafe AI permissions");
        } else {
            var acl = Files.getFileAttributeView(path, AclFileAttributeView.class);
            if (acl == null || acl.getAcl().stream().anyMatch(entry ->
                    entry.type() == AclEntryType.ALLOW && !entry.principal().equals(owner)))
                throw new IOException("Unsafe AI permissions");
        }
    }

    /** Creates and forces a private file, refusing all overwrites. */
    public static void publish(Path path, byte[] bytes) throws IOException {
        check(path.getParent());
        boolean posix = Files.getFileAttributeView(path.getParent(), PosixFileAttributeView.class) != null;
        if (posix) Files.createFile(path, PosixFilePermissions.asFileAttribute(
                PosixFilePermissions.fromString("rw-------")));
        else Files.createFile(path);
        check(path);
        try (var file = FileChannel.open(path, WRITE, LinkOption.NOFOLLOW_LINKS)) {
            var data = ByteBuffer.wrap(bytes);
            while (data.hasRemaining()) file.write(data);
            file.force(true);
        }
        forceDirectory(path.getParent());
    }

    /** Makes directory changes durable on hosts supporting directory channels. */
    public static void forceDirectory(Path path) throws IOException {
        if (Files.getFileAttributeView(path, PosixFileAttributeView.class) != null) {
            try (var dir = FileChannel.open(path, READ)) { dir.force(true); }
        }
    }

    /** Creates one independent epoch and returns its public identifier. */
    public static String prepare(Path installation) throws IOException {
        var keys = directory("keys");
        if (keys.startsWith(installation.toRealPath()) || installation.toRealPath().startsWith(keys)) throw new IOException("AI keys inside installation");
        var epoch = UUID.randomUUID().toString();
        byte[] key = new byte[32];
        new SecureRandom().nextBytes(key);
        try {
            publish(keys.resolve(epoch), key);
            return epoch;
        } finally { Arrays.fill(key, (byte) 0); }
    }
}
