package com.guard5g.speedtest;

import android.net.ConnectivityManager;

/** Abstraction for approved speed-test providers. */
public interface SpeedTestProvider {
    enum DataMode {
        DATA_SAVER("Data saver", 20L * 1000L * 1000L, 8_000L),
        BALANCED("Balanced", 100L * 1000L * 1000L, 12_000L),
        FULL("Full test", 300L * 1000L * 1000L, 18_000L);

        public final String label;
        public final long maxTotalBytes;
        public final long maxPhaseDurationMs;

        DataMode(String label, long maxTotalBytes, long maxPhaseDurationMs) {
            this.label = label;
            this.maxTotalBytes = maxTotalBytes;
            this.maxPhaseDurationMs = maxPhaseDurationMs;
        }
    }

    enum Phase { LATENCY, DOWNLOAD, UPLOAD, COMPLETED, CANCELLED, FAILED }

    record Progress(Phase phase, double currentMbps, long bytesTransferred, int percent, Double latencyMs) {
        public Progress(Phase phase, double currentMbps, long bytesTransferred, int percent) {
            this(phase, currentMbps, bytesTransferred, percent, null);
        }
    }

    record Result(
            long timestampWall,
            String providerName,
            String serverName,
            String serverUrl,
            String connectionType,
            String carrier,
            DataMode mode,
            double downloadMbps,
            double uploadMbps,
            double latencyMs,
            double jitterMs,
            long bytesTransferred,
            long durationMs
    ) { }

    interface Listener {
        void onProgress(Progress progress);
    }

    String providerName();
    void cancel();
    Result run(ConnectivityManager connectivity, String serverUrl, String serverName,
               String connectionType, String carrier, DataMode mode, Listener listener) throws Exception;
}
