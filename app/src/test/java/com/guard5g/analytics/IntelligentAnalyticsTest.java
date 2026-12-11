package com.guard5g.analytics;

import static org.junit.Assert.*;

import com.guard5g.NetworkSnapshot;
import com.guard5g.usage.AppUsageRepository;
import java.util.List;
import org.junit.Test;

public final class IntelligentAnalyticsTest {

    @Test
    public void signalQualityEvaluatorCoversAllStatesAndDisagreement() {
        var unavail = SignalQualityEvaluator.evaluateValues(
                NetworkSnapshot.UNAVAILABLE, NetworkSnapshot.UNAVAILABLE, NetworkSnapshot.UNAVAILABLE, -1,
                NetworkSnapshot.MeasurementSource.UNAVAILABLE, "Offline");
        assertEquals(SignalQualityEvaluator.Quality.UNAVAILABLE, unavail.quality());

        var strongNr = SignalQualityEvaluator.evaluateValues(
                -80, -8, 22, 4, NetworkSnapshot.MeasurementSource.NR_SS, "5G SA reported");
        assertEquals(SignalQualityEvaluator.Quality.STRONG, strongNr.quality());
        assertFalse(strongNr.metricsDisagree());

        var strongPowerNoisy = SignalQualityEvaluator.evaluateValues(
                -82, -19, -2, -1, NetworkSnapshot.MeasurementSource.NR_CSI, "5G NSA");
        assertTrue(strongPowerNoisy.metricsDisagree());
        assertTrue(strongPowerNoisy.detailNote().contains("interference"));

        var staleSnap = new NetworkSnapshot(1, "Carrier", "5G SA reported",
                -85, -9, 15, false, 1000L, 10_000L, 10_000L, 10_000L, 10_000L, true);
        var staleEval = SignalQualityEvaluator.evaluate(staleSnap, 300_000L, 120_000L);
        assertEquals(SignalQualityEvaluator.Quality.STALE, staleEval.quality());
    }

    @Test
    public void signalAnalyticsSeparatesTechAndSplitsOnGaps() {
        List<SignalAnalytics.Sample> samples = List.of(
                new SignalAnalytics.Sample(1000L, "5G NR", "NR-SS", -85, -9, 18, 4, 0L, 1),
                new SignalAnalytics.Sample(60_000L, "5G NR", "NR-SS", -95, -11, 12, 3, 0L, 1),
                new SignalAnalytics.Sample(120_000L, "4G LTE", "LTE", -105, -13, 6, 2, 0L, 1),
                new SignalAnalytics.Sample(900_000L, "5G NR", "NR-SS", -102, -12, 10, 3, 0L, 1),
                new SignalAnalytics.Sample(960_000L, "5G NR", "NR-SS", NetworkSnapshot.UNAVAILABLE, -12, 8, 2, 0L, 1)
        );
        List<SignalAnalytics.Sample> nrOnly = SignalAnalytics.filterByTech(samples, "5G NR");
        assertEquals(4, nrOnly.size());

        var stats = SignalAnalytics.summarize(nrOnly, SignalAnalytics.Metric.RSRP, 0L, 1_000_000L, 10 * 60_000L);
        assertEquals(3, stats.sampleCount());
        assertEquals(Integer.valueOf(-102), stats.min());
        assertEquals(-95.0, stats.median(), 0.01);
        assertEquals(Integer.valueOf(-85), stats.max());
        assertEquals(1, stats.gapCount());

        var segments = SignalAnalytics.splitSegments(nrOnly, SignalAnalytics.Metric.RSRP, 10 * 60_000L, 50);
        assertEquals(2, segments.size());
        assertEquals(2, segments.get(0).size());
        assertEquals(1, segments.get(1).size());
    }

    @Test
    public void periodComparisonHandlesZeroBaselineAndCoverageMismatch() {
        var cur = new PeriodComparisonAnalytics.PeriodSnapshot("Today", 80.0, 75.0, 2, 30_000L, 3_600_000L, 500_000L, 1_000_000L);
        var prevZero = new PeriodComparisonAnalytics.PeriodSnapshot("Yesterday", 10.0, 50.0, 0, 0L, 1_800_000L, 0L, null);
        var cmp = PeriodComparisonAnalytics.compare(cur, prevZero);
        assertEquals(25.0, cmp.fiveGShareDiffPp(), 0.01);
        assertNull(cmp.mobilePercentChange());
        assertNull(cmp.wifiBytesDiff());
        assertTrue(cmp.insufficientData());
        assertTrue(cmp.unequalCoverage());
    }

    @Test
    public void forecastEngineAndUsageInsightsDetectRiskAndInsufficientHistory() {
        var insufficient = DataForecastEngine.compute(List.of(100_000_000L), 100_000_000L, 2000L, 1, 28);
        assertFalse(insufficient.sufficientHistory());

        var forecast = DataForecastEngine.compute(
                List.of(1_000_000_000L, 1_200_000_000L, 1_100_000_000L),
                5_000_000_000L, 10_000L, 5, 28);
        assertTrue(forecast.sufficientHistory());
        assertTrue(forecast.likelyToExceed());
        assertTrue(forecast.suggestedDailyBytes() > 0L);

        var apps = List.of(
                new AppUsageRepository.AppEntry(10001, "Video App", "com.video.app", false, false, 1,
                        2_000_000_000L, 100_000_000L, 0L, 0L, 2_100_000_000L, 0L),
                new AppUsageRepository.AppEntry(10002, "Chat App", "com.chat.app", false, false, 1,
                        50_000_000L, 10_000_000L, 0L, 0L, 60_000_000L, 0L)
        );
        var insights = UsageInsightsEngine.evaluate(
                List.of(100_000_000L, 120_000_000L, 110_000_000L),
                500_000_000L, 100_000_000L, apps, AppUsageRepository.TransportFilter.COMBINED, forecast);
        assertEquals(4, insights.size());
    }
}
