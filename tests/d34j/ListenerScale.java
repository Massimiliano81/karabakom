// SPDX-License-Identifier: Apache-2.0
package org.karabakom.registry;

import java.lang.reflect.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import org.apache.jena.rdf.model.ModelFactory;
import org.apache.jena.vocabulary.*;
import org.karabakom.engine.graph.OntologyGraphView;
import org.karabakom.persistence.*;

/** Two disposable provider installations share a JVM with an independent discovery
 * installation. Only the installed vocabulary visitor gains synthetic terms. */
final class ListenerScale {
    private static Path root;

    private static void register(int count, String origin) throws Exception {
        var test = new RegistryTest();
        test.simulatedDelay = 1500;
        test.directory = Files.createTempDirectory(root,origin);
        var model = ModelFactory.createDefaultModel();
        try {
            for (int i=0;i<count;i++) model.createResource("urn:scale:term"+i)
                    .addProperty(RDF.type,OWL.DatatypeProperty).addProperty(RDFS.label,"Synthetic field "+i,"en")
                    .addProperty(RDFS.range,XSD.xstring);
            var visits = new java.util.concurrent.atomic.AtomicInteger();
            var reads = new java.util.concurrent.ConcurrentLinkedQueue<Long>();
            test.syntheticCatalog = (security,storage,owners) -> {
                var store = (Tdb2KnowledgeStore)storage;
                var imports = (ImportStorage)Proxy.newProxyInstance(ImportStorage.class.getClassLoader(),
                        new Class<?>[]{ImportStorage.class}, (proxy,method,args) -> {
                    long started = System.nanoTime();
                    Object result;
                    try { result = method.invoke(store,args); }
                    catch (InvocationTargetException failure) { throw failure.getCause(); }
                    if (method.getName().equals("visitMatchingVocabulary")) {
                        long read = System.nanoTime();
                        visits.incrementAndGet();
                        var visitor = (ImportStorage.VocabularyVisitor)args[0];
                        var running = new java.util.concurrent.atomic.AtomicBoolean(true);
                        try (var monitor = Executors.newSingleThreadExecutor()) {
                            var reader = monitor.submit(() -> {
                                while (running.get()) {
                                    long start = System.nanoTime();
                                    store.current();
                                    reads.add(System.nanoTime()-start);
                                    Thread.sleep(25);
                                }
                                return null;
                            });
                            try {
                                OntologyGraphView.visit("urn:scale:edition",model,(edition,graph) ->
                                        visitor.accept(edition,graph,null));
                            } finally { running.set(false); }
                            reader.get();
                        }
                        long done = System.nanoTime();
                        String trace = StackWalker.getInstance().walk(frames -> frames
                                .filter(f -> f.getClassName().startsWith("org.karabakom.registry."))
                                .limit(7).map(StackWalker.StackFrame::getMethodName)
                                .collect(java.util.stream.Collectors.joining("/")));
                        System.out.printf(Locale.ROOT,"VISIT %s %d baseMs=%.2f addedMs=%.2f %s%n",
                                origin,count,(read-started)/1e6,(done-read)/1e6,trace);
                    }
                    return result;
                });
                return new SemanticRegistry(security,store,store,store,imports,store,owners);
            };
            test.assistedRegistrationRestart(origin);
            var sorted = reads.stream().sorted().toList();
            System.out.printf(Locale.ROOT,"HEAD %s %d n=%d medianMs=%.3f p95Ms=%.3f maxMs=%.3f%n",origin,
                    count,reads.size(),sorted.get(reads.size()/2)/1e6,
                    sorted.get((int)Math.ceil(reads.size()*.95)-1)/1e6,sorted.getLast()/1e6);
            if (visits.get() < 2) throw new AssertionError("Synthetic vocabulary missing");
            System.out.printf("CATALOG %d %s visits=%d%n",count,origin,visits.get());
        } finally { model.close(); }
    }

    private static void sample(Map<String,Runnable> probes, int count) {
        var measurements = new TreeMap<String,List<Long>>();
        probes.keySet().forEach(name -> measurements.put(name,new ArrayList<>()));
        var times = measurements.get("search");
        long start = System.nanoTime();
        try (var pool = Executors.newFixedThreadPool(2)) {
            var tasks = new ArrayList<Future<Void>>();
            if (count > 0) for (String origin : List.of("MCP","A2A"))
                tasks.add(pool.submit(() -> { register(count,origin); return null; }));
            do {
                for (var item : measurements.entrySet()) {
                    long before = System.nanoTime();
                    probes.get(item.getKey()).run();
                    item.getValue().add(System.nanoTime()-before);
                }
                Thread.sleep(25);
            } while (times.size() < 20 || tasks.stream().anyMatch(task -> !task.isDone()));
            for (var task : tasks) task.get();
            measurements.forEach((name,values) -> {
                values.sort(null);
                System.out.printf(Locale.ROOT,"PROBE %d %s n=%d medianMs=%.2f p95Ms=%.2f maxMs=%.2f%n",
                        count,name,values.size(),values.get(values.size()/2)/1e6,
                        values.get((int)Math.ceil(values.size()*.95)-1)/1e6,values.getLast()/1e6);
            });
            System.out.printf(Locale.ROOT,"LOAD %d wallMs=%.1f searches=%d medianMs=%.2f p95Ms=%.2f%n",
                    count,(System.nanoTime()-start)/1e6,times.size(),times.get(times.size()/2)/1e6,
                    times.get((int)Math.ceil(times.size()*.95)-1)/1e6);
        } catch (Exception failure) { throw new IllegalStateException(failure); }
    }

    /** Supply a fresh writable output directory and optionally one catalog size. Original ontology files remain untouched. */
    public static void main(String[] args) throws Exception {
        root = Path.of(args[0]);
        RegistryTest.createSharedTestKey();
        var fixture = new RegistryTest();
        fixture.directory = Files.createTempDirectory(root,"search");
        org.karabakom.registration.AdministrativeHttpTest.withAdministrativeLoad(root,admin -> {
            fixture.discoveryLoad = lookup -> {
                var operations = new TreeMap<>(lookup);
                operations.putAll(admin);
                for (int size : args.length == 1 ? new int[]{0,1000,5000,10000,50000,99000}
                        : new int[]{0,Integer.parseInt(args[1])}) sample(operations,size);
            };
            try { fixture.externalProductionPublicationAndDiscovery("A2A"); }
            catch (Exception failure) { throw new IllegalStateException(failure); }
        });
    }
}
