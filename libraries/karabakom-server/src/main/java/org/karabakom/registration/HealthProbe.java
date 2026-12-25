// SPDX-License-Identifier: Apache-2.0
package org.karabakom.registration;

import java.net.Proxy;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.security.cert.X509Certificate;
import java.util.Arrays;
import javax.net.ssl.*;

/** Compose readiness command. Talks only to the local listener using its exact configured certificate. */
public final class HealthProbe {
    private HealthProbe() {}

    /** Exits successfully only on a ready response. The optional argument selects the local HTTPS port. */
    public static void main(String[] args) {
        try {
            int port = args.length == 0 ? 8443 : Integer.parseInt(args[0]);
            if (args.length <= 1 && port > 0 && port <= 65535 && ready(port)) return;
        } catch (Exception unavailable) {
            // Docker retains probe output. Do not include errors, file names or response bodies.
        }
        System.err.println("NOT_READY");
        System.exit(1);
    }

    private static boolean ready(int port) throws Exception {
        X509Certificate leaf = ServerIdentity.load().certificate();
        var trust = KeyStore.getInstance("PKCS12");
        trust.load(null, null);
        trust.setCertificateEntry("local", leaf);
        var managers = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        managers.init(trust);
        var context = SSLContext.getInstance("TLS");
        context.init(null, managers.getTrustManagers(), null);
        var uri = URI.create("https://127.0.0.1:" + port + "/health/ready");
        var connection = (HttpsURLConnection) uri.toURL().openConnection(Proxy.NO_PROXY);
        try {
            connection.setInstanceFollowRedirects(false);
            connection.setConnectTimeout(1000);
            connection.setReadTimeout(1500);
            connection.setSSLSocketFactory(context.getSocketFactory());
            // The public DNS name may not include loopback. Pin the leaf for this connection only.
            connection.setHostnameVerifier((host, session) -> {
                try {
                    return "127.0.0.1".equals(host) && leaf.equals(session.getPeerCertificates()[0]);
                } catch (SSLPeerUnverifiedException unavailable) {
                    return false;
                }
            });
            if (connection.getResponseCode() != 200 || !leaf.equals(connection.getServerCertificates()[0]))
                return false;
            byte[] expected = "{\"status\":\"READY\"}".getBytes(StandardCharsets.US_ASCII);
            try (var body = connection.getInputStream()) {
                return Arrays.equals(expected, body.readNBytes(expected.length + 1));
            }
        } finally {
            connection.disconnect();
        }
    }
}
