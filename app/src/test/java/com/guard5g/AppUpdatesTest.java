package com.guard5g;

import org.junit.Test;
import static org.junit.Assert.*;

public class AppUpdatesTest {
    @Test public void comparesNumericVersionsAcrossComponents() {
        assertTrue(AppUpdates.newer("v0.10.0", "0.9.9"));
        assertTrue(AppUpdates.newer("1.0.0", "0.99.99"));
        assertFalse(AppUpdates.newer("v0.4.9", "0.5.0"));
        assertFalse(AppUpdates.newer("v0.5.0", "0.5.0"));
    }

    @Test public void rejectsNonStableOrMalformedVersions() {
        assertFalse(AppUpdates.newer("v1.0.0-rc1", "0.5.0"));
        assertFalse(AppUpdates.newer("0.6.0.0", "0.5.0"));
        assertFalse(AppUpdates.newer("v1.0.", "0.5.0"));
    }
}
