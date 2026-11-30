// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.validation;

import java.time.Duration;

/** Per-operation limits for trusted synchronous validation. Triple counts bound detached
 * inputs, and the finding count bounds the returned inventory. Deadlines are observed
 * between work units and after provider return. Neither budget cancels provider work. */
public record ValidationOptions(int maxDataTriples, int maxShapeTriples, int maxFindings,
        Duration preparationBudget, Duration validationBudget, int maxReportTriples) {
    /** Captures structured findings only. Use the full constructor to request a standard RDF report. */
    public ValidationOptions(int maxDataTriples, int maxShapeTriples, int maxFindings,
            Duration preparationBudget, Duration validationBudget) {
        this(maxDataTriples, maxShapeTriples, maxFindings, preparationBudget, validationBudget, 0);
    }
    /** Accepts nonnegative limits, including zero for immediate exhaustion. */
    public ValidationOptions {
        if (maxDataTriples < 0 || maxShapeTriples < 0 || maxFindings < 0 || maxReportTriples < 0 ||
                preparationBudget.isNegative() || validationBudget.isNegative())
            throw new IllegalArgumentException("Validation limits must be nonnegative");
        preparationBudget.toNanos();
        validationBudget.toNanos();
    }

    /** Defaults accommodate the published asserted graph and release profiles. */
    public static ValidationOptions defaults() {
        return new ValidationOptions(200_000, 10_000, 1_000, Duration.ofMinutes(1), Duration.ofMinutes(2));
    }
}
