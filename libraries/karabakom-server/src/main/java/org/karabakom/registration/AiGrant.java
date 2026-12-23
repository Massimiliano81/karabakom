// SPDX-License-Identifier: Apache-2.0
package org.karabakom.registration;

import java.net.*;
import java.nio.file.*;
import java.security.*;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.util.*;
import javax.net.ssl.*;

/**
 * Exact installation-owned destination policy, reread for every connection. No
 * wildcard hosts or ambient JVM trust.
 */
record AiGrant(AiPresets.Preset profile, URI base, String model, AiDestination destination, Path certificate,
               String digest, List<String> catalog, String auth, String cap, boolean inferenceAllowed,
               String responseModel, String fingerprint, String clientStore, boolean anonymousSemantic) {
    boolean permitsSemantic() {
        return inferenceAllowed && profile.protocol().equals("chat")
                && (!auth.equals("none") || anonymousSemantic);
    }

    static AiGrant read(String preset, String endpoint, String model, String zone) {
        AiPresets.validate(preset, endpoint, model, zone);
        var profile = AiPresets.get(preset);
        if (!profile.implemented()) throw new IllegalArgumentException();
        try {
            Path file = Path.of(System.getProperty("karabakom.ai.grants"));
            if (!file.isAbsolute() || Files.size(file) > 262144) throw new IllegalArgumentException();
            String prefix = String.join(" ", preset, endpoint, model, zone) + " ";
            var lines = Files.readAllLines(file).stream().filter(line -> line.startsWith(prefix)).toList();
            if (lines.size() != 1) throw new IllegalArgumentException();
            String line = lines.getFirst();
            String[] parts = line.split(" ", -1);
            boolean http = endpoint.startsWith("http://");
            if (parts.length < 9 || parts.length > 11
                    || !(http ? parts[5].equals("-") : parts[5].matches("[0-9a-f]{64}")))
                throw new IllegalArgumentException();
            // Old anonymous grants authorize diagnostics only. The new marker is
            // mutually exclusive with a client identity and changes the binding digest.
            boolean semantic = parts.length == 11 && parts[10].equals("semantic-v2");
            String client = parts.length == 11 && !semantic ? parts[10] : null;
            if (client != null && !client.matches("[0-9a-f]{64}")) throw new IllegalArgumentException();
            String permission = parts.length == 9 ? "deny" : parts[9];
            boolean inference = permission.equals("allow") || permission.startsWith("allow=");
            if (!inference && !permission.equals("deny")) {
                // Legacy declarations remain readable for discovery only.
                int legacy = Integer.parseInt(permission);
                if (legacy < 0 || legacy > 100000) throw new IllegalArgumentException();
            }
            String responseModel = permission.startsWith("allow=") ? permission.substring(6) : model;
            if (!AiPresets.modelId(responseModel)) throw new IllegalArgumentException();
            List<String> catalog = List.of(parts[6].split(",", -1));
            if (catalog.size() > 100 || !catalog.stream().allMatch(AiPresets::modelId)
                    || !catalog.contains(model)) throw new IllegalArgumentException();
            String auth = profile.auth();
            String cap = profile.cap();
            if (http && Set.of("localhost", "127.0.0.1").contains(URI.create(endpoint).getHost())
                    && !parts[4].equals("127.0.0.1")) throw new IllegalArgumentException();
            boolean anonymous = parts[7].equals("none");
            if (http && !anonymous || anonymous && (zone.equals("public") || client != null))
                throw new IllegalArgumentException();
            if (semantic && (!anonymous || !inference || !profile.protocol().equals("chat")
                    || http && !zone.equals("private"))) throw new IllegalArgumentException();
            var destination = AiDestination.parse(parts[4], zone, http);
            if (semantic && http && !Set.of(-1, 32).contains(destination.prefix()))
                throw new IllegalArgumentException();
            if (anonymous) auth = "none";
            if (preset.equals("custom")) {
                auth = parts[7];
                cap = parts[8];
                if (!Set.of("bearer", "api-key", "none").contains(auth)
                        || !Set.of("max_tokens", "max_completion_tokens").contains(cap))
                    throw new IllegalArgumentException();
            } else if (!anonymous && !parts[7].equals("default") || !parts[8].equals("default"))
                throw new IllegalArgumentException();
            return new AiGrant(profile, URI.create(endpoint), model, destination,
                    http ? null : file.resolveSibling(parts[5] + ".pem"), parts[5], catalog, auth, cap, inference, responseModel,
                    hash(("ai-diagnostic-v1 " + line).getBytes(java.nio.charset.StandardCharsets.UTF_8)), client, semantic);
        } catch (Exception ignored) {
            throw new IllegalArgumentException();
        }
    }

    static InetAddress address(String raw, String zone) {
        InetAddress ip = InetAddress.ofLiteral(raw);
        if (!(ip instanceof Inet4Address) || !ip.getHostAddress().equals(raw)
                || ip.isSiteLocalAddress() == zone.equals("public")
                || raw.matches("(0|127|169[.]254|192[.](0[.](0|2)|88[.]99)|198[.](18|19|51[.]100)|203[.]0[.]113|100[.](6[4-9]|[7-9][0-9]|1[01][0-9]|12[0-7]))[.].*")
                || raw.equals("168.63.129.16") || (ip.getAddress()[0] & 255) >= 224)
            throw new IllegalArgumentException();
        return ip;
    }

    private static String hash(byte[] bytes) throws GeneralSecurityException {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
    }

    // The operator pins the entire encrypted file. Accept only the single fixed alias.
    KeyManager[] identity(char[] password) throws Exception {
        if (clientStore == null && password.length == 0) return new KeyManager[0];
        if (clientStore == null || password.length == 0) throw new GeneralSecurityException();
        Path file = certificate.resolveSibling(clientStore + ".p12");
        if (!Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) throw new GeneralSecurityException();
        byte[] bytes;
        try (var in = Files.newInputStream(file, LinkOption.NOFOLLOW_LINKS)) {
            bytes = in.readNBytes(65537);
        }
        if (bytes.length > 65536 || !hash(bytes).equals(clientStore)) throw new GeneralSecurityException();
        KeyStore keys = KeyStore.getInstance("PKCS12");
        keys.load(new java.io.ByteArrayInputStream(bytes), password);
        if (keys.size() != 1 || !keys.isKeyEntry("client")) throw new GeneralSecurityException();
        var leaf = (X509Certificate) keys.getCertificate("client");
        for (var certificate : keys.getCertificateChain("client"))
            ((X509Certificate) certificate).checkValidity();
        var usage = leaf.getExtendedKeyUsage();
        if (usage != null && !usage.contains("1.3.6.1.5.5.7.3.2") && !usage.contains("2.5.29.37.0"))
            throw new GeneralSecurityException();
        if (leaf.getBasicConstraints() >= 0) throw new GeneralSecurityException();
        var managers = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
        managers.init(keys, password);
        return managers.getKeyManagers();
    }

    SSLSocketFactory factory(char[] password) throws Exception {
        if (Boolean.getBoolean("com.sun.security.enableAIAcaIssuers")
                || Boolean.getBoolean("com.sun.net.ssl.checkRevocation")
                || Boolean.getBoolean("com.sun.security.enableCRLDP")
                || Boolean.parseBoolean(Security.getProperty("ocsp.enable")))
            throw new GeneralSecurityException();
        KeyStore roots = KeyStore.getInstance("PKCS12");
        roots.load(null, null);
        try (var in = Files.newInputStream(certificate)) {
            var root = (X509Certificate) CertificateFactory.getInstance("X.509").generateCertificate(in);
            root.checkValidity();
            if (root.getBasicConstraints() < 0 || !digest.equals(hash(root.getEncoded())))
                throw new GeneralSecurityException();
            roots.setCertificateEntry("grant", root);
        }
        TrustManagerFactory trust = TrustManagerFactory.getInstance("PKIX");
        trust.init(roots);
        SSLContext context = SSLContext.getInstance("TLS");
        context.init(identity(password), trust.getTrustManagers(), null);
        return context.getSocketFactory();
    }
}
