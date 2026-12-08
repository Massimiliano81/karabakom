// SPDX-License-Identifier: Apache-2.0
package org.karabakom.integration;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Immutable acquisition or normalization evidence retained with the original contract bytes. */
public record AcquisitionReceipt(UUID attempt, String client, ContractSource source, String contentFingerprint,
        IntegrationAdapter.Identity adapter, String revision, List<IntegrationAdapter.Diagnostic> diagnostics,
        SecureAcquisition.Acquisition acquisition, Map<String,String> members, Map<String,UUID> acquisitionAttempts,
        boolean originalRetained) {
    public AcquisitionReceipt(UUID attempt, String client, ContractSource source, String contentFingerprint,
            IntegrationAdapter.Identity adapter, String revision, List<IntegrationAdapter.Diagnostic> diagnostics,
            SecureAcquisition.Acquisition acquisition, Map<String,String> members, Map<String,UUID> acquisitionAttempts) {
        this(attempt,client,source,contentFingerprint,adapter,revision,diagnostics,acquisition,members,acquisitionAttempts,false);
    }
    public AcquisitionReceipt(UUID attempt, String client, ContractSource source, String contentFingerprint,
            IntegrationAdapter.Identity adapter, String revision, List<IntegrationAdapter.Diagnostic> diagnostics,
            SecureAcquisition.Acquisition acquisition) {
        this(attempt,client,source,contentFingerprint,adapter,revision,diagnostics,acquisition,null,null);
    }
    public AcquisitionReceipt(UUID attempt, String client, ContractSource source, String contentFingerprint,
            IntegrationAdapter.Identity adapter, String revision, List<IntegrationAdapter.Diagnostic> diagnostics) {
        this(attempt,client,source,contentFingerprint,adapter,revision,diagnostics,null);
    }
    public AcquisitionReceipt {
        diagnostics = List.copyOf(diagnostics);
        members = members == null ? null : java.util.Collections.unmodifiableMap(new java.util.TreeMap<>(members));
        acquisitionAttempts = acquisitionAttempts == null ? null : java.util.Collections.unmodifiableMap(new java.util.TreeMap<>(acquisitionAttempts));
    }
}
