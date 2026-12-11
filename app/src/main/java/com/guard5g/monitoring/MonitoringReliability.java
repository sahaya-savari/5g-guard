package com.guard5g.monitoring;

import com.guard5g.ActivityData;
import com.guard5g.History;
import java.util.List;

/** Summarizes monitoring continuity and observed vs unknown interruption categories. */
public final class MonitoringReliability {
    public record Summary(
            long observedMs,
            long gapMs,
            double coveragePercent,
            long lastObservationWall,
            int totalInterruptions,
            int userStops,
            int rebootsOrUpdates,
            int permissionRevocations,
            int clockAdjustments,
            int unknownInterruptions
    ) { }

    private MonitoringReliability() { }

    public static Summary summarize(ActivityData.Summary activity, List<History.Entry> entries, long windowMs) {
        long obs = activity == null ? 0L : activity.observed();
        long gaps = activity == null ? 0L : activity.gaps();
        double cov = windowMs > 0 ? Math.min(100.0, obs * 100.0 / windowMs) : 0.0;
        long latestWall = 0L;
        int total = 0, userStops = 0, rebootUpdates = 0, permRevoked = 0, clockAdj = 0, unknown = 0;
        if (entries != null) {
            for (History.Entry e : entries) {
                if (e.time() > latestWall) latestWall = e.time();
                String t = e.eventType();
                String src = e.source();
                String title = e.title() == null ? "" : e.title();
                if ("monitoring_gap".equals(t) || "clock_adjustment".equals(t)
                        || ("monitoring".equals(t) && title.contains("stopped"))) {
                    total++;
                    if (title.contains("stopped") && !"boot_receiver".equals(src)) userStops++;
                    else if ("boot_receiver".equals(src) || title.contains("reboot") || title.contains("updated")) rebootUpdates++;
                    else if ("permission_revoked".equals(src)) permRevoked++;
                    else if ("clock_adjustment".equals(t)) clockAdj++;
                    else unknown++;
                }
            }
        }
        return new Summary(obs, gaps, cov, latestWall, total, userStops, rebootUpdates, permRevoked, clockAdj, unknown);
    }
}
