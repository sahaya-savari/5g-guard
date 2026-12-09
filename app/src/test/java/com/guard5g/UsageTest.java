package com.guard5g;

import java.time.ZonedDateTime;
import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class UsageTest {
    @Test public void dailyStartsOnLocalCalendarDate() {
        check("2026-03-01", 0, "2026-03-01");
    }

    @Test public void day31ClampsToShortAndLeapMonths() {
        check("2026-02-28", 31, "2026-02-28");
        check("2028-03-01", 31, "2028-02-29");
    }

    @Test public void billingCycleCanStartInPreviousYear() {
        check("2026-01-01", 15, "2025-12-15");
    }

    @Test public void budgetThresholdsHandleCrossedLevelsAndUnavailableTotals() {
        assertEquals(0, Usage.threshold(799, 1000));
        assertEquals(80, Usage.threshold(800, 1000));
        assertEquals(100, Usage.threshold(1000, 1000));
        assertEquals(0, Usage.threshold(-1, 1000));
        assertEquals(0, Usage.threshold(10, 0));
    }

    @Test public void dailyWindowsRespectDstAndPartialToday() {
        ZonedDateTime start = ZonedDateTime.parse("2026-03-07T00:00:00-05:00[America/New_York]");
        ZonedDateTime now = ZonedDateTime.parse("2026-03-09T08:00:00-04:00[America/New_York]");
        var windows = Usage.dailyWindows(start.toInstant().toEpochMilli(), now);
        assertEquals(3, windows.size());
        assertEquals(23 * 3600000L, windows.get(1).until() - windows.get(1).from());
        assertEquals(now.toInstant().toEpochMilli(), windows.get(2).until());
        assertEquals(windows.get(0).until(), windows.get(1).from());
    }

    @Test public void billingChartIncludesEveryDayInSelectedCycle() {
        ZonedDateTime now = ZonedDateTime.parse("2026-12-09T08:00:00+05:30[Asia/Kolkata]");
        long from = Usage.periodStart(now, 1).toInstant().toEpochMilli();
        assertEquals(9, Usage.dailyWindows(from, now).size());
        assertEquals(1, Usage.dailyWindows(Usage.periodStart(now, 0).toInstant().toEpochMilli(), now).size());
        assertEquals(0, Usage.dailyWindows(now.plusDays(1).toInstant().toEpochMilli(), now).size());
    }

    private void check(String date, int resetDay, String expected) {
        ZonedDateTime now = ZonedDateTime.parse(date + "T08:00:00+05:30[Asia/Kolkata]");
        assertEquals(expected, Usage.periodStart(now, resetDay).toLocalDate().toString());
    }
}
