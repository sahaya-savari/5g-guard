package com.guard5g;

import android.app.Instrumentation;
import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.os.LocaleList;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.platform.app.InstrumentationRegistry;
import com.guard5g.preferences.GuardPrefs;
import com.guard5g.ui.AboutAndHelp;
import com.guard5g.ui.NetworkModeGuide;
import com.guard5g.ui.ThemePalette;
import com.guard5g.usage.AppUsageRepository;
import java.io.File;
import java.io.FileOutputStream;
import org.junit.Test;
import static org.junit.Assert.*;

/** Opt-in screenshots of real UI with explicitly isolated controlled data. */
public final class VisualAuditCaptureTest {
    private final Instrumentation instrumentation = InstrumentationRegistry.getInstrumentation();
    private final Context context = ApplicationProvider.getApplicationContext();
    private ThemePalette palette(MainActivity a) { return ThemePalette.resolve(a, GuardPrefs.THEME_DARK, false); }

    private void set(MainActivity a, String field, Object value) {
        try { var f = MainActivity.class.getDeclaredField(field); f.setAccessible(true); f.set(a, value); }
        catch (ReflectiveOperationException e) { throw new AssertionError(e); }
    }
    private Object call(MainActivity a, String method, Class<?>[] types, Object... args) {
        try { var m = MainActivity.class.getDeclaredMethod(method, types); m.setAccessible(true); return m.invoke(a, args); }
        catch (ReflectiveOperationException e) { throw new AssertionError(e); }
    }
    private void call(MainActivity a, String method) { call(a, method, new Class<?>[0]); }
    private void capture(String name, java.util.function.Consumer<MainActivity> action) throws Exception {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(action::accept);
            instrumentation.waitForIdleSync();
            Thread.sleep(850);
            File dir = new File(context.getExternalFilesDir(null), "visual-audit");
            assertTrue(dir.isDirectory() || dir.mkdirs());
            Bitmap bitmap = instrumentation.getUiAutomation().takeScreenshot();
            assertNotNull(bitmap);
            try (FileOutputStream out = new FileOutputStream(new File(dir, name + ".png"))) {
                assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, out));
            }
            bitmap.recycle();
        }
    }
    private void route(MainActivity a, int tab, int section) {
        set(a, "tab", tab); set(a, "activitySection", section); call(a, "render");
    }
    private void settings(MainActivity a, String category) {
        set(a, "tab", 2); set(a, "settingsCategory", category); call(a, "render");
    }

    @Test public void captureRemainingFittingStates() throws Exception {
        org.junit.Assume.assumeTrue(context.getPackageName().endsWith(".qa"));
        GuardPrefs.markOnboardingDone(GuardService.settings(context));
        var prefs = GuardService.settings(context);
        prefs.edit().putInt(GuardPrefs.KEY_THEME_MODE, GuardPrefs.THEME_DARK).commit();
        capture("qa_dark_delay_selector", a -> call(a, "pickDelay", new Class<?>[]{String.class, String.class, int.class}, "dropSeconds", "Drop delay", 5));
        capture("qa_dark_quiet_time_picker", a -> call(a, "pickQuietTime", new Class<?>[]{String.class, int.class}, "quietStart", 1320));
        capture("qa_dark_incidents_expanded", a -> {
            try {
                var f = MainActivity.class.getDeclaredField("expandedIncidents"); f.setAccessible(true);
                ((java.util.Set<String>) f.get(a)).add("qa-visual-incident");
            } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
            route(a, 1, 2);
        });
        capture("qa_dark_privacy", a -> call(a, "document", new Class<?>[]{String.class, String.class}, "Privacy Policy", "privacy.txt"));
        capture("qa_dark_terms", a -> call(a, "document", new Class<?>[]{String.class, String.class}, "Terms and Conditions", "terms.txt"));
        capture("qa_dark_license", a -> call(a, "openSource"));
        capture("qa_dynamic_budget", a -> {
            prefs.edit().putBoolean(GuardPrefs.KEY_DYNAMIC_COLOR, true).commit(); call(a, "render"); call(a, "budget");
        });
        prefs.edit().putBoolean(GuardPrefs.KEY_DYNAMIC_COLOR, false).commit();
        capture("qa_landscape_activity", a -> {
            a.setRequestedOrientation(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE);
            route(a, 1, 0);
        });
        float originalScale = android.provider.Settings.System.getFloat(context.getContentResolver(), "font_scale", 1f);
        try {
            shell("settings put system font_scale 2.0");
            Thread.sleep(1000);
            for (int i = 0; i < 4; i++) {
                int section = i;
                capture("qa_200pct_activity_selected_" + i, a -> route(a, 1, section));
            }
            capture("qa_200pct_budget", a -> call(a, "budget"));
            capture("qa_200pct_landscape_settings", a -> {
                a.setRequestedOrientation(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE);
                route(a, 2, 0);
            });
        } finally { shell("settings put system font_scale " + originalScale); }
        capture("qa_font_comparison", a -> {
            android.widget.LinearLayout column = new android.widget.LinearLayout(a); column.setOrientation(1);
            TextView old = new TextView(a); old.setText("OEM sans-serif 400\nConnection 5G 123.45 MB"); old.setTextSize(20);
            old.setTypeface(android.graphics.Typeface.create(android.graphics.Typeface.SANS_SERIF, 400, false));
            old.setTextColor(palette(a).ink); column.addView(old);
            column.addView(com.guard5g.ui.UiComponents.text(a, "Platform Roboto 400\nConnection 5G 123.45 MB", 20, palette(a).ink, false));
            column.addView(com.guard5g.ui.UiComponents.text(a, "Platform Roboto 500 / 600", 20, palette(a).ink, true));
            com.guard5g.ui.UiComponents.dialogBuilder(a).setTitle("Actual OnePlus font comparison").setView(column).setPositiveButton("Close", null).show();
        });
    }

    private void shell(String command) throws Exception {
        try (android.os.ParcelFileDescriptor result = instrumentation.getUiAutomation().executeShellCommand(command);
             java.io.FileInputStream stream = new java.io.FileInputStream(result.getFileDescriptor())) {
            stream.readAllBytes();
        }
    }

    @Test public void captureControlledComponents() throws Exception {
        // Never run fixture writes against the owner's installed package.
        org.junit.Assume.assumeTrue(context.getPackageName().endsWith(".qa"));
        GuardPrefs.markOnboardingDone(GuardService.settings(context));
        var prefs = GuardService.settings(context);
        prefs.edit().putInt(GuardPrefs.KEY_THEME_MODE, GuardPrefs.THEME_DARK).commit();
        long now = System.currentTimeMillis();
        History.get(context).restoreFullV3(java.util.List.of(
                new History.Entry(now - 120000, "Controlled 5G to 4G fallback", now - 60000,
                        "", "fallback_alert", "5G", "4G", null, "QA controlled fixture", "qa-visual-incident",
                        0L, -108, -14, 4, "LTE", 1),
                new History.Entry(now - 60000, "Controlled recovery to 5G", null,
                        "", "recovery_alert", "4G", "5G", null, "QA controlled fixture", "qa-visual-incident",
                        0L, -84, -9, 18, "NR-SS", 1)),
                java.util.List.of(new ActivityData.Interval(now - 3600000, now - 120000, "5G", 0),
                        new ActivityData.Interval(now - 120000, now - 60000, "4G", 0),
                        new ActivityData.Interval(now - 60000, now, "5G", 0)),
                java.util.List.of(), java.util.List.of(), java.util.List.of(),
                java.util.List.of(
                        new com.guard5g.analytics.SignalAnalytics.Sample(now - 300000, "5G NR", "NR-SS", -86, -9, 17, 4, 0L, null),
                        new com.guard5g.analytics.SignalAnalytics.Sample(now - 240000, "5G NR", "NR-SS", -91, -10, 14, 4, 0L, null),
                        new com.guard5g.analytics.SignalAnalytics.Sample(now - 180000, "5G NR", "NR-SS", -96, -12, 11, 3, 0L, null),
                        new com.guard5g.analytics.SignalAnalytics.Sample(now - 60000, "5G NR", "NR-SS", -84, -9, 18, 4, 0L, null)),
                null, true);
        capture("qa_dark_home", a -> {});
        capture("qa_dark_overview", a -> route(a, 1, 0));
        capture("qa_dark_usage_permission_off", a -> route(a, 1, 1));
        capture("qa_dark_incidents", a -> route(a, 1, 2));
        capture("qa_dark_speed_history_empty", a -> route(a, 1, 3));
        capture("qa_dark_settings", a -> route(a, 2, 0));
        String[] categories = {"Monitoring and permissions", "Alerts and sounds", "Alert profiles",
                "Quiet hours and pauses", "Data and budgets", "Appearance and accessibility",
                "History, backup and privacy", "Help and explanations", "About and updates"};
        for (int i = 0; i < categories.length; i++) {
            String category = categories[i];
            capture("qa_dark_settings_" + i, a -> settings(a, category));
        }
        String[] dialogs = {"showLiveSignal", "showLiveTraffic", "showSpeedTest", "networkMode",
                "showConnectionCheck", "showDiagnostics", "showDiagnosticReportDialog", "showDataCalculator",
                "showStreamingGuide", "budget", "alertTiming", "quietSchedule", "pauseOptions", "previewExport"};
        for (String method : dialogs) capture("qa_dark_" + method, a -> call(a, method));
        capture("qa_dark_faq", a -> AboutAndHelp.showFaq(a, palette(a)));
        capture("qa_dark_contribute", a -> AboutAndHelp.showContribute(a, url -> {}));
        capture("qa_dark_sponsor", a -> AboutAndHelp.showSponsor(a, url -> {}));
        capture("qa_dark_network_warning", a -> NetworkModeGuide.showEntry(a, palette(a), () -> {}));
        capture("qa_dark_network_tutorial", a -> NetworkModeGuide.showTutorial(a, palette(a), () -> {}));
        capture("qa_dark_restore_guide", a -> NetworkModeGuide.showRestoreGuide(a, () -> {}));
        AppUsageRepository.AppEntry app = new AppUsageRepository.AppEntry(99999, "Controlled application with a long name",
                "example.controlled.fixture", false, false, 1, 80000000, 20000000, 5000000, 1000000, 70000000, 36000000);
        capture("qa_dark_app_details", a -> call(a, "showAppUsageDetails",
                new Class<?>[]{AppUsageRepository.AppEntry.class, boolean.class}, app, true));
        capture("qa_dark_app_budget", a -> call(a, "editAppBudget",
                new Class<?>[]{AppUsageRepository.AppEntry.class, com.guard5g.budget.AppBudgetStore.AppBudget.class}, app, null));
        capture("qa_dark_budget_warning_exceeded", a -> {
            android.widget.LinearLayout body = new android.widget.LinearLayout(a); body.setOrientation(1);
            call(a, "budgetProgress", new Class<?>[]{android.widget.LinearLayout.class, String.class, Long.class, long.class}, body, "Controlled warning", 85000000L, 100L);
            call(a, "budgetProgress", new Class<?>[]{android.widget.LinearLayout.class, String.class, Long.class, long.class}, body, "Controlled exceeded", 150000000L, 100L);
            com.guard5g.ui.UiComponents.dialogBuilder(a).setTitle("Controlled budget states").setView(body).setPositiveButton("Close", null).show();
        });
        capture("qa_dark_single_day_usage", a -> {
            android.widget.LinearLayout body = new android.widget.LinearLayout(a); body.setOrientation(1);
            call(a, "addUsageChart", new Class<?>[]{android.widget.LinearLayout.class, java.util.List.class}, body,
                    java.util.List.of(new Usage.DayReading(now - 3600000, now, 80000000L, 20000000L)));
            com.guard5g.ui.UiComponents.dialogBuilder(a).setTitle("Controlled single-day usage").setView(body).setPositiveButton("Close", null).show();
        });
        android.app.LocaleManager localeManager = context.getSystemService(android.app.LocaleManager.class);
        if (android.os.Build.VERSION.SDK_INT >= 33 && localeManager != null) {
            for (String language : new String[]{"ta", "hi"}) {
                localeManager.setApplicationLocales(LocaleList.forLanguageTags(language));
                for (int section = 0; section < 3; section++) {
                    int selected = section;
                    capture("qa_" + language + "_activity_" + section, a -> route(a, 1, selected));
                }
                capture("qa_" + language + "_settings", a -> route(a, 2, 0));
                capture("qa_" + language + "_help", a -> settings(a, "Help and explanations"));
                capture("qa_" + language + "_budget", a -> call(a, "budget"));
            }
            localeManager.setApplicationLocales(LocaleList.getEmptyLocaleList());
        }
        prefs.edit().putInt(GuardPrefs.KEY_THEME_MODE, GuardPrefs.THEME_LIGHT).commit();
        capture("qa_light_home", a -> {});
        capture("qa_light_budget", a -> call(a, "budget"));
        capture("qa_light_live_signal", a -> call(a, "showLiveSignal"));
        prefs.edit().putInt(GuardPrefs.KEY_THEME_MODE, GuardPrefs.THEME_DARK).commit();
    }
}
