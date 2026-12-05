package com.guard5g;

import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.net.*;
import android.os.*;
import android.telephony.*;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;
import java.time.LocalTime;

public final class GuardService extends Service {
    private static final int NOTIFY_ALERT = 2;
    private static final int NOTIFY_CHECKIN = 4;

    enum CheckInAction { DISMISS_ORPHAN, IGNORE_STALE, APPLY }

    static CheckInAction resolveCheckInAction(String currentId, String actionId, boolean incidentOpen) {
        if (currentId == null) return CheckInAction.DISMISS_ORPHAN;
        if (!currentId.equals(actionId)) return CheckInAction.IGNORE_STALE;
        return incidentOpen ? CheckInAction.APPLY : CheckInAction.DISMISS_ORPHAN;
    }

    private void clearCheckIn() {
        checkIn = null;
        getSystemService(NotificationManager.class).cancel(NOTIFY_CHECKIN);
    }

    static Runnable onStatusChanged;
    static final String START = "start", STOP = "stop", PAUSE = "pause", RESUME = "resume", REFRESH = "refresh",
            REFRESH_BUDGET = "refreshBudget";
    static boolean running;
    static String status = "Monitoring is off";
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Policy policy = new Policy();
    private final ExecutorService disk = Executors.newSingleThreadExecutor();
    private final Runnable tick = this::evaluate;
    private final Runnable budgetTick = this::checkBudget;
    private final Runnable observationTick = this::evaluate;
    private long observationWall, observationElapsed;
    private String observationType;
    private long incidentRow; // Accessed only by the disk executor.
    private String radio = "Checking";
    private boolean onCall;
    private int subscription = -1;
    private TelephonyManager base, selected;
    private RadioListener listener;
    private ActiveListener activeListener;
    private ConnectivityManager connectivity;
    private ConnectivityManager.NetworkCallback networkListener;
    private NotificationManager notifications;
    private String checkIn;
    private boolean chosen4g;
    private boolean powerReceiverRegistered;
    private final BroadcastReceiver powerReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) { evaluate(); }
    };

    private final class RadioListener extends TelephonyCallback implements
            TelephonyCallback.DisplayInfoListener, TelephonyCallback.CallStateListener, TelephonyCallback.ServiceStateListener {
        private boolean inService;
        private TelephonyDisplayInfo display;
        private void updateRadio() {
            if (listener != this) return;
            String next = "Checking";
            if (inService && display != null) {
                int type = display.getNetworkType();
                int override = display.getOverrideNetworkType();
                next = type == TelephonyManager.NETWORK_TYPE_NR ||
                    override == TelephonyDisplayInfo.OVERRIDE_NETWORK_TYPE_NR_NSA ||
                    override == TelephonyDisplayInfo.OVERRIDE_NETWORK_TYPE_NR_ADVANCED ? "5G" :
                    type == TelephonyManager.NETWORK_TYPE_LTE ? "4G" : "Other cellular";
            }
            if (!next.equals(radio)) policy.changedRadio();
            radio = next;
            evaluate();
        }
        public void onDisplayInfoChanged(TelephonyDisplayInfo value) { display = value; updateRadio(); }
        public void onCallStateChanged(int value) {
            if (listener != this) return;
            onCall = value != TelephonyManager.CALL_STATE_IDLE;
            evaluate();
        }
        public void onServiceStateChanged(ServiceState value) {
            inService = value.getState() == ServiceState.STATE_IN_SERVICE;
            updateRadio();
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
        boolean respondingToCheckIn = "choose4g".equals(action) || "keepAlerts".equals(action);
        if ("testAlert".equals(action)) {
            NotificationManager manager = getSystemService(NotificationManager.class);
            createDropChannel(manager);
            manager.notify(5, notification("drops", "5G Guard test notification", false));
            if (!running) stopSelf();
            return START_NOT_STICKY;
        }
        if (STOP.equals(action)) {
            stopSelf();
            return START_NOT_STICKY;
        }
        if (!running && START.equals(action)) {
            notifications = getSystemService(NotificationManager.class);
            clearCheckIn();
            notifications.createNotificationChannel(new NotificationChannel("status", "Monitoring status", NotificationManager.IMPORTANCE_LOW));
            createDropChannel(notifications);
            notifications.createNotificationChannel(new NotificationChannel("budget", "Mobile data budget", NotificationManager.IMPORTANCE_DEFAULT));
            try {
                startForeground(1, notification("status", "Starting monitoring", true));
                running = true;
                startObservers();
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
            stopSelf();
            return START_NOT_STICKY;
        }
        if (respondingToCheckIn) {
            CheckInAction decision = resolveCheckInAction(checkIn, intent.getDataString(), policy.hasOpenIncident());
            if (decision == CheckInAction.IGNORE_STALE) return START_NOT_STICKY;
            clearCheckIn();
            if (decision == CheckInAction.DISMISS_ORPHAN) return START_NOT_STICKY;
            chosen4g = "choose4g".equals(action);
            if (chosen4g) persist(history -> {
                if (incidentRow != 0) history.markSuppression(incidentRow, "User chose 4G");
            });
        }
        if (PAUSE.equals(action)) {
            settings(this).edit().putLong("pauseUntil", intent.getLongExtra("until", System.currentTimeMillis() + 3600000)).apply();
            clearCheckIn();
        } else if (RESUME.equals(action)) {
            settings(this).edit().remove("pauseUntil").apply();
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
        if (listener != null) selected.unregisterTelephonyCallback(listener);
        listener = null;
        subscription = id;
        endIncident(System.currentTimeMillis(), "Data SIM changed");
        policy.reset();
        chosen4g = false;
        if (checkIn != null) clearCheckIn();
        radio = SubscriptionManager.isValidSubscriptionId(id) ? "Checking" : "No active data SIM";
        onCall = false;
        if (SubscriptionManager.isValidSubscriptionId(id)) {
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
        SharedPreferences prefs = settings(this);
        boolean powerPause = prefs.getBoolean("battery", false) && getSystemService(PowerManager.class).isPowerSaveMode();
        boolean callPause = prefs.getBoolean("call", true) && onCall;
        boolean eligible = allowed && mobile && !paused && !powerPause && !callPause;
        long drop = prefs.getInt("dropSeconds", 5) * 1000L;
        long recovery = prefs.getInt("recoverySeconds", 10) * 1000L;
        observe(wall, now, wifi && validated && !vpn ? "Wi-Fi" : mobile ? radio : "Unknown");
        handler.postDelayed(observationTick, 30000);
        boolean hadIncident = policy.hasOpenIncident();
        long pendingDeadline = policy.deadline();
        String event = policy.update(radio, eligible, now, drop, recovery);
        if (hadIncident && !policy.hasOpenIncident() && event == null) {
            endIncident(wall, paused ? "Paused" : callPause ? "Call" : powerPause ? "Battery Saver" : "Connection changed");
        }
        if (!eligible) {
            chosen4g = false;
            if (checkIn != null) clearCheckIn();
        }
        if (event != null) {
            LocalTime nowTime = LocalTime.now();
            int minuteOfDay = nowTime.getHour() * 60 + nowTime.getMinute();
            boolean quiet = prefs.getBoolean("quiet", false)
                    && Policy.isQuiet(minuteOfDay, prefs.getInt("quietStart", 22 * 60), prefs.getInt("quietEnd", 7 * 60));
            if (event.startsWith("Recovered")) {
                endIncident(wall, null);
                if (checkIn != null) clearCheckIn();
                if (!quiet && !chosen4g && prefs.getBoolean("recovery", false)) {
                    notifications.notify(NOTIFY_ALERT, notification("drops", event, false));
                }
                chosen4g = false;
            } else {
                String reason = quiet ? "Quiet hours" : event.equals("Switched to 4G") ? null : "Alert cooldown";
                long start = pendingDeadline > 0 ? wall - (now - pendingDeadline + drop) : wall;
                persist(history -> incidentRow = history.add(start, "Switched to 4G", reason));
            }
            if (!quiet && event.equals("Switched to 4G")) {
                if (prefs.getBoolean("checkIn", true)) {
                    checkIn = "guard://incident/" + java.util.UUID.randomUUID();
                    Notification.Builder prompt = new Notification.Builder(this, "drops")
                            .setSmallIcon(R.drawable.ic_signal)
                            .setContentTitle("You’re on 4G")
                            .setContentText("Did you switch on purpose?")
                            .setAutoCancel(true)
                            .addAction(new Notification.Action.Builder(null, "I chose 4G", incidentAction("choose4g")).build())
                            .addAction(new Notification.Action.Builder(null, "Keep alerts on", incidentAction("keepAlerts")).build());
                    notifications.notify(NOTIFY_CHECKIN, prompt.build());
                } else {
                    notifications.notify(NOTIFY_ALERT, notification("drops", event, false));
                }
            }
        }
        String network = route == null ? "Offline" : captive ? "Sign-in required" :
                vpn ? "VPN connected" : !validated ? "Internet not verified" :
                wifi ? "Wi-Fi" : mobile ? radio + (radio.equals("5G") ? " reported" : "") : "Other connection";
        String mode = !allowed ? "Phone permission needed" : chosen4g ? "Intentional 4G" : paused || callPause || powerPause ? "Alerts paused" :
                !mobile ? "Waiting for mobile data" : !notifications.areNotificationsEnabled() ||
                notifications.getNotificationChannel("drops").getImportance() == NotificationManager.IMPORTANCE_NONE
                ? "Notifications disabled" : "Monitoring";
        String next = network + " · " + mode;
        if (!next.equals(status)) {
            status = next;
            notifications.notify(1, notification("status", status, true));
        }
        publish();
        if (policy.deadline() > 0) handler.postDelayed(tick, Math.max(1, policy.deadline() - now));
        long snooze = Policy.snoozeDelay(until, wall);
        if (snooze > 0) handler.postDelayed(tick, snooze);
    }

    private void createDropChannel(NotificationManager manager) {
        manager.createNotificationChannel(new NotificationChannel("drops", "4G fallback alerts", NotificationManager.IMPORTANCE_HIGH));
    }

    private void observe(long wall, long elapsed, String type) {
        if (observationType != null) {
            long start = observationWall;
            long elapsedDelta = elapsed - observationElapsed;
            String prior = observationType;
            if (elapsedDelta >= 0 && elapsedDelta <= 90000 && Math.abs(wall - start - elapsedDelta) <= 2000) {
                if (!prior.equals(type) || elapsedDelta >= 30000) persist(history -> history.observe(start, wall, prior));
                else return;
            }
        }
        observationType = type;
        observationWall = wall;
        observationElapsed = elapsed;
    }

    private void endIncident(long wall, String reason) {
        persist(history -> {
            if (incidentRow != 0) history.closeIncident(incidentRow, wall, reason);
            incidentRow = 0;
        });
    }

    private void persist(java.util.function.Consumer<History> work) {
        disk.execute(() -> {
            try { work.accept(History.get(this)); }
            catch (android.database.sqlite.SQLiteException error) {
                android.util.Log.w("GuardService", "Could not record network event", error);
            }
        });
    }

    private void checkBudget() {
        if (!running) return;
        var prefs = settings(this);
        long limit = prefs.getLong("budgetMb", 0);
        if (limit <= 0) return;
        int day = prefs.getBoolean("budgetDaily", true) ? 0 : prefs.getInt("resetDay", 1);
        handler.postDelayed(budgetTick, 15 * 60000L);
        disk.execute(() -> {
            var reading = Usage.read(this, day, false);
            if (reading.mobile() == null) return;
            long bytes = limit * 1000000L;
            int level = reading.mobile() >= bytes ? 100 : reading.mobile() >= bytes * 4 / 5 ? 80 : 0;
            if (level == 0) return;
            handler.post(() -> {
                if (!running || prefs.getLong("budgetMb", 0) != limit ||
                        (prefs.getBoolean("budgetDaily", true) ? 0 : prefs.getInt("resetDay", 1)) != day ||
                        !Usage.allowed(this) || !notifications.areNotificationsEnabled() ||
                        notifications.getNotificationChannel("budget").getImportance() == NotificationManager.IMPORTANCE_NONE) return;
                String cycle = day + "/" + reading.from() + "/" + limit;
                int delivered = cycle.equals(prefs.getString("budgetCycle", "")) ? prefs.getInt("budgetLevel", 0) : 0;
                if (level <= delivered) return;
                notifications.notify(3, notification("budget", "Mobile data budget: " + level + "% reached", false));
                prefs.edit().putString("budgetCycle", cycle).putInt("budgetLevel", level).apply();
            });
        });
    }

    private PendingIntent incidentAction(String action) {
        Intent intent = new Intent(this, GuardService.class).setAction(action).setData(Uri.parse(checkIn));
        return PendingIntent.getService(this, 0, intent, PendingIntent.FLAG_IMMUTABLE);
    }

    private Notification notification(String channel, String title, boolean ongoing) {
        PendingIntent open = PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder builder = new Notification.Builder(this, channel)
                .setSmallIcon(R.drawable.ic_signal).setContentTitle(title).setContentIntent(open)
                .setOnlyAlertOnce(ongoing).setOngoing(ongoing).setAutoCancel(!ongoing);
        if (ongoing) {
            boolean paused = pauseUntil(this) > System.currentTimeMillis();
            builder.addAction(new Notification.Action.Builder(null, paused ? "Resume" : "Pause 1 hour",
                    command(paused ? RESUME : PAUSE, 1)).build());
            builder.addAction(new Notification.Action.Builder(null, "Stop", command(STOP, 2)).build());
        }
        return builder.build();
    }
    private PendingIntent command(String action, int id) {
        return PendingIntent.getService(this, id, new Intent(this, GuardService.class).setAction(action), PendingIntent.FLAG_IMMUTABLE);
    }
    private void publish() { if (onStatusChanged != null) onStatusChanged.run(); }
    @Override public void onDestroy() {
        running = false;
        handler.removeCallbacksAndMessages(null);
        observe(System.currentTimeMillis(), SystemClock.elapsedRealtime(), null);
        endIncident(System.currentTimeMillis(), "Monitoring stopped");
        disk.shutdown();
        if (listener != null) selected.unregisterTelephonyCallback(listener);
        if (activeListener != null) base.unregisterTelephonyCallback(activeListener);
        if (networkListener != null) connectivity.unregisterNetworkCallback(networkListener);
        if (powerReceiverRegistered) unregisterReceiver(powerReceiver);
        clearCheckIn();
        stopForeground(STOP_FOREGROUND_REMOVE);
        if (!status.equals("Monitoring could not start")) status = "Monitoring is off";
        publish();
        super.onDestroy();
    }
}
