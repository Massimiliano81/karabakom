// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.graph;

/**
 * Configured purpose of a named graph. Only ONTOLOGY participates in the
 * asserted ontology union. Vocabulary graphs enter semantic-union reasoning but
 * remain separate from installed immutable ontology families. Roles alone do not
 * grant authorization.
 * These immutable values own no resources or transactions.
 */
public enum GraphRole {
    ONTOLOGY, VOCABULARY, ASSERTIONS, EVIDENCE, DIAGNOSTICS
}
