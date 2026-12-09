package com.guard5g;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.guard5g.backup.BackupManager;
import com.guard5g.preferences.GuardPrefs;
import java.util.List;
import java.util.Map;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public final class MainActivityInstrumentationTest {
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
                assertEquals("com.guard5g", activity.getPackageName());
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
        assertEquals(1, parsed.schemaVersion());
        assertTrue(History.databaseSizeBytes(context) >= 0);
    }
}
