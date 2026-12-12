// SPDX-License-Identifier: Apache-2.0
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.nimbusds.jose.jwk.JWKSet;
import java.net.URI;
import java.net.ServerSocket;
import java.net.InetAddress;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/** Proves a failed live source request cannot alter an already published installation. */
public final class PackagedAcquisitionFailureCheck {
    private PackagedAcquisitionFailureCheck() {}

    public static void main(String[] args) throws Exception {
        Path directory = Path.of(args[0]);
        int port;
        try (var socket = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            port = socket.getLocalPort();
        }
        var server = new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                "-Xmx3g", "-cp", System.getProperty("java.class.path"), "RegistrationCheck",
                "--serve", directory.toString(), Integer.toString(port), "https")
                .redirectError(ProcessBuilder.Redirect.INHERIT)
                .redirectOutput(ProcessBuilder.Redirect.INHERIT).start();
        try {
            System.setProperty("javax.net.ssl.trustStore", System.getenv("OPENAPI_TRUST_STORE"));
            System.setProperty("javax.net.ssl.trustStorePassword", Files.readString(
                    Path.of(System.getenv("KARABAKOM_TLS_PASSWORD_FILE"))));
            var client = HttpClient.newHttpClient();
            var base = URI.create("https://127.0.0.1:" + port);
            boolean ready = false;
            for (int attempt = 0; attempt < 1200 && server.isAlive(); attempt++) {
                try {
                    var response = client.send(HttpRequest.newBuilder(base.resolve("/api/v1/registration-context"))
                            .GET().build(), HttpResponse.BodyHandlers.discarding());
                    if (response.statusCode() == 401) { ready = true; break; }
                } catch (java.io.IOException starting) { Thread.sleep(100); }
            }
            if (!ready) throw new AssertionError("Packaged Server unavailable");
            var key = JWKSet.parse(Files.readString(directory.resolve("reviewer-key.json")))
                    .getKeys().getFirst().toRSAKey();
            var body = new JsonObject();
            body.add("source", JsonParser.parseString(Files.readString(directory.resolve("openapi-source.json"))));
            body.addProperty("attempt", UUID.randomUUID().toString());
            body.addProperty("revision", "1");
            body.addProperty("key", "unavailable-source");
            var request = HttpRequest.newBuilder(base.resolve("/api/v1/registrations/openapi/acquire"))
                    .header("Authorization", "Bearer " + RegistrationCheck.token(key, "api-client", "api",
                            "registration:submit registration:read integration:write integration:read"))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body.toString())).build();
            var response = client.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 400) throw new AssertionError("Unavailable source was admitted");
            System.out.println("ACQUISITION FAILURE ISOLATED status=" + response.statusCode());
        } finally {
            server.destroy();
            if (!server.waitFor(15, TimeUnit.SECONDS)) server.destroyForcibly();
        }
    }
}
