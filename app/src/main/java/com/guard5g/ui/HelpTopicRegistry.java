package com.guard5g.ui;

import com.guard5g.R;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.IntFunction;

/** Authoritative registry of offline Help topics, Glossary entries, and Troubleshooting guides. */
public final class HelpTopicRegistry {
    public enum Category { FEATURE_WHY, GLOSSARY, TROUBLESHOOTING }

    public enum Action {
        NONE,
        MONITORING,
        ALERTS,
        PROFILES,
        QUIET,
        PLAN_DATA,
        APPEARANCE,
        BACKUP_PRIVACY,
        HELP_CENTER,
        ABOUT,
        LIVE_SIGNAL,
        LIVE_TRAFFIC,
        SPEED_TEST,
        NETWORK_MODE,
        DIAGNOSTICS,
        ONBOARDING,
        WIDGET_PIN,
        BATTERY_SETTINGS,
        SIGNAL_HISTORY,
        MOBILE_PLAN,
        RELEASE_NOTES,
        UPDATE_CHECK
    }

    public record Topic(
            String id,
            Category category,
            int titleRes,
            int summaryRes,
            int bodyRes,
            String keywordsEn,
            Action action,
            String actionLabelEn
    ) { }

    private static final List<Topic> TOPICS = List.of(
            new Topic("why_monitoring", Category.FEATURE_WHY,
                    R.string.help_why_monitoring_title, R.string.help_why_monitoring_sum, R.string.help_why_monitoring_body,
                    "monitoring start stop 5g 4g permission read_phone_state phone state notifications",
                    Action.MONITORING, "Open Monitoring settings"),
            new Topic("why_backup", Category.FEATURE_WHY,
                    R.string.help_why_backup_title, R.string.help_why_backup_sum, R.string.help_why_backup_body,
                    "backup restore export import json cloud allowbackup history settings-only recovery",
                    Action.BACKUP_PRIVACY, "Open Backup & Privacy"),
            new Topic("why_usage", Category.FEATURE_WHY,
                    R.string.help_why_usage_title, R.string.help_why_usage_sum, R.string.help_why_usage_body,
                    "usage access app data budget daily monthly uid wifi mobile carrier billing block",
                    Action.PLAN_DATA, "Open Data & Budgets"),
            new Topic("why_plan", Category.FEATURE_WHY,
                    R.string.help_why_plan_title, R.string.help_why_plan_sum, R.string.help_why_plan_body,
                    "mobile plan unlimited 5g forecast allowance cycle renewal reset fallback estimate",
                    Action.MOBILE_PLAN, "Configure mobile plan"),
            new Topic("why_alerts", Category.FEATURE_WHY,
                    R.string.help_why_alerts_title, R.string.help_why_alerts_sum, R.string.help_why_alerts_body,
                    "alert profile sensitive balanced minimal custom quiet hours snooze call pause sound channel",
                    Action.PROFILES, "Open Alert Profiles"),
            new Topic("why_signal", Category.FEATURE_WHY,
                    R.string.help_why_signal_title, R.string.help_why_signal_sum, R.string.help_why_signal_body,
                    "network intelligence transport wifi vpn validated signal rsrp rsrq sinr history quality",
                    Action.SIGNAL_HISTORY, "Open Signal History"),
            new Topic("why_speed", Category.FEATURE_WHY,
                    R.string.help_why_speed_title, R.string.help_why_speed_sum, R.string.help_why_speed_body,
                    "speed test librespeed data saver balanced full connection check ping calculator streaming",
                    Action.SPEED_TEST, "Open Speed Test"),
            new Topic("why_mode", Category.FEATURE_WHY,
                    R.string.help_why_mode_title, R.string.help_why_mode_sum, R.string.help_why_mode_body,
                    "nr only lte only 5g only 4636 guide calls sms emergency restore automatic",
                    Action.NETWORK_MODE, "Open 5G Mode Guide"),
            new Topic("why_widgets", Category.FEATURE_WHY,
                    R.string.help_why_widgets_title, R.string.help_why_widgets_sum, R.string.help_why_widgets_body,
                    "widget quick settings tile csv privacy theme tamil hindi update accessibility talkback",
                    Action.WIDGET_PIN, "Pin home widget"),

            new Topic("glossary_radio", Category.GLOSSARY,
                    R.string.glossary_radio_title, R.string.glossary_radio_title, R.string.glossary_radio_body,
                    "5g sa standalone nsa non-standalone lte 4g nr volte vonr",
                    Action.NETWORK_MODE, "Open 5G Mode Guide"),
            new Topic("glossary_signal", Category.GLOSSARY,
                    R.string.glossary_signal_title, R.string.glossary_signal_title, R.string.glossary_signal_body,
                    "rsrp rsrq sinr rssnr rssi dbm db strength quality strong good fair weak",
                    Action.LIVE_SIGNAL, "Open Live Signal"),
            new Topic("glossary_rates", Category.GLOSSARY,
                    R.string.glossary_rates_title, R.string.glossary_rates_title, R.string.glossary_rates_body,
                    "mbps mb/s mb gb mib gib throughput latency jitter ms speed units",
                    Action.LIVE_TRAFFIC, "Open Live Traffic"),
            new Topic("glossary_network", Category.GLOSSARY,
                    R.string.glossary_network_title, R.string.glossary_network_title, R.string.glossary_network_body,
                    "validated captive portal metered dns private dns ipv4 ipv6 vpn roaming coverage gaps uid billing",
                    Action.DIAGNOSTICS, "Open Diagnostics"),

            new Topic("ts_stopped", Category.TROUBLESHOOTING,
                    R.string.ts_stopped_title, R.string.ts_stopped_title, R.string.ts_stopped_body,
                    "stopped reboot update killed oem battery optimization background sleep",
                    Action.BATTERY_SETTINGS, "Open Battery Settings"),
            new Topic("ts_perms", Category.TROUBLESHOOTING,
                    R.string.ts_perms_title, R.string.ts_perms_title, R.string.ts_perms_body,
                    "permission missing notifications muted channel phone state usage access",
                    Action.ONBOARDING, "Open Setup Guide"),
            new Topic("ts_signal", Category.TROUBLESHOOTING,
                    R.string.ts_signal_title, R.string.ts_signal_title, R.string.ts_signal_body,
                    "unavailable stale signal sim card zero carrier usage difference",
                    Action.SIGNAL_HISTORY, "Open Signal History"),
            new Topic("ts_tools", Category.TROUBLESHOOTING,
                    R.string.ts_tools_title, R.string.ts_tools_title, R.string.ts_tools_body,
                    "speed test failed backup error corrupted restore update apk 4636 menu missing",
                    Action.ABOUT, "Open About & Updates")
    );

    private HelpTopicRegistry() { }

    public static List<Topic> all() {
        return TOPICS;
    }

    public static List<Topic> filter(List<Topic> source, Category categoryFilter, String query, IntFunction<String> strings) {
        String q = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        List<Topic> out = new ArrayList<>();
        for (Topic t : source) {
            if (categoryFilter != null && t.category() != categoryFilter) continue;
            if (q.isEmpty()) {
                out.add(t);
                continue;
            }
            String title = safeStr(strings.apply(t.titleRes()));
            String sum = safeStr(strings.apply(t.summaryRes()));
            String body = safeStr(strings.apply(t.bodyRes()));
            String kw = t.keywordsEn() == null ? "" : t.keywordsEn().toLowerCase(Locale.ROOT);
            if (title.contains(q) || sum.contains(q) || body.contains(q) || kw.contains(q)) {
                out.add(t);
            }
        }
        return out;
    }

    private static String safeStr(String s) {
        return s == null ? "" : s.toLowerCase(Locale.ROOT);
    }
}
