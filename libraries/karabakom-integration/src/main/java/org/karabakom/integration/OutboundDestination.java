// SPDX-License-Identifier: Apache-2.0
package org.karabakom.integration;

import java.net.*;
import java.io.IOException;
import javax.net.ssl.*;
import java.util.*;
import java.security.KeyStore;

/** Immutable connection parameters shared by compiled outbound policies. Authorization of a source
 * or disclosure of a payload belongs to the calling application service. */
final class OutboundDestination {
    final URI uri;
    final Set<InetAddress> peers;
    final javax.net.ssl.SSLSocketFactory tls;

    OutboundDestination(URI uri, Set<InetAddress> peers, KeyStore anchors) {
        this.uri = Objects.requireNonNull(uri);
        requireEndpoint(uri);
        String host = uri.getHost();
        this.peers = Set.copyOf(peers);
        if (this.peers.isEmpty() || this.peers.size() > 32 || this.peers.stream().anyMatch(OutboundDestination::unsafe))
            throw new IllegalArgumentException("DENIED_ADDRESS");

        if (host.startsWith("[") || host.matches("[0-9.]+")) {
            InetAddress literal = InetAddress.ofLiteral(host);
            if (!this.peers.equals(Set.of(literal))) throw new IllegalArgumentException("DENIED_ADDRESS");
        }
        requireOfflineTrust();
        try {
            var trust = javax.net.ssl.TrustManagerFactory.getInstance("PKIX");
            trust.init(anchors);
            var context = javax.net.ssl.SSLContext.getInstance("TLS");
            context.init(new javax.net.ssl.KeyManager[0], trust.getTrustManagers(), null);
            tls = context.getSocketFactory();
        } catch (java.security.GeneralSecurityException e) { throw new IllegalArgumentException("INVALID_TRUST"); }
    }

    static void requireEndpoint(URI uri) {
        String host = uri.getHost();
        String path = uri.getRawPath();
        if (!"https".equals(uri.getScheme()) || host == null || uri.getRawUserInfo() != null
                || uri.getRawQuery() != null || uri.getRawFragment() != null || uri.getPort() == 0
                || uri.getPort() > 65535 || !uri.getRawAuthority().equals(host + (uri.getPort() < 0 ? "" : ":" + uri.getPort()))
                || !path.matches("/(?:[A-Za-z0-9._~-]+/)*[A-Za-z0-9._~-]*") || Arrays.stream(path.split("/")).anyMatch(x -> x.equals(".") || x.equals("..")) || !uri.normalize().equals(uri)
                || !validHost(host)) throw new IllegalArgumentException("INVALID_DESTINATION");
    }

    /** Connect directly to one approved DNS answer. The caller owns the returned verified socket. */
    SSLSocket connect(InetAddress[] answers, int connectMs, int handshakeMs) throws IOException {
        requireOfflineTrust();
        if (answers.length == 0 || answers.length > 32 || !Arrays.stream(answers).allMatch(a -> peers.contains(a) && !unsafe(a)))
            throw new IOException("DNS_DENIED");
        int port = uri.getPort() < 0 ? 443 : uri.getPort();
        String host = uri.getHost().replace("[", "").replace("]", "");
        Socket direct = new Socket(Proxy.NO_PROXY);
        try {
            direct.connect(new InetSocketAddress(answers[0], port), connectMs);
            if (!answers[0].equals(direct.getInetAddress())) throw new IOException("DNS_DENIED");
            var socket = (SSLSocket) tls.createSocket(direct, host, port, true);
            var parameters = socket.getSSLParameters();
            parameters.setProtocols(new String[]{"TLSv1.3", "TLSv1.2"});
            parameters.setEndpointIdentificationAlgorithm("HTTPS");
            if (!(host.contains(":") || host.matches("[0-9.]+"))) parameters.setServerNames(List.of(new SNIHostName(host)));
            socket.setSSLParameters(parameters);
            socket.setSoTimeout(handshakeMs);
            var deadline = Thread.ofVirtual().start(() -> {
                try { Thread.sleep(handshakeMs); direct.close(); }
                catch (InterruptedException stopped) { Thread.currentThread().interrupt(); }
                catch (IOException closed) { /* Already closing. */ }
            });
            try { socket.startHandshake(); } finally { deadline.interrupt(); }
            for (var certificate : socket.getSession().getPeerCertificates()) {
                try { ((java.security.cert.X509Certificate) certificate).checkValidity(); }
                catch (java.security.cert.CertificateException invalid) { throw new SSLHandshakeException("TLS_FAILURE"); }
            }
            return socket;
        } catch (IOException | RuntimeException e) {
            direct.close();
            throw e;
        }
    }

    static void requireOfflineTrust() {
        if (System.getProperty("javax.net.debug") != null || System.getProperty("jdk.tls.keyLogger") != null)
            throw new IllegalStateException("UNSUPPORTED_TRUST_PROFILE");
        for (String property : List.of("com.sun.security.enableAIAcaIssuers", "com.sun.net.ssl.checkRevocation",
                "com.sun.security.enableCRLDP", "jdk.tls.client.enableStatusRequestExtension")) {
            if (Boolean.getBoolean(property)) throw new IllegalStateException("UNSUPPORTED_TRUST_PROFILE");
        }
    }

    private static boolean validHost(String host) {
        if (host.startsWith("[") && host.endsWith("]")) {
            try { return InetAddress.ofLiteral(host) instanceof Inet6Address && !host.contains("%"); }
            catch (IllegalArgumentException invalid) { return false; }
        }
        if (host.matches("[0-9.]+")) {
            try { return InetAddress.ofLiteral(host).getHostAddress().equals(host); }
            catch (IllegalArgumentException invalid) { return false; }
        }
        if (host.length() > 253 || !host.contains(".") || host.matches("(?i)(?:0x[0-9a-f]+|[0-9]+)(?:\\.(?:0x[0-9a-f]+|[0-9]+))*")
                || host.startsWith("metadata.") || host.equals("instance-data.ec2.internal")) return false;
        for (String label : host.split("\\.", -1))
            if (!label.matches("[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?") || label.startsWith("xn--")) return false;
        return true;
    }

    /** IANA special-use networks and infrastructure destinations that cannot be granted.
     * IPv6 admission below also excludes non-global space except explicitly pinned ULA. */
    private static final List<Prefix> DENIED = java.util.stream.Stream.of(
            "0.0.0.0/8", "100.64.0.0/10", "127.0.0.0/8", "169.254.0.0/16", "168.63.129.16/32",
            "192.0.0.0/24", "192.0.2.0/24", "192.31.196.0/24", "192.52.193.0/24", "192.88.99.0/24",
            "192.175.48.0/24", "198.18.0.0/15", "198.51.100.0/24", "203.0.113.0/24", "224.0.0.0/3",
            "2001::/23", "2001:db8::/32", "2002::/16", "2620:4f:8000::/48", "3ffe::/16", "3fff::/16",
            "fd00:ec2::/64", "fd20:ce::254/128").map(Prefix::parse).toList();

    private record Prefix(byte[] network, int bits) {
        static Prefix parse(String text) {
            var fields = text.split("/");
            return new Prefix(InetAddress.ofLiteral(fields[0]).getAddress(), Integer.parseInt(fields[1]));
        }

        boolean contains(byte[] address) {
            int bytes = bits / 8;
            if (address.length != network.length || !Arrays.equals(address, 0, bytes, network, 0, bytes)) return false;
            int extra = bits % 8;
            return extra == 0 || ((address[bytes] ^ network[bytes]) & (255 << (8 - extra))) == 0;
        }
    }

    private static boolean unsafe(InetAddress address) {
        byte[] raw = address.getAddress();
        if (address instanceof Inet6Address v6 && (v6.getScopeId() != 0
                || ((raw[0] & 224) != 32 && (raw[0] & 254) != 252))) return true;
        return DENIED.stream().anyMatch(prefix -> prefix.contains(raw));
    }
}
