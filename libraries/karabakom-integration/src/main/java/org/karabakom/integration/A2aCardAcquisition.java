// SPDX-License-Identifier: Apache-2.0
package org.karabakom.integration;

import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.karabakom.security.ResourceServer.Principal;

/** Acquires one authorized public card and admits only its receipt-verified private revision. */
public final class A2aCardAcquisition {
    private final SecureAcquisition acquisition;
    private final ImportWorkspace workspace;

    /** Reuse the installation's existing secure GET and owner-scoped workspace. */
    public A2aCardAcquisition(SecureAcquisition acquisition, ImportWorkspace workspace) {
        this.acquisition = Objects.requireNonNull(acquisition);
        this.workspace = Objects.requireNonNull(workspace);
    }

    /** Fetch the configured card location once; no advertised URL is followed. */
    public ImportWorkspace.Draft acquire(Principal owner, ImportWorkspace.Source source, String expected, UUID attempt) {
        if (!A2aCardAdapter.FORMAT.equals(source.format())
                || !new A2aCardAdapter().identity().equals(source.adapter()))
            throw new IllegalArgumentException("UNSUPPORTED_FORMAT");
        UUID receipt = UUID.randomUUID();
        var card = acquisition.fetch(owner, source.id(), receipt);
        if (!"application/json".equals(card.evidence().media()))
            throw new IllegalStateException("ENCODING_DENIED");
        return workspace.submitAcquired(owner, source, expected, attempt, "card",
                Map.of("card", receipt), Map.of("card", card));
    }
}
