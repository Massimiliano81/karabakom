// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.matching;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Detached observations from one technical target. Values are already normalized by the
 * Integration extractor. The bounds mirror its 512-character source fields, eight source
 * references, 32 selected properties and 131,072-character normalized document budget;
 * combined fields permit normalization expansion and repeated parent context without truncation. */
public record TechnicalEvidence(String name, String title, String description, String summary,
        String parentName, String parentDescription, String parentContext, String type,
        String format, String shapePath, Map<String, String> properties, List<String> references,
        boolean hasReferences, boolean unsupported) {
    public TechnicalEvidence {
        for (String value : List.of(name, title, description, summary, parentName,
                parentDescription, parentContext, type, format, shapePath)) Objects.requireNonNull(value);
        Objects.requireNonNull(properties);
        Objects.requireNonNull(references);
        if (name.length()>1024 || title.length()>1024 || description.length()>1024
                || summary.length()>1024 || parentName.length()>1024 || parentDescription.length()>2048
                || parentContext.length()>4096 || type.length()>512 || format.length()>512
                || !shapePath.isEmpty() && !shapePath.equals("schema/")
                || properties.size()>32 || references.size()>8 || !hasReferences && !references.isEmpty())
            throw new IllegalArgumentException("INVALID_TECHNICAL_EVIDENCE");
        long length=0;
        for (String value : List.of(name,title,description,summary,parentName,parentDescription,
                parentContext,type,format,shapePath)) length+=value.length();
        for (var entry : properties.entrySet()) {
            if (entry.getKey()==null || entry.getValue()==null || entry.getKey().length()>262144
                    || entry.getValue().length()>131072) throw new IllegalArgumentException("INVALID_TECHNICAL_EVIDENCE");
            length+=(long)entry.getKey().length()+entry.getValue().length();
        }
        for (String reference : references) {
            if (reference==null || reference.length()>64) throw new IllegalArgumentException("INVALID_TECHNICAL_EVIDENCE");
            length+=reference.length();
        }
        if (length>524288) throw new IllegalArgumentException("INVALID_TECHNICAL_EVIDENCE");
        properties = Collections.unmodifiableMap(new LinkedHashMap<>(properties));
        references = List.copyOf(references);
    }

    /** Retains the existing retrieval order and empty slots. */
    public List<String> retrievalPhrases() {
        return List.of(name, title, summary, description,
                parentName.isBlank() || name.isBlank() ? "" : parentName + " " + name);
    }
}
