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
                throw new IllegalArgumentException("Usage: Setup list|plan|validate|apply|show|verify --config-dir DIR");
            var service = new Installation(Path.of(args[2]));
            System.out.println(switch (args[0]) {
                case "list" -> service.list();
                case "plan", "validate" -> service.plan();
                case "apply" -> service.apply();
                case "show" -> service.show();
                case "verify" -> service.verify();
                default -> throw new IllegalArgumentException("Unknown setup command " + args[0]);
            });
        } catch (Exception failure) {
            System.err.println("Setup failed: " + failure);
            System.exit(1);
        }
    }
}
