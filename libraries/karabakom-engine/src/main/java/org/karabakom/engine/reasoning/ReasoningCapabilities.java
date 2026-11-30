// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.reasoning;

import java.util.Map;

/**
 * Qualification for the public discovery contract of OWL Micro. Named ground
 * consequences are covered by production probes on scoped models. Broader OWL
 * fragments, proof generation and contradiction detection have separate limits.
 * This immutable description performs no provider initialization or validation.
 */
public final class ReasoningCapabilities {
    private ReasoningCapabilities() {}
    /** Evidence level for a capability in the scoped discovery contract. */
    public enum Level { QUALIFIED, PARTIAL, UNSUPPORTED, UNQUALIFIED }
    /** Query families and neighboring features commonly needed by discovery clients. */
    public enum Form { CLASS_SUBSUMPTION, PROPERTY_SUBSUMPTION, CLASS_EQUIVALENCE, PROPERTY_EQUIVALENCE,
        INDIVIDUAL_TYPE, INVERSE_RELATIONSHIP, DOMAIN_RANGE_TYPES, PROPERTY_ASSERTION,
        NAMED_SUPERCLASSES, NAMED_SUBCLASSES, NAMED_EQUIVALENTS, NAMED_TYPES, OBSERVED_DIRECT_HIERARCHY, OBSERVED_DIRECT_TYPES,
        DISJOINTNESS, COMPLEX_EXPRESSIONS, PROPERTY_CHAINS, CARDINALITY, CONSISTENCY, EXPLANATIONS }

    /** Immutable profile matrix. Property assertions support selected rule consequences only. */
    public static Map<Form, Level> qualifiedForms() {
        return FORMS;
    }

    private static final Map<Form, Level> FORMS;
    static {
        var levels = new java.util.EnumMap<Form, Level>(Form.class);
        for (var form : Form.values()) levels.put(form, switch (form) {
            case CLASS_SUBSUMPTION, PROPERTY_SUBSUMPTION, CLASS_EQUIVALENCE, PROPERTY_EQUIVALENCE,
                 INDIVIDUAL_TYPE, INVERSE_RELATIONSHIP, DOMAIN_RANGE_TYPES, NAMED_SUPERCLASSES, NAMED_SUBCLASSES,
                 NAMED_EQUIVALENTS, NAMED_TYPES, OBSERVED_DIRECT_HIERARCHY, OBSERVED_DIRECT_TYPES -> Level.QUALIFIED;
            case PROPERTY_ASSERTION -> Level.PARTIAL;
            case DISJOINTNESS -> Level.UNQUALIFIED;
            default -> Level.UNSUPPORTED;
        });
        FORMS = Map.copyOf(levels);
    }
}
