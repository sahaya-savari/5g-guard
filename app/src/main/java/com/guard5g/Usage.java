package com.guard5g;

import android.app.AppOpsManager;
import android.app.usage.NetworkStatsManager;
import android.content.Context;
import android.net.ConnectivityManager;
import android.os.Process;
import java.time.ZonedDateTime;
import java.time.YearMonth;

final class Usage {
    record Reading(Long mobile, Long wifi, long from, long until) {}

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

    private static Long query(NetworkStatsManager manager, int transport, long from, long until) {
        try {
            var bucket = manager.querySummaryForDevice(transport, null, from, until);
            return bucket == null ? null : bucket.getRxBytes() + bucket.getTxBytes();
        } catch (SecurityException | IllegalArgumentException | android.os.RemoteException unavailable) {
            return null;
        }
    }
}
