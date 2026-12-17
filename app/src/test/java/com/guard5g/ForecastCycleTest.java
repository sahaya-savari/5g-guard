package com.guard5g;

import com.guard5g.analytics.DataForecastEngine;
import java.time.*;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class ForecastCycleTest {
    @Test public void oneWindowSuppliesBothCurveAndText() {
        var days = Collections.nCopies(11, 750_000_000L);
        var result = DataForecastEngine.cycle(days, 9_000_000_000L, 20_000, 12, 31);
        assertEquals(12, result.cumulative().size());
        assertEquals(result.forecast().usedBytes(), result.cumulative().get(11).longValue());
        assertEquals(23_250_000_000L, result.forecast().estimatedCycleTotalBytes());
        assertTrue(result.forecast().likelyToExceed());
        assertEquals(750_000_000.0, result.forecast().dailyAverageBytes(), 0);
        assertEquals(9_000_000_000L, DataForecastEngine.cycle(days, 9_000_000_000L, 0, 12, 12)
                .forecast().estimatedCycleTotalBytes());
    }

    @Test public void inconsistentMissingOrNegativeDataCannotProduceALine() {
        for (var list : List.of(Arrays.asList(1L, null), List.of(1L, -1L), List.of(1L),
                List.of(2L, 2L), List.of(Long.MAX_VALUE, 1L))) {
            var result = DataForecastEngine.cycle(list, 3L, 0, 3, 31);
            assertFalse(result.forecast().sufficientHistory());
            assertTrue(result.cumulative().isEmpty());
        }
        assertFalse(DataForecastEngine.cycle(List.of(1L, 1L), null, 0, 3, 31).forecast().sufficientHistory());
        assertTrue(DataForecastEngine.cycle(List.of(0L, 0L), 0L, 0, 3, 31).forecast().sufficientHistory());
        assertNull(Usage.combined(Long.MAX_VALUE, 1L));
        assertNull(Usage.combined(null, 1L));
        assertNull(Usage.combined(-1L, 1L));
        assertEquals(Long.valueOf(0), Usage.combined(0L, 0L));
    }

    @Test public void shortMonthDoesNotMoveSubsequentResetDay() {
        var before = ZonedDateTime.of(2024, 2, 28, 23, 59, 0, 0, ZoneId.of("Asia/Kolkata"));
        var start = Usage.periodStart(before, 31).toLocalDate();
        assertEquals(LocalDate.of(2024, 1, 31), start);
        var leapDay = Usage.nextReset(start, 31);
        assertEquals(leapDay, Usage.periodStart(before.plusMinutes(1), 31).toLocalDate());
        assertEquals(LocalDate.of(2024, 3, 31), Usage.nextReset(leapDay, 31));
    }
}
