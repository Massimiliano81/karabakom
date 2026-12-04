// SPDX-License-Identifier: Apache-2.0
package org.karabakom.mcp;

import java.util.Collections;
import java.util.Enumeration;
import java.util.HashSet;
import java.util.Locale;
import java.util.regex.Pattern;
import org.eclipse.jetty.util.QuotedStringTokenizer;

/**
 * Determines whether the synchronous MCP transport can send its UTF-8 JSON result.
 * Jetty tokenizes the HTTP list and parameters without splitting quoted values.
 * Each matching range contributes a quality at its own specificity. A zero at
 * the most specific level excludes JSON, even when a broader range permits it.
 * Malformed fields and conflicting qualities for the same matching range are
 * rejected at admission. This decision neither selects a streaming response nor
 * certifies that a client implements every representation required by MCP.
 */
final class JsonAccept {
    private static final QuotedStringTokenizer RANGES = tokenizer(",");
    private static final QuotedStringTokenizer PARTS = tokenizer(";");
    private static final String TOKEN = "[!#$%&'*+.^_`|~a-zA-Z0-9-]++";
    private static final Pattern TYPE = Pattern.compile(TOKEN + "/" + TOKEN);
    private static final Pattern PARAMETER = Pattern.compile("(" + TOKEN + ")=(" + TOKEN
            + "|\"(?:[^\"\\\\]++|\\\\.)*+\")");
    private static final Pattern QUALITY = Pattern.compile("0(?:\\.[0-9]{0,3})?|1(?:\\.0{0,3})?");

    private JsonAccept() {}

    private static QuotedStringTokenizer tokenizer(String delimiter) {
        return QuotedStringTokenizer.builder().delimiters(delimiter).allowEmbeddedQuotes()
                .returnQuotes().ignoreOptionalWhiteSpace().build();
    }

    static boolean permits(Enumeration<String> lines) {
        if (!lines.hasMoreElements()) return true;
        // Two slots per type specificity: bare and matching charset parameter.
        Double[] qualities = new Double[6];
        try {
            var ranges = RANGES.tokenize(String.join(", ", Collections.list(lines)));
            while (ranges.hasNext()) {
                if (!record(ranges.next(), qualities)) return false;
            }
        } catch (IllegalArgumentException malformedQuotes) {
            return false;
        }
        for (int i = qualities.length - 1; i >= 0; i--) {
            if (qualities[i] != null) return qualities[i] > 0;
        }
        return false;
    }

    private static boolean record(String range, Double[] qualities) {
        var parts = PARTS.tokenize(range);
        if (range.startsWith(";") || !parts.hasNext()) return false;
        String type = parts.next().toLowerCase(Locale.ROOT);
        if (!TYPE.matcher(type).matches() || type.startsWith("*/") && !type.equals("*/*")) return false;
        int specificity = switch (type) {
            case "*/*" -> 0;
            case "application/*" -> 2;
            case "application/json" -> 4;
            default -> -1;
        };
        boolean matches = specificity >= 0;
        double quality = 1;
        var names = new HashSet<String>();
        while (parts.hasNext()) {
            var parameter = PARAMETER.matcher(parts.next());
            if (!parameter.matches()) return false;
            String name = parameter.group(1).toLowerCase(Locale.ROOT);
            if (!names.add(name)) return false;
            String value = parameter.group(2);
            if (name.equals("q")) {
                if (!QUALITY.matcher(value).matches()) return false;
                quality = Double.parseDouble(value);
            } else if (name.equals("charset") && "utf-8".equalsIgnoreCase(PARTS.unquote(value))) {
                specificity++;
            } else {
                matches = false;
            }
        }
        if (matches) {
            Double previous = qualities[specificity];
            if (previous != null && previous != quality) return false;
            qualities[specificity] = quality;
        }
        return true;
    }
}
