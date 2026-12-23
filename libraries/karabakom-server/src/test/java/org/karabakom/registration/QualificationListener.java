// SPDX-License-Identifier: Apache-2.0
package org.karabakom.registration;

import com.sun.net.httpserver.HttpServer;
import java.net.*;
import java.net.http.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

/** Synthetic loopback listener exercising the production admission and receipt codec. */
public final class QualificationListener {
    private QualificationListener() {}

    /** Submit an authenticated fixture and verify an exact retry preserves its receipt. */
    public static UUID submit(RegistrationService service, RegistrationService.Management registry,
            String token, String path, String composition, byte[] document) throws Exception {
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1",0),8);
        try (var workers = java.util.concurrent.Executors.newFixedThreadPool(2);
             var client = HttpClient.newHttpClient()) {
            server.setExecutor(workers);
            server.createContext("/",new RegistrationHttp(service,registry,null)::handle);
            server.start();
            var uri = URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/api/v1/registrations" + path);
            var request = HttpRequest.newBuilder(uri).timeout(java.time.Duration.ofSeconds(30))
                    .header("Authorization","Bearer " + token)
                    .header("Content-Type",path.isEmpty() ? "application/n-quads" : "application/json");
            if (path.isEmpty()) request.header("Registration-Version","1").header("Ontology-Composition",composition)
                    .header("Idempotency-Key","native-gap");
            var post = request.POST(HttpRequest.BodyPublishers.ofByteArray(document)).build();
            UUID id = null;
            String location = null;
            for (int status : List.of(202,200)) {
                long started = System.nanoTime();
                var response = client.send(post,HttpResponse.BodyHandlers.ofString());
                System.out.printf(Locale.ROOT,"INTAKE %s %d ms=%.2f%n",path,status,(System.nanoTime()-started)/1e6);
                assertEquals(status,response.statusCode(),response.body());
                var receipt = com.google.gson.JsonParser.parseString(response.body()).getAsJsonObject();
                if (id == null) {
                    assertEquals("PRIVATE_QUALIFICATION",receipt.get("status").getAsString());
                    location = receipt.get("location").getAsString();
                    id = UUID.fromString(receipt.get("registrationId").getAsString());
                }
                assertEquals(id.toString(),receipt.get("registrationId").getAsString());
                assertEquals(location,receipt.get("location").getAsString());
                assertEquals(location,response.headers().firstValue("Location").orElseThrow());
            }
            // Race exact replays within the two permits held by RegistrationHttp.
            var retries = java.util.stream.IntStream.range(0,2)
                    .mapToObj(index -> client.sendAsync(post,HttpResponse.BodyHandlers.ofString())).toList();
            for (var retry : retries) {
                var response = retry.get(35,java.util.concurrent.TimeUnit.SECONDS);
                assertEquals(200,response.statusCode(),response.body());
                var receipt = com.google.gson.JsonParser.parseString(response.body()).getAsJsonObject();
                assertEquals(id.toString(),receipt.get("registrationId").getAsString());
                assertEquals(location,response.headers().firstValue("Location").orElseThrow());
            }
            return id;
        } finally { server.stop(0); }
    }
}
