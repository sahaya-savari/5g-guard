package com.guard5g;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.text.DateFormat;
import java.util.Date;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;

public final class MainActivity extends Activity {
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private LinearLayout page;
    private int tab, generation;
    private static final int EXPORT_HISTORY = 30;
    private int paper, surface, ink, muted, accent, onAccent;
    private final Runnable updates = () -> { if (tab == 0) render(); };

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        if (state != null) tab = state.getInt("tab");
    }
    @Override protected void onSaveInstanceState(Bundle state) {
        state.putInt("tab", tab);
        super.onSaveInstanceState(state);
    }
    @Override protected void onStart() {
        super.onStart();
        GuardService.onStatusChanged = updates;
        render();
    }
    @Override protected void onStop() {
        if (GuardService.onStatusChanged == updates) GuardService.onStatusChanged = null;
        super.onStop();
    }
    @Override protected void onDestroy() { io.shutdown(); super.onDestroy(); }

    private void render() {
        generation++;
        boolean dark = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        paper = Color.parseColor(dark ? "#171815" : "#F3EEE4");
        surface = Color.parseColor(dark ? "#252720" : "#FFFAF1");
        ink = Color.parseColor(dark ? "#F4EFE5" : "#21231F");
        muted = Color.parseColor(dark ? "#C0BCB0" : "#575950");
        accent = Color.parseColor(dark ? "#FFAC91" : "#AD351C");
        onAccent = Color.parseColor(dark ? "#2B0C04" : "#FFFFFF");
        LinearLayout root = column();
        root.setBackgroundColor(paper);
        root.setOnApplyWindowInsetsListener((view, insets) -> {
            android.graphics.Insets safe = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            view.setPadding(safe.left, safe.top, safe.right, safe.bottom);
            return insets;
        });
        getWindow().setStatusBarColor(Color.TRANSPARENT);
        getWindow().setNavigationBarColor(Color.TRANSPARENT);
        getWindow().getInsetsController().setSystemBarsAppearance(dark ? 0 :
                WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS,
                WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS);
        setContentView(root);
        root.requestApplyInsets();

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        page = column();
        page.setPadding(dp(24), dp(24), dp(24), dp(20));
        FrameLayout content = new FrameLayout(this);
        content.addView(page, new FrameLayout.LayoutParams(Math.min(getResources().getDisplayMetrics().widthPixels, dp(640)),
                -2, Gravity.CENTER_HORIZONTAL));
        scroll.addView(content);
        label(page, "5G GUARD", 13, accent, true);
        gap(page, 16);
        if (tab == 0) home();
        else if (tab == 1) activity();
        else settings();

        LinearLayout nav = new LinearLayout(this);
        nav.setBackgroundColor(surface);
        nav.setPadding(dp(8), dp(6), dp(8), dp(6));
        root.addView(nav);
        String[] names = {"Home", "Activity", "Settings"};
        for (int index = 0; index < names.length; index++) {
            int destination = index;
            TextView item = action(names[index], index == tab, () -> { tab = destination; render(); });
            item.setSelected(index == tab);
            nav.addView(item, new LinearLayout.LayoutParams(0, -2, 1));
        }
    }

    private void home() {
        label(page, "Connection", 36, ink, true);
        gap(page, 20);
        LinearLayout card = card();
        String[] parts = GuardService.status.split(" · ", 2);
        label(card, GuardService.running ? "CURRENT CONNECTION" : "CELLULAR MONITOR", 12, accent, true);
        gap(card, 12);
        label(card, GuardService.running ? parts[0] : "5G / 4G", 42, ink, true);
        gap(card, 8);
        label(card, parts.length == 2 ? parts[1] : GuardService.status, 16, muted, false);
        gap(card, 18);
        label(card, "Get an alert when your reported mobile connection drops from 5G to 4G.", 16, muted, false);
        gap(page, 16);
        button(page, GuardService.running ? "Stop monitoring" : "Start monitoring", true,
                () -> { if (GuardService.running) send(GuardService.STOP, 0); else requestStart(); });
        if (GuardService.running) {
            gap(page, 8);
            boolean paused = GuardService.pauseUntil(this) > System.currentTimeMillis();
            button(page, paused ? "Resume alerts" : "Pause alerts", false,
                    () -> { if (paused) send(GuardService.RESUME, 0); else pauseOptions(); });
        }
        gap(page, 18);
        button(page, "Open network settings", false, () -> startActivity(new Intent(Settings.ACTION_WIRELESS_SETTINGS)));
    }

    private void activity() {
        label(page, "Activity", 36, ink, true);
        gap(page, 12);
        label(page, "Recent changes recorded while monitoring. History stays on this device.", 16, muted, false);
        gap(page, 20);
        LinearLayout results = column();
        page.addView(results);
        int revision = generation;
        io.execute(() -> {
            try {
                var entries = History.get(this).recent();
                runOnUiThread(() -> {
                    if (revision != generation || isDestroyed()) return;
                    if (entries.isEmpty()) label(results, "Connection changes will appear here.", 17, muted, false);
                    for (History.Entry event : entries) {
                        LinearLayout item = column();
                        item.setPadding(0, dp(12), 0, dp(12));
                        label(item, event.title(), 18, ink, true);
                        label(item, DateFormat.getDateTimeInstance().format(new Date(event.time())), 14, muted, false);
                        results.addView(item);
                    }
                });
            } catch (RuntimeException error) {
                runOnUiThread(() -> {
                    if (revision == generation && !isDestroyed()) label(results, "History is temporarily unavailable.", 17, muted, false);
                });
            }
        });
    }

    private void settings() {
        label(page, "Settings", 36, ink, true);
        gap(page, 18);
        LinearLayout controls = card();
        label(controls, "Alerts", 20, ink, true);
        toggle(controls, "Pause during calls on the data SIM", "call", true);
        toggle(controls, "Pause in Battery Saver", "battery", false);
        toggle(controls, "Alert when 5G returns", "recovery", false);
        toggle(controls, "Quiet hours from 10 PM to 7 AM", "quiet", false);
        button(controls, "Notification settings", false, () -> startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName())));
        gap(page, 16);
        LinearLayout privacy = card();
        label(privacy, "On-device history", 20, ink, true);
        label(privacy, "Activity displays up to 200 events from the last 30 days.", 16, muted, false);
        button(privacy, "Export activity", false, () -> startActivityForResult(
                new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                        .setType("text/csv").putExtra(Intent.EXTRA_TITLE, "5g-guard-activity.csv"), EXPORT_HISTORY));
        button(privacy, "Clear activity", false, () -> new AlertDialog.Builder(this)
                .setTitle("Clear activity history?").setMessage("Your alert preferences will be kept.")
                .setNegativeButton("Cancel", null).setPositiveButton("Clear", (dialog, which) -> io.execute(() -> {
                    String message;
                    try { History.get(this).clear(); message = "Activity cleared"; }
                    catch (RuntimeException error) { message = "Could not clear activity"; }
                    String result = message;
                    runOnUiThread(() -> Toast.makeText(this, result, Toast.LENGTH_SHORT).show());
                })).show());
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request != EXPORT_HISTORY || result != RESULT_OK || data == null || data.getData() == null) return;
        android.net.Uri destination = data.getData();
        io.execute(() -> {
            String message;
            try (var output = java.util.Objects.requireNonNull(getContentResolver().openOutputStream(destination, "wt"));
                 var writer = new java.io.OutputStreamWriter(output, java.nio.charset.StandardCharsets.UTF_8)) {
                writer.write("timestamp_utc,event\n");
                for (History.Entry entry : History.get(this).recent()) {
                    writer.write(java.time.Instant.ofEpochMilli(entry.time()) + ",\"" +
                            entry.title().replace("\"", "\"\"") + "\"\n");
                }
                message = "Activity exported";
            } catch (java.io.IOException | RuntimeException error) {
                message = "Could not export activity";
            }
            String outcome = message;
            runOnUiThread(() -> Toast.makeText(this, outcome, Toast.LENGTH_SHORT).show());
        });
    }

    private void toggle(LinearLayout group, String title, String key, boolean initial) {
        Switch control = new Switch(this);
        control.setText(title);
        control.setTextSize(16);
        control.setTextColor(ink);
        control.setMinHeight(dp(56));
        control.setChecked(GuardService.settings(this).getBoolean(key, initial));
        control.setOnCheckedChangeListener((view, checked) -> {
            GuardService.settings(this).edit().putBoolean(key, checked).apply();
            if (GuardService.running) send(GuardService.REFRESH, 0);
        });
        group.addView(control, new LinearLayout.LayoutParams(-1, -2));
    }
    private void pauseOptions() {
        String[] options = {"30 minutes", "1 hour", "I chose 4G · until I resume"};
        new AlertDialog.Builder(this).setTitle("Pause alerts").setItems(options, (dialog, index) ->
                send(GuardService.PAUSE, index == 2 ? Long.MAX_VALUE : System.currentTimeMillis() + (index + 1) * 1800000L))
                .setNegativeButton("Cancel", null).show();
    }
    private void requestStart() {
        if (!getPackageManager().hasSystemFeature(PackageManager.FEATURE_TELEPHONY)) {
            Toast.makeText(this, "Cellular monitoring requires a phone with a mobile radio.", Toast.LENGTH_LONG).show();
            return;
        }
        if (checkSelfPermission(Manifest.permission.READ_PHONE_STATE) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.READ_PHONE_STATE}, 1);
        } else requestNotifications();
    }
    private void requestNotifications() {
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                && !GuardService.settings(this).getBoolean("notificationAsked", false)) {
            GuardService.settings(this).edit().putBoolean("notificationAsked", true).apply();
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 2);
        } else send(GuardService.START, 0);
    }
    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(requestCode, permissions, results);
        if (requestCode == 2) send(GuardService.START, 0);
        else if (requestCode == 1 && results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) requestNotifications();
        else if (requestCode == 1) new AlertDialog.Builder(this).setTitle("Phone access needed")
                .setMessage("5G Guard uses phone access to observe the active data SIM and reported network changes.")
                .setNegativeButton("Cancel", null).setPositiveButton("App settings", (dialog, index) ->
                        startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:" + getPackageName())))).show();
    }
    private void send(String action, long until) {
        Intent intent = new Intent(this, GuardService.class).setAction(action);
        if (until != 0) intent.putExtra("until", until);
        try {
            if (action.equals(GuardService.START)) startForegroundService(intent);
            else startService(intent);
        } catch (RuntimeException error) {
            Toast.makeText(this, "Android could not change monitoring right now.", Toast.LENGTH_LONG).show();
        }
    }
    private LinearLayout column() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }
    private LinearLayout card() {
        LinearLayout card = column();
        card.setBackground(background(surface));
        card.setPadding(dp(20), dp(20), dp(20), dp(20));
        page.addView(card, new LinearLayout.LayoutParams(-1, -2));
        return card;
    }
    private void label(LinearLayout parent, String text, int size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextSize(size);
        view.setTextColor(color);
        if (bold) view.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        parent.addView(view, new LinearLayout.LayoutParams(-1, -2));
    }
    private void gap(LinearLayout parent, int dp) { parent.addView(new Space(this), new LinearLayout.LayoutParams(1, dp(dp))); }
    private GradientDrawable background(int color) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(20));
        return drawable;
    }
    private Button action(String text, boolean primary, Runnable callback) {
        Button view = new Button(this);
        view.setText(text);
        view.setAllCaps(false);
        view.setTextSize(15);
        view.setMinHeight(dp(52));
        view.setTextColor(primary ? onAccent : ink);
        view.setBackground(new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(0x3320211F), background(primary ? accent : surface), null));
        view.setOnClickListener(ignored -> callback.run());
        return view;
    }
    private void button(LinearLayout parent, String title, boolean primary, Runnable action) {
        parent.addView(action(title, primary, action), new LinearLayout.LayoutParams(-1, -2));
    }
    private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }
}
