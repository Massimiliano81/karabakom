// SPDX-License-Identifier: Apache-2.0
package org.karabakom.setup;

import java.nio.file.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

/** Exercises first-install credential state and explicit recovery boundaries. */
class LocalAdministratorTest {
    @TempDir Path directory;

    private LocalAdministrator fresh() throws Exception {
        protectDirectory();
        Files.writeString(directory.resolve("karabakom.yaml"), """
                karabakom:
                  setup: {version: 1}
                  administration:
                    version: 1
                    bootstrap: true
                    verifier-file: admin-verifier.json
                """);
        LocalAdministrator.initialize(directory);
        return new LocalAdministrator(directory, new AdminPolicy(true, "admin-verifier.json", java.util.Optional.empty()));
    }

    @Test void firstInstallAndRotationSurviveNewInstance() throws Exception {
        var admin = fresh();
        String original = LocalAdministrator.takeSecret(directory).strip();
        assertTrue(admin.verify(original));
        assertFalse(admin.verify("invalid"));
        assertThrows(Exception.class, () -> LocalAdministrator.initialize(directory));
        admin.rotate(original);
        String next = LocalAdministrator.takeSecret(directory).strip();
        assertNotEquals(original, next);
        var restarted = new LocalAdministrator(directory, new AdminPolicy(true, "admin-verifier.json", java.util.Optional.empty()));
        assertFalse(restarted.verify(original));
        assertTrue(restarted.verify(next));
    }

    @Test void missingAndCorruptStateFailClosedUntilExplicitRecovery() throws Exception {
        var admin = fresh();
        LocalAdministrator.takeSecret(directory);
        Files.writeString(directory.resolve("admin-verifier.json"), "broken");
        assertThrows(Exception.class, admin::validate);
        assertThrows(Exception.class, () -> admin.verify("anything"));
        try (var held = admin.claimRuntime()) {
            assertThrows(Exception.class, () -> LocalAdministrator.recover(directory));
        }
        LocalAdministrator.recover(directory);
        assertTrue(admin.verify(LocalAdministrator.takeSecret(directory).strip()));
        Files.delete(directory.resolve("admin-verifier.json"));
        assertThrows(Exception.class, admin::validate);
    }

    @Test void acceptedBootstrapStateCannotBeChangedWithoutApply() throws Exception {
        Files.writeString(directory.resolve("karabakom.yaml"), """
                karabakom:
                  setup: {version: 1}
                  administration: {version: 1, bootstrap: false, verifier-file: admin-verifier.json}
                """);
        var installation = new Installation(directory);
        installation.apply();
        installation.verify();
        Files.writeString(directory.resolve("karabakom.yaml"), Files.readString(directory.resolve("karabakom.yaml"))
                .replace("bootstrap: false", "bootstrap: true"));
        assertThrows(Exception.class, installation::verify);
    }

    private void protectDirectory() throws Exception {
        var posix = Files.getFileAttributeView(directory, java.nio.file.attribute.PosixFileAttributeView.class);
        if (posix != null) Files.setPosixFilePermissions(directory, java.nio.file.attribute.PosixFilePermissions.fromString("rwx------"));
        else {
            var acl = Files.getFileAttributeView(directory, java.nio.file.attribute.AclFileAttributeView.class);
            var entry = java.nio.file.attribute.AclEntry.newBuilder().setType(java.nio.file.attribute.AclEntryType.ALLOW)
                    .setPrincipal(acl.getOwner()).setPermissions(java.nio.file.attribute.AclEntryPermission.values()).build();
            acl.setAcl(java.util.List.of(entry));
        }
    }
}
