package com.guard5g.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public final class NetworkModeGuideTest {
    @Test public void definesExactTestingDialerCodeAndVerifiedSponsorLink() {
        assertEquals("*#*#4636#*#*", NetworkModeGuide.DIALER_CODE);
        assertTrue(AboutAndHelp.SPONSORS_ACTIVE);
        assertEquals("https://github.com/sponsors/sahaya-savari", AboutAndHelp.SPONSORS_URL);
    }
}
