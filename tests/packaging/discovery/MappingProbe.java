// SPDX-License-Identifier: Apache-2.0
package org.karabakom.discovery;

import java.nio.file.*;
import java.time.Instant;
import java.util.*;
import org.karabakom.persistence.*;
import org.karabakom.registry.*;
import org.karabakom.security.ResourceServer;
import org.karabakom.setup.Installation;

/** Read-only observations on a restored, independently approved proposal. Each measurement
 * group reports its first call and two repeated calls in nanoseconds. The process shares
 * no server cache, and its numbers describe only this synthetic installation. */
public class MappingProbe {
    /** Consume the same approved mapping as the packaged HTTPS fixture using a token on stdin. */
    public static void main(String[] args) throws Exception {
        var installation=new Installation(Path.of(args[0]));
        var verifier=ResourceServer.open(Path.of(args[0],"karabakom.yaml"));
        UUID correlation=UUID.randomUUID();
        var caller=verifier.authenticate(new java.io.BufferedReader(new java.io.InputStreamReader(System.in)).readLine(),correlation);
        String prefix="urn:demo:first:", sem="urn:demo:sem:";
        var grants=verifier.discoveryResources(caller,correlation);
        try (var store=Tdb2KnowledgeStore.open(installation);
             var view=((PublishedDescription)store).describe(grants,8192,System.nanoTime()+5_000_000_000L)) {
            var registry=new SemanticRegistry(verifier,store,installation.registrationAssignments());
            var pin=new ContractCompatibility.MappingPin(prefix+"map1",prefix+"context");
            var instant=Instant.now();
            var evaluator=new MappingCompatibility(view.model(),view.model(),grants,Set.of(pin.revision()),sem+"loanInquiry",null,
                    view.composition(),view.snapshot(),key -> registry.approval(caller,key.get(0),key.get(1),view.snapshot(),instant,correlation));
            for (int i=0;i<3;i++) {
                long start=System.nanoTime();
                if (registry.approval(caller,pin.revision(),pin.context(),view.snapshot(),instant,correlation).isEmpty()) throw new AssertionError();
                long review=System.nanoTime();
                if (evaluator.selector(prefix+"left")==null || evaluator.selector(prefix+"right")==null) throw new AssertionError();
                long selectors=System.nanoTime();
                if (evaluator.match(pin,"OUTPUT",sem+"principalDue",sem+"outstandingPrincipal",view.model().getResource(prefix+"value"),
                        prefix+"contract1",null).witness()==null) throw new AssertionError();
                System.out.printf("MAPPING_PROBE sample=%d reviewNs=%d selectorPairNs=%d compatibilityNs=%d%n",
                        i,review-start,selectors-review,System.nanoTime()-selectors);
            }
        }
    }
}
