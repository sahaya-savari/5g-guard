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

    String update(String radio, boolean eligible, long now) {
        if (!eligible || (!radio.equals("5G") && !radio.equals("4G"))) {
            reset();
            return null;
        }
        if (radio.equals("5G")) {
            if (armed && !incident) {
                deadline = 0;
                return null;
            }
            if (deadline == 0) deadline = now + RECOVERY_DELAY;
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
        if (deadline == 0) deadline = now + DROP_DELAY;
        if (now < deadline) return null;
        incident = true;
        deadline = 0;
        if (now - lastAlert < COOLDOWN) return "4G fallback · cooldown";
        lastAlert = now;
        return "Switched to 4G";
    }

    void changedRadio() { deadline = 0; }
}
