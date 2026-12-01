// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.internal;

import java.io.IOException;
import java.net.URL;
import java.util.function.Function;

/** Locates a uniquely named resource on a trusted local classpath. Standard loaders
 * enumerate their directory and JAR entries. A caller-supplied loader may also
 * expose a single virtual resource through getResource. Every enumerated location
 * must agree with the selected URL before either loader opens a stream. */
public final class ClasspathLocation {
    private ClasspathLocation() {}

    /** Returns the unique location, or null for a missing resource. Callers retain
     * their distinct public exception types for ambiguous and missing resources. */
    public static URL unique(ClassLoader loader, String path, Function<String, RuntimeException> error)
            throws IOException {
        URL selected = loader.getResource(path);
        var locations = loader.getResources(path);
        while (locations.hasMoreElements()) {
            URL candidate = locations.nextElement();
            if (selected == null || !selected.toExternalForm().equals(candidate.toExternalForm())) {
                throw error.apply("Ambiguous classpath resource: " + path);
            }
        }
        return selected;
    }
}
