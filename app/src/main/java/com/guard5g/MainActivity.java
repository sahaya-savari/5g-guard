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
    private static final long COLD_SPLASH_MS = 3000;
    private static boolean splashShown;
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final ExecutorService diagnostics = Executors.newSingleThreadExecutor();
    private LinearLayout page;
    private int tab, generation;
    private boolean showingAbout;
    private ScrollView currentScroll;
    private int renderedScreen = -1;
    private int settingsScroll;
    private final Runnable closeAbout = () -> setAbout(false);
    private android.window.OnBackInvokedCallback aboutBack;
    private ConnectionCheck currentCheck;
    private java.util.concurrent.Future<?> updateTask;
    private boolean updating;
    private static final int EXPORT_HISTORY = 30;
    private int paper, surface, ink, muted, accent, onAccent, hairline;
    private TextView connectionCaption, connectionName, connectionStatus;
    private LinearLayout monitorIntro, pauseControls;
    private Button monitorButton, pauseButton;
    private final Runnable updates = () -> { if (tab == 0 && connectionName != null) updateHome(); };

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        if (!splashShown && state == null && Intent.ACTION_MAIN.equals(getIntent().getAction())
                && getIntent().hasCategory(Intent.CATEGORY_LAUNCHER)) {
            long deadline = SystemClock.uptimeMillis() + COLD_SPLASH_MS;
            getSplashScreen().setOnExitAnimationListener(splash -> {
                long remaining = deadline - SystemClock.uptimeMillis();
                if (remaining > 0) splash.postDelayed(splash::remove, remaining);
                else splash.remove();
            });
        }
        splashShown = true;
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
        int screen = showingAbout ? 3 : tab;
        int previousScroll = renderedScreen == screen && currentScroll != null ? currentScroll.getScrollY() : 0;
        renderedScreen = screen;
        boolean dark = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        paper = Color.parseColor(dark ? "#171815" : "#F3EEE4");
        surface = Color.parseColor(dark ? "#252720" : "#FFFAF1");
        ink = Color.parseColor(dark ? "#F4EFE5" : "#21231F");
        muted = Color.parseColor(dark ? "#C0BCB0" : "#575950");
        accent = Color.parseColor(dark ? "#FFAC91" : "#AD351C");
        onAccent = Color.parseColor(dark ? "#2B0C04" : "#FFFFFF");
        hairline = Color.parseColor(dark ? "#24F4EFE5" : "#1821231F");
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
        if (previousScroll > 0) scroll.post(() -> scroll.scrollTo(0, previousScroll));
        label(page, "5G GUARD", 13, accent, true);
        gap(page, 16);
        if (showingAbout) {
            about();
            return;
        }
        if (tab == 0) home();
        else if (tab == 1) activity();
        else settings();

        divider(root);
        LinearLayout nav = new LinearLayout(this);
        nav.setBackgroundColor(surface);
        nav.setPadding(dp(12), dp(5), dp(12), dp(5));
        root.addView(nav);
        String[] names = {"Home", "Activity", "Settings"};
        int[] icons = {R.drawable.ic_nav_home, R.drawable.ic_nav_activity, R.drawable.ic_nav_settings};
        for (int index = 0; index < names.length; index++) {
            int destination = index;
            boolean active = index == tab;
            Button item = action(names[index], false, () -> {
                if (tab != destination) { tab = destination; render(); }
            });
            item.setTextSize(12);
            item.setGravity(Gravity.CENTER);
            item.setPadding(dp(4), dp(6), dp(4), dp(6));
            item.setMinimumWidth(0);
            item.setMinWidth(0);
            item.setTextColor(active ? accent : muted);
            item.setTypeface(Typeface.create(active ? "sans-serif-medium" : "sans-serif", Typeface.NORMAL));
            item.setSelected(active);
            var icon = getDrawable(icons[index]).mutate();
            icon.setTint(active ? accent : muted);
            item.setCompoundDrawablesRelativeWithIntrinsicBounds(null, icon, null, null);
            item.setCompoundDrawablePadding(dp(3));
            item.setBackground(new android.graphics.drawable.RippleDrawable(
                    android.content.res.ColorStateList.valueOf(hairline), background(active ? paper : surface), null));
            var slot = new LinearLayout.LayoutParams(0, -2, 1);
            slot.setMargins(dp(3), 0, dp(3), 0);
            nav.addView(item, slot);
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
        label(page, "Activity", 34, ink, true).setAccessibilityHeading(true);
        gap(page, 6);
        label(page, "On-device connection summary, usage, and history.", 15, muted, false);
        gap(page, 18);
        LinearLayout summaryCard = card();
        label(summaryCard, "Today", 18, ink, true).setAccessibilityHeading(true);
        gap(summaryCard, 12);
        LinearLayout todayBody = column();
        summaryCard.addView(todayBody);
        label(todayBody, "Loading today’s summary…", 14, muted, false);

        gap(page, 16);
        LinearLayout toolsCard = card();
        label(toolsCard, "Tools & export", 18, ink, true).setAccessibilityHeading(true);
        gap(toolsCard, 6);
        settingsRow(toolsCard, "Data usage", "Mobile & Wi-Fi totals, daily or monthly budget", this::usageMenu);
        divider(toolsCard);
        settingsRow(toolsCard, "Export activity", "Preview fields and save as CSV", this::previewExport);

        gap(page, 16);
        LinearLayout eventsCard = card();
        label(eventsCard, "Recent changes", 18, ink, true).setAccessibilityHeading(true);
        gap(eventsCard, 4);
        label(eventsCard, "Last 30 days · up to 200 events", 13, muted, false);
        gap(eventsCard, 10);
        LinearLayout results = column();
        eventsCard.addView(results);
        int revision = generation;
        io.execute(() -> {
            try {
                var entries = History.get(this).recent();
                long now = System.currentTimeMillis();
                long today = Usage.periodStart(java.time.ZonedDateTime.now(), 0).toInstant().toEpochMilli();
                var summary = History.get(this).summary(today, now);
                runOnUiThread(() -> {
                    if (revision != generation || isDestroyed()) return;
                    todayBody.removeAllViews();
                    LinearLayout overview = new LinearLayout(this);
                    overview.addView(statTile("Observed", duration(summary.observed())), new LinearLayout.LayoutParams(0, -2, 1));
                    View spacer = new Space(this);
                    overview.addView(spacer, new LinearLayout.LayoutParams(dp(8), 1));
                    overview.addView(statTile("Monitoring gaps", duration(summary.gaps())), new LinearLayout.LayoutParams(0, -2, 1));
                    todayBody.addView(overview, new LinearLayout.LayoutParams(-1, -2));
                    gap(todayBody, 8);
                    for (int rowStart = 0; rowStart < ActivityData.CONNECTIONS.size(); rowStart += 2) {
                        LinearLayout row = new LinearLayout(this);
                        String left = ActivityData.CONNECTIONS.get(rowStart);
                        row.addView(statTile(left, duration(summary.durations().get(left))), new LinearLayout.LayoutParams(0, -2, 1));
                        row.addView(new Space(this), new LinearLayout.LayoutParams(dp(8), 1));
                        String right = ActivityData.CONNECTIONS.get(rowStart + 1);
                        row.addView(statTile(right, duration(summary.durations().get(right))), new LinearLayout.LayoutParams(0, -2, 1));
                        todayBody.addView(row, new LinearLayout.LayoutParams(-1, -2));
                        if (rowStart + 2 < ActivityData.CONNECTIONS.size()) gap(todayBody, 8);
                    }
                    if (entries.isEmpty()) label(results, "Connection changes will appear here.", 15, muted, false);
                    for (int i = 0; i < entries.size(); i++) {
                        History.Entry event = entries.get(i);
                        if (i > 0) divider(results);
                        LinearLayout item = column();
                        item.setPadding(0, dp(10), 0, dp(10));
                        label(item, event.title(), 16, ink, true);
                        String detail = DateFormat.getDateTimeInstance().format(new Date(event.time()));
                        if (event.end() != null) detail += " · " + duration(event.end() - event.time());
                        if (event.suppression() != null) detail += "\n" + event.suppression();
                        label(item, detail, 13, muted, false);
                        results.addView(item);
                    }
                });
            } catch (RuntimeException error) {
                runOnUiThread(() -> {
                    if (revision == generation && !isDestroyed()) {
                        todayBody.removeAllViews();
                        label(todayBody, "Summary unavailable.", 14, muted, false);
                        label(results, "History is temporarily unavailable.", 15, muted, false);
                    }
                });
            }
        });
    }

    private LinearLayout statTile(String caption, String value) {
        LinearLayout tile = column();
        tile.setBackground(background(paper));
        tile.setPadding(dp(12), dp(10), dp(12), dp(10));
        label(tile, caption, 12, muted, false);
        gap(tile, 2);
        label(tile, value, 16, ink, true);
        return tile;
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
        label(page, "Settings", 34, ink, true).setAccessibilityHeading(true);
        gap(page, 18);

        var prefs = GuardService.settings(this);
        LinearLayout alertsCard = card();
        label(alertsCard, "Alerts", 18, ink, true).setAccessibilityHeading(true);
        gap(alertsCard, 6);
        toggle(alertsCard, "Ask if I chose 4G", "One-time check-in when 4G persists", "checkIn", true);
        divider(alertsCard);
        toggle(alertsCard, "Alert when 5G returns", "Notify once reported 5G stabilizes", "recovery", false);
        divider(alertsCard);
        settingsRow(alertsCard, "Alert timing",
                "Drop: " + prefs.getInt("dropSeconds", 5) + " s · Recovery: " + prefs.getInt("recoverySeconds", 10) + " s",
                this::alertTiming);

        gap(page, 16);
        LinearLayout pauseCard = card();
        label(pauseCard, "Automatic pause", 18, ink, true).setAccessibilityHeading(true);
        gap(pauseCard, 6);
        toggle(pauseCard, "Pause during calls on the data SIM", "Mute alerts while a phone call is active", "call", true);
        divider(pauseCard);
        toggle(pauseCard, "Pause in Battery Saver", "Mute alerts when Battery Saver is enabled", "battery", false);
        divider(pauseCard);
        toggle(pauseCard, "Quiet hours", "Log eligible changes silently during this window", "quiet", false);
        divider(pauseCard);
        int quietStart = prefs.getInt("quietStart", 22 * 60);
        int quietEnd = prefs.getInt("quietEnd", 7 * 60);
        settingsRow(pauseCard, "Quiet hours schedule", formatTime(quietStart) + " – " + formatTime(quietEnd), this::quietSchedule);

        gap(page, 16);
        LinearLayout dataCard = card();
        label(dataCard, "Notifications", 18, ink, true).setAccessibilityHeading(true);
        gap(dataCard, 6);
        settingsRow(dataCard, "Test notification", "Check alert sound and visibility", () -> {
            if (!getSystemService(NotificationManager.class).areNotificationsEnabled()) {
                Toast.makeText(this, "Enable notifications in Android settings first.", Toast.LENGTH_LONG).show();
                return;
            }
            send("testAlert", 0);
        });
        divider(dataCard);
        settingsRow(dataCard, "Notification settings", "Manage channels and sounds in Android",
                () -> startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName())));
        gap(page, 16);
        LinearLayout historyCard = card();
        label(historyCard, "On-device history", 18, ink, true).setAccessibilityHeading(true);
        gap(historyCard, 6);
        settingsRow(historyCard, "Export activity", "Preview fields and save as CSV", this::previewExport);
        divider(historyCard);
        settingsRow(historyCard, "Clear activity", "Remove saved events and keep preferences", () -> new AlertDialog.Builder(this)
                .setTitle("Clear activity history?").setMessage("Your alert preferences will be kept.")
                .setNegativeButton("Cancel", null).setPositiveButton("Clear", (dialog, which) -> io.execute(() -> {
                    String message;
                    try { History.get(this).clear(); message = "Activity cleared"; }
                    catch (RuntimeException error) { message = "Could not clear activity"; }
                    String result = message;
                    runOnUiThread(() -> Toast.makeText(this, result, Toast.LENGTH_SHORT).show());
                })).show());

        gap(page, 16);
        LinearLayout updatesCard = card();
        label(updatesCard, "Updates", 18, ink, true).setAccessibilityHeading(true);
        gap(updatesCard, 6);
        settingsRow(updatesCard, "Check for updates", "Look for a newer version", this::checkForUpdates);
        divider(updatesCard);
        settingsRow(updatesCard, "Release history", "View published versions on GitHub", () -> openLink(AppUpdates.REPO + "/releases"));

        gap(page, 16);
        LinearLayout aboutCard = card();
        settingsRow(aboutCard, "About", "Version " + getPackageInfoVersion() + " · Privacy, license and project", () -> setAbout(true));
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

    private void quietSchedule() {
        var prefs = GuardService.settings(this);
        int start = prefs.getInt("quietStart", 22 * 60);
        int end = prefs.getInt("quietEnd", 7 * 60);
        new AlertDialog.Builder(this).setTitle("Quiet hours schedule")
                .setMessage("From: " + formatTime(start) + "\nTo: " + formatTime(end)
                        + "\n\nEligible changes during this window are logged silently when Quiet hours is on.")
                .setPositiveButton("From time", (d, w) -> pickQuietTime("quietStart", start))
                .setNeutralButton("To time", (d, w) -> pickQuietTime("quietEnd", end))
                .setNegativeButton("Done", null).show();
    }

    private void pickQuietTime(String key, int currentMinutes) {
        var picker = new TimePickerDialog(this, (view, hour, minute) -> {
            GuardService.settings(this).edit().putInt(key, hour * 60 + minute).apply();
            if (GuardService.running) send(GuardService.REFRESH, 0);
            render();
            quietSchedule();
        }, currentMinutes / 60, currentMinutes % 60, android.text.format.DateFormat.is24HourFormat(this));
        picker.setOnCancelListener(d -> quietSchedule());
        picker.show();
    }

    private String formatTime(int minutes) {
        java.util.Calendar cal = java.util.Calendar.getInstance();
        cal.set(java.util.Calendar.HOUR_OF_DAY, minutes / 60);
        cal.set(java.util.Calendar.MINUTE, minutes % 60);
        return android.text.format.DateFormat.getTimeFormat(this).format(cal.getTime());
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
        label(page, "Free, with no ads, payments, or tracking. Activity stays on this device.", 14, muted, false);
        gap(page, 20);
        LinearLayout documents = card();
        settingsRow(documents, "Privacy policy", () -> document("Privacy policy", "privacy.txt"));
        divider(documents);
        settingsRow(documents, "Terms and conditions", () -> document("Terms and conditions", "terms.txt"));
        divider(documents);
        settingsRow(documents, "Open-source details", this::openSource);
        gap(page, 16);
        LinearLayout project = card();
        label(project, "Project", 20, ink, true).setAccessibilityHeading(true);
        label(project, "Sahaya Savari F · Maintainer", 16, muted, false);
        gap(project, 6);
        settingsRow(project, "Maintainer profile", () -> openLink("https://github.com/sahaya-savari"));
        divider(project);
        settingsRow(project, "GitHub repository", () -> openLink(AppUpdates.REPO));
        divider(project);
        settingsRow(project, "Report an issue", () -> openLink(AppUpdates.REPO + "/issues"));
        divider(project);
        settingsRow(project, "Contribute", this::contribute);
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
        settingsRow(group, title, null, callback);
    }

    private void settingsRow(LinearLayout group, String title, String subtitle, Runnable callback) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(56));
        row.setPaddingRelative(dp(4), dp(12), dp(4), dp(12));
        android.util.TypedValue out = new android.util.TypedValue();
        getTheme().resolveAttribute(android.R.attr.selectableItemBackground, out, true);
        row.setBackgroundResource(out.resourceId);
        row.setClickable(true);
        row.setFocusable(true);
        row.setOnClickListener(ignored -> callback.run());

        LinearLayout textCol = column();
        label(textCol, title, 16, ink, false);
        if (subtitle != null && !subtitle.isEmpty()) {
            gap(textCol, 2);
            label(textCol, subtitle, 13, muted, false);
        }
        row.addView(textCol, new LinearLayout.LayoutParams(0, -2, 1));

        ImageView chevron = new ImageView(this);
        var drawable = getDrawable(R.drawable.ic_chevron).mutate();
        drawable.setTint(muted);
        chevron.setImageDrawable(drawable);
        chevron.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams iconParams = new LinearLayout.LayoutParams(dp(20), dp(20));
        iconParams.setMarginStart(dp(12));
        row.addView(chevron, iconParams);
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

    private void toggle(LinearLayout group, String title, String subtitle, String key, boolean initial) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(56));
        row.setPaddingRelative(dp(4), dp(10), dp(4), dp(10));
        LinearLayout textCol = column();
        label(textCol, title, 16, ink, false);
        if (subtitle != null && !subtitle.isEmpty()) {
            gap(textCol, 2);
            label(textCol, subtitle, 13, muted, false);
        }
        row.addView(textCol, new LinearLayout.LayoutParams(0, -2, 1));
        Switch control = new Switch(this);
        control.setChecked(GuardService.settings(this).getBoolean(key, initial));
        control.setContentDescription(title);
        control.setMinHeight(dp(48));
        control.setOnCheckedChangeListener((view, checked) -> {
            GuardService.settings(this).edit().putBoolean(key, checked).apply();
            if (GuardService.running) send(GuardService.REFRESH, 0);
        });
        row.setOnClickListener(ignored -> control.toggle());
        LinearLayout.LayoutParams switchParams = new LinearLayout.LayoutParams(-2, -2);
        switchParams.setMarginStart(dp(12));
        row.addView(control, switchParams);
        group.addView(row, new LinearLayout.LayoutParams(-1, -2));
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
        GradientDrawable bg = background(surface);
        bg.setStroke(dp(1), hairline);
        card.setBackground(bg);
        card.setPadding(dp(18), dp(18), dp(18), dp(18));
        page.addView(card, new LinearLayout.LayoutParams(-1, -2));
        return card;
    }

    private void divider(LinearLayout parent) {
        View line = new View(this);
        line.setBackgroundColor(hairline);
        parent.addView(line, new LinearLayout.LayoutParams(-1, Math.max(1, dp(1))));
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
