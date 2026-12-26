// SPDX-License-Identifier: Apache-2.0
package org.karabakom.security;

import java.util.Set;

/** Fixed application role identifiers and their existing operation permissions.
 * Registry operations span the Registry. Discovery and mapping reviews retain separate scopes. */
public enum ApplicationRole {
    ALL(Set.of("registry:read", "registry:validate", "registry:approve", "registry:publish",
            "registry:reject", "registry:withdraw", "registry:declaration", "registry:authority:read",
            "registry:authority:issue", "registry:authority:publish", "registry:authority:invalidate",
            "discovery:read", "concepts:read", "describe:read", "statistics:read", "mapping:review:read",
            "mapping:review:approve", "mapping:review:reject", "mapping:review:revoke")),
    REGISTRY_OPERATOR(Set.of("registry:read", "registry:validate", "registry:reject",
            "registry:withdraw", "registry:authority:read", "concepts:read", "statistics:read")),
    SEMANTIC_STEWARD(Set.of("registry:read", "registry:validate", "registry:approve",
            "registry:publish", "registry:reject", "registry:withdraw", "registry:declaration",
            "registry:authority:read", "registry:authority:issue", "registry:authority:publish",
            "registry:authority:invalidate", "concepts:read", "statistics:read")),
    SEMANTIC_REVIEWER(Set.of("mapping:review:read", "mapping:review:approve",
            "mapping:review:reject", "mapping:review:revoke", "concepts:read", "statistics:read")),
    SEMANTIC_CONSUMER(Set.of("discovery:read", "concepts:read", "describe:read")),
    AUDITOR(Set.of("concepts:read", "statistics:read"));

    private final Set<String> permissions;
    ApplicationRole(Set<String> permissions) { this.permissions = permissions; }
    /** Existing backend operations enabled by this role, before scope and jurisdiction checks. */
    public Set<String> permissions() { return permissions; }
    /** ALL belongs only to the built-in installation administrator. */
    public boolean assignable() { return this != ALL; }
}
