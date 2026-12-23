// SPDX-License-Identifier: Apache-2.0
import java.lang.management.ManagementFactory;
import java.nio.file.*;
import java.util.*;
import org.apache.jena.rdf.model.*;
import org.apache.jena.riot.RDFDataMgr;
import org.apache.jena.vocabulary.*;
import org.karabakom.engine.graph.OntologyGraphView;
import org.karabakom.engine.matching.*;

/** Offline detached postings probe. Aggregate results only. */
class Scale {
    static final String NS = "urn:scale:";
    static final com.sun.management.ThreadMXBean CPU =
            (com.sun.management.ThreadMXBean)ManagementFactory.getThreadMXBean();
    static long used() {
        System.gc();
        return ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed();
    }
    static void populate(Model model, int n) {
        String[] attributes = "balance quantity rate value duration status cost price amount weight".split(" ");
        String[] qualifiers = "current projected minimum maximum net gross previous estimated approved reported".split(" ");
        for (int i=0;i<n;i++) {
            var parent = model.createResource(NS+"group"+i/100);
            String label = qualifiers[i/10%10]+" "+attributes[i%10]+" product"+i/100;
            model.createResource(NS+i).addProperty(RDF.type,OWL.DatatypeProperty)
                .addProperty(RDFS.label,label,"en").addProperty(RDFS.domain,parent)
                .addProperty(RDFS.range,XSD.decimal);
        }
    }
    static void probe(String name, int n, String sources) throws Exception {
        var model = ModelFactory.createDefaultModel();
        try {
            long start = System.nanoTime();
            if (n>0) populate(model,n);
            else for (String part : sources.split(" ")) {
                var root = Path.of("../../../ontology/karabakom-ontology"+(part.equals("native")?"":"-"+part),
                    "src/main/resources",part.equals("native")?"ontologies":"external");
                try(var files = Files.walk(root)) {
                    for(var file : files.sorted().toList()) if (file.toString().matches(".*[.](ttl|rdf)"))
                        RDFDataMgr.read(model,file.toUri().toString());
                }
            }
            long parse = System.nanoTime()-start;
            long base = used();
            long cpu = CPU.getCurrentThreadCpuTime(), alloc = CPU.getCurrentThreadAllocatedBytes();
            start = System.nanoTime();
            var index = new InstalledConceptIndex(visitor -> {
                OntologyGraphView.visit(NS+"catalog",model,(e,g) -> visitor.accept(e,g,null,s -> s));
                return new VocabularyAccess.Identity("scale",null);
            },System.nanoTime()+180_000_000_000L);
            long build = System.nanoTime()-start;
            System.out.printf("%s,%d,%d,%d,%d,%d,%d,%d%n",name,model.size(),index.count,parse,build,
                CPU.getCurrentThreadCpuTime()-cpu,CPU.getCurrentThreadAllocatedBytes()-alloc,used()-base);
            if(n>0 && index.count!=n) throw new IllegalStateException("term count");
            for (String token : n>0 ? List.of("balance","product0","current balance product0") :
                    List.of("identifier","order","account","policy","equipment")) {
                long[] times = new long[101];
                int size=0, hit=0;
                long first=0;
                cpu = CPU.getCurrentThreadCpuTime();
                alloc = CPU.getCurrentThreadAllocatedBytes();
                for(int j=-1;j<101;j++) {
                    start = System.nanoTime();
                    var pool = index.lookup(token);
                    var ranked = pool.stream().sorted(Comparator
                        .comparing((InstalledConceptIndex.Term t)->!t.domains().contains("urn:scale:group0"))
                        .thenComparing(InstalledConceptIndex.Term::concept)).limit(10).toList();
                    long elapsed = System.nanoTime()-start;
                    if(j<0) first=elapsed;
                    else times[j]=elapsed;
                    size=pool.size();
                    hit=ranked.stream().anyMatch(t->t.concept().equals(NS+"0")) ? 1:0;
                }
                Arrays.sort(times);
                System.err.printf("Q,%s,%s,%d,%d,%d,%d,%d,%d,%d,%d%n",name,token,size,hit,first,
                    times[50],times[95],times[100],CPU.getCurrentThreadCpuTime()-cpu,
                    CPU.getCurrentThreadAllocatedBytes()-alloc);
            }
        } finally { model.close(); }
    }
    /** Run independent synthetic and source unions without installed state. */
    public static void main(String[] args) throws Exception {
        System.out.println("case,triples,terms,loadNs,indexNs,cpuNs,allocatedBytes,heapDelta");
        for (int n : new int[]{200,1000,5000,10000,50000,100000}) probe(""+n,n,"");
        for (String sources : List.of("native","native omg","fibo","native omg fibo bian",
                "native omg fibo insurance","native iof bfo saref ssn",
                "native omg fibo bian insurance iof bfo saref ssn"))
            probe(sources,0,sources);
    }
}
