package com.guard5g.analytics;

import com.guard5g.NetworkSnapshot;

/** Approximate, technology-aware cellular signal quality evaluation. */
public final class SignalQualityEvaluator {
    public enum Quality { STRONG, GOOD, FAIR, WEAK, UNAVAILABLE, STALE }

    public record Assessment(
            Quality quality,
            String sourceLabel,
            boolean metricsDisagree,
            String detailNote
    ) { }

    private SignalQualityEvaluator() { }

    public static Assessment evaluate(NetworkSnapshot snap, long nowElapsed, long staleThresholdMs) {
        if (snap == null || !snap.monitoring || snap.signalUpdatedElapsed <= 0 || snap.signalUpdatedElapsed > nowElapsed) {
            return new Assessment(Quality.UNAVAILABLE, "Unavailable", false,
                    "Start monitoring to inspect Android-reported cellular signal callbacks.");
        }
        if (NetworkSnapshot.isStale(snap.signalUpdatedElapsed, nowElapsed, staleThresholdMs)) {
            return new Assessment(Quality.STALE,
                    NetworkSnapshot.sourceLabel(snap.signalSource, snap.radioDetail),
                    false,
                    "No recent signal callback has arrived; cached values may be outdated.");
        }
        return evaluateValues(snap.rsrpDbm, snap.rsrqDb, snap.sinrDb, snap.signalLevel,
                snap.signalSource, snap.radioDetail);
    }

    public static Assessment evaluateValues(int rsrpDbm, int rsrqDb, int sinrDb, int androidLevel,
                                            NetworkSnapshot.MeasurementSource source, String radioDetail) {
        String srcLabel = NetworkSnapshot.sourceLabel(source, radioDetail);
        if (source == NetworkSnapshot.MeasurementSource.UNAVAILABLE
                || (rsrpDbm == NetworkSnapshot.UNAVAILABLE && rsrqDb == NetworkSnapshot.UNAVAILABLE
                && sinrDb == NetworkSnapshot.UNAVAILABLE && androidLevel < 0)) {
            return new Assessment(Quality.UNAVAILABLE, srcLabel, false,
                    "Android did not report signal metrics for this connection or idle radio state.");
        }

        boolean nr = source == NetworkSnapshot.MeasurementSource.NR_SS
                || source == NetworkSnapshot.MeasurementSource.NR_CSI;
        // Approximate ranges only; device antennas and carrier bands differ.
        int powerScore = -1;
        if (rsrpDbm != NetworkSnapshot.UNAVAILABLE) {
            if (nr) {
                powerScore = rsrpDbm >= -88 ? 4 : rsrpDbm >= -100 ? 3 : rsrpDbm >= -112 ? 2 : 1;
            } else {
                powerScore = rsrpDbm >= -90 ? 4 : rsrpDbm >= -102 ? 3 : rsrpDbm >= -112 ? 2 : 1;
            }
        } else if (androidLevel >= 0) {
            powerScore = Math.min(4, androidLevel + 1);
        }

        int qualityScore = -1;
        if (sinrDb != NetworkSnapshot.UNAVAILABLE) {
            qualityScore = sinrDb >= 15 ? 4 : sinrDb >= 8 ? 3 : sinrDb >= 2 ? 2 : 1;
        } else if (rsrqDb != NetworkSnapshot.UNAVAILABLE) {
            qualityScore = rsrqDb >= -10 ? 4 : rsrqDb >= -14 ? 3 : rsrqDb >= -17 ? 2 : 1;
        }

        boolean disagree = powerScore > 0 && qualityScore > 0 && Math.abs(powerScore - qualityScore) >= 2;
        String note;
        if (disagree && powerScore > qualityScore) {
            note = "Strong received signal power, but higher noise or interference may limit throughput.";
        } else if (disagree) {
            note = "Lower signal power, but clean channel conditions with low interference.";
        } else {
            note = "Approximate guide only; signal quality does not guarantee carrier speed or congestion levels.";
        }

        int combined = powerScore > 0 && qualityScore > 0 ? (powerScore + qualityScore) / 2
                : Math.max(powerScore, qualityScore);
        if (androidLevel >= 0 && powerScore > 0) {
            // Blend gently with Android's bar level if available without overriding severe interference.
            combined = Math.round((combined * 2f + Math.min(4, androidLevel + 1)) / 3f);
        }
        Quality label = switch (Math.max(1, Math.min(4, combined))) {
            case 4 -> Quality.STRONG;
            case 3 -> Quality.GOOD;
            case 2 -> Quality.FAIR;
            default -> Quality.WEAK;
        };
        return new Assessment(label, srcLabel, disagree, note);
    }

    public static String shortLabel(Quality quality) {
        return switch (quality) {
            case STRONG -> "Strong";
            case GOOD -> "Good";
            case FAIR -> "Fair";
            case WEAK -> "Weak";
            case STALE -> "Stale";
            case UNAVAILABLE -> "Unavailable";
        };
    }
}
