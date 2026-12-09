package com.guard5g.budget;

import static org.junit.Assert.assertEquals;

import java.util.List;
import org.junit.Test;

public final class AppBudgetStoreTest {
    @Test public void evaluatesThresholdsAndSerializesJson() {
        assertEquals(0, AppBudgetStore.threshold(500_000L, 10L, 80));
        assertEquals(80, AppBudgetStore.threshold(8_000_000L, 10L, 80));
        assertEquals(100, AppBudgetStore.threshold(10_000_000L, 10L, 80));

        var list = List.of(new AppBudgetStore.AppBudget(10123, "Browser", 500L, 5000L, 80));
        String json = AppBudgetStore.toJson(list);
        var parsed = AppBudgetStore.parseJson(json);
        assertEquals(1, parsed.size());
        assertEquals(10123, parsed.get(0).uid());
        assertEquals("Browser", parsed.get(0).label());
        assertEquals(500L, parsed.get(0).dailyMb());
        assertEquals(5000L, parsed.get(0).monthlyMb());
    }
}
