// SPDX-License-Identifier: Apache-2.0
package org.karabakom.discovery;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.locks.ReentrantLock;
import org.apache.jena.rdf.model.Model;
import org.apache.jena.vocabulary.RDFS;

/** Process-local five-minute ring. No raw search, caller, endpoint or individual sample is retained. */
final class SearchStatistics {
    private static final long STEP = 300_000;
    private static final int CAPACITY = 7*24*12;
    private static final int MAX_GROUPS = 32;
    private final Clock clock;
    private final long started;
    private long latest;
    private final Bucket[] ring = new Bucket[CAPACITY];
    private final ReentrantLock lock = new ReentrantLock();
    private final AtomicLong lastMiss = new AtomicLong(Long.MIN_VALUE);

    SearchStatistics(Clock clock) {
        this.clock = clock;
        started = clock.millis();
        latest = started/STEP;
    }

    record Key(UUID id,String label) {}
    record Point(long start,long count,Double average,Integer p95) {}
    record Series(String label,Point total,List<Point> points) {}
    record Report(long from,long until,boolean incomplete,boolean limited,Series all,List<Series> top) {}

    /** Only confirmed published meanings may contribute a name. Unresolved searches count under Other. */
    static Key identify(DiscoveryService.Request request,String capability,Model model,
                        ContractCompatibility.Assessment assessment,Set<String> grants) {
        var labels = new TreeMap<String,String>();
        if (request.capability()!=null) {
            if (!capability.equals(request.capability())) return null;
            String name = grants.contains(capability) ? ContractCompatibility.single(
                    model.getResource(capability),RDFS.label.getURI()) : null;
            if (name==null || name.isBlank()) name=capability.substring(Math.max(capability.lastIndexOf(':'),
                    Math.max(capability.lastIndexOf('/'),capability.lastIndexOf('#')))+1).replace('_',' ').replace('-',' ');
            labels.put(capability,name);
        } else {
            for (var condition : assessment.conditions()) {
                int index = condition.requestIndex();
                if (index<0 || index>=request.outputs().size() || condition.outcome()!=Compatibility.ESTABLISHED
                        || !condition.code().startsWith("OUTPUT_") || condition.slot()==null
                        || !grants.contains(condition.slot())) continue;
                var field = request.outputs().get(index);
                if (field.mapping()!=null || field.meaning()==null) continue;
                var slot = model.getResource(condition.slot());
                String resolved = ContractCompatibility.publishedMeaning(slot,grants);
                if (!field.meaning().equals(resolved)) continue;
                String label = ContractCompatibility.single(slot,RDFS.label.getURI());
                if (label!=null) labels.put(resolved,label);
            }
            if (request.outputs().stream().anyMatch(f -> f.meaning()==null || !labels.containsKey(f.meaning())))
                return null;
        }
        String label = String.join(" + ",labels.values()).strip();
        if (label.isBlank() || label.length()>160 || label.contains("://") || label.contains("urn:")
                || label.chars().anyMatch(Character::isISOControl)) return null;
        String id = (request.capability()==null?"output":"capability")+'\n'+String.join("\n",labels.keySet());
        return new Key(UUID.nameUUIDFromBytes(id.getBytes(StandardCharsets.UTF_8)),label);
    }

    // Upper-bound histogram with finer resolution for fast searches. Merge bins before taking p95.
    private static final int[] UPPER = {1,2,3,4,5,6,7,8,9,10,12,14,16,18,20,22,24,26,28,30,
            32,34,36,38,40,42,44,46,48,50,55,60,65,70,75,80,85,90,95,100,110,120,130,140,
            150,160,170,180,190,200,225,250,275,300,350,400,450,500,600,700,800,900,1000,
            1250,1500,1750,2000,2500,3000,3500,4000,4500,5000,Integer.MAX_VALUE};
    private static final class Times {
        long count,nanos;
        int maximum;
        final int[] bins = new int[UPPER.length];
        void add(long duration) {
            int ms=(int)Math.min(Integer.MAX_VALUE,Math.ceil(duration/1_000_000.0));
            int i=Arrays.binarySearch(UPPER,ms);
            bins[i<0?-i-1:i]++;
            count++;
            nanos+=duration;
            maximum=Math.max(maximum,ms);
        }
        void merge(Times other) {
            count+=other.count;
            nanos+=other.nanos;
            maximum=Math.max(maximum,other.maximum);
            for (int i=0;i<bins.length;i++) bins[i]+=other.bins[i];
        }
        Point point(long start) {
            if (count==0) return new Point(start,0,null,null);
            long rank=count-count/20;
            int i=0;
            while (rank>bins[i]) rank-=bins[i++];
            return new Point(start,count,nanos/1_000_000.0/count,Math.min(maximum,UPPER[i]));
        }
    }

    private static final class Bucket {
        final long tick;
        final Times all = new Times();
        final Map<UUID,Times> groups = new HashMap<>();
        final Map<UUID,String> names = new HashMap<>();
        boolean limited;
        Bucket(long tick) { this.tick=tick; }
    }

    // Advance on both read and write, including a long idle period. Never reopen a closed bucket.
    private void advance(long tick) {
        if (tick<=latest) return;
        for (long i=Math.max(latest+1,tick-CAPACITY+1);i<=tick;i++)
            ring[Math.floorMod(i,CAPACITY)]=null;
        latest=tick;
    }

    void record(Key key,long nanos) {
        long now=clock.millis();
        if (!lock.tryLock()) {
            lastMiss.set(now);
            return;
        }
        try {
            long tick=now/STEP;
            if (tick<latest) {
                lastMiss.set(now);
                return;
            }
            advance(tick);
            int slot=Math.floorMod(tick,CAPACITY);
            var b=ring[slot];
            if (b==null || b.tick!=tick) ring[slot]=b=new Bucket(tick);
            b.all.add(nanos);
            if (key==null) return;
            if (b.groups.size()>=MAX_GROUPS && !b.groups.containsKey(key.id())) {
                b.limited=true;
                return;
            }
            b.names.putIfAbsent(key.id(),key.label());
            b.groups.computeIfAbsent(key.id(),ignored -> new Times()).add(nanos);
        } finally { lock.unlock(); }
    }

    Report report(int hours) {
        int step=switch(hours) {
            case 1 -> 1;
            case 24 -> 12;
            case 168 -> 288;
            default -> throw new IllegalArgumentException("MALFORMED_REQUEST");
        };
        long now,first;
        var buckets=new Bucket[hours*12];
        // Completed buckets are immutable. Copy only the live one, keeping ranking off the writer path.
        lock.lock();
        try {
            now=clock.millis();
            if (now/STEP<latest) throw new IllegalStateException("DISCOVERY_UNAVAILABLE");
            advance(now/STEP);
            first=latest+1-buckets.length;
            for (int i=0;i<buckets.length;i++) {
                long tick=first+i;
                var b=ring[Math.floorMod(tick,CAPACITY)];
                if (b==null || b.tick!=tick) continue;
                if (i==buckets.length-1) {
                    var copy=new Bucket(tick);
                    copy.all.merge(b.all);
                    copy.names.putAll(b.names);
                    b.groups.forEach((id,times)->copy.groups.computeIfAbsent(id,k->new Times()).merge(times));
                    copy.limited=b.limited;
                    buckets[i]=copy;
                } else buckets[i]=b;
            }
        } finally { lock.unlock(); }
        var counts=new HashMap<UUID,Long>();
        var names=new HashMap<UUID,String>();
        boolean limited=false;
        for (var b : buckets) {
            if (b==null) continue;
            limited|=b.limited;
            names.putAll(b.names);
            b.groups.forEach((id,times)->counts.merge(id,times.count,Long::sum));
        }
        var top=counts.keySet().stream().sorted(Comparator.<UUID>comparingLong(counts::get).reversed()
                .thenComparing(names::get).thenComparing(UUID::compareTo)).limit(5)
                .map(id->series(buckets,first,step,id,names.get(id))).toList();
        return new Report(Math.max(started,first*STEP),now,lastMiss.get()>=first*STEP,limited,
                series(buckets,first,step,null,""),top);
    }

    private Series series(Bucket[] buckets,long first,int step,UUID id,String label) {
        var points=new ArrayList<Point>();
        var total=new Times();
        for (int i=0;i<buckets.length;i+=step) {
            var part=new Times();
            for (int j=i;j<i+step;j++) {
                var b=buckets[j];
                if (b==null) continue;
                var times=id==null?b.all:b.groups.get(id);
                if (times!=null) part.merge(times);
            }
            total.merge(part);
            points.add(part.point((first+i)*STEP));
        }
        return new Series(label,total.point(Math.max(started,first*STEP)),points);
    }
}
