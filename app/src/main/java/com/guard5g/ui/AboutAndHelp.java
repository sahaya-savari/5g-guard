package com.guard5g.ui;

import com.guard5g.R;

import androidx.appcompat.app.AlertDialog;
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
        float d = context.getResources().getDisplayMetrics().density;
        int pad = Math.round(16 * d);
        ScrollView scroll = new ScrollView(context);
        LinearLayout body = UiComponents.column(context);
        body.setPadding(pad, pad, pad, pad);
        scroll.addView(body);
        for (HelpTopicRegistry.Topic item : HelpTopicRegistry.all()) {
            TextView q = UiComponents.text(context, context.getString(item.titleRes()), 15, palette.ink, true);
            q.setPadding(0, Math.round(10 * d), 0, Math.round(2 * d));
            q.setAccessibilityHeading(true);
            body.addView(q);
            body.addView(UiComponents.text(context, context.getString(item.bodyRes()), 14, palette.muted, false));
        }
        UiComponents.dialogBuilder(context)
                .setTitle(context.getString(R.string.polish_051))
                .setView(scroll)
                .setPositiveButton(context.getString(R.string.polish_053), null)
                .show();
    }

    public static void showReleaseNotes(Context context, String versionDisplay) {
        UiComponents.dialogBuilder(context)
                .setTitle("Release notes - " + versionDisplay)
                .setMessage("5G Guard v1.0.1 highlights:\n"
                        + "- Network intelligence: separates Android-reported cellular state (5G SA/NSA, LTE anchor vs NR) from active internet transport (Wi-Fi/Cellular/VPN), validation, captive portal, IPv4/IPv6 & Private DNS.\n"
                        + "- Signal quality & history: technology-aware Strong/Good/Fair/Weak assessment, RSRP/RSRQ/SINR history plots, and gap-safe sampling.\n"
                        + "- Mobile plan assistant & forecasting: optional daily/cycle allowance tracker, fallback estimates, and trend forecasts (local estimates only, not carrier billing).\n"
                        + "- Period comparisons & incident intelligence: matched Today/7d/Cycle comparisons, search/filters, and Before -> Transition -> After evidence.\n"
                        + "- Help Center & Settings search: dedicated offline explanations for why every feature and permission exists, glossary, and troubleshooting in English, Tamil, and Hindi.\n"
                        + "- Limitations: Android cannot lock preferred radio modes or access exact carrier-billed balances; optional checks only connect when you request them.")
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
