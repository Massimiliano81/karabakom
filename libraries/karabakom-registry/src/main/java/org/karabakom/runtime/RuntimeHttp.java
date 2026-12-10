// SPDX-License-Identifier: Apache-2.0
package org.karabakom.runtime;

import com.google.gson.Strictness;
import com.google.gson.stream.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.*;
import org.karabakom.registry.SemanticRegistry;
import org.karabakom.registration.*;
import org.karabakom.persistence.PublishedMembership;
import org.karabakom.setup.*;
import org.karabakom.security.ResourceServer.Principal;

/** Direct HTTPS assembly for one explicitly enabled runtime registry. The existing
 * transport owns authentication, TLS and request deadlines. This adapter accepts only
 * reference identifiers. The registrar and other runtime requests have separate
 * minute budgets under the installation's shared ceiling. */
public class RuntimeHttp implements RegistrationService.RuntimeRoutes {
    private static final String COLLECTION = "/api/v1/runtime/instances";
    private final RuntimeRegistry registry;
    private final RuntimePolicy policy;
    private int registrations,others;

    /** Share this runtime adapter and its lease registry with an extended TLS assembly. */
    protected RuntimeHttp(RuntimeRegistry registry,RuntimePolicy policy) {
        this.registry = registry;
        this.policy = policy;
    }

    /** Start the single HTTPS listener with both semantic governance and runtime routes. */
    public static void main(String[] args) throws IOException {
        if (args.length != 3 || !"https".equals(args[2])) throw new IllegalArgumentException("Expected installation, port and https");
        var policy = new Installation(Path.of(args[0])).runtimePolicy().filter(RuntimePolicy::enabled)
                .orElseThrow(() -> new IllegalArgumentException("RUNTIME_DISABLED"));
        RegistrationHttp.start(args,SemanticRegistry::fromStorage,(security,store,owners) ->
                new RuntimeHttp(new RuntimeRegistry((PublishedMembership)store,security,owners,policy),policy));
    }

    @Override public int requestBytes() { return policy.requestBytes(); }

    @Override public synchronized boolean admit(String method,boolean newWindow) {
        if (newWindow) { registrations=0; others=0; }
        if (method == null) return true;
        if ("POST".equals(method)) {
            if (registrations >= policy.registrationsPerMinute()) return false;
            registrations++;
        } else {
            if (others >= policy.heartbeatsPerMinute()) return false;
            others++;
        }
        return true;
    }

    @Override public Object execute(Principal caller,String method,String path,String generation,byte[] bytes,UUID correlation) {
        if (COLLECTION.equals(path)) {
            if (!"POST".equals(method)) throw new IllegalArgumentException("METHOD_NOT_ALLOWED");
            var instance = parse(bytes);
            return receipt(registry.register(caller,instance,correlation));
        }
        if (!path.startsWith(COLLECTION+"/")) throw new NoSuchElementException();
        var parts = path.substring(COLLECTION.length()+1).split("/",-1);
        String id = parts[0];
        if (!id.matches("[A-Za-z0-9_-]{1,128}") || id.length() > policy.identifierLength())
            throw new IllegalArgumentException("INVALID_INSTANCE");
        if (parts.length == 2 && "heartbeat".equals(parts[1]) && "PUT".equals(method))
            return receipt(registry.renew(caller,id,generation(generation),correlation));
        if (parts.length != 1) throw new NoSuchElementException();
        if ("GET".equals(method)) {
            var state = registry.inspect(caller,id,correlation);
            return Map.of("instance",state.instance(),"provider",state.provider(),"expires",state.expires().toString(),
                    "snapshot",state.snapshot(),"state",state.state());
        }
        if ("DELETE".equals(method)) {
            registry.remove(caller,id,generation(generation),correlation);
            return Map.of("instanceId",id,"state","DEREGISTERED");
        }
        throw new IllegalArgumentException("METHOD_NOT_ALLOWED");
    }

    private Object receipt(RuntimeStore.Lease lease) {
        return Map.of("provider",lease.provider(),"instance",lease.instance(),"generation",lease.generation(),
                "registered",lease.registered().toString(),"heartbeat",lease.heartbeat().toString(),
                "expires",lease.expires().toString(),"snapshot",lease.snapshot(),"state","ACTIVE",
                "heartbeatSeconds",policy.heartbeatSeconds());
    }

    private static UUID generation(String value) {
        if (value == null || !value.matches("[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}"))
            throw new IllegalArgumentException("INVALID_GENERATION");
        return UUID.fromString(value);
    }

    private RuntimeInstance parse(byte[] bytes) {
        var seen = new HashSet<String>();
        String id=null,composition=null,asset=null;
        Set<String> offerings=Set.of(),bindings=Set.of();
        try (var reader = new JsonReader(new InputStreamReader(new ByteArrayInputStream(bytes),StandardCharsets.UTF_8.newDecoder()))) {
            reader.setStrictness(Strictness.STRICT);
            reader.beginObject();
            while (reader.hasNext()) {
                String name = reader.nextName();
                if (!seen.add(name)) throw new IllegalArgumentException("INVALID_METADATA");
                switch (name) {
                    case "instanceId" -> id=string(reader);
                    case "composition" -> composition=string(reader);
                    case "asset" -> asset=string(reader);
                    case "offerings" -> offerings=refs(reader,policy.offerings());
                    case "bindings" -> bindings=refs(reader,policy.bindings());
                    case "endpoint" -> throw new IllegalArgumentException("ENDPOINT_OVERRIDE");
                    default -> throw new IllegalArgumentException("INVALID_METADATA");
                }
            }
            reader.endObject();
            if (reader.peek()!=JsonToken.END_DOCUMENT) throw new IllegalArgumentException("INVALID_METADATA");
            return new RuntimeInstance(id,composition,asset,offerings,bindings);
        } catch (IOException | IllegalStateException malformed) { throw new IllegalArgumentException("INVALID_METADATA"); }
    }

    private static String string(JsonReader reader) throws IOException {
        if (reader.peek()!=JsonToken.STRING) throw new IllegalArgumentException("INVALID_METADATA");
        return reader.nextString();
    }

    private static Set<String> refs(JsonReader reader,int maximum) throws IOException {
        var result = new HashSet<String>();
        reader.beginArray();
        while (reader.hasNext()) {
            if (result.size() >= maximum || !result.add(string(reader))) throw new IllegalArgumentException("RUNTIME_LIMIT");
        }
        reader.endArray();
        return result;
    }

    @Override public void close() { registry.close(); }
}
