package com.guard5g.monitoring;

import static org.junit.Assert.*;

import com.guard5g.ActivityData;
import com.guard5g.ConnectionCheck;
import com.guard5g.History;
import com.guard5g.analytics.StabilityAnalytics;
import com.guard5g.budget.MobilePlanStore;
import com.guard5g.net.NetworkIntelligence;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.Test;

public final class IntelligenceMonitoringTest {

    @Test
    public void reliabilityAndRecommendationsCategorizeInterruptions() {
        var summary = new ActivityData.Summary(Map.of("5G", 3_000_000L, "4G", 600_000L), 3_600_000L, 900_000L);
        var entries = List.of(
                new History.Entry(1000L, "Monitoring stopped", null, null, "monitoring", null, null, null, "app", null),
                new History.Entry(2000L, "Monitoring paused after reboot", null, null, "monitoring_gap", null, null, null, "boot_receiver", null),
                new History.Entry(3000L, "Unexpected interruption 1", null, null, "monitoring_gap", null, null, null, "system", null),
                new History.Entry(4000L, "Unexpected interruption 2", null, null, "monitoring_gap", null, null, null, "system", null)
        );
        var rel = MonitoringReliability.summarize(summary, entries, 7_200_000L);
        assertEquals(50.0, rel.coveragePercent(), 0.01);
        assertEquals(1, rel.userStops());
        assertEquals(1, rel.rebootsOrUpdates());
        assertEquals(2, rel.unknownInterruptions());

        var report = new StabilityAnalytics.Report(3_600_000L, 3_600_000L, 3_600_000L, 0L, 100.0, 83.3, 83.3, 16.7,
                5, 5.0, 8_000L, 4_000L, 12_000L, 1_500_000L, 5, 0, 14);
        var plan = new MobilePlanStore.PlanConfig(MobilePlanStore.PlanType.UNLIMITED_5G_DAILY,
                "Plan A", 0L, 0L, 28, 20000L, 1, 0, 80, -1, "");
        var recs = AdaptiveRecommendations.evaluate(report, rel, plan, 5);
        assertEquals(3, recs.size());
    }

    @Test
    public void mobilePlanEvaluatesRemainingDaysAndBalances() {
        var today = LocalDate.of(2026, 12, 11);
        var cfg = new MobilePlanStore.PlanConfig(MobilePlanStore.PlanType.UNLIMITED_5G_DAILY,
                "Unlimited 5G 2GB/day", 2000L, 56000L, 28, today.minusDays(8).toEpochDay(), 1, 0, 80, 1, "5G bonus");
        var progress = MobilePlanStore.evaluate(cfg, 500_000_000L, 12_000_000_000L, 125_000_000L, today);
        assertEquals(20L, progress.remainingDays());
        assertEquals(Long.valueOf(1_500_000_000L), progress.estimatedRemainingDailyBytes());
        assertEquals(Long.valueOf(44_000_000_000L), progress.estimatedRemainingCycleBytes());
        assertEquals(125_000_000L, progress.estimatedFallbackBytes());
    }

    @Test
    public void networkIntelligenceAndConnectionCheckHandleEdgeStates() {
        var wifiVpn = NetworkIntelligence.classify(true, true, false, false, true, true, true, false, false,
                true, true, true, "Active (dns.example)");
        assertEquals("Wi-Fi (via VPN)", wifiVpn.activeTransport());
        assertTrue(wifiVpn.vpnDetected());
        assertFalse(wifiVpn.captivePortal());

        var captive = NetworkIntelligence.classify(true, true, false, false, false, true, false, true, true,
                true, false, false, "Off");
        assertTrue(captive.captivePortal());
        assertFalse(captive.validated());

        var offline = new ConnectionCheck().runDetailed(null);
        assertEquals(ConnectionCheck.Category.NO_ACTIVE_NETWORK, offline.category());
    }
}
