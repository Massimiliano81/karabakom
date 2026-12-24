// SPDX-License-Identifier: Apache-2.0
package org.karabakom.registration;

import com.google.gson.JsonObject;
import com.google.gson.Strictness;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import com.sun.net.httpserver.HttpExchange;
import java.io.IOException;
import java.io.StringReader;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Locale;

/** Strict flat administrative commands with bounded input and no duplicate keys. */
final class AdministrativeCommand {
    private AdministrativeCommand() {}

    static JsonObject parse(HttpExchange exchange) throws IOException {
        return parse(exchange,8192);
    }

    static JsonObject parse(HttpExchange exchange, int limit) throws IOException {
        var types = exchange.getRequestHeaders().get("Content-Type");
        if (types == null || types.size() != 1
                || !types.getFirst().toLowerCase(Locale.ROOT).matches("application/json(?:;[ \\t]*charset=utf-8)?")
                || exchange.getRequestHeaders().containsKey("Content-Encoding")) throw new IllegalArgumentException();
        byte[] bytes = exchange.getRequestBody().readNBytes(limit+1);
        try (var reader = new JsonReader(new StringReader(
                StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString()))) {
            if (bytes.length > limit) throw new IllegalArgumentException();
            reader.setStrictness(Strictness.STRICT);
            reader.beginObject();
            var body = new JsonObject();
            while (reader.hasNext()) {
                String key = reader.nextName();
                if (body.has(key) || !key.matches("[a-zA-Z]{1,32}")) throw new IllegalArgumentException();
                switch (reader.peek()) {
                    case STRING -> body.addProperty(key, reader.nextString());
                    case NUMBER -> {
                        String number = reader.nextString();
                        if (key.equals("confidenceThreshold") && number.length() <= 64)
                            body.addProperty(key,new java.math.BigDecimal(number));
                        else body.addProperty(key,Long.parseLong(number));
                    }
                    case BOOLEAN -> body.addProperty(key, reader.nextBoolean());
                    default -> throw new IllegalArgumentException();
                }
            }
            reader.endObject();
            if (reader.peek() != JsonToken.END_DOCUMENT) throw new IllegalArgumentException();
            return body;
        } catch (IOException | RuntimeException invalid) {
            throw new IllegalArgumentException();
        } finally { Arrays.fill(bytes, (byte) 0); }
    }
}
