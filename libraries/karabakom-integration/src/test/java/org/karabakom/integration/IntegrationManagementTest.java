// SPDX-License-Identifier: Apache-2.0
package org.karabakom.integration;

import com.google.gson.Gson;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.karabakom.persistence.Tdb2KnowledgeStore;
import org.karabakom.registration.RegistrationService;
import org.karabakom.setup.Installation;
import static org.junit.jupiter.api.Assertions.*;

/** Focused profile pin, owner isolation and exact route tests for the management adapter. */
class IntegrationManagementTest {
    @TempDir Path directory;
    private static final Gson JSON = new Gson();

    @Test void pinnedSourceIsPrivateAndRequestCannotChooseDestination() throws Exception {
        var adapter = new OpenApiAdapter();
        var format = new IntegrationAdapter.Format("openapi","application/json","3.2.0");
        assertTrue(adapter.formats().contains(format));
        var source = new ImportWorkspace.Source(UUID.randomUUID(),"fixture",format,adapter.identity());
        String profile = """
                {"version":"1","sources":[{"id":"%s","configuration":"fixture","type":"openapi",
                "mediaType":"application/json","formatVersion":"3.2.0",
                "destination":"https://provider.example/doc","peers":["10.13.4.5"]}]}
                """.formatted(source.id());
        Files.writeString(directory.resolve("integration-sources.json"),profile);
        String yaml = Files.readString(Path.of("../../config/security.example.yaml"))
                .replace("registration:submit\", \"registration:read\", \"registration:context:read",
                        "integration:read\", \"integration:write\", \"registration:submit\", \"registration:read")
                .replace("allowed-resource-namespaces: [\"urn:fixture:native:\"]",
                        "allowed-resource-namespaces: [\"urn:fixture:native:\"]\n"
                        + "        other: {principal: other-client, enabled: true, permissions: [\"integration:read\", \"integration:write\"], allowed-resource-namespaces: [\"urn:fixture:other:\"]}")
                + """

                      persistence: {version: 1, type: tdb2, directory: db}
                      registration:
                        version: 1
                        assignments:
                          'urn:fixture:native:binding': native
                        import-sources:
                          'urn:fixture:native:binding': '%s'
                        import-configurations:
                          '%s': '%s'
                        integration-profile-sha256: '%s'
                    """.formatted(source.id(),source.id(),sha(JSON.toJson(source).getBytes(StandardCharsets.UTF_8)),
                        sha(profile.getBytes(StandardCharsets.UTF_8)));
        Files.writeString(directory.resolve("karabakom.yaml"),yaml);
        var key = new RSAKeyGenerator(2048).keyID("test").algorithm(JWSAlgorithm.RS256)
                .keyUse(KeyUse.SIGNATURE).generate();
        Files.writeString(directory.resolve("public-keys.json"),new JWKSet(key.toPublicJWK()).toString());
        var installation = new Installation(directory);
        installation.apply();
        try (var ignored = Tdb2KnowledgeStore.create(installation)) { assertNotNull(ignored.current()); }
        var loaded = IntegrationProfile.load(directory);
        assertEquals(1,loaded.assignments().size());
        try (var service = RegistrationService.open(directory);
             var routes = IntegrationManagement.attach(service,loaded)) {
            var security = service.attachImportWorkspace((verifier,storage) -> verifier);
            var owner = WorkspaceTest.actor(security,key,"native-client","integration:read integration:write registration:submit registration:read");
            var foreign = WorkspaceTest.actor(security,key,"other-client","integration:read integration:write");
            var sourcePath = "/api/v1/integrations/sources/"+source.id();
            var inspected = (IntegrationManagement.SourceView)routes.execute(owner,"GET",sourcePath,new byte[0]);
            assertEquals(source.id(),inspected.id());
            assertEquals("OPENAPI_DOCUMENT",inspected.acquisition().operation());
            assertEquals(1,inspected.acquisition().allowedPeerCount());
            assertFalse(inspected.acquisition().credentialConfigured());
            assertEquals(1,((java.util.List<?>)routes.execute(owner,"GET","/api/v1/integrations/sources",new byte[0])).size());
            assertTrue(((java.util.List<?>)routes.execute(foreign,"GET","/api/v1/integrations/sources",new byte[0])).isEmpty());
            assertThrows(SecurityException.class, () -> routes.execute(foreign,"GET",sourcePath,new byte[0]));
            assertThrows(SecurityException.class, () -> routes.execute(foreign,"POST",sourcePath+"/provision",new byte[0]));
            assertThrows(IllegalArgumentException.class, () -> routes.execute(owner,"POST",sourcePath+"/provision",
                    "{\"destination\":\"https://elsewhere.invalid\"}".getBytes(StandardCharsets.UTF_8)));
            routes.execute(owner,"POST",sourcePath+"/provision",new byte[0]);
            assertNull(((IntegrationManagement.SourceView)routes.execute(owner,"GET",sourcePath,new byte[0])).head());
            assertThrows(IllegalArgumentException.class, () -> routes.execute(owner,"GET",
                    sourcePath+"/drafts/not-a-revision",new byte[0]));
        }
        Files.writeString(directory.resolve("integration-sources.json"),profile.replace("provider.example","other.example"));
        assertThrows(java.io.IOException.class, () -> IntegrationProfile.load(directory));
    }

    private static String sha(byte[] bytes) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
    }
}
