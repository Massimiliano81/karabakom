// SPDX-License-Identifier: Apache-2.0
import java.net.URI;
import java.time.Duration;
import org.karabakom.consumer.ConsumerClient;
import org.karabakom.consumer.ConsumerException;
import org.karabakom.consumer.Models.*;

/** Read visible live services and their contracts. Never contact provider endpoints. */
public final class SearchServices {
    public static void main(String[] args) throws InterruptedException {
        var query = Search.builder().composition(setting("KB_COMPOSITION"))
                .capability(setting("KB_CAPABILITY")).build();
        try (var client = ConsumerClient.mcp(URI.create(setting("KB_MCP_URL")),
                () -> setting("KB_TOKEN"), Duration.ofSeconds(10))) {
            var result = client.search(query);
            for (var item : result.compatible()) {
                var detail = client.describe(new DetailInput(Kind.CONTRACT, item.contract()));
                if (!result.snapshot().equals(detail.snapshot()) || !result.composition().equals(detail.composition()))
                    throw new IllegalStateException("Catalog changed. Search again.");
                System.out.println(item.offering() + " visible parameters " + detail.parameters());
            }
            System.out.printf("Compatible %d, conditional %d, rejected %d, truncated %b%n",
                    result.compatible().size(), result.conditional().size(), result.rejected().size(), result.truncated());
        } catch (ConsumerException failure) {
            System.err.println(failure.getMessage());
            System.exit(1);
        }
    }

    private static String setting(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) throw new IllegalArgumentException("Missing " + name);
        return value;
    }
}
