package com.guard5g.budget;

import static org.junit.Assert.*;
import static com.guard5g.budget.PlanInput.Field.*;
import com.guard5g.budget.MobilePlanStore.PlanConfig;
import com.guard5g.budget.MobilePlanStore.PlanType;
import org.junit.Test;
import java.time.LocalDate;
import java.util.Map;

public class PlanInputTest {
    @Test public void decimalGbRoundTripsExactlyAndRejectsUnsafeValues() {
        for (long mb : new long[]{1, 12, 999, 1000, 1250, Long.MAX_VALUE / 1_000_000})
            assertEquals(mb, PlanInput.parse(DAILY, PlanInput.gb(mb)));
        assertEquals(1234, PlanInput.parse(CYCLE, "1,234"));
        for (String raw : new String[]{"", " ", "-1", "0.000", "0", "1.", "0.0001", "1e9",
                "1.2.3", "9223372036.855", "123456789012345678901234567890123"})
            assertThrows(IllegalArgumentException.class, () -> PlanInput.parse(DAILY, raw));
    }

    @Test public void allTypesKeepHiddenBudgetIdentityAndStartDate() {
        var start = LocalDate.of(2024, 2, 29);
        var original = new PlanConfig(PlanType.FIXED_DAILY, "old", 500, 5000, 28,
                start.toEpochDay(), 31, 23, 99, 42, "note");
        for (var type : PlanType.values()) {
            var draft = Map.of(DAILY, PlanInput.daily(type) ? "1.25" : "-1",
                    CYCLE, PlanInput.cycle(type) ? "10" : "", DAY, "1", VALIDITY, "366",
                    WARN, "10", HOUR, "0", NAME, "new", NOTES, "new note");
            var saved = PlanInput.config(original, type, start, draft);
            assertEquals(type, saved.type());
            assertEquals(42, saved.subscriptionId());
            assertEquals(start.toEpochDay(), saved.startEpochDay());
            assertEquals(PlanInput.daily(type) ? 1250 : 500, saved.dailyAllowanceMb());
            assertEquals(PlanInput.cycle(type) ? 10000 : 5000, saved.cycleAllowanceMb());
            assertEquals(PlanInput.cycle(type) ? 1 : 31, saved.resetDay());
            assertEquals(type == PlanType.NONE ? "note" : "new note", saved.notes());
        }
    }

    @Test public void exactIntegerBounds() {
        for (var field : new PlanInput.Field[]{VALIDITY, DAY, HOUR, WARN}) {
            int min = field == WARN ? 10 : field == HOUR ? 0 : 1;
            int max = field == WARN ? 99 : field == HOUR ? 23 : field == DAY ? 31 : 366;
            assertEquals(min, PlanInput.parse(field, "" + min));
            assertEquals(max, PlanInput.parse(field, "" + max));
            for (String raw : new String[]{"" + (min - 1), "" + (max + 1), "1.2", "", "-2"})
                assertThrows(IllegalArgumentException.class, () -> PlanInput.parse(field, raw));
        }
    }
}
