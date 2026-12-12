package com.guard5g.diagnostics;

import com.guard5g.monitoring.MonitoringHealth;

/** Generates a privacy-safe, user-previewable diagnostic report without sensitive identifiers. */
public final class DiagnosticReport {
    public record Input(
            String appVersion,
            int androidSdk,
            String androidRelease,
            String deviceModel,
            boolean includeDeviceModel,
            boolean phonePermission,
            boolean notificationsEnabled,
            boolean dropChannelEnabled,
            boolean usageAccessEnabled,
            MonitoringHealth.Report health,
            String activeTransport,
            String alertProfile,
            int retentionDays,
            int dbSchemaVersion,
            boolean signalHistoryEnabled,
            boolean mobilePlanConfigured,
            boolean signalMeasurementsAvailable
    ) {
        public Input(
                String appVersion, int androidSdk, String androidRelease, String deviceModel,
                boolean includeDeviceModel, boolean phonePermission, boolean notificationsEnabled,
                boolean dropChannelEnabled, boolean usageAccessEnabled, MonitoringHealth.Report health,
                String activeTransport, String alertProfile, int retentionDays, int dbSchemaVersion
        ) {
            this(appVersion, androidSdk, androidRelease, deviceModel, includeDeviceModel,
                    phonePermission, notificationsEnabled, dropChannelEnabled, usageAccessEnabled,
                    health, activeTransport, alertProfile, retentionDays, dbSchemaVersion,
                    true, false, false);
        }
    }

    private DiagnosticReport() { }

    public static String format(Input input) {
        StringBuilder sb = new StringBuilder();
        sb.append("5G Guard Diagnostic Report (Privacy-Safe)\n");
        sb.append("App version: ").append(input.appVersion()).append('\n');
        sb.append("Android: ").append(input.androidRelease()).append(" (API ").append(input.androidSdk()).append(")\n");
        sb.append("Device model: ").append(input.includeDeviceModel() ? input.deviceModel() : "[Redacted by user]").append('\n');
        sb.append("Phone permission: ").append(input.phonePermission() ? "Granted" : "Denied").append('\n');
        sb.append("Notifications: ").append(input.notificationsEnabled() ? "Enabled" : "Disabled").append('\n');
        sb.append("Fallback channel: ").append(input.dropChannelEnabled() ? "Enabled" : "Disabled").append('\n');
        sb.append("Usage Access: ").append(input.usageAccessEnabled() ? "Granted" : "Not granted").append('\n');
        sb.append("Monitoring health: ").append(input.health().state().name())
                .append(" (").append(input.health().title()).append(")\n");
        sb.append("Active transport: ").append(input.activeTransport()).append('\n');
        sb.append("Alert profile: ").append(input.alertProfile()).append('\n');
        sb.append("History retention: ").append(input.retentionDays() <= 0 ? "Unlimited" : input.retentionDays() + " days").append('\n');
        sb.append("Signal history recording: ").append(input.signalHistoryEnabled() ? "On" : "Off").append('\n');
        sb.append("Radio metrics observed now: ").append(input.signalMeasurementsAvailable() ? "Available" : "Unavailable").append('\n');
        sb.append("Mobile plan assistant: ").append(input.mobilePlanConfigured() ? "Configured" : "Not configured").append('\n');
        sb.append("Database schema: v").append(input.dbSchemaVersion()).append('\n');
        sb.append("Excluded: phone number, IMSI, IMEI, location, IP address, tokens, app list, personal history.");
        return sb.toString();
    }
}
