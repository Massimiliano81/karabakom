// SPDX-License-Identifier: Apache-2.0
package org.karabakom.integration;

import com.google.gson.JsonElement;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.function.Predicate;
import org.karabakom.engine.matching.InstalledConceptIndex;
import org.karabakom.engine.matching.MatchingInput;
import org.karabakom.engine.matching.TechnicalEvidence;
import org.karabakom.persistence.ImportStorage;
import static org.karabakom.integration.SemanticMappingManifest.*;

/** Transitional selector adapter for existing Integration consumers; remove in Batch D. */
public final class DeterministicMatching extends org.karabakom.engine.matching.DeterministicMatching {
    private DeterministicMatching() {}

    /** Match a bounded selector batch after application authorization. */
    public static Evaluation evaluate(ImportStorage store, JsonElement contract, List<Selector> selectors,
            Predicate<String> authorizedEnterpriseIri) {
        Objects.requireNonNull(store);
        Objects.requireNonNull(contract);
        Objects.requireNonNull(authorizedEnterpriseIri);
        var selected=List.copyOf(selectors);
        if (selected.isEmpty() || selected.size()>6 || new HashSet<>(selected).size()!=selected.size())
            throw new IllegalArgumentException("INVALID_MATCH_TARGETS");
        var index=new InstalledConceptIndex(new MatchingVocabularyAccess(store,authorizedEnterpriseIri),
                System.nanoTime()+Duration.ofSeconds(30).toNanos());
        var decisions=new ArrayList<Decision>();
        for (var selector:selected) decisions.add(decide(index,contract,selector,0,new long[1]));
        return new Evaluation(POLICY,index.composition,index.count,decisions);
    }

    static Decision decide(InstalledConceptIndex index,JsonElement contract,Selector selector,long end,long[] retrievalNanos) {
        return decide(index,contract,selector,end,retrievalNanos,null);
    }

    static Decision decide(InstalledConceptIndex index,JsonElement contract,Selector selector,long end,
            long[] retrievalNanos,Trace trace) {
        JsonElement element;
        try { element=MappingTarget.resolve(contract,selector); }
        catch (IllegalArgumentException ex) { return unmatched(selector,"UNSUPPORTED_TARGET"); }
        if (!element.isJsonObject()) return unmatched(selector,"UNSUPPORTED_STRUCTURE");
        return org.karabakom.engine.matching.DeterministicMatching.match(index,
                TechnicalMatchingInput.extract(contract,element.getAsJsonObject(),selector),trace);
    }

    private static Decision unmatched(Selector selector,String reason) {
        return new Decision(identity(selector),Outcome.UNMATCHED,reason,List.of());
    }

    private static MatchingInput identity(Selector selector) {
        return new MatchingInput(MatchingInput.Category.valueOf(selector.target().name()),selector.path(),
                new TechnicalEvidence("","","","","","","","","","",java.util.Map.of(),List.of(),false,false));
    }
}
