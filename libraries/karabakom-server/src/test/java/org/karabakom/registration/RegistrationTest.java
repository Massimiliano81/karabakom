// SPDX-License-Identifier: Apache-2.0
package org.karabakom.registration;

import com.google.gson.JsonParser;
import com.nimbusds.jose.*;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.*;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.*;
import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import org.apache.jena.rdf.model.ModelFactory;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.karabakom.persistence.*;
import org.karabakom.setup.Installation;
import static org.junit.jupiter.api.Assertions.*;

/** Exercises a dedicated HTTP process with a generated machine issuer. Reopening the
 * same database from the test process verifies stored payload bytes independently of
 * HTTP projections. Every process and directory is owned by a single test. */
class RegistrationTest {
    @TempDir Path directory;
    private static final String ASSET = "urn:fixture:native:asset", REV = ASSET+":v1";
    private static final String GRAPH = "<urn:registration:assertions> .\n";
    private static final String TYPE = "<http://www.w3.org/1999/02/22-rdf-syntax-ns#type>";
    private static String quad(String s, String p, String o) { return "<"+s+"> "+p+" "+o+" "+GRAPH; }
    private static final String BODY = quad(ASSET, TYPE, "<"+SubmissionPolicy.ROOT+"asset/Application>")
            + quad(REV, TYPE, "<"+SubmissionPolicy.ROOT+"core/ResourceVersion>")
            + quad(REV, "<"+SubmissionPolicy.ROOT+"core/isVersionOf>", "<"+ASSET+">")
            + quad(REV, "<"+SubmissionPolicy.ROOT+"core/versionIdentifier>", "\"1\"");
    private static final String YAML = """
                karabakom:
                  setup: {version: 1}
                  persistence: {version: 1, type: tdb2, directory: db}
                  security:
                    version: 1
                    authentication: {type: oauth2-jwt, issuer-uri: https://issuer.example, audience: test, principal-claim: client_id, jwks-file: keys.json}
                    authorization:
                      providers:
                        native: {principal: native, enabled: true, permissions: ['registration:submit','registration:read','registration:context:read'], allowed-resource-namespaces: ['urn:fixture:native:']}
                        other: {principal: other, enabled: true, permissions: ['registration:read'], allowed-resource-namespaces: ['urn:fixture:other:']}
                  registration:
                    version: 1
                    assignments: {'urn:fixture:native:asset': native, 'urn:fixture:native:asset:v1': native, 'urn:fixture:native:asset:v2': native, 'urn:fixture:other:asset': other, 'urn:fixture:nativeX:new': native}
                """;
    private HttpClient http = HttpClient.newHttpClient();
    private Process child;
    private URI base;
    private String composition, token;

    @ParameterizedTest
    @ValueSource(strings = {"_:hidden", "<http://www.w3.org/2002/07/owl#Class>",
            "<http://www.w3.org/ns/shacl#NodeShape>", "<https://unselected.example/NewClass>"})
    void rejectsUnsupportedTypes(String type) {
        var model = ModelFactory.createDefaultModel();
        try { assertThrows(RuntimeException.class, () -> new SubmissionPolicy().parse(
                (BODY+quad(REV,TYPE,type)).getBytes(StandardCharsets.UTF_8),model)); }
        finally { model.close(); }
    }

    @ParameterizedTest
    @ValueSource(strings = {"<<( <urn:test:s> <urn:test:p> <urn:test:o> )>>", "\"value\"@en--ltr"})
    void rejectsRdf12Terms(String term) {
        var model=ModelFactory.createDefaultModel();
        try { assertThrows(RuntimeException.class, () -> new SubmissionPolicy().parse((BODY+
                quad(ASSET,"<http://www.w3.org/2000/01/rdf-schema#label>",term)).getBytes(StandardCharsets.UTF_8),model)); }
        finally { model.close(); }
    }

    @Test void protectedStartupRequiresValidInstallationAndTransportMode() throws Exception {
        Files.writeString(directory.resolve("karabakom.yaml"), "karabakom: {setup: {version: 1}}");
        assertThrows(IllegalArgumentException.class, () -> RegistrationService.open(directory));
        assertThrows(IllegalArgumentException.class, () -> RegistrationHttp.main(new String[]{
                directory.toString(),"8090","external-plaintext"}));
    }

    @Test void freshBootstrapHasOnlyAdministrativeAndOptionalStudioRoutes() throws Exception {
        var directoryAcl = Files.getFileAttributeView(directory, java.nio.file.attribute.AclFileAttributeView.class);
        if (directoryAcl != null) directoryAcl.setAcl(List.of(java.nio.file.attribute.AclEntry.newBuilder()
                .setType(java.nio.file.attribute.AclEntryType.ALLOW).setPrincipal(directoryAcl.getOwner())
                .setPermissions(java.nio.file.attribute.AclEntryPermission.values()).build()));
        else Files.setPosixFilePermissions(directory, java.nio.file.attribute.PosixFilePermissions.fromString("rwx------"));
        var password = directory.resolve("password");
        Files.writeString(password, UUID.randomUUID().toString());
        var serverKeys = directory.resolve("server.p12");
        int generated = new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", "keytool").toString(),
                "-genkeypair", "-alias", "server", "-keyalg", "RSA", "-keysize", "2048",
                "-storetype", "PKCS12", "-keystore", serverKeys.toString(), "-storepass:file", password.toString(),
                "-dname", "CN=localhost", "-ext", "SAN=dns:localhost", "-validity", "2")
                .redirectErrorStream(true).redirectOutput(directory.resolve("bootstrap-keytool.log").toFile()).start().waitFor();
        assertEquals(0, generated);
        var keys = java.security.KeyStore.getInstance(serverKeys.toFile(), Files.readString(password).toCharArray());
        var anchors = java.security.KeyStore.getInstance("PKCS12");
        anchors.load(null, null);
        anchors.setCertificateEntry("test-server", keys.getCertificate("server"));
        var trust = javax.net.ssl.TrustManagerFactory.getInstance(javax.net.ssl.TrustManagerFactory.getDefaultAlgorithm());
        trust.init(anchors);
        var tls = javax.net.ssl.SSLContext.getInstance("TLS");
        tls.init(null, trust.getTrustManagers(), null);
        http = HttpClient.newBuilder().sslContext(tls).build();
        Files.writeString(directory.resolve("karabakom.yaml"), """
                karabakom:
                  setup: {version: 1}
                  administration: {version: 1, bootstrap: true, verifier-file: admin-verifier.json}
                """);
        var studioAssets = Files.createDirectory(directory.resolve("studio-web"));
        Files.writeString(studioAssets.resolve("index.html"), "studio document");
        Files.writeString(studioAssets.resolve("main.dart.js"), "// compiled Flutter placeholder");
        Files.writeString(studioAssets.resolve("auth.html"), "callback document");
        Files.writeString(studioAssets.resolve("auth.js"), "// callback placeholder");
        new Installation(directory).apply();
        org.karabakom.setup.LocalAdministrator.initialize(directory);
        String secret = org.karabakom.setup.LocalAdministrator.takeSecret(directory).strip();
        int port;
        try (var socket = new java.net.ServerSocket(0, 1, InetAddress.getLoopbackAddress())) { port = socket.getLocalPort(); }
        var launcher = new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                "-Xmx2g", "-cp", System.getProperty("java.class.path"), RegistrationHttp.class.getName(),
                directory.toString(), Integer.toString(port), "https");
        launcher.environment().put("KARABAKOM_TLS_BIND", "127.0.0.1");
        launcher.environment().put("KARABAKOM_TLS_KEYSTORE", serverKeys.toString());
        launcher.environment().put("KARABAKOM_TLS_PASSWORD_FILE", password.toString());
        launcher.environment().put("KARABAKOM_STUDIO_ASSETS", studioAssets.toString());
        child = launcher.redirectErrorStream(true).redirectOutput(directory.resolve("bootstrap-child.log").toFile()).start();
        base = URI.create("https://localhost:" + port);
        HttpResponse<String> status = null;
        for (int i = 0; i < 300; i++) {
            if (!child.isAlive()) fail("Bootstrap process exited");
            try {
                status = http.send(HttpRequest.newBuilder(base.resolve("/api/v1/admin/status")).GET().build(),
                        HttpResponse.BodyHandlers.ofString());
                break;
            } catch (java.io.IOException starting) { Thread.sleep(100); }
        }
        assertNotNull(status);
        assertEquals(401, status.statusCode());
        assertHealth(false);
        var configuration = http.send(HttpRequest.newBuilder(base.resolve("/api/v1/auth/configuration")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, configuration.statusCode());
        assertEquals("{\"bootstrap\":true}", configuration.body());
        assertEquals(404, http.send(HttpRequest.newBuilder(base.resolve("/api/v1/auth/session")).GET().build(),
                HttpResponse.BodyHandlers.discarding()).statusCode());
        var studioDocument = http.send(HttpRequest.newBuilder(base.resolve("/studio/")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, studioDocument.statusCode());
        assertEquals("studio document", studioDocument.body());
        assertEquals(200, http.send(HttpRequest.newBuilder(base.resolve("/studio/auth.html?code=opaque&state=opaque")).GET().build(),
                HttpResponse.BodyHandlers.discarding()).statusCode());
        assertEquals(404, http.send(HttpRequest.newBuilder(base.resolve("/studio/%2e%2e/karabakom.yaml")).GET().build(),
                HttpResponse.BodyHandlers.discarding()).statusCode());
        for (String denied : List.of("/.well-known/karabakom", "/api/v1/registrations", "/api/v1/discovery/search", "/api/v1/registry"))
            assertEquals(404, http.send(HttpRequest.newBuilder(base.resolve(denied)).GET().build(),
                    HttpResponse.BodyHandlers.ofString()).statusCode());
        var login = http.send(HttpRequest.newBuilder(base.resolve("/api/v1/admin/login"))
                .header("Content-Type", "text/plain").POST(HttpRequest.BodyPublishers.ofString(secret)).build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, login.statusCode());
        String session = JsonParser.parseString(login.body()).getAsJsonObject().get("session").getAsString();
        var administrator = http.send(HttpRequest.newBuilder(base.resolve("/api/v1/admin/status"))
                .header("Authorization", "Bearer " + session).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, administrator.statusCode());
        assertTrue(JsonParser.parseString(administrator.body()).getAsJsonObject()
                .getAsJsonArray("permissions").isEmpty());
        for (String denied : List.of("/api/v1/registry/registrations", "/api/v1/discovery/search",
                "/api/v1/discovery/concepts", "/api/v1/discovery/describe")) {
            assertEquals(404, http.send(HttpRequest.newBuilder(base.resolve(denied))
                    .header("Authorization", "Bearer " + session)
                    .header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString("{}")).build(),
                    HttpResponse.BodyHandlers.discarding()).statusCode());
        }
        assertFalse(Files.exists(directory.resolve("db")));
    }

    private String issue(RSAKey key, String client, String scope) throws Exception {
        return issue(key, client, scope, "https://issuer.example","test",Instant.now());
    }

    private String issue(RSAKey key, String client, String scope, String issuer, String audience, Instant now) throws Exception {
        var jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).type(new JOSEObjectType("at+jwt"))
                .keyID(key.getKeyID()).build(), new JWTClaimsSet.Builder().issuer(issuer)
                .audience(audience).subject(client).claim("client_id",client).claim("gty","client_credentials")
                .claim("scope",scope).issueTime(Date.from(now)).expirationTime(Date.from(now.plusSeconds(600))).build());
        jwt.sign(new RSASSASigner(key));
        return jwt.serialize();
    }

    private String issueHuman(RSAKey key, String subject, String client, String scope,
            String issuer, String audience) throws Exception {
        var now = Instant.now();
        var jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).type(new JOSEObjectType("at+jwt"))
                .keyID(key.getKeyID()).build(), new JWTClaimsSet.Builder().issuer(issuer)
                .audience(audience).subject(subject).claim("client_id", client).claim("azp", client)
                .claim("gty", "authorization_code").claim("scope", scope)
                .issueTime(Date.from(now)).expirationTime(Date.from(now.plusSeconds(600))).build());
        jwt.sign(new RSASSASigner(key));
        return jwt.serialize();
    }

    private void assertHealth(boolean ready) throws Exception {
        var live = http.send(HttpRequest.newBuilder(base.resolve("/health/live")).build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, live.statusCode());
        assertEquals("{\"status\":\"UP\"}", live.body());
        var status = http.send(HttpRequest.newBuilder(base.resolve("/health/ready")).build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(ready ? 200 : 503, status.statusCode());
        assertEquals(ready ? "{\"status\":\"READY\"}" : "{\"status\":\"NOT_READY\"}", status.body());
        assertEquals("no-store", status.headers().firstValue("Cache-Control").orElseThrow());
        assertProbe(directory.resolve("server.p12"), ready ? 0 : 1);
    }

    private void assertProbe(Path identity, int expected) throws Exception {
        var probe = new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                "-Xmx48m", "-XX:ActiveProcessorCount=1", "-cp", System.getProperty("java.class.path"),
                HealthProbe.class.getName(), Integer.toString(base.getPort()));
        probe.environment().put("KARABAKOM_TLS_KEYSTORE", identity.toString());
        probe.environment().put("KARABAKOM_TLS_PASSWORD_FILE", directory.resolve("password").toString());
        var process = probe.redirectErrorStream(true).start();
        try {
            assertTrue(process.waitFor(10, TimeUnit.SECONDS));
            assertEquals(expected, process.exitValue());
            String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            assertEquals(expected == 0 ? "" : "NOT_READY", output.strip());
        } finally {
            process.destroyForcibly();
        }
    }

    private void start() throws Exception { start(false); }

    private void start(boolean https) throws Exception {
        int port;
        try (var socket = new java.net.ServerSocket(0, 1, InetAddress.getLoopbackAddress())) { port=socket.getLocalPort(); }
        var launcher = new ProcessBuilder(Path.of(System.getProperty("java.home"),"bin","java").toString(),
                "-Xmx3g","-cp",System.getProperty("java.class.path"),RegistrationHttp.class.getName(),directory.toString(),""+port,https ? "https" : "local-reference");
        if (https) {
            launcher.environment().put("KARABAKOM_TLS_BIND","127.0.0.1");
            launcher.environment().put("KARABAKOM_TLS_KEYSTORE",directory.resolve("server.p12").toString());
            launcher.environment().put("KARABAKOM_TLS_PASSWORD_FILE",directory.resolve("password").toString());
        }
        child=launcher.redirectErrorStream(true).redirectOutput(directory.resolve("registration-child.log").toFile()).start();
        base = URI.create((https ? "https://localhost:" : "http://127.0.0.1:")+port);
        for (int i=0; i<300; i++) {
            if (!child.isAlive()) fail("Registration process exited");
            try { if (call("GET","/api/v1/registration-context",null,null,"").statusCode()==401) return; }
            catch (java.io.IOException starting) { /* Listener opens after composition verification. */ }
            Thread.sleep(100);
        }
        fail("Listener did not start");
    }

    @AfterEach void stop() throws Exception {
        if (child != null) {
            child.destroy();
            if (!child.waitFor(15,TimeUnit.SECONDS)) { child.destroyForcibly(); child.waitFor(); }
        }
    }

    private HttpResponse<String> call(String method, String path, String access, String body, String key) throws Exception {
        var req = HttpRequest.newBuilder(base.resolve(path)).timeout(Duration.ofSeconds(60));
        if (access != null) req.header("Authorization","Bearer "+access);
        if (body != null) req.header("Content-Type",SubmissionPolicy.MEDIA).header("Ontology-Composition",composition)
                .header("Registration-Version","1").header("Idempotency-Key",key);
        return http.send(req.method(method, body==null ? HttpRequest.BodyPublishers.noBody() :
                HttpRequest.BodyPublishers.ofString(body)).build(),HttpResponse.BodyHandlers.ofString());
    }

    @Test void directTlsValidatesServerIdentityAndProtectsAllOperations() throws Exception {
        var directoryAcl = Files.getFileAttributeView(directory, java.nio.file.attribute.AclFileAttributeView.class);
        if (directoryAcl != null) directoryAcl.setAcl(List.of(java.nio.file.attribute.AclEntry.newBuilder()
                .setType(java.nio.file.attribute.AclEntryType.ALLOW).setPrincipal(directoryAcl.getOwner())
                .setPermissions(java.nio.file.attribute.AclEntryPermission.values()).build()));
        else Files.setPosixFilePermissions(directory, java.nio.file.attribute.PosixFilePermissions.fromString("rwx------"));
        Files.writeString(directory.resolve("karabakom.yaml"), """
                karabakom:
                  setup: {version: 1}
                  administration: {version: 1, bootstrap: true, verifier-file: admin-verifier.json}
                """);
        org.karabakom.setup.LocalAdministrator.initialize(directory);
        String adminSecret = org.karabakom.setup.LocalAdministrator.takeSecret(directory).strip();
        var password=directory.resolve("password");
        Files.writeString(password,UUID.randomUUID().toString());
        var serverKeys=directory.resolve("server.p12");
        var keytool=Path.of(System.getProperty("java.home"),"bin","keytool").toString();
        int generated=new ProcessBuilder(keytool,"-genkeypair","-alias","server","-keyalg","RSA","-keysize","2048",
                "-storetype","PKCS12","-keystore",serverKeys.toString(),"-storepass:file",password.toString(),
                "-dname","CN=localhost","-ext","SAN=dns:localhost","-validity","2")
                .redirectErrorStream(true).redirectOutput(directory.resolve("keytool.log").toFile()).start().waitFor();
        assertEquals(0,generated);
        var keys=java.security.KeyStore.getInstance(serverKeys.toFile(),Files.readString(password).toCharArray());
        var anchors=java.security.KeyStore.getInstance("PKCS12");
        anchors.load(null,null);
        anchors.setCertificateEntry("test-server",keys.getCertificate("server"));
        var trust=javax.net.ssl.TrustManagerFactory.getInstance(javax.net.ssl.TrustManagerFactory.getDefaultAlgorithm());
        trust.init(anchors);
        var tls=javax.net.ssl.SSLContext.getInstance("TLS");
        tls.init(null,trust.getTrustManagers(),null);
        http=HttpClient.newBuilder().sslContext(tls).build();
        var signing=new RSAKeyGenerator(2048).keyID("test").algorithm(JWSAlgorithm.RS256).keyUse(KeyUse.SIGNATURE).generate();
        Files.writeString(directory.resolve("keys.json"),new JWKSet(signing.toPublicJWK()).toString());
        Files.writeString(directory.resolve("karabakom.yaml"),YAML.replace("assignments:", "max-pending: 1\n    assignments:")
                .replace("jwks-file: keys.json}", "jwks-file: keys.json, web-public-client-id: studio-web, required-scopes: [openid]}")
                .replace("  security:\n", "  administration: {version: 1, bootstrap: false, verifier-file: admin-verifier.json}\n  security:\n"));
        var installation=new Installation(directory);
        installation.apply();
        try (var store=Tdb2KnowledgeStore.create(installation)) { composition=store.current().metadata().composition(); }
        // A failed secure launch must release ownership before the configured JVM can start.
        var missing = new ProcessBuilder(Path.of(System.getProperty("java.home"),"bin","java").toString(),
                "-Xmx3g","-cp",System.getProperty("java.class.path"),RegistrationHttp.class.getName(),
                directory.toString(),"8443","https");
        missing.environment().remove("KARABAKOM_TLS_KEYSTORE");
        var failed = missing.redirectErrorStream(true).start();
        try {
            assertTrue(failed.waitFor(30,TimeUnit.SECONDS));
            assertNotEquals(0,failed.exitValue());
            assertTrue(new String(failed.getInputStream().readAllBytes(),StandardCharsets.UTF_8)
                    .contains("Missing TLS key configuration"));
        } finally { failed.destroyForcibly(); }
        start(true);
        assertHealth(true);
        var other = directory.resolve("other.p12");
        assertEquals(0, new ProcessBuilder(keytool, "-genkeypair", "-alias", "other", "-keyalg", "RSA",
                "-storetype", "PKCS12", "-keystore", other.toString(), "-storepass:file", password.toString(),
                "-dname", "CN=localhost", "-ext", "SAN=dns:localhost", "-validity", "2")
                .redirectErrorStream(true).redirectOutput(directory.resolve("other.log").toFile()).start().waitFor());
        assertProbe(other, 1);
        var publicConfiguration = http.send(HttpRequest.newBuilder(base.resolve("/api/v1/auth/configuration")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, publicConfiguration.statusCode());
        assertEquals(false, JsonParser.parseString(publicConfiguration.body()).getAsJsonObject().get("bootstrap").getAsBoolean());
        assertEquals(401, http.send(HttpRequest.newBuilder(base.resolve("/api/v1/auth/session")).GET().build(),
                HttpResponse.BodyHandlers.discarding()).statusCode());
        var machineSession = http.send(HttpRequest.newBuilder(base.resolve("/api/v1/auth/session"))
                .header("Authorization", "Bearer " + issue(signing, "native", "openid"))
                .GET().build(), HttpResponse.BodyHandlers.discarding());
        assertEquals(403, machineSession.statusCode());
        assertEquals(401, http.send(HttpRequest.newBuilder(base.resolve("/api/v1/auth/session"))
                .header("Authorization", "Bearer invalid").GET().build(),
                HttpResponse.BodyHandlers.discarding()).statusCode());
        var pendingToken = issueHuman(signing, "new-person", "studio-web", "openid",
                "https://issuer.example", "test");
        var pending = http.send(HttpRequest.newBuilder(base.resolve("/api/v1/auth/session"))
                .header("Authorization", "Bearer " + pendingToken).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, pending.statusCode());
        var pendingBody = JsonParser.parseString(pending.body()).getAsJsonObject();
        assertEquals("PENDING", pendingBody.get("state").getAsString());
        assertFalse(pendingBody.get("registryRead").getAsBoolean());
        assertEquals(0, pendingBody.getAsJsonArray("effectivePermissions").size());
        assertEquals(403, call("GET", "/api/v1/registration-context", pendingToken, null, "").statusCode());
        var repeated = http.send(HttpRequest.newBuilder(base.resolve("/api/v1/auth/session"))
                .header("Authorization", "Bearer " + pendingToken).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(pendingBody.get("id"), JsonParser.parseString(repeated.body()).getAsJsonObject().get("id"));
        for (String invalidHuman : List.of(
                issueHuman(signing, "new-person", "studio-web", "openid", "https://wrong.example", "test"),
                issueHuman(signing, "new-person", "studio-web", "openid", "https://issuer.example", "wrong"),
                issueHuman(signing, "new-person", "other-client", "openid", "https://issuer.example", "test"),
                issueHuman(signing, "new-person", "studio-web", "registry:read", "https://issuer.example", "test"))) {
            var denied = http.send(HttpRequest.newBuilder(base.resolve("/api/v1/auth/session"))
                    .header("Authorization", "Bearer " + invalidHuman).GET().build(),
                    HttpResponse.BodyHandlers.discarding());
            assertTrue(Set.of(401,403).contains(denied.statusCode()));
        }
        var adminLogin = http.send(HttpRequest.newBuilder(base.resolve("/api/v1/admin/login"))
                .header("Content-Type", "text/plain").POST(HttpRequest.BodyPublishers.ofString(adminSecret)).build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, adminLogin.statusCode());
        String adminSession = JsonParser.parseString(adminLogin.body()).getAsJsonObject().get("session").getAsString();
        assertEquals(200, http.send(HttpRequest.newBuilder(base.resolve("/api/v1/admin/status"))
                .header("Authorization", "Bearer " + adminSession).GET().build(),
                HttpResponse.BodyHandlers.ofString()).statusCode());
        assertEquals(401, http.send(HttpRequest.newBuilder(base.resolve("/api/v1/registration-context"))
                .header("Authorization", "Bearer " + adminSession).GET().build(),
                HttpResponse.BodyHandlers.ofString()).statusCode());
        var request=HttpRequest.newBuilder(base.resolve("/api/v1/registration-context")).GET().build();
        assertThrows(javax.net.ssl.SSLHandshakeException.class, () -> HttpClient.newHttpClient().send(request,HttpResponse.BodyHandlers.discarding()));
        var wrongHost=HttpRequest.newBuilder(URI.create("https://127.0.0.1:"+base.getPort()+"/api/v1/registration-context")).GET().build();
        assertThrows(javax.net.ssl.SSLHandshakeException.class, () -> http.send(wrongHost,HttpResponse.BodyHandlers.discarding()));
        var plaintext=HttpRequest.newBuilder(URI.create("http://127.0.0.1:"+base.getPort()+"/api/v1/registration-context"))
                .timeout(Duration.ofSeconds(5)).GET().build();
        assertThrows(java.io.IOException.class, () -> http.send(plaintext,HttpResponse.BodyHandlers.discarding()));
        var authenticated=issue(signing,"native","registration:submit registration:read");
        var accepted=call("POST","/api/v1/registrations",authenticated,BODY,"tls");
        assertEquals(202,accepted.statusCode());
        assertTrue(Set.of("TLSv1.2","TLSv1.3").contains(accepted.sslSession().orElseThrow().getProtocol()));
        assertEquals(507,call("POST","/api/v1/registrations",authenticated,BODY,"full").statusCode());
        assertEquals(401,http.send(request,HttpResponse.BodyHandlers.discarding()).statusCode());
        var replay=call("POST","/api/v1/registrations",authenticated,BODY,"tls");
        assertEquals(200,replay.statusCode());
        assertEquals(accepted.body(),replay.body());
        String location=accepted.headers().firstValue("location").orElseThrow();
        assertEquals(200,call("GET",location,authenticated,null,"").statusCode());
        assertEquals(404,call("GET",location,issue(signing,"other","registration:read"),null,"").statusCode());
    }

    @Test void concurrentHttpIntakeAndIndependentRestart() throws Exception {
        var key = new RSAKeyGenerator(2048).keyID("test").algorithm(JWSAlgorithm.RS256).keyUse(KeyUse.SIGNATURE).generate();
        Files.writeString(directory.resolve("keys.json"),new JWKSet(key.toPublicJWK()).toString());
        String yaml = YAML;
        Files.writeString(directory.resolve("karabakom.yaml"),yaml);
        String publicKeys=Files.readString(directory.resolve("keys.json"));
        Files.writeString(directory.resolve("keys.json"),"{\"keys\":[]}");
        assertThrows(java.io.IOException.class, () -> RegistrationService.open(directory));
        Files.writeString(directory.resolve("keys.json"),publicKeys);
        var installation = new Installation(directory);
        installation.apply();
        EnterpriseKnowledgeStore.Snapshot original;
        try (var store=Tdb2KnowledgeStore.create(installation)) { original=store.current(); }
        composition=original.metadata().composition();
        token=issue(key,"native","registration:submit registration:read registration:context:read");
        start();
        String path="/api/v1/registrations";
        assertEquals(200,call("GET","/api/v1/registration-context",token,null,"").statusCode());
        assertEquals(403,call("POST",path,issue(key,"unknown","registration:submit"),BODY,"key").statusCode());
        assertEquals(403,call("POST",path,token,BODY.replace(REV,REV+"x"),"key").statusCode());
        assertEquals(413,call("POST",path,token," ".repeat(131073),"key").statusCode());
        assertEquals(400,call("POST",path,token,"this is malformed","key").statusCode());
        assertEquals(401,call("GET","/api/v1/registration-context","invalid",null,"").statusCode());
        assertEquals(405,call("DELETE",path,token,null,"").statusCode());
        assertEquals(400,call("GET","/api/v1/registration-context?x=y",token,null,"").statusCode());
        assertEquals(415,call("POST",path,token,null,"").statusCode());
        assertEquals(422,call("POST",path,token,BODY + quad(ASSET,
                "<http://www.w3.org/2002/07/owl#imports>", "<https://untrusted.invalid/>"),"key").statusCode());
        assertEquals(403,call("POST",path,token,BODY + quad(REV,
                "<"+SubmissionPolicy.ROOT+"asset/hasComponent>", "<urn:fixture:other:asset>"),"key").statusCode());
        var contextUri=base.resolve("/api/v1/registration-context");
        var identityOnly=HttpRequest.newBuilder(contextUri).header("X-Provider-Id","native")
                .header("X-Forwarded-Proto","https").GET().build();
        assertEquals(401,http.send(identityOnly,HttpResponse.BodyHandlers.discarding()).statusCode());
        assertEquals(403,call("POST",path,issue(key,"other","registration:submit"),BODY,"key").statusCode());
        assertEquals(422,call("POST",path,token,BODY.replace("urn:registration:assertions","urn:karabakom:storage:index"),"key").statusCode());
        assertEquals(413,call("POST",path,token,quad(ASSET,TYPE,"<"+SubmissionPolicy.ROOT+"asset/Application>").repeat(513),"key").statusCode());
        // Oversized headers and idle requests can be rejected by the connector before application dispatch.
        try (var socket = new java.net.Socket("127.0.0.1",base.getPort())) {
            socket.setSoTimeout(35000);
            socket.getOutputStream().write(("GET /api/v1/registration-context HTTP/1.1\r\nHost: localhost\r\nX-Limit: "
                    +"a".repeat(14000)+"\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
            try { assertEquals(-1,socket.getInputStream().read()); } catch (java.net.SocketException closed) { /* Reset on rejection. */ }
        }
        try (var socket = new java.net.Socket("127.0.0.1",base.getPort())) {
            socket.setSoTimeout(35000);
            socket.getOutputStream().write("GET /api/v1/registration-context HTTP/1.1\r\n".getBytes(StandardCharsets.US_ASCII));
            assertEquals(-1,socket.getInputStream().read());
        }
        for (String invalid : List.of(issue(key,"native","registration:submit","https://other.example","test",Instant.now()),
                issue(key,"native","registration:submit","https://issuer.example","different",Instant.now()),
                issue(key,"native","registration:submit","https://issuer.example","test",Instant.now().minusSeconds(700))))
            assertEquals(401,call("POST",path,invalid,BODY,"key").statusCode());
        assertEquals(403,call("POST",path,token,BODY.replace(ASSET+">","urn:fixture:nativeX:new>"),"outside").statusCode());
        var incomplete=BODY.replace(quad(REV,"<"+SubmissionPolicy.ROOT+"core/versionIdentifier>","\"1\""),"");
        assertEquals(422,call("POST",path,token,incomplete,"incomplete").statusCode());
        assertEquals(422,call("POST",path,token,BODY + quad(ASSET,
                "<"+SubmissionPolicy.ROOT+"core/hasSemanticReference>", "<urn:unselected:citation>"),"citation").statusCode());
        String location;
        try (var threads=Executors.newFixedThreadPool(2)) {
            var a=threads.submit(() -> call("POST",path,token,BODY,"key"));
            var b=threads.submit(() -> call("POST",path,token,BODY,"key"));
            var x=a.get(); var y=b.get();
            assertEquals(List.of(200,202), java.util.stream.Stream.of(x.statusCode(),y.statusCode()).sorted().toList(), x.body()+y.body());
            assertEquals(x.body(),y.body());
            location=JsonParser.parseString(x.body()).getAsJsonObject().get("location").getAsString();
        }
        try (var threads=Executors.newFixedThreadPool(6)) {
            var barrier=new CyclicBarrier(6);
            var results=new ArrayList<Future<Integer>>();
            for (int i=0; i<6; i++) results.add(threads.submit(() -> {
                barrier.await();
                return call("POST",path,token,BODY,"bounded").statusCode();
            }));
            var codes=new ArrayList<Integer>();
            for (var result : results) codes.add(result.get());
            assertEquals(1,Collections.frequency(codes,202));
            assertTrue(codes.contains(429),codes.toString());
            assertTrue(Set.of(200,202,429).containsAll(codes));
        }
        assertEquals(409,call("POST",path,token,BODY+"\n","key").statusCode());
        assertEquals(403,call("POST",path,issue(key,"native","registration:read"),BODY,"key").statusCode());
        var other=issue(key,"other","registration:read");
        assertEquals(call("GET",path+"/"+UUID.randomUUID(),other,null,"").body(),call("GET",location,other,null,"").body());
        assertEquals(404,call("GET",location,other,null,"").statusCode());
        stop();
        try (var store=Tdb2KnowledgeStore.open(installation)) {
            assertEquals(original,store.current());
            var inbox=(RegistrationInbox)store;
            var saved=inbox.retry("https://issuer.example","native","key").orElseThrow();
            assertEquals(BODY,new String(Base64.getDecoder().decode(saved.packet().payloadBase64()),StandardCharsets.UTF_8));
            assertEquals(original.id(),saved.packet().base());
            assertEquals("native",saved.packet().client());
            try (var view = store.view(original.id(), true);
                    var answer = view.sparql().execute("ASK { <"+ASSET+"> ?p ?o }",
                            org.karabakom.engine.query.QueryScope.semanticUnion(),
                            org.karabakom.engine.query.QueryOptions.defaults())) {
                assertFalse(((org.karabakom.engine.query.AskQueryResult)answer).answer());
            }
            var invalid = new RegistrationInbox.Packet(saved.packet().issuer(),"native","native","native","1",
                    composition,"rollback",saved.packet().fingerprint(),saved.packet().digest(),saved.packet().payloadBase64(),
                    UUID.randomUUID(),original.id());
            var assertions = ModelFactory.createDefaultModel();
            try {
                new SubmissionPolicy().parse(BODY.getBytes(StandardCharsets.UTF_8),assertions);
                assertThrows(SecurityException.class, () -> inbox.admit(invalid, assertions, () -> { throw new SecurityException(); }));
                assertTrue(inbox.retry(invalid.issuer(),invalid.provider(),invalid.key()).isEmpty());
                assertEquals(saved,inbox.pending(saved.id()).orElseThrow());
                String graph="urn:karabakom:enterprise:assertions:test";
                var next = store.commit(original.id(),Map.of(graph,assertions),Set.of(graph),Set.of()).snapshot();
                assertThrows(ConcurrentModificationException.class, () -> inbox.admit(invalid,assertions, () -> {}));
                assertEquals(next,store.current());
            } finally { assertions.close(); }
        }
        start();
        assertEquals(200,call("POST",path,token,BODY,"key").statusCode());
        assertEquals(200,call("GET",location,token,null,"").statusCode());
        assertEquals(409,call("POST",path,token,BODY.replace("\"1\"","\"2\""),"changed").statusCode());
        String successor=BODY.replace(REV,ASSET+":v2").replace("\"1\"","\"2\"")
                +quad(ASSET+":v2","<"+SubmissionPolicy.ROOT+"core/supersedesVersion>","<"+REV+">");
        assertEquals(202,call("POST",path,token,successor,"successor").statusCode());
        HttpResponse<String> limit=null;
        for (int i=0; i<121; i++) {
            limit=call("GET",path,token,null,"");
            if (limit.statusCode()==429) break;
        }
        assertEquals(429,limit.statusCode());
        stop();
        var closed=RegistrationService.open(directory);
        var corr=UUID.randomUUID();
        var caller=closed.authenticate(token,corr);
        closed.close();
        assertThrows(IllegalStateException.class, () -> closed.context(caller,corr));
        Files.writeString(directory.resolve("karabakom.yaml"),yaml.replace("principal: native, enabled: true","principal: native, enabled: false"));
        start();
        assertEquals(403,call("POST",path,token,BODY,"key").statusCode());
    }
}
