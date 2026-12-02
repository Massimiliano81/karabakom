// SPDX-License-Identifier: Apache-2.0
package org.karabakom.setup;

import java.util.Map;
import org.yaml.snakeyaml.nodes.*;

/** Immutable operator limits for one process. Configuration is read at startup and
 * excluded from ontology selection. Rate ceilings apply across all providers. */
public record RuntimePolicy(boolean enabled, int leaseSeconds, int heartbeatSeconds, int capacity,
        int perProvider, int offerings, int bindings, int identifierLength, int requestBytes,
        int registrationsPerMinute, int heartbeatsPerMinute) {
    /** Reject settings outside the supported bounded operating envelope. */
    public RuntimePolicy {
        if (leaseSeconds < 2 || leaseSeconds > 3600 || heartbeatSeconds < 1 || heartbeatSeconds >= leaseSeconds
                || capacity < 1 || capacity > 100000 || perProvider < 1 || perProvider > capacity
                || offerings < 1 || offerings > 128 || bindings < 1 || bindings > 256
                || identifierLength < 1 || identifierLength > 128 || requestBytes < 256 || requestBytes > 65536
                || registrationsPerMinute < 1 || heartbeatsPerMinute < 1
                || (long)registrationsPerMinute + heartbeatsPerMinute > 90)
            throw new IllegalArgumentException("Invalid runtime limits");
    }

    static RuntimePolicy parse(Node node) {
        var m = Intent.mapping(node,"runtime","version","enabled","lease-seconds","heartbeat-seconds",
                "max-instances","per-provider","max-offerings","max-bindings","identifier-length",
                "request-bytes","registrations-per-minute","heartbeats-per-minute");
        if (!"1".equals(Intent.scalar(m.get("version"),Tag.INT,"runtime.version")))
            throw new IllegalArgumentException("Unsupported runtime.version");
        return new RuntimePolicy(Intent.bool(m.get("enabled"),"enabled"), number(m,"lease-seconds",90),
                number(m,"heartbeat-seconds",30),number(m,"max-instances",10000),number(m,"per-provider",100),
                number(m,"max-offerings",16),number(m,"max-bindings",32),number(m,"identifier-length",64),
                number(m,"request-bytes",8192),number(m,"registrations-per-minute",10),number(m,"heartbeats-per-minute",60));
    }

    private static int number(Map<String,Node> fields,String key,int fallback) {
        return fields.containsKey(key) ? Integer.parseInt(Intent.scalar(fields.get(key),Tag.INT,key)) : fallback;
    }
}
