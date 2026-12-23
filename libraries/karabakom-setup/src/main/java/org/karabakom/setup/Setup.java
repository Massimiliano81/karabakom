// SPDX-License-Identifier: Apache-2.0
package org.karabakom.setup;

import java.nio.file.Path;

/** Administrative entry point for local installations. Selections live in the
 * administrator's YAML. The command dispatches to the same service used by an
 * embedding application and returns a failing process status for diagnostics. */
public final class Setup {
    private Setup() {}

    /** Runs one operation on an explicitly named installation directory. */
    public static void main(String[] args) {
        try {
            if (args.length != 3 || !args[1].equals("--config-dir"))
                throw new IllegalArgumentException("Usage: Setup list|plan|validate|apply|prepare-ai|show|verify|initialize-admin|take-admin-secret|recover-admin --config-dir DIR");
            var service = new Installation(Path.of(args[2]));
            System.out.println(switch (args[0]) {
                case "list" -> service.list();
                case "plan", "validate" -> service.plan();
                case "apply" -> service.apply();
                case "prepare-ai" -> { service.verify(); yield AiMaterial.prepare(Path.of(args[2])); }
                case "show" -> service.show();
                case "verify" -> service.verify();
                case "initialize-admin" -> { LocalAdministrator.initialize(Path.of(args[2])); audit("ADMIN_INITIALIZED"); yield "Administrative credential created"; }
                case "take-admin-secret" -> { String secret = LocalAdministrator.takeSecret(Path.of(args[2])); audit("ADMIN_SECRET_DELIVERED"); yield secret; }
                case "recover-admin" -> { LocalAdministrator.recover(Path.of(args[2])); audit("ADMIN_RECOVERY_SUCCESS"); yield "Administrative credential recovered; retrieve the one-time secret"; }
                default -> throw new IllegalArgumentException("Unknown setup command " + args[0]);
            });
        } catch (Exception failure) {
            if (args.length > 0 && (args[0].equals("initialize-admin") || args[0].equals("recover-admin") || args[0].equals("take-admin-secret")))
                audit("ADMIN_SETUP_REJECTED");
            System.err.println("Setup failed: " + failure);
            System.exit(1);
        }
    }

    private static void audit(String code) {
        System.err.println(java.time.Instant.now() + " code=" + code + " Local administration setup decision");
    }
}
