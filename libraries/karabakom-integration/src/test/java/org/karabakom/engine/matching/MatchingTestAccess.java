// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.matching;

import java.util.ArrayList;
import java.util.List;
import org.karabakom.engine.matching.InstalledConceptIndex.Term;

/** Test-scope bridge for synthetic comparison fixtures without public classifier internals. */
public final class MatchingTestAccess {
    private MatchingTestAccess() {}

    public static boolean saturated(InstalledConceptIndex index,String token) {
        return index.saturated(token);
    }

    public static DeterministicMatching.Decision classify(InstalledConceptIndex index, MatchingInput input,
            List<Term> terms, long deadline) {
        var ranked=new ArrayList<DeterministicMatching.Evaluated>();
        for (var term:terms) {
            var proposal=MatchingEvidence.evaluate(index,input.technical(),term,
                    input.technical().references().contains(SemanticDigest.digest(term.concept())));
            if (proposal==null) throw new AssertionError("Expected synthetic proposal");
            ranked.add(new DeterministicMatching.Evaluated(term,proposal));
        }
        return DeterministicMatching.classify(input,ranked,new ArrayList<>(),false,false,deadline);
    }
}
