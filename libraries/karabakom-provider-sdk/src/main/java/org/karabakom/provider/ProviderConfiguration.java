// SPDX-License-Identifier: Apache-2.0
package org.karabakom.provider;

import java.net.URI;
import java.time.Duration;
import java.util.Objects;

/** Immutable connection policy for one trusted registration origin and one installation.
 * The application supplies the expected lock digest out of band. All clients use JVM
 * TLS trust and hostname verification. Construction performs no network access. */
public record ProviderConfiguration(URI origin, String composition, Duration connectTimeout,
        Duration requestTimeout, Duration operationTimeout, int attempts) {
    /** Validate all limits before accepting a configuration. */
    public ProviderConfiguration {
        endpoint(origin);
        if (!origin.getPath().isEmpty() && !origin.getPath().equals("/"))
            throw new IllegalArgumentException("Expected an HTTPS origin");
        checkComposition(composition);
        for (var timeout : new Duration[]{connectTimeout, requestTimeout, operationTimeout})
            if (timeout.isNegative() || timeout.isZero() || timeout.compareTo(Duration.ofHours(1)) > 0)
                throw new IllegalArgumentException("Timeout outside supported range");
        if (attempts < 1 || attempts > 8) throw new IllegalArgumentException("Expected 1 to 8 attempts");
    }

    /** Defaults allow three attempts within two minutes. */
    public ProviderConfiguration(URI origin, String composition) {
        this(origin, composition, Duration.ofSeconds(5), Duration.ofSeconds(30), Duration.ofMinutes(2), 3);
    }

    static void endpoint(URI uri) {
        Objects.requireNonNull(uri);
        if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null || uri.getUserInfo() != null
                || uri.getQuery() != null || uri.getFragment() != null || uri.getPort() == 0 || uri.getPort() > 65535)
            throw new IllegalArgumentException("Invalid trusted HTTPS endpoint");
    }

    static void checkComposition(String value) {
        if (value == null || !value.matches("[0-9a-f]{64}")) throw new IllegalArgumentException("Invalid composition");
    }
}
