package com.guard5g.history;

import com.guard5g.History;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Groups related incident events by incidentId while supporting legacy ungrouped records. */
public final class IncidentGroup {
    public enum LifecycleState { DETECTED, ALERT_POSTED, ALERT_SUPPRESSED, USER_ACKNOWLEDGED, RECOVERED, UNKNOWN }

    public final String incidentId;
    public final long startTime;
    public final Long endTime;
    public final String summaryTitle;
    public final String outcome;
    public final String suppression;
    public final Integer subscriptionId;
    public final LifecycleState lifecycleState;
    public final Integer beforeRsrp, beforeSinr, afterRsrp, afterSinr;
    public final String beforeSource, afterSource;
    public final Integer netValidated;
    public final List<History.Entry> timeline;

    public IncidentGroup(String incidentId, long startTime, Long endTime, String summaryTitle,
                         String outcome, String suppression, Integer subscriptionId,
                         List<History.Entry> timeline) {
        this(incidentId, startTime, endTime, summaryTitle, outcome, suppression, subscriptionId,
                LifecycleState.UNKNOWN, null, null, null, null, null, null, null, timeline);
    }

    public IncidentGroup(String incidentId, long startTime, Long endTime, String summaryTitle,
                         String outcome, String suppression, Integer subscriptionId,
                         LifecycleState lifecycleState, Integer beforeRsrp, Integer beforeSinr,
                         Integer afterRsrp, Integer afterSinr, String beforeSource, String afterSource,
                         Integer netValidated, List<History.Entry> timeline) {
        this.incidentId = incidentId;
        this.startTime = startTime;
        this.endTime = endTime;
        this.summaryTitle = summaryTitle;
        this.outcome = outcome;
        this.suppression = suppression;
        this.subscriptionId = subscriptionId;
        this.lifecycleState = lifecycleState;
        this.beforeRsrp = beforeRsrp;
        this.beforeSinr = beforeSinr;
        this.afterRsrp = afterRsrp;
        this.afterSinr = afterSinr;
        this.beforeSource = beforeSource;
        this.afterSource = afterSource;
        this.netValidated = netValidated;
        this.timeline = timeline;
    }

    public static List<IncidentGroup> group(List<History.Entry> entries) {
        Map<String, List<History.Entry>> byId = new LinkedHashMap<>();
        List<History.Entry> standalone = new ArrayList<>();
        for (History.Entry e : entries) {
            if (e.incidentId() != null && !e.incidentId().isEmpty()) {
                byId.computeIfAbsent(e.incidentId(), k -> new ArrayList<>()).add(e);
            } else {
                standalone.add(e);
            }
        }

        List<IncidentGroup> groups = new ArrayList<>();
        for (var entry : byId.entrySet()) {
            List<History.Entry> items = new ArrayList<>(entry.getValue());
            items.sort((a, b) -> Long.compare(a.time(), b.time()));
            long start = items.get(0).time();
            Long end = null;
            String title = items.get(0).title();
            String suppression = null;
            Integer sub = null;
            boolean recovered = false;
            boolean sawFallback = false;
            String userAction = null;
            Integer bRsrp = null, bSinr = null, aRsrp = null, aSinr = null, netVal = null;
            String bSource = null, aSource = null;
            for (History.Entry item : items) {
                if ("fallback_alert".equals(item.eventType())) {
                    sawFallback = true;
                    title = item.title();
                    start = item.time();
                    if (item.end() != null) end = item.end();
                    bRsrp = item.sigRsrp();
                    bSinr = item.sigSinr();
                    bSource = item.sigSource();
                    if (item.netValidated() != null) netVal = item.netValidated();
                }
                if ("recovery_alert".equals(item.eventType())) {
                    recovered = true;
                    if (end == null) end = item.time();
                    aRsrp = item.sigRsrp();
                    aSinr = item.sigSinr();
                    aSource = item.sigSource();
                    if (item.netValidated() != null) netVal = item.netValidated();
                }
                if ("user_action".equals(item.eventType())) {
                    userAction = item.title();
                }
                if (item.suppression() != null) suppression = item.suppression();
                if (sub == null && item.subscription() != null) sub = item.subscription();
            }
            LifecycleState lc = recovered ? LifecycleState.RECOVERED
                    : userAction != null ? LifecycleState.USER_ACKNOWLEDGED
                    : suppression != null ? LifecycleState.ALERT_SUPPRESSED
                    : sawFallback ? LifecycleState.ALERT_POSTED
                    : end != null ? LifecycleState.DETECTED : LifecycleState.UNKNOWN;
            String outcome = recovered && userAction != null ? userAction + " - Recovered to 5G"
                    : recovered ? "Recovered to 5G"
                    : userAction != null ? userAction
                    : suppression != null ? suppression
                    : end != null ? "Closed" : "Open or interrupted";
            groups.add(new IncidentGroup(entry.getKey(), start, end, title, outcome, suppression, sub,
                    lc, bRsrp, bSinr, aRsrp, aSinr, bSource, aSource, netVal, items));
        }

        for (History.Entry item : standalone) {
            LifecycleState lc = "recovery_alert".equals(item.eventType()) ? LifecycleState.RECOVERED
                    : item.suppression() != null ? LifecycleState.ALERT_SUPPRESSED
                    : "fallback_alert".equals(item.eventType()) ? LifecycleState.ALERT_POSTED
                    : LifecycleState.UNKNOWN;
            groups.add(new IncidentGroup(null, item.time(), item.end(), item.title(),
                    item.suppression(), item.suppression(), item.subscription(),
                    lc, item.sigRsrp(), item.sigSinr(), null, null, item.sigSource(), null,
                    item.netValidated(), List.of(item)));
        }

        groups.sort((a, b) -> Long.compare(b.startTime, a.startTime));
        return groups;
    }
}
