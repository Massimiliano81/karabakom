// SPDX-License-Identifier: Apache-2.0
package org.karabakom.runtime;

import java.time.*;
import java.util.*;
import java.util.function.BiConsumer;
import java.util.function.LongSupplier;
import org.karabakom.persistence.ProviderReadBudget;
import org.karabakom.security.ResourceServer.RuntimeEvent;
import org.karabakom.setup.RuntimePolicy;

/** Bounded single-owner lease table. One monitor serializes capacity, generation and
 * deadline decisions. An insertion reclaims expired slots before capacity checks.
 * Idle retention is bounded by the configured capacity and ends on close. */
public final class MemoryRuntimeStore implements RuntimeStore {
    private record Key(String provider,String id) {}
    private record Entry(Lease lease,long deadline) {}
    private final NavigableMap<Key,Entry> entries = new TreeMap<>(Comparator
            .comparing(Key::provider).thenComparing(Key::id));
    private final RuntimePolicy policy;
    private final Clock clock;
    private final LongSupplier ticker;
    private final BiConsumer<RuntimeEvent,String> audit;
    private long mutationEpoch;
    private boolean closed;

    /** Use server wall time for diagnostics and monotonic elapsed time for enforcement. */
    public MemoryRuntimeStore(RuntimePolicy policy) { this(policy,Clock.systemUTC(),System::nanoTime); }

    MemoryRuntimeStore(RuntimePolicy policy,Clock clock,LongSupplier ticker) {
        this(policy,clock,ticker,(event,provider) -> {});
    }

    MemoryRuntimeStore(RuntimePolicy policy,Clock clock,LongSupplier ticker,
            BiConsumer<RuntimeEvent,String> audit) {
        this.audit = audit;
        this.policy = policy;
        this.clock = clock;
        this.ticker = ticker;
    }

    @Override public synchronized Lease register(String provider, RuntimeInstance instance, UUID snapshot) {
        checkOpen();
        var key = new Key(provider,instance.instanceId());
        boolean alreadyRecorded = entries.containsKey(key);
        expire();
        if (instance.instanceId().length() > policy.identifierLength() || instance.offerings().size() > policy.offerings()
                || instance.bindings().size() > policy.bindings()) throw new IllegalArgumentException("RUNTIME_LIMIT");
        var previous = entries.get(key);
        if (previous != null) {
            if (!previous.lease.instance().equals(instance)) {
                audit.accept(RuntimeEvent.CONFLICT,provider);
                throw new IllegalStateException("INSTANCE_CONFLICT");
            }
            var lease = previous.lease;
            var checked = new Lease(provider,instance,lease.generation(),lease.registered(),lease.heartbeat(),lease.expires(),snapshot);
            audit.accept(RuntimeEvent.REPLAYED,provider);
            entries.put(key,new Entry(checked,previous.deadline));
            mutationEpoch++;
            return checked;
        }
        if (entries.size() >= policy.capacity() || entries.keySet().stream().filter(k -> k.provider.equals(provider)).count()
                >= policy.perProvider()) {
            audit.accept(RuntimeEvent.CAPACITY,provider);
            throw new IllegalStateException("RUNTIME_CAPACITY");
        }
        audit.accept(alreadyRecorded ? RuntimeEvent.REPLACED : RuntimeEvent.REGISTERED,provider);
        var now = clock.instant();
        return put(key,new Lease(provider,instance,UUID.randomUUID(),now,now,now.plusSeconds(policy.leaseSeconds()),snapshot));
    }

    private Lease put(Key key,Lease lease) {
        entries.put(key,new Entry(lease,ticker.getAsLong() + Duration.ofSeconds(policy.leaseSeconds()).toNanos()));
        mutationEpoch++;
        return lease;
    }

    @Override public synchronized Lease get(String provider,String id) {
        checkOpen();
        var key = new Key(provider,id);
        var entry = entries.get(key);
        if (entry == null) throw new NoSuchElementException();
        if (ticker.getAsLong() - entry.deadline >= 0) {
            audit.accept(RuntimeEvent.EXPIRED,provider);
            entries.remove(key);
            mutationEpoch++;
            throw new IllegalStateException("EXPIRED_LEASE");
        }
        return entry.lease;
    }

    @Override public synchronized Lease renew(String provider,String id,UUID generation,UUID snapshot) {
        var existing = get(provider,id);
        fence(existing,generation);
        var now = clock.instant();
        return put(new Key(provider,id),new Lease(provider,existing.instance(),generation,existing.registered(),now,
                now.plusSeconds(policy.leaseSeconds()),snapshot));
    }

    @Override public synchronized void remove(String provider,String id,UUID generation) {
        checkOpen();
        var key = new Key(provider,id);
        var existing = entries.get(key);
        if (existing != null) {
            fence(existing.lease,generation);
            audit.accept(RuntimeEvent.DEREGISTERED,provider);
            entries.remove(key);
            mutationEpoch++;
        }
    }

    /** Check the same monotonic deadline again after a publication read, without reclaiming a slot. */
    synchronized boolean active(Lease lease) {
        checkOpen();
        var entry = entries.get(new Key(lease.provider(), lease.instance().instanceId()));
        return entry != null && entry.lease.equals(lease) && ticker.getAsLong() - entry.deadline < 0;
    }

    /** Capture retained candidates without reclaiming expired records or holding the
     * table lock across publication and authorization reads. */
    synchronized List<Lease> retainedCandidates(Set<String> providers, ProviderReadBudget budget) {
        checkOpen();
        var candidates = new ArrayList<Lease>();
        if (providers.isEmpty()) return candidates;
        for (var provider : new TreeSet<>(providers)) {
            for (var row : entries.tailMap(new Key(provider,""),true).entrySet()) {
                if (!row.getKey().provider().equals(provider)) break;
                budget.examine();
                candidates.add(row.getValue().lease);
            }
        }
        return candidates;
    }

    record CandidatePage(List<Lease> items,String next,long epoch) {}

    /** One ordered provider/offering range; denied rows are refilled by Registry admission. */
    synchronized CandidatePage retainedPage(String provider,String offering,String after,int size,Long expectedEpoch,
            ProviderReadBudget budget) {
        checkOpen();
        if (size<1 || size>64 || expectedEpoch!=null && expectedEpoch!=mutationEpoch)
            throw new IllegalStateException("PROVIDER_RUNTIME_CHANGED");
        var matches=new ArrayList<Lease>();
        var range=entries.tailMap(new Key(provider,after==null?"":after),after==null);
        for (var row:range.entrySet()) {
            if (!row.getKey().provider().equals(provider)) break;
            budget.examine();
            if (offering!=null && !row.getValue().lease.instance().offerings().contains(offering)) continue;
            matches.add(row.getValue().lease);
            if (matches.size()>size) break;
        }
        boolean more=matches.size()>size;
        if (more) matches.removeLast();
        return new CandidatePage(List.copyOf(matches),more?matches.getLast().instance().instanceId():null,
                mutationEpoch);
    }

    synchronized List<Lease> retainedExact(String provider,Set<String> ids,ProviderReadBudget budget) {
        checkOpen();
        var selected=new ArrayList<Lease>();
        for (var id:new TreeSet<>(ids)) {
            budget.examine();
            var row=entries.get(new Key(provider,id));
            if (row!=null) selected.add(row.lease);
        }
        return List.copyOf(selected);
    }

    synchronized long candidateEpoch() { checkOpen(); return mutationEpoch; }

    /** Observe already verified candidates at one tick. Renewal of the same
     * generation retains the verified pins and uses the new expiry. */
    synchronized RuntimeRegistry.ProviderObservation observeVerified(List<Lease> verified, ProviderReadBudget budget) {
        checkOpen();
        var items = new ArrayList<RuntimeRegistry.ProviderLease>();
        long now = ticker.getAsLong();
        Instant observedAt = clock.instant();
        long heartbeat = Duration.ofSeconds(policy.heartbeatSeconds()).toNanos();
        for (var candidate : verified) {
            budget.examine();
            var pins = candidate.instance();
            var entry = entries.get(new Key(candidate.provider(),pins.instanceId()));
            if (entry == null || !entry.lease.generation().equals(candidate.generation())
                    || !entry.lease.instance().equals(pins)) continue;
            long remaining = entry.deadline - now;
            var status = remaining <= 0 ? RuntimeRegistry.LeaseStatus.EXPIRED
                    : remaining <= heartbeat ? RuntimeRegistry.LeaseStatus.EXPIRING : RuntimeRegistry.LeaseStatus.ACTIVE;
            items.add(new RuntimeRegistry.ProviderLease(candidate.provider(),pins.instanceId(),pins.asset(),
                    pins.offerings(),pins.bindings(),status,entry.lease.heartbeat(),entry.lease.expires()));
        }
        return new RuntimeRegistry.ProviderObservation(observedAt,items);
    }

    private void fence(Lease existing,UUID generation) {
        if (!existing.generation().equals(generation)) {
            audit.accept(RuntimeEvent.STALE_GENERATION,existing.provider());
            throw new IllegalStateException("STALE_GENERATION");
        }
    }

    @Override public synchronized List<Lease> candidates(String provider,String asset,String offering,String binding) {
        checkOpen();
        long now = ticker.getAsLong();
        return entries.values().stream().filter(entry -> now - entry.deadline < 0).map(Entry::lease).filter(l -> l.provider().equals(provider)
                && l.instance().asset().equals(asset) && (offering == null || l.instance().offerings().contains(offering))
                && (binding == null || l.instance().bindings().contains(binding))).sorted(Comparator.comparing(l -> l.instance().instanceId())).toList();
    }

    @Override public synchronized int expire() {
        checkOpen();
        long now = ticker.getAsLong();
        int before = entries.size();
        entries.values().removeIf(entry -> now - entry.deadline >= 0);
        if (before != entries.size()) audit.accept(RuntimeEvent.EXPIRED,null);
        if (before != entries.size()) mutationEpoch++;
        return before - entries.size();
    }

    private void checkOpen() {
        if (closed) throw new IllegalStateException("SERVICE_SHUTDOWN");
    }

    @Override public synchronized void close() {
        entries.clear();
        closed = true;
    }
}
