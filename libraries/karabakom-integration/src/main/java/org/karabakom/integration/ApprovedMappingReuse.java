// SPDX-License-Identifier: Apache-2.0
package org.karabakom.integration;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import org.karabakom.integration.SemanticMappingManifest.Selector;
import org.karabakom.security.ResourceServer.Operation;
import org.karabakom.security.ResourceServer.Principal;

/** Checks whether a private technical target is addressable by the installed governance profile.
 * The current review jurisdiction addresses registered semantic endpoints. No governed endpoint
 * binds a private draft selector, so private candidate history cannot supply an approval witness. */
public final class ApprovedMappingReuse {
    private ApprovedMappingReuse() {}

    /** Results possible before a governed private-to-published endpoint binding exists. */
    public enum Outcome { NO_GOVERNED_TECHNICAL_BINDING, UNSUPPORTED_TARGET }

    /** Source-local evidence of eligibility at this lookup. Contains no historical source identities. */
    public record Assessment(UUID source, String artifact, String contentFingerprint, Selector selector,
            Outcome outcome, String reason) {}

    /** Inspect one to six distinct targets on an immutable source revision. Current source and
     * concept grants are required. No historical private workspace or published graph is searched. */
    public static List<Assessment> lookup(ImportWorkspace workspace, Principal actor, UUID source,
            String artifact, List<Selector> selectors) {
        var grant = workspace.owner(actor, Operation.IMPORT_READ, source);
        grant.get();
        workspace.requireConceptRead(actor);
        if (selectors.isEmpty() || selectors.size() > 6) throw new IllegalArgumentException("MATCH_TARGET_LIMIT");
        var selected = List.copyOf(selectors);
        if (new HashSet<>(selected).size() != selected.size()) throw new IllegalArgumentException("DUPLICATE_TARGET");
        var draft = workspace.read(actor, source, artifact);
        String inventory = draft.result().candidate().contractJson();
        var contract = inventory == null ? null : JsonParser.parseString(inventory);
        var assessments = new ArrayList<Assessment>();
        for (var selector : selected) {
            String reason = technicalProblem(draft, contract, selector);
            if (reason == null) {
                assessments.add(new Assessment(source, draft.revision(), draft.contentFingerprint(), selector,
                        Outcome.NO_GOVERNED_TECHNICAL_BINDING, "REGISTERED_ENDPOINT_BINDING_REQUIRED"));
            } else {
                assessments.add(new Assessment(source, draft.revision(), draft.contentFingerprint(), selector,
                        Outcome.UNSUPPORTED_TARGET, reason));
            }
        }
        grant.get();
        workspace.requireConceptRead(actor);
        return List.copyOf(assessments);
    }

    private static String technicalProblem(ImportWorkspace.Draft draft, JsonElement contract, Selector selector) {
        if (contract == null) return "UNSUPPORTED_INVENTORY";
        var path = selector.path();
        if (path.size() >= 4 && path.getFirst().equals("operations") && path.get(2).equals("parameters")
                && draft.result().diagnostics().stream().anyMatch(d -> d.code().equals("DUPLICATE_PARAMETER")
                        && path.get(1).equals(d.pointer()))) return "AMBIGUOUS_SELECTOR";
        try {
            return MappingTarget.resolve(contract, selector).isJsonObject() ? null : "UNSUPPORTED_STRUCTURE";
        } catch (IllegalArgumentException ex) {
            return "UNSUPPORTED_TARGET";
        }
    }
}
