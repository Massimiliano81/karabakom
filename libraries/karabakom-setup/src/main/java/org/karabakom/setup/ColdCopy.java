// SPDX-License-Identifier: Apache-2.0
package org.karabakom.setup;

import java.io.*;
import java.nio.channels.Channels;
import java.nio.channels.FileChannel;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.DigestOutputStream;
import java.security.MessageDigest;
import java.util.HexFormat;

import static java.nio.file.LinkOption.NOFOLLOW_LINKS;
import static java.nio.file.StandardOpenOption.*;

/** Same-version, offline copy between private, isolated Linux installation roots. */
public final class ColdCopy {
    private ColdCopy() {}

    /** Prints only the verified digest. No automatic activation or in-place repair. */
    public static void main(String[] args) {
        try {
            boolean restore = args.length == 4 && args[0].equals("restore");
            if (!restore && !(args.length == 3 && args[0].equals("backup")))
                throw new IllegalArgumentException();
            System.out.println(copy(Path.of(args[1]), Path.of(args[2]), restore ? args[3] : null));
        } catch (Exception failure) {
            System.err.println("Cold copy refused or incomplete. Check offline state, layout, permissions, "
                    + "empty destination, disk space and digest. Do not use partial output.");
            System.exit(1);
        }
    }

    private static Path root(Path path) throws IOException {
        if (Files.isSymbolicLink(path) || !Files.isDirectory(path)
                || !PosixFilePermissions.toString(Files.getPosixFilePermissions(path)).matches("r.x------"))
            throw new IOException("Private installation directory required");
        return path.toRealPath();
    }

    static String copy(Path input, Path output, String expected) throws Exception {
        var source = root(input);
        var target = root(output);
        if (source.startsWith(target) || target.startsWith(source)) throw new IOException("Overlapping roots");
        try (var entries = Files.list(target)) {
            if (entries.findAny().isPresent()) throw new IOException("Destination occupied");
        }
        if (expected != null && !expected.matches("[0-9a-f]{64}")) throw new IOException("Invalid digest");
        if (Files.exists(source.resolve("initial-admin-secret.txt"), NOFOLLOW_LINKS))
            throw new IOException("Pending credential delivery");
        var db = source.resolve("db");
        if (!Files.isDirectory(db, NOFOLLOW_LINKS) || !Files.isDirectory(db.resolve("database"), NOFOLLOW_LINKS))
            throw new IOException("Expected local database");
        var marker = db.resolve("karabakom.store");
        if (!Files.isRegularFile(marker, NOFOLLOW_LINKS)) throw new IOException("Missing marker");
        try (var channel = FileChannel.open(marker, READ, NOFOLLOW_LINKS);
             var lock = channel.tryLock(0, Long.MAX_VALUE, true)) {
            if (lock == null) throw new IOException("Running store");
            String digest = scan(source, null, channel);
            if (expected != null && !expected.equals(digest)) throw new IOException("Incorrect backup digest");
            validate(source);
            if (!digest.equals(scan(source, target, channel)) || !digest.equals(scan(target, null, null))
                    || !digest.equals(scan(source, null, channel))) throw new IOException("Copy changed");
            validate(target);
            return digest;
        }
    }

    private static void validate(Path root) throws IOException {
        var config = Intent.configuration(root.resolve("karabakom.yaml"));
        if (!config.directory().orElseThrow().equals(root.resolve("db")) || config.security().isEmpty()
                || config.administration().map(AdminPolicy::bootstrap).orElse(false))
            throw new IOException("Expected normal operation with local db");
        try (var entries = Files.list(root.resolve("db/database"))) {
            if (entries.findAny().isEmpty()) throw new IOException("Empty store");
        }
        new Installation(root).verify();
    }

    // Frame path, type and length so concatenated file contents cannot alias another tree.
    private static String scan(Path base, Path target, FileChannel marker) throws Exception {
        var digest = MessageDigest.getInstance("SHA-256");
        try (var paths = Files.walk(base);
             var hash = new DataOutputStream(new DigestOutputStream(OutputStream.nullOutputStream(), digest))) {
            for (var path : paths.skip(1).sorted().toList()) {
                var name = base.relativize(path);
                var attrs = Files.readAttributes(path, BasicFileAttributes.class, NOFOLLOW_LINKS);
                hash.writeUTF(name.toString());
                hash.writeBoolean(attrs.isDirectory());
                if (attrs.isDirectory()) {
                    if (target != null) Files.createDirectory(target.resolve(name),
                            PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rwx------")));
                    continue;
                }
                if (!attrs.isRegularFile() || !Files.getAttribute(path, "unix:nlink", NOFOLLOW_LINKS).equals(1))
                    throw new IOException("Unsupported entry");
                hash.writeLong(attrs.size());
                // Closing a second descriptor for the marker could release the process lock.
                boolean owned = marker != null && name.equals(Path.of("db/karabakom.store"));
                var stream = owned ? Channels.newInputStream(marker.position(0)) : Files.newInputStream(path, NOFOLLOW_LINKS);
                try (var closeFile = owned ? null : stream;
                     var out = target == null ? OutputStream.nullOutputStream()
                             : Channels.newOutputStream(FileChannel.open(target.resolve(name),
                                     java.util.Set.of(CREATE_NEW, WRITE),
                                     PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------"))))) {
                    byte[] buffer = new byte[65536];
                    long count = 0;
                    for (int n; (n = stream.read(buffer)) != -1;) {
                        hash.write(buffer, 0, n);
                        out.write(buffer, 0, n);
                        count += n;
                    }
                    if (count != attrs.size()) throw new IOException("File changed");
                }
            }
        }
        return HexFormat.of().formatHex(digest.digest());
    }
}
