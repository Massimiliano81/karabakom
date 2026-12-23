// SPDX-License-Identifier: Apache-2.0
package org.karabakom.registration;

import com.google.gson.JsonObject;
import java.nio.file.*;
import java.util.UUID;
import org.karabakom.persistence.Tdb2KnowledgeStore;
import org.karabakom.registry.Trial;
import org.karabakom.setup.Installation;
import static org.junit.jupiter.api.Assertions.*;

/** Owns one disposable installation and exercises the same administrative commands as AiTlsTest.
 * The pinned grant is local to this process. No production worker is attached. */
final class Luna {
    private static final String BASE = "http://luna.valuecube.com:8000/v1";
    private static final String ROW = "custom " + BASE + " qwen4 private dns:192.168.31.91/32 - qwen4 none max_tokens allow=RadixArk/Qwen4-35B-A3B-NVFP4";

    static void main() throws Exception {
        var source = Path.of(System.getProperty("user.home"),"Karabakom-G1-Policy","grants");
        assertEquals(1,Files.readAllLines(source).stream().filter(ROW::equals).count());
        try (var fixture = new AiFixture(Path.of(".").toAbsolutePath())) {
            var file = fixture.keys.resolve("grants");
            System.setProperty("karabakom.ai.grants",file.toString());
            Files.writeString(file,ROW);
            assertFalse(allowed());
            Files.writeString(fixture.installation.resolve("karabakom.yaml"), """
                    karabakom:
                      setup: {version: 1}
                      persistence: {version: 1, type: tdb2, directory: db}
                    """);
            var installation = new Installation(fixture.installation);
            installation.apply();
            Tdb2KnowledgeStore.create(installation).close();
            try (var owner = Tdb2KnowledgeStore.openOwned(installation);
                 var providers = new AiProviders(owner,fixture.installation)) {
                Runnable admin = () -> { if (!allowed()) throw new SecurityException(); };
                assertTrue(providers.binding().isEmpty());
                Files.writeString(file,ROW+" semantic-v2");
                try {
                    configure(providers,BASE,admin);
                    var binding = providers.binding().orElseThrow();
                    binding.fence().run();
                    Trial.run(binding.policy(),binding.target(),binding.inference(),binding.fence());
                } finally {
                    var state = providers.execute("usage","",-1,new JsonObject(),admin);
                    var usage = state.getAsJsonObject("usage");
                    usage.addProperty("enabled",false);
                    usage.addProperty("authorized",false);
                    usage.addProperty("scope","");
                    providers.execute("usage-update","",state.get("revision").getAsLong(),usage,admin);
                    assertTrue(providers.binding().isEmpty());
                }
            } finally {
                Files.writeString(file,ROW);
                assertFalse(allowed());
                assertEquals(1,Files.readAllLines(source).stream().filter(ROW::equals).count());
                System.out.println("Diagnostic scope restored");
            }
        }
    }

    private static boolean allowed() {
        return AiGrant.read("custom",BASE,"qwen4","private").permitsSemantic();
    }

    // CONFIGURE
}
