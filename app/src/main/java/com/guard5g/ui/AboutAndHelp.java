package com.guard5g.ui;

import com.guard5g.R;

import android.app.AlertDialog;
import android.content.Context;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import com.guard5g.AppUpdates;

/** Offline Help/FAQ, Contribution, Sponsorship, and Third-Party Notices dialogs. */
public final class AboutAndHelp {
    public static final String SPONSORS_URL = "https://github.com/sponsors/sahaya-savari";
    public static final boolean SPONSORS_ACTIVE = true;

    private AboutAndHelp() { }

    public static void showFaq(Context context, ThemePalette palette) {
        String[][] qa = {
                {"What does 5G Guard do?", "Monitors Android-reported 5G and 4G changes locally, alerts you on sustained fallbacks, tracks stability analytics and app-wise data usage, and provides safe manual network-mode guidance and user-initiated speed tests."},
                {"Does 5G Guard force my phone to use 5G?", "No. Android restricts preferred network writes to system/carrier apps. 5G Guard provides a manual guide with safety warnings."},
                {"Why does my phone switch to 4G?", "Carriers and modems switch based on signal strength, congestion, battery, or voice calls."},
                {"What is the difference between 5G SA and NSA?", "5G SA (Standalone) uses a 5G core and 5G radio. 5G NSA (Non-Standalone) anchors 5G data onto a 4G LTE control connection."},
                {"What does NR Only mean?", "NR Only restricts the modem to 5G NR radio access. If your carrier or device lacks VoNR, voice calls or SMS may fail."},
                {"Why might calls stop working in NR Only mode?", "Many networks fall back to 4G VoLTE for calls. Blocking 4G fallback prevents that handoff."},
                {"How do I restore normal network settings?", "Open Android SIM & Mobile Network settings and select the recommended automatic mode (e.g. 5G/4G/3G/2G Auto)."},
                {"Why does *#*#4636#*#* not work on my phone?", "Some manufacturers and carriers disable the hidden Testing menu or hide Phone information."},
                {"Why does monitoring require Phone permission?", "Android requires READ_PHONE_STATE to observe reported network type, active data SIM, and call suppression."},
                {"Why does app-wise usage require Usage Access?", "Android's NetworkStatsManager requires Usage Access to read device and per-UID mobile/Wi-Fi byte totals."},
                {"Why do usage totals differ from carrier billing?", "Android counts device-level bytes by UID (including shared UIDs) and may lag behind carrier billing."},
                {"Can 5G Guard block an app's internet access?", "No. Budgets are local reminder thresholds only; Android controls system data limits."},
                {"Why are some signal readings unavailable?", "Some devices, Wi-Fi states, or idle modems do not emit NR/LTE signal callbacks until active."},
                {"How much data does a speed test consume?", "Up to 20 MB (Data saver), 100 MB (Balanced), or 300 MB (Full test) plus protocol overhead."},
                {"Why might a speed test underestimate 5G?", "Short or small-payload tests may finish before TCP/HTTP throughput ramps up on very fast 5G links."},
                {"Why did monitoring stop after reboot?", "Android stops foreground services on reboot or app update. 5G Guard logs the gap and shows a Resume notification."},
                {"How do I back up, restore, or delete data?", "Go to Settings -> History, backup and privacy to export a local backup, merge/replace, set retention, or clear history."},
                {"How do I report a bug or contribute?", "Open About -> Report a bug or Contribute to 5G Guard to visit GitHub Issues and CONTRIBUTING.md."}
        };
        float d = context.getResources().getDisplayMetrics().density;
        int pad = Math.round(16 * d);
        ScrollView scroll = new ScrollView(context);
        LinearLayout body = UiComponents.column(context);
        body.setPadding(pad, pad, pad, pad);
        scroll.addView(body);
        for (String[] item : qa) {
            TextView q = UiComponents.text(context, item[0], 15, palette.ink, true);
            q.setPadding(0, Math.round(10 * d), 0, Math.round(2 * d));
            q.setAccessibilityHeading(true);
            body.addView(q);
            body.addView(UiComponents.text(context, item[1], 14, palette.muted, false));
        }
        UiComponents.dialogBuilder(context)
                .setTitle(context.getString(R.string.polish_051))
                .setView(scroll)
                .setPositiveButton(context.getString(R.string.polish_053), null)
                .show();
    }

    public static void showContribute(Context context, java.util.function.Consumer<String> openUrl) {
        UiComponents.dialogBuilder(context)
                .setTitle("Contribute to 5G Guard")
                .setMessage("5G Guard is free, open-source (MIT), and maintained by Sahaya Savari F.\n\n"
                        + "Ways to contribute:\n"
                        + "- Report bugs or device compatibility findings\n"
                        + "- Suggest features\n"
                        + "- Review Tamil, Hindi, or add new translations\n"
                        + "- Improve documentation or submit pull requests\n"
                        + "- Star or share the repository\n\n"
                        + "Links below open external GitHub/GitLab pages.")
                .setPositiveButton("Contributing guide", (d, w) -> openUrl.accept(AppUpdates.REPO + "/blob/main/CONTRIBUTING.md"))
                .setNeutralButton("Report a bug", (d, w) -> openUrl.accept(AppUpdates.REPO + "/issues/new/choose"))
                .setNegativeButton(context.getString(R.string.polish_053), null)
                .show();
    }

    public static void showSponsor(Context context, java.util.function.Consumer<String> openUrl) {
        if (!SPONSORS_ACTIVE) {
            UiComponents.dialogBuilder(context)
                    .setTitle("Support 5G Guard")
                    .setMessage("Sponsorship is optional and currently pending profile verification.")
                    .setPositiveButton(context.getString(R.string.polish_053), null)
                    .show();
            return;
        }
        UiComponents.dialogBuilder(context)
                .setTitle("Support 5G Guard")
                .setMessage("5G Guard is a free and open-source application developed and maintained by Sahaya Savari F.\n\n"
                        + "If you find the application useful, you can voluntarily support its continued development through GitHub Sponsors.\n\n"
                        + "Sponsorship is completely optional and does not unlock additional application features. Tapping Open opens GitHub in your browser.")
                .setPositiveButton("Open GitHub Sponsors", (d, w) -> openUrl.accept(SPONSORS_URL))
                .setNegativeButton(context.getString(R.string.polish_053), null)
                .show();
    }

    public static void showThirdPartyNotices(Context context) {
        UiComponents.dialogBuilder(context)
                .setTitle("Open-source licenses & notices")
                .setMessage("5G Guard\nCopyright (c) 2026 Sahaya Savari F\nLicense: MIT License\n\n"
                        + "Speed-test engine:\n5G Guard implements a clean-room MIT-licensed HTTPS client compatible with the LibreSpeed server protocol and optional public server directory (librespeed.org). No LGPL-3.0 code is included in the application.\n\n"
                        + "Test-only dependencies (not shipped in release APK):\n"
                        + "- JUnit 4 (Eclipse Public License 1.0)\n"
                        + "- SQLite JDBC (Apache License 2.0)\n"
                        + "- AndroidX Test Runner / Core / JUnit (Apache License 2.0)")
                .setPositiveButton(context.getString(R.string.polish_053), null)
                .show();
    }
}
