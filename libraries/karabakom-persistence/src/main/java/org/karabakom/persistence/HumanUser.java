// SPDX-License-Identifier: Apache-2.0
package org.karabakom.persistence;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;
import java.util.Map;
import org.karabakom.setup.ProviderPolicy;

/** Durable, issuer-qualified local human account. Descriptive claims are optional;
 * authorization is derived from current assignments, never from these claims. */
public record HumanUser(UUID id, String issuer, String subject, String displayName, String email,
        boolean disabled, Set<String> roles, Set<String> directPermissions, Set<String> registryResources,
        Set<String> discoveryResources, Map<String,ProviderPolicy.Jurisdiction> reviewRevisions,
        boolean allowUnavailable, String organization, String category, Set<String> mappingReviewRevisions,
        Instant registeredAt, Instant lastLoginAt,
        Instant changedAt, String changedBy, long version, ManagedJurisdiction managed) {
    private static final java.util.regex.Pattern PRINCIPAL_NAME =
            java.util.regex.Pattern.compile("[A-Za-z0-9_-]{1,128}");
    private static final java.util.regex.Pattern RESOURCE_IRI =
            java.util.regex.Pattern.compile("urn:[A-Za-z0-9:_-]+");
    /** Jurisdiction assigned to application roles, separate from migrated compatibility grants. */
    public record ManagedJurisdiction(Set<String> registryResources, Set<String> discoveryResources,
            Map<String,ProviderPolicy.Jurisdiction> reviewRevisions, boolean allowUnavailable,
            String organization, String category, Set<String> mappingReviewRevisions) {
        public ManagedJurisdiction {
            registryResources = Set.copyOf(registryResources);
            discoveryResources = Set.copyOf(discoveryResources);
            reviewRevisions = Map.copyOf(reviewRevisions);
            mappingReviewRevisions = Set.copyOf(mappingReviewRevisions);
            if (!validResources(registryResources) || !validResources(discoveryResources)
                    || !discoveryResources.containsAll(mappingReviewRevisions)
                    || !validOptional(organization, 512) || !validOptional(category, 512)
                    || reviewRevisions.entrySet().stream().anyMatch(entry -> !entry.getKey().equals(entry.getValue().revision())
                            || !validReview(entry.getValue()))) throw new IllegalArgumentException("Invalid managed jurisdiction");
        }
    }
    public HumanUser(UUID id, String issuer, String subject, String displayName, String email,
            boolean disabled, Set<String> roles, Set<String> directPermissions, Set<String> registryResources,
            Set<String> discoveryResources, Map<String,ProviderPolicy.Jurisdiction> reviewRevisions,
            boolean allowUnavailable, String organization, String category, Set<String> mappingReviewRevisions,
            Instant registeredAt, Instant lastLoginAt, Instant changedAt, String changedBy, long version) {
        this(id, issuer, subject, displayName, email, disabled, roles, directPermissions, registryResources,
                discoveryResources, reviewRevisions, allowUnavailable, organization, category,
                mappingReviewRevisions, registeredAt, lastLoginAt, changedAt, changedBy, version,
                new ManagedJurisdiction(Set.of(), Set.of(), Map.of(), false, null, null, Set.of()));
    }
    public HumanUser {
        if (managed == null) managed = new ManagedJurisdiction(Set.of(), Set.of(), Map.of(), false, null, null, Set.of());
        roles = Set.copyOf(roles);
        directPermissions = Set.copyOf(directPermissions);
        registryResources = Set.copyOf(registryResources);
        discoveryResources = Set.copyOf(discoveryResources);
        reviewRevisions = Map.copyOf(reviewRevisions);
        mappingReviewRevisions = Set.copyOf(mappingReviewRevisions);
        if (id == null || issuer == null || !issuer.startsWith("https://")
                || subject == null || !PRINCIPAL_NAME.matcher(subject).matches()
                || roles.size() > 5 || !Set.of("REGISTRY_OPERATOR", "SEMANTIC_STEWARD",
                        "SEMANTIC_REVIEWER", "SEMANTIC_CONSUMER", "AUDITOR").containsAll(roles)
                || version < 0
                || !PERMISSIONS.containsAll(directPermissions)
                || !validResources(registryResources) || !validResources(discoveryResources)
                || !discoveryResources.containsAll(mappingReviewRevisions)
                || !validOptional(displayName, 160) || !validOptional(email, 254)
                || !validOptional(organization, 512) || !validOptional(category, 512)
                || reviewRevisions.entrySet().stream().anyMatch(entry -> !entry.getKey().equals(entry.getValue().revision())
                        || !validReview(entry.getValue()))
                || registeredAt == null || changedAt == null
                || changedBy == null || changedBy.length() > 128)
            throw new IllegalArgumentException("Invalid human account");
    }

    private static final Set<String> PERMISSIONS = Set.of("registry:read", "registry:validate", "registry:approve",
            "registry:publish", "registry:reject", "registry:withdraw", "registry:declaration",
            "registry:authority:read", "registry:authority:issue", "registry:authority:publish",
            "registry:authority:invalidate", "discovery:read", "concepts:read", "describe:read",
            "mapping:review:read", "mapping:review:approve", "mapping:review:reject", "mapping:review:revoke");

    private static boolean validOptional(String value, int limit) {
        return value == null || !value.isBlank() && value.length() <= limit
                && value.chars().noneMatch(Character::isISOControl);
    }

    private static boolean validReview(ProviderPolicy.Jurisdiction scope) {
        return scope != null && java.util.stream.Stream.of(scope.mapping(), scope.revision(), scope.source(),
                scope.target(), scope.context(), scope.policy()).allMatch(HumanUser::validResource)
                && ("absent".equals(scope.sourceRole()) || validResources(Set.of(scope.sourceRole())))
                && ("absent".equals(scope.targetRole()) || validResources(Set.of(scope.targetRole())))
                && PRINCIPAL_NAME.matcher(scope.owner()).matches() && validResources(scope.dependencies());
    }

    private static boolean validResources(Set<String> resources) {
        return resources.stream().allMatch(HumanUser::validResource);
    }

    private static boolean validResource(String id) {
        return id != null && id.length() <= 512 && RESOURCE_IRI.matcher(id).matches();
    }

    /** A roleless first login has no semantic jurisdiction. */
    public static HumanUser pending(String issuer, String subject, String name, String email, Instant now) {
        return new HumanUser(UUID.randomUUID(), issuer, subject, name, email, false,
                Set.of(), Set.of(), Set.of(), Set.of(), Map.of(), false, null, null, Set.of(),
                now, now, now, "system:oidc", 0);
    }

    /** Snapshot an existing exact YAML grant into the sole durable human authority. */
    public static HumanUser legacy(String issuer, String subject, ProviderPolicy.Operator operator,
            ProviderPolicy.ConsumerGrant consumer, ProviderPolicy.Reviewer reviewer, Instant now) {
        var permissions = new java.util.HashSet<String>();
        if (operator != null) permissions.addAll(operator.permissions());
        if (consumer != null && consumer.enabled()) permissions.addAll(consumer.permissions());
        if (reviewer != null && reviewer.enabled()) permissions.addAll(reviewer.permissions());
        return new HumanUser(UUID.randomUUID(), issuer, subject, null, null, false, Set.of(), permissions,
                operator == null ? Set.of() : operator.resources(),
                consumer == null || !consumer.enabled() ? Set.of() : consumer.resources(),
                reviewer == null || !reviewer.enabled() ? Map.of() : reviewer.revisions(),
                consumer != null && consumer.enabled() && consumer.allowUnavailable(),
                consumer == null || !consumer.enabled() ? null : consumer.organization(),
                consumer == null || !consumer.enabled() ? null : consumer.category(),
                consumer == null || !consumer.enabled() ? Set.of() : consumer.mappingReviewRevisions(),
                now, null, now, "system:yaml-migration", 0);
    }

    /** State is derived so disabling does not erase assignment history. */
    public String state() { return disabled ? "DISABLED" : roles.isEmpty() && directPermissions.isEmpty() ? "PENDING" : "ACTIVE"; }
}
