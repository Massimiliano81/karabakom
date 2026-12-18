// SPDX-License-Identifier: Apache-2.0
package org.karabakom.runtime;

import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import org.karabakom.persistence.ProviderReadBudget;
import org.junit.jupiter.api.Test;
import org.karabakom.setup.RuntimePolicy;
import static org.junit.jupiter.api.Assertions.*;

/** Exercises exact deadline boundaries and contention using a deterministic elapsed clock.
 * Instances use synthetic identifiers and independent process-local generations. */
class MemoryRuntimeStoreTest {
    private static final UUID SNAPSHOT = UUID.randomUUID();
    private final AtomicLong elapsed = new AtomicLong();
    private final RuntimePolicy policy = new RuntimePolicy(true,90,30,4,3,2,2,16,4096,10,60);
    private final MemoryRuntimeStore store = new MemoryRuntimeStore(policy,Clock.fixed(Instant.EPOCH,ZoneOffset.UTC),elapsed::get);

    private RuntimeInstance instance(String id) {
        return new RuntimeInstance(id,"0".repeat(64),"urn:test:asset1",Set.of("urn:test:offer1"),Set.of("urn:test:binding1"));
    }

    @Test void replicasExpireIndependentlyAndCannotResurrect() {
        var a = store.register("provider",instance("a"),SNAPSHOT);
        var b = store.register("provider",instance("b"),SNAPSHOT);
        var c = store.register("provider",instance("c"),SNAPSHOT);
        elapsed.set(Duration.ofSeconds(30).toNanos());
        store.renew("provider","a",a.generation(),SNAPSHOT);
        store.renew("provider","b",b.generation(),SNAPSHOT);
        elapsed.set(Duration.ofSeconds(90).toNanos());
        assertEquals("EXPIRED_LEASE",assertThrows(IllegalStateException.class,
                () -> store.renew("provider","c",c.generation(),SNAPSHOT)).getMessage());
        assertEquals(2,store.candidates("provider","urn:test:asset1","urn:test:offer1","urn:test:binding1").size());
        var next = store.register("provider",instance("c"),SNAPSHOT);
        assertNotEquals(c.generation(),next.generation());
        assertThrows(IllegalStateException.class,() -> store.remove("provider","c",c.generation()));
        assertThrows(IllegalStateException.class,() -> store.renew("provider","c",c.generation(),SNAPSHOT));
        assertEquals(next,store.get("provider","c"));
    }

    @Test void trustedSearchDoesNotReclaimExpiredSlots() {
        var lease = store.register("provider",instance("one"),SNAPSHOT);
        elapsed.set(Duration.ofSeconds(90).toNanos());
        assertTrue(store.candidates("provider",lease.instance().asset(),null,null).isEmpty());
        assertFalse(store.active(lease));
        assertEquals(1,store.expire());
    }

    @Test void providerObservationUsesCurrentGenerationAndRetainedExpiry() {
        var old = store.register("provider",instance("one"),SNAPSHOT);
        var budget = new ProviderReadBudget();
        var candidates = store.retainedCandidates(Set.of("provider"),budget);
        assertEquals(Map.of("provider",RuntimeRegistry.LeaseStatus.ACTIVE),
                store.observeVerified(candidates,budget).providerStatuses(budget));
        elapsed.set(Duration.ofSeconds(60).toNanos());
        assertEquals(Map.of("provider",RuntimeRegistry.LeaseStatus.EXPIRING),
                store.observeVerified(candidates,budget).providerStatuses(budget));
        var renewed = store.renew("provider","one",old.generation(),SNAPSHOT);
        assertEquals(Map.of("provider",RuntimeRegistry.LeaseStatus.ACTIVE),
                store.observeVerified(candidates,budget).providerStatuses(budget));
        elapsed.set(Duration.ofSeconds(150).toNanos());
        assertEquals(Map.of("provider",RuntimeRegistry.LeaseStatus.EXPIRED),
                store.observeVerified(candidates,budget).providerStatuses(budget));
        assertEquals(1,store.expire());
        assertTrue(store.observeVerified(candidates,budget).items().isEmpty());
        var next = store.register("provider",instance("one"),SNAPSHOT);
        assertNotEquals(renewed.generation(),next.generation());
        assertTrue(store.observeVerified(candidates,budget).items().isEmpty());
        var replicas = store.retainedCandidates(Set.of("provider"),budget);
        store.remove("provider","one",next.generation());
        assertTrue(store.observeVerified(replicas,budget).items().isEmpty());
    }

    @Test void concurrentReplayAndCapacity() throws Exception {
        try (var pool = Executors.newFixedThreadPool(8)) {
            var registrations = Collections.<Callable<RuntimeStore.Lease>>nCopies(24,
                    () -> store.register("provider",instance("a"),SNAPSHOT));
            var generations = new HashSet<UUID>();
            for (var call : pool.invokeAll(registrations)) generations.add(call.get().generation());
            assertEquals(1,generations.size());
            var sequence = new AtomicInteger();
            var admissions = Collections.<Callable<Boolean>>nCopies(32,() -> {
                try { store.register("provider",instance("r"+sequence.incrementAndGet()),SNAPSHOT); return true; }
                catch (IllegalStateException full) { assertEquals("RUNTIME_CAPACITY",full.getMessage()); return false; }
            });
            int accepted = 0;
            for (var result : pool.invokeAll(admissions)) if (result.get()) accepted++;
            assertEquals(2,accepted);
            store.register("other",instance("a"),SNAPSHOT);
            assertThrows(IllegalStateException.class,() -> store.register("third",instance("a"),SNAPSHOT));
            elapsed.set(Long.MAX_VALUE/2);
            assertEquals(4,store.expire());
            assertEquals(0,store.expire());
        }
    }

    @Test void boundedStoreWorkload() throws Exception {
        var limits = new RuntimePolicy(true,90,30,1024,1024,2,2,16,4096,10,60);
        for (int count : List.of(16,128,1024)) {
            elapsed.set(0);
            try (var table = new MemoryRuntimeStore(limits,Clock.systemUTC(),elapsed::get);
                 var workers = Executors.newFixedThreadPool(4)) {
                var leases = new ArrayList<RuntimeStore.Lease>();
                long start = System.nanoTime();
                for (int i=0;i<count;i++) leases.add(table.register("provider",instance("replica"+i),SNAPSHOT));
                long created = System.nanoTime();
                for (var lease : leases) table.renew("provider",lease.instance().instanceId(),lease.generation(),SNAPSHOT);
                long renewed = System.nanoTime();
                for (var lease : leases) table.get("provider",lease.instance().instanceId());
                long inspected = System.nanoTime();
                var tasks = new ArrayList<Callable<RuntimeStore.Lease>>();
                for (var lease : leases) tasks.add(() -> table.renew("provider",lease.instance().instanceId(),lease.generation(),SNAPSHOT));
                for (var result : workers.invokeAll(tasks)) result.get();
                long concurrent = System.nanoTime();
                elapsed.set(Duration.ofSeconds(90).toNanos());
                assertEquals(count,table.expire());
                long cleaned = System.nanoTime();
                System.out.printf(Locale.ROOT,"RUNTIME_STORE records=%d createNs=%d renewNs=%d getNs=%d concurrentNs=%d expireAndRemoveNs=%d%n",
                        count,created-start,renewed-created,inspected-renewed,concurrent-inspected,cleaned-concurrent);
            }
        }
    }

    @Test void orderedRuntimePageAvoidsOtherProviderEntriesAndInvalidatesMutation() {
        var limits = new RuntimePolicy(true,90,30,1024,1024,2,2,16,4096,10,60);
        try (var table = new MemoryRuntimeStore(limits,Clock.systemUTC(),elapsed::get)) {
            for (int i=0;i<512;i++) table.register("other",instance("other-"+i),SNAPSHOT);
            for (int i=0;i<64;i++) table.register("provider",instance("replica-"+i),SNAPSHOT);
            var budget = new ProviderReadBudget();
            var first = table.retainedPage("provider","urn:test:offer1",null,16,null,budget);
            assertEquals(16,first.items().size());
            assertTrue(budget.examined()<=17,"Other-provider rows entered the page range");
            var second = table.retainedPage("provider","urn:test:offer1",first.next(),16,first.epoch(),
                    new ProviderReadBudget());
            assertEquals(16,second.items().size());
            assertTrue(first.items().getLast().instance().instanceId().compareTo(
                    second.items().getFirst().instance().instanceId())<0);
            table.register("provider",instance("replica-new"),SNAPSHOT);
            assertEquals("PROVIDER_RUNTIME_CHANGED",assertThrows(IllegalStateException.class,
                    () -> table.retainedPage("provider","urn:test:offer1",second.next(),16,first.epoch(),
                            new ProviderReadBudget())).getMessage());
        }
    }

    @Test void concurrentExpirationWinsAtExactDeadline() throws Exception {
        var first = store.register("provider",instance("one"),SNAPSHOT);
        elapsed.set(Duration.ofSeconds(90).toNanos());
        try (var pool = Executors.newFixedThreadPool(3)) {
            var start = new CountDownLatch(1);
            var cleanup = pool.submit(() -> { start.await(); return store.expire(); });
            var renewal = pool.submit(() -> {
                start.await();
                assertThrows(RuntimeException.class,() -> store.renew("provider","one",first.generation(),SNAPSHOT));
                return true;
            });
            var removal = pool.submit(() -> { start.await(); store.remove("provider","one",first.generation()); return true; });
            start.countDown();
            cleanup.get();
            assertTrue(renewal.get());
            assertTrue(removal.get());
            assertThrows(NoSuchElementException.class,() -> store.get("provider","one"));
        }
    }

    @Test void identifierReferenceAndDurationBounds() {
        assertThrows(IllegalArgumentException.class,() -> instance("bad/path"));
        assertThrows(IllegalArgumentException.class,() -> store.register("provider",instance("x".repeat(17)),SNAPSHOT));
        var pins = new RuntimeInstance("one","0".repeat(64),"urn:test:asset",Set.of("urn:test:a","urn:test:b","urn:test:c"),Set.of());
        assertThrows(IllegalArgumentException.class,() -> store.register("provider",pins,SNAPSHOT));
        assertThrows(IllegalArgumentException.class,() -> new RuntimePolicy(true,0,1,1,1,1,1,8,512,1,1));
        assertThrows(IllegalArgumentException.class,() -> new RuntimePolicy(true,30,30,1,1,1,1,8,512,1,1));
        assertThrows(IllegalArgumentException.class,() -> new RuntimePolicy(true,30,10,1,1,1,1,8,512,60,60));
        var lease = store.register("provider",instance("one"),SNAPSHOT);
        assertThrows(IllegalStateException.class,() -> store.register("provider",
                new RuntimeInstance("one",lease.instance().composition(),"urn:test:other",Set.of(),Set.of()),SNAPSHOT));
    }

    @Test void configurationIsStrictAndOptIn(@org.junit.jupiter.api.io.TempDir java.nio.file.Path dir) throws Exception {
        var installation = new org.karabakom.setup.Installation(dir);
        var file = dir.resolve("karabakom.yaml");
        String base = "karabakom:\n  setup: {version: 1}\n";
        java.nio.file.Files.writeString(file,base);
        assertTrue(installation.runtimePolicy().isEmpty());
        String runtime = base+"  runtime:\n    version: 1\n    enabled: true\n";
        java.nio.file.Files.writeString(file,runtime);
        assertEquals(90,installation.runtimePolicy().orElseThrow().leaseSeconds());
        for (String invalid : List.of("enabled: false","endpoint: https://example.invalid","version: 2",
                "max-instances: 0","lease-seconds: 3601","heartbeat-seconds: 90","request-bytes: -1")) {
            java.nio.file.Files.writeString(file,runtime+"    "+invalid+"\n");
            assertThrows(IllegalArgumentException.class,installation::runtimePolicy);
        }
    }

    @Test void wallClockRollbackDoesNotExtendLease() {
        var wall = new AtomicReference<>(Instant.parse("2026-01-01T12:00:00Z"));
        var adjustable = new Clock() {
            @Override public ZoneId getZone() { return ZoneOffset.UTC; }
            @Override public Clock withZone(ZoneId zone) { return Clock.fixed(instant(),zone); }
            @Override public Instant instant() { return wall.get(); }
        };
        try (var table = new MemoryRuntimeStore(policy,adjustable,elapsed::get)) {
            var lease = table.register("provider",instance("one"),SNAPSHOT);
            wall.set(Instant.EPOCH);
            elapsed.set(Duration.ofSeconds(90).toNanos());
            assertThrows(IllegalStateException.class,() -> table.renew("provider","one",lease.generation(),SNAPSHOT));
        }
    }

    @Test void listenerRequiresExplicitPolicyAndHttps(@org.junit.jupiter.api.io.TempDir java.nio.file.Path dir) throws Exception {
        java.nio.file.Files.writeString(dir.resolve("karabakom.yaml"),"karabakom:\n  setup: {version: 1}\n");
        assertThrows(IllegalArgumentException.class,() -> RuntimeHttp.main(new String[]{dir.toString(),"8080","local-reference"}));
        assertEquals("RUNTIME_DISABLED",assertThrows(IllegalArgumentException.class,
                () -> RuntimeHttp.main(new String[]{dir.toString(),"8443","https"})).getMessage());
    }

    @Test void restartAndScope() {
        var lease = store.register("provider",instance("a"),SNAPSHOT);
        assertThrows(NoSuchElementException.class,() -> store.get("other","a"));
        store.remove("other","a",lease.generation());
        assertEquals(lease,store.get("provider","a"));
        store.close();
        assertThrows(IllegalStateException.class,() -> store.get("provider","a"));
        try (var restarted = new MemoryRuntimeStore(policy)) {
            assertThrows(NoSuchElementException.class,() -> restarted.get("provider","a"));
            var next = restarted.register("provider",instance("a"),SNAPSHOT);
            assertNotEquals(lease.generation(),next.generation());
            assertThrows(IllegalStateException.class,() -> restarted.remove("provider","a",lease.generation()));
        }
    }
}
