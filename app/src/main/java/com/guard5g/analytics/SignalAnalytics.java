package com.guard5g.analytics;

import com.guard5g.NetworkSnapshot;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Computes technology-separated historical signal statistics without blending LTE and NR series. */
public final class SignalAnalytics {
    public enum Metric { RSRP, RSRQ, SINR, LEVEL }

    public record Sample(
            long time,
            String tech,
            String source,
            int rsrp,
            int rsrq,
            int sinr,
            int level,
            long clockOffset,
            Integer subscriptionId
    ) {
        public Integer metricValue(Metric metric) {
            int raw = switch (metric) {
                case RSRP -> rsrp;
                case RSRQ -> rsrq;
                case SINR -> sinr;
                case LEVEL -> level;
            };
            if (metric == Metric.LEVEL) return raw < 0 ? null : raw;
            return raw == NetworkSnapshot.UNAVAILABLE ? null : raw;
        }
    }

    public record MetricStats(
            int sampleCount,
            Integer min,
            Double median,
            Integer max,
            long firstTime,
            long lastTime,
            int gapCount
    ) { }

    /** A repaint or a metric selection is not a new callback. */
    public static final class LiveSeries {
        private final List<Sample> samples = new java.util.ArrayList<>();
        private long callbackElapsed;

        public List<Sample> samples() {
            return java.util.Collections.unmodifiableList(samples);
        }

        public void reset() {
            samples.clear();
            callbackElapsed = 0;
        }

        public boolean accept(NetworkSnapshot snap, long nowElapsed, long nowWall) {
            long elapsed = snap.signalUpdatedElapsed;
            String tech = NetworkSnapshot.techGroup(snap.signalSource);
            boolean valid = snap.monitoring && elapsed > 0 && elapsed <= nowElapsed
                    && nowElapsed - elapsed <= 120_000L && !"Unavailable".equals(tech);
            if (!samples.isEmpty()) {
                Sample last = samples.get(samples.size() - 1);
                if (!valid || snap.subscriptionId != last.subscriptionId()
                        || !last.source().equals(snap.signalSource.name())) {
                    reset();
                    if (!valid) return true;
                }
            }
            if (!valid || elapsed <= callbackElapsed) return false;
            long wall = nowWall - (nowElapsed - elapsed);
            if (!samples.isEmpty() && wall <= samples.get(samples.size() - 1).time()) samples.clear();
            samples.add(new Sample(wall, tech, snap.signalSource.name(), snap.rsrpDbm, snap.rsrqDb,
                    snap.sinrDb, snap.signalLevel, 0L, snap.subscriptionId));
            callbackElapsed = elapsed;
            if (samples.size() > 30) samples.remove(0);
            return true;
        }
    }

    private SignalAnalytics() { }

    public static List<Sample> filterByTech(List<Sample> samples, String techGroup) {
        List<Sample> filtered = new ArrayList<>();
        if (samples == null) return filtered;
        for (Sample s : samples) {
            if (techGroup == null || techGroup.equals(s.tech())) filtered.add(s);
        }
        return filtered;
    }

    public static MetricStats summarize(List<Sample> samples, Metric metric, long from, long until, long maxGapMs) {
        if (samples == null || samples.isEmpty()) {
            return new MetricStats(0, null, null, null, 0L, 0L, 0);
        }
        List<Integer> values = new ArrayList<>();
        long first = 0L, last = 0L;
        long prevTime = -1L;
        int gaps = 0;
        for (Sample s : samples) {
            if (s.time() < from || s.time() > until) continue;
            Integer val = s.metricValue(metric);
            if (val == null) continue;
            if (first == 0L) first = s.time();
            last = s.time();
            if (prevTime >= 0L && s.time() - prevTime > maxGapMs) gaps++;
            prevTime = s.time();
            values.add(val);
        }
        if (values.isEmpty()) {
            return new MetricStats(0, null, null, null, 0L, 0L, 0);
        }
        int[] arr = new int[values.size()];
        for (int i = 0; i < arr.length; i++) arr[i] = values.get(i);
        Arrays.sort(arr);
        double median = arr.length % 2 == 0
                ? (arr[arr.length / 2 - 1] + arr[arr.length / 2]) / 2.0
                : arr[arr.length / 2];
        return new MetricStats(arr.length, arr[0], median, arr[arr.length - 1], first, last, gaps);
    }

    /** Downsamples ordered samples within each contiguous segment while splitting on gaps. */
    public static List<List<Sample>> splitSegments(List<Sample> samples, Metric metric, long maxGapMs, int maxTotalPoints) {
        List<List<Sample>> segments = new ArrayList<>();
        if (samples == null || samples.isEmpty()) return segments;
        List<Sample> current = new ArrayList<>();
        long prev = -1L;
        for (Sample s : samples) {
            if (s.metricValue(metric) == null) continue;
            if (prev >= 0 && s.time() - prev > maxGapMs && !current.isEmpty()) {
                segments.add(downsample(current, Math.max(2, maxTotalPoints / Math.max(1, segments.size() + 1))));
                current = new ArrayList<>();
            }
            current.add(s);
            prev = s.time();
        }
        if (!current.isEmpty()) {
            segments.add(downsample(current, Math.max(2, maxTotalPoints / Math.max(1, segments.size() + 1))));
        }
        return segments;
    }

    private static List<Sample> downsample(List<Sample> src, int cap) {
        if (src.size() <= cap || cap < 3) return src;
        List<Sample> out = new ArrayList<>(cap);
        double step = (double) (src.size() - 1) / (cap - 1);
        for (int i = 0; i < cap; i++) {
            int idx = (int) Math.min(src.size() - 1, Math.round(i * step));
            out.add(src.get(idx));
        }
        return out;
    }
}
