// SPDX-License-Identifier: Apache-2.0
package org.karabakom.registration;

import java.nio.file.*;
import java.net.*;
import java.security.*;
import javax.net.ssl.*;
import com.sun.net.httpserver.*;
import com.google.gson.JsonObject;
import org.karabakom.setup.*;
import org.karabakom.persistence.*;

/** Exercises a new owner process against independent persistent custody mounts. */
public class AiRecreationCheck {
    /** Prepare once then verify after container recreation with read-only keys. */
    public static void main(String[] args) throws Exception {
        Path config = Path.of("/installation");
        Installation install = new Installation(config);
        boolean prepare = args[0].equals("prepare");
        if (args[0].equals("prepare")) {
            Files.writeString(config.resolve("karabakom.yaml"), """
                    karabakom:
                      setup: {version: 1}
                      persistence: {version: 1, type: tdb2, directory: db}
                    """, StandardOpenOption.CREATE_NEW);
            install.apply();
            String epoch = AiMaterial.prepare(config);
            Path copy = Path.of("/escrow", epoch);
            AiMaterial.publish(copy, Files.readAllBytes(Path.of("/keys", epoch)));
            Tdb2KnowledgeStore.create(install).close();
            AiCustody.main(new String[] {"initialize", config.toString(), epoch, copy.toString()});
        }
        var server = fixture();
        try (var store = Tdb2KnowledgeStore.openOwned(install);
             var service = new AiProviders(store, config)) {
            Runnable admin = () -> {};
            if (prepare) {
                var body = new JsonObject();
                body.addProperty("name", "Container");
                body.addProperty("preset", "custom");
                body.addProperty("zone", "private");
                body.addProperty("model", "test");
                body.addProperty("endpoint", "https://ai.example:9443/v1");
                service.execute("create", "", 1, body, admin);
            }
            var list = service.execute("list", "", 0, new JsonObject(), admin);
            long revision = list.get("revision").getAsLong();
            var item = list.getAsJsonArray("items").get(0).getAsJsonObject();
            if (item.get("active").getAsBoolean() || item.get("credentialPresent").getAsBoolean() == prepare)
                throw new AssertionError();
            String id = item.get("id").getAsString();
            if (!prepare) {
                var test = new JsonObject();
                test.addProperty("confirm", true);
                test.addProperty("requestId", java.util.UUID.randomUUID().toString());
                var result = service.execute("inference", id, revision, test, admin);
                if (!"OK".equals(result.get("outcome").getAsString())) throw new AssertionError(result.get("outcome"));
                revision = result.get("revision").getAsLong();
            }
            var intent = service.execute("credential-intent", id, revision, new JsonObject(), admin);
            var candidate = new JsonObject();
            candidate.add("grant", intent.get("grant"));
            candidate.addProperty("secret", "synthetic-container-check-" + revision);
            var saved = service.execute("credential", id, revision, candidate, admin);
            exercise(service, saved, id, admin);
        } finally { server.stop(0); }
        if (!Files.isRegularFile(Path.of("/checkpoints/clean"))) throw new AssertionError();
        System.out.println("PASS " + args[0]);
    }

    private static void exercise(AiProviders service, JsonObject state, String id, Runnable admin) {
        var empty = new JsonObject();
        long revision = state.get("revision").getAsLong();
        var source = service.execute("get", id, revision, empty, admin).getAsJsonObject("item");
        long version = source.get("version").getAsLong();
        for (String op : java.util.List.of("connection", "models", "inference")) {
            var probe = new JsonObject();
            probe.addProperty("confirm", true);
            probe.addProperty("requestId", java.util.UUID.randomUUID().toString());
            state = service.execute(op, id, revision, probe, admin);
            if (!"OK".equals(state.get("outcome").getAsString()) || state.toString().contains("synthetic-container-check"))
                throw new AssertionError();
            if (op.equals("models") && !state.get("models").toString().equals("[\"test\"]")) throw new AssertionError();
            revision = state.get("revision").getAsLong();
        }
        var transition = new JsonObject();
        transition.add("generation", state.get("generation"));
        transition.addProperty("oldId", "");
        transition.addProperty("oldVersion", 0);
        transition.addProperty("newId", id);
        transition.addProperty("newVersion", version);
        state = service.execute("activate", id, revision++, transition, admin);
        if (!id.equals(state.get("active").getAsString())) throw new AssertionError();
        var name = new JsonObject();
        name.addProperty("name", "Shadow");
        var copy = service.execute("duplicate", id, revision++, name, admin).getAsJsonObject("item");
        if (copy.get("credentialPresent").getAsBoolean()) throw new AssertionError();
        String shadow = copy.get("id").getAsString();
        for (String key : java.util.List.of("preset", "endpoint", "zone", "model")) name.add(key, source.get(key));
        name.addProperty("model", "different");
        service.execute("update", shadow, revision++, name, admin);
        name.addProperty("model", "test");
        service.execute("update", shadow, revision++, name, admin);
        var intent = service.execute("credential-intent", shadow, revision, empty, admin);
        var credential = new JsonObject();
        credential.add("grant", intent.get("grant"));
        credential.addProperty("secret", "synthetic-container-check-shadow");
        service.execute("credential", shadow, revision++, credential, admin);
        service.execute("revoke", shadow, revision++, empty, admin);
        service.execute("delete", shadow, revision++, empty, admin);
        transition.add("generation", state.get("generation"));
        transition.addProperty("oldId", id);
        transition.addProperty("oldVersion", version);
        transition.addProperty("newId", "");
        transition.addProperty("newVersion", 0);
        if (!service.execute("deactivate", "", revision++, transition, admin).get("active").isJsonNull())
            throw new AssertionError();
        var page = new JsonObject();
        page.addProperty("limit", 100);
        String audit = service.execute("audit", "", revision, page, admin).toString();
        if (!audit.contains(shadow) || audit.contains("synthetic-container-check")) throw new AssertionError();
    }

    private static HttpsServer fixture() throws Exception {
        var address = NetworkInterface.networkInterfaces().flatMap(NetworkInterface::inetAddresses)
                .filter(ip -> ip instanceof Inet4Address && ip.isSiteLocalAddress()).findFirst().orElseThrow();
        var password = "disposable-fixture".toCharArray();
        var keys = KeyStore.getInstance(Path.of("/check/fixture.p12").toFile(), password);
        byte[] cert = keys.getCertificate("fixture").getEncoded();
        String hash = java.util.HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(cert));
        Files.write(Path.of("/tmp", hash + ".pem"), cert);
        Files.writeString(Path.of("/tmp/grants"), "custom https://ai.example:9443/v1 test private "
                + address.getHostAddress() + " " + hash + " test bearer max_tokens allow");
        var managers = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
        managers.init(keys, password);
        var context = SSLContext.getInstance("TLS");
        context.init(managers.getKeyManagers(), null, null);
        var server = HttpsServer.create(new InetSocketAddress(address, 9443), 0);
        server.setHttpsConfigurator(new HttpsConfigurator(context));
        server.createContext("/v1/models", exchange -> {
            try (exchange) {
                String echo = exchange.getRequestHeaders().getFirst("Authorization").substring(7);
                byte[] data = ("{\"data\":[{\"id\":\"test\"},{\"id\":\"" + echo + "\"}]}")
                        .getBytes(java.nio.charset.StandardCharsets.US_ASCII);
                exchange.getResponseHeaders().set("Content-Type", "application/json");
                exchange.sendResponseHeaders(200, data.length);
                exchange.getResponseBody().write(data);
            }
        });
        server.createContext("/v1/chat/completions", exchange -> {
            try (exchange) {
                if (!exchange.getRequestHeaders().getFirst("Authorization").startsWith("Bearer synthetic-container-check-"))
                    throw new AssertionError();
                exchange.getRequestBody().readNBytes(512);
                byte[] data = "{\"choices\":[{\"message\":{\"content\":\"OK\"}}]}".getBytes(java.nio.charset.StandardCharsets.US_ASCII);
                exchange.getResponseHeaders().set("Content-Type", "application/json");
                exchange.sendResponseHeaders(200, data.length);
                exchange.getResponseBody().write(data);
            }
        });
        server.start();
        return server;
    }
}
