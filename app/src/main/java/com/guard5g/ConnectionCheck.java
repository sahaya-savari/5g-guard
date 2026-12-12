package com.guard5g;

import android.net.ConnectivityManager;
import android.net.Network;
import android.os.SystemClock;
import com.guard5g.net.NetworkIntelligence;
import java.io.IOException;
import java.net.InetAddress;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collections;
import javax.net.ssl.HttpsURLConnection;

public final class ConnectionCheck {
    static final String HOST = "connectivitycheck.gstatic.com";
    static final String ENDPOINT = "https://" + HOST + "/generate_204";
    static final long TIME_BUDGET_MS = 15000;
    private volatile boolean cancelled;
    private volatile boolean routeChanged;
    private volatile HttpsURLConnection active;

    public enum Category {
        OK,
        NO_ACTIVE_NETWORK,
        UNVALIDATED,
        CAPTIVE_PORTAL,
        DNS_FAILED,
        HTTP_FAILED,
        TIMEOUT,
        ROUTE_CHANGED,
        PERMISSION_LIMITED,
        CANCELLED,
        UNKNOWN
    }

    public record DiagnosticResult(
            Category category,
            NetworkIntelligence.TransportState passive,
            boolean dnsResolved,
            long dnsLatencyMs,
            int attempts,
            int succeeded,
            long minMs,
            long medianMs,
            long maxMs,
            String summary,
            String technicalDetails
    ) { }

    void cancel() {
        cancelled = true;
        disconnectActive();
    }

    private void disconnectActive() {
        HttpsURLConnection connection = active;
        if (connection != null) new Thread(connection::disconnect, "cancel-connection-check").start();
    }

    String run(ConnectivityManager manager) {
        DiagnosticResult r = runDetailed(manager);
        if (r.category() == Category.CANCELLED) return "";
        return r.summary() + "\n\n" + r.technicalDetails();
    }

    public DiagnosticResult runDetailed(ConnectivityManager manager) {
        NetworkIntelligence.TransportState passive = NetworkIntelligence.inspect(manager);
        if (manager == null || !passive.hasActiveNetwork()) {
            return new DiagnosticResult(Category.NO_ACTIVE_NETWORK, passive, false, -1L,
                    0, 0, -1L, -1L, -1L,
                    "No active internet network.",
                    passive.conciseSummary());
        }
        Network network;
        try {
            network = manager.getActiveNetwork();
        } catch (SecurityException err) {
            return new DiagnosticResult(Category.PERMISSION_LIMITED, passive, false, -1L,
                    0, 0, -1L, -1L, -1L,
                    "Android denied network inspection permissions.",
                    passive.conciseSummary());
        }
        if (network == null) {
            return new DiagnosticResult(Category.NO_ACTIVE_NETWORK, passive, false, -1L,
                    0, 0, -1L, -1L, -1L,
                    "No active internet network.",
                    passive.conciseSummary());
        }
        var watcher = new ConnectivityManager.NetworkCallback() {
            @Override public void onAvailable(Network next) {
                if (!network.equals(next)) changed();
            }
            @Override public void onLost(Network lost) {
                if (network.equals(lost)) changed();
            }
            private void changed() {
                routeChanged = true;
                disconnectActive();
            }
        };
        try {
            manager.registerDefaultNetworkCallback(watcher);
        } catch (RuntimeException error) {
            return new DiagnosticResult(Category.PERMISSION_LIMITED, passive, false, -1L,
                    0, 0, -1L, -1L, -1L,
                    "Android could not monitor network stability during check. Try again.",
                    passive.conciseSummary());
        }
        try {
            return measure(manager, network, passive);
        } finally {
            manager.unregisterNetworkCallback(watcher);
        }
    }

    private DiagnosticResult measure(ConnectivityManager manager, Network network,
                                     NetworkIntelligence.TransportState passive) {
        if (passive.captivePortal()) {
            return new DiagnosticResult(Category.CAPTIVE_PORTAL, passive, false, -1L,
                    0, 0, -1L, -1L, -1L,
                    "Network reports sign-in required (captive portal).",
                    buildTechnical(passive, false, -1L, 0, 0, -1L, -1L, -1L));
        }

        boolean dnsOk = false;
        long dnsMs = -1L;
        try {
            long dnsStart = SystemClock.elapsedRealtime();
            InetAddress[] resolved = network.getAllByName(HOST);
            dnsOk = resolved != null && resolved.length > 0;
            dnsMs = Math.max(0L, SystemClock.elapsedRealtime() - dnsStart);
        } catch (Exception err) {
            dnsOk = false;
        }
        if (cancelled) {
            return cancelledResult(passive);
        }
        if (routeChanged || !network.equals(manager.getActiveNetwork())) {
            return routeChangedResult(passive, dnsOk, dnsMs);
        }

        var timings = new ArrayList<Long>();
        boolean sawTimeout = false;
        for (int attempt = 0; attempt < 3; attempt++) {
            if (cancelled) return cancelledResult(passive);
            if (routeChanged || !network.equals(manager.getActiveNetwork())) {
                return routeChangedResult(passive, dnsOk, dnsMs);
            }
            HttpsURLConnection connection = null;
            try {
                long start = SystemClock.elapsedRealtime();
                connection = (HttpsURLConnection) network.openConnection(new URL(ENDPOINT));
                active = connection;
                if (cancelled) return cancelledResult(passive);
                if (routeChanged) return routeChangedResult(passive, dnsOk, dnsMs);
                connection.setRequestMethod("HEAD");
                connection.setInstanceFollowRedirects(false);
                connection.setConnectTimeout(2500);
                connection.setReadTimeout(2500);
                connection.setUseCaches(false);
                if (connection.getResponseCode() == 204) timings.add(SystemClock.elapsedRealtime() - start);
            } catch (java.net.SocketTimeoutException timeoutErr) {
                sawTimeout = true;
            } catch (IOException | SecurityException ignored) {
                // Failed attempt counts against the three samples.
            } finally {
                if (connection != null) connection.disconnect();
                active = null;
            }
        }
        if (cancelled) return cancelledResult(passive);
        if (routeChanged || !network.equals(manager.getActiveNetwork())) {
            return routeChangedResult(passive, dnsOk, dnsMs);
        }
        if (timings.isEmpty()) {
            Category cat = !dnsOk ? Category.DNS_FAILED
                    : !passive.validated() ? Category.UNVALIDATED
                    : sawTimeout ? Category.TIMEOUT
                    : Category.HTTP_FAILED;
            String msg = switch (cat) {
                case DNS_FAILED -> "DNS lookup failed for test endpoint.";
                case UNVALIDATED -> "Active network is not validated by Android and endpoint did not respond.";
                case TIMEOUT -> "HTTPS check timed out.";
                default -> "The test endpoint did not respond with HTTP 204.";
            };
            return new DiagnosticResult(cat, passive, dnsOk, dnsMs, 3, 0, -1L, -1L, -1L, msg,
                    buildTechnical(passive, dnsOk, dnsMs, 3, 0, -1L, -1L, -1L));
        }
        Collections.sort(timings);
        long min = timings.get(0);
        long max = timings.get(timings.size() - 1);
        int mid = timings.size() / 2;
        long median = timings.size() % 2 == 0
                ? (timings.get(mid - 1) + timings.get(mid)) / 2
                : timings.get(mid);
        String summary = timings.size() + " of 3 HTTPS checks succeeded.\nMedian request time: " + median + " ms"
                + (timings.size() > 1 ? " (spread " + (max - min) + " ms)." : ".");
        return new DiagnosticResult(Category.OK, passive, dnsOk, dnsMs, 3, timings.size(),
                min, median, max, summary, buildTechnical(passive, dnsOk, dnsMs, 3, timings.size(), min, median, max));
    }

    private static DiagnosticResult cancelledResult(NetworkIntelligence.TransportState passive) {
        return new DiagnosticResult(Category.CANCELLED, passive, false, -1L, 0, 0, -1L, -1L, -1L, "", "");
    }

    private static DiagnosticResult routeChangedResult(NetworkIntelligence.TransportState passive, boolean dnsOk, long dnsMs) {
        return new DiagnosticResult(Category.ROUTE_CHANGED, passive, dnsOk, dnsMs, 0, 0, -1L, -1L, -1L,
                "The active network changed while checking. Run the check again.",
                buildTechnical(passive, dnsOk, dnsMs, 0, 0, -1L, -1L, -1L));
    }

    static String buildTechnical(NetworkIntelligence.TransportState passive, boolean dnsOk, long dnsMs,
                                 int attempts, int succeeded, long minMs, long medianMs, long maxMs) {
        StringBuilder sb = new StringBuilder();
        sb.append("Transport: ").append(passive.activeTransport()).append('\n');
        sb.append("Android validated: ").append(passive.validated() ? "Yes" : "No");
        if (passive.captivePortal()) sb.append(" (Captive portal)");
        sb.append(" - Metered: ").append(passive.metered() ? "Yes" : "No").append('\n');
        sb.append("IPv4 / IPv6: ").append(passive.ipv4Available() ? "IPv4 yes" : "IPv4 no")
                .append(" / ").append(passive.ipv6Available() ? "IPv6 yes" : "IPv6 no").append('\n');
        sb.append("DNS configured: ").append(passive.dnsAvailable() ? "Yes" : "No")
                .append(" - Private DNS: ").append(passive.privateDnsStatus()).append('\n');
        sb.append("DNS check (" + HOST + "): ").append(dnsOk ? dnsMs + " ms" : "Failed").append('\n');
        if (attempts > 0) {
            sb.append("HTTPS 204 checks: ").append(succeeded).append('/').append(attempts);
            if (succeeded > 0) {
                sb.append(" (min ").append(minMs).append(" ms, median ").append(medianMs)
                        .append(" ms, max ").append(maxMs).append(" ms)");
            }
            sb.append('\n');
        }
        sb.append("Note: Measures HTTPS request latency to Google's 204 endpoint (not ICMP ping or raw packet loss).");
        return sb.toString();
    }
}
