// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.matching;

import static org.karabakom.engine.matching.InstalledConceptIndex.phrase;

/** Shared normalization of extracted technical text and installed lexical observations. */
public final class LexicalNormalization {
    private LexicalNormalization() {}

    /** Normalize punctuation and phrase inflection using the English-3 lexical policy. */
    public static String normalize(String value) {
        return phrase(value.replaceAll("[^\\p{L}\\p{M}\\p{N}_-]+"," "));
    }
}
