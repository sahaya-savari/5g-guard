package com.guard5g.monitoring;

/** Centralized monitoring health state evaluation. */
public final class MonitoringHealth {
    public enum State {
        HEALTHY,
        STOPPED,
        INTERRUPTED,
        PAUSED,
        PHONE_PERMISSION_REQUIRED,
        NOTIFICATIONS_DISABLED,
        CHANNEL_DISABLED,
        WAITING_FOR_MOBILE_DATA,
        READINGS_UNAVAILABLE,
        READINGS_STALE,
        BATTERY_RESTRICTED,
        UNSUPPORTED_HARDWARE
    }

    public enum Severity {
        OK,
        INFO,
        WARNING,
        ACTION_REQUIRED
    }

    public enum ActionType {
        NONE,
        START_MONITORING,
        RESUME_MONITORING,
        RESUME_ALERTS,
        GRANT_PHONE_PERMISSION,
        ENABLE_NOTIFICATIONS,
        OPEN_CHANNEL_SETTINGS,
        OPEN_BATTERY_SETTINGS,
        REFRESH_MONITORING
    }

    public record Report(
            State state,
            Severity severity,
            String title,
            String explanation,
            String actionLabel,
            ActionType actionType
    ) { }

    public record Input(
            boolean hasTelephonyHardware,
            boolean running,
            boolean wasMonitoring,
            boolean phonePermissionGranted,
            boolean notificationsEnabled,
            boolean dropChannelEnabled,
            boolean paused,
            boolean backgroundRestricted,
            boolean mobileDataActive,
            boolean readingsAvailable,
            boolean readingsStale
    ) { }

    private MonitoringHealth() { }

    public static Report evaluate(Input input) {
        if (!input.hasTelephonyHardware()) {
            return new Report(State.UNSUPPORTED_HARDWARE, Severity.ACTION_REQUIRED,
                    "Telephony hardware unavailable",
                    "This device does not report cellular telephony support.",
                    null, ActionType.NONE);
        }
        if (!input.phonePermissionGranted()) {
            return new Report(State.PHONE_PERMISSION_REQUIRED, Severity.ACTION_REQUIRED,
                    "Phone permission required",
                    "Grant Phone permission so 5G Guard can read Android-reported 5G and 4G states.",
                    "Grant permission", ActionType.GRANT_PHONE_PERMISSION);
        }
        if (!input.running()) {
            if (input.wasMonitoring()) {
                return new Report(State.INTERRUPTED, Severity.WARNING,
                        "Monitoring interrupted",
                        "Monitoring was active before a reboot, update, or system stop.",
                        "Resume monitoring", ActionType.RESUME_MONITORING);
            }
            return new Report(State.STOPPED, Severity.INFO,
                    "Monitoring stopped",
                    "Start monitoring to watch for sustained 5G-to-4G switches.",
                    "Start monitoring", ActionType.START_MONITORING);
        }
        if (!input.notificationsEnabled()) {
            return new Report(State.NOTIFICATIONS_DISABLED, Severity.ACTION_REQUIRED,
                    "Notifications disabled",
                    "Android notifications are turned off for 5G Guard, so fallback alerts cannot appear.",
                    "Enable notifications", ActionType.ENABLE_NOTIFICATIONS);
        }
        if (!input.dropChannelEnabled()) {
            return new Report(State.CHANNEL_DISABLED, Severity.WARNING,
                    "Fallback alert channel disabled",
                    "The 4G fallback alerts notification channel is muted or blocked.",
                    "Open channel settings", ActionType.OPEN_CHANNEL_SETTINGS);
        }
        if (input.backgroundRestricted()) {
            return new Report(State.BATTERY_RESTRICTED, Severity.WARNING,
                    "Battery restrictions detected",
                    "Android reports background restrictions that may stop or delay monitoring.",
                    "Battery settings", ActionType.OPEN_BATTERY_SETTINGS);
        }
        if (input.paused()) {
            return new Report(State.PAUSED, Severity.INFO,
                    "Alerts paused",
                    "Observations continue locally, but fallback notifications are snoozed.",
                    "Resume alerts", ActionType.RESUME_ALERTS);
        }
        if (!input.mobileDataActive()) {
            return new Report(State.WAITING_FOR_MOBILE_DATA, Severity.INFO,
                    "Waiting for mobile data",
                    "Wi-Fi, VPN, or an offline state is active. 5G fallback alerts arm on validated mobile data.",
                    null, ActionType.NONE);
        }
        if (!input.readingsAvailable()) {
            return new Report(State.READINGS_UNAVAILABLE, Severity.INFO,
                    "Readings unavailable",
                    "Waiting for Android telephony callbacks on the active data SIM.",
                    "Refresh", ActionType.REFRESH_MONITORING);
        }
        if (input.readingsStale()) {
            return new Report(State.READINGS_STALE, Severity.WARNING,
                    "Readings stale",
                    "No recent telephony callback was received. Signal values may be outdated.",
                    "Refresh", ActionType.REFRESH_MONITORING);
        }
        return new Report(State.HEALTHY, Severity.OK,
                "Healthy",
                "Monitoring active on mobile data with fresh Android telephony callbacks.",
                null, ActionType.NONE);
    }
}
