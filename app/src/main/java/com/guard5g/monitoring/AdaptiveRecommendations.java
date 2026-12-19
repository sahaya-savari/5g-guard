package com.guard5g.monitoring;

import com.guard5g.analytics.StabilityAnalytics;
import com.guard5g.History;
import com.guard5g.budget.MobilePlanStore;
import java.util.ArrayList;
import java.util.List;

/** Produces optional, explainable local recommendations without auto-changing preferences. */
public final class AdaptiveRecommendations {
    public record Recommendation(String id, String title, String reason, String actionTarget) { }

    private AdaptiveRecommendations() { }

    public record Suggestion(Recommendation recommendation, long identity) {
        public String key() { return "ack." + recommendation.id(); }
    }

    /** Only an event relevant to a suggestion can renew its dismissal identity. */
    public static List<Suggestion> identify(List<Recommendation> recommendations,
                                            List<History.Entry> events, long startDay) {
        if (recommendations.isEmpty()) return List.of();
        long lastGap = 0, lastDrop = 0;
        for (var event : events) {
            if (MonitoringReliability.cause(event) == MonitoringReliability.Cause.UNKNOWN)
                lastGap = Math.max(lastGap, event.time());
            if ("fallback_alert".equals(event.eventType()))
                lastDrop = Math.max(lastDrop, event.time());
        }
        List<Suggestion> result = new ArrayList<>();
        for (var recommendation : recommendations) {
            long identity = switch (recommendation.actionTarget()) {
                case "monitoring_battery" -> lastGap;
                case "alerts_timing" -> lastDrop;
                default -> startDay;
            };
            result.add(new Suggestion(recommendation, identity));
        }
        return result;
    }

    public static List<Recommendation> evaluate(StabilityAnalytics.Report stability,
                                                MonitoringReliability.Summary reliability,
                                                MobilePlanStore.PlanConfig plan,
                                                int currentDropSeconds) {
        List<Recommendation> out = new ArrayList<>();
        if (stability != null && stability.fallbackCount() >= 4
                && stability.averageFallbackMs() > 0 && stability.averageFallbackMs() < 15_000L
                && currentDropSeconds <= 5) {
            out.add(new Recommendation(
                    "increase_drop_delay",
                    "Frequent brief 4G dips detected",
                    stability.fallbackCount() + " short fallbacks averaged under 15 s. Raising Fallback delay from "
                            + currentDropSeconds + " s can reduce alert noise.",
                    "alerts_timing"));
        }
        if (reliability != null && reliability.unknownInterruptions() >= 2) {
            out.add(new Recommendation(
                    "check_battery_restrictions",
                    "Repeated monitoring gaps observed",
                    reliability.unknownInterruptions() + " unexpected monitoring interruptions were recorded. Review system battery settings.",
                    "monitoring_battery"));
        }
        if (plan != null && plan.type() == MobilePlanStore.PlanType.UNLIMITED_5G_DAILY
                && plan.dailyAllowanceMb() == 0 && plan.cycleAllowanceMb() == 0) {
            out.add(new Recommendation(
                    "configure_plan_allowance",
                    "Add your daily non-5G allowance",
                    "Setting a local allowance enables budget warnings and end-of-cycle forecasts (estimates only).",
                    "plan_setup"));
        }
        return out;
    }
}
