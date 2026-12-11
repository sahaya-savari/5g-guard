package com.guard5g;

import android.telephony.CellInfo;
import android.telephony.CellSignalStrength;
import android.telephony.CellSignalStrengthLte;
import android.telephony.CellSignalStrengthNr;
import android.telephony.SignalStrength;
import android.telephony.TelephonyDisplayInfo;
import android.telephony.TelephonyManager;

public final class NetworkSnapshot {
    public enum MeasurementSource { NR_SS, NR_CSI, LTE, UNAVAILABLE }

    public record SignalReading(
            int rsrpDbm,
            int rsrqDb,
            int sinrDb,
            int androidLevel,
            MeasurementSource source
    ) { }

    public static final int UNAVAILABLE = CellInfo.UNAVAILABLE;

    public final int subscriptionId;
    public final String carrier;
    public final String radioDetail;
    public final int rsrpDbm;
    public final int rsrqDb;
    public final int sinrDb;
    public final int signalLevel;
    public final MeasurementSource signalSource;
    public final boolean roaming;
    public final long updatedWall;
    public final long updatedElapsed;
    public final long displayUpdatedElapsed;
    public final long signalUpdatedElapsed;
    public final long serviceStateUpdatedElapsed;
    public final boolean monitoring;

    public NetworkSnapshot(String carrier, String radioDetail, int rsrpDbm, int rsrqDb, int sinrDb,
                           boolean roaming, long updatedWall, boolean monitoring) {
        this(-1, carrier, radioDetail, rsrpDbm, rsrqDb, sinrDb, -1,
                rsrpDbm == UNAVAILABLE && rsrqDb == UNAVAILABLE && sinrDb == UNAVAILABLE
                        ? MeasurementSource.UNAVAILABLE : MeasurementSource.LTE,
                roaming, updatedWall, 0L, 0L, 0L, 0L, monitoring);
    }

    public NetworkSnapshot(int subscriptionId, String carrier, String radioDetail, int rsrpDbm, int rsrqDb, int sinrDb,
                           boolean roaming, long updatedWall, long updatedElapsed,
                           long displayUpdatedElapsed, long signalUpdatedElapsed, long serviceStateUpdatedElapsed,
                           boolean monitoring) {
        this(subscriptionId, carrier, radioDetail, rsrpDbm, rsrqDb, sinrDb, -1,
                rsrpDbm == UNAVAILABLE && rsrqDb == UNAVAILABLE && sinrDb == UNAVAILABLE
                        ? MeasurementSource.UNAVAILABLE : MeasurementSource.LTE,
                roaming, updatedWall, updatedElapsed, displayUpdatedElapsed,
                signalUpdatedElapsed, serviceStateUpdatedElapsed, monitoring);
    }

    public NetworkSnapshot(int subscriptionId, String carrier, String radioDetail, int rsrpDbm, int rsrqDb, int sinrDb,
                           int signalLevel, MeasurementSource signalSource,
                           boolean roaming, long updatedWall, long updatedElapsed,
                           long displayUpdatedElapsed, long signalUpdatedElapsed, long serviceStateUpdatedElapsed,
                           boolean monitoring) {
        this.subscriptionId = subscriptionId;
        this.carrier = carrier;
        this.radioDetail = radioDetail;
        this.rsrpDbm = rsrpDbm;
        this.rsrqDb = rsrqDb;
        this.sinrDb = sinrDb;
        this.signalLevel = signalLevel;
        this.signalSource = signalSource == null ? MeasurementSource.UNAVAILABLE : signalSource;
        this.roaming = roaming;
        this.updatedWall = updatedWall;
        this.updatedElapsed = updatedElapsed;
        this.displayUpdatedElapsed = displayUpdatedElapsed;
        this.signalUpdatedElapsed = signalUpdatedElapsed;
        this.serviceStateUpdatedElapsed = serviceStateUpdatedElapsed;
        this.monitoring = monitoring;
    }

    public static NetworkSnapshot idle() {
        return new NetworkSnapshot(-1, "Unavailable", "Monitoring is off",
                UNAVAILABLE, UNAVAILABLE, UNAVAILABLE, -1, MeasurementSource.UNAVAILABLE,
                false, 0L, 0L, 0L, 0L, 0L, false);
    }

    static String radioDetailLabel(boolean inService, TelephonyDisplayInfo display) {
        if (!inService || display == null) return "Unavailable";
        int type = display.getNetworkType();
        int override = display.getOverrideNetworkType();
        if (type == TelephonyManager.NETWORK_TYPE_NR) {
            return override == TelephonyDisplayInfo.OVERRIDE_NETWORK_TYPE_NR_ADVANCED
                    ? "5G SA / Advanced reported" : "5G SA reported";
        }
        if (override == TelephonyDisplayInfo.OVERRIDE_NETWORK_TYPE_NR_ADVANCED) return "5G+ (NSA/Adv) reported";
        if (override == TelephonyDisplayInfo.OVERRIDE_NETWORK_TYPE_NR_NSA) return "5G NSA reported";
        if (type == TelephonyManager.NETWORK_TYPE_LTE) return "4G / LTE";
        return "Other cellular";
    }

    static SignalReading extractSignalReading(SignalStrength strength) {
        if (strength == null) {
            return new SignalReading(UNAVAILABLE, UNAVAILABLE, UNAVAILABLE, -1, MeasurementSource.UNAVAILABLE);
        }
        int overallLevel = strength.getLevel();
        for (CellSignalStrength cell : strength.getCellSignalStrengths()) {
            if (cell instanceof CellSignalStrengthNr nr) {
                int ssRsrp = nr.getSsRsrp();
                int ssRsrq = nr.getSsRsrq();
                int ssSinr = nr.getSsSinr();
                if (ssRsrp != UNAVAILABLE || ssRsrq != UNAVAILABLE || ssSinr != UNAVAILABLE) {
                    return new SignalReading(ssRsrp, ssRsrq, ssSinr, nr.getLevel(), MeasurementSource.NR_SS);
                }
                int csiRsrp = nr.getCsiRsrp();
                int csiRsrq = nr.getCsiRsrq();
                int csiSinr = nr.getCsiSinr();
                if (csiRsrp != UNAVAILABLE || csiRsrq != UNAVAILABLE || csiSinr != UNAVAILABLE) {
                    return new SignalReading(csiRsrp, csiRsrq, csiSinr, nr.getLevel(), MeasurementSource.NR_CSI);
                }
            }
        }
        for (CellSignalStrength cell : strength.getCellSignalStrengths()) {
            if (cell instanceof CellSignalStrengthLte lte) {
                return new SignalReading(lte.getRsrp(), lte.getRsrq(), lte.getRssnr(), lte.getLevel(), MeasurementSource.LTE);
            }
        }
        return new SignalReading(UNAVAILABLE, UNAVAILABLE, UNAVAILABLE, overallLevel, MeasurementSource.UNAVAILABLE);
    }

    static int[] extractSignal(SignalStrength strength) {
        SignalReading r = extractSignalReading(strength);
        return new int[]{r.rsrpDbm(), r.rsrqDb(), r.sinrDb()};
    }

    public static String sourceLabel(MeasurementSource source, String radioDetail) {
        return switch (source) {
            case NR_SS -> "NR (SS)";
            case NR_CSI -> "NR (CSI)";
            case LTE -> radioDetail != null && radioDetail.contains("NSA")
                    ? "LTE anchor (while 5G NSA reported)" : "LTE";
            case UNAVAILABLE -> "Unavailable";
        };
    }

    public static String techGroup(MeasurementSource source) {
        return switch (source) {
            case NR_SS, NR_CSI -> "NR";
            case LTE -> "LTE";
            case UNAVAILABLE -> "Unavailable";
        };
    }

    static String formatSignal(int rsrpDbm, int rsrqDb, int sinrDb) {
        if (rsrpDbm == UNAVAILABLE && rsrqDb == UNAVAILABLE && sinrDb == UNAVAILABLE) return "Unavailable";
        StringBuilder sb = new StringBuilder();
        if (rsrpDbm != UNAVAILABLE) sb.append("RSRP ").append(rsrpDbm).append(" dBm");
        if (rsrqDb != UNAVAILABLE) {
            if (sb.length() > 0) sb.append(" · ");
            sb.append("RSRQ ").append(rsrqDb).append(" dB");
        }
        if (sinrDb != UNAVAILABLE) {
            if (sb.length() > 0) sb.append(" · ");
            sb.append("SINR ").append(sinrDb).append(" dB");
        }
        return sb.toString();
    }

    public static String formatFreshness(long updatedWall, long nowWall) {
        if (updatedWall <= 0) return "Not sampled yet";
        long sec = Math.max(0, (nowWall - updatedWall) / 1000);
        if (sec < 5) return "Just now";
        if (sec < 60) return "Updated " + sec + " s ago";
        long min = sec / 60;
        return min < 60 ? "Updated " + min + " min ago" : "Stale (" + (min / 60) + " h ago)";
    }

    public static String formatElapsedFreshness(long updatedElapsed, long nowElapsed) {
        if (updatedElapsed <= 0) return "Not sampled yet";
        long sec = Math.max(0, (nowElapsed - updatedElapsed) / 1000);
        if (sec < 5) return "Just now";
        if (sec < 60) return "Updated " + sec + " s ago";
        long min = sec / 60;
        return min < 60 ? "Updated " + min + " min ago" : "Stale (" + (min / 60) + " h ago)";
    }

    public static boolean isStale(long updatedElapsed, long nowElapsed, long thresholdMs) {
        return updatedElapsed > 0 && nowElapsed - updatedElapsed > thresholdMs;
    }

    public static String formatDetailedFreshness(NetworkSnapshot snap, long nowElapsed) {
        if (snap == null || !snap.monitoring) return "Not monitoring";
        if (snap.updatedElapsed <= 0) return "Not sampled yet";
        return "Display: " + formatElapsedFreshness(snap.displayUpdatedElapsed, nowElapsed)
                + " · Signal: " + formatElapsedFreshness(snap.signalUpdatedElapsed, nowElapsed)
                + " · Service: " + formatElapsedFreshness(snap.serviceStateUpdatedElapsed, nowElapsed);
    }
}
