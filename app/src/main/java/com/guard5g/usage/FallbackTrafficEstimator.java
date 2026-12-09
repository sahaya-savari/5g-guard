package com.guard5g.usage;

/** Estimates aggregate mobile bytes transferred during an open fallback incident. */
public final class FallbackTrafficEstimator {
    private boolean active;
    private boolean valid;
    private long lastMobileTotal;
    private long accumulatedBytes;

    public void start(long rxBytes, long txBytes) {
        long total = safeSum(rxBytes, txBytes);
        active = true;
        if (total < 0) {
            valid = false;
            lastMobileTotal = -1L;
            accumulatedBytes = -1L;
        } else {
            valid = true;
            lastMobileTotal = total;
            accumulatedBytes = 0L;
        }
    }

    public void sample(long rxBytes, long txBytes, boolean onValidatedMobile) {
        if (!active || !valid) return;
        long total = safeSum(rxBytes, txBytes);
        if (total < 0 || total < lastMobileTotal) {
            valid = false;
            accumulatedBytes = -1L;
            return;
        }
        if (onValidatedMobile) {
            accumulatedBytes += (total - lastMobileTotal);
        }
        lastMobileTotal = total;
    }

    public long finishAndReset() {
        long result = active && valid ? accumulatedBytes : -1L;
        active = false;
        valid = false;
        lastMobileTotal = 0L;
        accumulatedBytes = 0L;
        return result;
    }

    public boolean isActive() {
        return active;
    }

    private static long safeSum(long rx, long tx) {
        if (rx < 0 || tx < 0 || rx > Long.MAX_VALUE - tx) return -1L;
        return rx + tx;
    }
}
