package com.guard5g.analytics;

import com.guard5g.usage.AppUsageRepository;
import java.util.ArrayList;
import java.util.List;

/** Optional factual local insights from observed mobile/Wi-Fi usage distributions. */
public final class UsageInsightsEngine {
    public enum Kind { HIGHER_THAN_RECENT, TOP_APP_SHARE, MOBILE_RATIO_SHIFT, BUDGET_FORECAST_RISK }

    public record Insight(Kind kind, String title, String detail) { }

    private UsageInsightsEngine() { }

    public static List<Insight> evaluate(List<Long> previousDailyMobileBytes, Long todayMobileBytes,
                                         Long todayWifiBytes, List<AppUsageRepository.AppEntry> apps,
                                         AppUsageRepository.TransportFilter filter,
                                         DataForecastEngine.Forecast forecast) {
        List<Insight> out = new ArrayList<>();
        if (previousDailyMobileBytes != null && todayMobileBytes != null && previousDailyMobileBytes.size() >= 3) {
            long sum = 0L;
            int count = 0;
            for (Long v : previousDailyMobileBytes) {
                if (v != null && v >= 0L) { sum += v; count++; }
            }
            if (count >= 3 && sum > 0L) {
                double avg = (double) sum / count;
                if (todayMobileBytes > avg * 1.5 && todayMobileBytes > 50_000_000L) {
                    out.add(new Insight(Kind.HIGHER_THAN_RECENT,
                            "Higher mobile usage today",
                            "Today's Android-reported mobile traffic is at least 1.5x your recent daily average."));
                }
            }
        }
        if (apps != null && !apps.isEmpty()) {
            long sum = 0L;
            for (var a : apps) sum += a.totalFor(filter);
            var top = AppUsageRepository.topConsumer(apps, filter);
            if (top != null && sum > 20_000_000L) {
                double share = AppUsageRepository.sharePercent(top.totalFor(filter), sum);
                if (share >= 50.0) {
                    out.add(new Insight(Kind.TOP_APP_SHARE,
                            top.label() + " leads current usage",
                            String.format(java.util.Locale.getDefault(),
                                    "Accounts for %.0f%% of listed app traffic in this view.", share)));
                }
            }
        }
        if (todayMobileBytes != null && todayWifiBytes != null
                && todayMobileBytes > 100_000_000L && todayMobileBytes > todayWifiBytes * 2L) {
            out.add(new Insight(Kind.MOBILE_RATIO_SHIFT,
                    "Most traffic is on mobile data",
                    "Mobile bytes exceed twice your observed Wi-Fi bytes today."));
        }
        if (forecast != null && forecast.sufficientHistory() && forecast.likelyToExceed() && forecast.limitBytes() > 0L) {
            out.add(new Insight(Kind.BUDGET_FORECAST_RISK,
                    "Configured allowance may be exceeded",
                    "At recent daily averages, estimated cycle usage exceeds your configured limit (reminder only)."));
        }
        return out;
    }
}
