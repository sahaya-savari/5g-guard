package com.guard5g;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.guard5g.backup.BackupController;
import com.guard5g.backup.BackupManager;
import com.guard5g.preferences.GuardPrefs;
import com.guard5g.budget.MobilePlanStore;
import java.util.List;
import java.util.Map;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public final class MainActivityInstrumentationTest {
    @Test
    public void incidentsDestinationSurvivesRenderingAndRecreation() {
        Context context = ApplicationProvider.getApplicationContext();
        GuardPrefs.markOnboardingDone(GuardService.settings(context));
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                try {
                    var tab = MainActivity.class.getDeclaredField("tab"); tab.setAccessible(true); tab.setInt(activity, 1);
                    var section = MainActivity.class.getDeclaredField("activitySection"); section.setAccessible(true); section.setInt(activity, 2);
                    var render = MainActivity.class.getDeclaredMethod("render"); render.setAccessible(true); render.invoke(activity);
                    assertEquals(1, tab.getInt(activity));
                    assertEquals(2, section.getInt(activity));
                } catch (ReflectiveOperationException error) { throw new AssertionError(error); }
            });
            scenario.recreate();
            scenario.onActivity(activity -> {
                try {
                    var tab = MainActivity.class.getDeclaredField("tab"); tab.setAccessible(true);
                    var section = MainActivity.class.getDeclaredField("activitySection"); section.setAccessible(true);
                    assertEquals(1, tab.getInt(activity)); assertEquals(2, section.getInt(activity));
                } catch (ReflectiveOperationException error) { throw new AssertionError(error); }
            });
        }
    }

    @Test
    public void dialogCreatedBeforeShowKeepsValidationListenerAndUsesReadableWeights() {
        Context context = ApplicationProvider.getApplicationContext();
        GuardPrefs.markOnboardingDone(GuardService.settings(context));
        final androidx.appcompat.app.AlertDialog[] created = {null};
        boolean[] shown = {false};
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                var palette = com.guard5g.ui.ThemePalette.resolve(activity, GuardPrefs.THEME_DARK, false);
                var field = new android.widget.EditText(activity);
                field.setText("123");
                var dialog = com.guard5g.ui.UiComponents.dialogBuilder(activity, palette)
                        .setTitle("Validation fixture").setView(field).setPositiveButton("Save", null).create();
                dialog.setOnShowListener(ignored -> shown[0] = true);
                created[0] = dialog;
                dialog.show();
                com.guard5g.ui.UiComponents.applyDialogTheme(dialog, palette);
                assertEquals(palette.ink, field.getCurrentTextColor());
                assertEquals(palette.accent, dialog.getButton(-1).getCurrentTextColor());
                assertEquals(400, com.guard5g.ui.UiComponents.typeface(false, false).getWeight());
                assertEquals(500, com.guard5g.ui.UiComponents.typeface(true, false).getWeight());
                assertEquals(600, com.guard5g.ui.UiComponents.typeface(true, true).getWeight());
            });
            androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            scenario.onActivity(activity -> {
                assertTrue(shown[0]);
                created[0].dismiss();
                var wrapped = new android.view.ContextThemeWrapper(activity, R.style.GuardDialogDark);
                created[0] = com.guard5g.ui.UiComponents.dialogBuilder(wrapped)
                        .setTitle("Wrapped owner").show();
            });
            scenario.onActivity(activity -> {
                assertTrue(created[0].isShowing());
                com.guard5g.ui.UiComponents.dismissTrackedDialogs(activity);
                assertTrue(!created[0].isShowing());
                created[0].show();
            });
            scenario.onActivity(activity -> assertTrue(created[0].isShowing()));
            scenario.recreate();
            scenario.onActivity(activity -> assertTrue(!created[0].isShowing()));
        }
    }
    @Test
    public void launchesMainActivityNavigatesAndVerifiesBackupAndDb() {
        Context context = ApplicationProvider.getApplicationContext();
        var prefs = GuardService.settings(context);
        boolean hadOnboarding = prefs.getBoolean(GuardPrefs.KEY_ONBOARDING_DONE, false);
        int prevTheme = prefs.getInt(GuardPrefs.KEY_THEME_MODE, GuardPrefs.THEME_SYSTEM);
        GuardPrefs.markOnboardingDone(prefs);

        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                assertNotNull(activity);
                assertNotNull(activity.getWindow());
                assertEquals(context.getPackageName(), activity.getPackageName());
            });
            scenario.recreate();
            scenario.onActivity(activity -> assertNotNull(activity.getWindow()));
        }

        prefs.edit().putInt(GuardPrefs.KEY_THEME_MODE, GuardPrefs.THEME_DARK).commit();
        assertEquals(GuardPrefs.THEME_DARK, prefs.getInt(GuardPrefs.KEY_THEME_MODE, GuardPrefs.THEME_SYSTEM));
        prefs.edit().putInt(GuardPrefs.KEY_THEME_MODE, prevTheme)
                .putBoolean(GuardPrefs.KEY_ONBOARDING_DONE, hadOnboarding)
                .commit();

        var backup = new BackupManager.BackupData(
                1, "2.0.0", System.currentTimeMillis(),
                Map.of("I:dropSeconds", "5"), "",
                List.of(), List.of(), List.of());
        String serialized = BackupManager.serialize(backup);
        var parsed = BackupManager.parse(serialized);
        assertEquals(BackupManager.CURRENT_SCHEMA, parsed.schemaVersion());
        assertTrue(History.databaseSizeBytes(context) >= 0);
    }

    @Test
    public void durableBackupRecoveryPersistsSnapshotAndRecoversInIsolatedQa() {
        Context context = ApplicationProvider.getApplicationContext();
        org.junit.Assume.assumeTrue(context.getPackageName().endsWith(".qa"));
        var prefs = GuardService.settings(context);
        prefs.edit().putInt(GuardPrefs.KEY_DROP_SECONDS, 15).commit();
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                BackupManager.RestoreStorage storage = BackupController.createRestoreStorage(activity, "1.0.1 (1)");
                var snap = storage.captureLiveSnapshot();
                assertTrue(storage.persistRecoverySnapshot(snap));
                assertTrue(storage.setRestoreInProgress(true));
                prefs.edit().putInt(GuardPrefs.KEY_DROP_SECONDS, 99).commit();
                var recovered = History.get(activity).runExclusive(() -> BackupManager.recoverInterruptedRestore(storage));
                assertTrue(recovered.success());
                org.junit.Assert.assertFalse(storage.isRestoreInProgress());
                org.junit.Assert.assertNull(storage.loadRecoverySnapshot());
                assertEquals(15, prefs.getInt(GuardPrefs.KEY_DROP_SECONDS, -1));
            });
        }
    }

    @Test
    public void localizedWidgetTileAndProviderUriWorkAcrossLocales() {
        Context context = ApplicationProvider.getApplicationContext();
        assertEquals("content://" + context.getPackageName() + ".update/" + AppUpdates.ASSET,
                UpdateApkProvider.apkUri(context).toString());
        for (String tag : new String[]{"en", "ta", "hi"}) {
            var cfg = new android.content.res.Configuration(context.getResources().getConfiguration());
            cfg.setLocale(java.util.Locale.forLanguageTag(tag));
            Context localized = context.createConfigurationContext(cfg);
            assertTrue(localized.getString(R.string.tile_monitoring).length() > 0);
            assertTrue(localized.getString(R.string.widget_paused_status).length() > 0);
            assertTrue(localized.getString(R.string.notif_fallback_title).length() > 0);
            assertTrue(localized.getString(R.string.cat_help_explanations).length() > 0);
            assertTrue(localized.getString(R.string.help_why_monitoring_title).length() > 0);
        }
    }

    @Test
    public void helpCenterAndActivityOverviewRenderWithoutCrash() {
        Context context = ApplicationProvider.getApplicationContext();
        GuardPrefs.markOnboardingDone(GuardService.settings(context));
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                try {
                    var tab = MainActivity.class.getDeclaredField("tab"); tab.setAccessible(true);
                    var cat = MainActivity.class.getDeclaredField("settingsCategory"); cat.setAccessible(true);
                    var render = MainActivity.class.getDeclaredMethod("render"); render.setAccessible(true);
                    tab.setInt(activity, 2);
                    cat.set(activity, "Help and explanations");
                    render.invoke(activity);
                    assertEquals(2, tab.getInt(activity));

                    tab.setInt(activity, 1);
                    var section = MainActivity.class.getDeclaredField("activitySection"); section.setAccessible(true);
                    section.setInt(activity, 0);
                    render.invoke(activity);
                    assertEquals(1, tab.getInt(activity));

                    var hub = MainActivity.class.getDeclaredMethod("showAllToolsHub");
                    hub.setAccessible(true);
                    hub.invoke(activity);

                    var light = com.guard5g.ui.ThemePalette.resolve(activity, GuardPrefs.THEME_LIGHT, false);
                    var dark = com.guard5g.ui.ThemePalette.resolve(activity, GuardPrefs.THEME_DARK, false);
                    assertTrue(com.guard5g.ui.ThemePalette.hasReadableContrast(light.onPrimaryContainer, light.primaryContainer));
                    assertTrue(com.guard5g.ui.ThemePalette.hasReadableContrast(dark.onPrimaryContainer, dark.primaryContainer));
                } catch (ReflectiveOperationException error) { throw new AssertionError(error); }
            });
        }
    }

    @Test
    public void settingsSearchRendersResultsWithoutDuplicateParentCrash() {
        Context context = ApplicationProvider.getApplicationContext();
        GuardPrefs.markOnboardingDone(GuardService.settings(context));
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                try {
                    var tab = MainActivity.class.getDeclaredField("tab"); tab.setAccessible(true);
                    var cat = MainActivity.class.getDeclaredField("settingsCategory"); cat.setAccessible(true);
                    var query = MainActivity.class.getDeclaredField("settingsSearchQuery"); query.setAccessible(true);
                    var render = MainActivity.class.getDeclaredMethod("render"); render.setAccessible(true);
                    tab.setInt(activity, 2);
                    cat.set(activity, "");
                    query.set(activity, "backup");
                    render.invoke(activity);
                    query.set(activity, "zzzz_unmatched");
                    render.invoke(activity);
                    query.set(activity, "");
                    render.invoke(activity);
                } catch (ReflectiveOperationException error) { throw new AssertionError(error); }
            });
        }
    }

    static android.widget.TextView findLabel(android.view.View view, String text) {
        if (view.getVisibility() != android.view.View.VISIBLE) return null;
        if (view instanceof android.widget.TextView label
                && (text.contentEquals(label.getText()) || (label.getHint() != null && text.contentEquals(label.getHint())))) return label;
        if (view instanceof android.view.ViewGroup group) {
            for (int i = 0; i < group.getChildCount(); i++) {
                var match = findLabel(group.getChildAt(i), text);
                if (match != null) return match;
            }
        }
        return null;
    }

    private static android.widget.TextView requireLabel(MainActivity activity, int id) {
        String expected = activity.getString(id);
        var label = findLabel(activity.getWindow().getDecorView(), expected);
        org.junit.Assert.assertNotNull(expected, label);
        return label;
    }

    static void clickLabel(MainActivity activity, int id) {
        android.view.View view = requireLabel(activity, id);
        while (!view.isClickable() && view.getParent() instanceof android.view.View parent) view = parent;
        assertTrue(view.performClick());
    }

    @Test public void calculatorValidatesAndRecomputesRemainingTime() {
        var context = ApplicationProvider.<Context>getApplicationContext();
        GuardPrefs.markOnboardingDone(GuardService.settings(context));
        final androidx.appcompat.app.AlertDialog[] shown = {null};
        try (var scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                var colors = com.guard5g.ui.ThemePalette.resolve(activity, GuardPrefs.THEME_DARK, false);
                shown[0] = com.guard5g.ui.DialogHelper.showDataCalculator(activity, colors.ink, colors.ink, 20);
            });
            androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            scenario.onActivity(activity -> {
                var dialog = shown[0];
                var root = dialog.getWindow().getDecorView();
                var rateLabel = findLabel(root, activity.getString(R.string.calc_bitrate_hint));
                var amountLabel = findLabel(root, activity.getString(R.string.calc_budget_hint));
                android.widget.EditText rate = root.findViewById(rateLabel.getLabelFor());
                android.widget.EditText amount = root.findViewById(amountLabel.getLabelFor());
                var calculate = dialog.getButton(android.content.DialogInterface.BUTTON_POSITIVE);
                assertNotNull(findLabel(root, activity.getString(R.string.streaming_estimate, 2.25)));
                amount.setText("9");
                assertNotNull(findLabel(root, activity.getString(R.string.calculate_to_update)));
                assertTrue(calculate.performClick());
                assertNotNull(findLabel(root, activity.getString(R.string.streaming_estimate_with_remaining, 2.25, 4.0)));
                rate.setText("0");
                calculate.performClick();
                assertNotNull(rate.getError());
                assertNotNull(findLabel(root, activity.getString(R.string.enter_valid_estimate)));
                rate.setText("10");
                amount.setText("1000001");
                calculate.performClick();
                assertNotNull(amount.getError());
                amount.setText("0");
                calculate.performClick();
                assertNotNull(findLabel(root, activity.getString(R.string.streaming_estimate_with_remaining, 4.5, 0.0)));
                amount.setText("");
                calculate.performClick();
                assertNotNull(findLabel(root, activity.getString(R.string.streaming_estimate, 4.5)));
                dialog.dismiss();
            });
        }
    }

    @Test public void searchFieldRoutesReturnsAndClearsAfterRecreation() {
        GuardPrefs.markOnboardingDone(GuardService.settings(ApplicationProvider.getApplicationContext()));
        try (var scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(a -> {
                clickLabel(a, R.string.nav_settings);
                var field = (android.widget.EditText) requireLabel(a, R.string.settings_search_hint);
                field.setText("backup");
                assertEquals("backup", field.getText().toString());
                clickLabel(a, R.string.polish_021);
                requireLabel(a, R.string.polish_021);
                requireLabel(a, R.string.polish_050);
                a.onBackPressed();
                var returned = (android.widget.EditText) requireLabel(a, R.string.settings_search_hint);
                assertEquals("backup", returned.getText().toString());
                returned.setText("zzzz");
                requireLabel(a, R.string.settings_search_empty);
            });
            scenario.recreate();
            scenario.onActivity(a -> {
                var field = (android.widget.EditText) requireLabel(a, R.string.settings_search_hint);
                assertEquals("zzzz", field.getText().toString());
                requireLabel(a, R.string.settings_search_empty);
                clickLabel(a, R.string.action_clear_search);
                assertEquals("", field.getText().toString());
                requireLabel(a, R.string.polish_015);
                field.setText("　 ");
                requireLabel(a, R.string.polish_015);
                field.setText("backup");
                a.onBackPressed();
                assertEquals("", requireLabel(a, R.string.settings_search_hint).getText().toString());
                requireLabel(a, R.string.polish_015);
            });
        }
    }

    private static android.widget.EditText planField(MainActivity a, int id) {
        var caption = requireLabel(a, id);
        var field = (android.widget.EditText) a.findViewById(caption.getLabelFor());
        assertNotNull(field);
        return field;
    }

    @Test public void planEditorSavesAndReopensAllSixTypes() {
        Context context = ApplicationProvider.getApplicationContext();
        org.junit.Assume.assumeTrue("QA emulator only", "com.guard5g.qa".equals(context.getPackageName())
                && android.os.Build.HARDWARE.startsWith("ranchu"));
        var prefs = GuardService.settings(context);
        var before = prefs.getAll();
        int[] names = {R.string.ux_plan_none, R.string.ux_plan_5g, R.string.ux_plan_day,
                R.string.ux_plan_month, R.string.ux_plan_cycle, R.string.ux_plan_free};
        GuardPrefs.markOnboardingDone(prefs);
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(a -> clickLabel(a, R.string.ux_tools));
            for (var type : MobilePlanStore.PlanType.values()) {
                var old = MobilePlanStore.load(prefs);
                boolean daily = type == MobilePlanStore.PlanType.FIXED_DAILY || type == MobilePlanStore.PlanType.UNLIMITED_5G_DAILY;
                boolean cycle = type == MobilePlanStore.PlanType.FIXED_MONTHLY || type == MobilePlanStore.PlanType.CUSTOM_CYCLE;
                scenario.onActivity(a -> {
                    clickLabel(a, R.string.plan_title);
                    if (old.type() != MobilePlanStore.PlanType.NONE) {
                        var select = findLabel(a.getWindow().getDecorView(), a.getString(R.string.plan_type_label,
                                a.getString(names[old.type().ordinal()])));
                        assertNotNull(select);
                        assertTrue(select.performClick());
                    }
                    clickLabel(a, names[type.ordinal()]);
                    for (int field : new int[]{R.string.ux_plan_daily, R.string.ux_plan_total, R.string.ux_plan_validity}) {
                        boolean visible = field == R.string.ux_plan_daily ? daily :
                                field == R.string.ux_plan_total ? cycle : type != MobilePlanStore.PlanType.NONE;
                        assertEquals(visible, findLabel(a.getWindow().getDecorView(), a.getString(field)) != null);
                    }
                    if (daily || cycle) {
                        var amount = planField(a, daily ? R.string.ux_plan_daily : R.string.ux_plan_total);
                        for (String invalid : new String[]{"", "-2", "0", "0.0001", "10000000000000000"}) {
                            amount.setText(invalid);
                            clickLabel(a, R.string.ux_plan_review);
                            assertNotNull(amount.getError());
                            assertEquals(old, MobilePlanStore.load(prefs));
                        }
                        amount.setText(daily ? "2.125" : "50.5");
                    }
                    if (type != MobilePlanStore.PlanType.NONE) {
                        clickLabel(a, R.string.plan_advanced_toggle);
                        planField(a, R.string.ux_plan_name).setText("QA " + type.id);
                        if (cycle) planField(a, R.string.ux_plan_reset).setText("31");
                        if (daily || cycle) planField(a, R.string.ux_plan_warn).setText("99");
                    }
                });
                scenario.recreate();
                scenario.onActivity(a -> {
                    if (type != MobilePlanStore.PlanType.NONE)
                        assertEquals("QA " + type.id, planField(a, R.string.ux_plan_name).getText().toString());
                    clickLabel(a, R.string.ux_plan_review);
                    requireLabel(a, R.string.polish_055);
                    assertEquals(old, MobilePlanStore.load(prefs));
                    clickLabel(a, R.string.ux_plan_edit);
                    clickLabel(a, R.string.ux_plan_review);
                    clickLabel(a, R.string.polish_055);
                    requireLabel(a, R.string.all_tools_everyday);
                    var saved = MobilePlanStore.load(prefs);
                    assertEquals(type, saved.type());
                    assertEquals(daily ? 2125 : old.dailyAllowanceMb(), saved.dailyAllowanceMb());
                    assertEquals(cycle ? 50500 : old.cycleAllowanceMb(), saved.cycleAllowanceMb());
                    assertEquals(old.subscriptionId(), saved.subscriptionId());
                    assertEquals(old.startEpochDay(), saved.startEpochDay());
                    if (daily || cycle) assertEquals(99, saved.warnPercent());
                    if (cycle) assertEquals(31, saved.resetDay());
                    clickLabel(a, R.string.plan_title);
                    assertNotNull(findLabel(a.getWindow().getDecorView(),
                            a.getString(R.string.plan_type_label, a.getString(names[type.ordinal()]))));
                    if (daily || cycle) {
                        var amount = planField(a, daily ? R.string.ux_plan_daily : R.string.ux_plan_total);
                        assertEquals(daily ? "2.125" : "50.5", amount.getText().toString());
                        amount.setText("123");
                    }
                    clickLabel(a, R.string.action_cancel);
                    assertEquals(saved, MobilePlanStore.load(prefs));
                });
            }
        } finally {
            var edit = prefs.edit();
            for (String key : List.of(GuardPrefs.KEY_PLAN_TYPE, GuardPrefs.KEY_PLAN_NAME,
                    GuardPrefs.KEY_BUDGET_DAILY_MB, GuardPrefs.KEY_BUDGET_MONTHLY_MB, GuardPrefs.KEY_PLAN_VALIDITY_DAYS,
                    GuardPrefs.KEY_PLAN_START_EPOCH_DAY, GuardPrefs.KEY_RESET_DAY, GuardPrefs.KEY_PLAN_RESET_HOUR,
                    GuardPrefs.KEY_PLAN_WARN_PERCENT, GuardPrefs.KEY_PLAN_SUBSCRIPTION_ID, GuardPrefs.KEY_PLAN_NOTES,
                    GuardPrefs.KEY_ONBOARDING_DONE)) {
                Object value = before.get(key);
                if (value == null) edit.remove(key);
                else if (value instanceof String str) edit.putString(key, str);
                else if (value instanceof Long l) edit.putLong(key, l);
                else if (value instanceof Integer n) edit.putInt(key, n);
                else if (value instanceof Boolean b) edit.putBoolean(key, b);
            }
            edit.apply();
        }
    }

    @Test public void internalHelpLinksReturnToExpandedAnswers() {
        Context context = ApplicationProvider.getApplicationContext();
        GuardPrefs.markOnboardingDone(GuardService.settings(context));
        int[][] links = {
            {R.string.help_why_monitoring_title, R.string.polish_015, R.string.ux_guide},
            {R.string.help_why_usage_title, R.string.polish_019, R.string.plan_title},
            {R.string.help_why_speed_title, R.string.speedtest_title, R.string.ux_speed_mode},
            {R.string.help_why_signal_title, R.string.ux_signals, R.string.ux_signals}
        };
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(a -> {
                clickLabel(a, R.string.ux_help);
                for (int[] link : links) {
                    clickLabel(a, link[0]);
                    clickLabel(a, link[1]);
                    requireLabel(a, link[2]);
                    org.junit.Assert.assertNull(findLabel(a.getWindow().getDecorView(), a.getString(R.string.ux_help_search)));
                    clickLabel(a, R.string.ux_back);
                    requireLabel(a, R.string.ux_help_search);
                    requireLabel(a, link[1]);
                    clickLabel(a, link[0]);
                }
            });
        }
    }

    @Test public void offlineHelpTopicsSearchLinkAndReturn() {
        Context context = ApplicationProvider.getApplicationContext();
        GuardPrefs.markOnboardingDone(GuardService.settings(context));
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(a -> {
                clickLabel(a, R.string.ux_help);
                var unique = new java.util.HashSet<String>();
                for (var topic : com.guard5g.ui.HelpTopicRegistry.all()) {
                    clickLabel(a, switch (topic.category()) {
                        case FEATURE_WHY -> R.string.help_tab_why;
                        case GLOSSARY -> R.string.help_tab_glossary;
                        case TROUBLESHOOTING -> R.string.help_tab_troubleshoot;
                    });
                    assertTrue(unique.add(a.getString(topic.bodyRes())));
                    clickLabel(a, topic.titleRes());
                    requireLabel(a, topic.bodyRes());
                    clickLabel(a, topic.titleRes());
                    org.junit.Assert.assertNull(findLabel(a.getWindow().getDecorView(), a.getString(topic.bodyRes())));
                }
                assertEquals(17, unique.size());
                var search = (android.widget.EditText) requireLabel(a, R.string.ux_help_search);
                search.setText("zzzz");
                requireLabel(a, R.string.ux_help_empty);
                search.setText("　BACKUP　");
                clickLabel(a, R.string.help_why_backup_title);
                requireLabel(a, R.string.help_why_backup_body);
                clickLabel(a, R.string.polish_021);
                requireLabel(a, R.string.ux_back);
                clickLabel(a, R.string.ux_back);
                assertEquals("　BACKUP　", requireLabel(a, R.string.ux_help_search).getText().toString());
                requireLabel(a, R.string.help_why_backup_body);
            });
            scenario.recreate();
            scenario.onActivity(a -> {
                requireLabel(a, R.string.help_why_backup_body);
                assertEquals("　BACKUP　", requireLabel(a, R.string.ux_help_search).getText().toString());
                clickLabel(a, R.string.ux_back);
                requireLabel(a, R.string.ux_tools);
            });
        }
    }

    @Test public void localizedDestinationsAndReturns() {
        Context context = ApplicationProvider.getApplicationContext();
        org.junit.Assume.assumeTrue(android.os.Build.VERSION.SDK_INT >= 33
                && context.getPackageName().endsWith(".qa")
                && android.os.Build.HARDWARE.startsWith("ranchu"));
        var locales = context.getSystemService(android.app.LocaleManager.class);
        var original = locales.getApplicationLocales();
        var prefs = GuardService.settings(context);
        boolean first = GuardPrefs.shouldShowOnboarding(prefs);
        String originalPlan = prefs.getString(GuardPrefs.KEY_PLAN_TYPE, null);
        GuardPrefs.markOnboardingDone(prefs);
        prefs.edit().putString(GuardPrefs.KEY_PLAN_TYPE, com.guard5g.budget.MobilePlanStore.PlanType.NONE.id).commit();
        try {
            for (String language : new String[]{"en", "ta", "hi"}) {
                locales.setApplicationLocales(android.os.LocaleList.forLanguageTags(language));
                try (var scenario = ActivityScenario.launch(MainActivity.class)) {
                    scenario.onActivity(a -> {
                        assertEquals(language, a.getResources().getConfiguration().getLocales().get(0).getLanguage());
                        requireLabel(a, R.string.nav_home);
                        requireLabel(a, R.string.nav_activity);
                        clickLabel(a, R.string.ux_tools);
                        clickLabel(a, R.string.plan_title);
                        for (int id : new int[]{R.string.ux_plan_none, R.string.ux_plan_5g, R.string.ux_plan_day,
                                R.string.ux_plan_month, R.string.ux_plan_cycle, R.string.ux_plan_free}) requireLabel(a, id);
                        a.onBackPressed();
                        requireLabel(a, R.string.all_tools_advanced);
                        clickLabel(a, R.string.tool_speed_title);
                        requireLabel(a, R.string.ux_speed_history);
                        a.onBackPressed();
                        requireLabel(a, R.string.all_tools_everyday);
                        a.onBackPressed();
                        clickLabel(a, R.string.nav_settings);
                        for (int[] pair : new int[][]{
                                {R.string.polish_015, R.string.ux_setting_signal},
                                {R.string.polish_016, R.string.ux_setting_recover},
                                {R.string.polish_017, R.string.ux_profile_custom},
                                {R.string.polish_018, R.string.ux_setting_quiet},
                                {R.string.polish_019, R.string.ux_setting_budgets},
                                {R.string.polish_020, R.string.ux_setting_dynamic},
                                {R.string.polish_021, R.string.ux_setting_restore},
                                {R.string.cat_help_explanations, R.string.ux_help_search}}) {
                            clickLabel(a, pair[0]);
                            requireLabel(a, pair[1]);
                            a.onBackPressed();
                            requireLabel(a, R.string.settings_search_hint);
                        }
                        clickLabel(a, R.string.polish_022);
                        requireLabel(a, R.string.ux_notes_title);
                        requireLabel(a, R.string.ux_update_check);
                        clickLabel(a, R.string.ux_about_app);
                        requireLabel(a, R.string.ux_privacy_doc);
                        requireLabel(a, R.string.ux_terms_doc);
                        requireLabel(a, R.string.ux_notices);
                        a.onBackPressed();
                        requireLabel(a, R.string.ux_about_app);
                        a.onBackPressed();
                        requireLabel(a, R.string.settings_search_hint);
                        clickLabel(a, R.string.nav_home);
                        requireLabel(a, R.string.ux_tools);
                    });
                }
            }
        } finally {
            locales.setApplicationLocales(original);
            if (originalPlan == null) prefs.edit().remove(GuardPrefs.KEY_PLAN_TYPE).commit();
            else prefs.edit().putString(GuardPrefs.KEY_PLAN_TYPE, originalPlan).commit();
            if (first) prefs.edit().remove(GuardPrefs.KEY_ONBOARDING_DONE).commit();
        }
    }

    @Test public void fullAndSettingsBackupRoundTripThroughPrivateUris() throws Exception {
        Context context = ApplicationProvider.getApplicationContext();
        org.junit.Assume.assumeTrue("Controlled QA emulator only",
                context.getPackageName().equals("com.guard5g.qa") && android.os.Build.HARDWARE.startsWith("ranchu"));
        var prefs = GuardService.settings(context);
        var prior = prefs.getAll();
        var db = History.get(context);
        String marker = "QA backup fixture";
        var fixture = new History.Entry(System.currentTimeMillis(), marker, null, null,
                "user_action", null, null, null, "QA", null);
        db.restoreFullV3(List.of(fixture), List.of(), List.of(), List.of(), List.of(), List.of(), null, false);
        try {
            assertTrue(prefs.edit().putInt("dropSeconds", 15).commit());
            var snapshot = BackupController.captureSnapshot(context, "1.0.1");
            var full = android.net.Uri.fromFile(java.io.File.createTempFile("full-", ".txt", context.getCacheDir()));
            var settings = android.net.Uri.fromFile(java.io.File.createTempFile("settings-", ".txt", context.getCacheDir()));
            assertEquals("Backup saved", BackupController.exportToUri(context, "1.0.1", full, false));
            assertEquals("Settings backup saved", BackupController.exportToUri(context, "1.0.1", settings, true));
            var all = BackupController.readAndValidateUri(context, full);
            var limited = BackupController.readAndValidateUri(context, settings);
            assertEquals(BackupManager.CURRENT_SCHEMA, all.schemaVersion());
            assertEquals(snapshot.events().size(), all.events().size());
            assertTrue(all.events().stream().anyMatch(row -> marker.equals(row.title())));
            assertEquals(snapshot.observations().size(), all.observations().size());
            assertEquals(snapshot.speedTests().size(), all.speedTests().size());
            assertEquals(snapshot.signalSamples().size(), all.signalSamples().size());
            assertEquals("15", all.preferences().get("I:dropSeconds"));
            assertEquals("15", limited.preferences().get("I:dropSeconds"));
            assertEquals(snapshot.appBudgetsRaw(), limited.appBudgetsRaw());
            assertTrue(BackupManager.preview(limited).settingsOnly());
            assertTrue(limited.simLabels().isEmpty());
            assertTrue(limited.events().isEmpty() && limited.observations().isEmpty() && limited.gaps().isEmpty()
                    && limited.signalSamples().isEmpty() && limited.speedTests().isEmpty());
            assertEquals(snapshot.events().size(), db.allEventsForBackup().size());
        } finally {
            var reset = prefs.edit();
            for (String key : List.of("dropSeconds", GuardPrefs.KEY_LAST_BACKUP_AT)) {
                Object value = prior.get(key);
                if (value instanceof Integer i) reset.putInt(key, i);
                else if (value instanceof Long l) reset.putLong(key, l);
                else reset.remove(key);
            }
            assertTrue(reset.commit());
        }
    }
}
