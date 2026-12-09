package com.guard5g;

final class Policy {
    static final long DROP_DELAY = 5000;
    static final long RECOVERY_DELAY = 10000;
    private static final long COOLDOWN = 120000;
    private boolean armed;
    private boolean incident;
    private long deadline;
    private long lastAlert = -COOLDOWN;

    void reset() {
        armed = false;
        incident = false;
        deadline = 0;
    }

    long deadline() { return deadline; }
    boolean hasOpenIncident() { return incident; }

    String update(String radio, boolean eligible, long now) {
        return update(radio, eligible, now, DROP_DELAY, RECOVERY_DELAY);
    }

    static long snoozeDelay(long until, long wall) {
        return until > wall && until != Long.MAX_VALUE ? until - wall : 0;
    }

    static boolean fallbackReminderDue(boolean incidentOpen, boolean stayOn4g, boolean eligible,
                                       String reportedRadio, long now, long nextReminder) {
        return incidentOpen && !stayOn4g && eligible && "4G".equals(reportedRadio) && now >= nextReminder;
    }

    static boolean deferredFallbackDue(boolean pending, boolean quiet, boolean incidentOpen,
                                       boolean eligible, String reportedRadio) {
        return pending && !quiet && incidentOpen && eligible && "4G".equals(reportedRadio);
    }

    static boolean deferredOutageDue(boolean pending, boolean quiet, boolean enabled,
                                     boolean eligibleEnv, boolean offline) {
        return pending && !quiet && enabled && eligibleEnv && offline;
    }

    static boolean deferredRoamingDue(boolean pending, boolean quiet, boolean enabled,
                                      boolean eligibleEnv, boolean roaming, int subscription) {
        return pending && !quiet && enabled && eligibleEnv && roaming && subscription != -1;
    }

    static boolean outageDue(boolean enabled, boolean eligibleEnv, boolean offline,
                             long offlineSinceElapsed, long nowElapsed, long delayMs, boolean alerted) {
        return enabled && eligibleEnv && offline && !alerted
                && offlineSinceElapsed > 0 && nowElapsed - offlineSinceElapsed >= delayMs;
    }

    static boolean roamingAlertDue(boolean enabled, boolean eligibleEnv, boolean roaming,
                                   int subscription, int lastAlertedSub,
                                   long lastAlertAtElapsed, long nowElapsed) {
        if (!enabled || !eligibleEnv || !roaming || subscription == -1) return false;
        if (subscription == lastAlertedSub && nowElapsed - lastAlertAtElapsed < 6 * 3600_000L) return false;
        return true;
    }

    String update(String radio, boolean eligible, long now, long dropDelay, long recoveryDelay) {
        if (!eligible || (!radio.equals("5G") && !radio.equals("4G"))) {
            reset();
            return null;
        }
        if (radio.equals("5G")) {
            if (armed && !incident) {
                deadline = 0;
                return null;
            }
            if (deadline == 0) deadline = now + recoveryDelay;
            if (now < deadline) return null;
            boolean recovered = incident;
            reset();
            armed = true;
            return recovered ? "Recovered to reported 5G" : null;
        }
        if (!armed) {
            deadline = 0;
            return null;
        }
        if (incident) {
            deadline = 0;
            return null;
        }
        if (deadline == 0) deadline = now + dropDelay;
        if (now < deadline) return null;
        incident = true;
        deadline = 0;
        if (now - lastAlert < COOLDOWN) return "4G fallback · cooldown";
        lastAlert = now;
        return "Switched to 4G";
    }

    static boolean isQuiet(int minuteOfDay, int startMinute, int endMinute) {
        if (startMinute == endMinute) return false;
        if (startMinute < endMinute) return minuteOfDay >= startMinute && minuteOfDay < endMinute;
        return minuteOfDay >= startMinute || minuteOfDay < endMinute;
    }

    static long quietEndDelayMillis(java.time.ZonedDateTime now, int startMinute, int endMinute) {
        if (startMinute < 0 || startMinute >= 1440 || endMinute < 0 || endMinute >= 1440
                || startMinute == endMinute) return 0;
        int minuteOfDay = now.getHour() * 60 + now.getMinute();
        if (!isQuiet(minuteOfDay, startMinute, endMinute)) return 0;
        java.time.ZonedDateTime boundary = now.withHour(endMinute / 60).withMinute(endMinute % 60)
                .withSecond(0).withNano(0);
        if (startMinute > endMinute && minuteOfDay >= startMinute) boundary = boundary.plusDays(1);
        if (!boundary.isAfter(now)) boundary = boundary.plusDays(1);
        return java.time.Duration.between(now, boundary).toMillis();
    }

    void changedRadio() { deadline = 0; }
}
