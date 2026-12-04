// SPDX-License-Identifier: Apache-2.0
package org.karabakom.integration;

import com.google.gson.Strictness;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;

import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.events.*;

import java.io.IOException;
import java.io.StringReader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.Map;
import java.util.TreeMap;

/**
 * Reads the bounded JSON data model directly from tokens. YAML object constructors, anchors,
 * explicit tags and document streams do not participate in this profile.
 */
final class OpenApiInput {
    private int nodes;
    private final long deadline = System.nanoTime() + 2_000_000_000L;

    void check() {
        if (Thread.currentThread().isInterrupted() || System.nanoTime() - deadline >= 0)
            throw failure("PROCESSING_CANCELLED");
    }

    private void node(int depth) {
        check();
        if (++nodes > 8192 || depth > 32) throw failure("STRUCTURE_LIMIT");
    }

    Object read(String media, String content) {
        if (content.length() > 65536
                || !StandardCharsets.UTF_8.newEncoder().canEncode(content)
                || content.getBytes(StandardCharsets.UTF_8).length > 65536)
            throw failure("DOCUMENT_LIMIT");
        if (media.equals("application/json")) {
            try (var reader = new JsonReader(new StringReader(content))) {
                reader.setStrictness(Strictness.STRICT);
                reader.setNestingLimit(33);
                Object root = json(reader, 0);
                if (reader.peek() != JsonToken.END_DOCUMENT) throw failure("INVALID_DOCUMENT");
                return root;
            } catch (IOException e) {
                throw failure("INVALID_DOCUMENT");
            }
        }
        var options = new LoaderOptions();
        options.setCodePointLimit(65536);
        options.setNestingDepthLimit(32);
        var events = new Yaml(options).parse(new StringReader(content)).iterator();
        expect(events, Event.ID.StreamStart);
        expect(events, Event.ID.DocumentStart);
        Object root = yaml(events, events.next(), 0);
        expect(events, Event.ID.DocumentEnd);
        expect(events, Event.ID.StreamEnd);
        return root;
    }

    private Object json(JsonReader reader, int depth) throws IOException {
        node(depth);
        return switch (reader.peek()) {
            case BEGIN_OBJECT -> {
                reader.beginObject();
                var map = new TreeMap<String, Object>();
                while (reader.hasNext()) {
                    String key = string(reader.nextName());
                    put(map, key, json(reader, depth + 1));
                }
                reader.endObject();
                yield map;
            }
            case BEGIN_ARRAY -> {
                reader.beginArray();
                var list = new ArrayList<>();
                while (reader.hasNext()) list.add(json(reader, depth + 1));
                reader.endArray();
                yield list;
            }
            case NUMBER -> number(reader.nextString());
            case STRING -> string(reader.nextString());
            case BOOLEAN -> reader.nextBoolean();
            case NULL -> {
                reader.nextNull();
                yield null;
            }
            default -> throw failure("INVALID_DOCUMENT");
        };
    }

    private Object yaml(Iterator<Event> events, Event event, int depth) {
        node(depth);
        if (event instanceof NodeEvent n && n.getAnchor() != null
                || event instanceof CollectionStartEvent c && c.getTag() != null)
            throw failure("UNSAFE_YAML");
        if (event instanceof ScalarEvent s) {
            if (s.getTag() != null) throw failure("UNSAFE_YAML");
            String value = string(s.getValue());
            if (!s.isPlain()) return value;
            if (value.equals("true") || value.equals("false")) return Boolean.valueOf(value);
            if (value.equals("null") || value.isEmpty()) return null;
            if (value.matches("-?(0|[1-9][0-9]*)(\\.[0-9]+)?([eE][+-]?[0-9]+)?"))
                return number(value);
            return value;
        }
        if (event.is(Event.ID.MappingStart)) {
            var map = new TreeMap<String, Object>();
            for (Event key = events.next(); !key.is(Event.ID.MappingEnd); key = events.next()) {
                if (!(key instanceof ScalarEvent s)
                        || s.getTag() != null
                        || s.getAnchor() != null
                        || s.getValue().equals("<<")) throw failure("UNSAFE_YAML");
                put(map, string(s.getValue()), yaml(events, events.next(), depth + 1));
            }
            return map;
        }
        if (event.is(Event.ID.SequenceStart)) {
            var list = new ArrayList<>();
            for (Event item = events.next(); !item.is(Event.ID.SequenceEnd); item = events.next())
                list.add(yaml(events, item, depth + 1));
            return list;
        }
        throw failure("UNSAFE_YAML");
    }

    private static BigDecimal number(String value) {
        if (value.length() > 128) throw failure("NUMBER_LIMIT");
        var result = new BigDecimal(value);
        if (Math.abs((long) result.scale()) > 1024) throw failure("NUMBER_LIMIT");
        return result;
    }

    private static String string(String value) {
        if (value.length() > 4096 || !StandardCharsets.UTF_8.newEncoder().canEncode(value))
            throw failure("STRING_LIMIT");
        return value;
    }

    private static void put(Map<String, Object> map, String key, Object value) {
        if (map.containsKey(key)) throw failure("DUPLICATE_KEY");
        map.put(key, value);
    }

    private static void expect(Iterator<Event> events, Event.ID expected) {
        if (!events.hasNext() || !events.next().is(expected)) throw failure("INVALID_DOCUMENT");
    }

    static Fault failure(String code) {
        return new Fault(code);
    }

    static final class Fault extends IllegalArgumentException {
        private Fault(String code) {
            super(code);
        }
    }
}
