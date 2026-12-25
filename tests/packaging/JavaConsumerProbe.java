// SPDX-License-Identifier: Apache-2.0
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import java.io.InputStreamReader;
import java.net.URI;
import java.time.Duration;
import org.karabakom.consumer.ConsumerClient;
import org.karabakom.consumer.ConsumerException;
import org.karabakom.consumer.Models.*;

/** A disposable external caller. Credentials enter via a private stdin pipe. */
public final class JavaConsumerProbe {
    public static void main(String[] args) throws Exception {
        var gson = new Gson();
        var input = gson.fromJson(new InputStreamReader(System.in, java.nio.charset.StandardCharsets.UTF_8), JsonObject.class);
        var endpoint = URI.create(input.get("url").getAsString());
        var token = input.get("token").getAsString();
        var request = input.get("request");
        var timeout = Duration.ofSeconds(10);
        try (var client = input.get("rest").getAsBoolean()
                ? ConsumerClient.rest(endpoint, () -> token, timeout)
                : ConsumerClient.mcp(endpoint, () -> token, timeout)) {
            Object value = switch (input.get("operation").getAsString()) {
                case "search" -> client.search(gson.fromJson(request, Search.class));
                case "describe" -> client.describe(gson.fromJson(request, DetailInput.class));
                case "concepts" -> client.concepts(gson.fromJson(request, ConceptInput.class));
                default -> throw new IllegalArgumentException();
            };
            System.out.println(gson.toJson(value));
        } catch (ConsumerException failure) {
            System.out.println(gson.toJson(java.util.Map.of("error", failure.code())));
        }
    }
}
