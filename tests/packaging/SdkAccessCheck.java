// SPDX-License-Identifier: Apache-2.0
import java.net.URI;
import java.nio.file.*;
import java.util.UUID;
import java.util.concurrent.*;
import org.karabakom.provider.*;

/** Standalone external-token consumer checking real server decisions against one existing
 * receipt. Synthetic tokens arrive in the environment. Every retry uses a frozen packet. */
class SdkAccessCheck {
    interface Operation { void run() throws Exception; }
    static void denied(int status, Operation action) throws Exception {
        try { action.run(); throw new AssertionError("Expected HTTP "+status); }
        catch (ProviderException denied) { if (denied.status()!=status) throw denied; }
    }
    public static void main(String[] args) throws Exception {
        var config = new ProviderConfiguration(URI.create(args[0]),args[1]);
        var bytes = Files.readAllBytes(Path.of(args[2]));
        var packet = new PreparedRegistration(args[1],"packaged",bytes);
        var id = UUID.fromString(args[3]);
        for (String identity : args[4].split(",")) {
            try (var client = new ProviderClient(config,(old,budget)->System.getenv("SDK_TOKEN_"+identity))) {
                if (identity.equals("OWNER")) {
                    var changed = new PreparedRegistration(args[1],"packaged",
                            (new String(bytes,java.nio.charset.StandardCharsets.UTF_8)+"\n").getBytes(java.nio.charset.StandardCharsets.UTF_8));
                    denied(409,()->client.submit(changed));
                    try (var threads = Executors.newFixedThreadPool(3)) {
                        var calls = java.util.Collections.<Callable<UUID>>nCopies(3,()->client.submit(packet).registrationId());
                        for (var result : threads.invokeAll(calls)) if (!id.equals(result.get())) throw new AssertionError();
                    }
                } else if (identity.equals("CAPACITY")) {
                    denied(507,()->client.submit(new PreparedRegistration(args[1],"overflow",bytes)));
                    if (!id.equals(client.submit(packet).registrationId())) throw new AssertionError("Lost receipt");
                } else {
                    denied(403,()->client.submit(packet));
                    if (identity.equals("FOREIGN")) denied(404,()->client.status(id));
                }
            }
        }
    }
}
