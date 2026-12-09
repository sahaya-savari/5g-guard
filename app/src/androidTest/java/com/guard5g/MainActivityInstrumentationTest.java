package com.guard5g;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.guard5g.preferences.GuardPrefs;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public final class MainActivityInstrumentationTest {
    @Test
    public void launchesMainActivityAndPersistsPreferencesAndDatabase() {
        Context context = ApplicationProvider.getApplicationContext();
        GuardPrefs.markOnboardingDone(GuardService.settings(context));

        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                assertNotNull(activity);
                assertNotNull(activity.getWindow());
                assertEquals("com.guard5g", activity.getPackageName());
            });
        }

        var prefs = GuardService.settings(context);
        prefs.edit().putInt(GuardPrefs.KEY_THEME_MODE, GuardPrefs.THEME_DARK).commit();
        assertEquals(GuardPrefs.THEME_DARK, prefs.getInt(GuardPrefs.KEY_THEME_MODE, GuardPrefs.THEME_SYSTEM));

        History history = History.get(context);
        long id = history.add(System.currentTimeMillis(), "Instrumentation test event", null);
        assertTrue(id > 0);
        assertTrue(History.databaseSizeBytes(context) > 0);
        history.clear();
    }
}
