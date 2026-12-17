package com.guard5g.speedtest;

import android.net.ConnectivityManager;
import android.net.Network;
import android.os.SystemClock;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/**
 * MIT-licensed LibreSpeed-compatible HTTPS speed-test engine.
 * Uses standard HttpsURLConnection bound to the active Android Network with strict
 * byte caps, timeouts, route-change detection, and immediate cancellation.
 * Latency and jitter measure HTTPS request-response round-trip time, not ICMP ping.
 */
public final class LibreSpeedHttpEngine implements SpeedTestProvider {
    private static final int LATENCY_SAMPLES = 6;
    private static final int BUFFER_SIZE = 32 * 1024;
    interface ConnectionOpener {
        HttpURLConnection open(String url, String method) throws IOException;
    }

    interface Clock {
        long wallMs();
        long elapsedMs();
        long elapsedNs();
    }

    private static final Clock SYSTEM_CLOCK = new Clock() {
        @Override public long wallMs() { return System.currentTimeMillis(); }
        @Override public long elapsedMs() { return SystemClock.elapsedRealtime(); }
        @Override public long elapsedNs() { return SystemClock.elapsedRealtimeNanos(); }
    };

    private final Clock clock;
    private final ConnectionOpener customOpener;
    public static final class RouteChangedException extends IOException {
        RouteChangedException(Throwable cause) { super("Active network changed during the test.", cause); }
    }

    private volatile boolean cancelled;
    private volatile boolean routeChanged;
    private volatile boolean timedOut;
    private volatile HttpURLConnection activeConnection;

    public LibreSpeedHttpEngine() {
        this(SYSTEM_CLOCK, null);
    }

    LibreSpeedHttpEngine(Clock clock, ConnectionOpener customOpener) {
        this.clock = clock;
        this.customOpener = customOpener;
    }

    @Override
    public String providerName() {
        return "LibreSpeed-compatible HTTPS";
    }

    @Override
    public void cancel() {
        cancelled = true;
        disconnectActive();
    }

    void onRouteChanged() {
        routeChanged = true;
        disconnectActive();
    }

    private void disconnectActive() {
        HttpURLConnection conn = activeConnection;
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
        if (uri.getUserInfo() != null && !uri.getUserInfo().isEmpty()) {
            throw new IllegalArgumentException("Speed-test server URL must not include embedded credentials.");
        }
        if (uri.getRawQuery() != null || uri.getRawFragment() != null) {
            throw new IllegalArgumentException("Speed-test server URL must not include query parameters or fragments.");
        }
        String host = uri.getHost();
        if (host == null || host.isEmpty()) {
            throw new IllegalArgumentException("Speed-test server URL must include a valid host.");
        }
        if (uri.getPort() > 65535) {
            throw new IllegalArgumentException("Speed-test server URL port is invalid.");
        }
        return trimmed.endsWith("/") ? trimmed : trimmed + "/";
    }

    public static double computeMbps(long bytes, long durationMs) {
        if (bytes <= 0 || durationMs <= 0) return 0.0;
        return (bytes * 8.0) / (durationMs * 1000.0);
    }

    public static double computeMedianMs(List<Double> latenciesMs) {
        if (latenciesMs == null || latenciesMs.isEmpty()) return 0.0;
        List<Double> sorted = new ArrayList<>(latenciesMs);
        Collections.sort(sorted);
        int n = sorted.size();
        if ((n & 1) == 1) return sorted.get(n / 2);
        return (sorted.get(n / 2 - 1) + sorted.get(n / 2)) / 2.0;
    }

    /** Computes mean successive absolute difference in chronological order, or -1 if fewer than 2 samples. */
    public static double computeJitterMs(List<Double> chronologicalLatenciesMs) {
        if (chronologicalLatenciesMs == null || chronologicalLatenciesMs.size() < 2) return -1.0;
        double sumDiff = 0.0;
        for (int i = 1; i < chronologicalLatenciesMs.size(); i++) {
            sumDiff += Math.abs(chronologicalLatenciesMs.get(i) - chronologicalLatenciesMs.get(i - 1));
        }
        return sumDiff / (chronologicalLatenciesMs.size() - 1);
    }

    public static void validateHttpSuccess(int responseCode, String phase) throws IOException {
        if (responseCode < 200 || responseCode >= 300) {
            throw new IOException(phase + " failed (HTTP " + responseCode + ").");
        }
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
        if (cancelled) throw new IOException("Speed test cancelled.");
        routeChanged = false;
        timedOut = false;
        String baseUrl = normalizeAndValidateServerUrl(rawServerUrl);
        String resolvedPing = (pingPath == null || pingPath.isEmpty()) ? "empty.php" : pingPath;
        String resolvedDl = (dlPath == null || dlPath.isEmpty()) ? "garbage.php?ckSize=64"
                : (dlPath.contains("?") ? dlPath : dlPath + "?ckSize=64");
        String resolvedUl = (ulPath == null || ulPath.isEmpty()) ? "empty.php" : ulPath;
        if (connectivity == null && customOpener == null) {
            throw new IOException("No active internet connection.");
        }
        Network network = connectivity != null ? connectivity.getActiveNetwork() : null;
        if (network == null && customOpener == null) throw new IOException("No active internet connection.");

        ConnectivityManager.NetworkCallback watcher = null;
        if (connectivity != null && network != null) {
            watcher = new ConnectivityManager.NetworkCallback() {
                @Override public void onAvailable(Network next) {
                    if (!network.equals(next)) onRouteChanged();
                }
                @Override public void onLost(Network lost) {
                    if (network.equals(lost)) onRouteChanged();
                }

            };
            connectivity.registerDefaultNetworkCallback(watcher);
        }
        long overallTimeoutMs = (mode.maxPhaseDurationMs * 2L) + 12_000L;
        return executeWithWatchdog(connectivity, network, watcher, baseUrl, serverName,
                resolvedPing, resolvedDl, resolvedUl, connectionType, carrier, mode, listener, overallTimeoutMs);
    }

    Result executeWithWatchdog(ConnectivityManager connectivity, Network network,
                               ConnectivityManager.NetworkCallback watcher, String baseUrl, String serverName,
                               String resolvedPing, String resolvedDl, String resolvedUl,
                               String connectionType, String carrier, DataMode mode, Listener listener,
                               long overallTimeoutMs) throws Exception {
        long startWall = clock.wallMs();
        long startElapsed = clock.elapsedMs();
        long overallDeadline = startElapsed + overallTimeoutMs;
        long totalBytes = 0L;
        ScheduledExecutorService watchdog = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "guard-speedtest-watchdog");
            t.setDaemon(true);
            return t;
        });
        ScheduledFuture<?> timeoutTask = watchdog.schedule(() -> {
            timedOut = true;
            disconnectActive();
        }, Math.max(1L, overallTimeoutMs), TimeUnit.MILLISECONDS);
        try {
            listener.onProgress(new Progress(Phase.LATENCY, 0.0, 0L, 5));
            List<Double> chronologicalRtts = measureLatency(network, baseUrl + resolvedPing, overallDeadline, listener);
            checkState(connectivity, network, overallDeadline);
            double jitter = computeJitterMs(chronologicalRtts);
            double medianLatency = computeMedianMs(chronologicalRtts);

            long dlCap = (mode.maxTotalBytes * 60L) / 100L;
            long dlStart = clock.elapsedMs();
            long dlBytes = measureDownload(network, baseUrl + resolvedDl,
                    dlCap, mode.maxPhaseDurationMs, overallDeadline, listener);
            checkState(connectivity, network, overallDeadline);
            if (dlBytes <= 0L) throw new IOException("Download phase received no data from server.");
            totalBytes += dlBytes;
            long dlDuration = Math.max(1L, clock.elapsedMs() - dlStart);
            double dlMbps = computeMbps(dlBytes, dlDuration);

            long ulCap = Math.max(0L, mode.maxTotalBytes - totalBytes);
            if (ulCap <= 0L) throw new IOException("Payload budget exhausted before upload phase.");
            long ulStart = clock.elapsedMs();
            long ulBytes = measureUpload(network, baseUrl + resolvedUl,
                    ulCap, mode.maxPhaseDurationMs, overallDeadline, totalBytes, listener);
            checkState(connectivity, network, overallDeadline);
            if (ulBytes <= 0L) throw new IOException("Upload phase sent no data to server.");
            totalBytes += ulBytes;
            long ulDuration = Math.max(1L, clock.elapsedMs() - ulStart);
            double ulMbps = computeMbps(ulBytes, ulDuration);

            long totalDuration = Math.max(1L, clock.elapsedMs() - startElapsed);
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
        } catch (java.io.EOFException eof) {
            if (cancelled) throw new IOException("Speed test cancelled.", eof);
            if (routeChanged) throw new RouteChangedException(eof);
            throw new IOException("The speed-test server closed the connection unexpectedly. Retry or change server.", eof);
        } catch (IOException error) {
            if (cancelled) throw new IOException("Speed test cancelled.", error);
            if (routeChanged) throw new RouteChangedException(error);
            if (timedOut || clock.elapsedMs() > overallDeadline) {
                throw new IOException("Speed test exceeded maximum execution time.", error);
            }
            String reason = error.getMessage();
            if (reason != null && (reason.toLowerCase(java.util.Locale.ROOT).contains("premature eof")
                    || reason.toLowerCase(java.util.Locale.ROOT).contains("unexpected end of stream")))
                throw new IOException("The speed-test server closed the connection unexpectedly. Retry or change server.", error);
            throw error;
        } finally {
            timeoutTask.cancel(true);
            watchdog.shutdownNow();
            if (connectivity != null && watcher != null) {
                try { connectivity.unregisterNetworkCallback(watcher); }
                catch (RuntimeException ignored) { }
            }
            activeConnection = null;
        }
    }

    private List<Double> measureLatency(Network network, String url, long overallDeadline, Listener listener) throws IOException {
        List<Double> rtts = new ArrayList<>();
        for (int i = 0; i < LATENCY_SAMPLES; i++) {
            if (cancelled || routeChanged || timedOut || clock.elapsedMs() >= overallDeadline) break;
            HttpURLConnection conn = open(network, url, "GET");
            try {
                long t0 = clock.elapsedNs();
                int code = conn.getResponseCode();
                long dtNs = clock.elapsedNs() - t0;
                validateHttpSuccess(code, "Latency");
                rtts.add(dtNs / 1_000_000.0);
                listener.onProgress(new Progress(Phase.LATENCY, 0, 0, 5, computeMedianMs(rtts)));
            } catch (java.io.EOFException eof) {
                throw eof;
            } catch (IOException error) {
                if (cancelled) throw new IOException("Speed test cancelled.", error);
                if (timedOut || clock.elapsedMs() >= overallDeadline) {
                    throw new IOException("Speed test exceeded maximum execution time.", error);
                }
                if (routeChanged) throw new RouteChangedException(error);
                throw error;
            } finally {
                conn.disconnect();
                activeConnection = null;
            }
        }
        if (cancelled) throw new IOException("Speed test cancelled.");
        if (timedOut || clock.elapsedMs() > overallDeadline) {
            throw new IOException("Speed test exceeded maximum execution time.");
        }
        if (rtts.isEmpty()) throw new IOException("Server did not respond to latency probes.");
        return rtts;
    }

    private long measureDownload(Network network, String url, long maxBytes, long maxMs,
                                 long overallDeadline, Listener listener) throws IOException {
        long transferred = 0L;
        long start = clock.elapsedMs();
        byte[] buf = new byte[BUFFER_SIZE];
        while (transferred < maxBytes && clock.elapsedMs() - start < maxMs
                && clock.elapsedMs() < overallDeadline) {
            if (cancelled || routeChanged || timedOut) break;
            HttpURLConnection conn = open(network, url, "GET");
            try {
                validateHttpSuccess(conn.getResponseCode(), "Download");
                long expected = conn.getContentLengthLong();
                long initial = transferred;
                String contentType = conn.getContentType();
                if (contentType != null && contentType.toLowerCase(java.util.Locale.ROOT).startsWith("text/html"))
                    throw new IOException("Download returned a web page instead of test data.");
                try (InputStream in = conn.getInputStream()) {
                    while (transferred < maxBytes && clock.elapsedMs() - start < maxMs
                            && clock.elapsedMs() < overallDeadline
                            && !cancelled && !routeChanged && !timedOut) {
                        int toRead = (int) Math.min(buf.length, maxBytes - transferred);
                        int read = in.read(buf, 0, toRead);
                        if (read < 0) {
                            if (transferred == initial) throw new IOException("Download returned no test data.");
                            if (expected >= 0 && transferred - initial < expected)
                                throw new java.io.EOFException("Incomplete download response.");
                            break;
                        }
                        transferred += read;
                        long elapsed = Math.max(1L, clock.elapsedMs() - start);
                        int pct = 15 + (int) Math.min(40L, (transferred * 40L) / Math.max(1L, maxBytes));
                        listener.onProgress(new Progress(Phase.DOWNLOAD, computeMbps(transferred, elapsed), transferred, pct));
                    }
                }
            } finally {
                conn.disconnect();
                activeConnection = null;
            }
        }
        return transferred;
    }

    private long measureUpload(Network network, String url, long maxBytes, long maxMs,
                               long overallDeadline, long priorBytes, Listener listener) throws IOException {
        long transferred = 0L;
        long start = clock.elapsedMs();
        byte[] payload = new byte[BUFFER_SIZE];
        long chunkSize = Math.min(2L * 1024L * 1024L, maxBytes);
        while (transferred < maxBytes && clock.elapsedMs() - start < maxMs
                && clock.elapsedMs() < overallDeadline) {
            if (cancelled || routeChanged || timedOut) break;
            long toSend = Math.min(chunkSize, maxBytes - transferred);
            HttpURLConnection conn = open(network, url, "POST");
            conn.setDoOutput(true);
            conn.setFixedLengthStreamingMode(toSend);
            conn.setRequestProperty("Content-Type", "application/octet-stream");
            try (OutputStream out = conn.getOutputStream()) {
                long sentInReq = 0L;
                while (sentInReq < toSend && clock.elapsedMs() - start < maxMs
                        && clock.elapsedMs() < overallDeadline
                        && !cancelled && !routeChanged && !timedOut) {
                    int writeLen = (int) Math.min(payload.length, toSend - sentInReq);
                    out.write(payload, 0, writeLen);
                    sentInReq += writeLen;
                    transferred += writeLen;
                    long elapsed = Math.max(1L, clock.elapsedMs() - start);
                    int pct = 55 + (int) Math.min(40L, (transferred * 40L) / Math.max(1L, maxBytes));
                    listener.onProgress(new Progress(Phase.UPLOAD, computeMbps(transferred, elapsed), priorBytes + transferred, pct));
                }
                if (cancelled || routeChanged || timedOut) break;
                if (sentInReq < toSend) throw new IOException("Upload ended before the request was complete.");
                out.flush();
                validateHttpSuccess(conn.getResponseCode(), "Upload");
            } finally {
                conn.disconnect();
                activeConnection = null;
            }
        }
        return transferred;
    }

    private HttpURLConnection open(Network network, String url, String method) throws IOException {
        HttpURLConnection conn = customOpener != null
                ? customOpener.open(url, method)
                : (HttpURLConnection) network.openConnection(new URL(url));
        activeConnection = conn;
        conn.setRequestMethod(method);
        conn.setInstanceFollowRedirects(false);
        conn.setConnectTimeout(4000);
        conn.setReadTimeout(5000);
        conn.setUseCaches(false);
        conn.setRequestProperty("Connection", "close");
        conn.setRequestProperty("Accept-Encoding", "identity");
        return conn;
    }

    private void checkState(ConnectivityManager connectivity, Network network, long overallDeadline) throws IOException {
        if (cancelled) throw new IOException("Speed test cancelled.");
        if (routeChanged || (connectivity != null && network != null && !network.equals(connectivity.getActiveNetwork()))) {
            throw new RouteChangedException(null);
        }
        if (timedOut || clock.elapsedMs() > overallDeadline) {
            throw new IOException("Speed test exceeded maximum execution time.");
        }
    }
}
