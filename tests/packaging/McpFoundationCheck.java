// SPDX-License-Identifier: Apache-2.0
import java.nio.file.*;
import org.karabakom.mcp.McpApplication;
import org.karabakom.persistence.Tdb2KnowledgeStore;
import org.karabakom.persistence.RegistrationInbox;
import org.karabakom.setup.Installation;

/** Process fixture for a packaged installation. Initialization uses a fresh native
 * composition. The parent closes stdin to run
 * normal JVM shutdown hooks on Windows and POSIX after the HTTPS checks. */
class McpFoundationCheck {
    /** Initialize the disposable store, or run the packaged main on the supplied arguments. */
    public static void main(String[] args) throws Exception {
        // The parent reads lifecycle markers. Send application logs to the fixture log.
        var signal = System.out;
        System.setOut(System.err);
        if (args.length == 1) {
            var dir = Path.of(args[0]);
            var install = new Installation(dir);
            install.apply();
            try (var store = Tdb2KnowledgeStore.create(install)) { store.current(); }
            return;
        }
        if (args.length == 2 && args[1].equals("open")) {
            try (var store = Tdb2KnowledgeStore.open(new Installation(Path.of(args[0])))) {
                store.current();
            }
            return;
        }
        if (args.length == 5 && args[1].equals("reopen")) {
            try (var store = Tdb2KnowledgeStore.open(new Installation(Path.of(args[0])))) {
                store.current();
                var saved = ((RegistrationInbox) store).retry(args[2], "native", args[3]).orElseThrow();
                if (!saved.id().toString().equals(args[4])) throw new AssertionError("Shutdown changed receipt identity");
            }
            return;
        }
        if (args.length == 4 && args[3].equals("double-exit")) {
            McpApplication.main(java.util.Arrays.copyOf(args, 3));
            signal.println("READY");
            System.in.read();
            Thread.ofPlatform().name("fixture-concurrent-exit").start(() -> System.exit(0));
            System.exit(0);
        }
        if (args.length == 4 && args[3].equals("rest-conflict")) {
            try {
                McpApplication.main(java.util.Arrays.copyOf(args, 3));
                throw new AssertionError("Startup accepted an occupied REST port");
            } catch (java.net.BindException expected) {
                var installation = new Installation(Path.of(args[0]));
                try (var socket = new java.net.ServerSocket(installation.mcpPolicy().port());
                     var reopened = Tdb2KnowledgeStore.open(installation)) {
                    reopened.current();
                }
            }
            signal.println("REST_BIND_CLEANUP_VERIFIED");
            System.in.read();
            return;
        }
        if (args.length == 4 && args[3].equals("conflict")) {
            try {
                McpApplication.main(java.util.Arrays.copyOf(args, 3));
                throw new AssertionError("Startup accepted an occupied MCP port");
            } catch (java.io.IOException expected) {
                if (!expected.getMessage().contains("MCP HTTPS listener")) throw expected;
            }
            // A surviving process must be able to reclaim both the primary port and store.
            try (var socket = new java.net.ServerSocket(Integer.parseInt(args[1]));
                 var store = Tdb2KnowledgeStore.open(new Installation(Path.of(args[0])))) {
                store.current();
            }
            return;
        }
        McpApplication.main(args);
        signal.println("READY");
        // Fixture-only barrier. Avoid attaching a second JVM or exporting thread dumps.
        while (System.in.read() == '?') {
            int rest = 0, mcp = 0;
            for (var trace : Thread.getAllStackTraces().values()) {
                for (var frame : trace) {
                    if (frame.getClassName().equals("org.karabakom.registration.RegistrationHttp")
                            && frame.getMethodName().equals("handle")) {
                        rest++;
                        break;
                    }
                    if (frame.getClassName().equals("org.karabakom.mcp.McpAdmission")
                            && frame.getMethodName().equals("doFilter")) {
                        mcp++;
                        break;
                    }
                }
            }
            signal.println(rest + " " + mcp);
        }
        System.exit(0);
    }
}
