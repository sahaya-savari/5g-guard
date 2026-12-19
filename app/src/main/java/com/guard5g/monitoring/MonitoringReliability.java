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

    enum Cause { USER, RESTART, PERMISSION, CLOCK, UNKNOWN, NONE }

    static Cause cause(History.Entry e) {
        String type = e.eventType();
        String source = e.source();
        if ("clock_adjustment".equals(type)) return Cause.CLOCK;
        if (!"monitoring_gap".equals(type) && !"monitoring".equals(type)) return Cause.NONE;
        if ("permission_revoked".equals(source)) return Cause.PERMISSION;
        if ("boot_receiver".equals(source)) return Cause.RESTART;
        String title = e.title() == null ? "" : e.title();
        if (title.contains("reboot") || title.contains("updated")) return Cause.RESTART;
        if ("Monitoring stopped".equals(title)) return Cause.USER;
        return "monitoring_gap".equals(type) ? Cause.UNKNOWN : Cause.NONE;
    }

    public static Summary summarize(ActivityData.Summary activity, List<History.Entry> entries, long windowMs) {
        long obs = activity == null ? 0L : activity.observed();
        long gaps = activity == null ? 0L : activity.gaps();
        double cov = windowMs > 0 ? Math.min(100.0, obs * 100.0 / windowMs) : 0.0;
        long latestWall = 0L;
        int total = 0, userStops = 0, rebootUpdates = 0, permRevoked = 0, clockAdj = 0, unknown = 0;
        if (entries != null) {
            for (History.Entry e : entries) {
                if (e.time() > latestWall) latestWall = e.time();
                switch (cause(e)) {
                    case USER -> userStops++;
                    case RESTART -> rebootUpdates++;
                    case PERMISSION -> permRevoked++;
                    case CLOCK -> clockAdj++;
                    case UNKNOWN -> unknown++;
                    case NONE -> { continue; }
                }
                total++;
            }
        }
        return new Summary(obs, gaps, cov, latestWall, total, userStops, rebootUpdates, permRevoked, clockAdj, unknown);
    }
}
