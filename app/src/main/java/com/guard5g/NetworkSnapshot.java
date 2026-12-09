package com.guard5g;

import android.telephony.CellInfo;
import android.telephony.CellSignalStrength;
import android.telephony.CellSignalStrengthLte;
import android.telephony.CellSignalStrengthNr;
import android.telephony.SignalStrength;
import android.telephony.TelephonyDisplayInfo;
import android.telephony.TelephonyManager;

final class NetworkSnapshot {
    static final int UNAVAILABLE = CellInfo.UNAVAILABLE;

    final int subscriptionId;
    final String carrier;
    final String radioDetail;
    final int rsrpDbm;
    final int rsrqDb;
    final int sinrDb;
    final boolean roaming;
    final long updatedWall;
    final long updatedElapsed;
    final long displayUpdatedElapsed;
    final long signalUpdatedElapsed;
    final long serviceStateUpdatedElapsed;
    final boolean monitoring;

    NetworkSnapshot(String carrier, String radioDetail, int rsrpDbm, int rsrqDb, int sinrDb,
                    boolean roaming, long updatedWall, boolean monitoring) {
        this(-1, carrier, radioDetail, rsrpDbm, rsrqDb, sinrDb, roaming,
                updatedWall, 0L, 0L, 0L, 0L, monitoring);
    }

    NetworkSnapshot(int subscriptionId, String carrier, String radioDetail, int rsrpDbm, int rsrqDb, int sinrDb,
                    boolean roaming, long updatedWall, long updatedElapsed,
                    long displayUpdatedElapsed, long signalUpdatedElapsed, long serviceStateUpdatedElapsed,
                    boolean monitoring) {
        this.subscriptionId = subscriptionId;
        this.carrier = carrier;
        this.radioDetail = radioDetail;
        this.rsrpDbm = rsrpDbm;
        this.rsrqDb = rsrqDb;
        this.sinrDb = sinrDb;
        this.roaming = roaming;
        this.updatedWall = updatedWall;
        this.updatedElapsed = updatedElapsed;
        this.displayUpdatedElapsed = displayUpdatedElapsed;
        this.signalUpdatedElapsed = signalUpdatedElapsed;
        this.serviceStateUpdatedElapsed = serviceStateUpdatedElapsed;
        this.monitoring = monitoring;
    }

    static NetworkSnapshot idle() {
        return new NetworkSnapshot(-1, "Unavailable", "Monitoring is off",
                UNAVAILABLE, UNAVAILABLE, UNAVAILABLE, false, 0L, 0L, 0L, 0L, 0L, false);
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

    static int[] extractSignal(SignalStrength strength) {
        if (strength == null) return new int[]{UNAVAILABLE, UNAVAILABLE, UNAVAILABLE};
        for (CellSignalStrength cell : strength.getCellSignalStrengths()) {
            if (cell instanceof CellSignalStrengthNr nr) {
                int rsrp = nr.getSsRsrp();
                if (rsrp == UNAVAILABLE) rsrp = nr.getCsiRsrp();
                int rsrq = nr.getSsRsrq();
                if (rsrq == UNAVAILABLE) rsrq = nr.getCsiRsrq();
                int sinr = nr.getSsSinr();
                if (sinr == UNAVAILABLE) sinr = nr.getCsiSinr();
                return new int[]{rsrp, rsrq, sinr};
            }
        }
        for (CellSignalStrength cell : strength.getCellSignalStrengths()) {
            if (cell instanceof CellSignalStrengthLte lte) {
                return new int[]{lte.getRsrp(), lte.getRsrq(), lte.getRssnr()};
            }
        }
        return new int[]{UNAVAILABLE, UNAVAILABLE, UNAVAILABLE};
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

    static String formatFreshness(long updatedWall, long nowWall) {
        if (updatedWall <= 0) return "Not sampled yet";
        long sec = Math.max(0, (nowWall - updatedWall) / 1000);
        if (sec < 5) return "Just now";
        if (sec < 60) return "Updated " + sec + " s ago";
        long min = sec / 60;
        return min < 60 ? "Updated " + min + " min ago" : "Stale (" + (min / 60) + " h ago)";
    }

    static String formatElapsedFreshness(long updatedElapsed, long nowElapsed) {
        if (updatedElapsed <= 0) return "Not sampled yet";
        long sec = Math.max(0, (nowElapsed - updatedElapsed) / 1000);
        if (sec < 5) return "Just now";
        if (sec < 60) return "Updated " + sec + " s ago";
        long min = sec / 60;
        return min < 60 ? "Updated " + min + " min ago" : "Stale (" + (min / 60) + " h ago)";
    }

    static boolean isStale(long updatedElapsed, long nowElapsed, long thresholdMs) {
        return updatedElapsed > 0 && nowElapsed - updatedElapsed > thresholdMs;
    }

    static String formatDetailedFreshness(NetworkSnapshot snap, long nowElapsed) {
        if (snap == null || !snap.monitoring) return "Not monitoring";
        if (snap.updatedElapsed <= 0) return "Not sampled yet";
        return "Display: " + formatElapsedFreshness(snap.displayUpdatedElapsed, nowElapsed)
                + " · Signal: " + formatElapsedFreshness(snap.signalUpdatedElapsed, nowElapsed)
                + " · Service: " + formatElapsedFreshness(snap.serviceStateUpdatedElapsed, nowElapsed);
    }
}
