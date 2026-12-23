// SPDX-License-Identifier: Apache-2.0
package org.karabakom.registration;

import java.net.*;
import java.util.concurrent.*;

/**
 * Operator-approved destination scope. Parse without DNS under the installation writer.
 * Resolve once outside it, validating the whole returned set before selecting a numeric peer.
 */
record AiDestination(String zone, InetAddress network, int prefix) {
    interface Resolver {
        InetAddress[] lookup(String host) throws UnknownHostException;
    }

    private static final Semaphore LOOKUPS = new Semaphore(4);

    static AiDestination parse(String rule, String zone) {
        return parse(rule, zone, false);
    }

    static AiDestination parse(String rule, String zone, boolean http) {
        if (http && zone.equals("public")) throw new IllegalArgumentException();
        if (http && zone.equals("local") && rule.equals("127.0.0.1"))
            return new AiDestination(zone, InetAddress.ofLiteral(rule), -1);
        if (rule.equals("dns") && zone.equals("public")) return new AiDestination(zone, null, 0);
        if (!rule.startsWith("dns:")) return new AiDestination(zone, AiGrant.address(rule, zone), -1);
        String[] parts = rule.substring(4).split("/", -1);
        if (zone.equals("public") || parts.length != 2 || !parts[1].matches("[0-9]{2}"))
            throw new IllegalArgumentException();
        int bits = Integer.parseInt(parts[1]);
        InetAddress base = AiGrant.address(parts[0], zone);
        if (bits < 16 || bits > 32 || (number(base) & ~(-1 << (32 - bits))) != 0)
            throw new IllegalArgumentException();
        return new AiDestination(zone, base, bits);
    }

    private static int number(InetAddress address) {
        return java.nio.ByteBuffer.wrap(address.getAddress()).getInt();
    }

    InetAddress resolve(String host, Resolver resolver) throws Exception {
        if (prefix == -1) return network;
        if (!LOOKUPS.tryAcquire()) throw new UnknownHostException();
        // Native lookups may ignore interruption. Keep the permit until the worker actually exits.
        var lookup = new FutureTask<>(() -> resolver.lookup(host));
        try {
            Thread.ofPlatform().daemon().start(() -> {
                try { lookup.run(); }
                finally { LOOKUPS.release(); }
            });
        } catch (RuntimeException | Error failure) {
            LOOKUPS.release();
            throw failure;
        }
        try {
            return select(lookup.get(10, TimeUnit.SECONDS));
        } catch (TimeoutException timeout) {
            throw new SocketTimeoutException();
        } finally {
            lookup.cancel(true);
        }
    }

    private InetAddress select(InetAddress[] answers) {
        if (answers.length == 0 || answers.length > 32) throw new IllegalArgumentException();
        for (InetAddress ip : answers) {
            if (ip instanceof Inet4Address) {
                AiGrant.address(ip.getHostAddress(), zone);
                if (network != null && ((number(ip) ^ number(network)) >>> (32 - prefix)) != 0)
                    throw new IllegalArgumentException();
            } else {
                // Global unicast only. Exclude protocol assignments, documentation and 6to4.
                int high = number(ip);
                if (network != null || high >>> 29 != 1 || high >>> 9 == (0x20010000 >>> 9)
                        || high == 0x20010db8 || high >>> 16 == 0x2002 || high >>> 12 == 0x3fff0
                        || ((Inet6Address) ip).getScopeId() != 0)
                    throw new IllegalArgumentException();
            }
        }
        return answers[0];
    }
}
