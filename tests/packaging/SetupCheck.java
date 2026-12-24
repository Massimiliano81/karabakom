// SPDX-License-Identifier: Apache-2.0
import java.nio.file.Path;
import java.nio.file.Files;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.HashSet;
import org.apache.jena.query.QueryExecutionFactory;
import org.apache.jena.rdf.model.Model;
import org.apache.jena.riot.RDFDataMgr;
import org.karabakom.engine.SemanticEngine;
import org.karabakom.engine.query.*;
import org.karabakom.setup.Installation;

/** Independent consumer process. The launcher varies the physical artifact set
 * and reverses discovery order between acceptance and startup. Counts distinguish
 * reference data, the alignment edition, and ontology documents. */
class SetupCheck {
    /** Applies or verifies the supplied installation and checks its graph inventory. */
    public static void main(String[] args) throws Exception {
        var installation = new Installation(Path.of(args[0]));
        if (args[1].equals("apply")) installation.apply();
        try (var loaded = installation.startup()) {
            var graph = loaded.engine().statistics().graph();
            int documents = Integer.parseInt(args[2]);
            if (documents != graph.documentCount()) throw new AssertionError(graph.documentCount());
            int graphs = Integer.parseInt(args[3]);
            long quads = Long.parseLong(args[4]);
            if (graphs != graph.namedGraphCount() || quads != graph.quadCount())
                throw new AssertionError("Unexpected graph inventory " + graph);
            CompositionCheck.checkSnapshot(loaded.engine(),Path.of(args[0]),documents == 8);
            if (documents == 194 || documents == 202) {
                try (var session = loaded.engine().openSession(org.karabakom.engine.query.QueryScope.semanticUnion(),
                        org.karabakom.engine.reasoning.ReasoningOptions.defaults())) {
                    org.karabakom.example.LoanExample.demonstrate(loaded.engine(),session);
                }
            }
            if (Set.of("connected", "industrial", "industrial-fhir").contains(args[6])) {
                var expected = new HashSet<>(Set.of(Installation.Sector.BANKING, Installation.Sector.INSURANCE,
                        Installation.Sector.RETAIL, Installation.Sector.ENERGY));
                if (args[6].equals("connected"))
                    expected.addAll(Set.of(Installation.Sector.IOT, Installation.Sector.SMART_BUILDINGS));
                else expected.add(Installation.Sector.MANUFACTURING);
                if (!args[6].equals("industrial")) expected.add(Installation.Sector.HEALTHCARE);
                if (args[6].equals("industrial-fhir") && (graph.unionTripleCount() != 202835
                        || loaded.validationOptions().maxDataTriples() != 250000))
                    throw new AssertionError("Unexpected expanded composition or SHACL budget");
                var roots = loaded.sectorOntologyRoots();
                if (!expected.equals(roots.keySet()) || !expected.equals(Set.copyOf(loaded.installedSectors()))
                        || roots.values().stream().anyMatch(Map::isEmpty))
                    throw new AssertionError("Unexpected sector attribution " + roots);
            }
            if (documents == 202) inspectBanking(loaded.engine(), Path.of(args[5]));
            if (Set.of("manufacturing", "insurance").contains(args[6]))
                inspectProviders(loaded.engine(), Path.of(args[5]).resolve("integration"), args[6]);
            System.out.printf("%s %d documents, %d graphs, %d quads, %s%n",args[0],graph.documentCount(),
                    graph.namedGraphCount(),graph.quadCount(),loaded.identity());
        }
    }

    private static void inspectProviders(SemanticEngine engine, Path fixtures, String domain) throws Exception {
        var options = new QueryOptions(Duration.ofMinutes(2), 1, 200000, 1024);
        try (var snapshot = (RdfQueryResult) engine.sparql().execute("CONSTRUCT WHERE { ?s ?p ?o }",
                QueryScope.semanticUnion(), options)) {
            var model = snapshot.model();
            RDFDataMgr.read(model, fixtures.resolve(domain + "-providers.ttl").toUri().toString());
            String citationCheck = """
                    PREFIX k: <https://karabakom.org/karabakom/ontology/core/>
                    PREFIX owl: <http://www.w3.org/2002/07/owl#>
                    ASK { ?ref k:referencedOntologyIRI ?source ; k:referencedTermKind k:CLASS ; k:referencedTermIRI ?iri .
                          BIND(IRI(STR(?iri)) AS ?term) BIND(IRI(STR(?source)) AS ?ontology)
                          FILTER NOT EXISTS { ?term a owl:Class . ?ontology a owl:Ontology } }
                    """;
            try (var missing = QueryExecutionFactory.create(citationCheck, model)) {
                if (missing.execAsk()) throw new AssertionError("Unresolved provider citation");
            }
            String slots = Files.readString(fixtures.resolve("provider-slots.rq"));
            if (domain.equals("manufacturing")) {
                RDFDataMgr.read(model, fixtures.resolve("machine-temperature.ttl").toUri().toString());
                if (providerCount(slots, model) != 3) throw new AssertionError("Temperature providers");
                RDFDataMgr.read(model, fixtures.resolve("fourth-provider.ttl").toUri().toString());
                if (providerCount(slots, model) != 4) throw new AssertionError("Fourth provider");
            }
            var expected = domain.equals("insurance") ? Set.of("policy", "coverage", "claimStatus", "undertaking")
                    : Set.of("machine", "batch");
            var inspected = new HashSet<String>();
            var inputs = new HashSet<String>();
            String prefix = "urn:fixture:" + domain + ":";
            try (var query = QueryExecutionFactory.create(slots, model)) {
                var rows = query.execSelect();
                while (rows.hasNext()) {
                    var row = rows.next();
                    String capability = row.getResource("capability").getURI();
                    if (!capability.startsWith(prefix)) continue;
                    String name = capability.substring(prefix.length());
                    if (!row.getResource("contract").getURI().equals(capability + "Contract1")
                            || !row.getResource("binding").getURI().equals(capability + "Binding1"))
                        throw new AssertionError(row);
                    if (row.contains("scheme")) {
                        if (!row.getResource("slot").getURI().equals(capability + "Key")
                                || !"unknown".equals(row.getLiteral("support").getString()))
                            throw new AssertionError(row);
                        inputs.add(name);
                        continue;
                    }
                    var term = model.createResource(row.getLiteral("term").getString());
                    if (!model.contains(term, org.apache.jena.vocabulary.RDF.type,
                            term.getURI().startsWith(prefix) ? model.createResource(
                                    "https://karabakom.org/karabakom/ontology/data/DataElement")
                                    : org.apache.jena.vocabulary.OWL.Class)
                            || !"represented".equals(row.getLiteral("support").getString()))
                        throw new AssertionError(row);
                    inspected.add(name);
                }
            }
            if (!expected.equals(inputs)) throw new AssertionError(inputs);
            if (!expected.equals(inspected)) throw new AssertionError(inspected);
        }
    }

    private static void inspectBanking(SemanticEngine engine, Path fixtures) throws Exception {
        var options = new QueryOptions(Duration.ofMinutes(2), 1, 200000, 1024);
        try (var snapshot = (RdfQueryResult) engine.sparql().execute("CONSTRUCT WHERE { ?s ?p ?o }",
                QueryScope.semanticUnion(), options)) {
            // The detached result lets enterprise descriptions join packaged assertions without changing the KG.
            var model = snapshot.model();
            for (var file : List.of("alignment/banking.ttl", "capability/banking.ttl", "data/banking.ttl",
                    "data/contract-citation.ttl", "interface/bindings.ttl", "interface/observations.ttl",
                    "mapping/banking.ttl", "mapping/identifiers.ttl", "governance/banking.ttl",
                    "governance/attribution.ttl", "integration/machine-temperature.ttl"))
                RDFDataMgr.read(model, fixtures.resolve(file).toUri().toString());
            try (var alignment = QueryExecutionFactory.create(Files.readString(fixtures.resolve("alignment/inspect.rq")), model)) {
                if (!alignment.execAsk()) throw new AssertionError("Edition and local historical citations");
            }
            try (var history = QueryExecutionFactory.create(Files.readString(fixtures.resolve("integration/historical-offering.rq")), model)) {
                var protocols = new HashSet<String>();
                var rows = history.execSelect();
                while (rows.hasNext()) {
                    var row = rows.next();
                    protocols.add(row.getResource("protocol").getLocalName());
                    if (!"urn:fixture:data:close1Principal".equals(row.getResource("element").getURI()))
                        throw new AssertionError("Historical schema member " + row);
                }
                if (!protocols.equals(Set.of("REST", "MCP", "A2A"))) throw new AssertionError(protocols);
            }
            var slots = Files.readString(fixtures.resolve("integration/provider-slots.rq"));
            if (providerCount(slots, model) != 3) throw new AssertionError("Initial providers");
            RDFDataMgr.read(model, fixtures.resolve("integration/fourth-provider.ttl").toUri().toString());
            if (providerCount(slots, model) != 4) throw new AssertionError("Additional provider");
        }
    }

    private static int providerCount(String slots, Model model) {
        try (var query = QueryExecutionFactory.create(slots, model)) {
            var providers = new HashSet<String>();
            var rows = query.execSelect();
            while (rows.hasNext()) {
                var row = rows.next();
                if (row.getResource("capability").getURI().equals("urn:fixture:factory:temperature"))
                    providers.add(row.getResource("asset").getURI());
            }
            return providers.size();
        }
    }
}
