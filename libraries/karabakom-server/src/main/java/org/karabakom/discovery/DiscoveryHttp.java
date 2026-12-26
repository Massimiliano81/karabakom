// SPDX-License-Identifier: Apache-2.0
package org.karabakom.discovery;

import com.google.gson.Strictness;
import com.google.gson.stream.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.*;
import org.karabakom.persistence.PublishedMembership;
import org.karabakom.persistence.PublishedDescription;
import org.karabakom.registration.*;
import org.karabakom.registry.SemanticRegistry;
import org.karabakom.runtime.*;
import org.karabakom.security.ResourceServer.Principal;
import org.karabakom.setup.*;

/** TLS-only Discovery adapter sharing the listener, verifier and exact live registry used
 * for provider heartbeats. Construction is restricted to enabled installations. JSON
 * keys and types are closed; unsupported criteria cannot disappear during decoding. */
public final class DiscoveryHttp extends RuntimeHttp implements RegistrationService.DiscoveryRoutes {
    private final DiscoveryService discovery;
    private final PublishedDescription descriptions;
    private final DiscoveryPolicy limits;
    @Override public int concurrency() { return limits.concurrency(); }
    @Override public int discoveryBytes() { return limits.requestBytes(); }

    public DiscoveryHttp(RuntimeRegistry runtime, RuntimePolicy policy, DiscoveryService discovery,
            PublishedDescription descriptions, DiscoveryPolicy limits) {
        super(runtime,policy);
        this.discovery = discovery;
        this.descriptions = descriptions;
        this.limits = limits;
    }

    /** Start the combined installation service using its existing HTTPS credentials. */
    public static void main(String[] args) throws IOException {
        ServerApplication.start(args, ServerApplication.Profile.DISCOVERY);
    }

    /** Assemble the read-only discovery and runtime adapters on the HTTPS owner's existing store. */
    public static RegistrationService.RuntimeFactory routes(Installation installation) throws IOException {
        var limits = installation.discoveryPolicy().filter(DiscoveryPolicy::enabled)
                .orElseThrow(() -> new IllegalArgumentException("DISCOVERY_DISABLED"));
        var policy = installation.runtimePolicy().filter(RuntimePolicy::enabled).orElseThrow();
        return (security,store,owners) -> {
            var descriptions = (PublishedDescription) store;
            var membership = (PublishedMembership)store;
            var reviews = SemanticRegistry.fromStorage(security,store,owners);
            var registry = new RuntimeRegistry(membership,security,owners,policy,reviews);
            try {
                var discovery = new DiscoveryService(descriptions, security, registry, owners, limits, reviews);
                return new DiscoveryHttp(registry, policy, discovery, descriptions, limits);
            } catch (RuntimeException | Error failure) {
                registry.close();
                throw failure;
            }
        };
    }

    @Override public Object search(Principal caller,byte[] body,UUID correlation) {
        var response = discovery.search(caller,parse(body),correlation);
        return trustedRelease(descriptions, response, limits.explanationBytes(), null);
    }

    @Override public Object explore(String operation, Principal caller, byte[] body, UUID correlation) {
        var fields = explorationFields(operation, body);
        Object response = switch (operation) {
            case "statistics" -> discovery.statistics(caller,Integer.parseInt(fields.get("hours")),correlation);
            case "choices" -> discovery.choices(caller,correlation);
            case "concepts" -> discovery.concepts(caller, new org.karabakom.engine.explorer.OntologyLookup.Request(
                    enumeration(org.karabakom.engine.explorer.OntologyLookup.Mode.class, fields.get("mode")),
                    fields.get("value"), fields.get("module"),
                    fields.containsKey("type") ? enumeration(org.karabakom.engine.explorer.ConceptType.class, fields.get("type")) : null,
                    fields.get("language"), Integer.parseInt(fields.getOrDefault("limit", "16")),
                    Integer.parseInt(fields.getOrDefault("offset", "0"))), correlation);
            case "describe" -> discovery.describe(caller, enumeration(DiscoveryService.Kind.class, fields.get("kind")),
                    fields.get("iri"), correlation);
            default -> throw new IllegalArgumentException("UNSUPPORTED_CRITERION");
        };
        return trustedRelease(descriptions, response, limits.explanationBytes(), () -> {
            if (operation.equals("statistics")) discovery.requireStatistics(caller);
            if (operation.equals("concepts")) discovery.requireConcepts(caller);
        });
    }

    // The per-call observer is used only by the deterministic release-order test.
    static Object trustedRelease(PublishedDescription descriptions, Object response, int maximumBytes, Runnable beforeRelease) {
        if (new com.google.gson.Gson().toJson(response).getBytes(StandardCharsets.UTF_8).length > maximumBytes)
            throw new IllegalStateException("DISCOVERY_LIMIT");
        if (beforeRelease != null) beforeRelease.run();
        descriptions.requireAvailable();
        return response;
    }

    private static <E extends Enum<E>> E enumeration(Class<E> type, String value) {
        try { return Enum.valueOf(type, value); }
        catch (IllegalArgumentException invalid) { throw new IllegalArgumentException("MALFORMED_REQUEST"); }
    }

    private static Map<String,String> explorationFields(String operation, byte[] bytes) {
        Set<String> required = operation.equals("statistics") ? Set.of("hours") : operation.equals("choices") ? Set.of() : operation.equals("concepts") ? Set.of("mode", "value") : Set.of("kind", "iri");
        Set<String> optional = operation.equals("concepts") ? Set.of("module", "type", "language", "limit", "offset") : Set.of();
        var fields = new HashMap<String,String>();
        try (var reader = new JsonReader(new InputStreamReader(new ByteArrayInputStream(bytes), StandardCharsets.UTF_8.newDecoder()))) {
            reader.setStrictness(Strictness.STRICT);
            reader.beginObject();
            while (reader.hasNext()) {
                String name = reader.nextName();
                if ((!required.contains(name) && !optional.contains(name)) || fields.containsKey(name))
                    throw new IllegalArgumentException("MALFORMED_REQUEST");
                if (name.equals("hours")) {
                    if (reader.peek()!=JsonToken.NUMBER) throw new IllegalArgumentException("MALFORMED_REQUEST");
                    var hours=reader.nextString();
                    if (!Set.of("1","24","168").contains(hours)) throw new IllegalArgumentException("MALFORMED_REQUEST");
                    fields.put(name,hours);
                } else if (name.equals("limit") || name.equals("offset")) {
                    if (reader.peek() != JsonToken.NUMBER) throw new IllegalArgumentException("MALFORMED_REQUEST");
                    fields.put(name, Integer.toString(reader.nextInt()));
                } else {
                    if (reader.peek() != JsonToken.STRING) throw new IllegalArgumentException("MALFORMED_REQUEST");
                    fields.put(name, reader.nextString());
                }
            }
            reader.endObject();
            if (reader.peek() != JsonToken.END_DOCUMENT || !fields.keySet().containsAll(required))
                throw new IllegalArgumentException("MALFORMED_REQUEST");
        } catch (IOException | IllegalStateException | NumberFormatException invalid) {
            throw new IllegalArgumentException("MALFORMED_REQUEST");
        }
        return fields;
    }

    static DiscoveryService.Request parse(byte[] bytes) {
        String composition = null, capability = null, requiredOutputClass = null;
        String purpose=null, authority=null, policyRevision=null, role=null, scope=null, actor=null, issuer=null, preferredProtocol=null;
        boolean includeUnavailable = false, includeUnbound = false;
        boolean requireInputSchema = false, requireOutputSchema = false;
        var protocols = new HashSet<String>();
        int maximum = 16;
        List<ContractCompatibility.Field> inputs = List.of(), outputs = List.of();
        var seen = new HashSet<String>();
        String capabilityRevision=null,capabilityContext=null;
        try (var reader = new JsonReader(new InputStreamReader(new ByteArrayInputStream(bytes),StandardCharsets.UTF_8.newDecoder()))) {
            reader.setStrictness(Strictness.STRICT);
            reader.beginObject();
            while (reader.hasNext()) {
                String name = reader.nextName();
                if (!seen.add(name)) throw new IllegalArgumentException("MALFORMED_REQUEST");
                switch (name) {
                    case "composition", "capability" -> {
                        if (reader.peek() != JsonToken.STRING) throw new IllegalArgumentException("MALFORMED_REQUEST");
                        if (name.equals("composition")) composition = reader.nextString();
                        else capability = reader.nextString();
                    }
                    case "capabilityMappingRevision","capabilityMappingContext" -> {
                        if (reader.peek()!=JsonToken.STRING) throw new IllegalArgumentException("MALFORMED_REQUEST");
                        if (name.equals("capabilityMappingRevision")) capabilityRevision=reader.nextString();
                        else capabilityContext=reader.nextString();
                    }
                    case "purpose","requiredPolicyRevision","requiredAuthorityRole","requiredAuthorityScope","requiredAuthorityActor","requiredAuthorityIssuer","requiredAuthorityDeclaration" -> {
                        if (reader.peek()!=JsonToken.STRING) throw new IllegalArgumentException("MALFORMED_REQUEST");
                        if (name.equals("purpose")) purpose=reader.nextString();
                        else if (name.equals("requiredPolicyRevision")) policyRevision=reader.nextString();
                        else if (name.equals("requiredAuthorityRole")) role=reader.nextString();
                        else if (name.equals("requiredAuthorityScope")) scope=reader.nextString();
                        else if (name.equals("requiredAuthorityActor")) actor=reader.nextString();
                        else if (name.equals("requiredAuthorityIssuer")) issuer=reader.nextString();
                        else authority=reader.nextString();
                    }
                    case "requiredOutputClass" -> {
                        if (reader.peek()!=JsonToken.STRING) throw new IllegalArgumentException("MALFORMED_REQUEST");
                        requiredOutputClass = reader.nextString();
                    }
                    case "requireInputSchema","requireOutputSchema" -> {
                        if (reader.peek()!=JsonToken.BOOLEAN) throw new IllegalArgumentException("MALFORMED_REQUEST");
                        if (name.equals("requireInputSchema")) requireInputSchema = reader.nextBoolean();
                        else requireOutputSchema = reader.nextBoolean();
                    }
                    case "includeUnavailable","includeUnbound" -> {
                        if (reader.peek()!=JsonToken.BOOLEAN) throw new IllegalArgumentException("MALFORMED_REQUEST");
                        if (name.equals("includeUnavailable")) includeUnavailable = reader.nextBoolean();
                        else includeUnbound = reader.nextBoolean();
                    }
                    case "preferredProtocol" -> {
                        if (reader.peek()!=JsonToken.STRING) throw new IllegalArgumentException("MALFORMED_REQUEST");
                        preferredProtocol = reader.nextString();
                    }
                    case "protocols" -> {
                        reader.beginArray();
                        while (reader.hasNext()) {
                            if (reader.peek()!=JsonToken.STRING || protocols.size()>=3 || !protocols.add(reader.nextString()))
                                throw new IllegalArgumentException("MALFORMED_REQUEST");
                        }
                        reader.endArray();
                    }
                    case "inputs" -> inputs = fields(reader);
                    case "outputs" -> outputs = fields(reader);
                    case "maxResults" -> {
                        if (reader.peek() != JsonToken.NUMBER) throw new IllegalArgumentException("MALFORMED_REQUEST");
                        maximum = Integer.parseInt(reader.nextString());
                    }
                    default -> throw new IllegalArgumentException("UNSUPPORTED_CRITERION");
                }
            }
            reader.endObject();
            if (reader.peek() != JsonToken.END_DOCUMENT) throw new IllegalArgumentException("MALFORMED_REQUEST");
        } catch (IOException | IllegalStateException | NumberFormatException invalid) {
            throw new IllegalArgumentException("MALFORMED_REQUEST");
        }
        return new DiscoveryService.Request(composition,capability,maximum,inputs,outputs,protocols,includeUnavailable,requiredOutputClass,new UsageEligibility.Requirement(purpose,authority,policyRevision,role,scope,actor,issuer),preferredProtocol,includeUnbound,
                capabilityRevision==null && capabilityContext==null ? null : new ContractCompatibility.MappingPin(capabilityRevision,capabilityContext),
                requireInputSchema,requireOutputSchema);
    }

    private static List<ContractCompatibility.Field> fields(JsonReader reader) throws IOException {
        var fields = new ArrayList<ContractCompatibility.Field>();
        reader.beginArray();
        while (reader.hasNext()) {
            if (fields.size()>=16) throw new IllegalArgumentException("DISCOVERY_LIMIT");
            var values = new HashMap<String,String>();
            reader.beginObject();
            while (reader.hasNext()) {
                String name = reader.nextName();
                if (!Set.of("meaning","identifierScheme","temporalBasis","datatype","unit","subjectKind","offeredClass","dataset","schema","element","grain","interval","aggregationDuration","mappingRevision","mappingContext","mappingSelector","mappingOwnerRevision","mappingRole","container","collectionSlot","minimumValues","relativeSelector","minimumCollections","minimumObservations","maximumValues").contains(name))
                    throw new IllegalArgumentException("UNSUPPORTED_CRITERION");
                if (reader.peek()!=(Set.of("minimumValues","minimumCollections","minimumObservations","maximumValues").contains(name) ? JsonToken.NUMBER : JsonToken.STRING) || values.put(name,reader.nextString())!=null)
                    throw new IllegalArgumentException("MALFORMED_REQUEST");
            }
            reader.endObject();
            fields.add(new ContractCompatibility.Field(values.get("meaning"),values.get("identifierScheme"),
                    values.get("temporalBasis"),values.get("datatype"),values.get("unit"),values.get("subjectKind"),
                    Collections.disjoint(values.keySet(),Set.of("dataset","schema","element","grain","interval")) ? null :
                    new ContractCompatibility.DataPin(values.get("dataset"),values.get("schema"),values.get("element"),values.get("grain"),values.get("interval")),
                    Collections.disjoint(values.keySet(),Set.of("mappingRevision","mappingContext","mappingSelector","mappingOwnerRevision","mappingRole")) ? null :
                    new ContractCompatibility.MappingPin(values.get("mappingRevision"),values.get("mappingContext"),values.get("mappingSelector"),values.get("mappingOwnerRevision"),values.get("mappingRole")),values.get("offeredClass"),
                    Collections.disjoint(values.keySet(),Set.of("container","collectionSlot","minimumValues","relativeSelector","minimumCollections","minimumObservations","maximumValues")) ? null :
                    new ContractCompatibility.Member(values.get("container"),values.get("collectionSlot"),
                            Integer.parseInt(values.getOrDefault("minimumValues","1")),values.get("relativeSelector"),
                            Integer.parseInt(values.getOrDefault("minimumCollections","1")),Integer.parseInt(values.getOrDefault("minimumObservations","0")),
                            values.containsKey("maximumValues") ? Integer.valueOf(values.get("maximumValues")) : null),values.get("aggregationDuration")));
        }
        reader.endArray();
        return fields;
    }
}
