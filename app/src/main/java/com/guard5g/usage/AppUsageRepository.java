package com.guard5g.usage;

import android.app.usage.NetworkStats;
import android.app.usage.NetworkStatsManager;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.net.ConnectivityManager;
import android.os.Process;
import com.guard5g.ActivityData;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Retrieves UID-level mobile and Wi-Fi usage from Android's NetworkStatsManager. */
public final class AppUsageRepository {
    public enum TransportFilter { COMBINED, MOBILE, WIFI }
    public enum SortOrder { HIGHEST, LOWEST, ALPHABETICAL, BACKGROUND }

    public record AppEntry(
            int uid,
            String label,
            String packageName,
            boolean systemApp,
            boolean sharedUid,
            int packageCount,
            long mobileRx,
            long mobileTx,
            long wifiRx,
            long wifiTx,
            long mobileFg,
            long mobileBg,
            long wifiFg,
            long wifiBg
    ) {
        public AppEntry(int uid, String label, String packageName, boolean systemApp, boolean sharedUid,
                        int packageCount, long mobileRx, long mobileTx, long wifiRx, long wifiTx,
                        long foregroundBytes, long backgroundBytes) {
            this(uid, label, packageName, systemApp, sharedUid, packageCount,
                    mobileRx, mobileTx, wifiRx, wifiTx,
                    foregroundBytes, backgroundBytes, 0L, 0L);
        }

        public long mobileTotal() { return mobileRx + mobileTx; }
        public long wifiTotal() { return wifiRx + wifiTx; }
        public long combinedTotal() { return mobileTotal() + wifiTotal(); }
        public long foregroundBytes() { return mobileFg + wifiFg; }
        public long backgroundBytes() { return mobileBg + wifiBg; }

        public long totalFor(TransportFilter filter) {
            return switch (filter) {
                case MOBILE -> mobileTotal();
                case WIFI -> wifiTotal();
                case COMBINED -> combinedTotal();
            };
        }
        public long rxFor(TransportFilter filter) {
            return switch (filter) {
                case MOBILE -> mobileRx;
                case WIFI -> wifiRx;
                case COMBINED -> mobileRx + wifiRx;
            };
        }
        public long txFor(TransportFilter filter) {
            return switch (filter) {
                case MOBILE -> mobileTx;
                case WIFI -> wifiTx;
                case COMBINED -> mobileTx + wifiTx;
            };
        }
        public long foregroundFor(TransportFilter filter) {
            return switch (filter) {
                case MOBILE -> mobileFg;
                case WIFI -> wifiFg;
                case COMBINED -> mobileFg + wifiFg;
            };
        }
        public long backgroundFor(TransportFilter filter) {
            return switch (filter) {
                case MOBILE -> mobileBg;
                case WIFI -> wifiBg;
                case COMBINED -> mobileBg + wifiBg;
            };
        }
    }

    public record QueryResult(
            boolean mobileAvailable,
            boolean wifiAvailable,
            long totalMobile,
            long totalWifi,
            boolean foregroundBreakdownSupported,
            List<AppEntry> entries,
            long queriedAtWall
    ) {
        public QueryResult(boolean available, long totalMobile, long totalWifi,
                           boolean foregroundBreakdownSupported, List<AppEntry> entries, long queriedAtWall) {
            this(available, available, totalMobile, totalWifi, foregroundBreakdownSupported, entries, queriedAtWall);
        }

        public boolean available() { return mobileAvailable || wifiAvailable; }
        public boolean isComplete() { return mobileAvailable && wifiAvailable; }
        public boolean isPartial() { return mobileAvailable != wifiAvailable; }
        public boolean isAvailableFor(TransportFilter filter) {
            return switch (filter) {
                case MOBILE -> mobileAvailable;
                case WIFI -> wifiAvailable;
                case COMBINED -> mobileAvailable || wifiAvailable;
            };
        }
    }

    private static final class Accumulator {
        final int uid;
        long mobileRx, mobileTx, wifiRx, wifiTx;
        long mobileFg, mobileBg, wifiFg, wifiBg;
        boolean sawStateSplit;
        Accumulator(int uid) { this.uid = uid; }
    }

    private AppUsageRepository() { }

    public static QueryResult query(Context context, long from, long until) {
        NetworkStatsManager manager = context.getSystemService(NetworkStatsManager.class);
        if (manager == null) {
            return new QueryResult(false, false, 0L, 0L, false, List.of(), System.currentTimeMillis());
        }
        Map<Integer, Accumulator> map = new LinkedHashMap<>();
        boolean mobileOk = collect(manager, ConnectivityManager.TYPE_MOBILE, from, until, true, map);
        boolean wifiOk = collect(manager, ConnectivityManager.TYPE_WIFI, from, until, false, map);

        PackageManager pm = context.getPackageManager();
        return assemble(map, mobileOk, wifiOk, pm);
    }

    // A failed cursor can leave partial buckets. Never mix those buckets into an available transport.
    private static QueryResult assemble(Map<Integer, Accumulator> map, boolean mobileOk, boolean wifiOk, PackageManager pm) {
        List<AppEntry> entries = new ArrayList<>();
        long totalMobile = 0L;
        long totalWifi = 0L;
        boolean fgSupported = false;
        for (Accumulator acc : map.values()) {
            long m = mobileOk ? acc.mobileRx + acc.mobileTx : 0;
            long w = wifiOk ? acc.wifiRx + acc.wifiTx : 0;
            if (m == 0 && w == 0) continue;
            if (m > Long.MAX_VALUE - totalMobile || w > Long.MAX_VALUE - totalWifi
                    || totalMobile + m > Long.MAX_VALUE - (totalWifi + w)) {
                return new QueryResult(false, false, 0, 0, false, List.of(), System.currentTimeMillis());
            }
            totalMobile += m;
            totalWifi += w;
            if (acc.sawStateSplit) fgSupported = true;
            AppIdentity identity = resolveIdentity(pm, acc.uid);
            entries.add(new AppEntry(
                    acc.uid, identity.label(), identity.packageName(),
                    identity.systemApp(), identity.sharedUid(), identity.packageCount(),
                    mobileOk ? acc.mobileRx : 0, mobileOk ? acc.mobileTx : 0,
                    wifiOk ? acc.wifiRx : 0, wifiOk ? acc.wifiTx : 0,
                    mobileOk ? acc.mobileFg : 0, mobileOk ? acc.mobileBg : 0,
                    wifiOk ? acc.wifiFg : 0, wifiOk ? acc.wifiBg : 0));
        }
        return new QueryResult(mobileOk, wifiOk, totalMobile, totalWifi, fgSupported, entries, System.currentTimeMillis());
    }

    private static boolean collect(NetworkStatsManager manager, int transport, long from, long until,
                                   boolean mobile, Map<Integer, Accumulator> map) {
        try (NetworkStats stats = manager.querySummary(transport, null, from, until)) {
            if (stats == null) return false;
            NetworkStats.Bucket bucket = new NetworkStats.Bucket();
            while (stats.hasNextBucket()) {
                if (!stats.getNextBucket(bucket)) return false;
                int uid = bucket.getUid();
                Accumulator acc = map.computeIfAbsent(uid, Accumulator::new);
                long rx = bucket.getRxBytes(), tx = bucket.getTxBytes();
                if (rx < 0 || tx < 0 || rx > Long.MAX_VALUE - tx) return false;
                long prior = mobile ? acc.mobileRx + acc.mobileTx : acc.wifiRx + acc.wifiTx;
                if (rx + tx > Long.MAX_VALUE - prior) return false;
                if (mobile) {
                    acc.mobileRx += rx;
                    acc.mobileTx += tx;
                } else {
                    acc.wifiRx += rx;
                    acc.wifiTx += tx;
                }
                int state = bucket.getState();
                if (state == NetworkStats.Bucket.STATE_FOREGROUND) {
                    if (mobile) acc.mobileFg += rx + tx;
                    else acc.wifiFg += rx + tx;
                    acc.sawStateSplit = true;
                } else if (state == NetworkStats.Bucket.STATE_DEFAULT) {
                    if (mobile) acc.mobileBg += rx + tx;
                    else acc.wifiBg += rx + tx;
                    acc.sawStateSplit = true;
                }
            }
            return true;
        } catch (SecurityException | IllegalArgumentException | IllegalStateException | android.os.RemoteException ignored) {
            return false;
        }
    }

    public record AppIdentity(String label, String packageName, boolean systemApp, boolean sharedUid, int packageCount) { }

    public static AppIdentity resolveIdentity(PackageManager pm, int uid) {
        if (uid == NetworkStats.Bucket.UID_REMOVED) {
            return new AppIdentity("Uninstalled apps", null, true, false, 0);
        }
        if (uid == NetworkStats.Bucket.UID_TETHERING) {
            return new AppIdentity("Tethering & hotspot", null, true, false, 0);
        }
        if (uid == Process.SYSTEM_UID) {
            return new AppIdentity("Android OS & System", "android", true, true, 1);
        }
        String[] packages = null;
        try {
            packages = pm.getPackagesForUid(uid);
        } catch (RuntimeException ignored) { }

        if (packages == null || packages.length == 0) {
            boolean sys = uid < Process.FIRST_APPLICATION_UID;
            return new AppIdentity("UID " + uid + (sys ? " (System)" : " (Restricted or removed)"), null, sys, false, 0);
        }
        boolean shared = packages.length > 1;
        String primaryPkg = packages[0];
        boolean sys = uid < Process.FIRST_APPLICATION_UID;
        String label = primaryPkg;
        try {
            ApplicationInfo info = pm.getApplicationInfo(primaryPkg, 0);
            CharSequence cs = pm.getApplicationLabel(info);
            if (cs != null && !cs.toString().isBlank()) label = cs.toString();
            sys = sys || (info.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
        } catch (PackageManager.NameNotFoundException ignored) { }

        if (shared) {
            label = label + " (+" + (packages.length - 1) + " shared UID)";
        }
        return new AppIdentity(label, primaryPkg, sys, shared, packages.length);
    }

    public static List<AppEntry> filterAndSort(List<AppEntry> all, TransportFilter filter,
                                               SortOrder sort, boolean showSystem, String search) {
        String q = search == null ? "" : search.trim().toLowerCase(Locale.ROOT);
        List<AppEntry> out = new ArrayList<>();
        for (AppEntry e : all) {
            if (!showSystem && e.systemApp()) continue;
            if (e.totalFor(filter) <= 0L) continue;
            if (!q.isEmpty()) {
                boolean matchLabel = e.label().toLowerCase(Locale.ROOT).contains(q);
                boolean matchPkg = e.packageName() != null && e.packageName().toLowerCase(Locale.ROOT).contains(q);
                if (!matchLabel && !matchPkg) continue;
            }
            out.add(e);
        }
        Comparator<AppEntry> comparator = switch (sort) {
            case HIGHEST -> (a, b) -> Long.compare(b.totalFor(filter), a.totalFor(filter));
            case LOWEST -> (a, b) -> Long.compare(a.totalFor(filter), b.totalFor(filter));
            case ALPHABETICAL -> (a, b) -> a.label().compareToIgnoreCase(b.label());
            case BACKGROUND -> (a, b) -> Long.compare(b.backgroundFor(filter), a.backgroundFor(filter));
        };
        out.sort(comparator);
        return out;
    }

    /** Returns the highest-consuming app for the selected transport regardless of list sort order. */
    public static AppEntry topConsumer(List<AppEntry> entries, TransportFilter filter) {
        if (entries == null || entries.isEmpty()) return null;
        AppEntry best = entries.get(0);
        long bestBytes = best.totalFor(filter);
        for (int i = 1; i < entries.size(); i++) {
            AppEntry candidate = entries.get(i);
            long candidateBytes = candidate.totalFor(filter);
            if (candidateBytes > bestBytes) {
                best = candidate;
                bestBytes = candidateBytes;
            }
        }
        return best;
    }

    /** Returns percentage of the provided denominator bytes, or 0.0 when denominator is non-positive. */
    public static double sharePercent(long appBytes, long denominatorBytes) {
        if (appBytes <= 0L || denominatorBytes <= 0L) return 0.0;
        return (appBytes * 100.0) / denominatorBytes;
    }

    public static String exportCsv(List<AppEntry> entries, TransportFilter filter, String rangeLabel, boolean fgSupported) {
        StringBuilder sb = new StringBuilder();
        sb.append(ActivityData.csv("App or UID group", "Package", "Date range", "Transport",
                "Received bytes", "Transmitted bytes", "Total bytes", "Foreground bytes", "Background bytes", "Attribution note"));
        for (AppEntry e : entries) {
            String note = e.sharedUid() ? "Shared UID (" + e.packageCount() + " packages)"
                    : e.packageName() == null ? "System, removed, or restricted UID" : "Single package UID";
            sb.append(ActivityData.csv(
                    e.label(),
                    e.packageName() == null ? "" : e.packageName(),
                    rangeLabel,
                    filter.name(),
                    Long.toString(e.rxFor(filter)),
                    Long.toString(e.txFor(filter)),
                    Long.toString(e.totalFor(filter)),
                    fgSupported ? Long.toString(e.foregroundFor(filter)) : "Unavailable",
                    fgSupported ? Long.toString(e.backgroundFor(filter)) : "Unavailable",
                    note
            ));
        }
        return sb.toString();
    }
}
