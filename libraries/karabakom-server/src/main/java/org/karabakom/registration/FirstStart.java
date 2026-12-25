// SPDX-License-Identifier: Apache-2.0
package org.karabakom.registration;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import org.karabakom.setup.Installation;
import org.karabakom.setup.Setup;

/** Explicit offline initialization of an empty, private local Compose volume. */
public final class FirstStart {
    private FirstStart() {}

    /** Validates the local image and TLS identity before creating restricted bootstrap state. */
    public static void main(String[] args) throws Exception {
        if (args.length != 2) throw new IllegalArgumentException("Expected installation directory and domain");
        var directory = Path.of(args[0]);
        var profile = switch (args[1]) {
            case "native" -> "karabakom.example";
            case "banking", "insurance", "manufacturing" -> args[1];
            default -> throw new IllegalArgumentException("Unknown local domain");
        };
        if (!Files.isDirectory(directory, LinkOption.NOFOLLOW_LINKS))
            throw new IOException("Missing local installation directory");
        try (var contents = Files.list(directory)) {
            if (contents.findAny().isPresent())
                throw new IOException("Installation directory is not empty. Refusing initialization");
        }
        var certificate = ServerIdentity.load().certificate();
        if (certificate.getSubjectAlternativeNames().stream().noneMatch(entry ->
                Integer.valueOf(2).equals(entry.getFirst()) && "localhost".equalsIgnoreCase(entry.get(1).toString())))
            throw new IOException("Local deployment requires a certificate valid for localhost");
        boolean studio = StudioAssetsHttp.configured() != null;
        String config;
        try (var template = FirstStart.class.getResourceAsStream("/first-start/" + profile + ".yaml")) {
            if (template == null) throw new IOException("Missing packaged domain configuration");
            config = new String(template.readAllBytes(), StandardCharsets.UTF_8).stripTrailing() + "\n";
        }
        config += """
                  administration:
                    version: 1
                    bootstrap: true
                    verifier-file: admin-verifier.json
                """;
        if (studio) config += "    web-origin: https://localhost:8443\n";
        // Concurrent first starts cannot replace the winning configuration.
        Files.writeString(directory.resolve("karabakom.yaml"), config, StandardOpenOption.CREATE_NEW);
        var installation = new Installation(directory);
        installation.apply(); // Includes plan and validation before writing the lock.
        installation.verify();
        Setup.main(new String[]{"initialize-admin", "--config-dir", directory.toString()});
    }
}
