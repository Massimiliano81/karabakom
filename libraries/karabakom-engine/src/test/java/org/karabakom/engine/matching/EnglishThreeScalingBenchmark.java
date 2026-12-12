// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.matching;

import java.lang.management.ManagementFactory;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import org.apache.jena.rdf.model.Model;
import org.apache.jena.rdf.model.ModelFactory;
import org.apache.jena.vocabulary.OWL;
import org.apache.jena.vocabulary.RDF;
import org.apache.jena.vocabulary.RDFS;
import org.junit.jupiter.api.Test;
import org.karabakom.engine.graph.OntologyGraphView;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Explicitly selected synthetic English-3 scale probe. Each concept has its own active
 * enterprise edition, matching the detached vocabulary boundary. It measures index build
 * and four matching shapes; it does not measure catalog admission or persistent storage. */
class EnglishThreeScalingBenchmark {
    private static volatile Object observed;

    @Test void measuresActiveEnterpriseVocabulary() {
        for (int size : List.of(100, 500, 1000)) measure(size);
    }

    private static void measure(int size) {
        var models = new ArrayList<Model>();
        var iris = new ArrayList<String>();
        var snapshot = UUID.nameUUIDFromBytes(("english-three-" + size).getBytes(java.nio.charset.StandardCharsets.UTF_8));
        try {
            for (int i = 0; i < size; i++) {
                String iri = String.format(Locale.ROOT,"urn:benchmark:concept:%04d",i);
                String label = i == 0 ? "Unique Work Receipt" : i < 3 ? "Shared Work Receipt"
                        : i < size / 10 ? String.format(Locale.ROOT,"Work Receipt Variation %04d",i)
                        : String.format(Locale.ROOT,"Unrelated Concept %04d",i);
                var model = ModelFactory.createDefaultModel();
                model.createResource(iri).addProperty(RDF.type,OWL.Class)
                        .addProperty(RDFS.label,model.createLiteral(label,"en"));
                iris.add(iri);
                models.add(model);
            }
            VocabularyAccess source = visitor -> {
                for (int i = 0; i < size; i++) {
                    String iri = iris.get(i);
                    OntologyGraphView.visit("urn:karabakom:enterprise:vocabulary:v-" + SemanticDigest.digest(iri),
                            models.get(i),(edition,graph) -> visitor.accept(edition,graph,snapshot,
                                    candidates -> Set.of(iri)));
                }
                return new VocabularyAccess.Identity("synthetic-english-three",snapshot);
            };
            long start = System.nanoTime();
            var index = new InstalledConceptIndex(source,System.nanoTime()+120_000_000_000L);
            long buildNs = System.nanoTime()-start;
            assertEquals(size,index.count);
            for (String shape : List.of("relevant","ambiguous","broad","absent")) {
                String title = switch (shape) {
                    case "relevant" -> "Unique Work Receipt";
                    case "ambiguous" -> "Shared Work Receipt";
                    case "broad" -> "Work Receipt";
                    default -> "Unlisted Work Receipt";
                };
                var input = new MatchingInput(MatchingInput.Category.SCHEMA,List.of("schemas",title),
                        new TechnicalEvidence(LexicalNormalization.normalize(title),LexicalNormalization.normalize(title),
                                "","","","","","","","",
                                java.util.Map.of(),List.of(),false,false));
                for (int i = 0; i < 12; i++) observed = decision(index,input);
                var trace = new DeterministicMatching.Trace();
                var baseline = DeterministicMatching.match(index,input,
                        System.nanoTime()+30_000_000_000L,trace);
                var presented = baseline.proposals().stream().map(DeterministicMatching.Proposal::concept)
                        .collect(java.util.stream.Collectors.toSet());
                if (shape.equals("relevant")) assertEquals(Set.of(iris.get(0)),presented);
                if (shape.equals("ambiguous")) assertEquals(Set.of(iris.get(1),iris.get(2)),presented);
                if (shape.equals("absent")) assertEquals(Set.of(),presented);
                if (shape.equals("broad")) assertTrue(trace.retrieved().size() >= size / 10,
                        "broad input must retrieve the related catalog slice");
                assertEquals(shape.equals("absent") ? DeterministicMatching.Outcome.UNMATCHED
                        : DeterministicMatching.Outcome.AMBIGUOUS,baseline.outcome());
                long[] total = new long[120];
                long[] retrieval = new long[120];
                var cpu = (com.sun.management.OperatingSystemMXBean)ManagementFactory.getOperatingSystemMXBean();
                long cpuStart = cpu.getProcessCpuTime();
                long elapsedStart = System.nanoTime();
                for (int i = 0; i < total.length; i++) {
                    long[] retrievalNs = {0};
                    start = System.nanoTime();
                    var result = DeterministicMatching.match(index,input,
                            System.nanoTime()+30_000_000_000L,retrievalNs,null);
                    total[i] = System.nanoTime()-start;
                    retrieval[i] = retrievalNs[0];
                    assertEquals(baseline,result,"matching and evidence must be deterministic");
                    observed = result;
                }
                long wallNs = System.nanoTime()-elapsedStart;
                long cpuNs = cpu.getProcessCpuTime()-cpuStart;
                assertTrue(Arrays.stream(total).allMatch(n -> n < 30_000_000_000L));
                Arrays.sort(total);
                Arrays.sort(retrieval);
                System.out.printf(Locale.ROOT,
                        "CP8_B concepts=%d shape=%s outcome=%s retrieved=%d proposals=%d buildMs=%.3f warmup=12 samples=%d "
                                + "medianMs=%.3f p95Ms=%.3f p99Ms=%.3f maxMs=%.3f "
                                + "retrievalMedianMs=%.3f retrievalP95Ms=%.3f throughputPerSec=%.1f cpuMs=%.3f%n",
                        size,shape,baseline.outcome(),trace.retrieved().size(),baseline.proposals().size(),buildNs/1e6,total.length,
                        (total[59]+total[60])/2e6,total[113]/1e6,total[118]/1e6,total[119]/1e6,
                        (retrieval[59]+retrieval[60])/2e6,retrieval[113]/1e6,
                        total.length/(wallNs/1e9),cpuNs/1e6);
            }
        } finally { models.forEach(Model::close); }
    }

    private static DeterministicMatching.Decision decision(InstalledConceptIndex index,MatchingInput input) {
        return DeterministicMatching.match(index,input,System.nanoTime()+30_000_000_000L,null);
    }
}
