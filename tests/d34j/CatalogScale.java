// SPDX-License-Identifier: Apache-2.0
package org.karabakom.registry;

import java.lang.management.ManagementFactory;
import java.util.*;
import java.util.concurrent.*;
import org.apache.jena.rdf.model.ModelFactory;
import org.apache.jena.vocabulary.*;
import org.karabakom.engine.graph.OntologyGraphView;
import org.karabakom.engine.matching.*;
import static org.karabakom.registry.SemanticClassification.*;
import static org.karabakom.registry.SemanticCandidates.*;

/** Offline cost probe for one gap against a detached synthetic edition. No installation or network access. */
final class CatalogScale {
    private static final com.sun.management.ThreadMXBean THREADS =
            (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();
    private static final com.sun.management.OperatingSystemMXBean OS =
            (com.sun.management.OperatingSystemMXBean) ManagementFactory.getOperatingSystemMXBean();
    private static final MatchingInput INPUT = new MatchingInput(MatchingInput.Category.OUTPUT,
            List.of("operations","query","value"),new TechnicalEvidence("value","","Catalogue status",
            "","record","Parent record","","string","","",Map.of(),List.of(),false,false),true);
    private static final Policy POLICY = new Policy(true,true,false,1,10,30,2048,1);
    private static final Provider MODEL = new Provider(UUID.randomUUID(),1,"sim");

    private static InstalledConceptIndex build(int n) {
        long graphStart = System.nanoTime();
        var model = ModelFactory.createDefaultModel();
        try {
            for (int i=0;i<n;i++) model.createResource("urn:test:key"+i).addProperty(RDF.type,OWL.DatatypeProperty)
                    .addProperty(RDFS.label,"Catalogue status code "+i,"en")
                    .addProperty(RDFS.range,i == 0 ? XSD.xboolean : XSD.xstring);
            long graphBuilt = System.nanoTime();
            var index = new InstalledConceptIndex(visitor -> {
                OntologyGraphView.visit("v1",model,(edition,graph) -> visitor.accept(edition,graph,null,x -> x));
                return new VocabularyAccess.Identity("test",UUID.randomUUID());
            },Long.MAX_VALUE);
            if (n == 100000) System.out.printf(Locale.ROOT,"graphMs=%.3f indexMs=%.3f%n",
                    (graphBuilt-graphStart)/1e6,(System.nanoTime()-graphBuilt)/1e6);
            return index;
        } finally { model.close(); }
    }

    private static long heap() {
        System.gc();
        return ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed();
    }

    private static long qualify(InstalledConceptIndex index) {
        long end = System.nanoTime()+TimeUnit.SECONDS.toNanos(30);
        long matchStart = System.nanoTime();
        var decision = DeterministicMatching.evaluate(index,List.of(INPUT),end).decisions().getFirst();
        if (!eligible(decision)) throw new AssertionError(decision.outcome());
        long start = System.nanoTime();
        var gap = retrieve("binding",decision,List.of(decision),index,10,end);
        long latency = System.nanoTime()-start;
        if (gap.pool().size()!=10 || gap.pool().stream().anyMatch(c -> c.iri().equals("urn:test:key0")))
            throw new AssertionError();
        var answer = classify(List.of(gap),POLICY,MODEL,r -> new Reply("sim","""
                [{"target":"t0","outcome":"MATCH","candidate":"t0c0","explanation":"Status code."}]
                """,true,50,10),end).getFirst();
        long check = System.nanoTime();
        validate(index,decision,answer);
        long done = System.nanoTime();
        if (index.count == 100000 && Thread.currentThread().getName().equals("main"))
            System.out.printf(Locale.ROOT,"matchMs=%.3f retrieveMs=%.3f classifyMs=%.3f validateMs=%.3f%n",
                    (start-matchStart)/1e6,latency/1e6,(check-start-latency)/1e6,(done-check)/1e6);
        return latency;
    }

    private static void run(int n) throws Exception {
        long baseline = heap(), alloc = THREADS.getCurrentThreadAllocatedBytes(), start = System.nanoTime();
        var index = build(n);
        long prep = System.nanoTime()-start, prepBytes = THREADS.getCurrentThreadAllocatedBytes()-alloc;
        if (index.count != n) throw new AssertionError(index.count);
        long retained = heap()-baseline;
        qualify(index);
        long[] times = new long[7];
        alloc = THREADS.getCurrentThreadAllocatedBytes();
        long cpu = OS.getProcessCpuTime();
        start = System.nanoTime();
        for (int i=0;i<times.length;i++) times[i] = qualify(index);
        long wall = System.nanoTime()-start;
        cpu = OS.getProcessCpuTime()-cpu;
        alloc = THREADS.getCurrentThreadAllocatedBytes()-alloc;
        Arrays.sort(times);
        start = System.nanoTime();
        try (var pool = Executors.newFixedThreadPool(4)) {
            var results = pool.invokeAll(Collections.nCopies(4,(Callable<Long>) () -> qualify(index)));
            for (var result : results) result.get();
        }
        System.out.printf(Locale.ROOT,"%d %.2f %d %d %.2f %.2f %.2f %d %.2f %.2f%n",n,prep/1e6,
                prepBytes,retained,times[3]/1e6,times[6]/1e6,wall/7e6,alloc/7,cpu/7e6,(System.nanoTime()-start)/1e6);
    }

    /** Run a warmup followed by five increasing catalog sizes, failing on any incomplete selection. */
    public static void main(String[] args) throws Exception {
        for (int size : new int[]{100,1000,5000,10000,50000,100000}) run(size);
    }
}
