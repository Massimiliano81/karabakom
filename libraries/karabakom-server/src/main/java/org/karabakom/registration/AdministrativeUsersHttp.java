// SPDX-License-Identifier: Apache-2.0
package org.karabakom.registration;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpExchange;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.karabakom.persistence.HumanUser;
import org.karabakom.persistence.Tdb2KnowledgeStore;
import org.karabakom.security.ApplicationRole;
import org.karabakom.setup.ProviderPolicy;
import org.slf4j.LoggerFactory;

/** Protected account administration invoked only after AdministrativeHttp verifies a live session.
 * It reads and writes the installation's sole TDB2 account owner. */
final class AdministrativeUsersHttp {
    private static final UUID ADMIN_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final Set<String> UPDATE_FIELDS = Set.of("version", "roles", "disabled",
            "registryResources", "discoveryResources", "reviewRevisions", "mappingReviewRevisions",
            "revokeDirectPermissions");
    private final Tdb2KnowledgeStore store;

    AdministrativeUsersHttp(Tdb2KnowledgeStore store) { this.store = store; }

    void handle(HttpExchange exchange) throws IOException {
        UUID correlation = UUID.randomUUID();
        exchange.getResponseHeaders().set("X-Correlation-ID", correlation.toString());
        exchange.getResponseHeaders().set("Cache-Control", "no-store");
        exchange.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
        String path = exchange.getRequestURI().getRawPath();
        String method = exchange.getRequestMethod();
        try {
            if (path.equals("/api/v1/admin/roles") && method.equals("GET")) {
                if (exchange.getRequestURI().getRawQuery() != null) throw new IllegalArgumentException();
                JsonArray roles = new JsonArray();
                for (ApplicationRole role : ApplicationRole.values()) {
                    JsonObject entry = new JsonObject();
                    entry.addProperty("id", role.name());
                    entry.addProperty("assignable", role.assignable());
                    entry.addProperty("description", role == ApplicationRole.ALL
                            ? "Reserved installation administrator role; semantic dispatch pending"
                            : role == ApplicationRole.AUDITOR ? "Audit read is not implemented"
                            : role.name().replace('_', ' '));
                    entry.add("permissions", strings(role.permissions()));
                    roles.add(entry);
                }
                JsonObject result = new JsonObject(); result.add("roles", roles); reply(exchange, 200, result);
            } else if (path.equals("/api/v1/admin/users") && method.equals("GET")) {
                var query = query(exchange.getRequestURI().getRawQuery());
                int offset = number(query.getOrDefault("offset", "0"), 0, 10000);
                int limit = number(query.getOrDefault("limit", "20"), 1, 100);
                String search = query.getOrDefault("search", "");
                if (search.length() > 160) throw new IllegalArgumentException();
                String state = query.get("state");
                if (state != null && !Set.of("ACTIVE", "PENDING", "DISABLED", "LOCAL_ADMINISTRATOR").contains(state))
                    throw new IllegalArgumentException();
                var users = new ArrayList<HumanUser>(store.humanUsers());
                users.sort(Comparator.comparing(HumanUser::registeredAt).thenComparing(HumanUser::id));
                JsonArray entries = new JsonArray();
                boolean adminMatch = (state == null || state.equals("LOCAL_ADMINISTRATOR"))
                        && (search.isEmpty() || "local administrator".contains(search.toLowerCase(java.util.Locale.ROOT))
                        || ADMIN_ID.toString().contains(search.toLowerCase(java.util.Locale.ROOT)));
                int total = adminMatch ? 1 : 0;
                if (adminMatch && offset == 0) entries.add(administrator());
                for (HumanUser user : users) {
                    if (state != null && !state.equals(user.state())) continue;
                    String needle = search.toLowerCase(java.util.Locale.ROOT);
                    if (!needle.isEmpty() && java.util.stream.Stream.of(user.id().toString(), user.subject(),
                            user.displayName(), user.email()).filter(java.util.Objects::nonNull)
                            .noneMatch(value -> value.toLowerCase(java.util.Locale.ROOT).contains(needle))) continue;
                    if (total >= offset && total < offset + limit) entries.add(view(user));
                    total++;
                }
                while (entries.size() > limit) entries.remove(entries.size() - 1);
                JsonObject result = new JsonObject();
                result.add("users", entries); result.addProperty("offset", offset);
                result.addProperty("limit", limit); result.addProperty("total", total);
                reply(exchange, 200, result);
            } else if (path.startsWith("/api/v1/admin/users/")
                    && (method.equals("GET") || method.equals("PATCH"))) {
                if (exchange.getRequestURI().getRawQuery() != null) throw new IllegalArgumentException();
                String id = path.substring("/api/v1/admin/users/".length());
                if (!id.matches("[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}")) throw new IllegalArgumentException();
                UUID uuid = UUID.fromString(id);
                if (uuid.equals(ADMIN_ID)) {
                    if (method.equals("PATCH")) { audit(correlation, "ADMIN_CHANGE_REJECTED", id, null, null); reply(exchange, 403, null); }
                    else reply(exchange, 200, administrator());
                    return;
                }
                HumanUser old = store.humanUsers().stream().filter(user -> user.id().equals(uuid)).findFirst().orElse(null);
                if (old == null) { audit(correlation, "ADMIN_USER_NOT_FOUND", id, null, null); reply(exchange, 404, null); return; }
                if (method.equals("GET")) { reply(exchange, 200, view(old)); return; }
                JsonObject body = body(exchange);
                if (!body.has("version") || body.keySet().stream().anyMatch(key -> !UPDATE_FIELDS.contains(key))
                        || body.size() < 2) throw new IllegalArgumentException();
                if (!body.get("version").isJsonPrimitive() || !body.get("version").getAsJsonPrimitive().isNumber()
                        || !body.get("version").getAsString().matches("[0-9]{1,18}")) throw new IllegalArgumentException();
                long version = body.get("version").getAsLong();
                if (version < 0 || version != old.version()) throw new java.util.ConcurrentModificationException();
                Set<String> roles = body.has("roles") ? values(body.getAsJsonArray("roles"), 5, 64) : old.roles();
                if (roles.stream().anyMatch(role -> !role.matches("[A-Z_]{1,32}")
                        || java.util.Arrays.stream(ApplicationRole.values()).noneMatch(item -> item.name().equals(role) && item.assignable())))
                    throw new IllegalArgumentException();
                Set<String> revoked = body.has("revokeDirectPermissions")
                        ? values(body.getAsJsonArray("revokeDirectPermissions"), 18, 64) : Set.of();
                if (!old.directPermissions().containsAll(revoked)) throw new IllegalArgumentException();
                var direct = new HashSet<>(old.directPermissions()); direct.removeAll(revoked);
                var previous = old.managed();
                Set<String> registry = body.has("registryResources")
                        ? values(body.getAsJsonArray("registryResources"), 10000, 512) : previous.registryResources();
                Set<String> discovery = body.has("discoveryResources")
                        ? values(body.getAsJsonArray("discoveryResources"), 10000, 512) : previous.discoveryResources();
                Set<String> mapping = body.has("mappingReviewRevisions")
                        ? values(body.getAsJsonArray("mappingReviewRevisions"), 10000, 512) : previous.mappingReviewRevisions();
                Map<String, ProviderPolicy.Jurisdiction> revisions = previous.reviewRevisions();
                if (body.has("reviewRevisions")) {
                    revisions = new java.util.HashMap<>();
                    JsonObject object = body.getAsJsonObject("reviewRevisions");
                    if (object.size() > 1000) throw new IllegalArgumentException();
                    for (var entry : object.entrySet()) revisions.put(entry.getKey(),
                            new com.google.gson.Gson().fromJson(entry.getValue(), ProviderPolicy.Jurisdiction.class));
                }
                if (body.has("disabled") && (!body.get("disabled").isJsonPrimitive()
                        || !body.get("disabled").getAsJsonPrimitive().isBoolean())) throw new IllegalArgumentException();
                boolean disabled = body.has("disabled") ? body.get("disabled").getAsBoolean() : old.disabled();
                HumanUser replacement = new HumanUser(old.id(), old.issuer(), old.subject(), old.displayName(), old.email(),
                        disabled, roles, direct, old.registryResources(), old.discoveryResources(), old.reviewRevisions(), old.allowUnavailable(),
                        old.organization(), old.category(), old.mappingReviewRevisions(), old.registeredAt(), old.lastLoginAt(),
                        Instant.now(), "local-administrator", version + 1,
                        new HumanUser.ManagedJurisdiction(registry, discovery, revisions, previous.allowUnavailable(),
                                previous.organization(), previous.category(), mapping));
                HumanUser saved = store.updateHuman(replacement, version, correlation);
                audit(correlation, "ADMIN_USER_CHANGED", id, old, saved);
                reply(exchange, 200, view(saved));
            } else { audit(correlation, "ADMIN_ROUTE_REJECTED", path, null, null); reply(exchange, 404, null); }
        } catch (java.util.ConcurrentModificationException stale) {
            audit(correlation, "ADMIN_USER_CONFLICT", path, null, null); reply(exchange, 409, null);
        } catch (IllegalArgumentException | IllegalStateException | UnsupportedOperationException invalid) {
            audit(correlation, "ADMIN_CHANGE_REJECTED", path, null, null); reply(exchange, 400, null);
        } catch (ClassCastException invalid) {
            audit(correlation, "ADMIN_CHANGE_REJECTED", path, null, null); reply(exchange, 400, null);
        }
    }

    private static JsonObject view(HumanUser user) {
        JsonObject result = new JsonObject();
        result.addProperty("id", user.id().toString()); result.addProperty("kind", "OIDC_HUMAN");
        result.addProperty("issuer", user.issuer()); result.addProperty("subject", user.subject());
        result.addProperty("displayName", user.displayName()); result.addProperty("email", user.email());
        result.addProperty("state", user.state()); result.addProperty("version", user.version());
        result.add("roles", strings(user.roles())); result.add("directCompatibilityPermissions", strings(user.directPermissions()));
        var permissions = new HashSet<>(user.directPermissions());
        user.roles().forEach(role -> permissions.addAll(ApplicationRole.valueOf(role).permissions()));
        result.add("assignedPermissions", strings(permissions));
        result.addProperty("signedTokenScopes", "NOT_EVALUATED_NO_TOKEN");
        result.add("registryResources", strings(user.managed().registryResources()));
        result.add("discoveryResources", strings(user.managed().discoveryResources()));
        result.add("mappingReviewRevisions", strings(user.managed().mappingReviewRevisions()));
        result.add("reviewRevisions", new com.google.gson.Gson().toJsonTree(user.managed().reviewRevisions()));
        result.add("legacyRegistryResources", strings(user.registryResources()));
        result.add("legacyDiscoveryResources", strings(user.discoveryResources()));
        result.add("legacyReviewRevisions", new com.google.gson.Gson().toJsonTree(user.reviewRevisions()));
        result.addProperty("allowUnavailable", user.allowUnavailable());
        result.addProperty("organization", user.organization()); result.addProperty("category", user.category());
        result.addProperty("registeredAt", user.registeredAt().toString());
        if (user.lastLoginAt() != null) result.addProperty("lastLoginAt", user.lastLoginAt().toString());
        result.addProperty("changedAt", user.changedAt().toString()); result.addProperty("changedBy", user.changedBy());
        return result;
    }

    private static JsonObject administrator() {
        JsonObject result = new JsonObject();
        result.addProperty("id", ADMIN_ID.toString()); result.addProperty("kind", "LOCAL_ADMINISTRATOR");
        result.addProperty("displayName", "Local Administrator"); result.addProperty("state", "LOCAL_ADMINISTRATOR");
        result.add("roles", strings(Set.of("ALL")));
        result.add("assignedPermissions", strings(ApplicationRole.ALL.permissions()));
        result.addProperty("signedTokenScopes", "NOT_APPLICABLE");
        result.addProperty("readOnly", true);
        return result;
    }

    private static Map<String,String> query(String raw) {
        var values = new java.util.HashMap<String,String>();
        if (raw == null || raw.isEmpty()) return values;
        if (raw.length() > 512) throw new IllegalArgumentException();
        for (String part : raw.split("&", -1)) {
            String[] pair = part.split("=", -1);
            if (pair.length != 2 || !Set.of("offset", "limit", "search", "state").contains(pair[0])
                    || values.putIfAbsent(pair[0], java.net.URLDecoder.decode(pair[1], StandardCharsets.UTF_8)) != null)
                throw new IllegalArgumentException();
        }
        return values;
    }

    private static int number(String value, int min, int max) {
        if (!value.matches("[0-9]{1,5}")) throw new IllegalArgumentException();
        int parsed = Integer.parseInt(value);
        if (parsed < min || parsed > max) throw new IllegalArgumentException();
        return parsed;
    }

    private static JsonObject body(HttpExchange exchange) throws IOException {
        String type = exchange.getRequestHeaders().getFirst("Content-Type");
        if (type == null || !type.toLowerCase(java.util.Locale.ROOT).matches("application/json(?:;[ \\t]*charset=utf-8)?"))
            throw new IllegalArgumentException();
        byte[] bytes = exchange.getRequestBody().readNBytes(70001);
        if (bytes.length > 70000) throw new IllegalArgumentException();
        try { return JsonParser.parseString(new String(bytes, StandardCharsets.UTF_8)).getAsJsonObject(); }
        catch (RuntimeException invalid) { throw new IllegalArgumentException("Invalid JSON", invalid); }
    }

    private static Set<String> values(JsonArray array, int max, int length) {
        if (array == null || array.size() > max) throw new IllegalArgumentException();
        var result = new HashSet<String>();
        for (var item : array) {
            if (!item.isJsonPrimitive() || !item.getAsJsonPrimitive().isString()) throw new IllegalArgumentException();
            String value = item.getAsString();
            if (value.length() > length || !result.add(value)) throw new IllegalArgumentException();
        }
        return Set.copyOf(result);
    }

    private static JsonArray strings(Set<String> values) {
        JsonArray array = new JsonArray(); values.stream().sorted().forEach(array::add); return array;
    }

    private static void reply(HttpExchange exchange, int code, JsonObject body) throws IOException {
        if (body == null) { exchange.sendResponseHeaders(code, -1); return; }
        byte[] bytes = body.toString().getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        exchange.sendResponseHeaders(code, bytes.length); exchange.getResponseBody().write(bytes);
    }

    private static void audit(UUID correlation, String code, String target, HumanUser old, HumanUser current) {
        LoggerFactory.getLogger("org.karabakom.security.audit").atInfo()
                .addKeyValue("code", code).addKeyValue("correlation", correlation)
                .addKeyValue("actor", "local-administrator").addKeyValue("target", target)
                .addKeyValue("previousVersion", old == null ? null : old.version())
                .addKeyValue("newVersion", current == null ? null : current.version())
                .log("Administrative account decision");
    }
}
