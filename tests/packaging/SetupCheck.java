// SPDX-License-Identifier: Apache-2.0
import java.nio.file.Path;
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
            System.out.printf("%s %d documents, %d graphs, %d quads, %s%n",args[0],graph.documentCount(),
                    graph.namedGraphCount(),graph.quadCount(),loaded.identity());
        }
    }
}
