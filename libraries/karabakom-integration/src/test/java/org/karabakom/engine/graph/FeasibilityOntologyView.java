// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.graph;

import java.util.function.BiConsumer;
import org.apache.jena.rdf.model.Model;

/** Test-only bridge from a detached active packet to the existing ontology visitor contract. */
public final class FeasibilityOntologyView {
    private FeasibilityOntologyView() {}

    /** Exposes one stable packet only for the duration of a visitor callback. */
    public static void visit(String edition, Model packet, BiConsumer<String, OntologyGraphView> visitor) {
        var view = new OntologyGraphView(packet.getGraph());
        try { visitor.accept(edition, view); }
        finally { view.invalidate(); }
    }
}
