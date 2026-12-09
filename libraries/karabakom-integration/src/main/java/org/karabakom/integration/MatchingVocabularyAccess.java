// SPDX-License-Identifier: Apache-2.0
package org.karabakom.integration;

import java.util.HashSet;
import java.util.Set;
import java.util.function.Predicate;
import org.karabakom.engine.matching.VocabularyAccess;
import org.karabakom.persistence.ImportStorage;

/** Supplies a single store-owned vocabulary read with enterprise scope evaluated in Integration. */
final class MatchingVocabularyAccess implements VocabularyAccess {
    private static final String ENTERPRISE = "urn:karabakom:enterprise:vocabulary:v-";
    private final ImportStorage store;
    private final Predicate<String> permitted;

    MatchingVocabularyAccess(ImportStorage store, Predicate<String> permitted) {
        this.store = store;
        this.permitted = permitted;
    }

    @Override public Identity visit(Visitor visitor) {
        var identity = store.visitMatchingVocabulary((edition, graph, snapshot) -> {
            if (!edition.startsWith(ENTERPRISE)) {
                visitor.accept(edition, graph, snapshot, candidates -> candidates);
                return;
            }
            visitor.accept(edition, graph, snapshot, candidates -> {
                var scope = new HashSet<String>();
                for (String candidate : new java.util.TreeSet<>(candidates))
                    if (permitted.test(candidate)) scope.add(candidate);
                return Set.copyOf(scope);
            });
        });
        return new Identity(identity.composition(), identity.snapshot());
    }
}
