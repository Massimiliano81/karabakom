// SPDX-License-Identifier: Apache-2.0
package org.karabakom.persistence;

import java.util.HashSet;
import java.util.Set;
import java.util.function.Predicate;
import org.karabakom.engine.matching.VocabularyAccess;
import org.karabakom.engine.matching.CustomerVocabulary;

/** Supplies one store-owned vocabulary read with caller-supplied enterprise authorization. */
public final class MatchingVocabularyAccess implements VocabularyAccess {
    private static final String ENTERPRISE = "urn:karabakom:enterprise:vocabulary:v-";
    private final ImportStorage store;
    private final Predicate<String> permitted;

    /** Bind one store read to the caller's enterprise IRI authorization predicate. */
    public MatchingVocabularyAccess(ImportStorage store, Predicate<String> permitted) {
        this.store = store;
        this.permitted = permitted;
    }

    @Override public Identity visit(Visitor visitor) {
        var identity = store.visitMatchingVocabulary((edition, graph, snapshot) -> {
            if (!edition.startsWith(ENTERPRISE)) {
                visitor.accept(edition, graph, snapshot, CustomerVocabulary.installedScope(edition));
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
