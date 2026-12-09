// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.matching;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Detached observations from one technical target. Values are already normalized by the
 * Integration extractor; this type has no knowledge of selectors or contract serialization. */
public record TechnicalEvidence(String name, String title, String description, String summary,
        String parentName, String parentDescription, String parentContext, String type,
        String format, String shapePath, Map<String, String> properties, List<String> references,
        boolean hasReferences, boolean unsupported) {
    public TechnicalEvidence {
        for (String value : List.of(name, title, description, summary, parentName,
                parentDescription, parentContext, type, format, shapePath)) Objects.requireNonNull(value);
        properties = Collections.unmodifiableMap(new LinkedHashMap<>(properties));
        references = List.copyOf(references);
    }

    /** Retains the existing retrieval order and empty slots. */
    public List<String> retrievalPhrases() {
        return List.of(name, title, summary, description,
                parentName.isBlank() || name.isBlank() ? "" : parentName + " " + name);
    }
}
