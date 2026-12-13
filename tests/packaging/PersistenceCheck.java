// SPDX-License-Identifier: Apache-2.0
import java.nio.file.*;
import java.util.*;
import org.apache.jena.rdf.model.*;
import org.apache.jena.riot.RDFDataMgr;
import org.karabakom.engine.query.*;
import org.karabakom.persistence.*;
import org.karabakom.setup.Installation;

/** Independent packaged consumer. Create and reopen are separate JVM invocations
 * using only the distributions admitted by the installation. Round trips compare
 * RDF graphs by isomorphism and repeat the same provider query at two snapshots. */
class PersistenceCheck {
    private static final String PACKET = "urn:karabakom:enterprise:assertions:";
    private static long elapsed(long start) { return (System.nanoTime() - start) / 1_000_000; }

    public static void main(String[] args) throws Exception {
        Path directory = Path.of(args[0]), fixtures = Path.of(args[3]);
        String mode = args[2];
        var installation = new Installation(directory);
        if (args[1].equals("mismatch")) {
            try (var ignored = Tdb2KnowledgeStore.open(installation)) { throw new AssertionError("Accepted incompatible composition"); }
            catch (IllegalStateException expected) {
                if (!expected.getMessage().contains("composition mismatch")) throw expected;
            }
            return;
        }
        boolean create = args[1].equals("create");
        var packets = new TreeMap<String,Model>();
        var providers = ModelFactory.createDefaultModel();
        packets.put(PACKET + "providers", providers);
        read(providers, fixtures, "integration/machine-temperature.ttl");
        if (Set.of("manufacturing","cross-domain").contains(mode)) {
            read(providers, fixtures, "integration/manufacturing-providers.ttl");
            read(providers, Path.of("tests/packaging"), "manufacturing-persistence.ttl");
        }
        if (Set.of("insurance","cross-domain").contains(mode)) {
            var insurance = ModelFactory.createDefaultModel();
            read(insurance, fixtures, "integration/insurance-providers.ttl");
            read(insurance, Path.of("tests/packaging"), "insurance-persistence.ttl");
            packets.put(PACKET + "insurance", insurance);
        }
        if (mode.equals("banking")) {
            read(providers, Path.of("tests/packaging"), "banking-persistence.ttl");
            for (var file : List.of("alignment/banking.ttl", "capability/banking.ttl", "data/banking.ttl",
                    "data/contract-citation.ttl", "interface/bindings.ttl", "interface/observations.ttl",
                    "mapping/banking.ttl", "mapping/identifiers.ttl", "governance/banking.ttl", "governance/attribution.ttl"))
                read(providers, fixtures, file);
        }
        var fourth = ModelFactory.createDefaultModel();
        read(fourth, fixtures, "integration/fourth-provider.ttl");
        var active = new TreeSet<>(packets.keySet());
        active.add(PACKET+"fourth");
        long start = System.nanoTime();
        try (var store = create ? Tdb2KnowledgeStore.create(installation) : Tdb2KnowledgeStore.open(installation)) {
            long startup = elapsed(start);
            Path identity = directory.resolve("snapshot-identities");
            if (create) {
                long emptyBytes = bytes(directory);
                long writing = System.nanoTime();
                var first = store.commit(store.current().id(), packets, packets.keySet(), Set.of()).snapshot();
                long firstMs = elapsed(writing);
                long firstBytes = bytes(directory);
                writing = System.nanoTime();
                var next = store.commit(first.id(), Map.of(PACKET+"fourth", fourth), active, Set.of()).snapshot();
                long secondMs = elapsed(writing);
                System.out.printf("PERSIST %s commitMs=%d,%d logicalBytes=%d,%d,%d%n",
                        mode,firstMs,secondMs,emptyBytes,firstBytes,bytes(directory));
                Files.writeString(identity, List.of(first.id(), next.id(), next.metadata()).toString());
                if (mode.equals("karabakom.example")) {
                    // This independent binding revision pins an absent contract and operation.
                    var invalid = ModelFactory.createDefaultModel();
                    try {
                        String core = "https://karabakom.org/karabakom/ontology/core/";
                        String iface = "https://karabakom.org/karabakom/ontology/interface/";
                        var binding = invalid.createResource("urn:fixture:absent:binding");
                        binding.addProperty(org.apache.jena.vocabulary.RDF.type, invalid.createResource(iface+"ProtocolBinding"));
                        invalid.createResource("urn:fixture:absent:binding1")
                                .addProperty(org.apache.jena.vocabulary.RDF.type, invalid.createResource(core+"ResourceVersion"))
                                .addProperty(invalid.createProperty(core+"isVersionOf"), binding)
                                .addProperty(invalid.createProperty(core+"versionIdentifier"), "1")
                                .addProperty(invalid.createProperty(iface+"implementsContractRevision"), invalid.createResource("urn:absent:contract"))
                                .addProperty(invalid.createProperty(iface+"usesOperation"), invalid.createResource("urn:absent:operation"));
                        var proposed = new TreeSet<>(active);
                        proposed.add(PACKET+"invalid");
                        try {
                            store.commit(next.id(), Map.of(PACKET+"invalid",invalid), proposed, Set.of());
                            throw new AssertionError("Invalid binding committed");
                        } catch (IllegalArgumentException rejection) {
                            if (!rejection.getMessage().contains("Enterprise validation failed")) throw rejection;
                        }
                    } finally { invalid.close(); }
                }
            }
            var history = store.snapshots();
            boolean catalog=args.length==5 && args[4].equals("catalog");
            String recorded=Files.readString(identity);
            int offset=0;
            if (catalog) {
                while (offset+2<history.size() && !recorded.equals(List.of(history.get(offset+1).id(),
                        history.get(offset).id(),history.get(offset).metadata()).toString())) offset++;
            }
            if (history.size()!=3+offset || catalog && offset==0 ||
                    !recorded.equals(List.of(history.get(offset+1).id(),history.get(offset).id(),
                            history.get(offset).metadata()).toString()))
                throw new AssertionError("Snapshot identity changed");
            String query = Files.readString(fixtures.resolve("integration/provider-slots.rq"));
            for (int i=0; i<2; i++) {
                long inspection = System.nanoTime();
                try (var engine = store.view(history.get(i+offset).id(), false)) {
                    var all = new TreeMap<>(packets);
                    if (i==0) all.put(PACKET+"fourth", fourth);
                    for (var packet : all.entrySet()) {
                        try (var result = (RdfQueryResult)engine.sparql().execute("CONSTRUCT WHERE { ?s ?p ?o }",
                                QueryScope.namedGraph(packet.getKey()),QueryOptions.defaults())) {
                            if (!packet.getValue().isIsomorphicWith(result.model())) throw new AssertionError(packet.getKey());
                        }
                    }
                    var rows = ((SelectQueryResult)engine.sparql().execute(query, QueryScope.semanticUnion(),QueryOptions.defaults())).rows();
                    var assets = new HashSet<String>();
                    var support = new HashSet<String>();
                    for (var row : rows) if (row.get("capability").getURI().equals("urn:fixture:factory:temperature")) {
                        assets.add(row.get("asset").getURI());
                        support.add(row.get("support").getLiteralLexicalForm());
                    }
                    if (assets.size()!=4-i || !support.containsAll(Set.of("represented","unknown")) || i==0 && !support.contains("unsupported"))
                        throw new AssertionError(assets + " " + support);
                    for (String domain : List.of("insurance", "manufacturing")) {
                        if (!mode.equals(domain) && !mode.equals("cross-domain")) continue;
                        var capabilities = new HashSet<String>();
                        String prefix = "urn:fixture:"+domain+":";
                        for (var row : rows) {
                            String cap = row.get("capability").getURI();
                            if (!cap.startsWith(prefix)) continue;
                            if (!row.get("contract").getURI().equals(cap+"Contract1")
                                    || !row.get("binding").getURI().equals(cap+"Binding1")) throw new AssertionError(row);
                            if (row.containsKey("term") && "represented".equals(row.get("support").getLiteralLexicalForm()))
                                capabilities.add(cap.substring(prefix.length()));
                        }
                        if (!capabilities.equals(domain.equals("insurance") ? Set.of("policy","coverage","claimStatus","undertaking")
                                : Set.of("machine","batch"))) throw new AssertionError(capabilities);
                    }
                    if (mode.equals("banking")) {
                        var alignment = (AskQueryResult)engine.sparql().execute(Files.readString(fixtures.resolve("alignment/inspect.rq")),
                                QueryScope.semanticUnion(),QueryOptions.defaults());
                        if (!alignment.answer()) throw new AssertionError("Missing selected alignment or qualified citations");
                        var historical = (SelectQueryResult)engine.sparql().execute(Files.readString(fixtures.resolve(
                                "integration/historical-offering.rq")),QueryScope.semanticUnion(),QueryOptions.defaults());
                        if (historical.rows().isEmpty() || historical.rows().stream().anyMatch(row ->
                                !row.get("element").getURI().equals("urn:fixture:data:close1Principal"))) throw new AssertionError(historical);
                        var protocols = new HashSet<String>();
                        for (var row : historical.rows()) protocols.add(row.get("protocol").getLocalName());
                        if (!protocols.equals(Set.of("REST","MCP","A2A"))) throw new AssertionError(protocols);
                    }
                    System.out.printf("PERSIST %s %s startupMs=%d snapshot=%d inspectMs=%d enterpriseTriples=%d%n",
                            mode,args[1],startup,i,elapsed(inspection),all.values().stream().mapToLong(Model::size).sum());
                }
            }
        }
        packets.values().forEach(Model::close);
        fourth.close();
    }

    private static long bytes(Path directory) throws Exception {
        try (var files = Files.walk(directory.resolve("db"))) {
            long total = 0;
            for (var file : files.filter(Files::isRegularFile).toList()) total += Files.size(file);
            return total;
        }
    }

    private static void read(Model model, Path fixtures, String file) {
        RDFDataMgr.read(model, fixtures.resolve(file).toUri().toString());
    }
}
