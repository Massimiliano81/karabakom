// SPDX-License-Identifier: Apache-2.0
package org.karabakom.integration;

/** Immutable normalized contract revision with its source, content fingerprint, adapter
 * identity and recording time. The revision is evidence, not publication authority. */
public record ContractRevision(ContractSource source,String revision,String contentFingerprint,
        IntegrationAdapter.Identity adapter,String recorded,IntegrationAdapter.Result result) {}
