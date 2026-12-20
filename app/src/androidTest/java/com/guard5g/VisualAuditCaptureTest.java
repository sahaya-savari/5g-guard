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
import com.guard5g.monitoring.AdaptiveRecommendations.Recommendation;
import com.guard5g.monitoring.AdaptiveRecommendations.Suggestion;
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
    private final String batch = "visual-audit-" + System.currentTimeMillis();
    private android.os.LocaleList originalLocales;
    private java.util.Map<String, ?> preferences;

    @org.junit.Before public void isolate() {
        org.junit.Assume.assumeTrue("QA emulator only", context.getPackageName().equals("com.guard5g.qa")
                && android.os.Build.HARDWARE.startsWith("ranchu"));
        preferences = GuardService.settings(context).getAll();
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            var manager = context.getSystemService(android.app.LocaleManager.class);
            originalLocales = manager.getApplicationLocales();
            manager.setApplicationLocales(LocaleList.forLanguageTags("en"));
        }
        GuardService.settings(context).edit().putBoolean(GuardPrefs.KEY_DYNAMIC_COLOR, false).commit();
    }

    @org.junit.After public void restore() {
        if (preferences == null) return;
        if (android.os.Build.VERSION.SDK_INT >= 33 && originalLocales != null)
            context.getSystemService(android.app.LocaleManager.class).setApplicationLocales(originalLocales);
        var editor = GuardService.settings(context).edit();
        for (String key : java.util.List.of(GuardPrefs.KEY_THEME_MODE, GuardPrefs.KEY_DYNAMIC_COLOR,
                GuardPrefs.KEY_ONBOARDING_DONE)) {
            Object old = preferences.get(key);
            if (old instanceof Integer value) editor.putInt(key, value);
            else if (old instanceof Boolean value) editor.putBoolean(key, value);
            else editor.remove(key);
        }
        assertTrue(editor.commit());
    }

    private void collect(android.view.accessibility.AccessibilityNodeInfo node, org.json.JSONArray rows) throws Exception {
        if (node == null || !node.isVisibleToUser()) return;
        android.graphics.Rect bounds = new android.graphics.Rect();
        node.getBoundsInScreen(bounds);
        rows.put(new org.json.JSONObject().put("text", String.valueOf(node.getText()))
                .put("description", String.valueOf(node.getContentDescription()))
                .put("class", String.valueOf(node.getClassName())).put("bounds", bounds.flattenToString())
                .put("selected", node.isSelected()).put("clickable", node.isClickable()));
        for (int i = 0; i < node.getChildCount(); i++) collect(node.getChild(i), rows);
    }

    private void capture(String name, java.util.function.Consumer<MainActivity> action) throws Exception {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(action::accept);
            File dir = new File(context.getExternalFilesDir(null), batch);
            assertTrue(dir.isDirectory() || dir.mkdirs());
            long deadline = android.os.SystemClock.elapsedRealtime() + 25000;
            var automation = instrumentation.getUiAutomation();
            org.json.JSONArray rows;
            Configuration[] config = new Configuration[1];
            String previous = "";
            while (true) {
                instrumentation.waitForIdleSync();
                scenario.onActivity(a -> config[0] = new Configuration(a.getResources().getConfiguration()));
                var root = automation.getRootInActiveWindow();
                rows = new org.json.JSONArray();
                if (root != null && context.getPackageName().contentEquals(String.valueOf(root.getPackageName())))
                    collect(root, rows);
                boolean landscape = config[0].orientation == Configuration.ORIENTATION_LANDSCAPE;
                boolean expected = rows.length() > 0 && (!name.contains("landscape") || landscape)
                        && (!name.contains("200pct") || Math.abs(config[0].fontScale - 2f) < 0.01f);
                String state = rows.toString();
                if (expected && !state.contains("Loading ") && (state.equals(previous)
                        || (name.contains("Live") && !previous.isEmpty()))) break;
                assertTrue("No stable foreground for " + name, android.os.SystemClock.elapsedRealtime() < deadline);
                previous = expected ? state : "";
                Thread.sleep(220);
            }
            Bitmap bitmap = automation.takeScreenshot();
            assertNotNull(bitmap);
            try (FileOutputStream out = new FileOutputStream(new File(dir, name + ".png"))) {
                assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, out));
            } finally { bitmap.recycle(); }
            var metadata = new org.json.JSONObject().put("requested", name)
                    .put("package", context.getPackageName()).put("font", config[0].fontScale)
                    .put("locale", config[0].getLocales().toLanguageTags())
                    .put("widthDp", config[0].screenWidthDp).put("heightDp", config[0].screenHeightDp)
                    .put("themeMode", GuardService.settings(context).getInt(GuardPrefs.KEY_THEME_MODE, -1))
                    .put("time", System.currentTimeMillis()).put("nodes", rows);
            try (FileOutputStream out = new FileOutputStream(new File(dir, name + ".json"))) {
                out.write(metadata.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
            }
        }
    }
    private void route(MainActivity a, int tab, int section) {
        set(a, "tab", tab); set(a, "activitySection", section); call(a, "render");
    }
    private void settings(MainActivity a, String category) {
        set(a, "tab", 2); set(a, "settingsCategory", category); call(a, "render");
    }

    private androidx.appcompat.app.AlertDialog liveDialog(MainActivity a) {
        try {
            var field = MainActivity.class.getDeclaredField("liveTrafficDialog");
            field.setAccessible(true);
            return (androidx.appcompat.app.AlertDialog) field.get(a);
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
    }

    @Test public void localizedNetworkTasks() throws Exception {
        GuardPrefs.markOnboardingDone(GuardService.settings(context));
        var locales = context.getSystemService(android.app.LocaleManager.class);
        String language = InstrumentationRegistry.getArguments().getString("networkLocale", "en");
        boolean night = "ta".equals(language);
        GuardService.settings(context).edit()
                .putInt(GuardPrefs.KEY_THEME_MODE, night ? GuardPrefs.THEME_DARK : GuardPrefs.THEME_LIGHT)
                .putBoolean(GuardPrefs.KEY_DYNAMIC_COLOR, "hi".equals(language)).commit();
        locales.setApplicationLocales(LocaleList.forLanguageTags(language));
        capture(language + "_home", a -> {
            assertEquals(language, a.getResources().getConfiguration().getLocales().get(0).getLanguage());
            for (int id : new int[]{R.string.tool_speed_title, R.string.polish_041, R.string.polish_001, R.string.ux_tools})
                assertNotNull(MainActivityInstrumentationTest.findLabel(a.getWindow().getDecorView(), a.getString(id)));
        });
        capture(language + "_connection_details", a -> {
            MainActivityInstrumentationTest.clickLabel(a, R.string.ux_tools);
            MainActivityInstrumentationTest.clickLabel(a, R.string.ux_internet);
        });
        capture(language + "_live_signal_rsrq", a -> {
            MainActivityInstrumentationTest.clickLabel(a, R.string.ux_tools);
            MainActivityInstrumentationTest.clickLabel(a, R.string.polish_039);
            var root = liveDialog(a).getWindow().getDecorView();
            var metric = MainActivityInstrumentationTest.findLabel(root, "RSRQ");
            assertTrue(metric.performClick());
            assertTrue(metric.isSelected());
            assertFalse(MainActivityInstrumentationTest.findLabel(root, "RSRP").isSelected());
        });
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            for (int id : new int[]{R.string.polish_039, R.string.polish_038}) {
                scenario.onActivity(a -> {
                    MainActivityInstrumentationTest.clickLabel(a, R.string.ux_tools);
                    MainActivityInstrumentationTest.clickLabel(a, id);
                    var done = liveDialog(a).getButton(android.content.DialogInterface.BUTTON_NEGATIVE);
                    assertEquals(a.getString(R.string.polish_052), done.getText().toString());
                    assertTrue(done.performClick());
                });
                instrumentation.waitForIdleSync();
                scenario.onActivity(a -> {
                    assertFalse(liveDialog(a).isShowing());
                    MainActivityInstrumentationTest.clickLabel(a, R.string.ux_back);
                    assertNotNull(MainActivityInstrumentationTest.findLabel(a.getWindow().getDecorView(), a.getString(R.string.ux_tools)));
                });
            }
        }
    }

    private ViewGroup bindSuggestions(MainActivity activity, Suggestion... items) {
        call(activity, "showHomeSuggestion", new Class<?>[]{java.util.List.class}, java.util.Arrays.asList(items));
        try {
            var field = MainActivity.class.getDeclaredField("homeRecSlot");
            field.setAccessible(true);
            return (ViewGroup) ((ViewGroup) field.get(activity)).getChildAt(0);
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
    }

    @Test public void dismissThenRenewHomeSuggestion() {
        var first = new Suggestion(new Recommendation("qa_first", "", "", "alerts_timing"), 10L);
        var second = new Suggestion(new Recommendation("qa_second", "", "", "monitoring_battery"), 20L);
        var prefs = GuardService.settings(context);
        assertFalse(prefs.contains(first.key()) || prefs.contains(second.key()));
        prefs.edit().putBoolean(GuardPrefs.KEY_ONBOARDING_DONE, true).commit();
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(a -> {
                ViewGroup row = bindSuggestions(a, first, second);
                ViewGroup slot = (ViewGroup) row.getParent();
                assertEquals(a.getString(R.string.ux_dips), ((TextView) row.getChildAt(0)).getText().toString());
                assertTrue(row.getChildAt(1).performClick());
                assertEquals(10L, prefs.getLong(first.key(), -1));
                ViewGroup next = (ViewGroup) slot.getChildAt(0);
                assertEquals(a.getString(R.string.ux_gaps), ((TextView) next.getChildAt(0)).getText().toString());
            });
            scenario.recreate();
            scenario.onActivity(a -> {
                ViewGroup next = bindSuggestions(a, first, second);
                assertEquals(a.getString(R.string.ux_gaps), ((TextView) next.getChildAt(0)).getText().toString());
                assertTrue(next.getChildAt(1).performClick());
                assertNull(bindSuggestions(a, first, second));
                ViewGroup renewed = bindSuggestions(a, first, new Suggestion(second.recommendation(), 30L));
                assertEquals(a.getString(R.string.ux_gaps), ((TextView) renewed.getChildAt(0)).getText().toString());
            });
        } finally {
            prefs.edit().remove(first.key()).remove(second.key()).commit();
        }
    }

    @Test public void captureRemainingFittingStates() throws Exception {
        org.junit.Assume.assumeTrue(context.getPackageName().endsWith(".qa"));
        GuardPrefs.markOnboardingDone(GuardService.settings(context));
        var prefs = GuardService.settings(context);
        prefs.edit().putInt(GuardPrefs.KEY_THEME_MODE, GuardPrefs.THEME_DARK).commit();
        // The previous plan test can leave multiple system-rendered toasts queued.
        // The foreground accessibility tree cannot see them.
        Thread.sleep(8000);
        capture("qa_dark_delay_selector", a -> call(a, "pickDelay", new Class<?>[]{String.class, String.class, int.class}, "dropSeconds", "Drop delay", 5));
        capture("qa_dark_quiet_time_picker", a -> call(a, "pickQuietTime", new Class<?>[]{String.class, int.class}, "quietStart", 1320));
        prefs.edit().putString(GuardPrefs.KEY_PLAN_TYPE, com.guard5g.budget.MobilePlanStore.PlanType.NONE.id).commit();
        capture("qa_dark_plan_chooser", a -> call(a, "openPlan"));
        int[] planTypes = {R.string.ux_plan_none, R.string.ux_plan_5g, R.string.ux_plan_day,
                R.string.ux_plan_month, R.string.ux_plan_cycle, R.string.ux_plan_free};
        for (var type : com.guard5g.budget.MobilePlanStore.PlanType.values()) {
            prefs.edit().putString(GuardPrefs.KEY_PLAN_TYPE, com.guard5g.budget.MobilePlanStore.PlanType.NONE.id).commit();
            capture("qa_dark_plan_editor_" + type.id, a -> {
                MainActivityInstrumentationTest.clickLabel(a, R.string.ux_tools);
                MainActivityInstrumentationTest.clickLabel(a, R.string.plan_title);
                MainActivityInstrumentationTest.clickLabel(a, planTypes[type.ordinal()]);
            });
        }
        capture("qa_dark_tools", a -> call(a, "showAllToolsHub"));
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
        capture("qa_landscape_settings", a -> {
            a.setRequestedOrientation(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE);
            route(a, 2, 0);
        });
        float originalScale = android.provider.Settings.System.getFloat(context.getContentResolver(), "font_scale", 1f);
        try {
            shell("settings put system font_scale 2.0");
            Thread.sleep(1000);
            for (int i = 0; i < 4; i++) {
                int section = i;
                capture("qa_200pct_activity_selected_" + i, a -> {
                    route(a, 1, section == 0 ? 1 : 0);
                    int[] tabs = {R.string.polish_000, R.string.polish_001, R.string.polish_002, R.string.polish_003};
                    MainActivityInstrumentationTest.clickLabel(a, tabs[section]);
                });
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
            com.guard5g.ui.UiComponents.dialogBuilder(a).setTitle("Controlled font comparison").setView(column).setPositiveButton("Close", null).show();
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
        // A repeat run within one hour shares the existing observation window.
        String existing = null;
        for (History.Entry entry : History.get(context).recent(now - 3720000L, now)) {
            if ("QA controlled fixture".equals(entry.source()) && "fallback_alert".equals(entry.eventType())
                    && entry.incidentId() != null && entry.incidentId().startsWith("qa-visual-incident")) {
                existing = entry.incidentId();
                break;
            }
        }
        String fixtureId = existing == null ? "qa-visual-incident-" + now : existing;
        if (existing == null) History.get(context).restoreFullV3(java.util.List.of(
                new History.Entry(now - 120000, "Controlled 5G to 4G fallback", now - 60000,
                        "", "fallback_alert", "5G", "4G", null, "QA controlled fixture", fixtureId,
                        0L, -108, -14, 4, "LTE", 1),
                new History.Entry(now - 60000, "Controlled recovery to 5G", null,
                        "", "recovery_alert", "4G", "5G", null, "QA controlled fixture", fixtureId,
                        0L, -84, -9, 18, "NR-SS", 1)),
                java.util.List.of(new ActivityData.Interval(now - 3600000, now - 120000, "5G", 0),
                        new ActivityData.Interval(now - 120000, now - 60000, "4G", 0),
                        new ActivityData.Interval(now - 60000, now, "5G", 0)),
                java.util.List.of(), java.util.List.of(), java.util.List.of(),
                java.util.List.of(
                        new com.guard5g.analytics.SignalAnalytics.Sample(now - 300000, "NR", "NR_SS", -86, -9, 17, 4, 0L, null),
                        new com.guard5g.analytics.SignalAnalytics.Sample(now - 240000, "NR", "NR_SS", -91, -10, 14, 4, 0L, null),
                        new com.guard5g.analytics.SignalAnalytics.Sample(now - 180000, "NR", "NR_SS", -96, -12, 11, 3, 0L, null),
                        new com.guard5g.analytics.SignalAnalytics.Sample(now - 60000, "NR", "NR_SS", -84, -9, 18, 4, 0L, null)),
                null, false);
        capture("qa_dark_home", a -> {});
        capture("qa_dark_overview", a -> route(a, 1, 0));
        capture(Usage.allowed(context) ? "qa_dark_usage_granted" : "qa_dark_usage_permission_off", a -> route(a, 1, 1));
        capture("qa_dark_incidents", a -> route(a, 1, 2));
        capture("qa_dark_incident_details", a -> {
            set(a, "selectedIncident", "id:" + fixtureId);
            route(a, 1, 2);
        });
        for (int detail = 1; detail <= 4; detail++) {
            int selected = detail;
            capture("qa_dark_observation_detail_" + selected, a -> {
                set(a, "activityDetail", selected);
                route(a, 1, 0);
            });
        }
        capture("qa_dark_speed_history", a -> route(a, 1, 3));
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
        capture(Usage.allowed(context) ? "qa_dark_app_details_fixture" : "qa_dark_app_details_revoked",
                a -> call(a, "openAppDetail", new Class<?>[]{AppUsageRepository.AppEntry.class,
                        boolean.class, boolean.class, boolean.class, long.class, long.class},
                        app, true, true, true, now - 3600000, now));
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
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            var localeManager = context.getSystemService(android.app.LocaleManager.class);
            for (String language : new String[]{"ta", "hi"}) {
                localeManager.setApplicationLocales(LocaleList.forLanguageTags(language));
                capture("qa_" + language + "_home", a -> {});
                capture("qa_" + language + "_plan", a -> call(a, "openPlan"));
                capture("qa_" + language + "_tools", a -> call(a, "showAllToolsHub"));
                for (int section = 0; section < 4; section++) {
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

    @Test public void forecastUsesTheSameWindowForCurveAndSummary() throws Exception {
        GuardPrefs.markOnboardingDone(GuardService.settings(context));
        var cycle = com.guard5g.analytics.DataForecastEngine.cycle(
                java.util.Collections.nCopies(11, 750_000_000L), 9_000_000_000L, 20_000, 12, 31);
        assertTrue(cycle.forecast().estimatedCycleTotalBytes() == 23_250_000_000L);
        capture("qa_forecast_cycle", a -> {
            android.widget.LinearLayout content;
            try {
                var page = MainActivity.class.getDeclaredField("page");
                page.setAccessible(true);
                content = (android.widget.LinearLayout) page.get(a);
            } catch (ReflectiveOperationException error) {
                throw new AssertionError(error);
            }
            content.removeAllViews();
            var start = java.time.LocalDate.of(2026, 12, 1);
            call(a, "renderForecast", new Class<?>[]{android.widget.LinearLayout.class,
                    com.guard5g.analytics.DataForecastEngine.Cycle.class, java.time.LocalDate.class,
                    java.time.LocalDate.class, int.class}, content, cycle, start, start.plusMonths(1), 12);
            var chart = content.getChildAt(4);
            String summary = chart.getContentDescription().toString();
            assertTrue(summary.contains(com.guard5g.util.Formatters.formatDecimalBytes(9_000_000_000L)));
            assertTrue(summary.contains(com.guard5g.util.Formatters.formatDecimalBytes(23_250_000_000L)));
            assertTrue(summary.contains(com.guard5g.util.Formatters.formatDecimalBytes(750_000_000L)));
            assertTrue(((TextView) content.getChildAt(3)).getText().toString().equals(
                    a.getString(R.string.ux_fc_end, com.guard5g.util.Formatters.formatDecimalBytes(23_250_000_000L))));
        });
    }

    @Test public void compareRecordedLoopbackValues() throws Exception {
        // Reconstruct the displayed values from the two local HTTPS journeys. Never write speed history.
        GuardPrefs.markOnboardingDone(GuardService.settings(context));
        assertTrue(GuardService.settings(context).edit().putInt(GuardPrefs.KEY_THEME_MODE, GuardPrefs.THEME_DARK).commit());
        var latest = new History.SpeedTestEntry(2, java.time.Instant.parse("2026-12-13T16:15:22Z").toEpochMilli(),
                "LibreSpeed-compatible HTTPS", "LoopbackQA", "https://127.0.0.1:58443/", "Wi-Fi", "",
                "Data saver", 19.4, 29.9, 280.9, 14.6, 20000000, 8000);
        var previous = new History.SpeedTestEntry(1, java.time.Instant.parse("2026-12-13T16:10:15Z").toEpochMilli(),
                "LibreSpeed-compatible HTTPS", "LoopbackQA", "https://127.0.0.1:58443/", "Wi-Fi", "",
                "Data saver", 17.6, 29.1, 373.9, 46.6, 20000000, 9000);
        capture("qa_replayed_speed_comparison", a -> NetworkDialogs.showSpeedComparisonDialog(
                a, palette(a), java.util.List.of(latest, previous)));
        // The capture scenario closes before returning. Check the captured foreground hierarchy.
        var file = new File(new File(context.getExternalFilesDir(null), batch), "qa_replayed_speed_comparison.json");
        String contents = new String(java.nio.file.Files.readAllBytes(file.toPath()), java.nio.charset.StandardCharsets.UTF_8);
        for (String token : java.util.List.of("Same server", "19.4 Mbps", "17.6 Mbps", "14.6 ms", "46.6 ms",
                "+1.8 Mbps", "+0.8 Mbps")) assertTrue(token, contents.contains(token));
    }
}
