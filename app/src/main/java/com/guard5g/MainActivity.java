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
    private final ExecutorService diagnostics = Executors.newSingleThreadExecutor();
    private LinearLayout page;
    private int tab, generation;
    private boolean showingAbout;
    private ScrollView currentScroll;
    private int settingsScroll;
    private final Runnable closeAbout = () -> setAbout(false);
    private android.window.OnBackInvokedCallback aboutBack;
    private ConnectionCheck currentCheck;
    private java.util.concurrent.Future<?> updateTask;
    private boolean updating;
    private static final int EXPORT_HISTORY = 30;
    private int paper, surface, ink, muted, accent, onAccent;
    private TextView connectionCaption, connectionName, connectionStatus;
    private LinearLayout monitorIntro, pauseControls;
    private Button monitorButton, pauseButton;
    private final Runnable updates = () -> { if (tab == 0 && connectionName != null) updateHome(); };

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        if (state != null) {
            tab = state.getInt("tab");
            showingAbout = state.getBoolean("about");
            if (showingAbout) updateAboutBack();
        }
    }
    @Override protected void onSaveInstanceState(Bundle state) {
        state.putInt("tab", tab);
        state.putBoolean("about", showingAbout);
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
    @Override protected void onDestroy() {
        if (currentCheck != null) currentCheck.cancel();
        io.shutdown();
        diagnostics.shutdownNow();
        super.onDestroy();
    }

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
        setContentView(root);
        WindowInsetsController controller = getWindow().getInsetsController();
        if (controller != null) {
            int lightBars = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS |
                    WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
            controller.setSystemBarsAppearance(dark ? 0 : lightBars, lightBars);
        }
        root.requestApplyInsets();

        if (showingAbout) {
            LinearLayout header = column();
            header.setPadding(dp(24), dp(16), dp(24), dp(4));
            Button back = action("Back to Settings", false, closeAbout);
            header.addView(back, new LinearLayout.LayoutParams(-2, -2));
            root.addView(header, 0);
        }
        ScrollView scroll = new ScrollView(this);
        currentScroll = scroll;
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
        if (showingAbout) {
            about();
            return;
        }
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
        label(page, "Connection", 36, ink, true).setAccessibilityHeading(true);
        addTrustBadges();
        gap(page, 20);
        LinearLayout card = card();
        connectionCaption = label(card, "", 12, accent, true);
        gap(card, 12);
        connectionName = label(card, "", 42, ink, true);
        gap(card, 8);
        connectionStatus = label(card, "", 16, muted, false);
        monitorIntro = column();
        card.addView(monitorIntro);
        gap(monitorIntro, 12);
        label(monitorIntro, "Get a notification when your phone switches from 5G to 4G.", 16, muted, false);
        gap(page, 16);
        monitorButton = button(page, "", true,
                () -> { if (GuardService.running) send(GuardService.STOP, 0); else requestStart(); });
        pauseControls = column();
        page.addView(pauseControls);
        gap(pauseControls, 8);
        pauseButton = button(pauseControls, "", false, () -> {
            if (GuardService.pauseUntil(this) > System.currentTimeMillis()) send(GuardService.RESUME, 0);
            else pauseOptions();
        });
        updateHome();
        gap(page, 26);
        label(page, "Connection tools", 18, ink, true).setAccessibilityHeading(true);
        gap(page, 8);
        button(page, "Check connection", false, this::showConnectionCheck);
        gap(page, 8);
        button(page, "Network mode", false, this::networkMode);
    }

    private void addTrustBadges() {
        LinearLayout badges = new LinearLayout(this);
        badges.setBaselineAligned(false);
        int padding = dp(8);
        for (String name : new String[]{"No ads", "No tracking", "Open source"}) {
            TextView badge = new TextView(this);
            badge.setText(name);
            badge.setTextSize(12);
            badge.setTextColor(ink);
            badge.setGravity(Gravity.CENTER);
            badge.setPadding(padding, padding, padding, padding);
            badge.setBackground(background(surface));
            LinearLayout.LayoutParams item = new LinearLayout.LayoutParams(0, -2, 1);
            item.setMargins(dp(3), 0, dp(3), 0);
            badges.addView(badge, item);
        }
        gap(page, 10);
        page.addView(badges, new LinearLayout.LayoutParams(-1, -2));
        gap(page, 6);
        label(page, "Free utility · No payments · Data stays on this device", 13, muted, false);
    }

    private void updateHome() {
        boolean running = GuardService.running;
        String[] parts = GuardService.status.split(" · ", 2);
        setTextIfChanged(connectionCaption, running ? "CURRENT CONNECTION" : "CONNECTION MONITOR");
        setTextIfChanged(connectionName, running ? parts[0] : "5G / 4G");
        setTextIfChanged(connectionStatus, parts.length == 2 ? parts[1] : GuardService.status);
        setTextIfChanged(monitorButton, running ? "Stop monitoring" : "Start monitoring");
        setTextIfChanged(pauseButton, GuardService.pauseUntil(this) > System.currentTimeMillis() ? "Resume alerts" : "Pause alerts");
        monitorIntro.setVisibility(running ? View.GONE : View.VISIBLE);
        pauseControls.setVisibility(running ? View.VISIBLE : View.GONE);
    }

    private void setTextIfChanged(TextView view, String text) {
        if (!android.text.TextUtils.equals(view.getText(), text)) view.setText(text);
    }

    private void networkMode() {
        AlertDialog.Builder dialog = new AlertDialog.Builder(this).setTitle("Network mode")
                .setMessage(GuardService.status + "\n\nIn Android settings, choose your data SIM and look for Preferred network type. Options vary by phone and carrier. Use Automatic if a manual mode leaves you without service.")
                .setPositiveButton("Open network settings", (d, w) ->
                        systemSettings(Settings.ACTION_DATA_ROAMING_SETTINGS, Settings.ACTION_WIRELESS_SETTINGS))
                .setNegativeButton("Close", null);
        if (GuardService.running) dialog.setNeutralButton("Pause alerts first", (d, w) -> pauseOptions());
        dialog.show();
    }

    private void systemSettings(String... actions) {
        for (String action : actions) {
            try { startActivity(new Intent(action)); return; }
            catch (ActivityNotFoundException | SecurityException ignored) {}
        }
        Toast.makeText(this, "This settings screen is unavailable on your phone.", Toast.LENGTH_LONG).show();
    }

    private void showConnectionCheck() {
        new AlertDialog.Builder(this).setTitle("Check connection")
                .setMessage("Endpoint: " + ConnectionCheck.ENDPOINT
                        + "\nMethod: up to 3 HTTPS HEAD requests\nBody budget: 0 bytes. Connection and header traffic still use data."
                        + "\nTime budget: 15 seconds. The endpoint can see your IP address.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Run check", (dialog, which) -> runConnectionCheck())
                .show();
    }

    private void runConnectionCheck() {
        ConnectionCheck check = new ConnectionCheck();
        currentCheck = check;
        AlertDialog progress = new AlertDialog.Builder(this).setTitle("Checking connection")
                .setMessage("Sending test requests…").setNegativeButton("Cancel", (dialog, which) -> {}).create();
        progress.setOnDismissListener(dialog -> {
            check.cancel();
            if (currentCheck == check) currentCheck = null;
        });
        progress.show();
        Runnable timeout = () -> {
            if (!progress.isShowing()) return;
            progress.dismiss();
            new AlertDialog.Builder(this).setTitle("Connection check").setMessage("The check timed out after 15 seconds.")
                    .setPositiveButton("Done", null).show();
        };
        Handler timer = new Handler(Looper.getMainLooper());
        timer.postDelayed(timeout, ConnectionCheck.TIME_BUDGET_MS);
        diagnostics.execute(() -> {
            String result = check.run(getSystemService(android.net.ConnectivityManager.class));
            runOnUiThread(() -> {
                timer.removeCallbacks(timeout);
                if (isDestroyed() || !progress.isShowing() || result.isEmpty()) return;
                progress.dismiss();
                new AlertDialog.Builder(this).setTitle("Connection check").setMessage(result)
                        .setPositiveButton("Done", null).show();
            });
        });
    }

    private void activity() {
        label(page, "Activity", 36, ink, true).setAccessibilityHeading(true);
        gap(page, 12);
        label(page, "Recent changes recorded while monitoring. History stays on this device.", 16, muted, false);
        gap(page, 12);
        button(page, "Data usage", false, this::usageMenu);
        settingsRow(page, "Export activity", this::previewExport);
        gap(page, 20);
        LinearLayout results = column();
        page.addView(results);
        int revision = generation;
        io.execute(() -> {
            try {
                var entries = History.get(this).recent();
                long now = System.currentTimeMillis();
                long today = Usage.periodStart(java.time.ZonedDateTime.now(), 0).toInstant().toEpochMilli();
                var summary = History.get(this).summary(today, now);
                runOnUiThread(() -> {
                    if (revision != generation || isDestroyed()) return;
                    label(results, "Today", 20, ink, true).setAccessibilityHeading(true);
                    label(results, "Observed: " + duration(summary.observed()) + "\nMonitoring gaps: "
                            + duration(summary.gaps()), 16, ink, false);
                    for (String type : ActivityData.CONNECTIONS) {
                        label(results, type + " · " + duration(summary.durations().get(type)), 15, muted, false);
                    }
                    gap(results, 16);
                    if (entries.isEmpty()) label(results, "Connection changes will appear here.", 17, muted, false);
                    for (History.Entry event : entries) {
                        LinearLayout item = column();
                        item.setPadding(0, dp(12), 0, dp(12));
                        label(item, event.title(), 18, ink, true);
                        String detail = DateFormat.getDateTimeInstance().format(new Date(event.time()));
                        if (event.end() != null) detail += " · " + duration(event.end() - event.time());
                        if (event.suppression() != null) detail += "\n" + event.suppression();
                        label(item, detail, 14, muted, false);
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

    private String duration(long millis) {
        long seconds = Math.max(0, millis / 1000);
        if (seconds < 60) return seconds + " s";
        return seconds >= 3600 ? seconds / 3600 + " h " + seconds / 60 % 60 + " min" : seconds / 60 + " min";
    }

    private void usageMenu() {
        new AlertDialog.Builder(this).setTitle("Data usage")
                .setItems(new String[]{"Today", "Billing cycle", "Set data budget", "Open Android data limit settings"}, (d, item) -> {
                    switch (item) {
                        case 0 -> showUsage(0);
                        case 1 -> showUsage(GuardService.settings(this).getInt("resetDay", 1));
                        case 2 -> budget();
                        case 3 -> systemSettings(Settings.ACTION_DATA_USAGE_SETTINGS, Settings.ACTION_WIRELESS_SETTINGS);
                    }
                }).setNegativeButton("Close", null).show();
    }

    private void showUsage(int resetDay) {
        if (!Usage.allowed(this)) {
            new AlertDialog.Builder(this).setTitle("Usage access")
                    .setMessage("Allow Usage Access to read Android’s mobile and Wi-Fi totals. The figures stay on this device. Return here to refresh.")
                    .setPositiveButton("Open Usage Access", (d, w) -> systemSettings(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                    .setNegativeButton("Cancel", null).show();
            return;
        }
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle(resetDay == 0 ? "Today" : "Billing cycle")
                .setMessage("Reading totals…").setPositiveButton("Done", null).show();
        io.execute(() -> {
            var reading = Usage.read(this, resetDay, true);
            var prefs = GuardService.settings(this);
            long mb = prefs.getLong("budgetMb", 0);
            boolean applies = prefs.getBoolean("budgetDaily", true) == (resetDay == 0);
            String progress = applies && mb > 0 && reading.mobile() != null ?
                    "\nBudget: " + Math.round(reading.mobile() * 100.0 / (mb * 1000000L)) + "% of " + mb + " MB" : "";
            String range = DateFormat.getDateTimeInstance().format(new Date(reading.from()));
            String refreshed = DateFormat.getTimeInstance().format(new Date(reading.until()));
            runOnUiThread(() -> {
                if (dialog.isShowing() && !isDestroyed()) dialog.setMessage("Mobile (all SIMs): " + bytes(reading.mobile())
                        + "\nWi-Fi: " + bytes(reading.wifi()) + progress
                        + "\n\nSince " + range + "\nChecked at " + refreshed
                        + "\nAndroid totals may arrive with a delay.");
            });
        });
    }

    private String bytes(Long value) {
        if (value == null) return "Unavailable";
        return android.text.format.Formatter.formatFileSize(this, value);
    }

    private void budget() {
        var prefs = GuardService.settings(this);
        LinearLayout form = column();
        form.setPadding(dp(24), 0, dp(24), 0);
        EditText amount = new EditText(this);
        amount.setHint("Mobile budget in MB");
        amount.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        if (prefs.contains("budgetMb")) amount.setText(String.format(java.util.Locale.getDefault(), "%d", prefs.getLong("budgetMb", 0)));
        form.addView(amount);
        Switch daily = new Switch(this);
        daily.setText("Reset daily");
        daily.setChecked(prefs.getBoolean("budgetDaily", true));
        daily.setMinHeight(dp(48));
        form.addView(daily);
        EditText day = new EditText(this);
        day.setHint("Monthly reset day (1–31)");
        day.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        day.setText(String.format(java.util.Locale.getDefault(), "%d", prefs.getInt("resetDay", 1)));
        day.setEnabled(!daily.isChecked());
        daily.setOnCheckedChangeListener((view, enabled) -> day.setEnabled(!enabled));
        form.addView(day);
        label(form, "Warnings are checked while monitoring is on and Usage Access is enabled. Android controls hard limits.", 14, muted, false);
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle("Mobile data budget").setView(form)
                .setPositiveButton("Save", null).setNegativeButton("Cancel", null)
                .setNeutralButton("Remove", (d, w) -> {
                    prefs.edit().remove("budgetMb").apply();
                    if (GuardService.running) send(GuardService.REFRESH_BUDGET, 0);
                }).show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
            try {
                long limit = Long.parseLong(amount.getText().toString());
                if (limit < 1 || limit > 100000000) { amount.setError("Enter 1 to 100,000,000 MB"); return; }
                int reset = daily.isChecked() ? prefs.getInt("resetDay", 1) : Integer.parseInt(day.getText().toString());
                if (reset < 1 || reset > 31) { day.setError("Enter 1 to 31"); return; }
                prefs.edit().putLong("budgetMb", limit).putBoolean("budgetDaily", daily.isChecked())
                        .putInt("resetDay", reset).apply();
                if (GuardService.running) send(GuardService.REFRESH_BUDGET, 0);
                dialog.dismiss();
            } catch (NumberFormatException error) {
                Toast.makeText(this, "Enter a valid budget and reset day.", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void settings() {
        label(page, "Settings", 36, ink, true).setAccessibilityHeading(true);
        gap(page, 18);
        LinearLayout controls = card();
        label(controls, "Alerts", 20, ink, true).setAccessibilityHeading(true);
        toggle(controls, "Ask if I chose 4G", "checkIn", true);
        toggle(controls, "Pause during calls on the data SIM", "call", true);
        toggle(controls, "Pause in Battery Saver", "battery", false);
        toggle(controls, "Alert when 5G returns", "recovery", false);
        toggle(controls, "Quiet hours from 10 PM to 7 AM", "quiet", false);
        var prefs = GuardService.settings(this);
        settingsRow(controls, "Alert timing", this::alertTiming);
        label(controls, "Drop: " + prefs.getInt("dropSeconds", 5) + " s · Recovery: "
                + prefs.getInt("recoverySeconds", 10) + " s", 13, muted, false);
        settingsRow(controls, "Test notification", () -> {
            if (!getSystemService(NotificationManager.class).areNotificationsEnabled()) {
                Toast.makeText(this, "Enable notifications in Android settings first.", Toast.LENGTH_LONG).show();
                return;
            }
            send("testAlert", 0);
        });
        settingsRow(controls, "Notification settings", () -> startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName())));
        gap(page, 16);
        LinearLayout privacy = card();
        label(privacy, "On-device history", 20, ink, true).setAccessibilityHeading(true);
        label(privacy, "Activity displays up to 200 events from the last 30 days.", 16, muted, false);
        settingsRow(privacy, "Export activity", this::previewExport);
        settingsRow(privacy, "Clear activity", () -> new AlertDialog.Builder(this)
                .setTitle("Clear activity history?").setMessage("Your alert preferences will be kept.")
                .setNegativeButton("Cancel", null).setPositiveButton("Clear", (dialog, which) -> io.execute(() -> {
                    String message;
                    try { History.get(this).clear(); message = "Activity cleared"; }
                    catch (RuntimeException error) { message = "Could not clear activity"; }
                    String result = message;
                    runOnUiThread(() -> Toast.makeText(this, result, Toast.LENGTH_SHORT).show());
                })).show());
        gap(page, 16);
        LinearLayout aboutCard = card();
        settingsRow(aboutCard, "About", () -> setAbout(true));
        label(aboutCard, "5G Guard " + getPackageInfoVersion() + " · Free & open source", 13, muted, false);
    }

    private void alertTiming() {
        var prefs = GuardService.settings(this);
        new AlertDialog.Builder(this).setTitle("Alert timing")
                .setMessage("Drop: " + prefs.getInt("dropSeconds", 5) + " seconds. Recovery: "
                        + prefs.getInt("recoverySeconds", 10) + " seconds. The connection must stay stable for the full delay.")
                .setPositiveButton("Drop delay", (d, w) -> pickDelay("dropSeconds", "Drop delay", 5))
                .setNeutralButton("Recovery delay", (d, w) -> pickDelay("recoverySeconds", "Recovery delay", 10))
                .setNegativeButton("Done", null).show();
    }

    private void pickDelay(String key, String title, int fallback) {
        var prefs = GuardService.settings(this);
        int[] seconds = {3, 5, 10, 15, 30};
        String[] names = {"3 seconds", "5 seconds", "10 seconds", "15 seconds", "30 seconds"};
        int current = prefs.getInt(key, fallback);
        int selected = 0;
        for (int i = 0; i < seconds.length; i++) if (seconds[i] == current) selected = i;
        new AlertDialog.Builder(this).setTitle(title).setSingleChoiceItems(names, selected, (dialog, index) -> {
            prefs.edit().putInt(key, seconds[index]).apply();
            if (GuardService.running) send("refreshTiming", 0);
            dialog.dismiss();
            render();
            alertTiming();
        }).setNegativeButton("Cancel", (d, w) -> alertTiming()).show();
    }

    private void previewExport() {
        new AlertDialog.Builder(this).setTitle("Export activity")
                .setMessage("CSV fields\n• Start time (UTC)\n• Event\n• End time (UTC, if known)\n• Suppression reason (if recorded)\n\nExports up to 200 events from the past 30 days.")
                .setPositiveButton("Choose file", (d, w) -> startActivityForResult(
                        new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                                .setType("text/csv").putExtra(Intent.EXTRA_TITLE, "5g-guard-activity.csv"), EXPORT_HISTORY))
                .setNegativeButton("Cancel", null).show();
    }

    private void setAbout(boolean visible) {
        if (showingAbout == visible) return;
        if (visible && currentScroll != null) settingsScroll = currentScroll.getScrollY();
        showingAbout = visible;
        updateAboutBack();
        render();
        if (!visible) {
            ScrollView settings = currentScroll;
            settings.post(() -> settings.scrollTo(0, settingsScroll));
        }
    }

    private void updateAboutBack() {
        if (Build.VERSION.SDK_INT >= 33) {
            if (showingAbout) {
                aboutBack = closeAbout::run;
                getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                        android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT, aboutBack);
            } else {
                if (aboutBack != null) getOnBackInvokedDispatcher().unregisterOnBackInvokedCallback(aboutBack);
                aboutBack = null;
            }
        }
    }

    @android.annotation.SuppressLint("GestureBackNavigation") // Fallback for devices that deliver the legacy Back event.
    @Override public void onBackPressed() {
        if (showingAbout) closeAbout.run();
        else super.onBackPressed();
    }

    private void about() {
        label(page, "About", 36, ink, true).setAccessibilityHeading(true);
        gap(page, 8);
        label(page, "5G Guard · " + getPackageInfoVersion(), 16, muted, false);
        label(page, "Free utility · No ads · No payments · No tracking", 14, muted, false);
        gap(page, 20);
        LinearLayout documents = card();
        settingsRow(documents, "Privacy policy", () -> document("Privacy policy", "privacy.txt"));
        settingsRow(documents, "Terms and conditions", () -> document("Terms and conditions", "terms.txt"));
        settingsRow(documents, "Open-source details", this::openSource);
        gap(page, 16);
        LinearLayout project = card();
        label(project, "Project", 20, ink, true).setAccessibilityHeading(true);
        label(project, "Sahaya Savari F · Maintainer", 16, muted, false);
        settingsRow(project, "Maintainer profile", () -> openLink("https://github.com/sahaya-savari"));
        settingsRow(project, "GitHub repository", () -> openLink(AppUpdates.REPO));
        settingsRow(project, "Report an issue", () -> openLink(AppUpdates.REPO + "/issues"));
        settingsRow(project, "Contribute", this::contribute);
        gap(page, 16);
        LinearLayout releases = card();
        label(releases, "Updates", 20, ink, true).setAccessibilityHeading(true);
        settingsRow(releases, "Check for updates", this::checkForUpdates);
        settingsRow(releases, "Release history", () -> openLink(AppUpdates.REPO + "/releases"));
    }

    private void contribute() {
        new AlertDialog.Builder(this).setTitle("Contribute")
                .setMessage("You can report a device issue, suggest an improvement, or submit a pull request. Include your app and Android versions in bug reports. Remove personal information from logs or screenshots. Project code uses the MIT License.")
                .setPositiveButton("GitHub issues", (d, w) -> openLink(AppUpdates.REPO + "/issues"))
                .setNeutralButton("Pull requests", (d, w) -> openLink(AppUpdates.REPO + "/pulls"))
                .setNegativeButton("Close", null).show();
    }

    private void checkForUpdates() {
        if (updating) return;
        updating = true;
        AlertDialog progress = new AlertDialog.Builder(this).setTitle("Checking for updates")
                .setMessage("Looking for a signed APK on GitHub.").setNegativeButton("Close", null).create();
        progress.setOnDismissListener(dialog -> {
            if (updating) {
                updating = false;
                if (updateTask != null) updateTask.cancel(true);
            }
        });
        progress.show();
        updateTask = io.submit(() -> {
            try {
                var installed = getPackageManager().getPackageInfo(getPackageName(), 0);
                var ready = AppUpdates.staged(this);
                boolean prepared = ready.isFile() && AppUpdates.matchesInstalled(this, ready);
                var release = prepared ? null : AppUpdates.latest();
                runOnUiThread(() -> {
                    updating = false;
                    if (isDestroyed() || !progress.isShowing()) return;
                    progress.dismiss();
                    if (prepared) showInstall();
                    else if (release == null) updateMessage("No APK available", "A public signed APK is not available for this update channel.");
                    else if (!AppUpdates.newer(release.tag(), installed.versionName)) {
                        updateMessage("Up to date", "Installed version: " + installed.versionName);
                    } else {
                        String size = android.text.format.Formatter.formatFileSize(this, release.bytes());
                        new AlertDialog.Builder(this).setTitle("Update " + release.tag())
                                .setMessage("Download " + size + " from GitHub. Android will ask before installing.")
                                .setPositiveButton("Download", (d, w) -> downloadUpdate(release))
                                .setNegativeButton("Cancel", null).show();
                    }
                });
            } catch (Exception error) {
                runOnUiThread(() -> {
                    updating = false;
                    if (isDestroyed() || !progress.isShowing()) return;
                    progress.dismiss();
                    updateMessage("Couldn’t check for updates", "Check your connection and try again.");
                });
            }
        });
    }

    private void downloadUpdate(AppUpdates.Release release) {
        if (updating) return;
        updating = true;
        AlertDialog progress = new AlertDialog.Builder(this).setTitle("Downloading update")
                .setMessage("Checking the published checksum and signing certificate.").setNegativeButton("Close", null).create();
        progress.setOnDismissListener(dialog -> {
            if (updating) {
                updating = false;
                if (updateTask != null) updateTask.cancel(true);
            }
        });
        progress.show();
        updateTask = io.submit(() -> {
            try {
                AppUpdates.download(this, release);
                runOnUiThread(() -> {
                    updating = false;
                    if (isDestroyed() || !progress.isShowing()) return;
                    progress.dismiss();
                    showInstall();
                });
            } catch (Exception error) {
                runOnUiThread(() -> {
                    updating = false;
                    if (isDestroyed() || !progress.isShowing()) return;
                    progress.dismiss();
                    updateMessage("Couldn’t prepare the update", "Retry the download or check Releases for a compatible APK.");
                });
            }
        });
    }

    private void showInstall() {
        new AlertDialog.Builder(this).setTitle("Update ready")
                .setMessage("Close active monitoring before installing. Android will ask you to confirm the update.")
                .setPositiveButton("Open installer", (d, w) -> openInstaller())
                .setNegativeButton("Later", null).show();
    }

    private void openInstaller() {
        try {
            if (!getPackageManager().canRequestPackageInstalls()) {
                new AlertDialog.Builder(this).setTitle("Allow installs from 5G Guard")
                        .setMessage("Grant access in Android Settings. Then return to Updates and tap Check for updates to install the prepared APK.")
                        .setPositiveButton("Open Android Settings", (d, w) -> {
                            try {
                                startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                        android.net.Uri.parse("package:" + getPackageName())));
                            } catch (ActivityNotFoundException error) {
                                updateMessage("Install setting unavailable", "Open Releases to view the APK.");
                            }
                        }).setNegativeButton("Cancel", null).show();
                return;
            }
            startActivity(new Intent(Intent.ACTION_VIEW).setDataAndType(UpdateApkProvider.APK_URI, UpdateApkProvider.MIME)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));
        } catch (ActivityNotFoundException | SecurityException error) {
            updateMessage("Installer unavailable", "Open Releases to view the APK.");
        }
    }

    private void updateMessage(String title, String message) {
        new AlertDialog.Builder(this).setTitle(title).setMessage(message)
                .setNeutralButton("Open Releases", (d, w) -> openLink(AppUpdates.REPO + "/releases"))
                .setPositiveButton("Done", null).show();
    }

    private void settingsRow(LinearLayout group, String title, Runnable callback) {
        Button row = action(title, false, callback);
        row.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        row.setPaddingRelative(dp(14), dp(10), dp(14), dp(10));
        var chevron = getDrawable(R.drawable.ic_chevron).mutate();
        chevron.setTint(muted);
        row.setCompoundDrawablePadding(dp(12));
        row.setCompoundDrawablesRelativeWithIntrinsicBounds(null, null, chevron, null);
        group.addView(row, new LinearLayout.LayoutParams(-1, -2));
    }

    private String getPackageInfoVersion() {
        try {
            var info = getPackageManager().getPackageInfo(getPackageName(), 0);
            return info.versionName + " (" + info.getLongVersionCode() + ")";
        } catch (PackageManager.NameNotFoundException error) { return ""; }
    }

    private String readDocument(String file) {
        try (var reader = new java.io.InputStreamReader(getAssets().open(file), java.nio.charset.StandardCharsets.UTF_8)) {
            StringBuilder text = new StringBuilder();
            char[] buffer = new char[1024];
            int count;
            while ((count = reader.read(buffer)) != -1) text.append(buffer, 0, count);
            return text.toString();
        } catch (java.io.IOException error) { return "This document is unavailable."; }
    }

    private void document(String title, String file) {
        new AlertDialog.Builder(this).setTitle(title).setMessage(readDocument(file))
                .setPositiveButton("Done", null).show();
    }

    private void openSource() {
        new AlertDialog.Builder(this).setTitle("Open-source details")
                .setMessage("5G Guard project code uses the MIT License. Repository access depends on the host and your account.")
                .setPositiveButton("MIT license", (d, w) -> document("MIT License", "license.txt"))
                .setNeutralButton("GitHub", (d, w) -> openLink("https://github.com/sahaya-savari/5g-guard"))
                .setNegativeButton("GitLab", (d, w) -> openLink("https://gitlab.com/sahaya-savari/5g-guard")).show();
    }

    private void openLink(String url) {
        try { startActivity(new Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url))); }
        catch (ActivityNotFoundException error) {
            Toast.makeText(this, "No browser is available.", Toast.LENGTH_SHORT).show();
        }
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request != EXPORT_HISTORY || result != RESULT_OK || data == null || data.getData() == null) return;
        android.net.Uri destination = data.getData();
        io.execute(() -> {
            String message;
            try (var output = java.util.Objects.requireNonNull(getContentResolver().openOutputStream(destination, "wt"));
                 var writer = new java.io.OutputStreamWriter(output, java.nio.charset.StandardCharsets.UTF_8)) {
                writer.write(ActivityData.csv("start_utc", "event", "end_utc", "suppression_reason"));
                for (History.Entry entry : History.get(this).recent()) {
                    writer.write(ActivityData.csv(java.time.Instant.ofEpochMilli(entry.time()).toString(), entry.title(),
                            entry.end() == null ? null : java.time.Instant.ofEpochMilli(entry.end()).toString(), entry.suppression()));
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
        String[] options = {"30 minutes", "1 hour", "4 hours", "I chose 4G · until I resume"};
        long[] minutes = {30, 60, 240};
        new AlertDialog.Builder(this).setTitle("Pause alerts").setItems(options, (dialog, index) ->
                send(GuardService.PAUSE, index == 3 ? Long.MAX_VALUE : System.currentTimeMillis() + minutes[index] * 60000L))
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
    private TextView label(LinearLayout parent, String text, int size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextSize(size);
        view.setTextColor(color);
        if (bold) view.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        parent.addView(view, new LinearLayout.LayoutParams(-1, -2));
        return view;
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
    private Button button(LinearLayout parent, String title, boolean primary, Runnable action) {
        Button button = action(title, primary, action);
        parent.addView(button, new LinearLayout.LayoutParams(-1, -2));
        return button;
    }
    private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }
}
