package com.guard5g.ui;

import com.guard5g.R;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.IntFunction;

/** Offline searchable index mapping localized settings terms and synonyms to working destinations. */
public final class SettingsSearchRegistry {
    public record Item(
            String id,
            String titleEn,
            int titleRes,
            String subtitleEn,
            String keywords,
            HelpTopicRegistry.Action action
    ) { }

    private static final List<Item> ITEMS = List.of(
            new Item("monitoring_setup", "Monitoring & permissions", R.string.polish_015,
                    "Start/stop monitoring, Phone permission, Quick Settings tile, widget & battery",
                    "monitoring start stop permission phone state quick settings tile widget battery onboarding",
                    HelpTopicRegistry.Action.MONITORING),
            new Item("alerts_sounds", "Alerts & sounds", R.string.polish_016,
                    "Fallback notifications, recovery alert, outage, roaming, weekly summary, delays",
                    "alerts sound channel notification test fallback recovery outage roaming weekly summary",
                    HelpTopicRegistry.Action.ALERTS),
            new Item("alert_profiles", "Alert profiles", R.string.polish_017,
                    "Sensitive, Balanced, Minimal, or Custom delay presets",
                    "profile preset sensitive balanced minimal custom timing delay",
                    HelpTopicRegistry.Action.PROFILES),
            new Item("quiet_hours", "Quiet hours & pauses", R.string.polish_018,
                    "Schedule quiet hours, pause during voice calls or Battery Saver",
                    "quiet hours snooze pause call battery saver schedule time",
                    HelpTopicRegistry.Action.QUIET),
            new Item("mobile_plan", "Mobile plan assistant", R.string.plan_title,
                    "Configure unlimited 5G / daily / cycle allowance and validity dates",
                    "plan unlimited 5g allowance validity renewal reset forecast mobile",
                    HelpTopicRegistry.Action.MOBILE_PLAN),
            new Item("data_budgets", "Data and budgets", R.string.polish_019,
                    "Usage Access, daily/monthly reminder limits, usage insights, Android data cap",
                    "data usage access budget daily monthly billing cycle reset insights",
                    HelpTopicRegistry.Action.PLAN_DATA),
            new Item("signal_history", "Signal history & quality", R.string.ux_signals,
                    "RSRP, RSRQ, SINR trends and signal recording preference",
                    "signal rsrp rsrq sinr history chart quality strong weak",
                    HelpTopicRegistry.Action.SIGNAL_HISTORY),
            new Item("appearance_lang", "Appearance and accessibility", R.string.polish_020,
                    "Language (English, Tamil, Hindi), Light/Dark theme, Dynamic color, Reduced motion",
                    "theme dark light system dynamic color language tamil hindi font reduced motion home layout",
                    HelpTopicRegistry.Action.APPEARANCE),
            new Item("backup_privacy", "History, backup and privacy", R.string.polish_021,
                    "Full backup, Settings-only export, restore, reminders, retention, CSV & storage",
                    "backup restore export import json settings-only reminder retention clear history csv privacy storage",
                    HelpTopicRegistry.Action.BACKUP_PRIVACY),
            new Item("help_explanations", "Help and explanations", R.string.cat_help_explanations,
                    "Why each feature exists, network glossary & troubleshooting",
                    "help faq why guide glossary troubleshooting sa nsa 4636",
                    HelpTopicRegistry.Action.HELP_CENTER),
            new Item("speed_test", "Speed test", R.string.speedtest_title,
                    "User-initiated LibreSpeed HTTPS test and payload modes",
                    "speed test librespeed data saver download upload latency jitter",
                    HelpTopicRegistry.Action.SPEED_TEST),
            new Item("network_mode", "Network mode & Safe 5G Only guide", R.string.polish_013,
                    "Manual guide for 5G settings, safety warnings & restore steps",
                    "5g only nr only lte only 4636 dialer network mode calls",
                    HelpTopicRegistry.Action.NETWORK_MODE),
            new Item("release_notes", "Offline release notes", R.string.ux_notes,
                    "View installed version changelog, fixes, and limitations offline",
                    "release notes changelog version updates fixes limitations",
                    HelpTopicRegistry.Action.RELEASE_NOTES),
            new Item("about_updates", "About and updates", R.string.polish_022,
                    "Check GitHub Releases, diagnostic report, licenses, privacy & terms",
                    "about update github diagnostic report license privacy terms security contribute sponsor",
                    HelpTopicRegistry.Action.ABOUT)
    );

    private SettingsSearchRegistry() { }

    public static List<Item> all() {
        return ITEMS;
    }

    public static String normalize(String value) {
        if (value == null) return "";
        return java.text.Normalizer.normalize(value, java.text.Normalizer.Form.NFC)
                .replaceAll("[\\p{Z}\\s]+", " ").trim().toLowerCase(Locale.ROOT);
    }

    public static List<Item> search(String query, IntFunction<String> strings) {
        if (query == null) return List.of();
        String q = normalize(query);
        if (q.isEmpty()) return List.of();
        List<Item> matches = new ArrayList<>();
        for (Item item : ITEMS) {
            String localizedTitle = item.titleRes() != 0 ? safeStr(strings.apply(item.titleRes())) : "";
            String enTitle = item.titleEn().toLowerCase(Locale.ROOT);
            String sub = item.subtitleEn().toLowerCase(Locale.ROOT);
            String kw = item.keywords().toLowerCase(Locale.ROOT);
            if (localizedTitle.contains(q) || enTitle.contains(q) || sub.contains(q) || kw.contains(q)) {
                matches.add(item);
            }
        }
        return matches;
    }

    private static String safeStr(String s) {
        return normalize(s);
    }
}
