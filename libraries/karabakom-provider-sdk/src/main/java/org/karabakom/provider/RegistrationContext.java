// SPDX-License-Identifier: Apache-2.0
package org.karabakom.provider;

import java.util.*;
import java.util.stream.Collectors;

/** Immutable registration-v1 installation advertisement. Entry points are identifiers.
 * Reading this value performs no resolution, ontology loading or trust configuration. */
public record RegistrationContext(String contractVersion, String composition, List<String> entryPoints,
        Map<String,Map<String,String>> coordinates, String mediaType, int maxBytes, int maxQuads, String description) {
    /** Freeze all nested release coordinates before exposing them to callers. */
    public RegistrationContext {
        entryPoints = List.copyOf(entryPoints);
        coordinates = coordinates.entrySet().stream().collect(Collectors.toUnmodifiableMap(
                Map.Entry::getKey, entry -> Map.copyOf(entry.getValue())));
        Objects.requireNonNull(description);
        if (maxBytes <= 0 || maxQuads <= 0) throw new IllegalArgumentException("Invalid context limits");
    }
}
