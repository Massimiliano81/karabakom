// SPDX-License-Identifier: Apache-2.0
package org.karabakom.runtime;

import java.util.*;
import java.util.stream.Stream;

/** Provider-selected immutable revision pins for a single replica. Only the authenticated
 * service assigns the provider key. No address, token, caller timestamp or routing
 * directive belongs in the runtime description. */
public record RuntimeInstance(String instanceId, String composition, String asset, Set<String> offerings,
        Set<String> bindings) {
    /** Copy references and reject identifiers outside the accepted semantic registration grammar. */
    public RuntimeInstance {
        if (instanceId == null || !instanceId.matches("[A-Za-z0-9_-]{1,128}"))
            throw new IllegalArgumentException("INVALID_INSTANCE");
        if (composition == null || !composition.matches("[0-9a-f]{64}"))
            throw new IllegalArgumentException("COMPOSITION_MISMATCH");
        offerings = Set.copyOf(offerings);
        bindings = Set.copyOf(bindings);
        if (Stream.concat(Stream.of(asset),Stream.concat(offerings.stream(),bindings.stream()))
                .anyMatch(id -> id == null || id.length() > 512 || !id.matches("urn:[a-z0-9][a-z0-9-]{0,30}[a-z0-9]:(?:[A-Za-z0-9_-]+:)*[A-Za-z0-9_-]+")))
            throw new IllegalArgumentException("INVALID_REFERENCE");
    }

    /** All requested revision identities requiring administrative ownership. */
    public Set<String> revisions() {
        var result = new HashSet<>(offerings);
        result.addAll(bindings);
        result.add(asset);
        return Set.copyOf(result);
    }
}
