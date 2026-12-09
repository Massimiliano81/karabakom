// SPDX-License-Identifier: Apache-2.0
package org.karabakom.integration;

import com.google.gson.JsonElement;
import java.util.List;
import org.karabakom.engine.matching.InstalledConceptIndex;
import org.karabakom.engine.matching.MatchingInput;
import org.karabakom.engine.matching.TechnicalEvidence;
import org.karabakom.engine.matching.DeterministicMatching;
import org.karabakom.engine.matching.DeterministicMatching.Decision;
import org.karabakom.engine.matching.DeterministicMatching.Outcome;
import org.karabakom.engine.matching.DeterministicMatching.Trace;
import static org.karabakom.integration.SemanticMappingManifest.*;

/** Resolves protocol selectors and supplies detached input to the neutral Engine matcher. */
final class MatchingSelectorAdapter {
    private MatchingSelectorAdapter() {}

    static Decision decide(InstalledConceptIndex index,JsonElement contract,Selector selector,long end,long[] retrievalNanos) {
        return decide(index,contract,selector,end,retrievalNanos,null);
    }

    static Decision decide(InstalledConceptIndex index,JsonElement contract,Selector selector,long end,
            long[] retrievalNanos,Trace trace) {
        InstalledConceptIndex.check(end);
        JsonElement element;
        try { element=MappingTarget.resolve(contract,selector); }
        catch (IllegalArgumentException ex) { InstalledConceptIndex.check(end); return unmatched(selector,"UNSUPPORTED_TARGET"); }
        if (!element.isJsonObject()) { InstalledConceptIndex.check(end); return unmatched(selector,"UNSUPPORTED_STRUCTURE"); }
        var input=TechnicalMatchingInput.extract(contract,element.getAsJsonObject(),selector);
        return org.karabakom.engine.matching.DeterministicMatching.match(index,input,end,retrievalNanos,trace);
    }

    private static Decision unmatched(Selector selector,String reason) {
        return new Decision(identity(selector),Outcome.UNMATCHED,reason,List.of());
    }

    private static MatchingInput identity(Selector selector) {
        return new MatchingInput(MatchingInput.Category.valueOf(selector.target().name()),selector.path(),
                new TechnicalEvidence("","","","","","","","","","",java.util.Map.of(),List.of(),false,false));
    }
}
