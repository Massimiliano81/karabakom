// SPDX-License-Identifier: Apache-2.0
package org.karabakom.registry.acquisition;

import com.google.gson.Gson;
import com.nimbusds.jose.*;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.*;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.karabakom.integration.*;
import org.karabakom.persistence.*;
import org.karabakom.security.ResourceServer;
import org.karabakom.setup.Installation;
import static org.junit.jupiter.api.Assertions.*;

/** Production owner, acquisition and immutable-storage path for A2A schema supplementation. */
class AuthorizedSupplementTest {
    @TempDir Path directory;

    private static ResourceServer.Principal actor(ResourceServer server, RSAKey key,
            String client, String scope) throws Exception {
        long now = Instant.now().getEpochSecond();
        var claims = Map.<String,Object>of("iss", "https://identity.example.org/machines", "aud", "karabakom",
                "sub", client, "client_id", client, "gty", "client_credentials", "exp", now+300,
                "iat", now, "scope", scope);
        var token = new JWSObject(new JWSHeader.Builder(JWSAlgorithm.RS256).type(new JOSEObjectType("at+jwt"))
                .keyID("test").build(), new Payload(claims));
        token.sign(new RSASSASigner(key));
        return server.authenticate(token.serialize(), UUID.randomUUID());
    }

    private static InetAddress peer() throws Exception {
        return NetworkInterface.networkInterfaces().flatMap(NetworkInterface::inetAddresses)
                .filter(address -> address instanceof java.net.Inet4Address && address.isSiteLocalAddress())
                .findFirst().orElseThrow();
    }

    @Test void ownerSupplementPinsCardDigestRevisionSkillAndIndependentBytes() throws Exception {
        String config = Files.readString(Path.of("../../config/security.example.yaml"))
                .replace("registration:submit", "integration:write")
                .replace("registration:read", "integration:read");
        Path yaml = directory.resolve("karabakom.yaml");
        Files.writeString(yaml, config + "\n  persistence: {version: 1, type: tdb2, directory: db}\n");
        var installation = new Installation(directory);
        installation.apply();
        var key = new RSAKeyGenerator(2048).keyID("test").algorithm(JWSAlgorithm.RS256)
                .keyUse(KeyUse.SIGNATURE).generate();
        Files.writeString(directory.resolve("public-keys.json"), new JWKSet(key.toPublicJWK()).toString());
        var security = ResourceServer.open(yaml, event -> {});
        var owner = actor(security,key,"native-client","integration:write integration:read");
        var intruder = actor(security,key,"unassigned-client","integration:write integration:read");
        var source = new ContractSource(UUID.randomUUID(),"approved",
                new IntegrationAdapter.Format("a2a","application/json","1.0.1"),
                new IntegrationAdapter.Identity("a2a","1"));
        byte[] card = """
                {"name":"Agent","description":"Metadata only","version":"7","capabilities":{},
                "supportedInterfaces":[{"url":"https://agent.example/a2a","protocolBinding":"JSONRPC","protocolVersion":"1.0"}],
                "defaultInputModes":["text/plain"],"defaultOutputModes":["text/plain"],
                "skills":[{"id":"lookup","name":"Lookup","description":"Look up item","tags":[]},
                {"id":"inspect","name":"Inspect","description":"Inspect item","tags":[]}]}
                """.getBytes(StandardCharsets.UTF_8);
        byte[] supplement = """
                {"skillId":"lookup","schemaDialect":"json-schema-2020-12",
                "inputSchema":{"type":"object","additionalProperties":false,"properties":{"id":{"type":"string"}},"required":["id"]},
                "outputSchema":{"type":"object","additionalProperties":false,"properties":{"count":{"type":"integer"}},"required":["count"]}}
                """.getBytes(StandardCharsets.UTF_8);
        byte[] second = new String(supplement, StandardCharsets.UTF_8)
                .replace("\"lookup\"", "\"inspect\"").getBytes(StandardCharsets.UTF_8);
        UUID acquired = UUID.randomUUID(), supplementAttempt = UUID.randomUUID();
        NormalizedTechnicalContract retained;
        try (var store = Tdb2KnowledgeStore.create(installation)) {
            var storage = (ImportStorage)store;
            var authority = new AuthorizedAcquisition(storage,security,
                    List.of(new AuthorizedAcquisition.Assignment("native",source)));
            storage.createSource(authority.owner(owner,ResourceServer.Operation.IMPORT_WRITE,source.id()),
                    source.id(),new Gson().toJson(source));
            var grant = AcquisitionGrant.a2aWellKnown(source,URI.create("https://agent.example"),Set.of(peer()),null);
            try (var acquisition = new SecureAcquisition(authority,List.of(grant),
                    SecureAcquisition.Limits.defaults(),event -> {})) {
                acquisition.supplied(owner,source.id(),acquired,card);
            }
            var normalized = authority.supplement(owner,source,acquired,"7","lookup",supplementAttempt,supplement);
            retained = normalized;
            assertEquals(NormalizedTechnicalContract.Completeness.MISSING,normalized.completeness());
            assertEquals(1, normalized.diagnostics().stream()
                    .filter(d -> d.code().equals("MISSING_STRUCTURED_CONTRACT")).count());
            var lookup = normalized.operations().stream().filter(op -> op.attributes().containsKey("supplementDigest"))
                    .findFirst().orElseThrow();
            assertEquals("integer",lookup.output().positions().getFirst().dataType());
            assertTrue(lookup.output().positions().getFirst().sourceSelector()
                    .startsWith("sha256:" + lookup.attributes().get("supplementDigest")));
            assertEquals(NormalizedTechnicalContract.Completeness.MISSING,
                    authority.supplementedCard(owner,source,acquired,"7").completeness());
            assertThrows(SecurityException.class,
                    () -> authority.supplementedCard(intruder,source,acquired,"7"));
            assertThrows(IllegalArgumentException.class,
                    () -> authority.supplementedCard(owner,source,acquired,"8"));
            assertEquals(NormalizedTechnicalContract.Completeness.MISSING,
                    authority.supplement(owner,source,acquired,"7","inspect",UUID.randomUUID(),second).completeness());
            assertEquals(NormalizedTechnicalContract.Completeness.COMPLETE,
                    authority.supplementedCard(owner,source,acquired,"7").completeness());
            assertArrayEquals(card,authority.originalEvidence(owner,source.id(),acquired));
            assertEquals(normalized,authority.supplemented(owner,source,supplementAttempt));
            assertThrows(IllegalArgumentException.class,
                    () -> authority.supplement(owner,source,acquired,"8","lookup",UUID.randomUUID(),supplement));
            assertThrows(IllegalArgumentException.class,
                    () -> authority.supplement(owner,source,acquired,"7","absent",UUID.randomUUID(),supplement));
            assertThrows(RuntimeException.class,
                    () -> authority.supplement(owner,source,UUID.randomUUID(),"7","lookup",UUID.randomUUID(),supplement));
            assertThrows(SecurityException.class,
                    () -> authority.supplement(intruder,source,acquired,"7","lookup",UUID.randomUUID(),supplement));
            assertThrows(IllegalStateException.class, () -> storage.recordSupplement(
                    authority.owner(owner,ResourceServer.Operation.IMPORT_WRITE,source.id()), source.id(),
                    new Gson().toJson(source),acquired,"0".repeat(64),UUID.randomUUID(),"bad original",
                    lookup.attributes().get("supplementDigest"),supplement));
            assertThrows(IllegalArgumentException.class, () -> storage.recordSupplement(
                    authority.owner(owner,ResourceServer.Operation.IMPORT_WRITE,source.id()), source.id(),
                    new Gson().toJson(source),acquired,normalized.documentDigest(),UUID.randomUUID(),"bad supplement",
                    "0".repeat(64),supplement));
        }
        try (var reopened = Tdb2KnowledgeStore.open(installation)) {
            var authority = new AuthorizedAcquisition((ImportStorage)reopened,security,
                    List.of(new AuthorizedAcquisition.Assignment("native",source)));
            assertEquals(retained, authority.supplemented(owner,source,supplementAttempt));
            assertEquals(NormalizedTechnicalContract.Completeness.COMPLETE,
                    authority.supplementedCard(owner,source,acquired,"7").completeness());
            assertArrayEquals(card, authority.originalEvidence(owner,source.id(),acquired));
        }
    }
}
