// SPDX-License-Identifier: Apache-2.0
package org.karabakom.integration;

import java.io.*;
import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.*;

/** Single-use HTTP/1.1 GET over an address-bound TLS socket. Supports identity bodies
 * framed by Content-Length or connection close. Unsupported framing fails closed. */
final class MetadataTransport {
    private MetadataTransport() {}

    static SecureAcquisition.Document get(AcquisitionGrant grant, InetAddress[] answers,
            SecureAcquisition.Limits limits, Runnable authorize) throws IOException {
        try (var socket = grant.destination.connect(answers, limits.connectMs(), limits.handshakeMs())) {
            authorize.run();
            socket.setSoTimeout(limits.readMs());
            var out = socket.getOutputStream();
            ascii(out, "GET " + grant.destination.uri.getRawPath() + " HTTP/1.1\r\nHost: " + grant.destination.uri.getRawAuthority()
                    + "\r\nConnection: close\r\nAccept-Encoding: identity\r\n");
            if (grant.credential != null) {
                byte[] token = CredentialResolver.bearer(grant.credential, limits.secretBytes());
                try {
                    authorize.run();
                    if (Thread.currentThread().isInterrupted()) throw new IOException("CANCELLED");
                    ascii(out, "Authorization: Bearer ");
                    out.write(token);
                    ascii(out, "\r\n");
                } finally { Arrays.fill(token, (byte) 0); }
            }
            ascii(out, "\r\n");
            out.flush();
            return response(new BufferedInputStream(socket.getInputStream()), grant.destination.uri.getRawAuthority(), limits);
        }
    }

    private static void ascii(OutputStream stream, String s) throws IOException {
        stream.write(s.getBytes(StandardCharsets.US_ASCII));
    }

    private static SecureAcquisition.Document response(InputStream stream, String destination, SecureAcquisition.Limits limits)
            throws IOException {
        var header = new ByteArrayOutputStream();
        int tail = 0;
        while (tail != 0x0d0a0d0a) {
            if (header.size() >= limits.headerBytes()) throw new IOException("HEADER_LIMIT");
            int b = stream.read();
            if (b == -1 || b != 10 && b != 13 && (b < 32 || b > 126)) throw new IOException("INVALID_RESPONSE");
            header.write(b);
            tail = tail << 8 | b;
        }
        var lines = header.toString(StandardCharsets.US_ASCII).split("\r\n");
        if (!lines[0].matches("HTTP/1\\.[01] [1-5][0-9]{2} [ -~]*")) throw new IOException("INVALID_RESPONSE");
        int status = Integer.parseInt(lines[0].substring(9,12));
        if (status >= 300 && status < 400) throw new IOException("REDIRECT_DENIED");
        if (status != 200) throw new IOException("UPSTREAM_STATUS");
        String media = "unspecified";
        long length = -1;
        for (int i = 1; i < lines.length; i++) {
            int split = lines[i].indexOf(':');
            if (split < 1 || !lines[i].substring(0,split).matches("[a-zA-Z0-9!#$%&'*+.^_`|~-]+")
                    || !lines[i].substring(split + 1).matches("[ -~]*")) throw new IOException("INVALID_RESPONSE");
            String value = lines[i].substring(split + 1).trim();
            switch (lines[i].substring(0,split).toLowerCase(Locale.ROOT)) {
                case "content-length" -> {
                    if (length >= 0 || !value.matches("[0-9]{1,18}")) throw new IOException("INVALID_RESPONSE");
                    length = Long.parseLong(value);
                    if (length > limits.documentBytes()) throw new IOException("DOCUMENT_LIMIT");
                }
                case "content-type" -> {
                    String mime = value.split(";",2)[0].trim().toLowerCase(Locale.ROOT);
                    media = switch (mime) {
                        case "text/plain", "application/json", "application/yaml", "text/yaml",
                             "application/octet-stream" -> mime;
                        default -> "other";
                    };
                }
                case "content-encoding" -> { if (!value.equalsIgnoreCase("identity")) throw new IOException("ENCODING_DENIED"); }
                case "transfer-encoding", "upgrade" -> throw new IOException("FRAMING_DENIED");
                default -> { }
            }
        }
        return evidence(stream, limits.documentBytes(), length, destination, status, media);
    }

    static SecureAcquisition.Document evidence(InputStream in, int limit, long length, String destination,
                                               int status, String media) throws IOException {
        MessageDigest hash;
        try { hash = MessageDigest.getInstance("SHA-256"); }
        catch (NoSuchAlgorithmException impossible) { throw new AssertionError(impossible); }
        byte[] buffer = new byte[8192];
        var content = new ByteArrayOutputStream();
        int count = 0;
        try {
            while (count != length) {
                int wanted = (int)Math.min(buffer.length, length < 0 ? limit + 1 - count : length - count);
                int n = in.read(buffer, 0, wanted);
                if (n < 0) break;
                count += n;
                if (count > limit) throw new IOException("DOCUMENT_LIMIT");
                hash.update(buffer, 0, n);
                content.write(buffer, 0, n);
            }
            if (length >= 0 && length != count) throw new IOException("TRUNCATED_RESPONSE");
            return new SecureAcquisition.Document(content.toByteArray(), new SecureAcquisition.Evidence(
                    destination, status, media, length, count, HexFormat.of().formatHex(hash.digest())));
        } finally { Arrays.fill(buffer, (byte)0); }
    }
}
