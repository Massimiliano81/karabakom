// SPDX-License-Identifier: Apache-2.0
import java.lang.management.ManagementFactory;
import java.lang.ref.Reference;
import java.util.Set;
import java.util.UUID;
import org.karabakom.runtime.*;
import org.karabakom.setup.RuntimePolicy;

/** Single-process sizing observation for a bounded table with shared semantic pins.
 * Run in a fresh fixed-heap JVM for each size. Requested full collections reduce
 * short-lived allocation noise. Heap deltas include JVM activity during the sample. */
class RuntimeFootprint {
    public static void main(String[] args) {
        int rows = Integer.parseInt(args[0]);
        var limits = new RuntimePolicy(true,3600,30,4096,4096,2,2,16,4096,10,60);
        var snapshot = UUID.randomUUID();
        var digest = "0".repeat(64);
        var offerings = Set.of("urn:test:offer1");
        var bindings = Set.of("urn:test:binding1");
        try (var table = new MemoryRuntimeStore(limits)) {
            for (int i=0;i<256;i++) {
                var lease = table.register("provider",new RuntimeInstance("warm",digest,"urn:test:asset1",offerings,bindings),snapshot);
                table.remove("provider","warm",lease.generation());
            }
            long before = used();
            for (int i=0;i<rows;i++)
                table.register("provider",new RuntimeInstance("replica"+i,digest,"urn:test:asset1",offerings,bindings),snapshot);
            long after = used();
            System.out.printf("RUNTIME_HEAP entries=%d before=%d after=%d delta=%d%n",rows,before,after,after-before);
            Reference.reachabilityFence(table);
        }
    }

    private static long used() {
        var memory = ManagementFactory.getMemoryMXBean();
        System.gc();
        return memory.getHeapMemoryUsage().getUsed();
    }
}
