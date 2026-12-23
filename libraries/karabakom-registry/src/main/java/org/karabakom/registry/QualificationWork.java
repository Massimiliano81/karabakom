// SPDX-License-Identifier: Apache-2.0
package org.karabakom.registry;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.Set;
import java.util.UUID;
import org.karabakom.persistence.RegistryJournal;
import org.karabakom.persistence.RegistryJournal.Qualification;

/**
 * Registry outcome for a single receipt. A size failure must keep uncertain delivery
 * private and must never dispatch more work. The caller owns synchronization, authority
 * checks and scheduling after the journal returns.
 */
record QualificationWork(String state, String evidence, boolean schedule) {
    static final int TRIAGE_LIMIT = 131072;
    private static final int PROPOSAL_LIMIT = 1048576;

    static QualificationWork bounded(String state, String evidence, boolean schedule, boolean uncertain) {
        int length = evidence.length();
        if (length <= PROPOSAL_LIMIT && (!state.equals("EXCEPTION_TRIAGE") || length <= TRIAGE_LIMIT))
            return new QualificationWork(state, evidence, schedule);

        var limit = new JsonObject();
        limit.addProperty("diagnostic", "EVIDENCE_LIMIT");
        limit.addProperty("requiredChars", length);
        limit.addProperty("maxChars", length > PROPOSAL_LIMIT ? PROPOSAL_LIMIT : TRIAGE_LIMIT);
        if (uncertain) limit.addProperty("work", "DELIVERY_UNKNOWN");
        return new QualificationWork("EXCEPTION_TRIAGE", limit.toString(), false);
    }

    // Only an initial assessment uses recordQualification. A worker always carries
    // the revision already matched to its pending claim by the registry.
    Qualification write(RegistryJournal journal, UUID receipt, String digest, UUID base, String policy,
            UUID expected, RegistryJournal.OfferingBatch batch, Runnable verify) {
        if (batch != null)
            return journal.recordOfferings(expected, receipt, digest, base, policy, state, evidence, batch, verify);
        return expected == null
                ? journal.recordQualification(receipt, digest, base, policy, state, evidence, verify)
                : journal.advanceQualification(expected, receipt, digest, base, policy, state, evidence, verify);
    }

    static boolean unknownDelivery(String retained) {
        var data = JsonParser.parseString(retained).getAsJsonObject();
        return data.has("work") && Set.of("DISPATCHED", "DELIVERY_UNKNOWN").contains(data.get("work").getAsString());
    }

    static Qualification progress(RegistryJournal journal, Qualification previous, String status, Runnable verify) {
        var data = JsonParser.parseString(previous.evidence()).getAsJsonObject();
        if ("METADATA_RESTRICTED".equals(data.get("work").getAsString())) return previous;
        if (status.equals("INFRASTRUCTURE_FAILURE") && data.get("work").getAsString().equals("DISPATCHED")) {
            data.addProperty("failure", status);
            status = "DELIVERY_UNKNOWN";
        }
        data.addProperty("work", status);
        return journal.advanceQualification(previous.id(), previous.registration(), previous.packetDigest(),
                previous.base(), previous.policy(), "EXCEPTION_TRIAGE", data.toString(), verify);
    }
}
