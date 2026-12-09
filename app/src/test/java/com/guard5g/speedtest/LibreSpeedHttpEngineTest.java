package com.guard5g.speedtest;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import java.util.List;
import org.junit.Test;

public final class LibreSpeedHttpEngineTest {
    @Test public void validatesHttpsUrlsAndComputesMbpsAndJitter() {
        assertEquals("https://speed.example.com/", LibreSpeedHttpEngine.normalizeAndValidateServerUrl("https://speed.example.com"));
        assertEquals("https://speed.example.com/librespeed/", LibreSpeedHttpEngine.normalizeAndValidateServerUrl("https://speed.example.com/librespeed/"));
        assertThrows(IllegalArgumentException.class, () -> LibreSpeedHttpEngine.normalizeAndValidateServerUrl("http://speed.example.com"));
        assertThrows(IllegalArgumentException.class, () -> LibreSpeedHttpEngine.normalizeAndValidateServerUrl(""));

        assertEquals(80.0, LibreSpeedHttpEngine.computeMbps(10_000_000L, 1000L), 0.01);
        assertEquals(0.0, LibreSpeedHttpEngine.computeMbps(0L, 1000L), 0.01);
        assertEquals(3.0, LibreSpeedHttpEngine.computeJitterMs(List.of(10.0, 14.0, 12.0)), 0.01);
    }
}
