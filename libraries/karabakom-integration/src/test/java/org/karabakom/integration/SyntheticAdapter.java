// SPDX-License-Identifier: Apache-2.0
package org.karabakom.integration;

import java.util.List;
import java.util.Set;

/** Qualification-only grammar consisting of a local key and a structural feature. */
final class SyntheticAdapter implements IntegrationAdapter {
    static final Format FORMAT = new Format("fixture", "text/plain", "1");
    public Identity identity() { return new Identity("synthetic", "1"); }
    public Set<Format> formats() { return Set.of(FORMAT); }

    public Result normalize(Format format, String document) {
        if (!formats().contains(format))
            return new Result(null, List.of(new Diagnostic(Severity.UNSUPPORTED, "FORMAT", "source", false)));
        if (document == null || !document.matches("[a-z]{1,32}( (input|extension))?"))
            return new Result(null, List.of(new Diagnostic(Severity.INVALID, "GRAMMAR", "source", false)));
        String key = document.split(" ")[0];
        boolean input = document.endsWith(" input");
        var findings = input ? List.<Diagnostic>of() : List.of(document.endsWith(" extension")
                ? new Diagnostic(Severity.UNSUPPORTED, "EXTENSION", key, false)
                : new Diagnostic(Severity.MISSING, "INPUT", key, false));
        var schema = new TechnicalMetadata.Schema("synthetic", "#/record");
        var op = new TechnicalMetadata.Operation(key, "", input ? List.of(schema) : List.of(), List.of(schema),
                List.of("local"), List.of(), List.of());
        return new Result(new TechnicalMetadata("Fixture", "Technical provider", List.of(op)), findings);
    }
}
