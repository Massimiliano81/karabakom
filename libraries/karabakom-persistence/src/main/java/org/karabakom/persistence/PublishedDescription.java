// SPDX-License-Identifier: Apache-2.0
package org.karabakom.persistence;

import java.util.Set;
import java.util.UUID;
import org.apache.jena.rdf.model.Model;

/** Detached, bounded description of explicitly requested enterprise subjects. One read
 * transaction selects the current head and filters named graphs by its active membership.
 * Values retain their RDF term kinds. Trusted callers control projection and must close
 * the model after evaluation. Historical reference definitions are detached separately for resolving immutable pins. */
public interface PublishedDescription {
    /** Check operational availability immediately before releasing a derived discovery result. */
    default void requireAvailable() {}
    /** One snapshot observation. Closing releases the detached active and reference models. */
    record Description(UUID snapshot, String composition, Model model, Model references,
                       Set<String> withheldPolicyTargets) implements AutoCloseable {
        public Description { withheldPolicyTargets = Set.copyOf(withheldPolicyTargets); }
        /** Backwards-compatible projection without authoritative policy coverage. */
        public Description(UUID snapshot, String composition, Model model) {
            this(snapshot,composition,model,org.apache.jena.rdf.model.ModelFactory.createDefaultModel(),
                    model.listSubjects().toList().stream().filter(r -> r.isURIResource()).map(r -> r.getURI()).collect(java.util.stream.Collectors.toSet()));
        }
        @Override public void close() { try { model.close(); } finally { references.close(); } }
    }

    /** Prepare the installation-owned ontology session before hosting discovery routes.
     * Implementations without a reusable ontology view cannot serve these routes. */
    default void prepareDiscoveryReasoning() { throw new UnsupportedOperationException(); }

    /** Compare two named output classes in the immutable installed ontology. The returned
     * witness concerns the ontology only. Consumers must separately verify citation and
     * contract applicability. The absolute deadline includes admission and matching. */
    org.karabakom.engine.explorer.SemanticMatchResult compareOutputClasses(String offered,String required,long deadlineNanos);

    /** Inspect only the immutable installed ontology. Stores lacking that view fail closed. */
    default org.karabakom.engine.explorer.OntologyLookup.Result concepts(
            org.karabakom.engine.explorer.OntologyLookup.Request request, java.time.Duration budget) {
        throw new UnsupportedOperationException();
    }

    /** Inspect exact subjects within a cooperative deadline and finite triple budget. */
    Description describe(Set<String> subjects, int maximumTriples, long deadlineNanos);
}
