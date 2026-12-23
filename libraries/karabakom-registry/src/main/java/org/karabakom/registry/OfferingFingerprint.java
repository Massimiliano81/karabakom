// SPDX-License-Identifier: Apache-2.0
package org.karabakom.registry;

import com.google.gson.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.apache.jena.rdf.model.*;
import org.apache.jena.riot.out.NodeFmtLib;
import org.karabakom.integration.NormalizedTechnicalContract;
import org.karabakom.persistence.RegistrationInbox.Envelope;

/**
 * Versioned content identities in the authenticated provider namespace. The source receipt
 * remains the provenance of the full document. Only normalized local evidence and reachable
 * definitions belong to a revision. No similarity, instance address or display name joins IDs.
 */
final class OfferingFingerprint {
    private static final Gson JSON = new Gson();
    private static final String ROOT = "https://karabakom.org/karabakom/ontology/";
    private OfferingFingerprint() {}

    static String hash(Object... fields) {
        return SemanticRegistry.digest(JSON.toJson(fields).getBytes(StandardCharsets.UTF_8));
    }

    static String provider(Envelope envelope) {
        return org.karabakom.persistence.RegistrationInbox.providerId(envelope.issuer(), envelope.provider());
    }

    static String offering(Envelope envelope, String selector) {
        return hash("offering-v1", provider(envelope), envelope.origin(), envelope.source(), selector);
    }

    record Member(String selector, String revision, List<String> operations) {}

    static List<Member> acquired(Envelope envelope, NormalizedTechnicalContract contract) {
        var document = JsonParser.parseString(contract.technical().contractJson()).getAsJsonObject();
        var operations = document.remove("operations").getAsJsonObject();
        var schemas = document.remove("schemas");
        boolean openApi = contract.origin() == NormalizedTechnicalContract.Origin.OPENAPI;
        var tags = openApi ? document.remove("tags") : null;
        var schemes = openApi ? document.remove("securitySchemes") : null;
        if (document.has("info")) document.getAsJsonObject("info").remove("version");
        if (contract.origin() == NormalizedTechnicalContract.Origin.A2A) document.remove("agentVersion");
        var common = hash("source-v1", contract.source().format(), contract.source().adapter(), canonical(document));
        var members = new ArrayList<Member>();
        for (var operation : contract.operations()) {
            String key = operation.identity();
            var node = operations.getAsJsonObject(key);
            if (node == null || key.isBlank()) throw new IllegalStateException("INCOMPLETE_TARGET_COVERAGE");
            var dependencies = new TreeMap<String,String>();
            if (openApi) {
                references(node, schemas, dependencies);
                if (schemes != null && node.has("security")) {
                    for (var option : node.getAsJsonArray("security")) {
                        for (var name : option.getAsJsonObject().keySet()) {
                            var scheme = schemes.getAsJsonObject().get(name);
                            if (scheme == null) throw new IllegalStateException("INCOMPLETE_TECHNICAL_CONTRACT");
                            dependencies.put("scheme:" + name, hash(canonical(scheme)));
                        }
                    }
                }
                if (tags != null && node.has("tags")) {
                    var used = node.getAsJsonArray("tags").asList();
                    var selected = new TreeSet<String>();
                    for (var tag : tags.getAsJsonArray())
                        if (used.contains(tag.getAsJsonObject().get("name"))) selected.add(hash(canonical(tag)));
                    dependencies.put("tags", hash(selected));
                }
            }
            if (contract.origin() == NormalizedTechnicalContract.Origin.A2A) node.remove("selector");
            var revision = hash("technical-v1", offering(envelope, key), common, canonical(node), dependencies);
            members.add(new Member(key, revision, List.of(key)));
        }
        if (operations.size() != members.size()) throw new IllegalStateException("INCOMPLETE_TARGET_COVERAGE");
        return members;
    }

    private static void references(JsonElement node, JsonElement schemas, Map<String,String> seen) {
        if (node.isJsonArray()) {
            for (var child : node.getAsJsonArray()) references(child, schemas, seen);
        } else if (node.isJsonObject()) {
            var object = node.getAsJsonObject();
            if (object.has("$ref") && object.get("$ref").isJsonPrimitive()) {
                String name = object.get("$ref").getAsString();
                if (!seen.containsKey("schema:" + name)) {
                    var value = schemas == null ? null : schemas.getAsJsonObject().get(name);
                    if (value == null) throw new IllegalStateException("INCOMPLETE_TECHNICAL_CONTRACT");
                    seen.put("schema:" + name, hash(canonical(value)));
                    references(value, schemas, seen);
                }
            }
            for (var field : object.entrySet()) references(field.getValue(), schemas, seen);
        }
    }

    // Sort object keys recursively. Preserve ordered alternatives and sequence positions.
    private static JsonElement canonical(JsonElement node) {
        if (node.isJsonObject()) {
            var result = new JsonObject();
            var value = node.getAsJsonObject();
            for (String key : new TreeSet<>(value.keySet())) {
                var child = canonical(value.get(key));
                if (("required".equals(key) || "enum".equals(key)) && child.isJsonArray())
                    child.getAsJsonArray().asList().sort(Comparator.comparing(JsonElement::toString));
                result.add(key, child);
            }
            return result;
        }
        if (!node.isJsonArray()) return node;
        var result = new JsonArray();
        for (var item : node.getAsJsonArray()) result.add(canonical(item));
        return result;
    }

    static List<Member> nativeMembers(Envelope envelope, Model model, List<String> bindings) {
        var grouped = new TreeMap<String,List<String>>();
        var revisions = new HashMap<String,String>();
        for (String binding : bindings) {
            var revision = link(model.getResource(binding), "interface/exposesOfferingRevision");
            String stable = link(revision, "core/isVersionOf").getURI();
            var prior = revisions.putIfAbsent(stable, revision.getURI());
            if (prior != null && !prior.equals(revision.getURI()))
                throw new IllegalStateException("INCOMPLETE_TARGET_COVERAGE");
            grouped.computeIfAbsent(stable, ignored -> new ArrayList<>()).add(binding);
        }
        var members = new ArrayList<Member>();
        grouped.forEach((stable, keys) -> {
            keys.sort(String::compareTo);
            var triples = new TreeSet<String>();
            nativeClosure(model,keys,row -> triples.add(hash(row.getSubject().getURI(),
                    row.getPredicate().getURI(),NodeFmtLib.strNT(row.getObject().asNode()))));
            members.add(new Member(stable, hash("native-v1", offering(envelope, stable), keys, triples),
                    List.copyOf(keys)));
        });
        return members;
    }

    // Interface and asset declarations point into the operation and provider role.
    // The fingerprint and compiler must see precisely the same closure.
    static void nativeClosure(Model model, List<String> bindings, java.util.function.Consumer<Statement> accept) {
        var queue = new ArrayDeque<>(bindings);
        var visited = new HashSet<String>();
        var owners = List.of(model.getProperty(ROOT + "interface/hasOperation"),
                model.getProperty(ROOT + "asset/hasProviderRole"));
        while (!queue.isEmpty()) {
            var subject = queue.removeFirst();
            if (!visited.add(subject)) continue;
            var resource = model.getResource(subject);
            for (var row : resource.listProperties().toList()) {
                var object = row.getObject();
                if (object.isAnon()) throw new IllegalStateException("INCOMPLETE_TARGET_COVERAGE");
                if (object.isURIResource()) queue.add(object.asResource().getURI());
                accept.accept(row);
            }
            for (var predicate : owners) {
                for (var owner : model.listSubjectsWithProperty(predicate,resource).toList()) {
                    if (owner.isAnon()) throw new IllegalStateException("INCOMPLETE_TARGET_COVERAGE");
                    queue.add(owner.getURI());
                }
            }
        }
    }

    private static Resource link(Resource subject, String predicate) {
        var values = subject.listProperties(subject.getModel().getProperty(ROOT + predicate)).toList();
        if (values.size() != 1 || !values.getFirst().getObject().isURIResource())
            throw new IllegalStateException("INCOMPLETE_TARGET_COVERAGE");
        return values.getFirst().getResource();
    }
}
