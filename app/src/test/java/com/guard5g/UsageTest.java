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

    private void check(String date, int resetDay, String expected) {
        ZonedDateTime now = ZonedDateTime.parse(date + "T08:00:00+05:30[Asia/Kolkata]");
        assertEquals(expected, Usage.periodStart(now, resetDay).toLocalDate().toString());
    }
}
