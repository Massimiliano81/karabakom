// SPDX-License-Identifier: Apache-2.0
package org.karabakom.runtime;

import java.time.Instant;
import java.util.*;

/** Trusted process-local lease storage. The service supplies authenticated provider
 * identity and a verified snapshot for mutations. Store presence alone only records
 * communication. Eligibility needs a current publication check on each public read. */
public interface RuntimeStore extends AutoCloseable {
    /** Provider-private generation receipt. The UUID is excluded from discovery projections. */
    record Lease(String provider, RuntimeInstance instance, UUID generation, Instant registered,
            Instant heartbeat, Instant expires, UUID snapshot) {
        @Override public String toString() { return "Lease[" + instance.instanceId() + "]"; }
    }
    /** Create or replay the identical active registration without extending its deadline. */
    Lease register(String provider, RuntimeInstance instance, UUID snapshot);
    /** Inspect an unexpired lease within one trusted provider scope. */
    Lease get(String provider,String id);
    /** Renew only the indicated active generation. */
    Lease renew(String provider,String id,UUID generation,UUID snapshot);
    /** Remove the matching generation. Absence is an idempotent success. */
    void remove(String provider,String id,UUID generation);
    /** Return unexpired candidate leases for a trusted exact-revision lookup. */
    List<Lease> candidates(String provider,String asset,String offering,String binding);
    /** Remove elapsed records, returning the number released. */
    int expire();
    /** Erase all generations and reject subsequent operations. */
    @Override void close();
}
