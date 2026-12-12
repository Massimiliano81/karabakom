// SPDX-License-Identifier: Apache-2.0
package org.karabakom.persistence;

import java.util.*;

/** Trusted read-only projection of the current Semantic Registry membership. Readers
 * receive detached facts and one snapshot identity. No model or transaction escapes
 * the store owner. Changes committed after inspection require a fresh read. */
public interface PublishedMembership {
    /** Current committed membership head under a caller's absolute deadline. */
    default UUID currentHead(long deadline) { return publishedFacts(Set.of(),deadline).snapshot(); }
    /** Inspect exact URI relationships within current active membership. The returned
     * facts and snapshot identity come from one backend read transaction. */
    record PublishedFacts(UUID snapshot, String composition, Map<String,Map<String,Set<String>>> subjects) {}

    /** Read selected subjects and their stable revision owners. */
    PublishedFacts publishedFacts(Set<String> subjects);

    /** Discovery read under the caller's absolute deadline. */
    default PublishedFacts publishedFacts(Set<String> subjects,long deadline) {
        if (System.nanoTime()>=deadline) throw new IllegalStateException("DISCOVERY_TIMEOUT");
        var facts = publishedFacts(subjects);
        if (System.nanoTime()>=deadline) throw new IllegalStateException("DISCOVERY_TIMEOUT");
        return facts;
    }
}
