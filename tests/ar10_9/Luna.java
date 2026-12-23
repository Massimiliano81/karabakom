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
 * The workstation policy is read-only. No production worker is attached. */
final class Luna {
    private static final String BASE = "http://luna.valuecube.com:8000/v1";
    private static final String ROW = "custom " + BASE + " qwen4 private dns:192.168.31.91/32 - qwen4 none max_tokens allow=RadixArk/Qwen4-35B-A3B-NVFP4 semantic-v2";

    static void main() throws Exception {
        var source = Path.of(System.getProperty("user.home"),"Karabakom-G1-Policy","grants");
        try (var fixture = new AiFixture(Path.of(".").toAbsolutePath())) {
            System.setProperty("karabakom.ai.grants",source.toString());
            if (!allowed()) throw new SecurityException("Require the pinned private semantic-v2 grant");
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
                try {
                    configure(providers,BASE,admin);
                    var binding = providers.binding().orElseThrow();
                    binding.fence().run();
                    Trial.run(binding.policy(),binding.target(),binding.inference(),() -> {
                        admin.run();
                        binding.fence().run();
                    });
                } finally {
                    var state = providers.execute("usage","",-1,new JsonObject(),admin);
                    var usage = state.getAsJsonObject("usage");
                    usage.addProperty("enabled",false);
                    usage.addProperty("authorized",false);
                    usage.addProperty("scope","");
                    providers.execute("usage-update","",state.get("revision").getAsLong(),usage,admin);
                    assertTrue(providers.binding().isEmpty());
                }
            }
        }
    }

    private static boolean allowed() {
        var file = Path.of(System.getProperty("karabakom.ai.grants"));
        try {
            if (Files.size(file) > 262144 || Files.readAllLines(file).stream().filter(ROW::equals).count() != 1)
                return false;
        } catch (java.io.IOException unavailable) { return false; }
        return AiGrant.read("custom",BASE,"qwen4","private").permitsSemantic();
    }

    // CONFIGURE
}
