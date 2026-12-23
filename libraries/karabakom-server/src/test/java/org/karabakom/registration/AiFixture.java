// SPDX-License-Identifier: Apache-2.0
package org.karabakom.registration;

import java.nio.file.*;
import java.nio.file.attribute.*;
import java.util.List;
import org.karabakom.persistence.Tdb2KnowledgeStore;
import org.karabakom.setup.AiMaterial;

/** Disposable private custody directories independent of host installation settings. */
final class AiFixture implements AutoCloseable {
    private final String priorKeys = System.getProperty("karabakom.ai.keys");
    private final String priorCheckpoints = System.getProperty("karabakom.ai.checkpoints");
    final Path keys, checkpoints, escrow, installation;

    AiFixture(Path temp) throws Exception {
        keys = privateDirectory(temp.resolve("keys"));
        checkpoints = privateDirectory(temp.resolve("checkpoints"));
        escrow = privateDirectory(temp.resolve("escrow"));
        installation = Files.createDirectory(temp.resolve("config-ai"));
        System.setProperty("karabakom.ai.keys", keys.toString());
        System.setProperty("karabakom.ai.checkpoints", checkpoints.toString());
    }

    private static Path privateDirectory(Path path) throws Exception {
        Files.createDirectory(path);
        var acl = Files.getFileAttributeView(path, AclFileAttributeView.class);
        if (acl == null) Files.setPosixFilePermissions(path, PosixFilePermissions.fromString("rwx------"));
        else acl.setAcl(List.of(AclEntry.newBuilder().setType(AclEntryType.ALLOW)
                .setPrincipal(acl.getOwner()).setPermissions(AclEntryPermission.values())
                .setFlags(AclEntryFlag.FILE_INHERIT, AclEntryFlag.DIRECTORY_INHERIT).build()));
        return path.toRealPath();
    }

    void initialize(Tdb2KnowledgeStore store) throws Exception {
        String epoch = AiMaterial.prepare(installation);
        AiMaterial.publish(escrow.resolve(epoch), Files.readAllBytes(keys.resolve(epoch)));
        store.custody().initialize(epoch, escrow.resolve(epoch));
    }

    @Override public void close() {
        restore("karabakom.ai.keys", priorKeys);
        restore("karabakom.ai.checkpoints", priorCheckpoints);
    }

    private static void restore(String name, String value) {
        if (value == null) System.clearProperty(name);
        else System.setProperty(name, value);
    }
}
