// SPDX-License-Identifier: Apache-2.0
package org.karabakom.registry;

import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import org.karabakom.engine.matching.*;
import static org.karabakom.registry.SemanticClassification.*;
import static org.karabakom.registry.SemanticCandidates.*;

/** Projects synthetic inputs through the registry for the isolated transport fixture. */
public final class SyntheticProjection {
    private SyntheticProjection() {}

    /** Return the actual B request with local-only canaries for the recording gateway. */
    public static Request request(String name) {
        var input = new MatchingInput(MatchingInput.Category.PARAMETER,
                List.of("operations","hiddenOperation",name),new TechnicalEvidence(name,"","Item name","","record",
                "hiddenParent","","string","","",Map.of(),List.of(),false,false),false);
        var gap = new Gap("hiddenBinding",input,"Look up a collection record",List.of("hiddenSibling"),
                List.of(new Candidate("urn:hiddenCandidate","urn:karabakom:graph:ontology:hiddenEdition","item key","Identifier of one artifact")),"MCP");
        var captured = new AtomicReference<Request>();
        classify(List.of(gap),new Policy(true,true,false,1,10,20,512,1),
                new Provider(UUID.randomUUID(),2,"test"),request -> {
                    captured.set(request.withAuthorization(() -> {}));
                    return new Reply("test","""
                            [{"target":"t0","outcome":"MATCH","confidence":0.99,"candidate":"t0c0","explanation":"Identifier."}]""",
                            true,50,10);
                },System.nanoTime()+20_000_000_000L);
        return Objects.requireNonNull(captured.get());
    }
}
