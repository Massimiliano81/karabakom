// SPDX-License-Identifier: Apache-2.0
import java.lang.management.ManagementFactory;
import java.nio.file.*;
import java.util.*;
import org.apache.jena.rdf.model.ModelFactory;
import org.karabakom.engine.graph.OntologyGraphView;
import org.karabakom.engine.matching.*;
import static org.karabakom.engine.matching.DeterministicMatching.*;
import static org.karabakom.engine.matching.LexicalNormalization.normalize;

/**
 * Detached English-3 experiment over one synthetic graph. No registry or server.
 * The matcher sees the first seven observation columns only. Generated labels
 * enter one lexical family. Generated prose is retrieval-only and never scores.
 */
class English {
    static final String NS = "urn:experiment:";
    static final String XSD = "http://www.w3.org/2001/XMLSchema#";
    static final Map<String,String> EXPAND = Map.ofEntries(
        Map.entry("id","identifier"), Map.entry("amt","amount"), Map.entry("qty","quantity"),
        Map.entry("num","number"), Map.entry("dt","date"), Map.entry("acct","account"),
        Map.entry("cust","customer"), Map.entry("ref","reference"), Map.entry("addr","address"),
        Map.entry("txn","transaction"), Map.entry("bal","balance"), Map.entry("org","organization"));

    static List<String[]> rows(String file) throws Exception {
        try (var lines = Files.lines(Path.of(file))) {
            return lines.skip(1).map(l -> l.split("\\t",-1)).toList();
        }
    }

    static String expand(String text) {
        var words = new StringJoiner(" ");
        for (String token : normalize(text).split(" ")) words.add(EXPAND.getOrDefault(token,token));
        return words.toString();
    }

    static InstalledConceptIndex build(Map<String,String[]> aliases, boolean prose) throws Exception {
        var model = ModelFactory.createDefaultModel();
        try {
            var ids = new HashSet<String>();
            for (var c : rows("catalog.tsv")) {
                if (!ids.add(c[0])) throw new IllegalArgumentException("duplicate canonical");
                var resource = model.createResource(NS+c[0]);
                boolean property = c[1].equals("PARAMETER");
                var kind = !property ? "Class" : c[3].equals("object") ? "ObjectProperty" : "DatatypeProperty";
                resource.addProperty(model.createProperty("http://www.w3.org/1999/02/22-rdf-syntax-ns#type"),
                        model.createResource("http://www.w3.org/2002/07/owl#"+kind));
                resource.addProperty(model.createProperty(InstalledConceptIndex.RDFS+"label"), c[2], "en");
                resource.addProperty(model.createProperty(InstalledConceptIndex.SKOS+"definition"), c[4], "en");
                if (property) {
                    resource.addProperty(model.createProperty(InstalledConceptIndex.RDFS+"domain"),
                            model.createResource(NS+c[5]));
                    String range = switch (c[3]) {
                        case "number" -> XSD+"decimal";
                        case "object" -> "http://www.w3.org/2002/07/owl#Thing";
                        default -> XSD+c[3];
                    };
                    resource.addProperty(model.createProperty(InstalledConceptIndex.RDFS+"range"),model.createResource(range));
                }
                var alias = aliases.get(c[0]);
                if (alias != null) resource.addProperty(model.createProperty(InstalledConceptIndex.SKOS+"altLabel"),
                        alias[prose ? 2 : 1], "en");
            }
            if (!ids.containsAll(aliases.keySet())) throw new IllegalArgumentException("unknown alias");
            return new InstalledConceptIndex(visitor -> {
                OntologyGraphView.visit(NS+"catalog",model,(e,g) -> visitor.accept(e,g,null,s -> s));
                return new VocabularyAccess.Identity("synthetic",null);
            },System.nanoTime()+30_000_000_000L);
        } finally { model.close(); }
    }

    static MatchingInput input(String[] row, String operation, boolean enhanced) {
        var category = MatchingInput.Category.valueOf(row[2]);
        boolean cap = category==MatchingInput.Category.CAPABILITY;
        String name = enhanced ? expand(row[3]).replaceFirst("^(has a|has|is|have) +","") : normalize(row[3]);
        String description = enhanced ? expand(row[5]) : normalize(row[5]);
        String parent = cap ? "" : normalize(enhanced ? row[6] : operation);
        String context = cap ? "" : normalize(operation);
        boolean date = row[4].equals("date");
        var tech = new TechnicalEvidence(name,"",description,"",parent,"",context,
                cap ? "" : date ? "string" : row[4], date ? "date" : "", "", Map.of(),List.of(),false,false);
        return new MatchingInput(category,List.of(row[1],row[3]),tech,
                category==MatchingInput.Category.OUTPUT && !row[4].equals("object"));
    }

    static void main() throws Exception {
        var bean = (com.sun.management.ThreadMXBean)ManagementFactory.getThreadMXBean();
        var cases = rows("cases.tsv");
        var ops = new HashMap<String,String>();
        for (var row : cases) if (row[2].equals("CAPABILITY")) ops.put(row[0]+"/"+row[1],row[3]);
        var labels = new HashMap<String,String[]>();
        if (Files.exists(Path.of("aliases.tsv"))) for (var row : rows("aliases.tsv")) {
            if (labels.put(row[0],row)!=null) throw new IllegalArgumentException("duplicate alias");
        }
        try (var out = Files.newBufferedWriter(Path.of("engine.tsv"));
             var perf = Files.newBufferedWriter(Path.of("timing.tsv"))) {
            out.write("strategy\tindex\tselected\tretrieved\tms\toutcome\treason\tscoreable\n");
            perf.write("strategy\tpass\tindex\tms\tcpuNs\tallocatedBytes\n");
            for (String mode : (labels.isEmpty() ? List.of("A","B") : List.of("A","B","E","F"))) {
                boolean enriched = "EF".contains(mode);
                var index = build(enriched ? labels : Map.of(),false);
                var prose = enriched ? build(labels,true) : null;
                var first = new ArrayList<Decision>();
                for (int pass=0; pass<3; pass++) for (int i=0; i<cases.size(); i++) {
                    var r = cases.get(i);
                    long bytes=bean.getCurrentThreadAllocatedBytes(), cpu=bean.getCurrentThreadCpuTime();
                    long start=System.nanoTime();
                    var target=input(r,ops.getOrDefault(r[0]+"/"+r[1],""),"BF".contains(mode));
                    var trace=new Trace();
                    var decision=match(index,target,start+30_000_000_000L,trace);
                    if (trace.evaluationLimited()) throw new IllegalStateException("limited retrieval");
                    var hits=new TreeSet<String>();
                    for (var hit:trace.retrieved()) hits.add(hit.concept().substring(NS.length()));
                    String scoreable = hits.isEmpty() ? "-" : String.join(",",hits);
                    if (prose!=null) {
                        var extra=new Trace();
                        match(prose,target,start+30_000_000_000L,extra);
                        if (extra.evaluationLimited()) throw new IllegalStateException("limited retrieval");
                        for (var hit:extra.retrieved()) hits.add(hit.concept().substring(NS.length()));
                        for (var proposal : decision.proposals()) {
                            long paid = proposal.evidence().stream().filter(e -> e.contribution()>0 &&
                                    e.origin().startsWith(InstalledConceptIndex.SKOS+"altLabel")).count();
                            if (paid>1) throw new IllegalStateException("duplicate alias support");
                        }
                    }
                    double ms=(System.nanoTime()-start)/1e6;
                    cpu=bean.getCurrentThreadCpuTime()-cpu;
                    bytes=bean.getCurrentThreadAllocatedBytes()-bytes;
                    perf.write(mode+"\t"+pass+"\t"+i+"\t"+ms+"\t"+cpu+"\t"+bytes+"\n");
                    if (pass==0) {
                        first.add(decision);
                        String selected=decision.outcome()==Outcome.STRONG_EVIDENCE ?
                                decision.proposals().getFirst().concept().substring(NS.length()) : "-";
                        out.write(mode+"\t"+i+"\t"+selected+"\t"+(hits.isEmpty()?"-":String.join(",",hits))
                                +"\t"+ms+"\t"+decision.outcome()+"\t"+decision.reason()+"\t"+scoreable+"\n");
                    } else if (!decision.equals(first.get(i))) throw new IllegalStateException("decision drift");
                }
            }
        }
    }
}
