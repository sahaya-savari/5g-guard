package com.guard5g.analytics;

import com.guard5g.ActivityData.Interval;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class ObservationHoursTest {
    @Test public void overlapOffsetMidnightAndExclusiveEnd() {
        long hour = 3600000L;
        var hours = ObservationHours.duration(List.of(
                new Interval(23 * hour, 24 * hour + 5000, "5G", 5000),
                new Interval(24 * hour, 25 * hour + 5000, "4G", 5000)),
                24 * hour - 1000, 26 * hour, ZoneOffset.UTC);
        assertEquals(1000, hours[23]);
        assertEquals(hour, hours[0]);
        assertEquals(0, hours[1]);
    }

    @Test public void repeatedHourHasDoubleExposureAndSkippedHourHasNone() {
        var zone = ZoneId.of("America/New_York");
        long fall = Instant.parse("2026-11-01T05:00:00Z").toEpochMilli();
        long spring = Instant.parse("2026-03-08T06:00:00Z").toEpochMilli();
        for (long start : new long[]{fall, spring}) {
            long end = start + 7200000;
            var hours = ObservationHours.duration(List.of(new Interval(start, end, "4G")), start, end, zone);
            assertEquals(start == fall ? 7200000 : 3600000, hours[1]);
            assertEquals(0, hours[2]);
            assertEquals(start == fall ? 0 : 3600000, hours[3]);
        }
    }
}
