// SPDX-License-Identifier: Apache-2.0
package org.karabakom.setup;

import java.util.Map;
import org.yaml.snakeyaml.nodes.*;

/** Finite installation budgets for consumer search. Upper bounds preserve capacity on the
 * shared listener. Changes activate on restart and do not participate in ontology selection. */
public record DiscoveryPolicy(boolean enabled, int requestBytes, int criteria, int candidates,
                              int results, int explanationBytes, int concurrency, int deadlineMillis) {
    /** Enforce both positive budgets and the service envelope. */
    public DiscoveryPolicy {
        if (requestBytes<1 || requestBytes>16384 || criteria<1 || criteria>16 || candidates<1 || candidates>256
                || results<1 || results>32 || explanationBytes<256 || explanationBytes>65536
                || concurrency<1 || concurrency>2 || deadlineMillis<1 || deadlineMillis>5000)
            throw new IllegalArgumentException("Invalid discovery limits");
    }

    static DiscoveryPolicy parse(Node node) {
        var fields = Intent.mapping(node,"discovery","version","enabled","request-bytes","max-criteria",
                "max-candidates","max-results","explanation-bytes","concurrency","deadline-millis");
        if (!"1".equals(Intent.scalar(fields.get("version"),Tag.INT,"discovery.version")))
            throw new IllegalArgumentException("Unsupported discovery.version");
        return new DiscoveryPolicy(Intent.bool(fields.get("enabled"),"enabled"),number(fields,"request-bytes",4096),
                number(fields,"max-criteria",16),number(fields,"max-candidates",256),number(fields,"max-results",32),
                number(fields,"explanation-bytes",65536),number(fields,"concurrency",1),number(fields,"deadline-millis",2000));
    }

    private static int number(Map<String,Node> fields,String name,int fallback) {
        return fields.containsKey(name) ? Integer.parseInt(Intent.scalar(fields.get(name),Tag.INT,name)) : fallback;
    }
}
