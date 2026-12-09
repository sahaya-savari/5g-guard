package com.guard5g;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.guard5g.analytics.StabilityAnalytics;
import com.guard5g.backup.BackupManager;
import com.guard5g.budget.AppBudgetStore;
import com.guard5g.speedtest.LibreSpeedHttpEngine;
import com.guard5g.ui.Charts;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Map;
import org.junit.Test;

public final class EdgeCaseRegressionTest {
    @Test public void policyHandlesOscillationOutageResolutionAndMidnightQuietHours() {
        Policy p = new Policy();
        // Rapid 5G <-> 4G oscillation shorter than drop delay never triggers incident
        assertNull(p.update("5G", true, 0L, 5000L, 10000L));
        assertNull(p.update("5G", true, 10000L, 5000L, 10000L));
        p.changedRadio();
        assertNull(p.update("4G", true, 11000L, 5000L, 10000L));
        assertNull(p.update("4G", true, 14000L, 5000L, 10000L));
        p.changedRadio();
        assertNull(p.update("5G", true, 15000L, 5000L, 10000L));
        assertFalse(p.hasOpenIncident());

        // Outage resolved before deferred quiet alert does not fire
        assertFalse(Policy.deferredOutageDue(true, false, true, true, false));
        // Quiet hours crossing midnight
        assertTrue(Policy.isQuiet(23 * 60 + 30, 22 * 60, 7 * 60));
        assertTrue(Policy.isQuiet(2 * 60, 22 * 60, 7 * 60));
        assertFalse(Policy.isQuiet(12 * 60, 22 * 60, 7 * 60));
    }

    @Test public void usageHandlesLeapYearAndDay31BillingBoundariesAndThresholds() {
        var leapFeb = ZonedDateTime.of(2024, 2, 29, 10, 0, 0, 0, ZoneOffset.UTC);
        var start = Usage.periodStart(leapFeb, 31);
        assertEquals(2024, start.getYear());
        assertEquals(2, start.getMonthValue());
        assertEquals(29, start.getDayOfMonth());

        var mar15 = ZonedDateTime.of(2026, 3, 15, 10, 0, 0, 0, ZoneOffset.UTC);
        var startMar = Usage.periodStart(mar15, 31);
        assertEquals(2026, startMar.getYear());
        assertEquals(2, startMar.getMonthValue());
        assertEquals(28, startMar.getDayOfMonth());

        assertEquals(0, AppBudgetStore.threshold(0L, 0L, 80));
        assertEquals(0, AppBudgetStore.threshold(-100L, 100L, 80));
        assertEquals(80, AppBudgetStore.threshold(80_000_000L, 100L, 80));
        assertEquals(100, AppBudgetStore.threshold(100_000_000L, 100L, 80));
        assertEquals(100, AppBudgetStore.threshold(250_000_000L, 100L, 80));
    }

    @Test public void backupRejectsOversizedTruncatedAndFutureSchemas() {
        String huge = "5GGUARD-BACKUP-V1|1|Mi4wLjA=|0\n" + "A".repeat(BackupManager.MAX_BACKUP_BYTES + 10);
        assertThrows(IllegalArgumentException.class, () -> BackupManager.parse(huge));
        assertThrows(IllegalArgumentException.class, () -> BackupManager.parse("5GGUARD-BACKUP-V1|1"));
        assertThrows(IllegalArgumentException.class, () -> BackupManager.parse("5GGUARD-BACKUP-V1|99|Mi4wLjA=|0\n"));
    }

    @Test public void speedTestAndVisualizationsHandleEmptyAndDegenerateInputs() {
        assertEquals(-1.0, LibreSpeedHttpEngine.computeJitterMs(List.of()), 0.001);
        assertEquals(-1.0, LibreSpeedHttpEngine.computeJitterMs(List.of(15.0)), 0.001);
        assertThrows(IllegalArgumentException.class, () -> LibreSpeedHttpEngine.normalizeAndValidateServerUrl("ftp://bad.test"));

        var emptyAnalytics = StabilityAnalytics.compute(
                new ActivityData.Summary(Map.of(), 0L, 0L), List.of(), List.of(), 0L, 1000L, ZoneOffset.UTC);
        assertFalse(Double.isNaN(emptyAnalytics.fiveGSharePercent()));
        assertFalse(Double.isNaN(emptyAnalytics.mobileFiveGSharePercent()));
        assertEquals("No budget set", Charts.formatBudgetStatus(5000L, 0L));
    }

    @Test public void usageShareDenominatorAndSemanticColorsAreConsistent() {
        // 1.09 GB out of 2.40 GB listed subtotal = ~45.4%, zero/negative denominator -> 0.0
        assertEquals(45.416, com.guard5g.usage.AppUsageRepository.sharePercent(1_090_000_000L, 2_400_000_000L), 0.01);
        assertEquals(0.0, com.guard5g.usage.AppUsageRepository.sharePercent(1_000L, 0L), 0.001);
        assertEquals(0.0, com.guard5g.usage.AppUsageRepository.sharePercent(0L, 1_000L), 0.001);

        // Semantic colors must be distinct across 5G, 4G, Other cellular, Wi-Fi, Offline, Unknown and wrap safely
        assertTrue(Charts.semanticColor(0, false) != Charts.semanticColor(1, false));
        assertTrue(Charts.semanticColor(0, true) != Charts.semanticColor(1, true));
        assertEquals(Charts.semanticColor(0, true), Charts.semanticColor(6, true));
        assertEquals(Charts.semanticColor(5, false), Charts.semanticColor(-1, false));
    }
}
