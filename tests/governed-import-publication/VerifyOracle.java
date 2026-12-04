// SPDX-License-Identifier: Apache-2.0
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import org.apache.jena.rdf.model.ModelFactory;
import org.karabakom.persistence.Tdb2KnowledgeStore;
import org.karabakom.registration.SubmissionPolicy;
import org.karabakom.setup.Installation;

/** Qualifies a hand-authored sector oracle in a fresh temporary installation.
 * The direct fixture commit checks enterprise SHACL and source-document citations.
 * Importer acceptance additionally requires comparing its emitted bytes, private rows,
 * receipt, independent review and authorized discovery with the fixture. */
public final class VerifyOracle {
    private static String sha256(byte[] input) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(input));
    }

    private static void require(boolean condition, String claim) {
        if (!condition) throw new AssertionError(claim);
    }

    /** Supply the fixture directory and a new scratch installation directory. */
    public static void main(String[] args) throws Exception {
        Path fixture = Path.of(args[0]);
        Path scratch = Files.createDirectory(Path.of(args[1]));
        var oracle = JsonParser.parseString(Files.readString(fixture.resolve("oracle.json"))).getAsJsonObject();
        var packet = Files.readAllBytes(fixture.resolve("packet.nq"));
        require(sha256(packet).equals(oracle.get("packetSha256").getAsString()), "packet digest");
        require(sha256(Files.readAllBytes(fixture.resolve("openapi.json")))
                .equals(oracle.get("sourceSha256").getAsString()), "source digest");
        var model = ModelFactory.createDefaultModel();
        try {
            var affected = new SubmissionPolicy().parse(packet, model);
            var assignments = new TreeSet<String>();
            oracle.getAsJsonObject("assignments").entrySet().forEach(e -> assignments.add(e.getValue().getAsString()));
            require(assignments.equals(affected), "exact registration scope");
            String core = "https://karabakom.org/karabakom/ontology/core/";
            for (var position : oracle.getAsJsonArray("positions")) {
                JsonObject row = position.getAsJsonObject();
                var member = model.getResource(row.get("member").getAsString());
                var citation = model.getResource(row.get("reference").getAsString());
                require(member.hasProperty(model.getProperty(core + "hasSemanticReference"), citation), "citation owner");
                require(citation.getRequiredProperty(model.getProperty(core + "referencedTermIRI")).getString()
                        .equals(row.get("concept").getAsString()), "exact cited term");
            }
            String edition = oracle.getAsJsonArray("positions").get(0).getAsJsonObject().get("edition").getAsString();
            String family = edition.substring(edition.lastIndexOf(':') + 1);
            Files.writeString(scratch.resolve("karabakom.yaml"), """
                    karabakom:
                      setup: {version: 1, ontologies: {%s: {}}}
                      persistence: {version: 1, type: tdb2, directory: db}
                    """.formatted(family));
            var installation = new Installation(scratch);
            installation.apply();
            try (var store = Tdb2KnowledgeStore.create(installation)) {
                var head = store.current();
                require(head.metadata().composition().equals(oracle.get("composition").getAsString()), "installed composition");
                String graph = "urn:karabakom:enterprise:assertions:oracle";
                var commit = store.commit(head.id(), Map.of(graph, model), Set.of(graph), Set.of());
                System.out.printf("%s triples=%d subjects=%d packet=%s composition=%s validation=%s%n",
                        fixture.getFileName(), model.size(), affected.size(), sha256(packet),
                        head.metadata().composition(), commit.validation().outcome());
            }
        } finally { model.close(); }
    }
}
