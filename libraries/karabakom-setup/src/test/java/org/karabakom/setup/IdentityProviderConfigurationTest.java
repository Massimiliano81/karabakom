// SPDX-License-Identifier: Apache-2.0
package org.karabakom.setup;

import java.nio.file.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

/** Qualifies version-bound OIDC edits without changing unrelated installation intent. */
class IdentityProviderConfigurationTest {
    @TempDir Path directory;
    private static final String BOOTSTRAP = """
            # retained operator comment
            karabakom:
              setup: {version: 1}
              administration: {version: 1, bootstrap: true, verifier-file: admin-verifier.json}
              registration: {version: 1, assignments: {}}
            """;

    private static IdentityProviderConfiguration.Fields candidate() {
        return new IdentityProviderConfiguration.Fields("", "https://idp.example.test/realm", "karabakom",
                "studio-web", "studio-desktop", List.of("openid", "profile"), "public-keys.json");
    }

    @Test void bootstrapStageAndOfflineActivationPreserveUnrelatedYaml() throws Exception {
        protectDirectory();
        Files.writeString(directory.resolve("karabakom.yaml"), BOOTSTRAP);
        new Installation(directory).apply();
        LocalAdministrator.initialize(directory);
        var editor = new IdentityProviderConfiguration(directory);
        var before = editor.read();
        assertTrue(before.bootstrap());
        assertNull(before.active());
        assertEquals(candidate(), editor.validate(candidate()));
        var staged = editor.save(before.revision(), candidate());
        assertEquals(BOOTSTRAP, Files.readString(directory.resolve("karabakom.yaml")));
        assertEquals(candidate(), staged.pending());
        assertTrue(staged.bootstrap());
        assertFalse(staged.conflict());
        byte[] pendingBeforeActivation = Files.readAllBytes(directory.resolve("karabakom.pending.yaml"));
        editor.activate();
        String active = Files.readString(directory.resolve("karabakom.yaml"));
        assertTrue(active.contains("# retained operator comment"));
        assertTrue(active.contains("registration: {version: 1, assignments: {}}"));
        assertTrue(active.contains("bootstrap: false"));
        assertEquals(candidate(), editor.read().active());
        assertFalse(editor.read().bootstrap());
        assertFalse(Files.exists(directory.resolve("karabakom.pending.yaml")));
        assertNotNull(new Installation(directory).verify());
        Files.write(directory.resolve("karabakom.pending.yaml"), pendingBeforeActivation);
        assertTrue(editor.read().cleanupRequired());
        assertFalse(editor.read().conflict());
        assertNull(editor.read().pending());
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

    @Test void staleEditAndIssuerReplacementAreRejected() throws Exception {
        Files.writeString(directory.resolve("karabakom.yaml"), BOOTSTRAP);
        var editor = new IdentityProviderConfiguration(directory);
        String revision = editor.read().revision();
        Files.writeString(directory.resolve("karabakom.yaml"), BOOTSTRAP + "# external edit\n");
        assertThrows(ConcurrentModificationException.class, () -> editor.save(revision, candidate()));
        assertFalse(Files.exists(directory.resolve("karabakom.pending.yaml")));
        editor.save(editor.read().revision(), candidate());
        Files.writeString(directory.resolve("karabakom.yaml"), BOOTSTRAP + "# another edit\n");
        assertTrue(editor.read().conflict());
        assertThrows(ConcurrentModificationException.class, editor::activate);
    }

    @Test void pendingEditRequiresFreshRevision() throws Exception {
        Files.writeString(directory.resolve("karabakom.yaml"), BOOTSTRAP);
        var editor = new IdentityProviderConfiguration(directory);
        String original = editor.read().revision();
        var first = editor.save(original, candidate());
        assertNotEquals(original, first.revision());
        assertThrows(ConcurrentModificationException.class, () -> editor.save(original, candidate()));
        assertEquals(first.revision(), editor.save(first.revision(), candidate()).revision());
    }

    @Test void rejectsInvalidCandidateWithoutChangingYaml() throws Exception {
        Files.writeString(directory.resolve("karabakom.yaml"), BOOTSTRAP);
        var editor = new IdentityProviderConfiguration(directory);
        var invalid = new IdentityProviderConfiguration.Fields("", "http://idp.example.test", "karabakom",
                "studio-web", "studio-desktop", List.of("openid"), "public-keys.json");
        assertThrows(IllegalArgumentException.class, () -> editor.save(editor.read().revision(), invalid));
        assertEquals(BOOTSTRAP, Files.readString(directory.resolve("karabakom.yaml")));
        assertFalse(Files.exists(directory.resolve("karabakom.pending.yaml")));
    }

    @Test void configuredEditRetainsAuthorizationAndSkewAndRejectsIssuerChange() throws Exception {
        String configured = """
                karabakom:
                  setup: {version: 1}
                  security:
                    version: 1
                    authentication:
                      type: oauth2-jwt
                      issuer-uri: https://idp.example.test/realm
                      audience: karabakom
                      principal-claim: client_id
                      jwks-file: public-keys.json
                      clock-skew-seconds: 10
                    authorization:
                      providers:
                        native:
                          principal: native-client
                          enabled: true
                          permissions: [registration:submit]
                          allowed-resource-namespaces: ['urn:fixture:native:']
                  administration: {version: 1, bootstrap: false, verifier-file: admin-verifier.json}
                """;
        Files.writeString(directory.resolve("karabakom.yaml"), configured);
        var editor = new IdentityProviderConfiguration(directory);
        var changed = candidate();
        editor.save(editor.read().revision(), changed);
        String staged = Files.readString(directory.resolve("karabakom.pending.yaml"));
        assertTrue(staged.contains("clock-skew-seconds: 10"));
        assertTrue(staged.contains("principal: native-client"));
        assertTrue(staged.contains("allowed-resource-namespaces:"));
        assertEquals(configured, Files.readString(directory.resolve("karabakom.yaml")));
        var replacement = new IdentityProviderConfiguration.Fields("", "https://other.example.test/realm",
                "karabakom", "studio-web", "studio-desktop", List.of("openid"), "public-keys.json");
        assertThrows(IllegalArgumentException.class, () -> editor.save(editor.read().revision(), replacement));
    }

    @Test void readOnlyInstallationStillPermitsCandidateValidation() throws Exception {
        Path yaml = directory.resolve("karabakom.yaml");
        Files.writeString(yaml, BOOTSTRAP);
        var editor = new IdentityProviderConfiguration(directory);
        var dos = Files.getFileAttributeView(yaml, java.nio.file.attribute.DosFileAttributeView.class);
        // A DOS flag can exist on Linux without changing effective write access.
        var posix = Files.getFileAttributeView(yaml, java.nio.file.attribute.PosixFileAttributeView.class);
        var original = posix == null ? null : posix.readAttributes().permissions();
        if (posix != null) posix.setPermissions(java.nio.file.attribute.PosixFilePermissions.fromString("r--------"));
        else if (dos != null) dos.setReadOnly(true);
        else throw new AssertionError("No supported file permission view");
        try {
            assertEquals(candidate(), editor.validate(candidate()));
            assertTrue(editor.read().readOnly());
            assertThrows(java.nio.file.AccessDeniedException.class, () -> editor.save(editor.read().revision(), candidate()));
        } finally {
            if (posix != null) posix.setPermissions(original);
            else dos.setReadOnly(false);
        }
    }

    @Test void failedLockPublicationRestoresPreviousYamlAndLeavesCandidate() throws Exception {
        protectDirectory();
        Path yaml = directory.resolve("karabakom.yaml");
        Files.writeString(yaml, BOOTSTRAP);
        new Installation(directory).apply();
        LocalAdministrator.initialize(directory);
        var editor = new IdentityProviderConfiguration(directory);
        editor.save(editor.read().revision(), candidate());
        Path lock = directory.resolve("karabakom.lock.json");
        Files.move(lock, directory.resolve("previous-lock.json"));
        Files.createDirectory(lock);
        Files.writeString(lock.resolve("obstruction"), "keep");
        assertThrows(java.io.IOException.class, editor::activate);
        assertEquals(BOOTSTRAP, Files.readString(yaml));
        assertTrue(Files.exists(directory.resolve("karabakom.pending.yaml")));
        assertEquals("keep", Files.readString(lock.resolve("obstruction")));
    }
}
