// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.explorer;

/**
 * Immutable property discovery evidence, deduplicated by property, domain and
 * origin. A domain attached to a reachable superclass is a graph traversal result,
 * not inferred applicability or an exclusive list of class properties. Specialized
 * OWL restriction interpretation is deferred; generic relationships preserve it.
 * @param propertyIri named property
 * @param domainIri directly declared named domain
 * @param origin direct class domain or reachable superclass domain
 */
public record PropertyMatch(String propertyIri, String domainIri, Origin origin) {
    /** Evidence source, preserving the distinction between direct and reachable declarations. */
    public enum Origin { DIRECT_DOMAIN, SUPERCLASS_DOMAIN }
}
