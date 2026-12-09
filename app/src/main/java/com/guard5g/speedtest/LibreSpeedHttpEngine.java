package com.guard5g.speedtest;

import android.net.ConnectivityManager;
import android.net.Network;
import android.os.SystemClock;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URI;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import javax.net.ssl.HttpsURLConnection;

/**
 * MIT-licensed LibreSpeed-compatible HTTPS speed-test engine.
 * Uses standard HttpsURLConnection bound to the active Android Network with strict
 * byte caps, timeouts, route-change detection, and immediate cancellation.
 */
public final class LibreSpeedHttpEngine implements SpeedTestProvider {
    private static final int LATENCY_SAMPLES = 6;
    private static final int BUFFER_SIZE = 32 * 1024;
    private volatile boolean cancelled;
    private volatile boolean routeChanged;
    private volatile HttpsURLConnection activeConnection;

    @Override
    public String providerName() {
        return "LibreSpeed-compatible HTTPS";
    }

    @Override
    public void cancel() {
        cancelled = true;
        disconnectActive();
    }

    private void disconnectActive() {
        HttpsURLConnection conn = activeConnection;
        if (conn != null) {
            Thread t = new Thread(conn::disconnect, "guard-speedtest-cancel");
            t.setDaemon(true);
            t.start();
        }
    }

    public static String normalizeAndValidateServerUrl(String rawUrl) {
        if (rawUrl == null || rawUrl.trim().isEmpty()) {
            throw new IllegalArgumentException("Enter an HTTPS speed-test server URL.");
        }
        String trimmed = rawUrl.trim();
        URI uri = URI.create(trimmed);
        if (!"https".equalsIgnoreCase(uri.getScheme())) {
            throw new IllegalArgumentException("Speed-test server URL must use HTTPS.");
        }
        String host = uri.getHost();
        if (host == null || host.isEmpty()) {
            throw new IllegalArgumentException("Speed-test server URL must include a valid host.");
        }
        return trimmed.endsWith("/") ? trimmed : trimmed + "/";
    }

    public static double computeMbps(long bytes, long durationMs) {
        if (bytes <= 0 || durationMs <= 0) return 0.0;
        return (bytes * 8.0) / (durationMs * 1000.0);
    }

    public static double computeJitterMs(List<Double> latenciesMs) {
        if (latenciesMs == null || latenciesMs.size() < 2) return 0.0;
        double sumDiff = 0.0;
        for (int i = 1; i < latenciesMs.size(); i++) {
            sumDiff += Math.abs(latenciesMs.get(i) - latenciesMs.get(i - 1));
        }
        return sumDiff / (latenciesMs.size() - 1);
    }

    @Override
    public Result run(ConnectivityManager connectivity, String rawServerUrl, String serverName,
                      String connectionType, String carrier, DataMode mode, Listener listener) throws Exception {
        return run(connectivity, rawServerUrl, serverName, "empty.php", "garbage.php?ckSize=64", "empty.php",
                connectionType, carrier, mode, listener);
    }

    public Result run(ConnectivityManager connectivity, String rawServerUrl, String serverName,
                      String pingPath, String dlPath, String ulPath,
                      String connectionType, String carrier, DataMode mode, Listener listener) throws Exception {
        cancelled = false;
        routeChanged = false;
        String baseUrl = normalizeAndValidateServerUrl(rawServerUrl);
        String resolvedPing = (pingPath == null || pingPath.isEmpty()) ? "empty.php" : pingPath;
        String resolvedDl = (dlPath == null || dlPath.isEmpty()) ? "garbage.php?ckSize=64"
                : (dlPath.contains("?") ? dlPath : dlPath + "?ckSize=64");
        String resolvedUl = (ulPath == null || ulPath.isEmpty()) ? "empty.php" : ulPath;
        Network network = connectivity.getActiveNetwork();
        if (network == null) throw new IOException("No active internet connection.");

        var watcher = new ConnectivityManager.NetworkCallback() {
            @Override public void onAvailable(Network next) {
                if (!network.equals(next)) onRouteChanged();
            }
            @Override public void onLost(Network lost) {
                if (network.equals(lost)) onRouteChanged();
            }
            private void onRouteChanged() {
                routeChanged = true;
                disconnectActive();
            }
        };
        connectivity.registerDefaultNetworkCallback(watcher);
        long startWall = System.currentTimeMillis();
        long startElapsed = SystemClock.elapsedRealtime();
        long totalBytes = 0L;
        try {
            // 1. HTTP Latency & Jitter
            listener.onProgress(new Progress(Phase.LATENCY, 0.0, 0L, 5));
            List<Double> rtts = measureLatency(network, baseUrl + resolvedPing);
            checkState(connectivity, network);
            Collections.sort(rtts);
            double medianLatency = rtts.get(rtts.size() / 2);
            double jitter = computeJitterMs(rtts);

            // 2. Download - capped at 60% of mode byte budget
            long dlCap = (mode.maxTotalBytes * 60L) / 100L;
            long dlStart = SystemClock.elapsedRealtime();
            long dlBytes = measureDownload(network, baseUrl + resolvedDl,
                    dlCap, mode.maxPhaseDurationMs, listener);
            if (dlBytes <= 0L) throw new IOException("Download phase received no data from server.");
            long dlDuration = Math.max(1L, SystemClock.elapsedRealtime() - dlStart);
            totalBytes += dlBytes;
            double dlMbps = computeMbps(dlBytes, dlDuration);
            checkState(connectivity, network);

            // 3. Upload - capped at remaining 40% of mode byte budget
            long ulCap = Math.max(1_000_000L, mode.maxTotalBytes - totalBytes);
            long ulStart = SystemClock.elapsedRealtime();
            long ulBytes = measureUpload(network, baseUrl + resolvedUl,
                    ulCap, mode.maxPhaseDurationMs, totalBytes, listener);
            if (ulBytes <= 0L) throw new IOException("Upload phase sent no data to server.");
            long ulDuration = Math.max(1L, SystemClock.elapsedRealtime() - ulStart);
            totalBytes += ulBytes;
            double ulMbps = computeMbps(ulBytes, ulDuration);
            checkState(connectivity, network);

            long totalDuration = Math.max(1L, SystemClock.elapsedRealtime() - startElapsed);
            listener.onProgress(new Progress(Phase.COMPLETED, dlMbps, totalBytes, 100));
            return new Result(
                    startWall,
                    providerName(),
                    serverName == null || serverName.isEmpty() ? URI.create(baseUrl).getHost() : serverName,
                    baseUrl,
                    connectionType,
                    carrier,
                    mode,
                    dlMbps,
                    ulMbps,
                    medianLatency,
                    jitter,
                    totalBytes,
                    totalDuration
            );
        } finally {
            try { connectivity.unregisterNetworkCallback(watcher); }
            catch (RuntimeException ignored) { }
            activeConnection = null;
        }
    }

    private List<Double> measureLatency(Network network, String url) throws IOException {
        List<Double> rtts = new ArrayList<>();
        for (int i = 0; i < LATENCY_SAMPLES; i++) {
            if (cancelled || routeChanged) break;
            HttpsURLConnection conn = open(network, url, "GET");
            try {
                long t0 = SystemClock.elapsedRealtimeNanos();
                int code = conn.getResponseCode();
                long dtNs = SystemClock.elapsedRealtimeNanos() - t0;
                if (code >= 200 && code < 400) {
                    rtts.add(dtNs / 1_000_000.0);
                }
            } finally {
                conn.disconnect();
                activeConnection = null;
            }
        }
        if (rtts.isEmpty()) throw new IOException("Server did not respond to latency probes.");
        return rtts;
    }

    private long measureDownload(Network network, String url, long maxBytes, long maxMs, Listener listener) throws IOException {
        long transferred = 0L;
        long start = SystemClock.elapsedRealtime();
        byte[] buf = new byte[BUFFER_SIZE];
        while (transferred < maxBytes && SystemClock.elapsedRealtime() - start < maxMs) {
            if (cancelled || routeChanged) break;
            HttpsURLConnection conn = open(network, url, "GET");
            try (InputStream in = conn.getInputStream()) {
                int read;
                while (transferred < maxBytes && SystemClock.elapsedRealtime() - start < maxMs
                        && !cancelled && !routeChanged && (read = in.read(buf)) != -1) {
                    transferred += read;
                    long elapsed = Math.max(1L, SystemClock.elapsedRealtime() - start);
                    int pct = 15 + (int) Math.min(40L, (transferred * 40L) / Math.max(1L, maxBytes));
                    listener.onProgress(new Progress(Phase.DOWNLOAD, computeMbps(transferred, elapsed), transferred, pct));
                }
            } finally {
                conn.disconnect();
                activeConnection = null;
            }
        }
        return transferred;
    }

    private long measureUpload(Network network, String url, long maxBytes, long maxMs,
                               long priorBytes, Listener listener) throws IOException {
        long transferred = 0L;
        long start = SystemClock.elapsedRealtime();
        byte[] payload = new byte[BUFFER_SIZE];
        long chunkSize = Math.min(2L * 1024L * 1024L, maxBytes);
        while (transferred < maxBytes && SystemClock.elapsedRealtime() - start < maxMs) {
            if (cancelled || routeChanged) break;
            long toSend = Math.min(chunkSize, maxBytes - transferred);
            HttpsURLConnection conn = open(network, url, "POST");
            conn.setDoOutput(true);
            conn.setFixedLengthStreamingMode(toSend);
            conn.setRequestProperty("Content-Type", "application/octet-stream");
            try (OutputStream out = conn.getOutputStream()) {
                long sentInReq = 0L;
                while (sentInReq < toSend && SystemClock.elapsedRealtime() - start < maxMs && !cancelled && !routeChanged) {
                    int writeLen = (int) Math.min(payload.length, toSend - sentInReq);
                    out.write(payload, 0, writeLen);
                    sentInReq += writeLen;
                    transferred += writeLen;
                    long elapsed = Math.max(1L, SystemClock.elapsedRealtime() - start);
                    int pct = 55 + (int) Math.min(40L, (transferred * 40L) / Math.max(1L, maxBytes));
                    listener.onProgress(new Progress(Phase.UPLOAD, computeMbps(transferred, elapsed), priorBytes + transferred, pct));
                }
                out.flush();
                conn.getResponseCode();
            } finally {
                conn.disconnect();
                activeConnection = null;
            }
        }
        return transferred;
    }

    private HttpsURLConnection open(Network network, String url, String method) throws IOException {
        HttpsURLConnection conn = (HttpsURLConnection) network.openConnection(new URL(url));
        activeConnection = conn;
        conn.setRequestMethod(method);
        conn.setInstanceFollowRedirects(false);
        conn.setConnectTimeout(4000);
        conn.setReadTimeout(5000);
        conn.setUseCaches(false);
        return conn;
    }

    private void checkState(ConnectivityManager connectivity, Network network) throws IOException {
        if (cancelled) throw new IOException("Speed test cancelled.");
        if (routeChanged || !network.equals(connectivity.getActiveNetwork())) {
            throw new IOException("Active network changed during the test.");
        }
    }
}
