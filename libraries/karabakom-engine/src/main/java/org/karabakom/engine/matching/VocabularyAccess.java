// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.matching;

import java.util.Set;
import java.util.UUID;
import org.karabakom.engine.graph.OntologyGraphView;

/** Synchronous, snapshot-consistent vocabulary projection. Graphs are borrowed only during visit. */
@FunctionalInterface
public interface VocabularyAccess {
    /** Detached identity of the installed composition and active vocabulary packet selection. */
    record Identity(String composition, UUID snapshot) {}
    @FunctionalInterface interface Scope {
        /** Select permitted concepts from the edition's detached candidate IRIs. */
        Set<String> select(Set<String> candidates);
    }
    @FunctionalInterface interface Visitor {
        /** The source evaluates the scope synchronously within this borrowed graph visit. */
        void accept(String edition, OntologyGraphView graph, UUID snapshot, Scope scope);
    }
    /** Visit every edition under one source-owned read scope. */
    Identity visit(Visitor visitor);
}
