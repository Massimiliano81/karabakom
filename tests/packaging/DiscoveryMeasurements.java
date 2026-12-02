// SPDX-License-Identifier: Apache-2.0
import java.nio.file.*;
import java.util.*;
import org.apache.jena.rdf.model.*;
import org.apache.jena.riot.RDFDataMgr;
import org.karabakom.discovery.ContractCompatibility;
import org.karabakom.persistence.Tdb2KnowledgeStore;
import org.karabakom.runtime.*;
import org.karabakom.setup.*;

/** Reproducible elapsed-time observations on a disposable sector-free installation.
 * The fixture and exact inputs are fixed. The first call and median of five subsequent
 * calls are printed separately. Each ontology comparison opens a fresh bounded session.
 * The lease measurement covers table enumeration only; the HTTPS rehearsal measures
 * the complete path including authentication and publication verification. */
class DiscoveryMeasurements {
    private static volatile Object observed;
    public static void main(String[] args) throws Exception {
        Path directory = Path.of(args[0]);
        Files.createDirectory(directory);
        Files.writeString(directory.resolve("karabakom.yaml"), "karabakom:\n  setup: {version: 1}\n"
                + "  persistence: {version: 1, type: tdb2, directory: db}\n");
        var installation = new Installation(directory);
        installation.apply();
        var model = RDFDataMgr.loadModel(Path.of("libraries/karabakom-engine/src/test/resources/integration/machine-temperature.ttl")
                .toUri().toString());
        String prefix = "urn:fixture:factory:";
        String asset = "https://karabakom.org/karabakom/ontology/asset/";
        var grants = new TreeSet<String>();
        for (var row : model.listStatements().toList()) {
            grants.add(row.getSubject().getURI());
            if (row.getObject().isURIResource() && row.getResource().getURI().startsWith(prefix)) grants.add(row.getResource().getURI());
        }
        try (var store = (Tdb2KnowledgeStore)Tdb2KnowledgeStore.create(installation);
             var runtime = new MemoryRuntimeStore(new RuntimePolicy(true,90,30,16,16,2,2,64,4096,10,60))) {
            var graph = "urn:karabakom:enterprise:assertions:sample";
            // The benchmark commits a single named graph; only its selected subjects enter the projection.
            var snapshot = store.commit(store.current().id(),Map.of(graph,model),Set.of(graph),Set.of()).snapshot();
            var instance = new RuntimeInstance("replica",snapshot.metadata().composition(),prefix+"panel1",
                    Set.of(prefix+"panelOffer1"),Set.of(prefix+"panelBinding1"));
            runtime.register("producer",instance,snapshot.id());
            System.out.printf("java=%s os=%s processors=%d triples=%d subjects=%d leases=1%n",
                    System.getProperty("java.runtime.version"),System.getProperty("os.name"),
                    Runtime.getRuntime().availableProcessors(),model.size(),grants.size());
            measure("active subject projection",() -> {
                try (var facts = store.describe(grants,8192,System.nanoTime()+5_000_000_000L)) { return facts.model().size(); }
            });
            measure("directional ontology comparison",() -> store.compareOutputClasses(asset+"Application",asset+"DigitalAsset",
                    System.nanoTime()+5_000_000_000L).forward());
            var inputs = List.of(new ContractCompatibility.Field(null,prefix+"plantMachineKeys",null,null,null,prefix+"machine"));
            var outputs = List.of(new ContractCompatibility.Field(prefix+"temperatureValue",null,prefix+"sampleTime",
                    "http://www.w3.org/2001/XMLSchema#decimal",prefix+"degreeCelsius",null));
            measure("contract fields",() -> ContractCompatibility.evaluate(model,prefix+"sampleContract1",grants,inputs,outputs));
            measure("one eligible lease table probe",() -> runtime.candidates("producer",instance.asset(),prefix+"panelOffer1",prefix+"panelBinding1").size());
            if (!store.current().equals(snapshot)) throw new AssertionError("Search changed snapshot");
        } finally { model.close(); }
    }

    private static void measure(String name,java.util.function.Supplier<?> work) {
        long[] runs = new long[6];
        for (int i=0;i<runs.length;i++) {
            long start = System.nanoTime();
            observed = work.get();
            runs[i] = System.nanoTime()-start;
        }
        Arrays.sort(runs,1,runs.length);
        System.out.printf("%s firstNs=%d warmMedianNs=%d%n",name,runs[0],runs[3]);
    }
}
