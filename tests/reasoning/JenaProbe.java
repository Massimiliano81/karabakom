// SPDX-License-Identifier: Apache-2.0
import java.nio.file.*;
import java.util.*;
import org.apache.jena.rdf.model.*;
import org.apache.jena.reasoner.*;
import org.apache.jena.riot.RDFDataMgr;
import org.apache.jena.vocabulary.*;

/**
 * Times RDF-native rule binding, preparation and ground probes on a detached local model.
 * The manifest admits catalog documents and configured assertion resources. Each process
 * owns its inference view and closes it after the run. Validation is Jena rule validation,
 * and prepare time does not represent complete OWL classification. No deductions are stored.
 */
class JenaProbe {
    static long clock = System.nanoTime();
    static void phase(String name) {
        long next = System.nanoTime();
        System.out.printf("phase\t%s\t%.3f%n",name,(next-clock)/1e6);
        clock=next;
    }
    /** Evaluates a selected scope and prints observations before potentially expensive validation. */
    public static void main(String[] args) throws Exception {
        Path work=Path.of(args[0]), resources=Path.of(args[1]);
        String scope=args[2];
        if (!Set.of("ontology","semantic","fixture","fixtureRestricted","fixtureConflict").contains(scope))
            throw new IllegalArgumentException("Unknown assessment scope " + scope);
        Model base=ModelFactory.createDefaultModel();
        if (scope.startsWith("fixture")) {
            RDFDataMgr.read(base,work.resolve("schema.ttl").toUri().toString());
            RDFDataMgr.read(base,work.resolve(scope+".ttl").toUri().toString());
        } else {
            for (String line : Files.readAllLines(work.resolve("documents.tsv"))) {
                String[] f=line.split("\t");
                if (f[1].equals("ONTOLOGY") || scope.equals("semantic") && f[1].equals("ASSERTIONS"))
                    RDFDataMgr.read(base,resources.resolve(f[3]).toUri().toString());
            }
        }
        Model fixtureCopy=scope.startsWith("fixture") ? ModelFactory.createDefaultModel().add(base) : null;
        long size=base.size();
        System.out.println("base\t"+size);
        phase("parse");
        Reasoner reasoner=switch(args[3]) {
            case "transitive" -> ReasonerRegistry.getTransitiveReasoner();
            case "rdfs" -> ReasonerRegistry.getRDFSReasoner();
            case "micro", "microDiscovery" -> ReasonerRegistry.getOWLMicroReasoner();
            case "mini" -> ReasonerRegistry.getOWLMiniReasoner();
            case "owl" -> ReasonerRegistry.getOWLReasoner();
            default -> throw new IllegalArgumentException(args[3]);
        };
        InfModel model=ModelFactory.createInfModel(reasoner,base);
        phase("initialize");
        try {
            model.prepare();
            phase("prepare");
            if (!scope.equals("fixtureConflict")) {
                for (String line : Files.readAllLines(work.resolve(scope.startsWith("fixture")?"fixture.tsv":"real.tsv"))) {
                    String[] q=line.split("\t");
                    Property p=switch(q[2]) {
                        case "type" -> RDF.type;
                        case "sub" -> RDFS.subClassOf;
                        case "prop" -> RDFS.subPropertyOf;
                        default -> model.createProperty(q[2]);
                    };
                    Statement st=base.createStatement(base.createResource(q[1]),p,base.createResource(q[3]));
                    long[] samples=new long[7];
                    boolean result=false;
                    for(int i=0;i<samples.length;i++) {
                        long t=System.nanoTime();
                        result=model.contains(st);
                        samples[i]=System.nanoTime()-t;
                    }
                    long cold=samples[0];
                    Arrays.sort(samples,1,7);
                    System.out.println("answer\t"+q[0]+"\t"+result+"\t"+base.contains(st)+"\t"+cold+"\t"+(samples[3]+samples[4])/2);
                }
                phase("entailments");
                int count=0;
                var it=model.listStatements(null,RDFS.subClassOf,(RDFNode)null);
                try {
                    while(it.hasNext() && count<100) if(!base.contains(it.next())) count++;
                } finally { it.close(); }
                System.out.println("extracted\t"+count);
                phase("extract");
            }
            if(args[3].equals("microDiscovery")) {
                String b="https://example.org/independent-banking/vocab/";
                var domains=base.listResourcesWithProperty(RDF.type,base.createResource(b+"ServiceDomain")).toList();
                long classified=domains.stream().filter(d -> model.contains(d,RDF.type,base.createResource(b+"ArchitecturalElement"))).count();
                System.out.println("domains\t"+domains.size()+"\t"+classified);
                var links=base.listStatements(null,base.createProperty(b+"describesDomain"),(RDFNode)null).toList();
                long inferred=links.stream().filter(st -> !base.contains(st.getSubject(),base.createProperty(b+"describesElement"),st.getObject()) && model.contains(st.getSubject(),model.createProperty(b+"describesElement"),st.getObject())).count();
                System.out.println("descriptionLinks\t"+links.size()+"\t"+inferred);
                System.out.println("mappingPresent\t"+model.contains(null,model.createProperty(b+"representsServiceOperation"),(RDFNode)null));
                System.out.println("heapMiB\t"+(Runtime.getRuntime().totalMemory()-Runtime.getRuntime().freeMemory())/1048576);
            } else System.out.println("valid\t"+model.validate().isValid());
            phase(args[3].equals("microDiscovery") ? "inventory-check" : "validate");
            if(fixtureCopy!=null && !fixtureCopy.isIsomorphicWith(base)) throw new IllegalStateException("Fixture assertions changed");
            if(base.size()!=size) throw new IllegalStateException("Assertion count changed");
        } finally {
            model.close();
            base.close();
            if(fixtureCopy!=null) fixtureCopy.close();
            phase("dispose");
        }
    }
}



