package com.guard5g;

import androidx.appcompat.app.AlertDialog;
import android.content.Context;
import android.net.ConnectivityManager;
import android.net.TrafficStats;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import com.guard5g.analytics.SignalAnalytics;
import com.guard5g.analytics.SignalQualityEvaluator;
import com.guard5g.net.NetworkIntelligence;
import com.guard5g.preferences.GuardPrefs;
import com.guard5g.ui.Charts;
import com.guard5g.ui.DialogHelper;
import com.guard5g.ui.ThemePalette;
import com.guard5g.ui.UiComponents;
import com.guard5g.util.Formatters;
import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Interactive dialogs for Network Intelligence, Live Signal, Live Traffic, Mobile Plans, and Home Customization. */
final class NetworkDialogs {
    private NetworkDialogs() { }

    static boolean current(long timestamp, long now) {
        return timestamp > 0 && timestamp <= now && now - timestamp <= 120_000L;
    }

    static String age(Context context, long timestamp, long now) {
        if (timestamp <= 0 || timestamp > now) return context.getString(R.string.ux_unknown);
        long seconds = (now - timestamp) / 1000;
        if (seconds < 5) return context.getString(R.string.ux_just_now);
        return seconds < 60 ? context.getString(R.string.ux_seconds_ago, seconds)
                : context.getString(R.string.ux_minutes_ago, seconds / 60);
    }

    static String source(Context context, NetworkSnapshot snap, long now) {
        if (!current(snap.signalUpdatedElapsed, now) || snap.signalSource == NetworkSnapshot.MeasurementSource.UNAVAILABLE)
            return context.getString(R.string.ux_unknown);
        if (snap.signalSource == NetworkSnapshot.MeasurementSource.LTE
                && current(snap.displayUpdatedElapsed, now) && snap.radioDetail != null
                && snap.radioDetail.contains("NSA")) return context.getString(R.string.ux_anchor);
        return NetworkSnapshot.sourceLabel(snap.signalSource, null);
    }

    static String measurements(Context context, NetworkSnapshot snap) {
        return snap.rsrpDbm == NetworkSnapshot.UNAVAILABLE && snap.rsrqDb == NetworkSnapshot.UNAVAILABLE
                && snap.sinrDb == NetworkSnapshot.UNAVAILABLE ? context.getString(R.string.ux_unknown)
                : NetworkSnapshot.formatSignal(snap.rsrpDbm, snap.rsrqDb, snap.sinrDb);
    }

    static String freshness(Context context, NetworkSnapshot snap, long now) {
        return context.getString(R.string.ux_reading_age, age(context, snap.displayUpdatedElapsed, now),
                age(context, snap.signalUpdatedElapsed, now), age(context, snap.serviceStateUpdatedElapsed, now));
    }

    static String transportLabel(Context context, String path) {
        boolean vpn = path.endsWith(" (via VPN)");
        String base = vpn ? path.substring(0, path.length() - " (via VPN)".length()) : path;
        String label = switch (base) {
            case "Offline" -> context.getString(R.string.ux_route_none);
            case "Other network" -> context.getString(R.string.ux_route_other);
            case "Cellular" -> context.getString(R.string.ux_mobile);
            default -> base;
        };
        return vpn ? context.getString(R.string.ux_route_vpn, label) : label;
    }

    static String privateDnsLabel(Context context, String value) {
        if ("Active (opportunistic)".equals(value)) return context.getString(R.string.ux_dns_opportunistic);
        if (value.startsWith("Active (") && value.endsWith(")") && value.length() > 9)
            return context.getString(R.string.ux_dns_host, value.substring(8, value.length() - 1));
        return context.getString(switch (value) {
            case "Off" -> R.string.ux_dns_off;
            case "Automatic / default" -> R.string.ux_dns_auto;
            default -> R.string.ux_unknown;
        });
    }

    static void showConnectionInfo(Context context, ThemePalette palette) {
        ConnectivityManager cm = context.getSystemService(ConnectivityManager.class);
        NetworkIntelligence.TransportState t = NetworkIntelligence.inspect(cm);
        NetworkSnapshot snap = GuardService.snapshot;
        boolean running = GuardService.running;
        long nowElapsed = SystemClock.elapsedRealtime();

        String yes = context.getString(R.string.ux_net_yes);
        String no = context.getString(R.string.ux_net_no);
        String unknown = context.getString(R.string.ux_unknown);
        String body = context.getString(R.string.ux_net_route) + " · "
                + transportLabel(context, t.activeTransport())
                + "\n" + context.getString(R.string.ux_net_cap) + " · " + (t.internetCapability() ? yes : no)
                + "\n" + context.getString(R.string.ux_net_validated) + " · " + (t.validated() ? yes : no)
                + (t.captivePortal() ? "\n" + context.getString(R.string.ux_net_portal) : "")
                + "\n" + context.getString(R.string.ux_net_metered) + " · " + (t.metered() ? yes : no)
                + "\nVPN · " + (t.vpnDetected() ? yes : no)
                + "\nIPv4 · " + (t.ipv4Available() ? yes : no) + "    IPv6 · " + (t.ipv6Available() ? yes : no)
                + "\n" + context.getString(R.string.ux_net_dns) + " · " + (t.dnsAvailable() ? yes : no)
                + "\n" + context.getString(R.string.ux_dns_private) + " · " + privateDnsLabel(context, t.privateDnsStatus()) + "\n\n"
                + context.getString(running ? R.string.ux_diag_on : R.string.ux_diag_off)
                + "\n" + context.getString(R.string.ux_net_carrier) + " · " + (running ? snap.carrier : unknown)
                + "\n" + context.getString(R.string.ux_net_radio) + " · " + (running && current(snap.displayUpdatedElapsed, nowElapsed) ? snap.radioDetail : unknown)
                + "\n" + context.getString(R.string.ux_net_roam) + " · " + (running && current(snap.serviceStateUpdatedElapsed, nowElapsed) ? (snap.roaming ? yes : no) : unknown)
                + "\n" + context.getString(R.string.ux_net_fresh) + " · "
                + (running ? freshness(context, snap, nowElapsed) : unknown)
                + "\n\n" + context.getString(R.string.ux_net_explain);
        UiComponents.dialogBuilder(context, palette)
                .setTitle(R.string.ux_internet)
                .setMessage(body)
                .setPositiveButton(R.string.polish_052, null)
                .show();
    }

    static void showLiveSignal(MainActivity activity,
                               ThemePalette palette,
                               Handler[] handlerRef,
                               Runnable[] updateRef,
                               AlertDialog[] dialogRef,
                               Runnable openSignalHistory,
                               Runnable openGlossary) {
        stopLiveRef(handlerRef, updateRef);
        float d = activity.getResources().getDisplayMetrics().density;
        int pad = Math.round(16 * d);

        ScrollView scroll = new ScrollView(activity);
        LinearLayout box = UiComponents.column(activity);
        box.setPadding(pad, Math.round(8 * d), pad, Math.round(8 * d));
        scroll.addView(box);

        final SignalAnalytics.Metric[] selectedMetric = {SignalAnalytics.Metric.RSRP};
        LinearLayout metricRow = new LinearLayout(activity);
        metricRow.setOrientation(LinearLayout.HORIZONTAL);
        String[] mNames = {"RSRP", "RSRQ", "SINR"};
        SignalAnalytics.Metric[] mVals = {SignalAnalytics.Metric.RSRP, SignalAnalytics.Metric.RSRQ, SignalAnalytics.Metric.SINR};
        Button[] mBtns = new Button[3];
        for (int i = 0; i < 3; i++) {
            final int idx = i;
            Button b = new Button(activity);
            b.setText(mNames[i]);
            b.setAllCaps(false);
            b.setMinimumHeight(Math.round(48 * d));
            b.setTextSize(13);
            b.setStateListAnimator(null);
            b.setTag("preserve_text_color");
            mBtns[i] = b;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
            if (i < 2) lp.setMarginEnd(Math.round(6 * d));
            metricRow.addView(b, lp);
        }
        box.addView(metricRow);

        TextView summaryView = UiComponents.text(activity, activity.getString(R.string.ux_net_reading), 14, palette.ink, false);
        summaryView.setPadding(0, Math.round(10 * d), 0, Math.round(8 * d));
        box.addView(summaryView);

        LinearLayout chartSlot = UiComponents.column(activity);
        box.addView(chartSlot, new LinearLayout.LayoutParams(-1, -2));

        TextView noteView = UiComponents.text(activity, "", 12, palette.muted, false);
        noteView.setPadding(0, Math.round(6 * d), 0, 0);
        box.addView(noteView);

        AlertDialog dialog = UiComponents.dialogBuilder(activity, palette)
                .setTitle(activity.getString(R.string.polish_039))
                .setView(scroll)
                .setPositiveButton(R.string.ux_signals, (dlg, w) -> {
                    stopLiveRef(handlerRef, updateRef);
                    openSignalHistory.run();
                })
                .setNeutralButton(R.string.help_tab_glossary, (dlg, w) -> {
                    stopLiveRef(handlerRef, updateRef);
                    openGlossary.run();
                })
                .setNegativeButton(R.string.polish_052, (dlg, w) -> stopLiveRef(handlerRef, updateRef))
                .create();
        dialogRef[0] = dialog;
        dialog.setOnDismissListener(ignored -> {
            if (dialogRef[0] == dialog) dialogRef[0] = null;
            stopLiveRef(handlerRef, updateRef);
        });
        dialog.show();

        final var series = new SignalAnalytics.LiveSeries();
        final SignalAnalytics.Metric[] drawn = {null};
        final int[] minMax = {Integer.MAX_VALUE, Integer.MIN_VALUE};
        Runnable styleButtons = () -> {
            for (int i = 0; i < 3; i++) {
                boolean active = mVals[i] == selectedMetric[0];
                mBtns[i].setSelected(active);
                mBtns[i].setTextColor(active ? palette.onAccent : palette.ink);
                mBtns[i].setBackground(UiComponents.surface(activity, active ? palette.accent : palette.paper));
            }
        };
        styleButtons.run();

        Runnable refreshView = () -> {
            if (!dialog.isShowing() || activity.isDestroyed()) return;
            long nowElapsed = SystemClock.elapsedRealtime();
            long nowWall = System.currentTimeMillis();
            NetworkSnapshot snap = GuardService.snapshot;
            if (!GuardService.running || !snap.monitoring) {
                series.reset();
                drawn[0] = null;
                summaryView.setText(R.string.live_signal_stopped);
                noteView.setText(R.string.live_signal_idle_note);
                chartSlot.removeAllViews();
                return;
            }
            var assess = SignalQualityEvaluator.evaluate(snap, nowElapsed, 120_000L);
            boolean changed = series.accept(snap, nowElapsed, nowWall);
            var buffer = series.samples();
            minMax[0] = Integer.MAX_VALUE;
            minMax[1] = Integer.MIN_VALUE;
            for (var s : buffer) {
                Integer v = s.metricValue(selectedMetric[0]);
                if (v != null) {
                    minMax[0] = Math.min(minMax[0], v);
                    minMax[1] = Math.max(minMax[1], v);
                }
            }
            String rangeText = minMax[0] <= minMax[1]
                    ? "\n" + activity.getString(R.string.ux_net_session) + " · " + selectedMetric[0].name()
                        + " " + minMax[0] + " – " + minMax[1]
                    : "";
            String body = activity.getString(R.string.ux_net_carrier) + " · " + snap.carrier + "\n"
                    + activity.getString(R.string.ux_net_radio) + " · " + (current(snap.displayUpdatedElapsed, nowElapsed) ? snap.radioDetail : activity.getString(R.string.ux_unknown))
                    + " (" + source(activity, snap, nowElapsed) + ")\n"
                    + activity.getString(R.string.ux_net_quality) + " · " + GuardWidgetProvider.localizedQuality(activity, assess.quality())
                    + (assess.metricsDisagree() ? " (" + activity.getString(R.string.ux_net_diff) + ")" : "") + "\n"
                    + (current(snap.signalUpdatedElapsed, nowElapsed) ? measurements(activity, snap) : activity.getString(R.string.ux_unknown))
                    + rangeText + "\n"
                    + activity.getString(R.string.ux_net_fresh) + " · " + age(activity, snap.signalUpdatedElapsed, nowElapsed);
            if (!android.text.TextUtils.equals(summaryView.getText(), body)) summaryView.setText(body);
            int hint = switch (assess.quality()) {
                case STALE, UNAVAILABLE -> R.string.ux_signal_wait;
                default -> R.string.ux_signal_estimate;
            };
            String note = activity.getString(R.string.live_signal_fg_note, activity.getString(hint));
            if (!android.text.TextUtils.equals(noteView.getText(), note)) noteView.setText(note);

            if (!changed && drawn[0] == selectedMetric[0]) return;
            drawn[0] = selectedMetric[0];
            chartSlot.removeAllViews();
            List<SignalAnalytics.Sample> sameTech = buffer;
            long fromT = sameTech.isEmpty() ? nowWall - 30_000L : sameTech.get(0).time();
            long endT = Math.max(fromT + 1000L, nowWall);
            var segs = SignalAnalytics.splitSegments(sameTech, selectedMetric[0], 10_000L, 30);
            if (!segs.isEmpty()) {
                chartSlot.addView(Charts.signalLineChart(activity, segs, selectedMetric[0], fromT, endT,
                        palette.accent, palette.hairline, palette.muted,
                        activity.getString(R.string.polish_039) + " · " + selectedMetric[0].name(), Math.round(110 * d), null));
            }
        };

        for (int i = 0; i < 3; i++) {
            final int idx = i;
            mBtns[i].setOnClickListener(v -> {
                selectedMetric[0] = mVals[idx];
                styleButtons.run();
                refreshView.run();
            });
        }

        handlerRef[0] = new Handler(Looper.getMainLooper());
        updateRef[0] = new Runnable() {
            @Override public void run() {
                if (!dialog.isShowing() || activity.isDestroyed()) return;
                refreshView.run();
                handlerRef[0].postDelayed(this, 1000);
            }
        };
        handlerRef[0].post(updateRef[0]);
    }

    static void showLiveTraffic(MainActivity activity,
                                ThemePalette palette,
                                Handler[] handlerRef,
                                Runnable[] updateRef,
                                AlertDialog[] dialogRef) {
        stopLiveRef(handlerRef, updateRef);
        float d = activity.getResources().getDisplayMetrics().density;
        int pad = Math.round(16 * d);

        ScrollView scroll = new ScrollView(activity);
        LinearLayout box = UiComponents.column(activity);
        box.setPadding(pad, Math.round(8 * d), pad, Math.round(8 * d));
        scroll.addView(box);

        final boolean[] unitMbps = {true};
        Button unitBtn = new Button(activity);
        unitBtn.setAllCaps(false);
        unitBtn.setText(R.string.live_traffic_units_mbps);
        unitBtn.setMinimumHeight(Math.round(48 * d));
        unitBtn.setTextColor(palette.ink);
        unitBtn.setBackground(UiComponents.surface(activity, palette.paper));
        unitBtn.setStateListAnimator(null);
        box.addView(unitBtn);

        TextView summaryView = UiComponents.text(activity, activity.getString(R.string.ux_net_sampling), 14, palette.ink, false);
        summaryView.setPadding(0, Math.round(10 * d), 0, Math.round(8 * d));
        box.addView(summaryView);

        TextView dlLabel = UiComponents.text(activity, activity.getString(R.string.ux_net_download), 12, palette.muted, true);
        box.addView(dlLabel);
        LinearLayout dlSlot = UiComponents.column(activity);
        box.addView(dlSlot, new LinearLayout.LayoutParams(-1, -2));

        TextView ulLabel = UiComponents.text(activity, activity.getString(R.string.ux_net_upload), 12, palette.muted, true);
        ulLabel.setPadding(0, Math.round(8 * d), 0, 0);
        box.addView(ulLabel);
        LinearLayout ulSlot = UiComponents.column(activity);
        box.addView(ulSlot, new LinearLayout.LayoutParams(-1, -2));

        TextView noteView = UiComponents.text(activity,
                activity.getString(R.string.ux_net_passive),
                12, palette.muted, false);
        noteView.setPadding(0, Math.round(8 * d), 0, 0);
        box.addView(noteView);

        AlertDialog dialog = UiComponents.dialogBuilder(activity, palette)
                .setTitle(activity.getString(R.string.polish_038))
                .setView(scroll)
                .setNegativeButton(R.string.polish_052, (dlg, w) -> stopLiveRef(handlerRef, updateRef))
                .create();
        dialogRef[0] = dialog;
        dialog.setOnDismissListener(ignored -> {
            if (dialogRef[0] == dialog) dialogRef[0] = null;
            stopLiveRef(handlerRef, updateRef);
        });
        dialog.show();

        final long[] prevRx = {TrafficStats.getTotalRxBytes()};
        final long[] prevTx = {TrafficStats.getTotalTxBytes()};
        final long[] prevTime = {SystemClock.elapsedRealtime()};
        final long startElapsed = prevTime[0];
        final List<Double> dlSamples = new ArrayList<>();
        final List<Double> ulSamples = new ArrayList<>();
        final double[] peakMbps = {0.0, 0.0};
        final double[] sumMbps = {0.0, 0.0};
        final int[] sampleCount = {0};

        ConnectivityManager cm = activity.getSystemService(ConnectivityManager.class);
        unitBtn.setOnClickListener(v -> {
            unitMbps[0] = !unitMbps[0];
            unitBtn.setText(unitMbps[0] ? R.string.live_traffic_units_mbps : R.string.live_traffic_units_mbs);
        });

        handlerRef[0] = new Handler(Looper.getMainLooper());
        updateRef[0] = new Runnable() {
            @Override public void run() {
                if (!dialog.isShowing() || activity.isDestroyed()) return;
                long rx = TrafficStats.getTotalRxBytes();
                long tx = TrafficStats.getTotalTxBytes();
                long now = SystemClock.elapsedRealtime();
                long elapsed = now - prevTime[0];
                var transport = NetworkIntelligence.inspect(cm);

                if (rx < 0 || tx < 0 || prevRx[0] < 0 || prevTx[0] < 0 || elapsed <= 0 || rx < prevRx[0] || tx < prevTx[0]) {
                    summaryView.setText(activity.getString(R.string.live_traffic_reset, transport.activeTransport()));
                } else {
                    double dlBps = (rx - prevRx[0]) * 1000.0 / elapsed;
                    double ulBps = (tx - prevTx[0]) * 1000.0 / elapsed;
                    double dlMbps = dlBps * 8.0 / 1_000_000.0;
                    double ulMbps = ulBps * 8.0 / 1_000_000.0;
                    sampleCount[0]++;
                    sumMbps[0] += dlMbps;
                    sumMbps[1] += ulMbps;
                    peakMbps[0] = Math.max(peakMbps[0], dlMbps);
                    peakMbps[1] = Math.max(peakMbps[1], ulMbps);
                    dlSamples.add(dlMbps);
                    ulSamples.add(ulMbps);
                    if (dlSamples.size() > 30) dlSamples.remove(0);
                    if (ulSamples.size() > 30) ulSamples.remove(0);

                    double avgDl = sumMbps[0] / sampleCount[0];
                    double avgUl = sumMbps[1] / sampleCount[0];
                    long sessionSec = Math.max(1L, (now - startElapsed) / 1000L);
                    String down = activity.getString(R.string.ux_speed_down);
                    String up = activity.getString(R.string.ux_speed_up);
                    String fmtCur = unitMbps[0]
                            ? Formatters.formatSpeedMbps(dlMbps) + " " + down + " · " + Formatters.formatSpeedMbps(ulMbps) + " " + up
                            : formatMbPerSec(dlBps) + " " + down + " · " + formatMbPerSec(ulBps) + " " + up;
                    String fmtPeak = unitMbps[0]
                            ? Formatters.formatSpeedMbps(peakMbps[0]) + " " + down + " · " + Formatters.formatSpeedMbps(peakMbps[1]) + " " + up
                            : formatMbPerSec(peakMbps[0] * 125_000.0) + " " + down + " · " + formatMbPerSec(peakMbps[1] * 125_000.0) + " " + up;
                    String fmtAvg = unitMbps[0]
                            ? Formatters.formatSpeedMbps(avgDl) + " " + down + " · " + Formatters.formatSpeedMbps(avgUl) + " " + up
                            : formatMbPerSec(avgDl * 125_000.0) + " " + down + " · " + formatMbPerSec(avgUl * 125_000.0) + " " + up;

                    summaryView.setText(activity.getString(R.string.live_traffic_summary,
                            transport.conciseSummary(), fmtCur, fmtPeak, sessionSec, fmtAvg));

                    dlSlot.removeAllViews();
                    ulSlot.removeAllViews();
                    if (dlSamples.size() >= 2) {
                        dlSlot.addView(Charts.sparkline(activity, dlSamples, palette.accent, palette.hairline,
                                activity.getString(R.string.ux_net_download), Math.round(44 * d), 0.5));
                        ulSlot.addView(Charts.sparkline(activity, ulSamples, Charts.semanticColor(1, palette.dark), palette.hairline,
                                activity.getString(R.string.ux_net_upload), Math.round(44 * d), 0.5));
                    }
                }
                prevRx[0] = rx;
                prevTx[0] = tx;
                prevTime[0] = now;
                handlerRef[0].postDelayed(this, 1000);
            }
        };
        handlerRef[0].post(updateRef[0]);
    }

    private static String formatMbPerSec(double bytesPerSec) {
        return String.format(Locale.getDefault(), "%.2f MB/s", Math.max(0.0, bytesPerSec) / 1_000_000.0);
    }

    private static void stopLiveRef(Handler[] handlerRef, Runnable[] updateRef) {
        if (handlerRef[0] != null && updateRef[0] != null) handlerRef[0].removeCallbacks(updateRef[0]);
        handlerRef[0] = null;
        updateRef[0] = null;
    }

    static void showHomeLayoutDialog(MainActivity activity, ThemePalette palette, Runnable onChanged) {
        var prefs = GuardService.settings(activity);
        float d = activity.getResources().getDisplayMetrics().density;
        LinearLayout box = UiComponents.column(activity);
        box.setPadding(Math.round(18 * d), Math.round(10 * d), Math.round(18 * d), Math.round(4 * d));

        CheckBox compact = checkRow(activity, palette, activity.getString(R.string.ux_net_compact), prefs.getBoolean(GuardPrefs.KEY_HOME_COMPACT, false));
        CheckBox showToday = checkRow(activity, palette, activity.getString(R.string.ux_net_today), prefs.getBoolean(GuardPrefs.KEY_HOME_SHOW_TODAY, true));
        CheckBox showBudget = checkRow(activity, palette, activity.getString(R.string.ux_net_budget), prefs.getBoolean(GuardPrefs.KEY_HOME_SHOW_BUDGET, true));
        CheckBox showRecs = checkRow(activity, palette, activity.getString(R.string.ux_net_tips), true);
        boolean recOn = prefs.getBoolean("showAdaptiveTips", true);
        showRecs.setChecked(recOn);

        box.addView(compact);
        box.addView(showToday);
        box.addView(showBudget);
        box.addView(showRecs);
        box.addView(UiComponents.text(activity,
                activity.getString(R.string.ux_net_kept),
                12, palette.muted, false));

        UiComponents.dialogBuilder(activity, palette)
                .setTitle(R.string.ux_net_layout)
                .setView(box)
                .setPositiveButton(R.string.polish_055, (dlg, w) -> {
                    prefs.edit()
                            .putBoolean(GuardPrefs.KEY_HOME_COMPACT, compact.isChecked())
                            .putBoolean(GuardPrefs.KEY_HOME_SHOW_TODAY, showToday.isChecked())
                            .putBoolean(GuardPrefs.KEY_HOME_SHOW_BUDGET, showBudget.isChecked())
                            .putBoolean("showAdaptiveTips", showRecs.isChecked())
                            .apply();
                    onChanged.run();
                })
                .setNeutralButton(R.string.ux_net_reset, (dlg, w) -> {
                    prefs.edit()
                            .putBoolean(GuardPrefs.KEY_HOME_COMPACT, false)
                            .putBoolean(GuardPrefs.KEY_HOME_SHOW_TODAY, true)
                            .putBoolean(GuardPrefs.KEY_HOME_SHOW_BUDGET, true)
                            .putBoolean("showAdaptiveTips", true)
                            .apply();
                    onChanged.run();
                })
                .setNegativeButton(R.string.polish_054, null)
                .show();
    }

    private static CheckBox checkRow(Context c, ThemePalette palette, String label, boolean checked) {
        CheckBox cb = new CheckBox(c);
        cb.setText(label);
        cb.setChecked(checked);
        cb.setTextColor(palette.ink);
        cb.setMinimumHeight(Math.round(48 * c.getResources().getDisplayMetrics().density));
        return cb;
    }

    static String modeName(Context context, String stored) {
        for (var mode : com.guard5g.speedtest.SpeedTestProvider.DataMode.values()) {
            if (mode.label.equals(stored)) return context.getString(switch (mode) {
                case DATA_SAVER -> R.string.ux_saver;
                case BALANCED -> R.string.ux_balanced;
                case FULL -> R.string.ux_full;
            });
        }
        return stored == null || stored.isBlank() ? context.getString(R.string.ux_unknown) : stored;
    }

    private static String comparisonEntry(Context c, int title, History.SpeedTestEntry row) {
        String timestamp = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.MEDIUM).format(new Date(row.time()));
        String jitter = row.jitterMs() < 0 ? c.getString(R.string.ux_unknown)
                : String.format(Locale.getDefault(), "%.1f ms", row.jitterMs());
        return c.getString(title) + " · " + timestamp
                + "\n" + row.serverName() + " · " + modeName(c, row.mode()) + " · " + row.connectionType()
                + "\n" + c.getString(R.string.ux_speed_down) + " " + Formatters.formatSpeedMbps(row.downloadMbps())
                + "\n" + c.getString(R.string.ux_speed_up) + " " + Formatters.formatSpeedMbps(row.uploadMbps())
                + "\n" + c.getString(R.string.ux_speed_latency) + String.format(Locale.getDefault(), " %.1f ms", row.latencyMs())
                + " · " + c.getString(R.string.ux_speed_jitter) + " " + jitter
                + (row.notes() == null || row.notes().isBlank() ? "" : "\n" + row.notes());
    }

    static void showSpeedComparisonDialog(Context context, ThemePalette palette, List<History.SpeedTestEntry> tests) {
        String message = context.getString(R.string.ux_speed_min_two);
        if (tests != null && tests.size() >= 2) {
            var a = tests.get(0);
            var b = tests.get(1);
            boolean same = a.mode() != null && a.mode().equals(b.mode())
                    && a.serverUrl() != null && !a.serverUrl().isBlank() && a.serverUrl().equals(b.serverUrl())
                    && a.connectionType() != null && a.connectionType().equals(b.connectionType());
            message = context.getString(same ? R.string.ux_speed_same : R.string.ux_speed_different)
                    + "\n\n" + comparisonEntry(context, R.string.ux_speed_latest, a)
                    + "\n\n" + comparisonEntry(context, R.string.ux_speed_previous, b)
                    + "\n\n" + context.getString(R.string.ux_speed_delta)
                    + "\n" + context.getString(R.string.ux_speed_down)
                    + String.format(Locale.getDefault(), " %+.1f Mbps", a.downloadMbps() - b.downloadMbps())
                    + " · " + context.getString(R.string.ux_speed_up)
                    + String.format(Locale.getDefault(), " %+.1f Mbps", a.uploadMbps() - b.uploadMbps());
        }
        UiComponents.dialogBuilder(context, palette).setTitle(R.string.ux_speed_compare)
                .setMessage(message).setPositiveButton(R.string.polish_052, null).show();
    }
}
