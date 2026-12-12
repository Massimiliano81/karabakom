// SPDX-License-Identifier: Apache-2.0
package org.karabakom.integration;

import java.util.Objects;
import java.util.UUID;

/** Pinned configuration and adapter identity for one acquired or supplied technical contract.
 * This value carries no workspace lifecycle or publication authority. */
public record ContractSource(UUID id,String configuration,IntegrationAdapter.Format format,
        IntegrationAdapter.Identity adapter, String acquisitionPolicyDigest) {
    /** Existing supplied-document sources have no outbound acquisition policy identity. */
    public ContractSource(UUID id, String configuration, IntegrationAdapter.Format format,
            IntegrationAdapter.Identity adapter) {
        this(id, configuration, format, adapter, null);
    }
    public ContractSource {
        Objects.requireNonNull(id);
        Objects.requireNonNull(format);
        Objects.requireNonNull(adapter);
        configuration=IntegrationAdapter.token(configuration);
        if (acquisitionPolicyDigest != null && !acquisitionPolicyDigest.matches("[0-9a-f]{64}"))
            throw new IllegalArgumentException("INVALID_ACQUISITION_POLICY_DIGEST");
    }
}
