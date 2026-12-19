package com.guard5g;

import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.net.*;
import android.os.*;
import android.telephony.*;
import com.guard5g.analytics.StabilityAnalytics;
import com.guard5g.analytics.WeeklySummary;
import com.guard5g.budget.AppBudgetStore;
import com.guard5g.notifications.GuardNotifications;
import com.guard5g.preferences.GuardPrefs;
import com.guard5g.usage.AppUsageRepository;
import com.guard5g.usage.FallbackTrafficEstimator;
import com.guard5g.util.Formatters;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;
import java.time.LocalTime;

public final class GuardService extends Service {
    private static final int NOTIFY_ALERT = 2;
    private static final int NOTIFY_BUDGET_DAILY = 3;
    private static final int NOTIFY_CHECKIN = 4;
    private static final int NOTIFY_BUDGET_MONTHLY = 6;
    private static final int NOTIFY_OUTAGE = 7;
    private static final int NOTIFY_ROAMING = 8;
    static final int NOTIFY_REBOOT = 9;

    enum CheckInAction { DISMISS_ORPHAN, IGNORE_STALE, APPLY }

    static CheckInAction resolveCheckInAction(String currentId, String actionId, boolean incidentOpen) {
        if (currentId == null) return CheckInAction.DISMISS_ORPHAN;
        if (!currentId.equals(actionId)) return CheckInAction.IGNORE_STALE;
        return incidentOpen ? CheckInAction.APPLY : CheckInAction.DISMISS_ORPHAN;
    }

    private void clearCheckIn() {
        checkIn = null;
        activeCheckIn = null;
        nextFallbackReminderAt = 0;
        getSystemService(NotificationManager.class).cancel(NOTIFY_CHECKIN);
    }

    static boolean isCurrentCheckIn(String id) {
        return running && id != null && id.equals(activeCheckIn);
    }

    static Runnable onStatusChanged;
    public static final String START = "start", STOP = "stop", PAUSE = "pause", RESUME = "resume", REFRESH = "refresh",
            REFRESH_BUDGET = "refreshBudget";
    static volatile boolean running;
    static String status = "Monitoring is off";
    static volatile NetworkSnapshot snapshot = NetworkSnapshot.idle();
    private static volatile String activeCheckIn;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Policy policy = new Policy();
    private final ExecutorService disk = Executors.newSingleThreadExecutor();
    private final Runnable tick = this::evaluate;
    private final Runnable budgetTick = this::checkBudget;
    private final Runnable observationTick = this::evaluate;
    private long observationWall, observationTimelineWall, observationElapsed, observationOffset;
    private String observationType;
    private long incidentRow; // Accessed only by the disk executor.
    private String radio = "Checking";
    private boolean onCall;
    private boolean quietFallbackPending;
    private boolean quietOutagePending;
    private boolean quietRoamingPending;
    private boolean suppressNextObservationGap;
    private boolean wasAllowed = true;
    private long offlineSinceElapsed;
    private boolean outageAlerted;
    private int lastRoamingSub = -1;
    private long lastRoamingAtElapsed;
    private long lastSignalSampleElapsed;
    private int lastSampledRsrp = NetworkSnapshot.UNAVAILABLE;
    private String lastSampledTech = "";
    private int subscription = -1;
    private String simLabel = "Data SIM";
    private TelephonyManager base, selected;
    private RadioListener listener;
    private ActiveListener activeListener;
    private ConnectivityManager connectivity;
    private ConnectivityManager.NetworkCallback networkListener;
    private NotificationManager notifications;
    private String checkIn;
    private boolean chosen4g;
    private long nextFallbackReminderAt;
    private String incidentId;
    private final FallbackTrafficEstimator fallbackEstimator = new FallbackTrafficEstimator();
    private boolean powerReceiverRegistered;
    private final BroadcastReceiver powerReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) { evaluate(); }
    };

    private final class RadioListener extends TelephonyCallback implements
            TelephonyCallback.DisplayInfoListener, TelephonyCallback.CallStateListener,
            TelephonyCallback.ServiceStateListener, TelephonyCallback.SignalStrengthsListener {
        private boolean inService;
        private boolean roaming;
        private TelephonyDisplayInfo display;
        private SignalStrength signalStrength;
        private long displayAtElapsed, displayAtWall;
        private long serviceAtElapsed, serviceAtWall;
        private long signalAtElapsed, signalAtWall;
        private void updateRadio() {
            if (listener != this) return;
            String previous = radio;
            String next = "Checking";
            if (inService && display != null) {
                int type = display.getNetworkType();
                int override = display.getOverrideNetworkType();
                next = type == TelephonyManager.NETWORK_TYPE_NR ||
                    override == TelephonyDisplayInfo.OVERRIDE_NETWORK_TYPE_NR_NSA ||
                    override == TelephonyDisplayInfo.OVERRIDE_NETWORK_TYPE_NR_ADVANCED ? "5G" :
                    type == TelephonyManager.NETWORK_TYPE_LTE ? "4G" : "Other cellular";
            }
            if (!next.equals(radio)) {
                policy.changedRadio();
                if (("5G".equals(previous) || "4G".equals(previous) || "Other cellular".equals(previous))
                        && ("5G".equals(next) || "4G".equals(next) || "Other cellular".equals(next))
                        && !previous.equals(next)) {
                    int observedSubscription = subscription;
                    String from = previous;
                    String to = next;
                    String linkedIncident = incidentId;
                    persist(history -> history.transition(System.currentTimeMillis(), from, to, observedSubscription,
                            "telephony_callback", linkedIncident));
                }
            }
            radio = next;
            evaluate();
        }
        public void onDisplayInfoChanged(TelephonyDisplayInfo value) {
            if (listener != this) return;
            display = value;
            displayAtElapsed = SystemClock.elapsedRealtime();
            displayAtWall = System.currentTimeMillis();
            updateRadio();
        }
        public void onCallStateChanged(int value) {
            if (listener != this) return;
            onCall = value != TelephonyManager.CALL_STATE_IDLE;
            evaluate();
        }
        public void onServiceStateChanged(ServiceState value) {
            if (listener != this) return;
            inService = value.getState() == ServiceState.STATE_IN_SERVICE;
            roaming = value.getRoaming();
            serviceAtElapsed = SystemClock.elapsedRealtime();
            serviceAtWall = System.currentTimeMillis();
            updateRadio();
        }
        public void onSignalStrengthsChanged(SignalStrength value) {
            if (listener != this) return;
            signalStrength = value;
            signalAtElapsed = SystemClock.elapsedRealtime();
            signalAtWall = System.currentTimeMillis();
            evaluate();
        }
    }
    private final class ActiveListener extends TelephonyCallback implements TelephonyCallback.ActiveDataSubscriptionIdListener {
        public void onActiveDataSubscriptionIdChanged(int id) { if (running && id != subscription) bindSubscription(id); }
    }

    public IBinder onBind(Intent intent) { return null; }
    static SharedPreferences settings(Context context) { return context.getSharedPreferences("guard", MODE_PRIVATE); }
    static long pauseUntil(Context context) { return settings(context).getLong("pauseUntil", 0); }

    @Override public int onStartCommand(Intent intent, int flags, int id) {
        String action = intent == null ? STOP : intent.getAction();
        boolean respondingToCheckIn = "stay4g".equals(action) || "choose4g".equals(action) || "keepAlerts".equals(action);
        if ("testAlert".equals(action)) {
            NotificationManager manager = getSystemService(NotificationManager.class);
            createDropChannel(manager);
            manager.notify(5, notification("drops", getString(R.string.notif_test_alert), false));
            if (!running) stopSelf();
            return START_NOT_STICKY;
        }
        if (STOP.equals(action)) {
            settings(this).edit().putBoolean("wasMonitoring", false).apply();
            stopSelf();
            return START_NOT_STICKY;
        }
        if (!running && START.equals(action)) {
            notifications = getSystemService(NotificationManager.class);
            clearCheckIn();
            GuardNotifications.createChannels(this, notifications);
            try {
                SharedPreferences preferences = settings(this);
                Long savedOffset = preferences.contains("observationClockOffset")
                        ? preferences.getLong("observationClockOffset", 0) : null;
                observationOffset = History.get(this).latestClockOffset(savedOffset);
                startForeground(1, notification("status", getString(R.string.notif_starting), true));
                running = true;
                preferences.edit().putBoolean("wasMonitoring", true).apply();
                notifications.cancel(NOTIFY_REBOOT);
                GuardTile.requestRefresh(this);
                startObservers();
                persist(history -> history.add(System.currentTimeMillis(), "Monitoring started", null,
                        "monitoring", null, null, SubscriptionManager.getActiveDataSubscriptionId()));
                handler.post(budgetTick);
            } catch (RuntimeException error) {
                status = "Monitoring could not start";
                publish();
                stopSelf();
                return START_NOT_STICKY;
            }
        }
        if (!running) {
            if (respondingToCheckIn) clearCheckIn();
            // Satisfy Android 12+ startForeground contract if a widget PendingIntent launched this service.
            NotificationManager nm = getSystemService(NotificationManager.class);
            if (nm != null) {
                GuardNotifications.createChannels(this, nm);
                try { startForeground(1, notification("status", getString(R.string.widget_default_status), true)); }
                catch (RuntimeException ignored) { }
            }
            stopForeground(STOP_FOREGROUND_REMOVE);
            stopSelf();
            return START_NOT_STICKY;
        }
        if (respondingToCheckIn) {
            CheckInAction decision = resolveCheckInAction(checkIn, intent.getDataString(), policy.hasOpenIncident());
            if (decision == CheckInAction.IGNORE_STALE) return START_NOT_STICKY;
            clearCheckIn();
            if (decision == CheckInAction.DISMISS_ORPHAN) return START_NOT_STICKY;
            chosen4g = "stay4g".equals(action) || "choose4g".equals(action);
            if (chosen4g) nextFallbackReminderAt = 0;
            if (chosen4g) {
                long actionTime = System.currentTimeMillis();
                int actionSubscription = subscription;
                String linkedIncident = incidentId;
                persist(history -> {
                    if (incidentRow != 0) history.markSuppression(incidentRow, "User chose to stay on 4G");
                    history.add(actionTime, "Stay on 4G selected", null, "user_action",
                            null, null, actionSubscription, "notification_action", linkedIncident);
                });
            }
        }
        if (PAUSE.equals(action)) {
            settings(this).edit().putLong("pauseUntil", intent.getLongExtra("until", System.currentTimeMillis() + 3600000)).apply();
            long actionTime = System.currentTimeMillis();
            int actionSubscription = subscription;
            String linkedIncident = incidentId;
            clearCheckIn();
            persist(history -> history.add(actionTime, "Alerts paused", null, "user_action",
                    null, null, actionSubscription, "app", linkedIncident));
        } else if (RESUME.equals(action)) {
            settings(this).edit().remove("pauseUntil").apply();
            long actionTime = System.currentTimeMillis();
            int actionSubscription = subscription;
            String linkedIncident = incidentId;
            persist(history -> history.add(actionTime, "Alerts resumed", null, "user_action",
                    null, null, actionSubscription, "app", linkedIncident));
        } else if ("refreshTiming".equals(action)) {
            policy.changedRadio();
        } else if (REFRESH_BUDGET.equals(action)) {
            handler.removeCallbacks(budgetTick);
            handler.post(budgetTick);
        }
        evaluate();
        return START_NOT_STICKY;
    }

    private void startObservers() {
        IntentFilter changes = new IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED);
        changes.addAction(Intent.ACTION_TIME_CHANGED);
        changes.addAction(Intent.ACTION_TIMEZONE_CHANGED);
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(powerReceiver, changes, RECEIVER_NOT_EXPORTED);
        else registerReceiver(powerReceiver, changes);
        powerReceiverRegistered = true;
        connectivity = getSystemService(ConnectivityManager.class);
        networkListener = new ConnectivityManager.NetworkCallback() {
            public void onCapabilitiesChanged(Network network, NetworkCapabilities value) { handler.post(tick); }
            public void onLost(Network network) { handler.post(tick); }
        };
        connectivity.registerDefaultNetworkCallback(networkListener);
        base = getSystemService(TelephonyManager.class);
        if (base == null || !getPackageManager().hasSystemFeature(PackageManager.FEATURE_TELEPHONY)) return;
        activeListener = new ActiveListener();
        base.registerTelephonyCallback(getMainExecutor(), activeListener);
        bindSubscription(SubscriptionManager.getActiveDataSubscriptionId());
    }

    private void bindSubscription(int id) {
        int previousSubscription = subscription;
        if (listener != null) selected.unregisterTelephonyCallback(listener);
        listener = null;
        subscription = id;
        if (previousSubscription != -1 && previousSubscription != id) {
            persist(history -> history.add(System.currentTimeMillis(), "Data SIM changed", null, "sim_change",
                    Integer.toString(previousSubscription), Integer.toString(id), id));
        }
        endIncident(System.currentTimeMillis(), "Data SIM changed");
        policy.reset();
        chosen4g = false;
        if (checkIn != null) clearCheckIn();
        radio = SubscriptionManager.isValidSubscriptionId(id) ? "Checking" : "No active data SIM";
        simLabel = "No active data SIM";
        onCall = false;
        quietRoamingPending = false;
        snapshot = new NetworkSnapshot(id, simLabel, radio,
                NetworkSnapshot.UNAVAILABLE, NetworkSnapshot.UNAVAILABLE, NetworkSnapshot.UNAVAILABLE,
                false, 0L, 0L, 0L, 0L, 0L, running);
        if (SubscriptionManager.isValidSubscriptionId(id)) {
            try {
                SubscriptionInfo info = getSystemService(SubscriptionManager.class).getActiveSubscriptionInfo(id);
                if (info != null) {
                    CharSequence carrier = info.getCarrierName();
                    CharSequence display = info.getDisplayName();
                    simLabel = carrier != null && !carrier.toString().isBlank() ? carrier.toString()
                            : display != null && !display.toString().isBlank() ? display.toString() : "Data SIM";
                } else simLabel = "Data SIM";
            } catch (SecurityException error) {
                simLabel = "Data SIM";
            }
            String resolvedLabel = simLabel;
            persist(history -> history.upsertSimLabel(id, resolvedLabel, System.currentTimeMillis()));
            selected = base.createForSubscriptionId(id);
            listener = new RadioListener();
            try {
                selected.registerTelephonyCallback(getMainExecutor(), listener);
            } catch (SecurityException error) {
                listener = null;
                radio = "Phone access unavailable";
            }
        }
        evaluate();
    }

    private void evaluate() {
        handler.removeCallbacks(tick);
        handler.removeCallbacks(observationTick);
        if (!running || connectivity == null) return;
        long now = SystemClock.elapsedRealtime();
        long wall = System.currentTimeMillis();
        long until = pauseUntil(this);
        boolean paused = until > wall;
        NetworkCapabilities route = connectivity.getNetworkCapabilities(connectivity.getActiveNetwork());
        boolean wifi = route != null && route.hasTransport(NetworkCapabilities.TRANSPORT_WIFI);
        boolean vpn = route != null && route.hasTransport(NetworkCapabilities.TRANSPORT_VPN);
        boolean validated = route != null && route.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);
        boolean captive = route != null && route.hasCapability(NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL);
        boolean cellular = route != null && route.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR);
        boolean mobile = cellular && validated && !vpn;
        boolean allowed = checkSelfPermission(android.Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED;
        if (wasAllowed && !allowed) {
            int obsSub = subscription;
            persist(history -> history.add(wall, "Phone permission revoked", "Permission revoked",
                    "monitoring_gap", radio, "Unavailable", obsSub, "permission_revoked", null));
        }
        wasAllowed = allowed;
        SharedPreferences prefs = settings(this);
        NetworkSnapshot.SignalReading sigReading = listener != null
                ? NetworkSnapshot.extractSignalReading(listener.signalStrength)
                : new NetworkSnapshot.SignalReading(NetworkSnapshot.UNAVAILABLE, NetworkSnapshot.UNAVAILABLE,
                        NetworkSnapshot.UNAVAILABLE, -1, NetworkSnapshot.MeasurementSource.UNAVAILABLE);
        Integer ctxRsrp = sigReading.rsrpDbm() != NetworkSnapshot.UNAVAILABLE ? sigReading.rsrpDbm() : null;
        Integer ctxRsrq = sigReading.rsrqDb() != NetworkSnapshot.UNAVAILABLE ? sigReading.rsrqDb() : null;
        Integer ctxSinr = sigReading.sinrDb() != NetworkSnapshot.UNAVAILABLE ? sigReading.sinrDb() : null;
        String ctxSource = sigReading.source() != NetworkSnapshot.MeasurementSource.UNAVAILABLE ? sigReading.source().name() : null;
        Integer ctxNetVal = route == null ? null : (validated ? 1 : 0);
        maybeRecordSignalSample(prefs, wall, now, sigReading);

        boolean powerPause = prefs.getBoolean("battery", false) && getSystemService(PowerManager.class).isPowerSaveMode();
        boolean callPause = prefs.getBoolean("call", true) && onCall;
        boolean eligible = allowed && mobile && !paused && !powerPause && !callPause;
        long drop = prefs.getInt("dropSeconds", 5) * 1000L;
        long recovery = prefs.getInt("recoverySeconds", 10) * 1000L;
        String observation = route == null ? "Offline" : !validated || captive || vpn ? "Unknown"
                : wifi ? "Wi-Fi" : mobile ? radio : cellular ? "Other cellular" : "Unknown";
        observe(wall, now, observation);
        handler.postDelayed(observationTick, 30000);
        if (fallbackEstimator.isActive()) {
            fallbackEstimator.sample(TrafficStats.getMobileRxBytes(), TrafficStats.getMobileTxBytes(), mobile);
        }
        boolean hadIncident = policy.hasOpenIncident();
        long pendingDeadline = policy.deadline();
        String event = policy.update(radio, eligible, now, drop, recovery);
        if (hadIncident && !policy.hasOpenIncident() && event == null) {
            quietFallbackPending = false;
            endIncident(wall, paused ? "Paused" : callPause ? "Call" : powerPause ? "Battery Saver" : "Connection changed");
        }
        if (!eligible) {
            chosen4g = false;
            quietFallbackPending = false;
            if (checkIn != null) clearCheckIn();
        }
        if (event != null) {
            boolean quiet = isQuiet(prefs);
            if (event.startsWith("Recovered")) {
                int observedSubscription = subscription;
                String linkedIncident = incidentId;
                persist(history -> history.addWithContext(wall, event, null, "recovery_alert", "4G", "5G",
                        observedSubscription, "telephony_policy", linkedIncident,
                        ctxRsrp, ctxRsrq, ctxSinr, ctxSource, ctxNetVal));
                endIncident(wall, null);
                quietFallbackPending = false;
                if (checkIn != null) clearCheckIn();
                if (!quiet && !chosen4g && prefs.getBoolean("recovery", false)) {
                    notifications.notify(NOTIFY_ALERT, notification("drops", event, false));
                }
                chosen4g = false;
            } else {
                String reason = quiet ? "Quiet hours" : event.equals("Switched to 4G") ? null : "Alert cooldown";
                long start = pendingDeadline > 0 ? wall - (now - pendingDeadline + drop) : wall;
                if (event.equals("Switched to 4G") || incidentId == null) {
                    incidentId = java.util.UUID.randomUUID().toString();
                    fallbackEstimator.start(TrafficStats.getMobileRxBytes(), TrafficStats.getMobileTxBytes());
                }
                String linkedIncident = incidentId;
                var today = java.time.LocalDate.now();
                int todayDay = today.getDayOfMonth() + today.getMonthValue() * 100;
                int prevCount = prefs.getInt("widgetTodayKey", -1) == todayDay
                        && prefs.getInt("widgetTodayYear", today.getYear()) == today.getYear() ? prefs.getInt("widgetTodayFallbacks", 0) : 0;
                if (event.equals("Switched to 4G")) {
                    prefs.edit().putInt("widgetTodayKey", todayDay).putInt("widgetTodayYear", today.getYear())
                            .putInt("widgetTodayFallbacks", prevCount + 1).apply();
                }
                persist(history -> incidentRow = history.addWithContext(start, "Switched to 4G", reason,
                        "fallback_alert", "5G", "4G", subscription, "telephony_policy", linkedIncident,
                        ctxRsrp, ctxRsrq, ctxSinr, ctxSource, ctxNetVal));
            }
            if (!quiet && event.equals("Switched to 4G")) {
                if (prefs.getBoolean("checkIn", true)) {
                    checkIn = "guard://incident/" + incidentId;
                    activeCheckIn = checkIn;
                    nextFallbackReminderAt = now + prefs.getInt("reminderMinutes", 5) * 60000L;
                    showFallbackPrompt();
                } else {
                    notifications.notify(NOTIFY_ALERT, notification("drops", event, false));
                }
            } else if (quiet && event.equals("Switched to 4G")) {
                quietFallbackPending = true;
            }
        }
        boolean quietNow = isQuiet(prefs);
        boolean eligibleEnv = allowed && !paused && !powerPause && !callPause;
        boolean offlineNow = route == null || (!validated && !captive && !wifi && !mobile);
        if (offlineNow) {
            if (offlineSinceElapsed == 0) offlineSinceElapsed = now;
            if (Policy.outageDue(prefs.getBoolean("outageAlert", false), eligibleEnv, true,
                    offlineSinceElapsed, now, 30_000L, outageAlerted)) {
                outageAlerted = true;
                if (!quietNow) {
                    quietOutagePending = false;
                    notifications.notify(NOTIFY_OUTAGE, notification("drops", getString(R.string.notif_outage_offline), false));
                } else {
                    quietOutagePending = true;
                }
                int obsSub = subscription;
                persist(history -> history.add(wall, "Sustained outage detected",
                        quietNow ? "Quiet hours" : null, "outage_alert", null, "Offline", obsSub,
                        "connectivity_policy", null));
            }
        } else {
            quietOutagePending = false;
            if (outageAlerted) {
                notifications.cancel(NOTIFY_OUTAGE);
                outageAlerted = false;
                if (!quietNow && prefs.getBoolean("recovery", false)) {
                    notifications.notify(NOTIFY_OUTAGE, notification("drops", getString(R.string.notif_outage_restored), false));
                }
            }
            offlineSinceElapsed = 0;
        }
        boolean roamingNow = listener != null && listener.roaming;
        if (!roamingNow) {
            lastRoamingSub = -1;
            quietRoamingPending = false;
        } else if (Policy.roamingAlertDue(prefs.getBoolean("roamingAlert", false), eligibleEnv, true,
                subscription, lastRoamingSub, lastRoamingAtElapsed, now)) {
            lastRoamingSub = subscription;
            lastRoamingAtElapsed = now;
            if (!quietNow) {
                quietRoamingPending = false;
                notifications.notify(NOTIFY_ROAMING, notification("drops", getString(R.string.notif_roaming_active, simLabel), false));
            } else {
                quietRoamingPending = true;
            }
            int obsSub = subscription;
            persist(history -> history.add(wall, "Roaming active on " + simLabel,
                    quietNow ? "Quiet hours" : null, "roaming_alert", "Home", "Roaming", obsSub,
                    "telephony_policy", null));
        }
        String detail = listener != null ? NetworkSnapshot.radioDetailLabel(listener.inService, listener.display)
                : (wifi ? "Wi-Fi" : offlineNow ? "Offline" : "Unavailable");
        long displayElapsed = listener != null ? listener.displayAtElapsed : 0L;
        long signalElapsed = listener != null ? listener.signalAtElapsed : 0L;
        long serviceElapsed = listener != null ? listener.serviceAtElapsed : 0L;
        long latestElapsed = Math.max(displayElapsed, Math.max(signalElapsed, serviceElapsed));
        long latestWall = listener != null
                ? Math.max(listener.displayAtWall, Math.max(listener.signalAtWall, listener.serviceAtWall)) : 0L;
        snapshot = new NetworkSnapshot(subscription, simLabel, detail,
                sigReading.rsrpDbm(), sigReading.rsrqDb(), sigReading.sinrDb(),
                sigReading.androidLevel(), sigReading.source(), roamingNow,
                latestWall, latestElapsed, displayElapsed, signalElapsed, serviceElapsed, true);
        if (Policy.deferredFallbackDue(quietFallbackPending, quietNow, policy.hasOpenIncident(), eligible, radio)) {
            quietFallbackPending = false;
            if (prefs.getBoolean("checkIn", true)) {
                checkIn = "guard://incident/" + incidentId;
                activeCheckIn = checkIn;
                nextFallbackReminderAt = now + prefs.getInt("reminderMinutes", 5) * 60000L;
                showFallbackPrompt();
            } else {
                notifications.notify(NOTIFY_ALERT, notification("drops", getString(R.string.notif_fallback_title), false));
            }
        }
        if (Policy.deferredOutageDue(quietOutagePending, quietNow, prefs.getBoolean("outageAlert", false), eligibleEnv, offlineNow)) {
            quietOutagePending = false;
            notifications.notify(NOTIFY_OUTAGE, notification("drops", getString(R.string.notif_outage_offline), false));
        }
        if (Policy.deferredRoamingDue(quietRoamingPending, quietNow, prefs.getBoolean("roamingAlert", false), eligibleEnv, roamingNow, subscription)) {
            quietRoamingPending = false;
            notifications.notify(NOTIFY_ROAMING, notification("drops", getString(R.string.notif_roaming_active, simLabel), false));
        }
        String network = route == null ? "Offline" : captive ? "Sign-in required" :
                vpn ? "VPN connected" : !validated ? "Internet not verified" :
                wifi ? "Wi-Fi" : mobile ? radio + (radio.equals("5G") ? " reported" : "") : "Other connection";
        String mode = !allowed ? "Phone permission needed" : chosen4g ? "Intentional 4G" : paused || callPause || powerPause ? "Alerts paused" :
                !mobile ? "Waiting for mobile data" : !notifications.areNotificationsEnabled() ||
                notifications.getNotificationChannel("drops").getImportance() == NotificationManager.IMPORTANCE_NONE
                ? "Notifications disabled" : "Monitoring";
        String next = network + " · " + mode + " · Data SIM: " + simLabel;
        if (!next.equals(status)) {
            status = next;
            notifications.notify(1, notification("status", status, true));
        }
        publish();
        if (policy.deadline() > 0) handler.postDelayed(tick, Math.max(1, policy.deadline() - now));
        long snooze = Policy.snoozeDelay(until, wall);
        if (snooze > 0) handler.postDelayed(tick, snooze);
        if (checkIn != null && policy.hasOpenIncident() && eligible && radio.equals("4G")) {
            if (Policy.fallbackReminderDue(policy.hasOpenIncident(), chosen4g, eligible, radio, now, nextFallbackReminderAt)) {
                if (!quietNow) showFallbackPrompt();
                nextFallbackReminderAt = now + prefs.getInt("reminderMinutes", 5) * 60000L;
            }
            handler.postDelayed(tick, Math.max(1, nextFallbackReminderAt - now));
        }
        if ((quietFallbackPending || quietOutagePending || quietRoamingPending) && quietNow) {
            long quietEndDelay = Policy.quietEndDelayMillis(java.time.ZonedDateTime.now(),
                    prefs.getInt("quietStart", 22 * 60), prefs.getInt("quietEnd", 7 * 60));
            if (quietEndDelay > 0) handler.postDelayed(tick, quietEndDelay);
        }
        if (offlineNow && prefs.getBoolean("outageAlert", false) && !outageAlerted && eligibleEnv && offlineSinceElapsed > 0) {
            handler.postDelayed(tick, Math.max(1, offlineSinceElapsed + 30_000L - now));
        }
    }

    private boolean isQuiet(SharedPreferences prefs) {
        LocalTime time = LocalTime.now();
        int minuteOfDay = time.getHour() * 60 + time.getMinute();
        return prefs.getBoolean("quiet", false)
                && Policy.isQuiet(minuteOfDay, prefs.getInt("quietStart", 22 * 60), prefs.getInt("quietEnd", 7 * 60));
    }

    private void showFallbackPrompt() {
        if (checkIn == null) return;
        Notification prompt = new Notification.Builder(this, "drops")
                .setSmallIcon(R.drawable.ic_signal)
                .setContentTitle(getString(R.string.notif_fallback_title))
                .setContentText(getString(R.string.notif_fallback_text))
                .setContentIntent(recoveryGuide(checkIn))
                .setAutoCancel(true)
                .addAction(new Notification.Action.Builder(null, getString(R.string.notif_action_retry_5g), recoveryGuide(checkIn)).build())
                .addAction(new Notification.Action.Builder(null, getString(R.string.notif_action_stay_4g), incidentAction("stay4g")).build())
                .build();
        notifications.notify(NOTIFY_CHECKIN, prompt);
    }

    private void createDropChannel(NotificationManager manager) {
        GuardNotifications.createDropChannel(this, manager);
    }

    private void observe(long wall, long elapsed, String type) {
        if (observationType != null) {
            long start = observationTimelineWall;
            long elapsedDelta = elapsed - observationElapsed;
            String prior = observationType;
            boolean clockChanged = ActivityData.wallClockChanged(wall - observationWall, elapsedDelta);
            long intervalOffset = observationOffset;
            if (elapsedDelta >= 0 && elapsedDelta <= 90000) {
                if (!prior.equals(type) || elapsedDelta >= 30000 || clockChanged) {
                    long end = ActivityData.observationEnd(start, wall + intervalOffset, elapsedDelta);
                    boolean recordGap = !clockChanged && !suppressNextObservationGap;
                    int obsSub = subscription;
                    persist(history -> history.observe(start, end, prior, intervalOffset, recordGap, obsSub));
                    suppressNextObservationGap = false;
                    if (clockChanged) {
                        observationOffset = end - wall;
                    }
                }
                else return;
            }
            if (clockChanged) {
                if (elapsedDelta > 90000) {
                    observationOffset = start + elapsedDelta - wall;
                    int observedSubscription = subscription;
                    String linkedIncident = incidentId;
                    persist(history -> history.add(wall, "Monitoring gap detected", null, "monitoring_gap",
                            prior, type, observedSubscription, "observation_delay", linkedIncident));
                }
                suppressNextObservationGap = true;
                int observedSubscription = subscription;
                String linkedIncident = incidentId;
                long clockOffset = observationOffset;
                persist(history -> {
                    history.clockAdjustment(wall, clockOffset, prior, type, observedSubscription, linkedIncident);
                    settings(this).edit().putLong("observationClockOffset", clockOffset).apply();
                });
            } else if (elapsedDelta > 90000) {
                int observedSubscription = subscription;
                String linkedIncident = incidentId;
                persist(history -> history.add(wall, "Monitoring gap detected", null, "monitoring_gap",
                        prior, type, observedSubscription, "observation_delay", linkedIncident));
            }
        }
        observationType = type;
        observationWall = wall;
        observationTimelineWall = wall + observationOffset;
        observationElapsed = elapsed;
    }

    private void endIncident(long wall, String reason) {
        String closingIncident = incidentId;
        long estBytes = fallbackEstimator.finishAndReset();
        incidentId = null;
        persist(history -> {
            if (incidentRow != 0) history.closeIncident(incidentRow, wall, reason);
            if (closingIncident != null && estBytes >= 0L) {
                history.add(wall, "Estimated fallback mobile traffic: " + Formatters.formatDecimalBytes(estBytes),
                        "Estimate only", "fallback_traffic", null, null, subscription, "traffic_stats", closingIncident);
            }
            incidentRow = 0;
        });
    }

    private void maybeRecordSignalSample(SharedPreferences prefs, long wall, long elapsed, NetworkSnapshot.SignalReading reading) {
        if (!running || reading == null || !prefs.getBoolean(GuardPrefs.KEY_SIGNAL_HISTORY_ENABLED, true)) return;
        if (reading.source() == NetworkSnapshot.MeasurementSource.UNAVAILABLE) return;
        String tech = NetworkSnapshot.techGroup(reading.source());
        boolean techChanged = !tech.equals(lastSampledTech);
        boolean enoughTime = elapsed - lastSignalSampleElapsed >= 15_000L;
        boolean significantDelta = lastSampledRsrp == NetworkSnapshot.UNAVAILABLE
                || reading.rsrpDbm() == NetworkSnapshot.UNAVAILABLE
                || Math.abs(reading.rsrpDbm() - lastSampledRsrp) >= 3;
        if (!techChanged && !enoughTime && !(elapsed - lastSignalSampleElapsed >= 4_000L && significantDelta)) return;
        lastSignalSampleElapsed = elapsed;
        lastSampledRsrp = reading.rsrpDbm();
        lastSampledTech = tech;
        int obsSub = subscription;
        long offset = observationOffset;
        persist(history -> history.addSignalSample(wall, tech, reading.source().name(),
                reading.rsrpDbm(), reading.rsrqDb(), reading.sinrDb(), reading.androidLevel(), offset, obsSub));
    }

    private void persist(java.util.function.Consumer<History> work) {
        disk.execute(() -> {
            try { work.accept(History.get(this)); }
            catch (android.database.sqlite.SQLiteException error) {
                android.util.Log.w("GuardService", "Could not record network event", error);
            }
        });
    }

    static boolean shouldScheduleBudgetTick(long dailyLimit, long monthlyLimit,
                                            boolean hasAppBudgets, boolean weeklyEnabled) {
        return dailyLimit > 0 || monthlyLimit > 0 || hasAppBudgets || weeklyEnabled;
    }

    static int appBudgetNotificationId(int uid, boolean monthly) {
        return (monthly ? 2_000_000 : 1_000_000) + Math.max(0, uid);
    }

    private void checkBudget() {
        if (!running) return;
        if (com.guard5g.backup.BackupManager.isRestoreActive()) {
            handler.postDelayed(budgetTick, 5000L);
            return;
        }
        var prefs = settings(this);
        long legacyLimit = prefs.getLong("budgetMb", 0);
        boolean legacyDaily = prefs.getBoolean("budgetDaily", true);
        long dailyLimit = prefs.getLong("budgetDailyMb", legacyDaily ? legacyLimit : 0);
        long monthlyLimit = prefs.getLong("budgetMonthlyMb", legacyDaily ? 0 : legacyLimit);
        var appBudgets = AppBudgetStore.list(this);
        boolean weeklyEnabled = prefs.getBoolean(GuardPrefs.KEY_WEEKLY_SUMMARY, false);
        if (!shouldScheduleBudgetTick(dailyLimit, monthlyLimit, !appBudgets.isEmpty(), weeklyEnabled)) return;
        boolean weeklyDue = WeeklySummary.isDue(
                weeklyEnabled,
                prefs.getLong(GuardPrefs.KEY_LAST_WEEKLY_SUMMARY, 0L),
                System.currentTimeMillis());
        handler.postDelayed(budgetTick, 15 * 60000L);
        disk.execute(() -> {
            if (dailyLimit > 0) checkBudgetLimit(prefs, dailyLimit, 0, "daily");
            if (monthlyLimit > 0) checkBudgetLimit(prefs, monthlyLimit, prefs.getInt("resetDay", 1), "monthly");
            if (!appBudgets.isEmpty()) checkAppBudgets(prefs, appBudgets);
            if (weeklyDue) deliverWeeklySummary(prefs);
        });
    }

    private void checkAppBudgets(SharedPreferences prefs, java.util.List<AppBudgetStore.AppBudget> budgets) {
        if (!Usage.allowed(this)) return;
        var now = java.time.ZonedDateTime.now();
        long dayFrom = Usage.periodStart(now, 0).toInstant().toEpochMilli();
        long monthFrom = Usage.periodStart(now, prefs.getInt("resetDay", 1)).toInstant().toEpochMilli();
        long until = now.toInstant().toEpochMilli();
        var dayUsage = AppUsageRepository.query(this, dayFrom, until);
        var monthUsage = AppUsageRepository.query(this, monthFrom, until);
        handler.post(() -> {
            if (!running || !Usage.allowed(this) || !notifications.areNotificationsEnabled()
                    || notifications.getNotificationChannel("budget").getImportance() == NotificationManager.IMPORTANCE_NONE) return;
            var pm = getPackageManager();
            for (var snapshotBudget : budgets) {
                var budget = AppBudgetStore.find(this, snapshotBudget.uid());
                if (budget == null || !AppBudgetStore.matchesCurrentUidIdentity(pm, budget)) continue;
                if (budget.dailyMb() > 0 && dayUsage.mobileAvailable()) {
                    for (var entry : dayUsage.entries()) {
                        if (entry.uid() == budget.uid()) {
                            int level = AppBudgetStore.threshold(entry.mobileTotal(), budget.dailyMb(), budget.warnPercent());
                            String cycle = "daily/" + dayFrom + "/" + budget.dailyMb();
                            if (AppBudgetStore.shouldNotify(this, budget.uid(), "daily", cycle, level)) {
                                notifications.notify(appBudgetNotificationId(budget.uid(), false),
                                        notification("budget", getString(R.string.notif_app_budget_daily, budget.label(), level), false));
                            }
                            break;
                        }
                    }
                }
                if (budget.monthlyMb() > 0 && monthUsage.mobileAvailable()) {
                    for (var entry : monthUsage.entries()) {
                        if (entry.uid() == budget.uid()) {
                            int level = AppBudgetStore.threshold(entry.mobileTotal(), budget.monthlyMb(), budget.warnPercent());
                            String cycle = "monthly/" + monthFrom + "/" + budget.monthlyMb();
                            if (AppBudgetStore.shouldNotify(this, budget.uid(), "monthly", cycle, level)) {
                                notifications.notify(appBudgetNotificationId(budget.uid(), true),
                                        notification("budget", getString(R.string.notif_app_budget_monthly, budget.label(), level), false));
                            }
                            break;
                        }
                    }
                }
            }
        });
    }

    private void deliverWeeklySummary(SharedPreferences prefs) {
        long until = System.currentTimeMillis();
        long from = until - 7L * 24L * 60L * 60L * 1000L;
        var history = History.get(this);
        var summary = history.summary(from, until);
        var intervals = history.observations(from, until);
        var entries = history.recent();
        var report = StabilityAnalytics.compute(summary, intervals, entries, from, until, java.time.ZoneId.systemDefault());
        var usage = Usage.readRange(this, from, until);
        String topApp = null;
        if (Usage.allowed(this)) {
            var appQuery = AppUsageRepository.query(this, from, until);
            var sorted = AppUsageRepository.filterAndSort(appQuery.entries(),
                    AppUsageRepository.TransportFilter.MOBILE, AppUsageRepository.SortOrder.HIGHEST, false, "");
            if (!sorted.isEmpty()) topApp = sorted.get(0).label();
        }
        String body = WeeklySummary.formatNotificationBody(report, usage.mobile(), topApp);
        handler.post(() -> {
            if (!running || isQuiet(prefs) || !notifications.areNotificationsEnabled()) return;
            prefs.edit().putLong(GuardPrefs.KEY_LAST_WEEKLY_SUMMARY, until).apply();
            notifications.notify(10, notification("status", getString(R.string.notif_weekly_prefix, body), false));
        });
    }

    private void checkBudgetLimit(android.content.SharedPreferences prefs, long limit, int resetDay, String kind) {
        var reading = Usage.read(this, resetDay, false);
        if (reading.mobile() == null) return;
        int level = Usage.threshold(reading.mobile(), limit * 1000000L);
        if (level == 0) return;
        handler.post(() -> {
            long currentLimit = prefs.getLong(kind.equals("daily") ? "budgetDailyMb" : "budgetMonthlyMb", 0);
            if (currentLimit == 0 && prefs.getLong("budgetMb", 0) > 0
                    && prefs.getBoolean("budgetDaily", true) == kind.equals("daily")) {
                currentLimit = prefs.getLong("budgetMb", 0);
            }
            if (!running || currentLimit != limit || !Usage.allowed(this) ||
                    !notifications.areNotificationsEnabled() ||
                    notifications.getNotificationChannel("budget").getImportance() == NotificationManager.IMPORTANCE_NONE) return;
            String cycle = kind + "/" + reading.from() + "/" + limit;
            String cycleKey = kind.equals("daily") ? "budgetDailyCycle" : "budgetMonthlyCycle";
            String levelKey = kind.equals("daily") ? "budgetDailyLevel" : "budgetMonthlyLevel";
            int delivered = cycle.equals(prefs.getString(cycleKey, "")) ? prefs.getInt(levelKey, 0) : 0;
            if (level <= delivered) return;
            int notificationId = kind.equals("daily") ? NOTIFY_BUDGET_DAILY : NOTIFY_BUDGET_MONTHLY;
            notifications.notify(notificationId, notification("budget",
                    getString(kind.equals("daily") ? R.string.notif_daily_budget : R.string.notif_monthly_budget, level), false));
            prefs.edit().putString(cycleKey, cycle).putInt(levelKey, level).apply();
        });
    }

    private PendingIntent incidentAction(String action) {
        Intent intent = new Intent(this, GuardService.class).setAction(action).setData(Uri.parse(checkIn));
        return PendingIntent.getService(this, 4, intent,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    private PendingIntent recoveryGuide(String incidentId) {
        Intent intent = new Intent(this, MainActivity.class).setAction(MainActivity.ACTION_RECOVERY_GUIDE)
                .setData(Uri.parse(incidentId)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                        | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        return PendingIntent.getActivity(this, 3, intent, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    private Notification notification(String channel, String title, boolean ongoing) {
        boolean paused = pauseUntil(this) > System.currentTimeMillis();
        return GuardNotifications.build(this, channel, title, ongoing, paused);
    }
    private void publish() {
        GuardWidgetProvider.requestUpdate(this);
        if (onStatusChanged != null) onStatusChanged.run();
    }
    @Override public void onDestroy() {
        boolean wasRunning = running;
        running = false;
        snapshot = NetworkSnapshot.idle();
        handler.removeCallbacksAndMessages(null);
        if (wasRunning) {
            GuardTile.requestRefresh(this);
            observe(System.currentTimeMillis(), SystemClock.elapsedRealtime(), null);
            long stoppedAt = System.currentTimeMillis();
            endIncident(stoppedAt, "Monitoring stopped");
            persist(history -> history.add(stoppedAt, "Monitoring stopped", null, "monitoring",
                    null, null, subscription));
        }
        disk.shutdown();
        if (listener != null) selected.unregisterTelephonyCallback(listener);
        if (activeListener != null) base.unregisterTelephonyCallback(activeListener);
        if (networkListener != null) connectivity.unregisterNetworkCallback(networkListener);
        if (powerReceiverRegistered) unregisterReceiver(powerReceiver);
        clearCheckIn();
        if (wasRunning) stopForeground(STOP_FOREGROUND_REMOVE);
        if (!status.equals("Monitoring could not start")) status = "Monitoring is off";
        publish();
        super.onDestroy();
    }
}
