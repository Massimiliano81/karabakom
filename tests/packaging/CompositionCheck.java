// SPDX-License-Identifier: Apache-2.0
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.security.MessageDigest;
import java.util.HexFormat;
import org.apache.jena.atlas.json.JSON;
import org.karabakom.engine.validation.*;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;
import org.apache.jena.rdf.model.ModelFactory;
import org.apache.jena.riot.Lang;
import org.apache.jena.vocabulary.OWL;
import org.apache.jena.vocabulary.RDF;
import org.apache.jena.riot.RDFDataMgr;
import org.karabakom.engine.SemanticEngine;
import org.karabakom.engine.SemanticEngineConfiguration;
import org.karabakom.engine.query.*;

/** Standalone consumer of released resources. The launcher varies the physical JAR set
 * and its order. Success requires matching document provenance and isomorphic named
 * graphs across processes, allowing the RDF parser to allocate fresh blank nodes. */
class CompositionCheck {
    private static void require(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }

    private static void validateRecipe(SemanticEngine engine, String recipe) throws Exception {
        try (var input = CompositionCheck.class.getResourceAsStream("/shapes/validation-profiles.json")) {
            var manifest = JSON.parse(input);
            var pins = manifest.get("shapeResources").getAsObject();
            var paths = manifest.get("compositions").getAsObject().get(recipe).getAsObject()
                    .get("shapePaths").getAsArray().stream().map(p -> p.getAsString().value()).toList();
            for (String path : paths) {
                try (var shape = CompositionCheck.class.getResourceAsStream("/" + path)) {
                    String digest = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(shape.readAllBytes()));
                    if (!pins.getString(path).equals(digest)) throw new IllegalArgumentException("Invalid digest " + path);
                }
            }
            var result = engine.validate(QueryScope.ontologyUnion(), ShapeSet.load(3000, paths.toArray(String[]::new)),
                    ValidationOptions.defaults());
            require(result.status() == ValidationResult.Status.COMPLETE
                    && result.outcome() == ValidationResult.Outcome.CONFORMANT, recipe);
        }
    }

    /** Opens the requested composition and records or compares its complete snapshot. */
    public static void main(String[] args) throws Exception {
        String mode = args[0];
        Path directory = Path.of(args[1]);
        if (mode.equals("corrupt")) {
            try (var engine = SemanticEngine.open()) {
                validateRecipe(engine, "core");
                try {
                    validateRecipe(engine, "complete-native");
                    throw new AssertionError("Corrupt governance shape accepted");
                } catch (IllegalArgumentException expected) {
                    require(expected.getMessage().equals("Invalid digest shapes/karabakom-governance-shapes.ttl"),
                            expected.getMessage());
                }
            }
            return;
        }
        var config = SemanticEngineConfiguration.defaults();
        var roots = new ArrayList<String>();
        var catalogs = new ArrayList<>(List.of(config.catalogResource()));
        var sources = new ArrayList<>(List.of(config.sourcesResource()));
        for (String family : List.of("fibo", "omg", "bian")) {
            boolean expected = mode.equals("banking") || mode.equals(family)
                    || (family.equals("omg") && mode.equals("fibo"));
            String catalog = "catalog/" + family + ".xml";
            require((CompositionCheck.class.getResource("/" + catalog) != null) == expected, family);
            if (expected) {
                catalogs.add(catalog);
                sources.add("catalog/" + family + "-sources.json");
            }
        }
        if (mode.equals("fibo")) roots.add("https://spec.edmcouncil.org/fibo/ontology/master/2026Q3/AboutFIBOProd/");
        if (mode.equals("bian")) roots.add("https://example.org/independent-banking/ontology/bian/0.3.0");
        try (var engine = switch (mode) {
            case "banking" -> SemanticEngine.open(SemanticEngineConfiguration.banking());
            case "native" -> SemanticEngine.open();
            default -> SemanticEngine.openSelected(config.rootIri(), roots, catalogs, sources);
        }) {
            if (mode.equals("native")) validateRecipe(engine, "complete-native");
            if (mode.equals("banking")) {
                try (var subset = SemanticEngine.openSelected(config.rootIri(), List.of(),
                        List.of(config.catalogResource(), "catalog/bian.xml"),
                        List.of(config.sourcesResource(), "catalog/bian-sources.json"))) {
                    require(subset.statistics().graph().documentCount() == 8
                            && subset.statistics().supplementaryResources() == 0, "Unselected BIAN activated");
                }
            }
            var graph = engine.statistics().graph();
            int documents = switch (mode) {
                case "native" -> 8;
                case "bian" -> 16;
                case "fibo" -> 194;
                case "banking" -> 202;
                default -> throw new IllegalArgumentException(mode);
            };
            require(graph.documentCount() == documents, "Document count " + graph.documentCount());
            if (mode.equals("native")) require(graph.unionTripleCount() == 863,
                    "Native inventory " + graph.unionTripleCount());
            require(engine.statistics().supplementaryResources() ==
                    (mode.equals("bian") || mode.equals("banking") ? 3 : 0), "Supplementary graphs");
            checkSnapshot(engine, directory, mode.equals("native"));
            System.out.printf("%s: %d documents, %d graphs, %d quads%n", mode, documents,
                    graph.namedGraphCount(), graph.quadCount());
        }
    }
    /** Compares the exact document index and each RDF graph across independent starts. */
    static void checkSnapshot(SemanticEngine engine, Path directory, boolean nativeOnly) throws Exception {
        var index = new TreeMap<>(engine.sparql().documents().entries()).toString();
        Path metadata = directory.resolve("documents.txt");
        boolean compare = Files.exists(metadata);
        if (compare) require(Files.readString(metadata).equals(index), "Document provenance");
        else Files.writeString(metadata, index);
        int classes = 0, objectProperties = 0, datatypeProperties = 0, individuals = 0;
        long metamodelTriples = 0;
        for (var descriptor : engine.sparql().graphs()) {
            String graphKey = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(descriptor.graphIri().getBytes(java.nio.charset.StandardCharsets.UTF_8)));
            Path file = directory.resolve(graphKey + ".nt");
            var options = new QueryOptions(Duration.ofMinutes(2), 1, 200000, 1024);
            try (var result = (RdfQueryResult)engine.sparql().execute("CONSTRUCT WHERE { ?s ?p ?o }",
                    QueryScope.namedGraph(descriptor.graphIri()), options)) {
                if (nativeOnly) {
                    var model = result.model();
                    if (!descriptor.familyId().equals("karabakom-native")) metamodelTriples += model.size();
                    classes += model.listSubjectsWithProperty(RDF.type, OWL.Class).toSet().size();
                    objectProperties += model.listSubjectsWithProperty(RDF.type, OWL.ObjectProperty).toSet().size();
                    datatypeProperties += model.listSubjectsWithProperty(RDF.type, OWL.DatatypeProperty).toSet().size();
                    individuals += model.listStatements(null, RDF.type, (org.apache.jena.rdf.model.RDFNode)null)
                            .filterKeep(st -> st.getObject().isURIResource() && st.getResource().getURI()
                                    .startsWith("https://karabakom.org/karabakom/ontology/"))
                            .mapWith(st -> st.getSubject()).toSet().size();
                }
                if (compare) {
                    var previous = ModelFactory.createDefaultModel();
                    try (var input = Files.newInputStream(file)) {
                        RDFDataMgr.read(previous, input, Lang.NTRIPLES);
                        require(previous.isIsomorphicWith(result.model()), descriptor.graphIri());
                    } finally { previous.close(); }
                } else {
                    try (var output = Files.newOutputStream(file)) {
                        RDFDataMgr.write(output, result.model(), Lang.NTRIPLES);
                    }
                }
            }
        }
        if (nativeOnly) {
            require(metamodelTriples == 853, "Native metamodel triples " + metamodelTriples);
            require(classes == 51 && objectProperties == 95 && datatypeProperties == 58 && individuals == 46,
                    "Native declarations: " + List.of(classes, objectProperties, datatypeProperties, individuals));
        }
    }
}
