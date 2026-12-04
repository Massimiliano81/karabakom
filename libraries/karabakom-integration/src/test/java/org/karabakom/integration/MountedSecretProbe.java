// SPDX-License-Identifier: Apache-2.0
package org.karabakom.integration;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.Arrays;

/** Standalone POSIX fixture for projected Kubernetes volumes. Run with an empty disposable parent
 * directory. This exercises the production resolver on the filesystem that implements link rotation. */
public final class MountedSecretProbe {
    private MountedSecretProbe() {}

    /** Verify an atomic projection change, an outside link and a missing target. */
    public static void main(String[] args) throws IOException {
        Path parent = Path.of(args[0]).toRealPath();
        Path mount = Files.createDirectory(parent.resolve("mount"));
        Path key = mount.resolve("token");
        Files.createSymbolicLink(key,Path.of("..data","token"));
        var reference = new CredentialReference.Mounted(mount,"token");
        for (String version : new String[]{"first","second"}) {
            Path edition = Files.createDirectory(mount.resolve(version));
            Files.writeString(edition.resolve("token"),version);
            Path next = Files.createSymbolicLink(mount.resolve("next"),edition.getFileName());
            Files.move(next,mount.resolve("..data"),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
            if (!Arrays.equals(version.getBytes(StandardCharsets.US_ASCII),CredentialResolver.bearer(reference,16)))
                throw new AssertionError("Rotation failed");
        }
        Files.writeString(parent.resolve("outside"),"synthetic-only");
        Files.delete(key);
        Files.createSymbolicLink(key,Path.of("..","outside"));
        try {
            CredentialResolver.bearer(reference,16);
            throw new AssertionError("Outside link accepted");
        } catch (IOException expected) {
            if (!"CREDENTIAL_INVALID".equals(expected.getMessage())) throw new AssertionError("Unsafe diagnostic");
        }
    }
}
