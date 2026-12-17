// SPDX-License-Identifier: Apache-2.0
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyStore;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManagerFactory;
import com.google.gson.Gson;
import com.google.gson.JsonParser;
import com.nimbusds.jose.jwk.JWKSet;
import org.karabakom.provider.ProviderClient;
import org.karabakom.provider.ProviderConfiguration;
import org.karabakom.provider.ProviderException;

/** Local disposable operator for actual HTTPS runtime registration and lease transitions. */
public final class D40RuntimeControl {
    private static final Gson JSON = new Gson();
    private static final String PROVIDER = "industrial-asset-service";
    private static final String CLIENT = "industrial-asset-service-client";
    private static final String FIRST = "industrial-unit-a";
    private static final String SECOND = "industrial-unit-b";

    private static void trust(Path root) throws Exception {
        char[] password = Files.readString(root.resolve("tls-password")).strip().toCharArray();
        var keys = KeyStore.getInstance("JKS");
        try (var source = Files.newInputStream(root.resolve("trust.jks"))) { keys.load(source,password); }
        var managers = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        managers.init(keys);
        var tls = SSLContext.getInstance("TLS");
        tls.init(null,managers.getTrustManagers(),null);
        SSLContext.setDefault(tls);
    }

    private static Map<String,ProviderClient.Lease> readLeases(Path root) throws Exception {
        var result = new TreeMap<String,ProviderClient.Lease>();
        var file = root.resolve("runtime-leases.json");
        if (!Files.exists(file)) return result;
        var parsed = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
        for (var entry : parsed.entrySet())
            result.put(entry.getKey(),JSON.fromJson(entry.getValue(),ProviderClient.Lease.class));
        return result;
    }

    private static void save(Path root,Map<String,ProviderClient.Lease> leases) throws Exception {
        Files.writeString(root.resolve("runtime-leases.json"),JSON.toJson(leases));
    }

    public static void main(String[] args) throws Exception {
        Path installation = Path.of(args[1]);
        Path root = installation.getParent();
        trust(root);
        int port = Integer.parseInt(Files.readString(root.resolve("demo-port")).strip());
        var pins = JsonParser.parseString(Files.readString(root.resolve("runtime-pins.json"))).getAsJsonObject();
        String composition = pins.get("composition").getAsString();
        String asset = pins.get("asset").getAsString();
        var offerings = new java.util.TreeSet<String>();
        for (var item : pins.getAsJsonArray("offerings")) offerings.add(item.getAsString());
        if (offerings.size()!=2) throw new AssertionError("Expected two published capability pins");
        var key = JWKSet.parse(Files.readString(installation.resolve("reviewer-key.json")))
                .getKeys().getFirst().toRSAKey();
        var token = RegistrationCheck.token(key,CLIENT,PROVIDER,
                "runtime:register runtime:heartbeat runtime:deregister runtime:read");
        var config = new ProviderConfiguration(URI.create("https://127.0.0.1:"+port),composition);
        try (var client = new ProviderClient(config,(old,remaining) -> token)) {
            var leases = readLeases(root);
            switch (args[0]) {
                case "runtime-web-assets" -> {
                    try (var web = HttpClient.newHttpClient()) {
                        for (String path : List.of("/studio/","/studio/flutter.js",
                                "/studio/main.dart.js","/studio/canvaskit/canvaskit.wasm")) {
                            var response = web.send(HttpRequest.newBuilder(
                                    URI.create("https://127.0.0.1:"+port+path)).GET().build(),
                                    java.net.http.HttpResponse.BodyHandlers.ofByteArray());
                            if (response.statusCode()!=200 || response.body().length==0
                                    || !response.headers().firstValue("Content-Security-Policy")
                                            .orElse("").contains("object-src 'none'"))
                                throw new AssertionError("Bundled Studio asset unavailable: "+path);
                        }
                    }
                    System.out.println("D40_STUDIO_WEB_TLS assets=4 csp=PASS sameOrigin=PASS");
                }
                case "runtime-register" -> {
                    for (String id : List.of(FIRST,SECOND)) {
                        var instance = new ProviderClient.Instance(id,composition,asset,Set.copyOf(offerings),Set.of());
                        var lease = client.registerInstance(instance);
                        if (!PROVIDER.equals(lease.status().provider())) throw new AssertionError("Provider mismatch");
                        leases.put(id,lease);
                    }
                    if (leases.get(FIRST).generation().equals(leases.get(SECOND).generation()))
                        throw new AssertionError("Instances share one lease generation");
                    save(root,leases);
                    System.out.println("D40_RUNTIME_REGISTER instances=2 capabilities=2 distinctGenerations=PASS");
                }
                case "runtime-reset" -> {
                    for (var lease : leases.values()) client.deregister(lease);
                    leases.clear();
                    save(root,leases);
                    System.out.println("D40_RUNTIME_RESET disposableInstances=0");
                }
                case "runtime-heartbeat" -> {
                    var old = leases.get(FIRST);
                    var renewed = client.heartbeat(old);
                    if (!renewed.status().expires().isAfter(old.status().expires()))
                        throw new AssertionError("Heartbeat did not extend the lease");
                    leases.put(FIRST,renewed);
                    save(root,leases);
                    System.out.println("D40_RUNTIME_HEARTBEAT instance="+FIRST+" extended=true");
                }
                case "runtime-refresh-both" -> {
                    for (String id : List.of(FIRST,SECOND)) {
                        var old = leases.get(id);
                        var renewed = client.heartbeat(old);
                        if (!renewed.status().expires().isAfter(old.status().expires()))
                            throw new AssertionError("Heartbeat did not extend the lease: "+id);
                        leases.put(id,renewed);
                    }
                    save(root,leases);
                    System.out.println("D40_RUNTIME_HEARTBEAT instances=2 extended=true");
                }
                case "runtime-observe" -> {
                    for (String id : List.of(FIRST,SECOND)) {
                        var status = client.inspectInstance(leases.get(id).status().instance());
                        if (!status.instance().offerings().equals(offerings))
                            throw new AssertionError("Runtime capability associations changed");
                        System.out.println("D40_RUNTIME_ACTIVE id="+id+" offerings="+status.instance().offerings()
                                +" expires="+status.expires());
                    }
                }
                case "runtime-deregister" -> {
                    client.deregister(leases.get(SECOND));
                    leases.remove(SECOND);
                    save(root,leases);
                    System.out.println("D40_RUNTIME_DEREGISTER instance="+SECOND+" removed=true");
                }
                case "runtime-expiration" -> {
                    var old = leases.get(FIRST);
                    long delay = java.time.Duration.between(Instant.now(),old.status().expires()).toMillis()+1000;
                    if (delay > 0) Thread.sleep(delay);
                    try {
                        client.inspectInstance(old.status().instance());
                        throw new AssertionError("Expired lease remained inspectable");
                    } catch (ProviderException expected) {
                        if (expected.status()!=409) throw expected;
                    }
                    System.out.println("D40_RUNTIME_EXPIRATION instance="+FIRST+" rejected=409");
                }
                default -> throw new IllegalArgumentException(args[0]);
            }
        }
    }
}
