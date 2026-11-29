// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.graph;

/**
 * Configured purpose of a named graph. Only ONTOLOGY participates in the
 * asserted ontology union. Roles carry no authorization or inference semantics.
 * These immutable values own no resources or transactions.
 */
public enum GraphRole {
    ONTOLOGY, ASSERTIONS, EVIDENCE, DIAGNOSTICS
}
