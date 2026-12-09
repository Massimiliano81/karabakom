// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.matching;

import java.util.List;
import java.util.Objects;

/** Neutral identity and detached evidence for one resolved matching target. The path consists
 * of literal segments and carries no traversal behavior. */
public record MatchingInput(Category category, List<String> path, TechnicalEvidence technical,
        boolean scalarOutputProperty) {
    public enum Category { CAPABILITY, PARAMETER, INPUT, OUTPUT, SCHEMA, PROPERTY }

    public MatchingInput {
        Objects.requireNonNull(category);
        path = List.copyOf(path);
        Objects.requireNonNull(technical);
        if (path.size() < 2 || path.size() > 24 || path.stream().anyMatch(
                segment -> segment.isEmpty() || segment.length() > 256
                        || segment.chars().anyMatch(Character::isISOControl)))
            throw new IllegalArgumentException("INVALID_MATCH_TARGET");
        if (scalarOutputProperty && category != Category.OUTPUT)
            throw new IllegalArgumentException("INVALID_MATCH_TARGET");
    }

    public MatchingInput(Category category, List<String> path, TechnicalEvidence technical) {
        this(category, path, technical, false);
    }
}
