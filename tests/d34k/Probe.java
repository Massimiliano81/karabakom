// SPDX-License-Identifier: Apache-2.0
package org.karabakom.registry;

import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Map;
import java.util.stream.Collectors;
import org.karabakom.engine.matching.DeterministicMatching;

/** Offline benchmark using the I fixture builder, current matcher and registry shortlist.
 * Reads one three-target operation at a time. Gold columns never enter the matcher. */
class Probe {
    static void main() throws Exception {
        var index = English.build(Map.of(), false);
        var cases = English.rows("cases.tsv");
        var bean = (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();
        var baseline = new ArrayList<String>();
        try (var out = Files.newBufferedWriter(Path.of("decisions.tsv"))) {
            out.write("pass\ti\tselected\tpool\toutcome\tns\tcpuNs\tbytes\n");
            for (int pass = 0; pass < 3; pass++) {
                for (int i = 0; i < cases.size(); i += 3) {
                    var operation = new ArrayList<DeterministicMatching.Decision>();
                    var op = cases.get(i)[3];
                    long start = System.nanoTime(), cpu = bean.getCurrentThreadCpuTime();
                    long bytes = bean.getCurrentThreadAllocatedBytes(), deadline = start + 30_000_000_000L;
                    for (var row : cases.subList(i, i + 3)) {
                        var trace = new DeterministicMatching.Trace();
                        operation.add(DeterministicMatching.match(index, English.input(row, op, false), deadline, trace));
                        if (trace.evaluationLimited()) throw new IllegalStateException("limited retrieval");
                    }
                    for (int j = 0; j < 3; j++) {
                        var d = operation.get(j);
                        String selected = SemanticCandidates.resolved(d)
                                ? d.proposals().getFirst().concept().substring(English.NS.length()) : "-";
                        String pool = "";
                        if (SemanticCandidates.eligible(d)) {
                            String origin = switch (cases.get(i)[0]) {
                                case "Native" -> "NATIVE";
                                case "REST" -> "OPENAPI";
                                default -> cases.get(i)[0];
                            };
                            var gap = SemanticCandidates.retrieve("fixture", d, operation, index, 10, deadline)
                                    .withOrigin(origin);
                            if (gap.pool().size() > 10 || !SemanticClassification.permitted(gap))
                                throw new IllegalStateException("projection rejected at " + (i + j));
                            pool = gap.pool().stream().map(c -> c.iri().substring(English.NS.length()))
                                    .collect(Collectors.joining(","));
                        }
                        String result = selected + "\t" + pool + "\t" + d.outcome();
                        if (pass == 0) baseline.add(result);
                        else if (!baseline.get(i + j).equals(result)) throw new IllegalStateException("drift");
                        out.write(pass + "\t" + (i + j) + "\t" + result + (j < 2 ? "\t0\t0\t0" :
                                "\t" + (System.nanoTime() - start) + "\t" + (bean.getCurrentThreadCpuTime() - cpu)
                                + "\t" + (bean.getCurrentThreadAllocatedBytes() - bytes)) + "\n");
                    }
                }
            }
        }
    }
}
