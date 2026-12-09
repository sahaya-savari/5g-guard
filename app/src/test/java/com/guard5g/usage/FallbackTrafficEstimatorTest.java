package com.guard5g.usage;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public final class FallbackTrafficEstimatorTest {
    @Test public void tracksValidatedMobileTrafficAndInvalidatesOnResetOrUnsupported() {
        var est = new FallbackTrafficEstimator();
        est.start(1000L, 500L);
        est.sample(2000L, 1000L, true);
        est.sample(5000L, 2000L, false); // Wi-Fi/other; ignored
        est.sample(5500L, 2500L, true);
        assertEquals(2500L, est.finishAndReset());

        est.start(-1L, 100L);
        assertEquals(-1L, est.finishAndReset());

        est.start(5000L, 1000L);
        est.sample(100L, 100L, true); // Reboot/reset
        assertEquals(-1L, est.finishAndReset());
    }
}
