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
            scenario.onActivity(activity -> { assertTrue(shown[0]); created[0].dismiss(); });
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
}
