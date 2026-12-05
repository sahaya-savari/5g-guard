package com.guard5g;

import java.util.List;
import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class ActivityDataTest {
    @Test public void clipsToTodayAndCountsUnobservedTimeSeparately() {
        var summary = ActivityData.summarize(List.of(
                new ActivityData.Interval(100, 300, "5G"),
                new ActivityData.Interval(400, 500, "4G"),
                new ActivityData.Interval(480, 600, "Wi-Fi"),
                new ActivityData.Interval(800, 1100, "Other cellular")), 200, 1000);
        assertEquals(500, summary.observed());
        assertEquals(300, summary.gaps());
        assertEquals(Long.valueOf(100), summary.durations().get("Wi-Fi"));
        assertEquals(Long.valueOf(200), summary.durations().get("Unknown"));
    }

    @Test public void quotesCommasQuotesAndMultilineCellsAndUsesCrlf() {
        assertEquals("\"a,b\",\"a\"\"b\",\"a\r\nb\",\"\"\r\n", ActivityData.csv("a,b", "a\"b", "a\r\nb", null));
        assertEquals("\"'=1+1\"\r\n", ActivityData.csv("=1+1"));
    }
}
