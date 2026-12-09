package com.guard5g.history;

import static org.junit.Assert.assertEquals;

import com.guard5g.History;
import java.util.List;
import org.junit.Test;

public final class IncidentGroupTest {
    @Test public void groupsEventsByIncidentIdAndPreservesLegacyEntries() {
        var entries = List.of(
                new History.Entry(1000L, "Switched to 4G", 5000L, null, "fallback_alert", "5G", "4G", 1, "policy", "inc-1"),
                new History.Entry(2000L, "Stay on 4G selected", null, null, "user_action", null, null, 1, "notification", "inc-1"),
                new History.Entry(5000L, "Recovered to reported 5G", null, null, "recovery_alert", "4G", "5G", 1, "policy", "inc-1"),
                new History.Entry(6000L, "Legacy event", null, null, "legacy", null, null, null, null, null)
        );
        var groups = IncidentGroup.group(entries);
        assertEquals(2, groups.size());
        assertEquals("Legacy event", groups.get(0).summaryTitle);
        assertEquals("inc-1", groups.get(1).incidentId);
        assertEquals(3, groups.get(1).timeline.size());
        assertEquals("Stay on 4G selected - Recovered to 5G", groups.get(1).outcome);
    }
}
