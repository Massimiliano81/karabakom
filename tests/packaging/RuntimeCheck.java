// SPDX-License-Identifier: Apache-2.0
import java.net.URI;
import java.net.http.*;
import java.util.Set;
import org.karabakom.provider.*;

/** Independent HTTPS consumer of a real published fixture. All generations and credentials
 * remain in the process. Separate replicas must survive delayed calls from their peers. */
class RuntimeCheck {
    public static void main(String[] args) throws Exception {
        var config = new ProviderConfiguration(URI.create(args[0]),args[1]);
        try (var client = new ProviderClient(config,(rejected,remaining) -> System.getenv("RUNTIME_TOKEN"))) {
            var instance = new ProviderClient.Instance("replica",args[1],args[2],refs(args[3]),refs(args[4]));
            if (args[5].equals("DISABLED")) {
                denied(403,() -> client.registerInstance(instance));
                return;
            }
            if (Set.of("ADMITTED","APPROVED","STALE","REJECTED").contains(args[5])) {
                try { client.registerInstance(instance); throw new AssertionError("Pending resource accepted"); }
                catch (ProviderException denied) { if (denied.status()!=422) throw denied; }
                return;
            }
            long start = System.nanoTime();
            var lease = client.registerInstance(instance);
            long registrationNanos = System.nanoTime()-start;
            if (!lease.status().provider().equals(args[6]) || !lease.equals(client.registerInstance(instance)))
                throw new AssertionError("Unstable registration");
            var second = client.registerInstance(new ProviderClient.Instance("second",args[1],args[2],refs(args[3]),refs(args[4])));
            if (lease.generation().equals(second.generation())) throw new AssertionError("Shared generation");
            if ("one".equals(args[6])) {
                for (String identity : Set.of("scope","unknown","reader","two")) {
                    try (var foreign = new ProviderClient(config,(old,time) -> System.getenv("TEST_"+identity))) {
                        denied(403,() -> foreign.registerInstance(instance));
                        if (identity.equals("two")) {
                            denied(404,() -> foreign.heartbeat(lease));
                            denied(404,() -> foreign.inspectInstance(instance));
                            foreign.deregister(lease);
                        }
                    }
                }
                denied(422,() -> client.registerInstance(new ProviderClient.Instance("wrong",args[1],args[2],
                        refs(args[3]),Set.of(args[2]))));
                try (var http = HttpClient.newHttpClient()) {
                    String path = "/api/v1/runtime/instances";
                    String token = System.getenv("RUNTIME_TOKEN");
                    for (String body : Set.of("{\"provider\":\"two\"}","{\"endpoint\":\"https://example.invalid\"}",
                            "{\"instanceId\":\"a\",\"instanceId\":\"b\"}","{\"publish\":true}")) {
                        var request = HttpRequest.newBuilder(config.origin().resolve(path)).header("Authorization","Bearer "+token)
                                .header("Content-Type","application/json").POST(HttpRequest.BodyPublishers.ofString(body)).build();
                        if (http.send(request,HttpResponse.BodyHandlers.discarding()).statusCode()!=400) throw new AssertionError("Invalid metadata accepted");
                    }
                    var anonymous = HttpRequest.newBuilder(config.origin().resolve(path+"/replica")).build();
                    if (http.send(anonymous,HttpResponse.BodyHandlers.discarding()).statusCode()!=401) throw new AssertionError("Anonymous access");
                }
            }
            start = System.nanoTime();
            client.heartbeat(lease);
            long renewalNanos = System.nanoTime()-start;
            start = System.nanoTime();
            client.inspectInstance(instance);
            System.out.printf("RUNTIME_HTTPS provider=%s registerNs=%d heartbeatNs=%d inspectNs=%d%n",
                    args[6],registrationNanos,renewalNanos,System.nanoTime()-start);
            client.deregister(lease);
            client.deregister(lease);
            var replacement = client.registerInstance(instance);
            try { client.heartbeat(lease); throw new AssertionError("Stale renewal"); }
            catch (ProviderException denied) { if (denied.status()!=409) throw denied; }
            try { client.deregister(lease); throw new AssertionError("Stale removal"); }
            catch (ProviderException denied) { if (denied.status()!=409) throw denied; }
            client.deregister(replacement);
            client.deregister(second);
            // Keep one replica for the controller's simultaneous multi-provider inspection.
            client.registerInstance(new ProviderClient.Instance("coexist",args[1],args[2],refs(args[3]),refs(args[4])));
            if (args[6].equals("four")) checkAdmission(config);
            System.out.println("RUNTIME verified "+args[6]);
        }
    }

    /** Saturate the registration bucket and confirm that inspection remains admitted. */
    private static void checkAdmission(ProviderConfiguration config) throws Exception {
        try (var http = HttpClient.newHttpClient()) {
            var uri = config.origin().resolve("/api/v1/runtime/instances");
            var request = HttpRequest.newBuilder(uri).header("Authorization","Bearer "+System.getenv("RUNTIME_TOKEN"))
                    .header("Content-Type","application/json");
            var huge = request.POST(HttpRequest.BodyPublishers.ofString("x".repeat(8193))).build();
            if (http.send(huge,HttpResponse.BodyHandlers.discarding()).statusCode()!=413) throw new AssertionError("Oversized envelope");
            var bad = request.POST(HttpRequest.BodyPublishers.ofString("{}")).build();
            boolean throttled=false;
            for (int attempt=0;attempt<=30;attempt++) {
                int status=http.send(bad,HttpResponse.BodyHandlers.discarding()).statusCode();
                if (status==429) { throttled=true; break; }
                if (status!=400) throw new AssertionError("Unexpected malformed registration status "+status);
            }
            if (!throttled) throw new AssertionError("Runtime rate limit missing");
            var read = HttpRequest.newBuilder(config.origin().resolve("/api/v1/runtime/instances/coexist"))
                    .header("Authorization","Bearer "+System.getenv("RUNTIME_TOKEN")).build();
            if (http.send(read,HttpResponse.BodyHandlers.discarding()).statusCode()!=200) throw new AssertionError("Runtime workload starvation");
        }
    }

    interface Request { void run() throws Exception; }
    private static void denied(int status,Request request) throws Exception {
        try { request.run(); throw new AssertionError("Expected HTTP "+status); }
        catch (ProviderException denied) { if (denied.status()!=status) throw denied; }
    }

    private static Set<String> refs(String value) { return value.isEmpty() ? Set.of() : Set.copyOf(java.util.List.of(value.split(","))); }
}
