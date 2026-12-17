package com.guard5g.analytics;

import com.guard5g.ActivityData;
import java.time.Instant;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;

/** Elapsed exposure by local clock hour, for the same ordered intervals used by ActivityData. */
public final class ObservationHours {
    private ObservationHours() {}

    public static long[] duration(List<ActivityData.Interval> intervals, long from, long until, ZoneId zone) {
        long[] result = new long[24];
        long covered = Long.MIN_VALUE;
        for (var interval : intervals) {
            if (interval.end() <= interval.start()) continue;
            long start = Math.max(covered, interval.start());
            covered = Math.max(covered, interval.end());
            if (start >= interval.end()) continue;
            long cursor = Math.max(from, start - interval.clockOffset());
            long end = Math.min(until, interval.end() - interval.clockOffset());
            while (cursor < end) {
                var instant = Instant.ofEpochMilli(cursor);
                var time = instant.atZone(zone);
                long next = time.truncatedTo(ChronoUnit.HOURS).plusHours(1).toInstant().toEpochMilli();
                var transition = zone.getRules().nextTransition(instant);
                if (transition != null) next = Math.min(next, transition.getInstant().toEpochMilli());
                next = Math.min(next, end);
                if (next <= cursor) next = Math.min(end, cursor + 60000);
                result[time.getHour()] += next - cursor;
                cursor = next;
            }
        }
        return result;
    }
}
