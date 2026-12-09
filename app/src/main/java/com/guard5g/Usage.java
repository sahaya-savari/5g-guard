package com.guard5g;

import android.app.AppOpsManager;
import android.app.usage.NetworkStatsManager;
import android.content.Context;
import android.net.ConnectivityManager;
import android.os.Process;
import java.time.ZonedDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;

final class Usage {
    record Reading(Long mobile, Long wifi, long from, long until) {}
    record DayReading(long from, long until, Long mobile, Long wifi) {}
    record Window(long from, long until) {}

    static int threshold(long used, long limit) {
        if (limit <= 0 || used < 0) return 0;
        if (used >= limit) return 100;
        return used >= limit * 4 / 5 ? 80 : 0;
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
        return daysSince(context, ZonedDateTime.now().toLocalDate().minusDays(6).atStartOfDay(ZonedDateTime.now().getZone()).toInstant().toEpochMilli());
    }

    static List<DayReading> daysSince(Context context, long start) {
        List<DayReading> days = new ArrayList<>();
        if (!allowed(context)) return days;
        ZonedDateTime now = ZonedDateTime.now();
        NetworkStatsManager manager = context.getSystemService(NetworkStatsManager.class);
        for (Window window : dailyWindows(start, now)) {
            days.add(new DayReading(window.from(), window.until(), query(manager, ConnectivityManager.TYPE_MOBILE, window.from(), window.until()), query(manager, ConnectivityManager.TYPE_WIFI, window.from(), window.until())));
        }
        return days;
    }

    static List<Window> dailyWindows(long start, ZonedDateTime now) {
        List<Window> windows = new ArrayList<>();
        ZonedDateTime day = java.time.Instant.ofEpochMilli(start).atZone(now.getZone()).toLocalDate().atStartOfDay(now.getZone());
        while (day.isBefore(now) && windows.size() < 32) {
            long from = Math.max(start, day.toInstant().toEpochMilli());
            long until = Math.min(now.toInstant().toEpochMilli(), day.plusDays(1).toInstant().toEpochMilli());
            if (until > from) windows.add(new Window(from, until));
            day = day.plusDays(1);
        }
        return windows;
    }

    private static Long query(NetworkStatsManager manager, int transport, long from, long until) {
        try {
            var bucket = manager.querySummaryForDevice(transport, null, from, until);
            return bucket == null ? null : bucket.getRxBytes() + bucket.getTxBytes();
        } catch (SecurityException | IllegalArgumentException | android.os.RemoteException unavailable) {
            return null;
        }
    }
}
