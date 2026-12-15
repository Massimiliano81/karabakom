// SPDX-License-Identifier: Apache-2.0
package org.karabakom.registration;

import java.util.stream.Collectors;
import java.util.Set;
import org.karabakom.persistence.Tdb2KnowledgeStore;
import org.karabakom.security.ApplicationRole;
import org.karabakom.security.ResourceServer;
import org.karabakom.setup.ProviderPolicy;
import org.slf4j.LoggerFactory;

/** Binds the sole embedded account owner to a production verifier before use.
 * Installation YAML remains the source only for the first exact migration. */
public final class HumanAuthorizationBinding {
    private HumanAuthorizationBinding() {}

    /** Migrate legacy human grants atomically, then install the live lookup. */
    public static ProviderPolicy bind(ResourceServer security, Tdb2KnowledgeStore store) {
        var policy = security.installationPolicy();
        int migrated = store.migrateHumanGrants(policy);
        LoggerFactory.getLogger("org.karabakom.security.audit").atInfo()
                .addKeyValue("code", "HUMAN_GRANTS_MIGRATED")
                .addKeyValue("count", migrated).log("Legacy human authorization migration");
        security.installHumanLookup(subject -> store.humanUser(policy.issuer(), subject).map(user ->
                new ResourceServer.HumanGrant(user.disabled(), user.roles().stream()
                        .map(ApplicationRole::valueOf).collect(Collectors.toSet()),
                        user.directPermissions(), user.registryResources(), user.discoveryResources(),
                        user.reviewRevisions(), user.allowUnavailable(), user.organization(),
                        user.category(), user.mappingReviewRevisions(),
                        user.managed().registryResources(), user.managed().discoveryResources(),
                        user.managed().reviewRevisions(), user.managed().allowUnavailable(),
                        user.managed().organization(), user.managed().category(),
                        user.managed().mappingReviewRevisions())));
        security.installHumanReviewJurisdictions(revision -> {
            var scopes = new java.util.HashSet<ProviderPolicy.Jurisdiction>();
            for (var user : store.humanUsers()) {
                if (user.disabled() || !policy.issuer().equals(user.issuer())) continue;
                if (user.directPermissions().stream().anyMatch(permission -> permission.startsWith("mapping:review:"))) {
                    var scope = user.reviewRevisions().get(revision);
                    if (scope != null) scopes.add(scope);
                }
                if (user.roles().contains(ApplicationRole.SEMANTIC_REVIEWER.name())) {
                    var scope = user.managed().reviewRevisions().get(revision);
                    if (scope != null) scopes.add(scope);
                }
            }
            return Set.copyOf(scopes);
        });
        return policy;
    }
}
