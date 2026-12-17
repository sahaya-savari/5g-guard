package com.guard5g;

import java.util.List;
import org.junit.Test;
import static org.junit.Assert.*;

public class ActivityDataTest {
    @Test public void clipsObservedTimeAndCountsRecordedMonitoringGaps() {
        var summary = ActivityData.summarize(List.of(
                new ActivityData.Interval(100, 300, "5G"),
                new ActivityData.Interval(400, 500, "4G"),
                new ActivityData.Interval(480, 600, "Wi-Fi"),
                new ActivityData.Interval(800, 1100, "Other cellular")),
                List.of(new ActivityData.Gap(100, 300), new ActivityData.Gap(800, 1100)), 200, 1000);
        assertEquals(500, summary.observed());
        assertEquals(300, summary.gaps());
        assertEquals(Long.valueOf(100), summary.durations().get("Wi-Fi"));
        assertEquals(Long.valueOf(200), summary.durations().get("Other cellular"));
    }

    @Test public void timeBeforeMonitoringIsNotReportedAsAMonitoringGap() {
        var summary = ActivityData.summarize(List.of(), List.of(), 200, 1000);
        assertEquals(0, summary.observed());
        assertEquals(0, summary.gaps());
    }

    @Test public void liveTrafficRequiresBothSupportedCountersAndAvoidsOverflow() {
        assertEquals(30, ActivityData.totalTrafficBytes(10, 20));
        assertEquals(-1, ActivityData.totalTrafficBytes(-1, 20));
        assertEquals(-1, ActivityData.totalTrafficBytes(10, -1));
        assertEquals(-1, ActivityData.totalTrafficBytes(Long.MAX_VALUE, 1));
    }

    @Test public void clockCorrectionsMapToWallPeriodsAndPreserveRepeatedIntervals() {
        assertTrue(ActivityData.wallClockChanged(10000, 3000));
        assertTrue(ActivityData.wallClockChanged(-10000, 3000));
        assertFalse(ActivityData.wallClockChanged(3000, 3000));
        assertEquals(13000, ActivityData.observationEnd(10000, 20000, 3000));
        assertEquals(13000, ActivityData.observationEnd(10000, 5000, 3000));
        assertEquals(new ActivityData.Interval(120, 170, "4G"),
                ActivityData.nonOverlappingInterval(100, 150, "4G", 120));
        assertEquals(new ActivityData.Interval(120, 150, "4G"),
                ActivityData.nonOverlappingInterval(100, 130, "4G", 120));
        assertNull(ActivityData.nonOverlappingInterval(100, 100, "4G", 120));
        var remapped = ActivityData.observationInterval(3600000, 3600030, 3600000, "4G");
        var summary = ActivityData.summarize(List.of(remapped), List.of(), 0, 30);
        assertEquals(30, summary.observed());
        var repeated = ActivityData.summarize(List.of(
                new ActivityData.Interval(100, 130, "5G"),
                new ActivityData.Interval(130, 160, "4G", 30)), List.of(), 100, 130);
        assertEquals(60, repeated.observed());
        assertEquals(Long.valueOf(30), repeated.durations().get("5G"));
        assertEquals(Long.valueOf(30), repeated.durations().get("4G"));
    }

    @Test public void quotesCommasQuotesAndMultilineCellsAndUsesCrlf() {
        assertEquals("\"a,b\",\"a\"\"b\",\"a\r\nb\",\"\"\r\n", ActivityData.csv("a,b", "a\"b", "a\r\nb", null));
        assertEquals("\"'=1+1\"\r\n", ActivityData.csv("=1+1"));
    }

    @Test public void gapReasonsFiltersAndIncidentOutcomesMapCleanly() {
        var gap = new History.Entry(100, "Monitoring gap detected", null, null,
                "monitoring_gap", "5G", "4G", 1, "observation_delay", null);
        var reboot = new History.Entry(200, "Phone rebooted; monitoring stopped", null, "Reboot or update",
                "monitoring_gap", null, "Stopped", null, "boot_receiver", null);
        var fallback = new History.Entry(300, "Switched to 4G", null, null,
                "fallback_alert", "5G", "4G", 1, "telephony_policy", "inc-1");
        var stay = new History.Entry(350, "Stay on 4G selected", null, null,
                "user_action", null, null, 1, "notification_action", "inc-1");
        var rec = new History.Entry(400, "Recovered to reported 5G", null, null,
                "recovery_alert", "4G", "5G", 1, "telephony_policy", "inc-1");

        assertEquals("System interruption", ActivityData.gapReasonLabel(gap));
        assertEquals("Phone rebooted", ActivityData.gapReasonLabel(reboot));
        assertTrue(ActivityData.matchesFilter(fallback, 1));
        assertFalse(ActivityData.matchesFilter(fallback, 2));
        assertTrue(ActivityData.matchesFilter(gap, 2));
        assertTrue(ActivityData.matchesFilter(stay, 3));
        assertEquals("Stay on 4G selected · Recovered to 5G",
                ActivityData.incidentOutcome(fallback, List.of(fallback, stay, rec)));
    }

    @Test public void matchingARecoveryPreservesTheWholeIncident() {
        var start = new History.Entry(100, "Switched", null, null, "fallback_alert",
                "5G", "4G", 42, "Android", "fixture");
        var end = new History.Entry(200, "மீட்பு", null, null, "recovery_alert",
                "4G", "5G", 42, "Android", "fixture");
        var groups = com.guard5g.history.IncidentGroup.group(List.of(end, start));
        assertEquals(1, groups.size());
        var steps = groups.get(0).timeline;
        assertTrue(ActivityData.matchesIncident(steps, 1, "  மீட்பு "));
        assertTrue(ActivityData.matchesIncident(steps, 1, "42"));
        assertTrue(ActivityData.matchesIncident(steps, 1, "बदला", value -> "4G पर बदला"));
        assertFalse(ActivityData.matchesIncident(steps, 2, "बदला", value -> "4G पर बदला"));
        assertTrue(ActivityData.matchesIncident(steps, 1, "swITCHed"));
        assertFalse(ActivityData.matchesIncident(steps, 2, "switched"));
        assertFalse(ActivityData.matchesIncident(steps, 0, "zzzz"));
        assertEquals(List.of(start, end), steps);
    }
}
