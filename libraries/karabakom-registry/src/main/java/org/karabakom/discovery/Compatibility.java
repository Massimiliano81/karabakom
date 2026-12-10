// SPDX-License-Identifier: Apache-2.0
package org.karabakom.discovery;

/** Outcomes for independently evaluated semantic, contract, binding and governance requirements.
 * Missing facts remain open under RDF semantics. Explicit contradictions take precedence over
 * incomplete evidence when aggregating mandatory conditions. Availability is observed separately. */
public enum Compatibility {
    ESTABLISHED, CONDITIONAL, INSUFFICIENT_EVIDENCE, UNSUPPORTED, INCOMPATIBLE;

    /** Combine mandatory requirements. Any failure or unresolved requirement prevents establishment. */
    public Compatibility and(Compatibility other) {
        return ordinal() >= other.ordinal() ? this : other;
    }
}
