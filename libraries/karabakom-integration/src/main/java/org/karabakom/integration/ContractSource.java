// SPDX-License-Identifier: Apache-2.0
package org.karabakom.integration;

import java.util.Objects;
import java.util.UUID;

/** Pinned configuration and adapter identity for one acquired or supplied technical contract.
 * This value carries no workspace lifecycle or publication authority. */
public record ContractSource(UUID id,String configuration,IntegrationAdapter.Format format,
        IntegrationAdapter.Identity adapter) {
    public ContractSource {
        Objects.requireNonNull(id);
        Objects.requireNonNull(format);
        Objects.requireNonNull(adapter);
        configuration=IntegrationAdapter.token(configuration);
    }
}
