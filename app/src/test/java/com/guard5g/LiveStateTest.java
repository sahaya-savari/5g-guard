package com.guard5g;

import com.guard5g.analytics.SignalAnalytics;
import com.guard5g.analytics.SignalQualityEvaluator;
import com.guard5g.monitoring.AdaptiveRecommendations;
import com.guard5g.monitoring.MonitoringReliability;
import java.util.List;
import org.junit.Test;

import static com.guard5g.NetworkSnapshot.MeasurementSource.*;
import static org.junit.Assert.*;

public class LiveStateTest {
    private History.Entry event(long time, String title, String type, String source) {
        return new History.Entry(time, title, null, null, type, null, null, null, source, null);
    }

    @Test public void onlyNewUnexplainedGapsRenewBatterySuggestions() {
        var older = event(10, "Monitoring gap detected", "monitoring_gap", "observation_delay");
        var newer = event(20, "Monitoring gap detected", "monitoring_gap", "observation_delay");
        var list = List.of(newer, event(30, "Phone rebooted; monitoring stopped", "monitoring_gap", "boot_receiver"),
                event(40, "Monitoring stopped", "monitoring", null),
                event(50, "Phone permission revoked", "monitoring_gap", "permission_revoked"),
                event(60, "Clock adjusted", "clock_adjustment", "observation_clock"), older);
        var summary = MonitoringReliability.summarize(null, list, 100);
        assertEquals(6, summary.totalInterruptions());
        assertEquals(1, summary.userStops());
        assertEquals(1, summary.rebootsOrUpdates());
        assertEquals(1, summary.permissionRevocations());
        assertEquals(1, summary.clockAdjustments());
        assertEquals(2, summary.unknownInterruptions());
        var recs = AdaptiveRecommendations.evaluate(null, summary, null, 5);
        var first = AdaptiveRecommendations.identify(recs, list, 1).get(0);
        assertEquals("ack.check_battery_restrictions", first.key());
        assertEquals(20, first.identity());
        var updated = new java.util.ArrayList<>(list);
        updated.add(event(70, "Gap", "monitoring_gap", "observation_delay"));
        assertEquals(70, AdaptiveRecommendations.identify(recs, updated, 1).get(0).identity());
    }

    private NetworkSnapshot sample(int sim, NetworkSnapshot.MeasurementSource source, long elapsed) {
        return new NetworkSnapshot(sim, "QA", "5G", -93, -12, 16, 3, source, false,
                1_000_000L, elapsed, elapsed, elapsed, elapsed, true);
    }

    @Test public void onlyNewCallbacksContributeToTheActiveSourceAndSim() {
        var series = new SignalAnalytics.LiveSeries();
        var sample = sample(1, NR_SS, 1000);
        assertTrue(series.accept(sample, 1100, 9900));
        assertEquals(9800, series.samples().get(0).time());
        assertFalse(series.accept(sample, 1200, 10000));
        assertTrue(series.accept(sample(1, NR_SS, 1500), 1600, 10400));
        assertEquals(2, series.samples().size());
        assertTrue(series.accept(sample(1, NR_CSI, 1600), 1700, 10500));
        assertEquals(1, series.samples().size());
        assertTrue(series.accept(sample(2, NR_CSI, 1600), 1800, 10600));
        assertEquals(Integer.valueOf(2), series.samples().get(0).subscriptionId());
        assertTrue(series.accept(sample(2, LTE, 1800), 1900, 10700));
        assertEquals(1, series.samples().size());
        assertEquals("LTE", series.samples().get(0).source());
        for (int n = 0; n < 50; n++) series.accept(sample(2, LTE, 2000+n), 2000+n, 12000+n);
        assertEquals(30, series.samples().size());
        assertTrue(series.accept(sample(2, LTE, 2050), 2050, 8000));
        assertEquals(1, series.samples().size());
    }

    @Test public void staleMissingOrFutureSamplesCannotAppearCurrent() {
        var series = new SignalAnalytics.LiveSeries();
        var snap = sample(1, NR_SS, 1000);
        assertTrue(series.accept(snap, 121000, 145000));
        assertTrue(series.accept(snap, 121001, 145001));
        assertTrue(series.samples().isEmpty());
        assertEquals(SignalQualityEvaluator.Quality.STALE,
                SignalQualityEvaluator.evaluate(snap, 121001, 120000).quality());
        for (long time : new long[]{0, 1001}) {
            var invalid = sample(1, NR_SS, time);
            assertFalse(series.accept(invalid, 1000, 1000));
            assertEquals(SignalQualityEvaluator.Quality.UNAVAILABLE,
                    SignalQualityEvaluator.evaluate(invalid, 1000, 120000).quality());
        }
    }
}
