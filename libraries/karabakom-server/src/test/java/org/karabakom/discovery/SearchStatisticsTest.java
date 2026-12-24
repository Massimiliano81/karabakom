// SPDX-License-Identifier: Apache-2.0
package org.karabakom.discovery;

import java.time.*;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SearchStatisticsTest {
    private static final class Time extends Clock {
        Instant now = Instant.parse("2026-12-01T10:01:00Z");
        void advance(long minutes) { now=now.plusSeconds(minutes*60); }
        public ZoneId getZone(){return ZoneOffset.UTC;}
        public Clock withZone(ZoneId zone){return Clock.fixed(now,zone);}
        public Instant instant(){return now;}
    }
    private final Time time=new Time();
    private final SearchStatistics stats=new SearchStatistics(time);
    private final SearchStatistics.Key key=new SearchStatistics.Key(UUID.randomUUID(),"Status");

    @Test void noTrafficAndRestartAreNotZeroLatency() {
        assertNull(stats.report(1).all().total().average());
        stats.record(null,1_000_000);
        var report=stats.report(24);
        assertEquals(1,report.all().total().count());
        assertTrue(report.top().isEmpty());
        assertNull(report.all().points().getFirst().p95());
        assertEquals(0,new SearchStatistics(time).report(24).all().total().count());
        assertThrows(IllegalArgumentException.class,()->stats.report(2));
    }

    @Test void mergeSamplesBeforeComputingPercentilesAndMeans() {
        for (int i=0;i<19;i++) stats.record(key,10_000_000);
        time.advance(5);
        stats.record(key,110_000_000);
        var report=stats.report(1);
        assertEquals(20,report.all().total().count());
        assertEquals(15.0,report.all().total().average());
        assertEquals(10,report.all().total().p95());
        assertEquals(110,report.all().points().getLast().p95());
        assertEquals(report.all().points(),report.top().getFirst().points());
    }

    @Test void expiryAndRingReuse() {
        stats.record(key,1000);
        time.advance(60);
        assertEquals(0,stats.report(1).all().total().count());
        assertEquals(1,stats.report(24).all().total().count());
        time.advance(23*60);
        assertEquals(0,stats.report(24).all().total().count());
        assertEquals(1,stats.report(168).all().total().count());
        time.advance(6*24*60);
        assertEquals(0,stats.report(168).all().total().count());
        stats.record(key,20_000_000);
        assertEquals(1,stats.report(168).all().total().count());
        assertEquals(20,stats.report(168).all().total().p95());
    }

    @Test void distinctIdentitiesAndOverflowPreserveTotals() {
        for (int i=0;i<40;i++) {
            var group=new SearchStatistics.Key(UUID.randomUUID(),"Status");
            for (int j=0;j<=i;j++) stats.record(group,1000);
        }
        var report=stats.report(168);
        assertEquals(5,report.top().size());
        assertEquals(820,report.all().total().count());
        assertTrue(report.limited());
        assertEquals(32,report.top().getFirst().total().count());
        assertEquals(28,report.top().getLast().total().count());
    }
}
