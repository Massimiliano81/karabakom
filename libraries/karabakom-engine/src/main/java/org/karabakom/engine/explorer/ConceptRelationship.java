// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.explorer;

import java.util.Optional;
import org.apache.jena.graph.Node;

/**
 * Detached asserted RDF statement with direction relative to the requested
 * resource. A self-edge is OUTGOING and is emitted once. Blank nodes keep their
 * snapshot identity without fabricated IRIs. When membership is requested, one
 * result per graph membership is returned; otherwise union triples are distinct.
 * @param subject native RDF subject
 * @param predicate native IRI predicate
 * @param object native RDF object, including literals and anonymous expressions
 * @param direction direction relative to the explored named resource
 * @param graphIri optional family graph membership, never document attribution
 */
public record ConceptRelationship(Node subject, Node predicate, Node object,
        Direction direction, Optional<String> graphIri) {
    /** Edge selection and relative orientation; BOTH is only an input selection. */
    public enum Direction { OUTGOING, INCOMING, BOTH }
}
