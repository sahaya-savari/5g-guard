package com.guard5g;

import android.app.AppOpsManager;
import android.app.usage.NetworkStatsManager;
import android.content.Context;
import android.net.ConnectivityManager;
import android.os.Process;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

final class Usage {
    record Reading(Long mobile, Long wifi, long from, long until) {}
    record DayReading(long from, long until, Long mobile, Long wifi) {}
    record Window(long from, long until) {}

    static int threshold(long used, long limit) {
        if (limit <= 0 || used < 0) return 0;
        if (used >= limit) return 100;
        return used >= limit - limit / 5 ? 80 : 0;
    }

    static boolean allowed(Context context) {
        return context.getSystemService(AppOpsManager.class).unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.getPackageName()) == AppOpsManager.MODE_ALLOWED;
    }

    static ZonedDateTime periodStart(ZonedDateTime now, int resetDay) {
        if (resetDay == 0) return now.toLocalDate().atStartOfDay(now.getZone());
        YearMonth month = YearMonth.from(now);
        var date = month.atDay(Math.min(resetDay, month.lengthOfMonth()));
        if (date.isAfter(now.toLocalDate())) {
            month = month.minusMonths(1);
            date = month.atDay(Math.min(resetDay, month.lengthOfMonth()));
        }
        return date.atStartOfDay(now.getZone());
    }

    static java.time.LocalDate nextReset(java.time.LocalDate cycleStart, int resetDay) {
        YearMonth next = YearMonth.from(cycleStart).plusMonths(1);
        return next.atDay(Math.min(resetDay, next.lengthOfMonth()));
    }

    static Long combined(Long first, Long second) {
        if (first == null || second == null || first < 0 || second < 0 || second > Long.MAX_VALUE - first) return null;
        return first + second;
    }

    static Reading read(Context context, int resetDay, boolean includeWifi) {
        ZonedDateTime now = ZonedDateTime.now();
        long from = periodStart(now, resetDay).toInstant().toEpochMilli();
        long until = now.toInstant().toEpochMilli();
        if (!allowed(context)) return new Reading(null, null, from, until);
        NetworkStatsManager manager = context.getSystemService(NetworkStatsManager.class);
        return new Reading(query(manager, ConnectivityManager.TYPE_MOBILE, from, until),
                includeWifi ? query(manager, ConnectivityManager.TYPE_WIFI, from, until) : null, from, until);
    }

    static Reading readRange(Context context, long from, long until) {
        if (!allowed(context)) return new Reading(null, null, from, until);
        NetworkStatsManager manager = context.getSystemService(NetworkStatsManager.class);
        return new Reading(query(manager, ConnectivityManager.TYPE_MOBILE, from, until), query(manager, ConnectivityManager.TYPE_WIFI, from, until), from, until);
    }

    static List<DayReading> lastSevenDays(Context context) {
        long until = System.currentTimeMillis();
        long start = ZonedDateTime.now().toLocalDate().minusDays(6).atStartOfDay(ZonedDateTime.now().getZone()).toInstant().toEpochMilli();
        return daysInRange(context, start, until);
    }

    static List<DayReading> daysSince(Context context, long start) {
        return daysInRange(context, start, System.currentTimeMillis());
    }

    static List<DayReading> daysInRange(Context context, long start, long end) {
        return daysInRange(context, start, end, () -> true);
    }

    static List<DayReading> daysInRange(Context context, long start, long end, java.util.function.BooleanSupplier active) {
        List<DayReading> days = new ArrayList<>();
        if (!allowed(context) || end <= start) return days;
        ZonedDateTime endTime = Instant.ofEpochMilli(end).atZone(ZoneId.systemDefault());
        NetworkStatsManager manager = context.getSystemService(NetworkStatsManager.class);
        for (Window window : dailyWindows(start, endTime)) {
            if (!active.getAsBoolean()) return java.util.List.of();
            days.add(new DayReading(window.from(), window.until(),
                    query(manager, ConnectivityManager.TYPE_MOBILE, window.from(), window.until()),
                    query(manager, ConnectivityManager.TYPE_WIFI, window.from(), window.until())));
        }
        return days;
    }

    static List<Window> dailyWindows(long start, ZonedDateTime end) {
        List<Window> windows = new ArrayList<>();
        long endMs = end.toInstant().toEpochMilli();
        if (endMs <= start) return windows;
        ZonedDateTime startDay = Instant.ofEpochMilli(start).atZone(end.getZone()).toLocalDate().atStartOfDay(end.getZone());
        ZonedDateTime endDay = end.toLocalDate().atStartOfDay(end.getZone());
        long totalDays = Math.max(1L, ChronoUnit.DAYS.between(startDay.toLocalDate(), endDay.toLocalDate()) + 1L);
        long stepDays = Math.max(1L, (totalDays + 31L) / 32L);
        ZonedDateTime day = startDay;
        while (day.isBefore(end) && windows.size() < 32) {
            ZonedDateTime next = day.plusDays(stepDays);
            long from = Math.max(start, day.toInstant().toEpochMilli());
            long until = Math.min(endMs, next.toInstant().toEpochMilli());
            if (until > from) windows.add(new Window(from, until));
            day = next;
        }
        return windows;
    }

    private static Long query(NetworkStatsManager manager, int transport, long from, long until) {
        try {
            var bucket = manager.querySummaryForDevice(transport, null, from, until);
            return bucket == null ? null : combined(bucket.getRxBytes(), bucket.getTxBytes());
        } catch (SecurityException | IllegalArgumentException | android.os.RemoteException unavailable) {
            return null;
        }
    }
}
