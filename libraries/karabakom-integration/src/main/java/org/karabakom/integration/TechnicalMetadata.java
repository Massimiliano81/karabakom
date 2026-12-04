// SPDX-License-Identifier: Apache-2.0
package org.karabakom.integration;

import java.util.List;

/** Sanitized technical observations in source order. Descriptions are inert text.
 * Schema and binding identifiers are citations only. Missing fields are recorded
 * by adapter diagnostics. No member represents an enterprise concept or grant. */
public record TechnicalMetadata(String description, String providerDescription, List<Operation> operations,
                                String contractJson) {
    /** Construct a citation-only draft compatible with the original workspace format. */
    public TechnicalMetadata(String description, String providerDescription, List<Operation> operations) {
        this(description, providerDescription, operations, null);
    }
    public TechnicalMetadata {
        if (contractJson != null && contractJson.length() > 131072)
            throw new IllegalArgumentException("Invalid contract size");
        description = description(description);
        providerDescription = description(providerDescription);
        operations = List.copyOf(operations);
        if (operations.size() > 128 || operations.stream().map(Operation::key).distinct().count() != operations.size())
            throw new IllegalArgumentException("Invalid operation inventory");
    }

    /** A source-local schema citation with independently identified dialect. */
    public record Schema(String dialect, String reference) {
        public Schema { dialect = IntegrationAdapter.token(dialect); reference = IntegrationAdapter.token(reference); }
    }

    /** Source-local operation evidence. Bindings, schemes and extensions contain
     * only structural names. Ordered schema alternatives retain source ordering. */
    public record Operation(String key, String description, List<Schema> inputs, List<Schema> outputs,
                            List<String> bindings, List<String> securitySchemes, List<String> extensions) {
        public Operation {
            key = IntegrationAdapter.token(key);
            description = TechnicalMetadata.description(description);
            inputs = bounded(inputs); outputs = bounded(outputs);
            bindings = identifiers(bindings); securitySchemes = identifiers(securitySchemes);
            extensions = identifiers(extensions);
        }
    }

    private static String description(String value) {
        if (value == null || value.length() > 512 || value.chars().anyMatch(Character::isISOControl))
            throw new IllegalArgumentException("Invalid technical description");
        return value;
    }

    private static <T> List<T> bounded(List<T> values) {
        if (values.size() > 32) throw new IllegalArgumentException("Excessive metadata");
        return List.copyOf(values);
    }

    private static List<String> identifiers(List<String> values) {
        return bounded(values).stream().map(IntegrationAdapter::token).toList();
    }
}
