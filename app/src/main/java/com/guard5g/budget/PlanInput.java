package com.guard5g.budget;

import java.math.BigDecimal;
import java.time.LocalDate;
import com.guard5g.budget.MobilePlanStore.PlanConfig;
import com.guard5g.budget.MobilePlanStore.PlanType;

/** Converts displayed decimal GB to whole decimal MB without rounding or changing hidden budgets. */
public final class PlanInput {
    private PlanInput() {}

    public enum Field { DAILY, CYCLE, VALIDITY, DAY, HOUR, WARN, NAME, NOTES }

    public static boolean daily(PlanType type) {
        return type == PlanType.FIXED_DAILY || type == PlanType.UNLIMITED_5G_DAILY;
    }

    public static boolean cycle(PlanType type) {
        return type == PlanType.FIXED_MONTHLY || type == PlanType.CUSTOM_CYCLE;
    }

    public static String gb(long mb) {
        return mb == 0 ? "" : BigDecimal.valueOf(mb, 3).stripTrailingZeros().toPlainString();
    }

    public static long parse(Field field, String raw) {
        String value = raw.trim().replace(',', '.');
        boolean amount = field == Field.DAILY || field == Field.CYCLE;
        if (value.length() > 32 || !value.matches(amount ? "[0-9]+([.][0-9]{1,3})?" : "[0-9]+"))
            throw new IllegalArgumentException(field.name());
        long result;
        try {
            result = new BigDecimal(value).movePointRight(amount ? 3 : 0).longValueExact();
        } catch (ArithmeticException ex) {
            throw new IllegalArgumentException(field.name(), ex);
        }
        long min = field == Field.HOUR ? 0 : field == Field.WARN ? 10 : 1;
        long max = switch (field) {
            case DAILY, CYCLE -> Long.MAX_VALUE / 1_000_000L;
            case VALIDITY -> 366;
            case DAY -> 31;
            case HOUR -> 23;
            case WARN -> 99;
            default -> throw new IllegalArgumentException(field.name());
        };
        if (result < min || result > max) throw new IllegalArgumentException(field.name());
        return result;
    }

    public static PlanConfig config(PlanConfig original, PlanType type, LocalDate start,
                                    java.util.Map<Field, String> draft) {
        boolean active = type != PlanType.NONE;
        boolean capped = daily(type) || cycle(type);
        return new PlanConfig(type,
                active ? draft.get(Field.NAME) : original.planName(),
                daily(type) ? parse(Field.DAILY, draft.get(Field.DAILY)) : original.dailyAllowanceMb(),
                cycle(type) ? parse(Field.CYCLE, draft.get(Field.CYCLE)) : original.cycleAllowanceMb(),
                active ? (int) parse(Field.VALIDITY, draft.get(Field.VALIDITY)) : original.validityDays(),
                active ? start.toEpochDay() : original.startEpochDay(),
                cycle(type) ? (int) parse(Field.DAY, draft.get(Field.DAY)) : original.resetDay(),
                capped ? (int) parse(Field.HOUR, draft.get(Field.HOUR)) : original.resetHour(),
                capped ? (int) parse(Field.WARN, draft.get(Field.WARN)) : original.warnPercent(),
                original.subscriptionId(), active ? draft.get(Field.NOTES) : original.notes());
    }
}
