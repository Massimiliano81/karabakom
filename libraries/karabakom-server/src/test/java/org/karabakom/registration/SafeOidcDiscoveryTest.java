// SPDX-License-Identifier: Apache-2.0
package org.karabakom.registration;

import java.io.IOException;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.KeyStore;
import java.util.Set;
import javax.net.ssl.*;
import com.sun.net.httpserver.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.Assumptions;
import static org.junit.jupiter.api.Assertions.*;

/** Proves unsafe candidates fail before any outbound connection. */
class SafeOidcDiscoveryTest {
    @TempDir Path directory;
    @Test void exactHostAndPortAreRequired() {
        assertThrows(IOException.class, () -> SafeOidcDiscovery.check("https://other.example.test/realm", Set.of("idp.example.test")));
        assertThrows(IOException.class, () -> SafeOidcDiscovery.check("https://idp.example.test:9443/realm", Set.of("idp.example.test")));
        assertThrows(IOException.class, () -> SafeOidcDiscovery.check("http://idp.example.test/realm", Set.of("idp.example.test")));
        assertThrows(IOException.class, () -> SafeOidcDiscovery.check("https://idp.example.test@other.example.test/realm", Set.of("idp.example.test")));
    }

    @Test void metadataNestingIsBoundedBeforeJsonParsing() {
        assertThrows(IOException.class, () -> SafeOidcDiscovery.checkDepth(("[".repeat(33) + "]".repeat(33))
                .getBytes(StandardCharsets.UTF_8)));
        assertDoesNotThrow(() -> SafeOidcDiscovery.checkDepth("{\"x\":\"[[[[\"}".getBytes(StandardCharsets.UTF_8)));
    }

    @Test void metadataRequiresExactIssuerAndHttpsEndpoints() {
        String issuer = "https://idp.example.test/realm";
        String valid = "{\"issuer\":\"" + issuer + "\",\"authorization_endpoint\":\"https://idp.example.test/auth\",\"token_endpoint\":\"https://idp.example.test/token\"}";
        assertDoesNotThrow(() -> SafeOidcDiscovery.validateMetadata(valid.getBytes(StandardCharsets.UTF_8), issuer));
        assertThrows(IOException.class, () -> SafeOidcDiscovery.validateMetadata(valid.getBytes(StandardCharsets.UTF_8), issuer + "/other"));
        assertThrows(IOException.class, () -> SafeOidcDiscovery.validateMetadata(valid.replace("https://idp.example.test/token", "http://idp.example.test/token").getBytes(StandardCharsets.UTF_8), issuer));
        assertThrows(IOException.class, () -> SafeOidcDiscovery.validateMetadata("{bad".getBytes(StandardCharsets.UTF_8), issuer));
    }

    @Test void untrustedTlsCertificateIsRejected() throws Exception {
        InetAddress address = NetworkInterface.networkInterfaces().flatMap(network -> network.inetAddresses())
                .filter(ip -> ip instanceof java.net.Inet4Address && !ip.isLoopbackAddress()
                        && !ip.isLinkLocalAddress() && !ip.isAnyLocalAddress()).findFirst().orElse(null);
        Assumptions.assumeTrue(address != null, "No non-loopback test address");
        Path store = directory.resolve("untrusted.p12");
        String password = "disposable-test-only";
        String keytool = Path.of(System.getProperty("java.home"), "bin", "keytool").toString();
        int created = new ProcessBuilder(keytool, "-genkeypair", "-alias", "server", "-storetype", "PKCS12",
                "-keystore", store.toString(), "-storepass", password, "-keypass", password,
                "-keyalg", "RSA", "-keysize", "2048", "-dname", "CN=" + address.getHostAddress(),
                "-ext", "SAN=ip:" + address.getHostAddress(), "-validity", "1")
                .redirectErrorStream(true).redirectOutput(directory.resolve("keytool.log").toFile()).start().waitFor();
        assertEquals(0, created);
        KeyStore keys = KeyStore.getInstance(store.toFile(), password.toCharArray());
        KeyManagerFactory manager = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
        manager.init(keys, password.toCharArray());
        SSLContext context = SSLContext.getInstance("TLS");
        context.init(manager.getKeyManagers(), null, null);
        HttpsServer server = HttpsServer.create(new InetSocketAddress(address, 0), 0);
        server.setHttpsConfigurator(new HttpsConfigurator(context));
        server.createContext("/.well-known/openid-configuration", exchange -> {
            byte[] body = "{}".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
        int port = server.getAddress().getPort();
        String issuer = "https://" + address.getHostAddress() + ":" + port;
        try {
            assertThrows(SSLHandshakeException.class, () -> SafeOidcDiscovery.check(issuer,
                    Set.of(address.getHostAddress() + ":" + port)));
        } finally { server.stop(0); }
        assertThrows(IOException.class, () -> SafeOidcDiscovery.check(issuer,
                Set.of(address.getHostAddress() + ":" + port)));
    }
}
