// SPDX-License-Identifier: Apache-2.0
import java.nio.file.*;
import java.util.*;
import java.util.stream.*;
import org.semanticweb.owlapi.apibinding.OWLManager;
import org.semanticweb.owlapi.io.StringDocumentSource;
import org.semanticweb.owlapi.model.*;
import org.semanticweb.owlapi.model.parameters.Imports;
import org.semanticweb.owlapi.profiles.*;
import org.semanticweb.owlapi.reasoner.*;

/**
 * Measures the structural OWL view of one selected import closure in a disposable JVM.
 * Every source retains its catalog identity. An ephemeral header imports the selected
 * roots, and provides parsing context for supplementary assertions. No ontology is saved.
 * Profile counts describe OWLAPI's structural interpretation of RDF. A successful parse
 * does not imply that every RDF triple became a logical axiom or that the input is consistent.
 * Each external factory is loaded only on its own assessment classpath.
 */
class OwlProbe {
    static long start = System.nanoTime();
    static void phase(String label) {
        long now = System.nanoTime();
        System.out.printf("phase\t%s\t%.3f%n", label, (now-start)/1e6);
        start = now;
    }
    static String example(OWLProfileViolation violation) {
        try { return String.valueOf(violation.getAxiom()); }
        catch (IllegalStateException noAxiom) { return String.valueOf(violation.getExpression()); }
    }
    /** Runs a profile audit or a single bounded reasoner session using local inputs. */
    public static void main(String[] args) throws Exception {
        Path work = Path.of(args[0]), resources = Path.of(args[1]);
        String scope = args[2], mode = args[3];
        var manager = OWLManager.createOWLOntologyManager();
        var df = manager.getOWLDataFactory();
        Map<IRI,IRI> catalog = new HashMap<>();
        for (String line : Files.readAllLines(work.resolve("catalog.tsv"))) {
            String[] f = line.split("\t");
            catalog.put(IRI.create(f[0]), IRI.create(resources.resolve(f[1]).toFile()));
        }
        catalog.put(IRI.create("urn:assessment:schema"), IRI.create(work.resolve("schema.ttl").toFile()));
        manager.getIRIMappers().clear();
        manager.getIRIMappers().add(i -> Objects.requireNonNull(catalog.get(i), "Unmapped import " + i));
        OWLOntology root;
        if (scope.startsWith("fixture")) {
            root = manager.loadOntologyFromOntologyDocument(work.resolve(scope+".ttl").toFile());
        } else {
            StringBuilder wrapper = new StringBuilder("<urn:assessment:input> a <http://www.w3.org/2002/07/owl#Ontology> .\n");
            for (String line : Files.readAllLines(work.resolve("documents.tsv"))) {
                String[] f = line.split("\t");
                if (!(scope.equals(f[0]) || scope.equals("ontology") || scope.equals("semantic"))) continue;
                if (f[1].equals("ONTOLOGY"))
                    wrapper.append("<urn:assessment:input> <http://www.w3.org/2002/07/owl#imports> <").append(f[2]).append("> .\n");
                else if (scope.equals("semantic")) wrapper.append(Files.readString(resources.resolve(f[3])));
            }
            root = manager.loadOntologyFromOntologyDocument(new StringDocumentSource(wrapper.toString(), IRI.create("urn:assessment:document"), new org.semanticweb.owlapi.formats.TurtleDocumentFormat(), null));
        }
        phase("parse-and-import");
        if (mode.equals("metadata")) {
            for (var ontology : root.importsClosure().toList()) {
                var metadata = manager.getOntologyFormat(ontology).getOntologyLoaderMetaData();
                if (metadata.orElse(null) instanceof org.semanticweb.owlapi.io.RDFParserMetaData rdf) {
                    var unparsed = rdf.getUnparsedTriples().toList();
                    System.out.println("rdf-parser\t"+ontology.getOntologyID()+"\t"+unparsed.size()+"\t"+unparsed.stream().findFirst().map(Object::toString).orElse(""));
                } else System.out.println("metadata-unavailable\t"+ontology.getOntologyID());
            }
            return;
        }
        if (mode.equals("profiles")) {
            System.out.println("structural\t"+root.importsClosure().count()+"\t"+root.tboxAxioms(Imports.INCLUDED).distinct().count()+"\t"+root.aboxAxioms(Imports.INCLUDED).distinct().count()+"\t"+root.rboxAxioms(Imports.INCLUDED).distinct().count()+"\t"+root.importsClosure().flatMap(OWLOntology::nestedClassExpressions).filter(OWLClassExpression::isAnonymous).distinct().count());
            for (OWLProfile profile : List.of(new OWL2DLProfile(),new OWL2ELProfile(),new OWL2QLProfile(),new OWL2RLProfile())) {
                var report = profile.checkOntology(root);
                var groups = report.getViolations().stream().collect(Collectors.groupingBy(v -> v.getClass().getSimpleName(),TreeMap::new,Collectors.toList()));
                System.out.println("profile\t"+profile.getName()+"\t"+report.getViolations().size());
                groups.forEach((k,v) -> System.out.println("category\t"+k+"\t"+v.size()+"\t"+v.stream().map(x -> x.getOntology().getOntologyID().getOntologyIRI().map(Object::toString).orElse("anonymous")).distinct().sorted().collect(Collectors.joining(","))+"\t"+example(v.getFirst())));
            }
            return;
        }
        var factory = (OWLReasonerFactory)Class.forName(mode).getConstructor().newInstance();
        var reasoner = factory.createReasoner(root);
        phase("initialize");
        try {
            boolean consistent = reasoner.isConsistent();
            System.out.println("consistent\t"+consistent);
            phase("consistency");
            if (!consistent) return;
            reasoner.precomputeInferences(InferenceType.CLASS_HIERARCHY);
            phase("classify");
            for (String line : Files.readAllLines(work.resolve(scope.startsWith("fixture")?"fixture.tsv":"real.tsv"))) {
                String[] q = line.split("\t");
                var subject = IRI.create(q[1]);
                var object = IRI.create(q[3]);
                OWLAxiom ax = switch(q[2]) {
                    case "sub" -> df.getOWLSubClassOfAxiom(df.getOWLClass(subject),df.getOWLClass(object));
                    case "type" -> df.getOWLClassAssertionAxiom(df.getOWLClass(object),df.getOWLNamedIndividual(subject));
                    case "prop" -> df.getOWLSubObjectPropertyOfAxiom(df.getOWLObjectProperty(subject),df.getOWLObjectProperty(object));
                    default -> df.getOWLObjectPropertyAssertionAxiom(df.getOWLObjectProperty(IRI.create(q[2])),df.getOWLNamedIndividual(subject),df.getOWLNamedIndividual(object));
                };
                try {
                    long[] samples = new long[7];
                    boolean answer = false;
                    for (int i = 0; i < samples.length; i++) {
                        long t = System.nanoTime();
                        answer = reasoner.isEntailed(ax);
                        samples[i] = System.nanoTime() - t;
                    }
                    Arrays.sort(samples, 1, samples.length);
                    System.out.println("answer\t"+q[0]+"\t"+answer+"\t\t"+samples[0]+"\t"+(samples[3]+samples[4])/2);
                } catch (UnsupportedOperationException | org.semanticweb.owlapi.reasoner.UnsupportedEntailmentTypeException e) {
                    System.out.println("unsupported\t"+q[0]+"\t"+e.getClass().getSimpleName());
                }
            }
            phase("entailments");
            System.out.println("unsatisfiable\t"+reasoner.getUnsatisfiableClasses().getEntitiesMinusBottom().size());
            phase("unsatisfiable-enumeration");
        } finally {
            reasoner.dispose();
            phase("dispose");
        }
    }
}





