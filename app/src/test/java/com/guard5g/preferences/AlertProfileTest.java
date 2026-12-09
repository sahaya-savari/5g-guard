package com.guard5g.preferences;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public final class AlertProfileTest {
    @Test public void exposesPresetsWithDistinctTimings() {
        assertEquals(3, AlertProfile.presets().length);
        assertEquals(3, AlertProfile.SENSITIVE.dropSeconds());
        assertEquals(5, AlertProfile.BALANCED.dropSeconds());
        assertEquals(15, AlertProfile.MINIMAL.dropSeconds());
        assertEquals(AlertProfile.SENSITIVE, AlertProfile.byId(GuardPrefs.PROFILE_SENSITIVE));
        assertEquals(AlertProfile.MINIMAL, AlertProfile.byId(GuardPrefs.PROFILE_MINIMAL));
        assertEquals(AlertProfile.BALANCED, AlertProfile.byId("unknown"));
    }
}
