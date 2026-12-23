// SPDX-License-Identifier: Apache-2.0
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import org.apache.jena.rdf.model.ModelFactory;
import org.apache.jena.riot.RDFDataMgr;

/** Offline lexical inventory only. No imports, entailment or domain equivalence claims. */
class Labels {
    static void main() throws Exception {
        var labels = new HashMap<String,Set<String>>();
        try (var files = Files.walk(Path.of("ontology"))) {
            for (var file : files.filter(p -> p.toString().replace('\\','/').matches(
                    "ontology/[^/]+/src/main/resources/.*[.](ttl|rdf)")).sorted().toList()) {
                var model = ModelFactory.createDefaultModel();
                try (var input = Files.newInputStream(file)) {
                    RDFDataMgr.read(model,input,file.toUri().toString(),
                        file.toString().endsWith(".ttl") ? org.apache.jena.riot.Lang.TTL : org.apache.jena.riot.Lang.RDFXML);
                    model.listStatements().forEachRemaining(s -> {
                        if (s.getObject().isLiteral() && Set.of("label","prefLabel","altLabel").contains(s.getPredicate().getLocalName()))
                            labels.computeIfAbsent(s.getString().strip().toLowerCase(Locale.ROOT),k -> new TreeSet<>()).add(file.getName(1).toString());
                    });
                } finally { model.close(); }
            }
        }
        var data = JsonParser.parseString(Files.readString(Path.of("tests/d34k2b/benchmark.json")));
        var counts = new TreeMap<String,Integer>();
        for (var value : data.getAsJsonObject().getAsJsonArray("catalog")) {
            var c = value.getAsJsonObject();
            String label = c.get("label").getAsString();
            counts.merge(c.get("domain").getAsString(),1,Integer::sum);
            var hits = labels.get(label.strip().toLowerCase(Locale.ROOT));
            if (hits != null) System.out.println(c.get("id")+" "+label+" "+hits);
        }
        System.out.println(counts);
    }
}
