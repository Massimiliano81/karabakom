// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.matching;

import java.util.List;
import java.util.Objects;

/** Neutral identity and detached evidence for one resolved matching target. The path consists
 * of literal segments and carries no traversal behavior. */
public record MatchingInput(Category category, List<String> path, TechnicalEvidence technical) {
    public enum Category { CAPABILITY, PARAMETER, INPUT, OUTPUT, SCHEMA, PROPERTY }

    public MatchingInput {
        Objects.requireNonNull(category);
        path = List.copyOf(path);
        Objects.requireNonNull(technical);
    }
}
