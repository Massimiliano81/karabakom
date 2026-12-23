// SPDX-License-Identifier: Apache-2.0
package org.karabakom.registry;

import java.nio.file.*;
import java.util.*;
import org.karabakom.engine.matching.DeterministicMatching;
import static org.karabakom.registry.SemanticClassification.*;
import static org.karabakom.registry.SemanticCandidates.*;

/** Replays only frozen synthetic operations. Gold is absent. Emit local dictionary codes
 * after validation, never model text. Repeats are fresh experiments outside scoring. */
public final class Trial {
    private Trial() {}

    /** Run serially against a fenced installation. Abort on fixture or authorization drift. */
    public static void run(Policy policy, Provider provider, Inference inference, Runnable fence) throws Exception {
        var index = English.build(Map.of(),false);
        var cases = English.rows("cases.tsv");
        var reference = English.rows("reference.tsv");
        int failures = 0;
        try (var out = Files.newBufferedWriter(Path.of("runs.tsv"))) {
            out.write("pass\treg\tcoreNs\tadapterNs\ttotalNs\tinput\toutput\tstatus\tcap\targ\tresult\n");
            for (int pass = 0; pass < 3; pass++) {
                for (int i = 0; i < cases.size(); i += 3) {
                    if (pass > 0 && i % 126 >= 9) continue;
                    fence.run();
                    var decisions = new ArrayList<DeterministicMatching.Decision>();
                    var gaps = new ArrayList<Gap>();
                    var fields = new String[]{"GAP","GAP","GAP"};
                    var row = cases.get(i);
                    long start = System.nanoTime(), deadline = start + policy.seconds()*1_000_000_000L;
                    for (var item : cases.subList(i,i+3)) {
                        var trace = new DeterministicMatching.Trace();
                        decisions.add(DeterministicMatching.match(index,English.input(item,row[3],false),deadline,trace));
                        if (trace.evaluationLimited()) throw new IllegalStateException();
                    }
                    for (int j = 0; j < 3; j++) {
                        var d = decisions.get(j);
                        var ref = reference.get(i+j);
                        String strong = resolved(d) ? d.proposals().getFirst().concept().substring(English.NS.length()) : "-";
                        if (!strong.equals(ref[2])) throw new IllegalStateException("selection drift");
                        if (resolved(d)) fields[j] = "CORE:"+strong;
                        if (!eligible(d)) continue;
                        var gap = retrieve(""+j,d,decisions,index,policy.shortlist(),deadline).withOrigin(
                                switch (row[0]) { case "Native" -> "NATIVE"; case "REST" -> "OPENAPI"; default -> row[0]; });
                        if (!permitted(gap) || !String.join(",",gap.pool().stream()
                                .map(c -> c.iri().substring(English.NS.length())).toList()).equals(ref[3]))
                            throw new IllegalStateException("pool drift");
                        if (!gap.pool().isEmpty()) gaps.add(gap);
                    }
                    long core = System.nanoTime()-start;
                    long[] stats = {0,-1,-1};
                    String status = "SKIP";
                    if (!gaps.isEmpty()) {
                        try {
                            var evidence = classify(gaps,policy,provider,request -> {
                                long tick = System.nanoTime();
                                try {
                                    var reply = inference.classify(request.withAuthorization(fence));
                                    stats[1] = reply.inputTokens();
                                    stats[2] = reply.outputTokens();
                                    return reply;
                                } finally { stats[0] = System.nanoTime()-tick; }
                            },deadline);
                            status = "OK";
                            for (var proof : evidence) {
                                int j = Integer.parseInt(proof.binding());
                                fields[j] = proof.outcome().name();
                                if (proof.outcome() == Outcome.MATCH) {
                                    validate(index,decisions.get(j),proof);
                                    fields[j] += ":"+proof.selected().iri().substring(English.NS.length());
                                }
                            }
                        } catch (IllegalArgumentException | IllegalStateException failure) {
                            status = System.nanoTime() >= deadline ? "DEADLINE" : stats[1]<0 ? "ERROR" : "INVALID";
                            for (var gap : gaps) fields[Integer.parseInt(gap.binding())] = "REJECT";
                        }
                    }
                    fence.run();
                    out.write(pass+"\t"+row[1]+"\t"+core+"\t"+stats[0]+"\t"+(System.nanoTime()-start)
                            +"\t"+stats[1]+"\t"+stats[2]+"\t"+status+"\t"+String.join("\t",fields)+"\n");
                    out.flush();
                    System.out.println(row[1]+" "+status);
                    failures = status.equals("ERROR") ? failures+1 : 0;
                    if (failures == 3) throw new IllegalStateException("adapter unavailable");
                }
            }
        }
    }
}
