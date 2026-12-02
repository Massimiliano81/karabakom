// SPDX-License-Identifier: Apache-2.0
package org.karabakom.data;

import java.time.Duration;
import java.util.regex.Pattern;

/** Validates fixed elapsed windows for the Data schema revision property. Every day
 * has exactly 86,400 seconds. Component and precision limits bound the work and
 * keep the result within Duration's exact seconds and nanoseconds representation.
 * Callers retain the supplied lexical form in immutable RDF and compare parsed values. */
public final class AggregationDuration {
    /** Required RDF literal datatype in the duration-aware native edition. */
    public static final String DATATYPE = "http://www.w3.org/2001/XMLSchema#dayTimeDuration";
    private static final Pattern FORM = Pattern.compile(
            "P(?:[0-9]{1,8}D)?(?:T(?:[0-9]{1,8}H)?(?:[0-9]{1,8}M)?(?:[0-9]{1,8}(?:[.][0-9]{1,9})?S)?)?");

    private AggregationDuration() {}

    /** Parses a positive XML Schema day-time literal with at most eight digits per
     * integral component and one to nine fractional second digits when present. */
    public static Duration parse(String text) {
        if (text == null || text.length() > 52 || !FORM.matcher(text).matches()
                || text.length() == 1 || text.endsWith("T"))
            throw new IllegalArgumentException("AGGREGATION_DURATION_UNSUPPORTED");
        Duration value = Duration.parse(text);
        if (value.isZero()) throw new IllegalArgumentException("AGGREGATION_DURATION_UNSUPPORTED");
        return value;
    }
}
