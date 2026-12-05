package com.guard5g;

import android.net.ConnectivityManager;
import android.net.Network;
import android.os.SystemClock;
import java.io.IOException;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collections;
import javax.net.ssl.HttpsURLConnection;

final class ConnectionCheck {
    static final String ENDPOINT = "https://connectivitycheck.gstatic.com/generate_204";
    static final long TIME_BUDGET_MS = 15000;
    private volatile boolean cancelled;
    private volatile boolean routeChanged;
    private volatile HttpsURLConnection active;

    void cancel() {
        cancelled = true;
        disconnectActive();
    }

    private void disconnectActive() {
        HttpsURLConnection connection = active;
        if (connection != null) new Thread(connection::disconnect, "cancel-connection-check").start();
    }

    String run(ConnectivityManager manager) {
        Network network = manager.getActiveNetwork();
        if (network == null) return "No active internet connection.";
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
            return "Android could not watch the active connection. Try again.";
        }
        try {
            return measure(manager, network);
        } finally {
            manager.unregisterNetworkCallback(watcher);
        }
    }

    private String measure(ConnectivityManager manager, Network network) {
        var timings = new ArrayList<Long>();
        for (int attempt = 0; attempt < 3; attempt++) {
            if (cancelled) return "";
            if (routeChanged || !network.equals(manager.getActiveNetwork())) return "The connection changed. Run the check again.";
            HttpsURLConnection connection = null;
            try {
                long start = SystemClock.elapsedRealtime();
                connection = (HttpsURLConnection) network.openConnection(new URL(ENDPOINT));
                active = connection;
                if (cancelled) return "";
                if (routeChanged) return "The connection changed. Run the check again.";
                connection.setRequestMethod("HEAD");
                connection.setInstanceFollowRedirects(false);
                connection.setConnectTimeout(2500);
                connection.setReadTimeout(2500);
                connection.setUseCaches(false);
                if (connection.getResponseCode() == 204) timings.add(SystemClock.elapsedRealtime() - start);
            } catch (IOException | SecurityException ignored) {
                // A failed request counts against the three samples.
            } finally {
                if (connection != null) connection.disconnect();
                active = null;
            }
        }
        if (cancelled) return "";
        if (routeChanged || !network.equals(manager.getActiveNetwork())) return "The connection changed. Run the check again.";
        if (timings.isEmpty()) return "The test endpoint didn’t respond. Check your connection or try again.";
        Collections.sort(timings);
        int midpoint = timings.size() / 2;
        long median = timings.size() % 2 == 0
                ? (timings.get(midpoint - 1) + timings.get(midpoint)) / 2
                : timings.get(midpoint);
        return timings.size() + " of 3 requests succeeded.\nMedian request time: " + median + " ms.";
    }
}
