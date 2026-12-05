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
    static Runnable onStatusChanged;
    static final String START = "start", STOP = "stop", PAUSE = "pause", RESUME = "resume", REFRESH = "refresh";
    static boolean running;
    static String status = "Monitoring is off";
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Policy policy = new Policy();
    private final ExecutorService disk = Executors.newSingleThreadExecutor();
    private final Runnable tick = this::evaluate;
    private String radio = "Checking";
    private boolean onCall;
    private int subscription = -1;
    private TelephonyManager base, selected;
    private RadioListener listener;
    private ActiveListener activeListener;
    private ConnectivityManager connectivity;
    private ConnectivityManager.NetworkCallback networkListener;
    private NotificationManager notifications;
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
        if (STOP.equals(action)) {
            stopSelf();
            return START_NOT_STICKY;
        }
        if (!running && START.equals(action)) {
            notifications = getSystemService(NotificationManager.class);
            notifications.createNotificationChannel(new NotificationChannel("status", "Monitoring status", NotificationManager.IMPORTANCE_LOW));
            notifications.createNotificationChannel(new NotificationChannel("drops", "4G fallback alerts", NotificationManager.IMPORTANCE_HIGH));
            try {
                startForeground(1, notification("status", "Starting monitoring", true));
                running = true;
                startObservers();
            } catch (RuntimeException error) {
                status = "Monitoring could not start";
                publish();
                stopSelf();
                return START_NOT_STICKY;
            }
        }
        if (!running) { stopSelf(); return START_NOT_STICKY; }
        if (PAUSE.equals(action)) {
            settings(this).edit().putLong("pauseUntil", intent.getLongExtra("until", System.currentTimeMillis() + 3600000)).apply();
            notifications.cancel(2);
        } else if (RESUME.equals(action)) {
            settings(this).edit().remove("pauseUntil").apply();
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
        policy.reset();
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
        if (!running || connectivity == null) return;
        long now = SystemClock.elapsedRealtime();
        long wall = System.currentTimeMillis();
        long until = pauseUntil(this);
        boolean paused = until > wall;
        NetworkCapabilities route = connectivity.getNetworkCapabilities(connectivity.getActiveNetwork());
        boolean wifi = route != null && route.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
                && route.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);
        boolean mobile = route != null && route.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR);
        boolean allowed = checkSelfPermission(android.Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED;
        SharedPreferences prefs = settings(this);
        boolean powerPause = prefs.getBoolean("battery", false) && getSystemService(PowerManager.class).isPowerSaveMode();
        boolean callPause = prefs.getBoolean("call", true) && onCall;
        boolean eligible = allowed && mobile && !paused && !powerPause && !callPause;
        String event = policy.update(radio, eligible, now);
        if (event != null) {
            disk.execute(() -> {
                try { History.get(this).add(event); }
                catch (android.database.sqlite.SQLiteException error) {
                    android.util.Log.w("GuardService", "Could not record network event", error);
                }
            });
            int hour = LocalTime.now().getHour();
            boolean quiet = prefs.getBoolean("quiet", false) && (hour >= 22 || hour < 7);
            if (!quiet && (event.equals("Switched to 4G") ||
                    (event.startsWith("Recovered") && prefs.getBoolean("recovery", false)))) {
                notifications.notify(2, notification("drops", event, false));
            }
        }
        String network = wifi ? "Wi-Fi" : route == null ? "Offline" :
                mobile ? radio + (radio.equals("5G") ? " reported" : "") : "Other connection";
        String mode = !allowed ? "Phone permission needed" : paused || callPause || powerPause ? "Alerts paused" :
                !mobile ? "Waiting for mobile data" : !notifications.areNotificationsEnabled() ||
                notifications.getNotificationChannel("drops").getImportance() == NotificationManager.IMPORTANCE_NONE
                ? "Notifications disabled" : "Monitoring";
        String next = network + " · " + mode;
        if (!next.equals(status)) {
            status = next;
            notifications.notify(1, notification("status", status, true));
            publish();
        }
        if (policy.deadline() > 0) handler.postDelayed(tick, Math.max(1, policy.deadline() - now));
        if (paused && until != Long.MAX_VALUE && until - wall <= 3600000) handler.postDelayed(tick, until - wall);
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
        disk.shutdown();
        if (listener != null) selected.unregisterTelephonyCallback(listener);
        if (activeListener != null) base.unregisterTelephonyCallback(activeListener);
        if (networkListener != null) connectivity.unregisterNetworkCallback(networkListener);
        if (powerReceiverRegistered) unregisterReceiver(powerReceiver);
        stopForeground(STOP_FOREGROUND_REMOVE);
        if (!status.equals("Monitoring could not start")) status = "Monitoring is off";
        publish();
        super.onDestroy();
    }
}
