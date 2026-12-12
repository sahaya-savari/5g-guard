package com.guard5g;

import androidx.appcompat.app.AlertDialog;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import android.content.Context;
import android.net.ConnectivityManager;
import android.net.TrafficStats;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.InputType;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import com.guard5g.analytics.SignalAnalytics;
import com.guard5g.analytics.SignalQualityEvaluator;
import com.guard5g.budget.MobilePlanStore;
import com.guard5g.net.NetworkIntelligence;
import com.guard5g.preferences.GuardPrefs;
import com.guard5g.ui.Charts;
import com.guard5g.ui.DialogHelper;
import com.guard5g.ui.ThemePalette;
import com.guard5g.ui.UiComponents;
import com.guard5g.util.Formatters;
import java.text.DateFormat;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Interactive dialogs for Network Intelligence, Live Signal, Live Traffic, Mobile Plans, and Home Customization. */
final class NetworkDialogs {
    private NetworkDialogs() { }

    static void showConnectionInfo(Context context, ThemePalette palette) {
        ConnectivityManager cm = context.getSystemService(ConnectivityManager.class);
        NetworkIntelligence.TransportState t = NetworkIntelligence.inspect(cm);
        NetworkSnapshot snap = GuardService.snapshot;
        boolean running = GuardService.running;
        long nowElapsed = SystemClock.elapsedRealtime();

        String body = "Active internet transport\n"
                + "- Path: " + t.activeTransport() + "\n"
                + "- Internet capability: " + (t.internetCapability() ? "Yes" : "No") + "\n"
                + "- Validated by Android: " + (t.validated() ? "Yes" : "No")
                + (t.captivePortal() ? " (Captive portal sign-in required)" : "") + "\n"
                + "- Metered: " + (t.metered() ? "Yes" : "No (unmetered)") + "\n"
                + "- VPN transport indicated: " + (t.vpnDetected() ? "Yes" : "No") + "\n"
                + "- IPv4 / IPv6: " + (t.ipv4Available() ? "IPv4 yes" : "IPv4 no")
                + " | " + (t.ipv6Available() ? "IPv6 yes" : "IPv6 no") + "\n"
                + "- DNS / Private DNS: " + (t.dnsAvailable() ? "Configured" : "None reported")
                + " (" + t.privateDnsStatus() + ")\n\n"
                + "Cellular radio reported\n"
                + "- Monitoring: " + (running ? "Active" : "Off") + "\n"
                + "- Carrier & SIM: " + (running ? snap.carrier : "Unavailable (monitoring off)") + "\n"
                + "- Radio state: " + snap.radioDetail + "\n"
                + "- Roaming: " + (running ? (snap.roaming ? "Yes" : "Home network") : "Unavailable") + "\n"
                + "- Callback freshness: " + (running ? NetworkSnapshot.formatDetailedFreshness(snap, nowElapsed) : "Not monitoring") + "\n\n"
                + "Note: A phone may report 5G cellular coverage while active internet transfers travel over Wi-Fi or VPN.";

        UiComponents.dialogBuilder(context, palette)
                .setTitle("Connection information")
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

        TextView summaryView = UiComponents.text(activity, "Reading cellular signal...", 14, palette.ink, false);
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
                .setPositiveButton("Signal history", (dlg, w) -> {
                    stopLiveRef(handlerRef, updateRef);
                    openSignalHistory.run();
                })
                .setNeutralButton("Glossary", (dlg, w) -> {
                    stopLiveRef(handlerRef, updateRef);
                    openGlossary.run();
                })
                .setNegativeButton("Stop", (dlg, w) -> stopLiveRef(handlerRef, updateRef))
                .create();
        dialogRef[0] = dialog;
        dialog.setOnDismissListener(ignored -> {
            if (dialogRef[0] == dialog) dialogRef[0] = null;
            stopLiveRef(handlerRef, updateRef);
        });
        dialog.show();

        final List<SignalAnalytics.Sample> buffer = new ArrayList<>();
        final int[] minMax = {Integer.MAX_VALUE, Integer.MIN_VALUE};
        Runnable styleButtons = () -> {
            for (int i = 0; i < 3; i++) {
                boolean active = mVals[i] == selectedMetric[0];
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
            if (!GuardService.running) {
                summaryView.setText(R.string.live_signal_stopped);
                noteView.setText(R.string.live_signal_idle_note);
                chartSlot.removeAllViews();
                return;
            }
            var assess = SignalQualityEvaluator.evaluate(snap, nowElapsed, 120_000L);
            String tech = NetworkSnapshot.techGroup(snap.signalSource);
            if (!"Unavailable".equals(tech)) {
                buffer.add(new SignalAnalytics.Sample(nowWall, tech, snap.signalSource.name(),
                        snap.rsrpDbm, snap.rsrqDb, snap.sinrDb, snap.signalLevel, 0L, snap.subscriptionId));
                if (buffer.size() > 30) buffer.remove(0);
            }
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
                    ? "\nSession " + selectedMetric[0].name() + " range: " + minMax[0] + " to " + minMax[1]
                    : "";
            String body = "Carrier: " + snap.carrier + "\n"
                    + "Radio: " + snap.radioDetail + " (" + NetworkSnapshot.sourceLabel(snap.signalSource, snap.radioDetail) + ")\n"
                    + "Quality: " + GuardWidgetProvider.localizedQuality(activity, assess.quality())
                    + (assess.metricsDisagree() ? " (Power/quality diverge)" : "") + "\n"
                    + "Current: " + NetworkSnapshot.formatSignal(snap.rsrpDbm, snap.rsrqDb, snap.sinrDb)
                    + rangeText + "\n"
                    + "Updated: " + NetworkSnapshot.formatFreshness(snap.updatedWall, nowWall);
            summaryView.setText(body);
            noteView.setText(activity.getString(R.string.live_signal_fg_note, assess.detailNote()));

            chartSlot.removeAllViews();
            List<SignalAnalytics.Sample> sameTech = SignalAnalytics.filterByTech(buffer, tech);
            long fromT = sameTech.isEmpty() ? nowWall - 30_000L : sameTech.get(0).time();
            long endT = Math.max(fromT + 1000L, nowWall);
            var segs = SignalAnalytics.splitSegments(sameTech, selectedMetric[0], 10_000L, 30);
            if (!segs.isEmpty()) {
                chartSlot.addView(Charts.signalLineChart(activity, segs, selectedMetric[0], fromT, endT,
                        palette.accent, palette.hairline, palette.muted,
                        "Live " + selectedMetric[0].name() + " trend", Math.round(110 * d), null));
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

        TextView summaryView = UiComponents.text(activity, "Sampling device traffic...", 14, palette.ink, false);
        summaryView.setPadding(0, Math.round(10 * d), 0, Math.round(8 * d));
        box.addView(summaryView);

        TextView dlLabel = UiComponents.text(activity, "Download trend", 12, palette.muted, true);
        box.addView(dlLabel);
        LinearLayout dlSlot = UiComponents.column(activity);
        box.addView(dlSlot, new LinearLayout.LayoutParams(-1, -2));

        TextView ulLabel = UiComponents.text(activity, "Upload trend", 12, palette.muted, true);
        ulLabel.setPadding(0, Math.round(8 * d), 0, 0);
        box.addView(ulLabel);
        LinearLayout ulSlot = UiComponents.column(activity);
        box.addView(ulSlot, new LinearLayout.LayoutParams(-1, -2));

        TextView noteView = UiComponents.text(activity,
                "Passive total device interface counters across active transports; this is not an internet speed test.",
                12, palette.muted, false);
        noteView.setPadding(0, Math.round(8 * d), 0, 0);
        box.addView(noteView);

        AlertDialog dialog = UiComponents.dialogBuilder(activity, palette)
                .setTitle(activity.getString(R.string.polish_038))
                .setView(scroll)
                .setNegativeButton("Stop", (dlg, w) -> stopLiveRef(handlerRef, updateRef))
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
                    String fmtCur = unitMbps[0]
                            ? Formatters.formatSpeedMbps(dlMbps) + " down | " + Formatters.formatSpeedMbps(ulMbps) + " up"
                            : formatMbPerSec(dlBps) + " down | " + formatMbPerSec(ulBps) + " up";
                    String fmtPeak = unitMbps[0]
                            ? Formatters.formatSpeedMbps(peakMbps[0]) + " down | " + Formatters.formatSpeedMbps(peakMbps[1]) + " up"
                            : formatMbPerSec(peakMbps[0] * 125_000.0) + " down | " + formatMbPerSec(peakMbps[1] * 125_000.0) + " up";
                    String fmtAvg = unitMbps[0]
                            ? Formatters.formatSpeedMbps(avgDl) + " down | " + Formatters.formatSpeedMbps(avgUl) + " up"
                            : formatMbPerSec(avgDl * 125_000.0) + " down | " + formatMbPerSec(avgUl * 125_000.0) + " up";

                    summaryView.setText(activity.getString(R.string.live_traffic_summary,
                            transport.conciseSummary(), fmtCur, fmtPeak, sessionSec, fmtAvg));

                    dlSlot.removeAllViews();
                    ulSlot.removeAllViews();
                    if (dlSamples.size() >= 2) {
                        dlSlot.addView(Charts.sparkline(activity, dlSamples, palette.accent, palette.hairline,
                                "Download rate sparkline", Math.round(44 * d)));
                        ulSlot.addView(Charts.sparkline(activity, ulSamples, Charts.semanticColor(1, palette.dark), palette.hairline,
                                "Upload rate sparkline", Math.round(44 * d)));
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

    static void showMobilePlanDialog(MainActivity activity, ThemePalette palette, Runnable onSaved) {
        var prefs = GuardService.settings(activity);
        var current = MobilePlanStore.load(prefs);
        float d = activity.getResources().getDisplayMetrics().density;

        ScrollView scroll = new ScrollView(activity);
        LinearLayout form = UiComponents.column(activity);
        form.setPadding(Math.round(18 * d), Math.round(10 * d), Math.round(18 * d), Math.round(4 * d));
        scroll.addView(form);

        MobilePlanStore.PlanType[] types = MobilePlanStore.PlanType.values();
        String[] typeLabels = new String[types.length];
        int[] chosenIdx = {0};
        for (int i = 0; i < types.length; i++) {
            typeLabels[i] = types[i].label;
            if (types[i] == current.type()) chosenIdx[0] = i;
        }
        Button typeBtn = new Button(activity);
        typeBtn.setAllCaps(false);
        typeBtn.setText(activity.getString(R.string.plan_type_label, typeLabels[chosenIdx[0]]));
        typeBtn.setMinimumHeight(Math.round(48 * d));
        typeBtn.setTextColor(palette.ink);
        typeBtn.setBackground(UiComponents.surface(activity, palette.paper));
        typeBtn.setStateListAnimator(null);
        form.addView(typeBtn);
        int padTop = Math.round(8 * d);
        TextView noneHint = UiComponents.text(activity, activity.getString(R.string.plan_select_prompt), 13, palette.muted, false);
        noneHint.setPadding(0, padTop, 0, 0);
        form.addView(noneHint);

        LinearLayout dailyBox = UiComponents.column(activity);
        EditText dailyIn = labeledInput(activity, palette, dailyBox, "Daily allowance (decimal MB, 0 = none)", "0", InputType.TYPE_CLASS_NUMBER, current.dailyAllowanceMb() > 0 ? String.valueOf(current.dailyAllowanceMb()) : "", padTop);
        form.addView(dailyBox);

        LinearLayout cycleBox = UiComponents.column(activity);
        EditText cycleIn = labeledInput(activity, palette, cycleBox, "Cycle / monthly allowance (decimal MB, 0 = none)", "0", InputType.TYPE_CLASS_NUMBER, current.cycleAllowanceMb() > 0 ? String.valueOf(current.cycleAllowanceMb()) : "", padTop);
        EditText resetDayIn = labeledInput(activity, palette, cycleBox, "Billing reset day of month (1-31)", "1", InputType.TYPE_CLASS_NUMBER, String.valueOf(current.resetDay()), padTop);
        form.addView(cycleBox);

        LinearLayout commonBox = UiComponents.column(activity);
        EditText validityIn = labeledInput(activity, palette, commonBox, "Validity period (days, 1-366)", "28", InputType.TYPE_CLASS_NUMBER, String.valueOf(current.validityDays()), padTop);
        EditText warnIn = labeledInput(activity, palette, commonBox, "Notify when % of limit is used (10-99)", "80", InputType.TYPE_CLASS_NUMBER, String.valueOf(current.warnPercent()), padTop);
        form.addView(commonBox);

        LinearLayout advBox = UiComponents.column(activity);
        advBox.setVisibility(View.GONE);
        EditText nameIn = labeledInput(activity, palette, advBox, "Plan name (optional)", "e.g. Unlimited 5G 2GB/day", InputType.TYPE_CLASS_TEXT, current.planName(), padTop);
        EditText notesIn = labeledInput(activity, palette, advBox, "Plan note (optional)", "e.g. Unlimited 5G note", InputType.TYPE_CLASS_TEXT, current.notes(), padTop);
        Button advToggle = new Button(activity);
        advToggle.setAllCaps(false);
        advToggle.setText(R.string.plan_advanced_toggle);
        advToggle.setMinimumHeight(Math.round(48 * d));
        advToggle.setTextColor(palette.accent);
        advToggle.setBackground(UiComponents.surface(activity, palette.paper));
        advToggle.setStateListAnimator(null);
        LinearLayout.LayoutParams advLp = new LinearLayout.LayoutParams(-1, -2);
        advLp.topMargin = padTop;
        advToggle.setOnClickListener(v -> advBox.setVisibility(advBox.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE));
        form.addView(advToggle, advLp);
        form.addView(advBox);

        Runnable syncPlanFields = () -> {
            MobilePlanStore.PlanType t = types[chosenIdx[0]];
            boolean isNone = t == MobilePlanStore.PlanType.NONE;
            boolean showDaily = t == MobilePlanStore.PlanType.FIXED_DAILY || t == MobilePlanStore.PlanType.UNLIMITED_5G_DAILY;
            boolean showCycle = t == MobilePlanStore.PlanType.FIXED_MONTHLY || t == MobilePlanStore.PlanType.CUSTOM_CYCLE;
            noneHint.setVisibility(isNone ? View.VISIBLE : View.GONE);
            dailyBox.setVisibility(showDaily ? View.VISIBLE : View.GONE);
            cycleBox.setVisibility(showCycle ? View.VISIBLE : View.GONE);
            commonBox.setVisibility(isNone ? View.GONE : View.VISIBLE);
            advToggle.setVisibility(isNone ? View.GONE : View.VISIBLE);
            if (isNone) advBox.setVisibility(View.GONE);
        };
        syncPlanFields.run();
        typeBtn.setOnClickListener(v -> UiComponents.dialogBuilder(activity, palette)
                .setTitle("Select plan type")
                .setSingleChoiceItems(typeLabels, chosenIdx[0], (dlg, w) -> {
                    chosenIdx[0] = w;
                    typeBtn.setText(activity.getString(R.string.plan_type_label, typeLabels[w]));
                    syncPlanFields.run();
                    dlg.dismiss();
                }).show());

        TextView disclaimer = UiComponents.text(activity,
                "All plan calculations compare local Android device usage against your entered allowance. Does not read carrier billing or SMS.",
                12, palette.muted, false);
        disclaimer.setPadding(0, padTop, 0, 0);
        form.addView(disclaimer);

        AlertDialog dialog = UiComponents.dialogBuilder(activity, palette)
                .setTitle("Mobile plan assistant")
                .setView(scroll)
                .setPositiveButton(R.string.polish_055, null)
                .setNeutralButton(R.string.help_why_btn, (d2, w) -> DialogHelper.showWhyThisDialog(
                        activity, R.string.help_why_plan_title, R.string.help_why_plan_body, null, null))
                .setNegativeButton(R.string.polish_054, null)
                .create();
        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            long dailyMb = parseNonNeg(dailyIn, 0L);
            long cycleMb = parseNonNeg(cycleIn, 0L);
            long valRaw = parseNonNeg(validityIn, -1L);
            if (valRaw < 1 || valRaw > 366) {
                validityIn.setError("Enter 1 to 366 days");
                validityIn.requestFocus();
                return;
            }
            long resetRaw = parseNonNeg(resetDayIn, -1L);
            if (resetRaw < 1 || resetRaw > 31) {
                resetDayIn.setError("Enter day 1 to 31");
                resetDayIn.requestFocus();
                return;
            }
            long warnRaw = parseNonNeg(warnIn, -1L);
            if (warnRaw < 10 || warnRaw > 99) {
                warnIn.setError("Enter 10% to 99%");
                warnIn.requestFocus();
                return;
            }
            MobilePlanStore.save(prefs, new MobilePlanStore.PlanConfig(
                    types[chosenIdx[0]], nameIn.getText().toString(), dailyMb, cycleMb, (int) valRaw,
                    LocalDate.now().toEpochDay(), (int) resetRaw, current.resetHour(), (int) warnRaw,
                    current.subscriptionId(), notesIn.getText().toString()));
            if (GuardService.running) {
                activity.startService(new android.content.Intent(activity, GuardService.class).setAction(GuardService.REFRESH_BUDGET));
            }
            dialog.dismiss();
            onSaved.run();
        }));
        dialog.show();
    }

    private static EditText labeledInput(MainActivity activity, ThemePalette palette, LinearLayout form,
                                         String label, String hint, int inputType, String value, int padTop) {
        TextInputLayout til = new TextInputLayout(activity, null,
                com.google.android.material.R.attr.textInputOutlinedStyle);
        til.setBoxBackgroundMode(TextInputLayout.BOX_BACKGROUND_OUTLINE);
        til.setHint(label);
        til.setPlaceholderText(hint);
        til.setBoxStrokeColor(palette.accent);
        til.setHintTextColor(android.content.res.ColorStateList.valueOf(palette.muted));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = padTop;
        TextInputEditText et = new TextInputEditText(til.getContext());
        et.setInputType(inputType);
        et.setTextColor(palette.ink);
        if (value != null && !value.isEmpty()) et.setText(value);
        til.addView(et, new LinearLayout.LayoutParams(-1, -2));
        form.addView(til, lp);
        return et;
    }

    private static long parseNonNeg(EditText et, long fallback) {
        String s = et.getText() == null ? "" : et.getText().toString().trim();
        if (s.isEmpty()) return fallback;
        try { return Math.max(0L, Long.parseLong(s)); }
        catch (NumberFormatException ignored) { return fallback; }
    }

    static void showHomeLayoutDialog(MainActivity activity, ThemePalette palette, Runnable onChanged) {
        var prefs = GuardService.settings(activity);
        float d = activity.getResources().getDisplayMetrics().density;
        LinearLayout box = UiComponents.column(activity);
        box.setPadding(Math.round(18 * d), Math.round(10 * d), Math.round(18 * d), Math.round(4 * d));

        CheckBox compact = checkRow(activity, palette, "Compact connection summary", prefs.getBoolean(GuardPrefs.KEY_HOME_COMPACT, false));
        CheckBox showToday = checkRow(activity, palette, "Show Today's connection card", prefs.getBoolean(GuardPrefs.KEY_HOME_SHOW_TODAY, true));
        CheckBox showBudget = checkRow(activity, palette, "Show Data usage & plan card", prefs.getBoolean(GuardPrefs.KEY_HOME_SHOW_BUDGET, true));
        CheckBox showRecs = checkRow(activity, palette, "Show optional adaptive tips", true);
        boolean recOn = prefs.getBoolean("showAdaptiveTips", true);
        showRecs.setChecked(recOn);

        box.addView(compact);
        box.addView(showToday);
        box.addView(showBudget);
        box.addView(showRecs);
        box.addView(UiComponents.text(activity,
                "Monitoring controls, health checks, and safety warnings stay visible so critical alerts cannot be hidden.",
                12, palette.muted, false));

        UiComponents.dialogBuilder(activity, palette)
                .setTitle("Home dashboard layout")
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
                .setNeutralButton("Reset default", (dlg, w) -> {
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

    static void showSpeedComparisonDialog(Context context, ThemePalette palette, List<History.SpeedTestEntry> tests) {
        if (tests == null || tests.size() < 2) {
            UiComponents.dialogBuilder(context, palette)
                    .setTitle("Compare speed tests")
                    .setMessage("Run at least two speed tests to compare Download, Upload, Latency, Jitter, Server, Mode, and Transport differences side by side.")
                    .setPositiveButton(R.string.polish_052, null)
                    .show();
            return;
        }
        History.SpeedTestEntry a = tests.get(0);
        History.SpeedTestEntry b = tests.get(1);
        double dlDiff = a.downloadMbps() - b.downloadMbps();
        double ulDiff = a.uploadMbps() - b.uploadMbps();
        String sameCond = a.mode().equals(b.mode()) && a.serverUrl().equals(b.serverUrl()) && a.connectionType().equals(b.connectionType())
                ? "Compatible conditions (same server, mode, and transport)."
                : "Different conditions detected (server, mode, or connection changed - compare cautiously).";
        String msg = "Latest (#1): " + DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(new Date(a.time()))
                + (a.notes() != null && !a.notes().isBlank() ? " [" + a.notes() + "]" : "")
                + "\nDL " + Formatters.formatSpeedMbps(a.downloadMbps())
                + " | UL " + Formatters.formatSpeedMbps(a.uploadMbps())
                + " | " + String.format(Locale.getDefault(), "%.0f ms", a.latencyMs())
                + "\n(" + a.connectionType() + " - " + a.mode() + " - " + a.serverName() + ")\n\n"
                + "Previous (#2): " + DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(new Date(b.time()))
                + (b.notes() != null && !b.notes().isBlank() ? " [" + b.notes() + "]" : "")
                + "\nDL " + Formatters.formatSpeedMbps(b.downloadMbps())
                + " | UL " + Formatters.formatSpeedMbps(b.uploadMbps())
                + " | " + String.format(Locale.getDefault(), "%.0f ms", b.latencyMs())
                + "\n(" + b.connectionType() + " - " + b.mode() + " - " + b.serverName() + ")\n\n"
                + "Difference (#1 vs #2): DL " + (dlDiff >= 0 ? "+" : "") + String.format(Locale.getDefault(), "%.1f Mbps", dlDiff)
                + ", UL " + (ulDiff >= 0 ? "+" : "") + String.format(Locale.getDefault(), "%.1f Mbps", ulDiff)
                + "\n\n" + sameCond;

        UiComponents.dialogBuilder(context, palette)
                .setTitle("Speed test comparison")
                .setMessage(msg)
                .setPositiveButton(R.string.polish_052, null)
                .show();
    }
}
