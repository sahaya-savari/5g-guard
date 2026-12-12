package com.guard5g;

import android.Manifest;
import com.guard5g.analytics.DataForecastEngine;
import com.guard5g.analytics.PeriodComparisonAnalytics;
import com.guard5g.analytics.SignalAnalytics;
import com.guard5g.analytics.SignalQualityEvaluator;
import com.guard5g.analytics.StabilityAnalytics;
import com.guard5g.analytics.UsageInsightsEngine;
import com.guard5g.backup.BackupController;
import com.guard5g.backup.BackupManager;
import com.guard5g.budget.AppBudgetStore;
import com.guard5g.budget.MobilePlanStore;
import com.guard5g.diagnostics.DiagnosticReport;
import com.guard5g.history.IncidentGroup;
import com.guard5g.monitoring.AdaptiveRecommendations;
import com.guard5g.monitoring.MonitoringHealth;
import com.guard5g.monitoring.MonitoringReliability;
import com.guard5g.net.NetworkIntelligence;
import com.guard5g.preferences.AlertProfile;
import com.guard5g.preferences.GuardPrefs;
import com.guard5g.speedtest.LibreSpeedDirectory;
import com.guard5g.speedtest.LibreSpeedHttpEngine;
import com.guard5g.speedtest.SpeedTestProvider;
import com.guard5g.ui.AboutAndHelp;
import com.guard5g.ui.Charts;
import com.guard5g.ui.DialogHelper;
import com.guard5g.ui.HelpCenter;
import com.guard5g.ui.HelpTopicRegistry;
import com.guard5g.ui.NetworkModeGuide;
import com.guard5g.ui.SettingsSearchRegistry;
import com.guard5g.ui.ThemePalette;
import com.guard5g.ui.UiComponents;
import com.guard5g.update.UpdateController;
import com.guard5g.usage.AppUsageRepository;
import com.guard5g.util.Formatters;
import android.app.*;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.color.DynamicColors;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.navigation.NavigationBarView;
import com.google.android.material.navigationrail.NavigationRailView;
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
import android.net.TrafficStats;
import java.text.DateFormat;
import java.util.Date;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;

public final class MainActivity extends AppCompatActivity {
    static final String ACTION_RECOVERY_GUIDE = "com.guard5g.action.RECOVERY_GUIDE";
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final ExecutorService diagnostics = Executors.newSingleThreadExecutor();
    private LinearLayout page;
    private int tab, generation;
    private boolean showingAbout;
    private boolean shownScrollHintInRender;
    private ScrollView currentScroll;
    private int pendingScrollRestore = -1;
    private int settingsScroll;
    private final Runnable closeAbout = () -> setAbout(false);
    private android.window.OnBackInvokedCallback aboutBack;
    private ConnectionCheck currentCheck;
    private UpdateController updateController;
    private boolean handlingRecoveryGuide;
    private int activityPeriod, activitySection, historyLimit = 20;
    private boolean allActivity, scrollToTools;
    private String settingsCategory = "";
    private final java.util.Map<String, Integer> scrollPositions = new java.util.HashMap<>();
    private String currentRoute = "";
    private static final String[] CATEGORY_NAMES = {
            "Monitoring and permissions",
            "Alerts and sounds",
            "Alert profiles",
            "Quiet hours and pauses",
            "Data and budgets",
            "Appearance and accessibility",
            "History, backup and privacy",
            "Help and explanations",
            "About and updates"
    };
    private String categoryLabel(String title) {
        int index = java.util.Arrays.asList(CATEGORY_NAMES).indexOf(title);
        int[] ids = {R.string.polish_015, R.string.polish_016, R.string.polish_017, R.string.polish_018,
                R.string.polish_019, R.string.polish_020, R.string.polish_021, R.string.cat_help_explanations, R.string.polish_022};
        return index < 0 ? title : getString(ids[index]);
    }
    private String route() { return showingAbout ? "about" : tab == 1 ? "activity:" + activitySection + ":" + allActivity : tab == 2 ? "settings:" + settingsCategory : "home"; }
    private void navigate(Runnable change) {
        if (currentScroll != null) scrollPositions.put(currentRoute, currentScroll.getScrollY());
        change.run(); updateAboutBack(); render();
    }
    private void navigateBack() {
        if (showingAbout) setAbout(false);
        else if (tab == 1 && allActivity) navigate(() -> allActivity = false);
        else if (tab == 2 && !settingsCategory.isEmpty()) navigate(() -> settingsCategory = "");
    }

    private String activityFilter = "All activity";
    private Integer activitySimFilter;
    private AppUsageRepository.TransportFilter usageTransport = AppUsageRepository.TransportFilter.COMBINED;
    private AppUsageRepository.SortOrder usageSort = AppUsageRepository.SortOrder.HIGHEST;
    private boolean usageShowSystem;
    private String usageSearch = "";
    private int usageDateFilter; // 0=Today, 1=Yesterday, 2=7d, 3=Cycle, 4=Custom
    private long customUsageFrom, customUsageUntil;
    private String pendingAppUsageCsv;
    private String pendingSpeedTestCsv;
    private String pendingSignalCsv;
    private SpeedTestProvider activeSpeedTest;
    private final java.util.Set<String> expandedIncidents = new java.util.HashSet<>();
    private final java.util.Set<String> expandedHelpTopics = new java.util.HashSet<>();
    private final int[] helpSectionHolder = {0};
    private final String[] helpQueryHolder = {""};
    private String settingsSearchQuery = "";
    private int signalMetricIdx;
    private int signalTechIdx;
    private boolean heatmapCoverageMode;
    private String incidentSearch = "";
    private int speedFilterIdx;
    private Handler liveTrafficHandler;
    private Runnable liveTrafficUpdate;
    private AlertDialog liveTrafficDialog;
    private static final int EXPORT_HISTORY = 30;
    private static final int EXPORT_APP_USAGE = 31;
    private static final int BACKUP_EXPORT = 32;
    private static final int BACKUP_IMPORT = 33;
    private static final int EXPORT_SPEED_TESTS = 34;
    private static final int EXPORT_SIGNAL_CSV = 35;
    private static final int BACKUP_EXPORT_SETTINGS = 36;
    private int paper, surface, ink, muted, accent, onAccent, hairline;
    private ThemePalette currentPalette;
    private TextView connectionCaption, connectionName, connectionStatus, connectionTransport, connectionSignal;
    private TextView healthTitle, healthDetail;
    private Button healthActionBtn;
    private TextView homeTodaySummary;
    private LinearLayout homeTodayBarSlot;
    private LinearLayout homeRecSlot;
    private TextView detailsCarrier, detailsRadio, detailsSignal, detailsRoaming, detailsFreshness;
    private LinearLayout networkDetailsPanel;
    private Button networkDetailsToggle;
    private boolean networkDetailsExpanded;
    private boolean activityDetailsExpanded;
    private TextView budgetSummary;
    private LinearLayout monitorIntro, pauseControls;
    private Button monitorButton, pauseButton, stopSecondaryButton;
    private boolean onboardingChecked;
    private final Runnable updates = () -> { if (tab == 0 && connectionName != null) updateHome(); };

    @Override public void onCreate(Bundle state) {
        if (GuardService.settings(this).getBoolean(GuardPrefs.KEY_DYNAMIC_COLOR, false)) {
            DynamicColors.applyToActivityIfAvailable(this);
        }
        super.onCreate(state);
        if (state != null) {
            tab = state.getInt("tab");
            showingAbout = state.getBoolean("about");
            activityPeriod = state.getInt("period"); activitySection = state.getInt("section");
            allActivity = state.getBoolean("allActivity"); historyLimit = state.getInt("historyLimit", 20);
            settingsCategory = state.getString("settingsCategory", ""); activityFilter = state.getString("filter", "All");
            settingsSearchQuery = state.getString("settingsSearchQuery", "");
            helpSectionHolder[0] = state.getInt("helpSection", 0);
            helpQueryHolder[0] = state.getString("helpQuery", "");
            incidentSearch = state.getString("incidentSearch", "");
            android.os.Bundle positions = state.getBundle("scrollPositions");
            if (positions != null) for (String key : positions.keySet()) scrollPositions.put(key, positions.getInt(key));
            updateAboutBack();
        }
    }
    @Override protected void onSaveInstanceState(Bundle state) {
        state.putInt("tab", tab);
        state.putBoolean("about", showingAbout);
        state.putInt("period", activityPeriod); state.putInt("section", activitySection);
        state.putBoolean("allActivity", allActivity); state.putInt("historyLimit", historyLimit);
        state.putString("settingsCategory", settingsCategory); state.putString("filter", activityFilter);
        state.putString("settingsSearchQuery", settingsSearchQuery);
        state.putInt("helpSection", helpSectionHolder[0]);
        state.putString("helpQuery", helpQueryHolder[0]);
        state.putString("incidentSearch", incidentSearch);
        if (currentScroll != null) scrollPositions.put(currentRoute, currentScroll.getScrollY());
        android.os.Bundle positions = new android.os.Bundle();
        for (var position : scrollPositions.entrySet()) positions.putInt(position.getKey(), position.getValue());
        state.putBundle("scrollPositions", positions);
        super.onSaveInstanceState(state);
    }
    @Override protected void onStart() {
        super.onStart();
        if (updateController == null) updateController = new UpdateController(this, io, this::openLink);
        GuardService.onStatusChanged = updates;
        render();
        updateController.cleanupStaleStagedUpdateAsync();
        io.execute(this::recoverInterruptedRestoreIfNeeded);
        showRecoveryGuideFromIntent();
        if (!onboardingChecked) {
            onboardingChecked = true;
            if (GuardPrefs.shouldShowOnboarding(GuardService.settings(this))) {
                showOnboarding(false);
            }
        }
    }
    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        showRecoveryGuideFromIntent();
    }
    @Override protected void onStop() {
        if (GuardService.onStatusChanged == updates) GuardService.onStatusChanged = null;
        super.onStop();
    }
    @Override protected void onDestroy() {
        if (currentCheck != null) currentCheck.cancel();
        if (activeSpeedTest != null) activeSpeedTest.cancel();
        stopLiveTraffic();
        if (updateController != null) updateController.cancel();
        io.shutdown();
        diagnostics.shutdownNow();
        super.onDestroy();
    }

    private void render() {
        generation++;
        shownScrollHintInRender = false;
        String nextRoute = route();
        int previousScroll = scrollToTools ? 0
                : nextRoute.equals(currentRoute) && currentScroll != null ? currentScroll.getScrollY() : scrollPositions.getOrDefault(nextRoute, 0);
        currentRoute = nextRoute;
        pendingScrollRestore = previousScroll;
        var prefs = GuardService.settings(this);
        ThemePalette palette = ThemePalette.resolve(this,
                prefs.getInt(GuardPrefs.KEY_THEME_MODE, GuardPrefs.THEME_SYSTEM),
                prefs.getBoolean(GuardPrefs.KEY_DYNAMIC_COLOR, false));
        currentPalette = palette;
        boolean dark = palette.dark;
        paper = palette.paper;
        surface = palette.surface;
        ink = palette.ink;
        muted = palette.muted;
        accent = palette.accent;
        onAccent = palette.onAccent;
        hairline = palette.hairline;
        boolean reducedMotion = prefs.getBoolean(GuardPrefs.KEY_REDUCED_MOTION, false);
        boolean useRail = UiComponents.useNavigationRail(getResources().getConfiguration().screenWidthDp);
        LinearLayout root = column();
        root.setBackgroundColor(paper);
        // Hide bottom navigation bar + divider while the soft keyboard is open in portrait
        // so the Home/Activity/Settings bar never floats above the IME.
        final View[] bottomBarViews = new View[2];
        root.setOnApplyWindowInsetsListener((view, insets) -> {
            android.graphics.Insets sys = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            android.graphics.Insets ime = insets.getInsets(WindowInsets.Type.ime());
            boolean imeOpen = ime.bottom > sys.bottom;
            for (View v : bottomBarViews) {
                if (v != null) v.setVisibility(imeOpen ? View.GONE : View.VISIBLE);
            }
            view.setPadding(sys.left, sys.top, sys.right, Math.max(sys.bottom, ime.bottom));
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

        LinearLayout shell = new LinearLayout(this);
        shell.setOrientation(useRail ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        root.addView(shell, new LinearLayout.LayoutParams(-1, -1));

        LinearLayout mainHost = column();
        if (showingAbout) {
            LinearLayout header = column();
            header.setPadding(dp(24), dp(16), dp(24), dp(4));
            Button back = action(getString(R.string.polish_050), false, closeAbout);
            header.addView(back, new LinearLayout.LayoutParams(-2, -2));
            mainHost.addView(header, 0);
        }
        ScrollView scroll = new ScrollView(this);
        currentScroll = scroll;
        scroll.setFillViewport(true);
        mainHost.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        page = column();
        if (!reducedMotion) {
            android.animation.LayoutTransition lt = new android.animation.LayoutTransition();
            lt.setDuration(160);
            page.setLayoutTransition(lt);
        }
        int pagePadding = getResources().getDimensionPixelSize(R.dimen.page_padding);
        page.setPadding(pagePadding, pagePadding, pagePadding, dp(20));
        FrameLayout content = new FrameLayout(this);
        int availableWidthPx = getResources().getDisplayMetrics().widthPixels - (useRail ? dp(85) : 0);
        int maxContentPx = dp(useRail ? 840 : 640);
        content.addView(page, new FrameLayout.LayoutParams(Math.min(availableWidthPx, maxContentPx),
                -2, Gravity.CENTER_HORIZONTAL));
        scroll.addView(content);
        if (previousScroll > 0) scroll.post(() -> scroll.scrollTo(0, previousScroll));
        label(page, "5G GUARD", 13, accent, true);
        gap(page, 16);
        if (showingAbout) {
            shell.addView(mainHost, new LinearLayout.LayoutParams(-1, -1));
            about();
            return;
        }
        connectionName = null; connectionTransport = null; connectionSignal = null; budgetSummary = null;
        homeTodaySummary = null; homeTodayBarSlot = null; homeRecSlot = null;
        if (tab == 0) home();
        else if (tab == 1) activity();
        else settings();

        String[] names = {getString(R.string.nav_home), getString(R.string.nav_activity), getString(R.string.nav_settings)};
        int[] icons = {R.drawable.ic_nav_home, R.drawable.ic_nav_activity, R.drawable.ic_nav_settings};
        NavigationBarView navBar = useRail ? new NavigationRailView(this) : new BottomNavigationView(this);
        navBar.setBackgroundColor(palette.surfaceContainer);
        navBar.setElevation(0f);
        navBar.setLabelVisibilityMode(NavigationBarView.LABEL_VISIBILITY_LABELED);
        navBar.setItemActiveIndicatorEnabled(true);
        navBar.setItemActiveIndicatorColor(android.content.res.ColorStateList.valueOf(palette.primaryContainer));
        int[][] navStates = {{android.R.attr.state_checked}, {}};
        android.content.res.ColorStateList navIconColors = new android.content.res.ColorStateList(
                navStates, new int[]{palette.onPrimaryContainer, muted});
        android.content.res.ColorStateList navTextColors = new android.content.res.ColorStateList(
                navStates, new int[]{ink, muted});
        navBar.setItemIconTintList(navIconColors);
        navBar.setItemTextColor(navTextColors);
        android.view.Menu menu = navBar.getMenu();
        for (int index = 0; index < names.length; index++) {
            android.view.MenuItem mi = menu.add(0, index + 1, index, names[index]);
            mi.setIcon(icons[index]);
        }
        navBar.setSelectedItemId(tab + 1);
        navBar.setOnItemSelectedListener(item -> {
            int destination = item.getItemId() - 1;
            if (destination >= 0 && destination < 3 && tab != destination) {
                navigate(() -> tab = destination);
            }
            return true;
        });
        if (useRail) {
            shell.addView(navBar, new LinearLayout.LayoutParams(dp(84), -1));
            View railDiv = new View(this);
            railDiv.setBackgroundColor(hairline);
            shell.addView(railDiv, new LinearLayout.LayoutParams(Math.max(1, dp(1)), -1));
            shell.addView(mainHost, new LinearLayout.LayoutParams(0, -1, 1));
        } else {
            shell.addView(mainHost, new LinearLayout.LayoutParams(-1, 0, 1));
            divider(shell);
            bottomBarViews[1] = shell.getChildAt(shell.getChildCount() - 1);
            bottomBarViews[0] = navBar;
            shell.addView(navBar, new LinearLayout.LayoutParams(-1, -2));
        }
    }

    private void home() {
        var prefs = GuardService.settings(this);
        boolean compact = prefs.getBoolean(GuardPrefs.KEY_HOME_COMPACT, false);
        boolean showToday = prefs.getBoolean(GuardPrefs.KEY_HOME_SHOW_TODAY, true);
        boolean showBudget = prefs.getBoolean(GuardPrefs.KEY_HOME_SHOW_BUDGET, true);

        label(page, getString(R.string.home_title), 28, ink, true).setAccessibilityHeading(true);

        gap(page, 12);
        LinearLayout card = card();
        connectionCaption = label(card, "", 12, accent, true);
        gap(card, compact ? 6 : 10);
        connectionName = label(card, "", compact ? 26 : 32, ink, true);
        gap(card, 4);
        connectionStatus = label(card, "", 15, muted, false);
        gap(card, 4);
        connectionTransport = label(card, "", 13, accent, false);
        gap(card, 2);
        connectionSignal = label(card, "", 13, muted, false);
        monitorIntro = column();
        card.addView(monitorIntro);
        gap(monitorIntro, 10);
        label(monitorIntro, getString(R.string.home_monitor_intro), 16, muted, false);
        gap(card, 12);
        monitorButton = button(card, "", true, () -> {
            if (!GuardService.running) {
                requestStart();
            } else if (GuardService.pauseUntil(this) > System.currentTimeMillis()) {
                send(GuardService.RESUME, 0);
            } else {
                pauseOptions();
            }
        });
        pauseControls = column();
        card.addView(pauseControls);
        gap(pauseControls, 8);
        stopSecondaryButton = button(pauseControls, getString(R.string.action_stop_monitoring), false, () -> send(GuardService.STOP, 0));

        gap(page, 12);
        LinearLayout healthCard = card();
        label(healthCard, getString(R.string.health_title), 18, ink, true).setAccessibilityHeading(true);
        gap(healthCard, 6);
        healthTitle = label(healthCard, "", 16, ink, true);
        gap(healthCard, 4);
        healthDetail = label(healthCard, "", 14, muted, false);
        gap(healthCard, 8);
        healthActionBtn = button(healthCard, "", false, () -> { });
        healthActionBtn.setVisibility(View.GONE);

        homeRecSlot = column();
        page.addView(homeRecSlot, new LinearLayout.LayoutParams(-1, -2));

        if (showToday) {
            gap(page, 12);
            LinearLayout todayCard = card();
            label(todayCard, getString(R.string.today_title), 18, ink, true).setAccessibilityHeading(true);
            gap(todayCard, 6);
            homeTodaySummary = label(todayCard, "Loading today's observed summary...", 14, muted, false);
            gap(todayCard, 6);
            homeTodayBarSlot = column();
            todayCard.addView(homeTodayBarSlot);
            gap(todayCard, 8);
            button(todayCard, getString(R.string.open_activity_btn), false, () -> navigate(() -> { tab = 1; activitySection = 0; allActivity = false; }));
        }
        loadHomeTodaySummary();

        if (showBudget) {
            gap(page, 12);
            LinearLayout budgetCard = card();
            label(budgetCard, getString(R.string.home_budget_title), 18, ink, true).setAccessibilityHeading(true);
            gap(budgetCard, 6);
            budgetSummary = label(budgetCard, "", 14, muted, false);
            gap(budgetCard, 8);
            button(budgetCard, getString(R.string.home_budget_cta), false, () -> navigate(() -> { tab = 1; activitySection = 1; allActivity = false; }));
        }

        gap(page, 14);
        TextView toolsHeading = label(page, getString(R.string.quick_tools_title), 20, ink, true);
        toolsHeading.setAccessibilityHeading(true);
        gap(page, 10);
        buildTools();
        gap(page, 8);
        Button allToolsBtn = action(getString(R.string.all_tools_btn), false, this::showAllToolsHub);
        if (currentPalette != null) {
            allToolsBtn.setBackground(new android.graphics.drawable.RippleDrawable(
                    android.content.res.ColorStateList.valueOf(hairline),
                    UiComponents.tonalButtonDrawable(this, currentPalette), null));
            allToolsBtn.setTextColor(currentPalette.onPrimaryContainer);
        }
        page.addView(allToolsBtn, new LinearLayout.LayoutParams(-1, -2));

        gap(page, 12);
        LinearLayout detailsCard = card();
        networkDetailsToggle = button(detailsCard, getString(R.string.polish_023), false, () -> {
            networkDetailsExpanded = !networkDetailsExpanded;
            updateHome();
        });
        networkDetailsPanel = column();
        detailsCard.addView(networkDetailsPanel);
        gap(networkDetailsPanel, 10);
        divider(networkDetailsPanel);
        gap(networkDetailsPanel, 10);
        detailsCarrier = label(networkDetailsPanel, "", 13, muted, false);
        gap(networkDetailsPanel, 4);
        detailsRadio = label(networkDetailsPanel, "", 13, muted, false);
        gap(networkDetailsPanel, 4);
        detailsSignal = label(networkDetailsPanel, "", 13, muted, false);
        gap(networkDetailsPanel, 4);
        detailsRoaming = label(networkDetailsPanel, "", 13, muted, false);
        gap(networkDetailsPanel, 4);
        detailsFreshness = label(networkDetailsPanel, "", 13, muted, false);
        gap(networkDetailsPanel, 8);
        button(networkDetailsPanel, "Connection details & transport", false,
                () -> NetworkDialogs.showConnectionInfo(this, currentPalette));
        gap(networkDetailsPanel, 8);
        LinearLayout liveRow = equalHeightRow();
        liveRow.setOrientation(LinearLayout.HORIZONTAL);
        Button liveSignalBtn = action(getString(R.string.polish_039), false, this::showLiveSignal);
        liveRow.addView(liveSignalBtn, new LinearLayout.LayoutParams(0, -2, 1));
        liveRow.addView(new Space(this), new LinearLayout.LayoutParams(dp(8), 1));
        Button liveTrafficBtn = action(getString(R.string.polish_038), false, this::showLiveTraffic);
        liveRow.addView(liveTrafficBtn, new LinearLayout.LayoutParams(0, -2, 1));
        networkDetailsPanel.addView(liveRow);
        updateHome();
        if (scrollToTools && currentScroll != null) {
            scrollToTools = false;
            ScrollView scroll = currentScroll;
            scroll.post(() -> scroll.scrollTo(0, toolsHeading.getTop()));
        }
    }

    private void loadHomeTodaySummary() {
        int revision = generation;
        io.execute(() -> {
            try {
                long from = Usage.periodStart(java.time.ZonedDateTime.now(), 0).toInstant().toEpochMilli();
                long now = System.currentTimeMillis();
                var historyDb = History.get(this);
                var summary = historyDb.summary(from, now);
                var intervals = historyDb.observations(from, now);
                var events = historyDb.recent();
                int fallbacks = 0;
                for (var e : events) {
                    if (e.time() >= from && "fallback_alert".equals(e.eventType())) fallbacks++;
                }
                var stability = StabilityAnalytics.compute(summary, intervals, events, from, now, java.time.ZoneId.systemDefault());
                var reliability = MonitoringReliability.summarize(summary, events, Math.max(1L, now - from));
                var prefs = GuardService.settings(this);
                var plan = MobilePlanStore.load(prefs);
                var recs = prefs.getBoolean("showAdaptiveTips", true)
                        ? AdaptiveRecommendations.evaluate(stability, reliability, plan, prefs.getInt(GuardPrefs.KEY_DROP_SECONDS, 5))
                        : java.util.List.<AdaptiveRecommendations.Recommendation>of();
                String share = summary.observed() == 0
                        ? "No observations today yet"
                        : Math.round(summary.durations().getOrDefault("5G", 0L) * 100.0 / summary.observed())
                                + "% 5G of " + Formatters.formatDuration(summary.observed()) + " observed";
                String text = share + " - " + fallbacks + (fallbacks == 1 ? " fallback today" : " fallbacks today");
                runOnUiThread(() -> {
                    if (revision == generation && !isDestroyed() && homeTodaySummary != null) {
                        setTextIfChanged(homeTodaySummary, text);
                        if (homeTodayBarSlot != null) {
                            homeTodayBarSlot.removeAllViews();
                            if (summary.observed() > 0) {
                                var slices = java.util.List.of(
                                        new Charts.Slice("5G", summary.durations().getOrDefault("5G", 0L), chartColor(0)),
                                        new Charts.Slice("4G", summary.durations().getOrDefault("4G", 0L), chartColor(1)),
                                        new Charts.Slice("Wi-Fi", summary.durations().getOrDefault("Wi-Fi", 0L), chartColor(3)),
                                        new Charts.Slice("Other", summary.durations().getOrDefault("Other cellular", 0L)
                                                + summary.durations().getOrDefault("Offline", 0L)
                                                + summary.durations().getOrDefault("Unknown", 0L), chartColor(5))
                                );
                                homeTodayBarSlot.addView(Charts.proportionalBar(this, slices, hairline, share, dp(8)));
                            }
                        }
                    }
                    if (revision == generation && !isDestroyed() && homeRecSlot != null) {
                        homeRecSlot.removeAllViews();
                        if (!recs.isEmpty()) {
                            var rec = recs.get(0);
                            if (!rec.title().equals(prefs.getString("dismissedRecTitle", ""))) {
                                gap(homeRecSlot, 10);
                                LinearLayout recCard = column();
                                GradientDrawable bg = background(surface);
                                bg.setStroke(dp(1), hairline);
                                recCard.setBackground(bg);
                                recCard.setPadding(dp(14), dp(12), dp(14), dp(12));
                                label(recCard, rec.title(), 14, ink, true);
                                gap(recCard, 2);
                                label(recCard, rec.reason(), 13, muted, false);
                                gap(recCard, 8);
                                LinearLayout recActions = equalHeightRow();
                                recActions.setOrientation(LinearLayout.HORIZONTAL);
                                Button reviewBtn = action(getString(R.string.action_review), false, () -> {
                                    if ("alerts_timing".equals(rec.actionTarget())) navigate(() -> { tab = 2; settingsCategory = CATEGORY_NAMES[1]; });
                                    else if ("monitoring_battery".equals(rec.actionTarget())) executeHelpAction(HelpTopicRegistry.Action.BATTERY_SETTINGS);
                                    else NetworkDialogs.showMobilePlanDialog(this, currentPalette, this::render);
                                });
                                Button dismissBtn = action(getString(R.string.action_dismiss), false, () -> {
                                    prefs.edit().putString("dismissedRecTitle", rec.title()).apply();
                                    homeRecSlot.removeAllViews();
                                });
                                recActions.addView(reviewBtn, new LinearLayout.LayoutParams(0, -2, 1));
                                recActions.addView(new Space(this), new LinearLayout.LayoutParams(dp(8), 1));
                                recActions.addView(dismissBtn, new LinearLayout.LayoutParams(0, -2, 1));
                                recCard.addView(recActions);
                                homeRecSlot.addView(recCard, new LinearLayout.LayoutParams(-1, -2));
                            }
                        }
                    }
                });
            } catch (RuntimeException ignored) {
                runOnUiThread(() -> {
                    if (revision == generation && !isDestroyed() && homeTodaySummary != null) {
                        setTextIfChanged(homeTodaySummary, "Today's summary unavailable.");
                    }
                });
            }
        });
    }

    private void showRecoveryGuideFromIntent() {
        Intent intent = getIntent();
        if (handlingRecoveryGuide || intent == null || !ACTION_RECOVERY_GUIDE.equals(intent.getAction())) return;
        handlingRecoveryGuide = true;
        String incident = intent.getDataString();
        setIntent(new Intent(this, MainActivity.class));
        if (!GuardService.isCurrentCheckIn(incident)) {
            showRecoveryGuideDialog(UiComponents.dialogBuilder(this).setTitle("Fallback alert is no longer current")
                    .setMessage("The network or monitoring state changed after this alert. Check the current status before changing network settings.")
                    .setPositiveButton(getString(R.string.polish_052), null).create());
            return;
        }
        String linkedIncident = android.net.Uri.parse(incident).getLastPathSegment();
        io.execute(() -> {
            try {
                History history = History.get(this);
                long now = System.currentTimeMillis();
                history.add(now, "Retry 5G unavailable; manual recovery offered", null,
                        "retry_outcome", null, null, null, "notification_action", linkedIncident);
                history.add(now, "Recovery guide opened", null, "recovery_guide",
                        null, null, null, "notification_action", linkedIncident);
            } catch (RuntimeException error) {
                android.util.Log.w("MainActivity", "Could not record recovery guide", error);
            }
        });
        showRecoveryGuideDialog(UiComponents.dialogBuilder(this).setTitle("Retry 5G - manual steps")
                .setMessage("Automatic preferred-network changes are not available to an ordinary app on this phone. No network mode has been changed.\n\n"
                        + "Manual sequence: 5G/4G/3G -> 4G/3G -> 5G/4G/3G. Check that the correct data SIM is selected and no call is active. Wait for the radio to reconnect after each change. Android may use different labels, such as Automatic or 5G preferred.\n\n"
                        + "Do not choose NR-only. Changing modes can briefly interrupt data or calls. 5G availability and calling support depend on your phone and carrier. Monitoring continues; the app will report only observed network changes.")
                .setPositiveButton(getString(R.string.polish_071), (dialog, which) -> {
                    recordIncidentAction("Recovery network settings opened", "recovery_guide", linkedIncident);
                    systemSettings(Settings.ACTION_DATA_ROAMING_SETTINGS, Settings.ACTION_WIRELESS_SETTINGS);
                })
                .setNegativeButton("Not now", null).create());
    }

    private void showRecoveryGuideDialog(AlertDialog dialog) {
        dialog.setOnDismissListener(ignored -> {
            handlingRecoveryGuide = false;
            if (ACTION_RECOVERY_GUIDE.equals(getIntent().getAction())) showRecoveryGuideFromIntent();
        });
        dialog.show();
    }

    private void recordUserAction(String title, String type) {
        recordIncidentAction(title, type, null);
    }

    private void recordIncidentAction(String title, String type, String incidentId) {
        io.execute(() -> {
            try {
                History.get(this).add(System.currentTimeMillis(), title, null, type,
                        null, null, null, incidentId == null ? "app" : "notification_action", incidentId);
            }
            catch (RuntimeException error) { android.util.Log.w("MainActivity", "Could not record user action", error); }
        });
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
        long nowWall = System.currentTimeMillis();
        long nowElapsed = SystemClock.elapsedRealtime();
        boolean paused = running && GuardService.pauseUntil(this) > nowWall;
        String[] parts = GuardService.status.split(" · ", 2);
        setTextIfChanged(connectionCaption, running ? getString(R.string.home_caption_active) : getString(R.string.home_caption_idle));
        setTextIfChanged(connectionName, running ? parts[0] : "5G / 4G");
        NetworkSnapshot snap = GuardService.snapshot;
        String statusLine;
        if (!running) {
            statusLine = getString(R.string.home_monitoring_off);
        } else if (paused) {
            String untilStr = DateFormat.getTimeInstance(DateFormat.SHORT).format(new Date(GuardService.pauseUntil(this)));
            statusLine = getString(R.string.home_monitoring_paused, untilStr);
        } else if (snap.carrier != null && !snap.carrier.isBlank() && !"No active SIM".equals(snap.carrier)) {
            statusLine = getString(R.string.home_monitoring_active_sim, snap.carrier);
        } else {
            statusLine = getString(R.string.home_monitoring_active);
        }
        setTextIfChanged(connectionStatus, statusLine);
        if (connectionTransport != null) {
            var transport = NetworkIntelligence.inspect(getSystemService(android.net.ConnectivityManager.class));
            String internetText = !transport.internetCapability()
                    ? getString(R.string.home_internet_none)
                    : getString(transport.validated() ? R.string.home_internet_via_checked : R.string.home_internet_via_unchecked,
                    transport.activeTransport());
            setTextIfChanged(connectionTransport, internetText);
        }
        if (connectionSignal != null) {
            if (!running) {
                connectionSignal.setVisibility(View.GONE);
            } else {
                connectionSignal.setVisibility(View.VISIBLE);
                var sigQuality = SignalQualityEvaluator.evaluate(snap, nowElapsed, 120_000L);
                if (sigQuality.quality() == SignalQualityEvaluator.Quality.UNAVAILABLE || sigQuality.quality() == SignalQualityEvaluator.Quality.STALE) {
                    setTextIfChanged(connectionSignal, getString(R.string.home_signal_unavailable));
                } else {
                    String techShort = snap.radioDetail != null && snap.radioDetail.contains("5G") ? "5G" : "4G";
                    setTextIfChanged(connectionSignal, getString(R.string.home_signal_summary,
                            SignalQualityEvaluator.shortLabel(sigQuality.quality()), techShort));
                }
            }
        }
        var prefs = GuardService.settings(this);
        var health = evaluateMonitoringHealth(prefs, nowWall, nowElapsed);
        boolean resumeFromHero = !running && health.actionType() == MonitoringHealth.ActionType.RESUME_MONITORING;
        setTextIfChanged(monitorButton, resumeFromHero ? getString(R.string.action_resume_monitoring)
                : !running ? getString(R.string.action_start_monitoring)
                : paused ? getString(R.string.action_resume_alerts) : getString(R.string.action_pause_alerts));
        if (healthTitle != null && healthDetail != null && healthActionBtn != null) {
            int healthIndex = health.state().ordinal();
            setTextIfChanged(healthTitle, getResources().getStringArray(R.array.health_titles)[healthIndex]);
            setTextIfChanged(healthDetail, getResources().getStringArray(R.array.health_details)[healthIndex]);
            if (resumeFromHero || health.actionType() == MonitoringHealth.ActionType.NONE || health.actionLabel() == null) {
                healthActionBtn.setVisibility(View.GONE);
            } else {
                healthActionBtn.setVisibility(View.VISIBLE);
                setTextIfChanged(healthActionBtn, getResources().getStringArray(R.array.health_actions)[healthIndex]);
                healthActionBtn.setOnClickListener(ignored -> handleHealthAction(health.actionType()));
            }
        }
        long legacy = prefs.getLong("budgetMb", 0);
        boolean legacyDaily = prefs.getBoolean("budgetDaily", true);
        long daily = prefs.getLong("budgetDailyMb", legacyDaily ? legacy : 0);
        long monthly = prefs.getLong("budgetMonthlyMb", legacyDaily ? 0 : legacy);
        var planCfg = MobilePlanStore.load(prefs);
        String planPrefix = planCfg.type() != MobilePlanStore.PlanType.NONE
                ? (planCfg.planName().isEmpty() ? planCfg.type().label : planCfg.planName()) + " - " : "";
        String budgets = daily > 0 || monthly > 0
                ? (daily > 0 ? "Daily " + daily + " decimal MB" : "")
                + (daily > 0 && monthly > 0 ? " · " : "")
                + (monthly > 0 ? "Monthly " + monthly + " decimal MB" : "")
                : "No reminder budget set";
        if (budgetSummary != null) setTextIfChanged(budgetSummary,
                planPrefix + budgets + ". Android-reported totals may be delayed or differ from carrier billing.");
        monitorIntro.setVisibility(running ? View.GONE : View.VISIBLE);
        pauseControls.setVisibility(running ? View.VISIBLE : View.GONE);
        if (networkDetailsToggle != null) {
            setTextIfChanged(networkDetailsToggle, networkDetailsExpanded ? getString(R.string.polish_024) : getString(R.string.polish_023));
        }
        if (networkDetailsPanel != null) {
            networkDetailsPanel.setVisibility(networkDetailsExpanded ? View.VISIBLE : View.GONE);
            if (networkDetailsExpanded) {
                var sigQuality = SignalQualityEvaluator.evaluate(snap, nowElapsed, 120_000L);
                String qualTag = SignalQualityEvaluator.shortLabel(sigQuality.quality())
                        + " (" + NetworkSnapshot.sourceLabel(snap.signalSource, snap.radioDetail) + ")";
                setTextIfChanged(detailsCarrier, "Carrier & data SIM: " + (running ? snap.carrier : "Unavailable (monitoring off)"));
                setTextIfChanged(detailsRadio, "Radio detail: " + snap.radioDetail);
                setTextIfChanged(detailsSignal, "Signal: " + (running ? qualTag + " - " + NetworkSnapshot.formatSignal(snap.rsrpDbm, snap.rsrqDb, snap.sinrDb) : "Unavailable"));
                setTextIfChanged(detailsRoaming, "Roaming: " + (running ? (snap.roaming ? "Roaming" : "Home network") : "Unavailable"));
                setTextIfChanged(detailsFreshness, "Callback freshness: " + (running ? NetworkSnapshot.formatDetailedFreshness(snap, nowElapsed) : "Not monitoring"));
            }
        }
    }

    private MonitoringHealth.Report evaluateMonitoringHealth(SharedPreferences prefs, long nowWall, long nowElapsed) {
        boolean hasTelephony = getPackageManager().hasSystemFeature(PackageManager.FEATURE_TELEPHONY);
        boolean running = GuardService.running;
        boolean wasMonitoring = prefs.getBoolean(GuardPrefs.KEY_WAS_MONITORING, false);
        boolean phonePerm = checkSelfPermission(Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED;
        NotificationManager nm = getSystemService(NotificationManager.class);
        boolean notifEnabled = nm != null && nm.areNotificationsEnabled();
        var dropsChannel = nm != null ? nm.getNotificationChannel("drops") : null;
        boolean channelEnabled = dropsChannel == null || dropsChannel.getImportance() != NotificationManager.IMPORTANCE_NONE;
        boolean paused = running && GuardService.pauseUntil(this) > nowWall;
        ActivityManager am = getSystemService(ActivityManager.class);
        boolean bgRestricted = am != null && am.isBackgroundRestricted();
        android.net.ConnectivityManager cm = getSystemService(android.net.ConnectivityManager.class);
        android.net.NetworkCapabilities caps = cm != null ? cm.getNetworkCapabilities(cm.getActiveNetwork()) : null;
        boolean mobileActive = caps != null
                && caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_CELLULAR)
                && caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_VALIDATED)
                && !caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_VPN);
        NetworkSnapshot snap = GuardService.snapshot;
        boolean readingsAvailable = snap.updatedElapsed > 0 || snap.updatedWall > 0;
        boolean readingsStale = NetworkSnapshot.isStale(snap.updatedElapsed, nowElapsed, 120_000L);
        return MonitoringHealth.evaluate(new MonitoringHealth.Input(
                hasTelephony, running, wasMonitoring, phonePerm, notifEnabled, channelEnabled,
                paused, bgRestricted, mobileActive, readingsAvailable, readingsStale));
    }

    private void handleHealthAction(MonitoringHealth.ActionType actionType) {
        switch (actionType) {
            case START_MONITORING, RESUME_MONITORING -> requestStart();
            case RESUME_ALERTS -> send(GuardService.RESUME, 0);
            case GRANT_PHONE_PERMISSION -> requestPermissions(new String[]{Manifest.permission.READ_PHONE_STATE}, 1);
            case ENABLE_NOTIFICATIONS -> openNotificationChannelSettings(null);
            case OPEN_CHANNEL_SETTINGS -> openNotificationChannelSettings("drops");
            case OPEN_BATTERY_SETTINGS -> openBatterySettings();
            case REFRESH_MONITORING -> send(GuardService.REFRESH, 0);
            case NONE -> { }
        }
    }

    private void setTextIfChanged(TextView view, String text) {
        if (!android.text.TextUtils.equals(view.getText(), text)) view.setText(text);
    }

    private void networkMode() {
        AlertDialog.Builder dialog = UiComponents.dialogBuilder(this).setTitle(getString(R.string.polish_013))
                .setMessage(GuardService.status + "\n\n5G Guard does not automatically switch your network mode. "
                        + "For everyday reliability, use Android's recommended automatic mode (5G/4G/3G/2G Auto). "
                        + "Before opening the advanced *#*#4636#*#* Testing menu guide, read the safety warning.")
                .setPositiveButton("Android network settings", (d, w) ->
                        systemSettings(Settings.ACTION_DATA_ROAMING_SETTINGS, Settings.ACTION_WIRELESS_SETTINGS))
                .setNeutralButton("Safe 5G Only guide", (d, w) ->
                        NetworkModeGuide.showEntry(this, ThemePalette.resolve(this,
                                GuardService.settings(this).getInt(GuardPrefs.KEY_THEME_MODE, GuardPrefs.THEME_SYSTEM),
                                GuardService.settings(this).getBoolean(GuardPrefs.KEY_DYNAMIC_COLOR, false)),
                                () -> systemSettings(Settings.ACTION_DATA_ROAMING_SETTINGS, Settings.ACTION_WIRELESS_SETTINGS)))
                .setNegativeButton("Restore normal mode", (d, w) ->
                        NetworkModeGuide.showRestoreGuide(this,
                                () -> systemSettings(Settings.ACTION_DATA_ROAMING_SETTINGS, Settings.ACTION_WIRELESS_SETTINGS)));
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
        UiComponents.dialogBuilder(this).setTitle(getString(R.string.polish_042))
                .setMessage("Endpoint: " + ConnectionCheck.ENDPOINT
                        + "\nMethod: up to 3 HTTPS HEAD requests\nBody budget: 0 bytes. Connection and header traffic still use data."
                        + "\nTime budget: 15 seconds. The endpoint can see your IP address.")
                .setNegativeButton(getString(R.string.polish_054), null)
                .setNeutralButton("Speed test", (dialog, which) -> showSpeedTest())
                .setPositiveButton("Run check", (dialog, which) -> runConnectionCheck())
                .show();
    }

    private void showLiveTraffic() {
        Handler[] hRef = {liveTrafficHandler};
        Runnable[] rRef = {liveTrafficUpdate};
        AlertDialog[] dRef = {liveTrafficDialog};
        NetworkDialogs.showLiveTraffic(this, currentPalette, hRef, rRef, dRef);
        liveTrafficHandler = hRef[0];
        liveTrafficUpdate = rRef[0];
        liveTrafficDialog = dRef[0];
    }

    private void stopLiveTraffic() {
        if (liveTrafficHandler != null && liveTrafficUpdate != null) liveTrafficHandler.removeCallbacks(liveTrafficUpdate);
        liveTrafficHandler = null;
        liveTrafficUpdate = null;
    }

    private void showLiveSignal() {
        Handler[] hRef = {liveTrafficHandler};
        Runnable[] rRef = {liveTrafficUpdate};
        AlertDialog[] dRef = {liveTrafficDialog};
        NetworkDialogs.showLiveSignal(this, currentPalette, hRef, rRef, dRef,
                () -> navigate(() -> { tab = 1; activitySection = 0; allActivity = false; }),
                () -> navigate(() -> { tab = 2; settingsCategory = CATEGORY_NAMES[7]; helpSectionHolder[0] = 1; }));
        liveTrafficHandler = hRef[0];
        liveTrafficUpdate = rRef[0];
        liveTrafficDialog = dRef[0];
    }

    @Override protected void onPause() {
        if (liveTrafficDialog != null) liveTrafficDialog.dismiss();
        stopLiveTraffic();
        super.onPause();
    }

    private void showSpeedTest() {
        if (activeSpeedTest != null) {
            Toast.makeText(this, "A speed test is already running.", Toast.LENGTH_SHORT).show();
            return;
        }
        var prefs = GuardService.settings(this);
        String savedUrl = prefs.getString(GuardPrefs.KEY_SPEED_TEST_SERVER_URL, "");
        String savedName = prefs.getString(GuardPrefs.KEY_SPEED_TEST_SERVER_NAME, "");

        LinearLayout form = column();
        form.setPadding(dp(20), dp(12), dp(20), dp(4));
        var transport = NetworkIntelligence.inspect(getSystemService(android.net.ConnectivityManager.class));
        String serverDisplay = !savedName.isEmpty() ? savedName : (!savedUrl.isEmpty() ? savedUrl : "No server selected yet");
        label(form, "Connection: " + transport.activeTransport() + "\nSelected server: " + serverDisplay, 14, ink, true);
        gap(form, 4);
        label(form, "User-initiated test. The selected LibreSpeed server receives your public IP and test requests.", 12, muted, false);
        gap(form, 8);
        LinearLayout customServerPanel = column();
        customServerPanel.setVisibility(View.GONE);
        EditText urlInput = new EditText(this);
        urlInput.setHint("https://speedtest.example.com/");
        urlInput.setText(savedUrl);
        urlInput.setInputType(android.text.InputType.TYPE_TEXT_VARIATION_URI);
        urlInput.setSingleLine(false);
        urlInput.setMaxLines(4);
        customServerPanel.addView(urlInput);
        EditText nameInput = new EditText(this);
        nameInput.setHint("Server label (optional)");
        nameInput.setText(savedName);
        nameInput.setSingleLine(false);
        nameInput.setMaxLines(4);
        customServerPanel.addView(nameInput);
        Button loadPublicBtn = button(form, getString(R.string.speedtest_load_servers), false, () -> {
            Toast.makeText(this, "Fetching LibreSpeed public servers...", Toast.LENGTH_SHORT).show();
            io.execute(() -> {
                try {
                    var servers = LibreSpeedDirectory.fetchPublicServers();
                    runOnUiThread(() -> {
                        if (isDestroyed() || servers.isEmpty()) return;
                        String[] labels = new String[Math.min(25, servers.size())];
                        for (int i = 0; i < labels.length; i++) {
                            var s = servers.get(i);
                            labels[i] = s.name() + (s.sponsorName().isEmpty() ? "" : " - " + s.sponsorName());
                        }
                        UiComponents.dialogBuilder(this)
                                .setTitle(getString(R.string.polish_069))
                                .setItems(labels, (dlg, which) -> {
                                    var chosen = servers.get(which);
                                    urlInput.setText(chosen.baseUrl());
                                    nameInput.setText(chosen.name());
                                    prefs.edit()
                                            .putString("speedTestPingPath", chosen.pingPath())
                                            .putString("speedTestDlPath", chosen.dlPath())
                                            .putString("speedTestUlPath", chosen.ulPath())
                                            .apply();
                                })
                                .setNegativeButton(R.string.action_cancel, null)
                                .show();
                    });
                } catch (Exception err) {
                    runOnUiThread(() -> Toast.makeText(this, "Could not load server list: " + err.getMessage(), Toast.LENGTH_LONG).show());
                }
            });
        });
        loadPublicBtn.setMinHeight(dp(48));
        gap(form, 6);
        button(form, getString(R.string.speed_change_server), false, () -> {
            boolean show = customServerPanel.getVisibility() != View.VISIBLE;
            customServerPanel.setVisibility(show ? View.VISIBLE : View.GONE);
        });
        form.addView(customServerPanel);
        gap(form, 8);
        String[] modeNames = {
                "Data saver (max 20 MB payload)",
                "Balanced (max 100 MB payload)",
                "Full test (max 300 MB payload)"
        };
        int[] selectedMode = {0};
        Button modePicker = button(form, modeNames[0], false, () -> {});
        modePicker.setOnClickListener(v -> UiComponents.dialogBuilder(this)
                .setTitle("Test mode and payload cap")
                .setSingleChoiceItems(modeNames, selectedMode[0], (dialog, index) -> {
                    selectedMode[0] = index;
                    modePicker.setText(modeNames[index]);
                    dialog.dismiss();
                }).setNegativeButton(R.string.action_cancel, null).show());
        gap(form, 6);
        label(form, "Note: protocol overhead may increase actual data use. Small tests may underestimate very fast 5G connections.", 12, muted, false);

        UiComponents.dialogBuilder(this)
                .setTitle(R.string.speedtest_title)
                .setView(form)
                .setPositiveButton(R.string.speedtest_start, (d, w) -> {
                    String rawUrl = urlInput.getText().toString();
                    String sName = nameInput.getText().toString().trim();
                    SpeedTestProvider.DataMode mode = SpeedTestProvider.DataMode.values()[selectedMode[0]];
                    try {
                        String validUrl = LibreSpeedHttpEngine.normalizeAndValidateServerUrl(rawUrl);
                        prefs.edit()
                                .putString(GuardPrefs.KEY_SPEED_TEST_SERVER_URL, validUrl)
                                .putString(GuardPrefs.KEY_SPEED_TEST_SERVER_NAME, sName)
                                .apply();
                        confirmAndRunSpeedTest(validUrl, sName, mode);
                    } catch (IllegalArgumentException err) {
                        Toast.makeText(this, err.getMessage(), Toast.LENGTH_LONG).show();
                    }
                })
                .setNegativeButton(R.string.speedtest_cancel, null)
                .show();
    }

    private void confirmAndRunSpeedTest(String serverUrl, String serverName, SpeedTestProvider.DataMode mode) {
        var cm = getSystemService(android.net.ConnectivityManager.class);
        var caps = cm != null ? cm.getNetworkCapabilities(cm.getActiveNetwork()) : null;
        boolean onMobile = caps != null && caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_CELLULAR);
        if (onMobile && mode != SpeedTestProvider.DataMode.DATA_SAVER) {
            UiComponents.dialogBuilder(this)
                    .setTitle("Confirm mobile data test")
                    .setMessage("You are on mobile data. " + mode.label + " mode can transfer up to "
                            + Formatters.formatDecimalBytes(mode.maxTotalBytes)
                            + " plus protocol overhead.\n\nServer: " + serverUrl)
                    .setPositiveButton("Start", (d, w) -> executeSpeedTest(serverUrl, serverName, mode))
                    .setNegativeButton(getString(R.string.polish_054), null)
                    .show();
        } else {
            executeSpeedTest(serverUrl, serverName, mode);
        }
    }

    private void executeSpeedTest(String serverUrl, String serverName, SpeedTestProvider.DataMode mode) {
        var engine = new LibreSpeedHttpEngine();
        activeSpeedTest = engine;

        LinearLayout box = column();
        box.setPadding(dp(20), dp(12), dp(20), dp(4));
        TextView phaseLabel = label(box, "Starting...", 16, ink, true);
        gap(box, 6);
        TextView detailLabel = label(box, "Server: " + serverUrl, 13, muted, false);
        gap(box, 8);
        ProgressBar bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(100);
        box.addView(bar, new LinearLayout.LayoutParams(-1, dp(12)));

        AlertDialog dialog = UiComponents.dialogBuilder(this)
                .setTitle(R.string.speedtest_title)
                .setView(box)
                .setNegativeButton(R.string.speedtest_cancel, (d, w) -> engine.cancel())
                .setCancelable(false)
                .create();
        dialog.show();

        var cm = getSystemService(android.net.ConnectivityManager.class);
        var snap = GuardService.snapshot;
        String connType = snap.monitoring ? snap.radioDetail : "Active network";
        String carrier = snap.monitoring ? snap.carrier : "Unknown";

        io.execute(() -> {
            try {
                var prefs = GuardService.settings(this);
                var result = engine.run(cm, serverUrl, serverName,
                        prefs.getString("speedTestPingPath", "empty.php"),
                        prefs.getString("speedTestDlPath", "garbage.php?ckSize=64"),
                        prefs.getString("speedTestUlPath", "empty.php"),
                        connType, carrier, mode, progress -> runOnUiThread(() -> {
                    if (!dialog.isShowing() || isDestroyed()) return;
                    if (progress.phase() == SpeedTestProvider.Phase.LATENCY) {
                        phaseLabel.setText(R.string.speed_checking_response);
                    } else {
                        phaseLabel.setText(getString(R.string.speed_phase_rate,
                                progress.phase().name(), Formatters.formatSpeedMbps(progress.currentMbps())));
                    }
                    detailLabel.setText(getString(R.string.speed_transferred,
                            Formatters.formatDecimalBytes(progress.bytesTransferred())));
                    bar.setProgress(progress.percent());
                }));
                History.get(this).addSpeedTest(result);
                runOnUiThread(() -> {
                    if (isDestroyed()) return;
                    dialog.dismiss();
                    activeSpeedTest = null;
                    showSpeedTestResultDialog(result);
                });
            } catch (Exception error) {
                runOnUiThread(() -> {
                    if (isDestroyed()) return;
                    dialog.dismiss();
                    activeSpeedTest = null;
                    UiComponents.dialogBuilder(this)
                            .setTitle("Speed test stopped")
                            .setMessage(error.getMessage() == null ? "Could not complete speed test." : error.getMessage())
                            .setPositiveButton("Retry", (d, w) -> showSpeedTest())
                            .setNeutralButton(R.string.action_change_server, (d, w) -> showSpeedTest())
                            .setNegativeButton(getString(R.string.polish_053), null)
                            .show();
                });
            }
        });
    }

    private void showSpeedTestResultDialog(SpeedTestProvider.Result r) {
        String msg = "Download: " + Formatters.formatSpeedMbps(r.downloadMbps())
                + "\nUpload: " + Formatters.formatSpeedMbps(r.uploadMbps())
                + "\nHTTP latency: " + String.format(java.util.Locale.getDefault(), "%.1f ms", r.latencyMs())
                + "\nJitter: " + (r.jitterMs() < 0 ? "Unavailable" : String.format(java.util.Locale.getDefault(), "%.1f ms", r.jitterMs()))
                + "\nData consumed: " + Formatters.formatDecimalBytes(r.bytesTransferred())
                + "\nDuration: " + Formatters.formatDuration(r.durationMs())
                + "\nServer: " + r.serverName() + " (" + r.providerName() + ")"
                + "\nConnection: " + r.connectionType() + " (" + r.carrier() + ")"
                + "\nMode: " + r.mode().label
                + "\n\nThroughput depends on server, route, device, carrier, and current network load.";
        UiComponents.dialogBuilder(this)
                .setTitle("Speed test result")
                .setMessage(msg)
                .setPositiveButton("Test again", (d, w) -> showSpeedTest())
                .setNegativeButton(getString(R.string.polish_052), (d, w) -> render())
                .show();
    }

    private void showStreamingGuide() {
        DialogHelper.showStreamingGuide(this, this::showDataCalculator);
    }

    private void showDataCalculator() {
        LinearLayout form = column();
        form.setPadding(dp(20), 0, dp(20), 0);
        EditText bitrate = new EditText(this);
        bitrate.setInputType(android.text.InputType.TYPE_CLASS_NUMBER | android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);
        bitrate.setHint("Bitrate in Mbps");
        bitrate.setText("5");
        label(form, "Bitrate (Mbps)", 14, ink, true);
        form.addView(bitrate);
        EditText allowance = new EditText(this);
        allowance.setInputType(android.text.InputType.TYPE_CLASS_NUMBER | android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);
        allowance.setHint("Allowance remaining in GB (optional)");
        label(form, "Allowance remaining (decimal GB, optional)", 14, ink, true);
        form.addView(allowance);
        TextView result = label(form, "Estimated use: 2.25 decimal GB/hour", 14, muted, false);
        android.text.TextWatcher clearEstimate = new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence value, int start, int count, int after) { }
            public void onTextChanged(CharSequence value, int start, int before, int count) { result.setText(R.string.calculate_to_update); }
            public void afterTextChanged(android.text.Editable value) { }
        };
        bitrate.addTextChangedListener(clearEstimate); allowance.addTextChangedListener(clearEstimate);
        AlertDialog dialog = UiComponents.dialogBuilder(this).setTitle(getString(R.string.polish_043)).setView(form)
                .setPositiveButton("Calculate", null).setNegativeButton(getString(R.string.polish_053), null).create();
        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
            result.setText(R.string.enter_valid_estimate);
            bitrate.setError(null);
            allowance.setError(null);
            double mbps;
            try {
                mbps = Double.parseDouble(bitrate.getText().toString());
            } catch (NumberFormatException error) {
                bitrate.setError("Enter a bitrate greater than 0 and no more than 1,000 Mbps.");
                return;
            }
            if (!Double.isFinite(mbps) || mbps <= 0 || mbps > 1000) {
                bitrate.setError("Enter a bitrate greater than 0 and no more than 1,000 Mbps.");
                return;
            }
            String allowanceText = allowance.getText().toString().trim();
            Double remaining = null;
            if (!allowanceText.isEmpty()) {
                try {
                    remaining = Double.parseDouble(allowanceText);
                } catch (NumberFormatException error) {
                    allowance.setError("Enter 0 to 1,000,000 GB, or leave blank.");
                    return;
                }
                if (!Double.isFinite(remaining) || remaining < 0 || remaining > 1000000) {
                    allowance.setError("Enter 0 to 1,000,000 GB, or leave blank.");
                    return;
                }
            }
            double perHour = mbps * 0.45;
            if (remaining == null) {
                result.setText(getString(R.string.streaming_estimate, perHour));
            } else {
                result.setText(getString(R.string.streaming_estimate_with_remaining, perHour, remaining / perHour));
            }
        }));
        dialog.show();
    }

    private void showDiagnostics() {
        long from = System.currentTimeMillis() - 24 * 60 * 60 * 1000L;
        io.execute(() -> {
            String message;
            try {
                var summary = History.get(this).summary(from, System.currentTimeMillis());
                long refreshed = GuardService.settings(this).getLong("lastUsageRefresh", 0);
                message = "Monitoring: " + (GuardService.running ? "on" : "off")
                        + "\nObserved time (24 h): " + duration(summary.observed())
                        + "\nRecorded monitoring gaps (24 h): " + duration(summary.gaps())
                        + "\nLast Usage Access refresh: " + (refreshed == 0 ? "not recorded" : DateFormat.getDateTimeInstance().format(new Date(refreshed)))
                        + "\n\nNo live battery-drain percentage is available. Monitoring uses Android callbacks and local storage; modem signal conditions also affect battery use.";
            } catch (RuntimeException error) {
                message = "Diagnostics unavailable. No usage or history values are being inferred.";
            }
            String result = message;
            runOnUiThread(() -> {
                if (isDestroyed()) return;
                UiComponents.dialogBuilder(this).setTitle(getString(R.string.polish_040)).setMessage(result)
                        .setPositiveButton("Battery settings", (d, w) -> openBatterySettings())
                        .setNegativeButton(getString(R.string.polish_052), null).show();
            });
        });
    }

    private void openBatterySettings() {
        try {
            startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    android.net.Uri.parse("package:" + getPackageName())));
        } catch (ActivityNotFoundException | SecurityException error) {
            systemSettings(Settings.ACTION_SETTINGS);
        }
    }

    private void runConnectionCheck() {
        ConnectionCheck check = new ConnectionCheck();
        currentCheck = check;
        AlertDialog progress = UiComponents.dialogBuilder(this).setTitle("Checking connection")
                .setMessage("Sending test requests…").setNegativeButton(getString(R.string.polish_054), (dialog, which) -> {}).create();
        progress.setOnDismissListener(dialog -> {
            check.cancel();
            if (currentCheck == check) currentCheck = null;
        });
        progress.show();
        Runnable timeout = () -> {
            if (!progress.isShowing()) return;
            progress.dismiss();
            UiComponents.dialogBuilder(this).setTitle(getString(R.string.polish_041)).setMessage("The check timed out after 15 seconds.")
                    .setPositiveButton(getString(R.string.polish_052), null).show();
        };
        Handler timer = new Handler(Looper.getMainLooper());
        timer.postDelayed(timeout, ConnectionCheck.TIME_BUDGET_MS);
        diagnostics.execute(() -> {
            ConnectionCheck.DiagnosticResult result = check.runDetailed(getSystemService(android.net.ConnectivityManager.class));
            runOnUiThread(() -> {
                timer.removeCallbacks(timeout);
                if (isDestroyed() || !progress.isShowing() || result.category() == ConnectionCheck.Category.CANCELLED) return;
                progress.dismiss();
                LinearLayout box = column();
                box.setPadding(dp(20), dp(10), dp(20), dp(4));
                label(box, result.summary(), 15, ink, false);
                gap(box, 8);
                LinearLayout techBox = column();
                techBox.setVisibility(View.GONE);
                label(techBox, result.technicalDetails(), 13, muted, false);
                Button techBtn = button(box, "Technical details", false, () -> {});
                techBtn.setOnClickListener(v -> {
                    boolean show = techBox.getVisibility() != View.VISIBLE;
                    techBox.setVisibility(show ? View.VISIBLE : View.GONE);
                    techBtn.setText(show ? "Hide technical details" : "Technical details");
                });
                box.addView(techBox);
                UiComponents.dialogBuilder(this).setTitle(getString(R.string.polish_041)).setView(box)
                        .setPositiveButton(getString(R.string.polish_052), null).show();
            });
        });
    }

    private void activity() {
        label(page, allActivity ? "All incidents & events" : getString(R.string.activity_title), 28, ink, true).setAccessibilityHeading(true);
        gap(page, 12);
        if (allActivity) {
            button(page, "Back to Activity", false, () -> navigate(() -> allActivity = false));
            gap(page, 12);
            buildHistory();
            return;
        }
        int section = Math.min(3, Math.max(0, activitySection));
        sectionChoices(page, new String[]{getString(R.string.polish_000), getString(R.string.polish_001), getString(R.string.polish_002), getString(R.string.polish_003)}, section,
                selected -> navigate(() -> { activitySection = selected; allActivity = false; }));
        gap(page, 8);
        if (section != 1 && section != 3) {
            sectionChoices(page, new String[]{getString(R.string.polish_004), getString(R.string.polish_006), getString(R.string.polish_007)}, activityPeriod,
                    selected -> { activityPeriod = selected; render(); });
            gap(page, 12);
        }
        if (section == 1) { buildUsage(); return; }
        if (section == 2) { buildHistory(); return; }
        if (section == 3) { buildSpeedTestHistorySection(); return; }
        LinearLayout summary = card();
        label(summary, getString(R.string.activity_overview_heading), 20, ink, true).setAccessibilityHeading(true);
        LinearLayout body = column(); summary.addView(body);
        label(body, "Loading observed time...", 14, muted, false);
        int revision = generation;
        int period = activityPeriod;
        io.execute(() -> {
            try {
                long from = selectedPeriodStart(period);
                long now = System.currentTimeMillis();
                long span = Math.max(1L, now - from);
                long prevFrom = from - span;
                long prevUntil = from;
                var historyDb = History.get(this);
                var result = historyDb.summary(from, now, activitySimFilter);
                var prevResult = historyDb.summary(prevFrom, prevUntil, activitySimFilter);
                var intervals = historyDb.observations(from, now, activitySimFilter);
                var prevIntervals = historyDb.observations(prevFrom, prevUntil, activitySimFilter);
                var knownSims = historyDb.knownSims();
                var entries = historyDb.recent();
                if (activitySimFilter != null) {
                    entries = entries.stream()
                            .filter(e -> activitySimFilter.equals(e.subscription()))
                            .collect(java.util.stream.Collectors.toList());
                }
                var analytics = StabilityAnalytics.compute(result, intervals, entries, from, now, java.time.ZoneId.systemDefault());
                var prevAnalytics = StabilityAnalytics.compute(prevResult, prevIntervals, entries, prevFrom, prevUntil, java.time.ZoneId.systemDefault());
                var reliability = MonitoringReliability.summarize(result, entries, span);
                Usage.Reading curUsage = Usage.allowed(this) ? Usage.readRange(this, from, now) : new Usage.Reading(null, null, from, now);
                Usage.Reading prevUsage = Usage.allowed(this) ? Usage.readRange(this, prevFrom, prevUntil) : new Usage.Reading(null, null, prevFrom, prevUntil);
                String prevLabel = period == 0 ? "Yesterday" : period == 1 ? "Previous 7d" : "Previous cycle";
                var comparison = PeriodComparisonAnalytics.compare(
                        new PeriodComparisonAnalytics.PeriodSnapshot("Current", analytics.coveragePercent(), analytics.fiveGSharePercent(),
                                analytics.fallbackCount(), result.durations().getOrDefault("4G", 0L), analytics.longestStable5gMs(),
                                curUsage.mobile(), curUsage.wifi()),
                        new PeriodComparisonAnalytics.PeriodSnapshot(prevLabel, prevAnalytics.coveragePercent(), prevAnalytics.fiveGSharePercent(),
                                prevAnalytics.fallbackCount(), prevResult.durations().getOrDefault("4G", 0L), prevAnalytics.longestStable5gMs(),
                                prevUsage.mobile(), prevUsage.wifi()));
                int[] hourly = Charts.hourlyFallbacks(entries, from, now, java.time.ZoneId.systemDefault());
                boolean[] observedHours = Charts.observedHours(intervals, from, now, java.time.ZoneId.systemDefault());
                String techFilter = signalTechIdx == 0 ? "5G NR" : "4G LTE";
                var allSignal = historyDb.signalSamples(from, now, null, activitySimFilter);
                var techSignal = SignalAnalytics.filterByTech(allSignal, techFilter);
                SignalAnalytics.Metric activeMetric = switch (signalMetricIdx) {
                    case 1 -> SignalAnalytics.Metric.RSRQ;
                    case 2 -> SignalAnalytics.Metric.SINR;
                    default -> SignalAnalytics.Metric.RSRP;
                };
                var signalStats = SignalAnalytics.summarize(techSignal, activeMetric, from, now, 10 * 60_000L);
                var signalSegments = SignalAnalytics.splitSegments(techSignal, activeMetric, 10 * 60_000L, 120);
                runOnUiThread(() -> {
                    if (revision != generation || isDestroyed()) return;
                    body.removeAllViews(); gap(body, 12);
                    if (!knownSims.isEmpty()) {
                        String simBtnLabel = activitySimFilter == null ? getString(R.string.activity_sim_all) : getString(R.string.activity_sim_named, "ID " + activitySimFilter);
                        for (var s : knownSims) if (activitySimFilter != null && s.subscriptionId() == activitySimFilter) simBtnLabel = getString(R.string.activity_sim_named, s.label());
                        button(body, simBtnLabel, false, () -> {
                            String[] simLabels = new String[knownSims.size() + 1];
                            simLabels[0] = "All SIMs";
                            for (int i = 0; i < knownSims.size(); i++) {
                                simLabels[i + 1] = knownSims.get(i).label() + " (ID " + knownSims.get(i).subscriptionId() + ")";
                            }
                            UiComponents.dialogBuilder(this).setTitle("Filter observed radio history by SIM")
                                    .setItems(simLabels, (d, w) -> {
                                        activitySimFilter = w == 0 ? null : knownSims.get(w - 1).subscriptionId();
                                        render();
                                    }).show();
                        });
                        gap(body, 8);
                    }
                    if (result.observed() == 0) {
                        label(body, getString(R.string.empty_observations_title), 16, ink, true);
                        gap(body, 4);
                        label(body, getString(R.string.empty_observations_body), 14, muted, false);
                        if (!GuardService.running) {
                            gap(body, 8);
                            button(body, getString(R.string.action_start_monitoring), true, this::requestStart);
                        }
                        gap(body, 12);
                    }
                    String share = result.observed() == 0 ? "Not enough observations"
                            : analytics.observedMobileMs() > 0
                                    ? Math.round(analytics.mobileFiveGSharePercent()) + "% of mobile (" + Math.round(analytics.fiveGSharePercent()) + "% total)"
                                    : Math.round(analytics.fiveGSharePercent()) + "% of observed";
                    boolean horizontal = getResources().getConfiguration().fontScale <= 1.3f;
                    LinearLayout metrics = horizontal ? equalHeightRow() : column();
                    metrics.setOrientation(horizontal ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
                    metrics.addView(statTile(getString(R.string.polish_028), duration(result.observed())), new LinearLayout.LayoutParams(horizontal ? 0 : -1, -2, horizontal ? 1 : 0));
                    Space space = new Space(this); metrics.addView(space, new LinearLayout.LayoutParams(dp(8), dp(8)));
                    metrics.addView(statTile(getString(R.string.polish_029), share), new LinearLayout.LayoutParams(horizontal ? 0 : -1, -2, horizontal ? 1 : 0));
                    body.addView(metrics); gap(body, 8);
                    body.addView(statTile(getString(R.string.polish_030), duration(result.gaps())));
                    gap(body, 10);
                    String unstableLabel = analytics.mostUnstableHour() >= 0
                            ? String.format(java.util.Locale.getDefault(), "%02d:00-%02d:59", analytics.mostUnstableHour(), analytics.mostUnstableHour())
                            : "None";
                    label(body, getString(R.string.polish_027), 15, ink, true);
                    gap(body, 4);
                    label(body, Math.round(analytics.coveragePercent()) + "% window observed\n"
                            + analytics.fallbackCount() + (analytics.fallbackCount() == 1 ? " fallback (" : " fallbacks (")
                            + String.format(java.util.Locale.getDefault(), "%.2f", analytics.fallbacksPerObservedHour()) + "/h)", 13, muted, false);
                    label(body, "Avg fallback " + Formatters.formatDuration(analytics.averageFallbackMs())
                            + "\nLongest 5G " + Formatters.formatDuration(analytics.longestStable5gMs()), 13, muted, false);
                    label(body, "Unresolved " + analytics.unresolvedCount() + "\nPeak instability " + unstableLabel, 13, muted, false);
                    gap(body, 10);
                    if (result.observed() > 0) {
                        var donutSlices = new java.util.ArrayList<Charts.Slice>();
                        for (int ci = 0; ci < ActivityData.CONNECTIONS.size(); ci++) {
                            String conn = ActivityData.CONNECTIONS.get(ci);
                            long val = result.durations().getOrDefault(conn, 0L);
                            if (val > 0) donutSlices.add(new Charts.Slice(conn, val, chartColor(ci)));
                        }
                        String centerPct = Math.round(analytics.fiveGSharePercent()) + "%";
                        body.addView(Charts.donutChart(this, donutSlices, centerPct, "5G observed",
                                hairline, ink, muted,
                                "Connection distribution: " + centerPct + " 5G of " + duration(result.observed()) + " observed",
                                dp(156)));
                        gap(body, 10);
                    }
                    button(body, activityDetailsExpanded ? getString(R.string.polish_026) : getString(R.string.polish_025), false, () -> {
                        activityDetailsExpanded = !activityDetailsExpanded;
                        render();
                    });
                    if (!activityDetailsExpanded) {
                        restoreLoadedScroll();
                        return;
                    }
                    gap(body, 10);
                    label(body, "Monitoring reliability & gaps", 15, ink, true);
                    label(body, "Coverage: " + Math.round(reliability.coveragePercent()) + "% | Interruptions: " + reliability.totalInterruptions()
                            + " (user stops " + reliability.userStops() + ", reboot/update " + reliability.rebootsOrUpdates()
                            + ", permission " + reliability.permissionRevocations() + ", clock " + reliability.clockAdjustments()
                            + ", unknown " + reliability.unknownInterruptions() + ")", 13, muted, false);
                    gap(body, 10);
                    label(body, "Period comparison vs " + prevLabel, 15, ink, true);
                    String cmpText = "5G share: " + PeriodComparisonAnalytics.formatSignedPp(comparison.fiveGShareDiffPp())
                            + " | Coverage: " + PeriodComparisonAnalytics.formatSignedPp(comparison.coverageDiffPp())
                            + " | Fallbacks delta: " + (comparison.fallbackCountDiff() >= 0 ? "+" : "") + comparison.fallbackCountDiff();
                    if (comparison.mobilePercentChange() != null) {
                        cmpText += " | Mobile usage: " + (comparison.mobilePercentChange() >= 0 ? "+" : "")
                                + String.format(java.util.Locale.getDefault(), "%.1f%%", comparison.mobilePercentChange());
                    }
                    if (comparison.insufficientData()) {
                        cmpText += "\nNote: Low monitoring coverage in at least one window (<15%).";
                    } else if (comparison.unequalCoverage()) {
                        cmpText += "\nNote: Monitoring coverage differs substantially between windows.";
                    }
                    label(body, cmpText, 13, muted, false);
                    gap(body, 12);
                    if (result.observed() > 0) {
                        label(body, "Connection transition timeline strip", 14, ink, true);
                        gap(body, 4);
                        body.addView(Charts.timelineStrip(this, intervals, from, now,
                                currentPalette != null && currentPalette.dark, hairline,
                                "Timeline strip across selected period", dp(16)));
                        gap(body, 12);
                    }
                    button(body, heatmapCoverageMode ? "Heatmap mode: Observed hours (tap for fallbacks)" : "Heatmap mode: Fallbacks (tap for observed)", false, () -> {
                        heatmapCoverageMode = !heatmapCoverageMode;
                        render();
                    });
                    gap(body, 6);
                    label(body, heatmapCoverageMode ? "Hourly monitoring coverage (00h - 23h, tap cell)" : "Hourly fallback frequency (00h - 23h, tap cell)", 15, ink, true);
                    label(body, heatmapCoverageMode ? "Teal = monitored hour   Muted = unmonitored gap" : "Teal = observed (0)   Amber/Orange = 1+ fallbacks   Muted = not monitored", 12, muted, false);
                    gap(body, 6);
                    for (int rowStart = 0; rowStart < 24; rowStart += 12) {
                        LinearLayout heatRow = equalHeightRow();
                        heatRow.setOrientation(LinearLayout.HORIZONTAL);
                        for (int h = rowStart; h < rowStart + 12; h++) {
                            final int hour = h;
                            final int count = hourly[h];
                            final boolean wasObs = observedHours[h];
                            TextView cell = new TextView(this);
                            int cellColor = heatmapCoverageMode
                                    ? (wasObs ? chartColor(1) : hairline)
                                    : (count >= 2 ? chartColor(0) : count == 1 ? chartColor(2) : wasObs ? chartColor(1) : hairline);
                            GradientDrawable cellBg = new GradientDrawable();
                            cellBg.setColor(cellColor);
                            cellBg.setCornerRadius(dp(4));
                            cell.setBackground(cellBg);
                            cell.setGravity(Gravity.CENTER);
                            cell.setTextSize(10);
                            cell.setTypeface(UiComponents.typeface(true, false));
                            cell.setTextColor((!heatmapCoverageMode && count > 0) || (heatmapCoverageMode && wasObs) ? onAccent : ink);
                            cell.setText(heatmapCoverageMode
                                    ? (wasObs ? "OK" : (h % 3 == 0 ? String.format(java.util.Locale.getDefault(), "%02d", h) : ""))
                                    : (count > 0 ? String.valueOf(count) : (h % 3 == 0 ? String.format(java.util.Locale.getDefault(), "%02d", h) : "")));
                            String hourDesc = count > 0
                                    ? String.format(java.util.Locale.getDefault(), "%02d:00: %d fallback(s)", hour, count)
                                    : wasObs
                                            ? String.format(java.util.Locale.getDefault(), "%02d:00: Observed, 0 fallbacks", hour)
                                            : String.format(java.util.Locale.getDefault(), "%02d:00: Not monitored", hour);
                            cell.setContentDescription(hourDesc);
                            cell.setOnClickListener(v -> Toast.makeText(this, hourDesc, Toast.LENGTH_SHORT).show());
                            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, dp(32), 1);
                            clp.setMarginEnd(h < rowStart + 11 ? dp(3) : 0);
                            heatRow.addView(cell, clp);
                        }
                        body.addView(heatRow);
                        if (rowStart == 0) gap(body, 4);
                    }
                    gap(body, 14);
                    label(body, "Signal quality & history (" + techFilter + " " + activeMetric.name() + ")", 15, ink, true);
                    sectionChoices(body, new String[]{"5G NR", "4G LTE"}, signalTechIdx, idx -> { signalTechIdx = idx; render(); });
                    gap(body, 6);
                    sectionChoices(body, new String[]{"RSRP", "RSRQ", "SINR"}, signalMetricIdx, idx -> { signalMetricIdx = idx; render(); });
                    gap(body, 6);
                    if (signalStats.sampleCount() == 0) {
                        label(body, getString(R.string.empty_signal_title) + ": " + getString(R.string.empty_signal_body), 13, muted, false);
                    } else {
                        String unit = activeMetric == SignalAnalytics.Metric.RSRP ? " dBm" : " dB";
                        label(body, "Samples: " + signalStats.sampleCount() + " | Gaps: " + signalStats.gapCount()
                                + " | Min " + signalStats.min() + unit + " / Med " + Math.round(signalStats.median()) + unit + " / Max " + signalStats.max() + unit, 13, muted, false);
                        gap(body, 6);
                        TextView tapNote = label(body, "Tap a plotted sample to inspect exact reading.", 12, muted, false);
                        body.addView(Charts.signalLineChart(this, signalSegments, activeMetric, from, now,
                                chartColor(signalTechIdx == 0 ? 0 : 1), hairline, muted,
                                "Signal trend chart for " + techFilter + " " + activeMetric.name(), dp(128),
                                pt -> {
                                    Integer mVal = pt.metricValue(activeMetric);
                                    tapNote.setText(getString(R.string.signal_tap_sample,
                                            DateFormat.getTimeInstance(DateFormat.SHORT).format(new Date(pt.time())),
                                            pt.source(), mVal == null ? 0 : mVal, unit));
                                }));
                    }
                    gap(body, 8);
                    if (!allSignal.isEmpty()) {
                        button(body, "Export signal CSV", false, () -> {
                            StringBuilder scsv = new StringBuilder();
                            scsv.append(ActivityData.csv("timestamp_utc", "tech", "source", "rsrp_dbm", "rsrq_db", "sinr_db", "level", "subscription_id"));
                            for (var sp : allSignal) {
                                scsv.append(ActivityData.csv(
                                        java.time.Instant.ofEpochMilli(sp.time()).toString(),
                                        sp.tech(), sp.source(),
                                        sp.rsrp() == NetworkSnapshot.UNAVAILABLE ? null : Integer.toString(sp.rsrp()),
                                        sp.rsrq() == NetworkSnapshot.UNAVAILABLE ? null : Integer.toString(sp.rsrq()),
                                        sp.sinr() == NetworkSnapshot.UNAVAILABLE ? null : Integer.toString(sp.sinr()),
                                        sp.level() < 0 ? null : Integer.toString(sp.level()),
                                        sp.subscriptionId() == null ? null : Integer.toString(sp.subscriptionId())));
                            }
                            pendingSignalCsv = scsv.toString();
                            startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT)
                                    .addCategory(Intent.CATEGORY_OPENABLE)
                                    .setType("text/csv")
                                    .putExtra(Intent.EXTRA_TITLE, "5g-guard-signal.csv"), EXPORT_SIGNAL_CSV);
                        });
                        gap(body, 8);
                    }
                    button(body, "Export activity CSV", false, this::previewExport);
                    restoreLoadedScroll();
                });
            } catch (RuntimeException error) { showLoadError(body, revision, "Connection summary unavailable. Try another period or return later."); }
        });
        gap(page, 12);
        buildHistory();
    }

    private void buildSpeedTestHistorySection() {
        LinearLayout card = card();
        label(card, "Speed-test history", 20, ink, true).setAccessibilityHeading(true);
        label(card, "User-initiated tests only. Results depend on server, route, mode, and network conditions.", 13, muted, false);
        gap(card, 8);
        button(card, getString(R.string.speed_run_btn), true, this::showSpeedTest);
        gap(card, 8);
        sectionChoices(card, new String[]{"All", "Mobile", "Wi-Fi"}, speedFilterIdx, idx -> { speedFilterIdx = idx; render(); });
        LinearLayout body = column();
        card.addView(body);
        label(body, "Loading speed tests...", 14, muted, false);
        int revision = generation;
        io.execute(() -> {
            try {
                var allTests = History.get(this).speedTests();
                var tests = new java.util.ArrayList<History.SpeedTestEntry>();
                for (var t : allTests) {
                    String ct = t.connectionType() == null ? "" : t.connectionType().toLowerCase(java.util.Locale.ROOT);
                    if (speedFilterIdx == 1 && ct.contains("wi-fi")) continue;
                    if (speedFilterIdx == 2 && !ct.contains("wi-fi")) continue;
                    tests.add(t);
                }
                runOnUiThread(() -> {
                    if (revision != generation || isDestroyed()) return;
                    body.removeAllViews();
                    if (tests.isEmpty()) {
                        gap(body, 8);
                        label(body, getString(R.string.empty_speed_title), 16, ink, true);
                        gap(body, 4);
                        label(body, getString(R.string.empty_speed_body), 13, muted, false);
                        return;
                    }
                    if (tests.size() >= 2) {
                        var dlTrend = new java.util.ArrayList<Double>();
                        var ulTrend = new java.util.ArrayList<Double>();
                        for (int ti = tests.size() - 1; ti >= 0; ti--) {
                            dlTrend.add(tests.get(ti).downloadMbps());
                            ulTrend.add(tests.get(ti).uploadMbps());
                        }
                        gap(body, 8);
                        button(body, "Compare last 2 tests", false, () -> NetworkDialogs.showSpeedComparisonDialog(this, currentPalette, tests));
                        gap(body, 8);
                        label(body, "Download trend (" + tests.size() + " tests)", 13, muted, false);
                        gap(body, 4);
                        body.addView(Charts.sparkline(this, dlTrend, accent, hairline,
                                "Download speed trend across " + tests.size() + " tests", dp(44)));
                        gap(body, 6);
                        label(body, "Upload trend (" + tests.size() + " tests)", 13, muted, false);
                        gap(body, 4);
                        body.addView(Charts.sparkline(this, ulTrend, chartColor(1), hairline,
                                "Upload speed trend across " + tests.size() + " tests", dp(40)));
                        gap(body, 8);
                    }
                    for (int i = 0; i < tests.size(); i++) {
                        if (i > 0) divider(body);
                        var t = tests.get(i);
                        String title = "DL " + Formatters.formatSpeedMbps(t.downloadMbps())
                                + " / UL " + Formatters.formatSpeedMbps(t.uploadMbps());
                        String sub = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(new Date(t.time()))
                                + " - " + t.connectionType() + " - " + t.mode() + " - " + t.serverName()
                                + (t.notes() != null && !t.notes().isBlank() ? " [" + t.notes() + "]" : "");
                        settingsRow(body, title, sub, () -> {
                            String detail = "Download: " + Formatters.formatSpeedMbps(t.downloadMbps())
                                    + "\nUpload: " + Formatters.formatSpeedMbps(t.uploadMbps())
                                    + "\nHTTP latency: " + String.format(java.util.Locale.getDefault(), "%.1f ms", t.latencyMs())
                                    + "\nJitter: " + (t.jitterMs() < 0 ? "Unavailable" : String.format(java.util.Locale.getDefault(), "%.1f ms", t.jitterMs()))
                                    + "\nData consumed: " + Formatters.formatDecimalBytes(t.bytesTransferred())
                                    + "\nDuration: " + Formatters.formatDuration(t.durationMs())
                                    + "\nServer: " + t.serverName() + " (" + t.serverUrl() + ")"
                                    + "\nConnection: " + t.connectionType() + (t.carrier() != null ? " (" + t.carrier() + ")" : "")
                                    + "\nMode: " + t.mode()
                                    + (t.notes() != null && !t.notes().isBlank() ? "\nNote: " + t.notes() : "");
                            UiComponents.dialogBuilder(this)
                                    .setTitle("Speed test details")
                                    .setMessage(detail)
                                    .setPositiveButton("Edit note", (d, w) -> {
                                        EditText noteIn = new EditText(this);
                                        noteIn.setHint("e.g. Indoor balcony, 5G NSA");
                                        if (t.notes() != null) noteIn.setText(t.notes());
                                        UiComponents.dialogBuilder(this)
                                                .setTitle("Speed test note")
                                                .setView(noteIn)
                                                .setPositiveButton(R.string.polish_055, (d2, w2) -> io.execute(() -> {
                                                    History.get(this).updateSpeedTestNote(t.id(), noteIn.getText().toString());
                                                    runOnUiThread(this::render);
                                                }))
                                                .setNegativeButton(R.string.polish_054, null)
                                                .show();
                                    })
                                    .setNeutralButton("Share", (d, w) -> startActivity(Intent.createChooser(
                                            new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, detail),
                                            "Share speed test")))
                                    .setNegativeButton("Delete", (d, w) -> io.execute(() -> {
                                        History.get(this).deleteSpeedTest(t.id());
                                        runOnUiThread(this::render);
                                    }))
                                    .show();
                        });
                    }
                    gap(body, 10);
                    button(body, "Export speed tests CSV", false, () -> {
                        StringBuilder csv = new StringBuilder();
                        csv.append(ActivityData.csv("timestamp_utc", "provider", "server_name", "server_url",
                                "connection", "carrier", "mode", "download_mbps", "upload_mbps",
                                "http_latency_ms", "jitter_ms", "bytes_transferred", "duration_ms", "notes"));
                        for (var t : tests) {
                            csv.append(ActivityData.csv(
                                    java.time.Instant.ofEpochMilli(t.time()).toString(),
                                    t.provider(), t.serverName(), t.serverUrl(), t.connectionType(), t.carrier(),
                                    t.mode(), String.format(java.util.Locale.US, "%.2f", t.downloadMbps()),
                                    String.format(java.util.Locale.US, "%.2f", t.uploadMbps()),
                                    String.format(java.util.Locale.US, "%.1f", t.latencyMs()),
                                    t.jitterMs() < 0 ? "Unavailable" : String.format(java.util.Locale.US, "%.1f", t.jitterMs()),
                                    Long.toString(t.bytesTransferred()), Long.toString(t.durationMs()), t.notes()));
                        }
                        pendingSpeedTestCsv = csv.toString();
                        startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT)
                                .addCategory(Intent.CATEGORY_OPENABLE)
                                .setType("text/csv")
                                .putExtra(Intent.EXTRA_TITLE, "5g-guard-speed-tests.csv"), EXPORT_SPEED_TESTS);
                    });
                    gap(body, 6);
                    button(body, "Clear speed-test history", false, () -> UiComponents.dialogBuilder(this)
                            .setTitle("Clear all speed-test results?")
                            .setPositiveButton(getString(R.string.polish_057), (d, w) -> io.execute(() -> {
                                History.get(this).clearSpeedTests();
                                runOnUiThread(this::render);
                            }))
                            .setNegativeButton(getString(R.string.polish_054), null)
                            .show());
                    restoreLoadedScroll();
                });
            } catch (RuntimeException error) {
                showLoadError(body, revision, "Speed-test history unavailable.");
            }
        });
    }

    private void sectionChoices(LinearLayout parent, String[] labels, int selection, java.util.function.IntConsumer selected) {
        int pagePadding = getResources().getDimensionPixelSize(R.dimen.page_padding);
        int containerPx = Math.min(getResources().getDisplayMetrics().widthPixels, dp(640));
        float contentWidthDp = (containerPx - 2f * pagePadding) / getResources().getDisplayMetrics().density;
        float fontScale = getResources().getConfiguration().fontScale;
        boolean scrollable = UiComponents.shouldUseScrollableTabs(contentWidthDp, fontScale, labels, 14f);
        if (fontScale >= 1.35f || scrollable) {
            Button pickerBtn = action(getString(R.string.activity_selector_label, labels[selection]), false, () ->
                    UiComponents.dialogBuilder(this)
                            .setSingleChoiceItems(labels, selection, (dlg, w) -> {
                                dlg.dismiss();
                                if (selection != w) selected.accept(w);
                            })
                            .setNegativeButton(R.string.polish_054, null)
                            .show());
            if (currentPalette != null) {
                pickerBtn.setBackground(new android.graphics.drawable.RippleDrawable(
                        android.content.res.ColorStateList.valueOf(hairline),
                        UiComponents.tonalButtonDrawable(this, currentPalette), null));
                pickerBtn.setTextColor(currentPalette.onPrimaryContainer);
            }
            parent.addView(pickerBtn, new LinearLayout.LayoutParams(-1, -2));
            return;
        }

        LinearLayout track = equalHeightRow();
        track.setOrientation(LinearLayout.HORIZONTAL);
        track.setBaselineAligned(false);
        track.setGravity(Gravity.CENTER_VERTICAL);
        track.setPadding(dp(4), dp(4), dp(4), dp(4));
        GradientDrawable trackBg = new GradientDrawable();
        trackBg.setColor(surface);
        trackBg.setCornerRadius(getResources().getDimension(R.dimen.control_radius));
        trackBg.setStroke(dp(1), hairline);
        track.setBackground(trackBg);

        int minHeight = getResources().getDimensionPixelSize(R.dimen.minimum_touch_target);
        Button selectedView = null;
        for (int i = 0; i < labels.length; i++) {
            final int index = i;
            boolean active = selection == i;
            Button choice = new Button(this);
            choice.setText(labels[i]);
            choice.setAllCaps(false);
            choice.setSingleLine(true);
            choice.setMaxLines(1);
            choice.setIncludeFontPadding(false);
            choice.setTextSize(14);
            choice.setGravity(Gravity.CENTER);
            choice.setMinWidth(0);
            choice.setMinimumWidth(0);
            choice.setMinHeight(minHeight);
            choice.setMinimumHeight(minHeight);
            choice.setPadding(dp(12), dp(10), dp(12), dp(10));
            choice.setTextColor(active ? onAccent : ink);
            choice.setTypeface(UiComponents.typeface(active, false));
            choice.setSelected(active);
            choice.setContentDescription(active ? getString(R.string.a11y_selected, labels[i]) : labels[i]);
            GradientDrawable segmentBg = new GradientDrawable();
            segmentBg.setColor(active ? accent : Color.TRANSPARENT);
            segmentBg.setCornerRadius(dp(9));
            choice.setBackground(new android.graphics.drawable.RippleDrawable(
                    android.content.res.ColorStateList.valueOf(hairline), segmentBg, null));
            choice.setStateListAnimator(null);
            choice.setOnClickListener(ignored -> { if (selection != index) selected.accept(index); });
            if (active) selectedView = choice;
            track.addView(choice, scrollable
                    ? new LinearLayout.LayoutParams(-2, android.view.ViewGroup.LayoutParams.MATCH_PARENT, 1f)
                    : new LinearLayout.LayoutParams(0, android.view.ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        }
        if (scrollable) {
            HorizontalScrollView scroller = new HorizontalScrollView(this);
            scroller.setHorizontalScrollBarEnabled(true);
            scroller.setScrollbarFadingEnabled(false);
            scroller.setScrollBarStyle(View.SCROLLBARS_OUTSIDE_INSET);
            scroller.setScrollBarSize(dp(4));
            scroller.setHorizontalFadingEdgeEnabled(true);
            scroller.setFadingEdgeLength(dp(24));
            scroller.setFillViewport(true);
            scroller.addView(track, new FrameLayout.LayoutParams(-2, -2));
            parent.addView(scroller, new LinearLayout.LayoutParams(-1, -2));
            if (!shownScrollHintInRender) {
                shownScrollHintInRender = true;
                label(parent, getString(R.string.scroll_options_hint), 12, muted, false);
            }
            if (selectedView != null) {
                Button target = selectedView;
                scroller.post(() -> scroller.smoothScrollTo(Math.max(0, target.getLeft() - dp(16)), 0));
            }
        } else {
            parent.addView(track, new LinearLayout.LayoutParams(-1, -2));
        }
    }

    private long selectedPeriodStart(int period) {
        var now = java.time.ZonedDateTime.now();
        return (period == 1 ? now.toLocalDate().minusDays(6).atStartOfDay(now.getZone()) :
                Usage.periodStart(now, period == 2 ? GuardService.settings(this).getInt("resetDay", 1) : 0)).toInstant().toEpochMilli();
    }

    @Override public boolean dispatchTouchEvent(android.view.MotionEvent event) {
        if (event.getActionMasked() == android.view.MotionEvent.ACTION_DOWN) pendingScrollRestore = -1;
        return super.dispatchTouchEvent(event);
    }

    private void restoreLoadedScroll() {
        if (pendingScrollRestore < 0 || currentScroll == null) return;
        ScrollView scroll = currentScroll;
        int target = pendingScrollRestore;
        scroll.post(() -> { if (scroll == currentScroll && pendingScrollRestore == target) scroll.scrollTo(0, target); });
    }

    private void showLoadError(LinearLayout body, int revision, String message) {
        runOnUiThread(() -> { if (revision == generation && !isDestroyed()) { body.removeAllViews(); label(body, message, 14, muted, false); } });
    }

    private void buildHistory() {
        LinearLayout history = card();
        label(history, allActivity ? "Activity history" : "Recent activity", 20, ink, true).setAccessibilityHeading(true);
        label(history, allActivity ? "Last 30 days \u00b7 up to 200 records" : "Latest events \u00b7 last 30 days", 14, muted, false);
        gap(history, 8);
        if (allActivity || activitySection == 2) {
            String[] filters = {"All activity", "Switches & incidents", "Monitoring gaps", "User actions"};
            button(history, activityFilter, false, () -> UiComponents.dialogBuilder(this)
                    .setTitle("Filter activity history")
                    .setSingleChoiceItems(filters, Math.max(0, java.util.Arrays.asList(filters).indexOf(activityFilter)), (dialog, index) -> {
                        activityFilter = filters[index]; historyLimit = 20;
                        dialog.dismiss(); render();
                    }).setNegativeButton(R.string.action_cancel, null).show());
            gap(history, 6);
            EditText incSearch = new EditText(this);
            incSearch.setHint("Search incidents, SIM ID, or reason...");
            incSearch.setText(incidentSearch);
            incSearch.setTextColor(ink);
            incSearch.setHintTextColor(muted);
            incSearch.setSingleLine(true);
            incSearch.setMinHeight(dp(48));
            history.addView(incSearch);
            gap(history, 6);
            button(history, "Filter incidents", false, () -> {
                incidentSearch = incSearch.getText().toString().trim();
                render();
            });
        }
        LinearLayout results = column(); history.addView(results);
        label(results, "Loading activity...", 14, muted, false);
        int revision = generation;
        io.execute(() -> {
            try {
                var entries = History.get(this).recent();
                runOnUiThread(() -> { if (revision == generation && !isDestroyed()) { renderTimeline(results, entries, allActivity || activitySection == 2 ? activityFilter : "All activity"); restoreLoadedScroll(); } });
            } catch (RuntimeException error) { showLoadError(results, revision, "History is temporarily unavailable."); }
        });
        gap(page, 12); button(page, "Export activity", false, this::previewExport);
    }

    private void renderTimeline(LinearLayout target, java.util.List<History.Entry> entries, String filter) {
        target.removeAllViews();
        int filterIndex = switch (filter) {
            case "Switches & incidents" -> 1;
            case "Monitoring gaps" -> 2;
            case "User actions" -> 3;
            default -> 0;
        };
        String iq = incidentSearch == null ? "" : incidentSearch.trim().toLowerCase(java.util.Locale.ROOT);
        var matching = new java.util.ArrayList<History.Entry>();
        for (var event : entries) {
            if (!ActivityData.matchesFilter(event, filterIndex)) continue;
            if (!iq.isEmpty()) {
                String hay = ((event.title() == null ? "" : event.title()) + " "
                        + (event.suppression() == null ? "" : event.suppression()) + " "
                        + (event.oldState() == null ? "" : event.oldState()) + " "
                        + (event.newState() == null ? "" : event.newState()) + " "
                        + (event.subscription() == null ? "" : event.subscription())).toLowerCase(java.util.Locale.ROOT);
                if (!hay.contains(iq)) continue;
            }
            matching.add(event);
        }
        if (matching.isEmpty()) {
            label(target, entries.isEmpty() ? getString(R.string.empty_incidents_title) : "No events match this filter.", 16, ink, true);
            gap(target, 4);
            label(target, getString(R.string.empty_incidents_body), 13, muted, false);
            return;
        }
        var groups = IncidentGroup.group(matching);
        int limit = allActivity || activitySection == 2 ? historyLimit : 5;
        String previousDate = "";
        for (int i = 0; i < Math.min(limit, groups.size()); i++) {
            var group = groups.get(i);
            if (allActivity || activitySection == 2) {
                var date = java.time.Instant.ofEpochMilli(group.startTime).atZone(java.time.ZoneId.systemDefault()).toLocalDate();
                var today = java.time.LocalDate.now();
                String heading = date.equals(today) ? getString(R.string.polish_004) : date.equals(today.minusDays(1)) ? getString(R.string.polish_005) : date.toString();
                if (!heading.equals(previousDate)) { gap(target, 12); label(target, heading, 14, accent, true); previousDate = heading; }
            }
            if (i > 0) divider(target);
            String subtitle = DateFormat.getDateTimeInstance().format(new Date(group.startTime));
            if (group.endTime != null && group.endTime >= group.startTime) {
                subtitle += " - " + Formatters.formatDuration(group.endTime - group.startTime);
            }
            if (group.outcome != null) subtitle += " - " + group.outcome;
            boolean expandable = group.incidentId != null && group.timeline.size() > 1;
            if (expandable) {
                boolean expanded = expandedIncidents.contains(group.incidentId);
                settingsRow(target, group.summaryTitle + (expanded ? " (hide)" : " (" + group.timeline.size() + " events)"), subtitle, () -> {
                    if (expandedIncidents.contains(group.incidentId)) expandedIncidents.remove(group.incidentId);
                    else expandedIncidents.add(group.incidentId);
                    render();
                });
                if (expanded) {
                    LinearLayout tl = column();
                    tl.setPaddingRelative(dp(16), dp(4), dp(8), dp(8));
                    String lcText = "Lifecycle: " + group.lifecycleState.name().replace('_', ' ').toLowerCase(java.util.Locale.ROOT);
                    if (group.netValidated != null) {
                        lcText += " | Network validated: " + (group.netValidated == 1 ? "Yes" : "No");
                    }
                    label(tl, lcText, 12, accent, true);
                    if (group.beforeRsrp != null || group.afterRsrp != null) {
                        String beforeTxt = group.beforeRsrp != null
                                ? (group.beforeSource != null ? group.beforeSource + " " : "") + group.beforeRsrp + " dBm"
                                + (group.beforeSinr != null ? " / SINR " + group.beforeSinr + " dB" : "")
                                : "Unavailable";
                        String afterTxt = group.afterRsrp != null
                                ? (group.afterSource != null ? group.afterSource + " " : "") + group.afterRsrp + " dBm"
                                + (group.afterSinr != null ? " / SINR " + group.afterSinr + " dB" : "")
                                : "Pending / Unrecorded";
                        label(tl, "Before: " + beforeTxt + " -> After: " + afterTxt, 12, muted, false);
                    }
                    for (var step : group.timeline) {
                        String stepTime = DateFormat.getTimeInstance(DateFormat.SHORT).format(new Date(step.time()));
                        label(tl, stepTime + " - " + step.title() + (step.suppression() != null ? " (" + step.suppression() + ")" : ""), 13, muted, false);
                    }
                    target.addView(tl);
                }
            } else {
                var single = group.timeline.get(0);
                if ("monitoring_gap".equals(single.eventType()) || "clock_adjustment".equals(single.eventType())) {
                    subtitle += " - " + ActivityData.gapReasonLabel(single);
                }
                settingsRow(target, group.summaryTitle, subtitle, () -> showEvent(single));
            }
        }
        if (groups.size() > limit) {
            gap(target, 8);
            button(target, allActivity || activitySection == 2 ? "Load more activity" : "View all activity", false, () -> {
                if (allActivity || activitySection == 2) { historyLimit += 20; render(); }
                else navigate(() -> { allActivity = true; historyLimit = 20; });
            });
        }
    }

    private void showEvent(History.Entry event) {
        String detail = DateFormat.getDateTimeInstance().format(new Date(event.time()));
        if (event.end() != null) detail += "\nDuration: " + duration(event.end() - event.time());
        if (event.oldState() != null || event.newState() != null) detail += "\nReported state: " + event.oldState() + " \u2192 " + event.newState();
        if (event.suppression() != null) detail += "\nSuppression: " + event.suppression();
        if (event.eventType() != null) detail += "\nType: " + event.eventType().replace('_', ' ');
        if (event.subscription() != null) detail += "\nSubscription: " + event.subscription();
        if (event.source() != null) detail += "\nSource: " + event.source();
        if (event.incidentId() != null) detail += "\nIncident: " + event.incidentId();
        UiComponents.dialogBuilder(this).setTitle(event.title()).setMessage(detail).setPositiveButton(getString(R.string.polish_052), null).show();
    }

    private void buildTools() {
        int columns = toolColumns();
        toolGroup(getString(R.string.polish_011), columns,
                new int[]{R.drawable.ic_tool_usage, R.drawable.ic_tool_speed, R.drawable.ic_tool_check},
                new String[]{getString(R.string.polish_012), getString(R.string.tool_speed_title), getString(R.string.polish_041)},
                new String[]{getString(R.string.tool_usage_desc), getString(R.string.tool_speed_desc), getString(R.string.tool_check_desc)},
                new Runnable[]{
                        () -> navigate(() -> { tab = 1; activitySection = 1; allActivity = false; }),
                        this::showSpeedTest,
                        this::showConnectionToolsMenu
                });
    }

    private void showAllToolsHub() {
        ScrollView scroll = new ScrollView(this);
        LinearLayout body = column();
        body.setPadding(dp(18), dp(10), dp(18), dp(10));
        scroll.addView(body);

        AlertDialog[] holder = {null};
        java.util.function.Consumer<Runnable> runAndClose = action -> {
            if (holder[0] != null && holder[0].isShowing()) holder[0].dismiss();
            action.run();
        };

        label(body, getString(R.string.all_tools_everyday), 16, accent, true).setAccessibilityHeading(true);
        gap(body, 4);
        LinearLayout everyCard = column();
        everyCard.setBackground(background(surface));
        everyCard.setPadding(dp(12), dp(6), dp(12), dp(6));
        settingsRow(everyCard, getString(R.string.tool_speed_title), getString(R.string.tool_speed_desc), () -> runAndClose.accept(this::showSpeedTest));
        divider(everyCard);
        settingsRow(everyCard, getString(R.string.polish_041), "Check whether your internet is working", () -> runAndClose.accept(this::showConnectionCheck));
        divider(everyCard);
        settingsRow(everyCard, getString(R.string.polish_012), getString(R.string.tool_usage_desc), () -> runAndClose.accept(() -> navigate(() -> { tab = 1; activitySection = 1; allActivity = false; })));
        divider(everyCard);
        settingsRow(everyCard, getString(R.string.plan_title), "Daily or cycle data allowance tracker", () -> runAndClose.accept(() -> NetworkDialogs.showMobilePlanDialog(this, currentPalette, this::render)));
        divider(everyCard);
        settingsRow(everyCard, getString(R.string.polish_043), "Estimate streaming GB/hour", () -> runAndClose.accept(this::showDataCalculator));
        divider(everyCard);
        settingsRow(everyCard, getString(R.string.streaming_guide_title), "Video quality bitrate guide", () -> runAndClose.accept(this::showStreamingGuide));
        divider(everyCard);
        settingsRow(everyCard, getString(R.string.cat_help_explanations), "Why features exist, glossary & fixes", () -> runAndClose.accept(() -> navigate(() -> { tab = 2; settingsCategory = CATEGORY_NAMES[7]; })));
        body.addView(everyCard);

        gap(body, 14);
        label(body, getString(R.string.all_tools_advanced), 16, accent, true).setAccessibilityHeading(true);
        gap(body, 4);
        LinearLayout advCard = column();
        advCard.setBackground(background(surface));
        advCard.setPadding(dp(12), dp(6), dp(12), dp(6));
        settingsRow(advCard, "Connection intelligence", "Active transport, validation, captive portal & DNS", () -> runAndClose.accept(() -> NetworkDialogs.showConnectionInfo(this, currentPalette)));
        divider(advCard);
        settingsRow(advCard, getString(R.string.polish_039), "Live cellular signal strength & quality", () -> runAndClose.accept(this::showLiveSignal));
        divider(advCard);
        settingsRow(advCard, "Historical signal & stability", "RSRP/RSRQ/SINR history, coverage & comparisons", () -> runAndClose.accept(() -> navigate(() -> { tab = 1; activitySection = 0; allActivity = false; })));
        divider(advCard);
        settingsRow(advCard, getString(R.string.polish_038), "Device interface DL/UL sparklines", () -> runAndClose.accept(this::showLiveTraffic));
        divider(advCard);
        settingsRow(advCard, "Safe 5G Only & *#*#4636#*#* guide", "Manual OEM guide with restore warnings", () -> runAndClose.accept(this::networkMode));
        divider(advCard);
        settingsRow(advCard, getString(R.string.polish_040), "Observed vs gaps & battery help", () -> runAndClose.accept(this::showDiagnostics));
        divider(advCard);
        settingsRow(advCard, "Data exports & backups", "CSV exports, full & Settings-only backup", () -> runAndClose.accept(() -> navigate(() -> { tab = 2; settingsCategory = CATEGORY_NAMES[6]; })));
        body.addView(advCard);

        holder[0] = UiComponents.dialogBuilder(this)
                .setTitle("All tools")
                .setView(scroll)
                .setPositiveButton(getString(R.string.polish_053), null)
                .create();
        holder[0].show();
    }

    private void showConnectionToolsMenu() {
        UiComponents.dialogBuilder(this)
                .setTitle(getString(R.string.polish_014))
                .setItems(new String[]{"Connection check (HTTPS 204)", getString(R.string.polish_040), "Streaming bitrate guide", "Data consumption calculator"}, (d, which) -> {
                    if (which == 0) showConnectionCheck();
                    else if (which == 1) showDiagnostics();
                    else if (which == 2) showStreamingGuide();
                    else showDataCalculator();
                })
                .setNegativeButton(getString(R.string.polish_053), null)
                .show();
    }

    private int toolColumns() {
        int pagePadding = getResources().getDimensionPixelSize(R.dimen.page_padding);
        int containerPx = Math.min(getResources().getDisplayMetrics().widthPixels, dp(640));
        float contentWidthDp = (containerPx - 2f * pagePadding) / getResources().getDisplayMetrics().density;
        return UiComponents.toolColumns(contentWidthDp, getResources().getConfiguration().fontScale);
    }

    private void toolGroup(String title, int columns, int[] icons, String[] names, String[] hints, Runnable[] actions) {
        label(page, title, 16, ink, true).setAccessibilityHeading(true);
        gap(page, 8);
        for (int i = 0; i < names.length;) {
            LinearLayout row = equalHeightRow();
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setBaselineAligned(false);
            for (int col = 0; col < columns; col++) {
                if (col > 0) row.addView(new Space(this), new LinearLayout.LayoutParams(dp(8), 1));
                if (i < names.length) {
                    row.addView(toolTile(icons[i], names[i], hints[i], actions[i]), new LinearLayout.LayoutParams(0, -2, 1));
                    i++;
                } else {
                    row.addView(new Space(this), new LinearLayout.LayoutParams(0, 1, 1));
                }
            }
            page.addView(row, new LinearLayout.LayoutParams(-1, -2));
            if (i < names.length) gap(page, 8);
        }
    }

    private LinearLayout toolTile(int iconRes, String title, String hint, Runnable callback) {
        LinearLayout tile = column();
        tile.setMinimumHeight(dp(136));
        tile.setPadding(dp(14), dp(14), dp(14), dp(14));
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(surface);
        shape.setCornerRadius(getResources().getDimension(R.dimen.control_radius));
        shape.setStroke(dp(1), hairline);
        tile.setBackground(new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(hairline), shape, null));
        tile.setClickable(true);
        tile.setFocusable(true);
        tile.setOnClickListener(ignored -> callback.run());

        ImageView icon = new ImageView(this);
        icon.setImageResource(iconRes);
        icon.setImageTintList(android.content.res.ColorStateList.valueOf(accent));
        icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        tile.addView(icon, new LinearLayout.LayoutParams(dp(24), dp(24)));

        gap(tile, 12);
        label(tile, title, 15, ink, true);
        gap(tile, 4);
        label(tile, hint, 13, muted, false);
        return tile;
    }

    private void buildUsage() {
        LinearLayout usage = card();
        label(usage, getString(R.string.usage_title), 20, ink, true).setAccessibilityHeading(true);
        label(usage, "Android-reported totals may be delayed or combine SIMs. Not exact carrier-billed 4G/5G usage.", 14, muted, false);
        if (!Usage.allowed(this)) {
            gap(usage, 12); label(usage, "Usage Access is off. Monitoring remains available; no usage amount is inferred.", 16, muted, false);
            gap(usage, 8);
            button(usage, getString(R.string.usage_enable_access), false, () -> systemSettings(Settings.ACTION_USAGE_ACCESS_SETTINGS));
            gap(usage, 8);
            button(usage, "Why does 5G Guard use Usage Access?", false, () -> DialogHelper.showWhyThisDialog(
                    this, R.string.help_why_usage_title, R.string.help_why_usage_body, null, null));
            return;
        }
        gap(usage, 6);
        button(usage, "Why Android totals differ from carrier billing", false, () -> DialogHelper.showWhyThisDialog(
                this, R.string.help_why_usage_title, R.string.help_why_usage_body, null, null));
        gap(usage, 10);
        sectionChoices(usage, new String[]{getString(R.string.polish_009), getString(R.string.polish_010), "Wi-Fi"}, usageTransport.ordinal(),
                idx -> { usageTransport = AppUsageRepository.TransportFilter.values()[idx]; render(); });
        gap(usage, 8);
        String[] dateLabels = {getString(R.string.polish_004), getString(R.string.polish_005), getString(R.string.polish_006), "Cycle", getString(R.string.polish_008)};
        sectionChoices(usage, dateLabels, usageDateFilter, idx -> {
            if (idx == 4) { pickCustomUsageRange(); return; }
            usageDateFilter = idx;
            render();
        });
        LinearLayout body = column(); usage.addView(body); label(body, "Loading usage...", 14, muted, false);
        int revision = generation;
        var range = resolveUsageRange();
        long from = range[0], until = range[1];
        String rangeLabel = dateLabels[usageDateFilter];
        io.execute(() -> {
            try {
                var days = Usage.daysInRange(this, from, until);
                var recentDays = Usage.daysInRange(this,
                        java.time.ZonedDateTime.now().toLocalDate().minusDays(13).atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli(),
                        System.currentTimeMillis());
                var totals = Usage.readRange(this, from, until);
                var daily = Usage.read(this, 0, false);
                var monthly = Usage.read(this, GuardService.settings(this).getInt("resetDay", 1), false);
                var appQuery = AppUsageRepository.query(this, from, until);
                var filteredApps = AppUsageRepository.filterAndSort(appQuery.entries(), usageTransport, usageSort, usageShowSystem, usageSearch);
                var appBudgets = AppBudgetStore.list(this);
                var prefs = GuardService.settings(this);
                var planConfig = MobilePlanStore.load(prefs);
                long nowMs = System.currentTimeMillis();
                long dayStartMs = Usage.periodStart(java.time.ZonedDateTime.now(), 0).toInstant().toEpochMilli();
                var todayObs = History.get(this).summary(dayStartMs, nowMs);
                long fallbackEstBytes = (daily.mobile() != null && todayObs.observed() > 0L)
                        ? Math.round(daily.mobile() * (todayObs.durations().getOrDefault("4G", 0L) / (double) todayObs.observed()))
                        : 0L;
                var planProgress = MobilePlanStore.evaluate(planConfig, daily.mobile(), monthly.mobile(), fallbackEstBytes, java.time.LocalDate.now());
                var completedDailyBytes = new java.util.ArrayList<Long>();
                var cumCycleBytes = new java.util.ArrayList<Long>();
                long cum = 0L;
                for (int di = 0; di < recentDays.size(); di++) {
                    Long mb = recentDays.get(di).mobile();
                    if (mb != null) {
                        cum += mb;
                        cumCycleBytes.add(cum);
                        if (di < recentDays.size() - 1) completedDailyBytes.add(mb);
                    }
                }
                long effectiveCycleLimitMb = planConfig.cycleAllowanceMb() > 0 ? planConfig.cycleAllowanceMb() : savedBudgetMb(false);
                int cycleDaysTotal = Math.max(1, planConfig.validityDays());
                int elapsedDays = Math.max(1, cycleDaysTotal - (int) planProgress.remainingDays());
                var forecast = DataForecastEngine.compute(completedDailyBytes, monthly.mobile() == null ? 0L : monthly.mobile(),
                        effectiveCycleLimitMb, elapsedDays, cycleDaysTotal);
                var insights = prefs.getBoolean(GuardPrefs.KEY_USAGE_INSIGHTS, true)
                        ? UsageInsightsEngine.evaluate(completedDailyBytes, daily.mobile(), daily.wifi(), filteredApps, usageTransport, forecast)
                        : java.util.List.<UsageInsightsEngine.Insight>of();
                runOnUiThread(() -> {
                    if (revision != generation || isDestroyed()) return;
                    body.removeAllViews(); gap(body, 12);
                    long combinedTotal = (totals.mobile() != null ? totals.mobile() : 0L) + (totals.wifi() != null ? totals.wifi() : 0L);
                    boolean wifiZero = totals.wifi() != null && totals.wifi() == 0L;
                    if (!wifiZero) {
                        String combinedValue = totals.mobile() == null && totals.wifi() == null ? "Unavailable"
                                : (totals.mobile() == null || totals.wifi() == null ? bytes(combinedTotal) + " (partial)" : bytes(combinedTotal));
                        body.addView(statTile(getString(R.string.polish_009), combinedValue)); gap(body, 8);
                    }
                    body.addView(statTile(getString(R.string.polish_010), totals.mobile() == null ? "Unavailable" : bytes(totals.mobile()))); gap(body, 8);
                    body.addView(statTile("Wi-Fi", totals.wifi() == null ? "Unavailable" : bytes(totals.wifi()))); gap(body, 12);
                    addUsageChart(body, days);

                    gap(body, 16);
                    label(body, getString(R.string.usage_top_apps), 20, ink, true).setAccessibilityHeading(true);
                    label(body, "Per-app Android usage estimates (shared system apps are grouped together). Last updated: "
                            + DateFormat.getTimeInstance(DateFormat.SHORT).format(new Date(appQuery.queriedAtWall())), 13, muted, false);
                    gap(body, 8);
                    EditText searchBox = new EditText(this);
                    searchBox.setHint("Search apps or packages");
                    searchBox.setText(usageSearch);
                    searchBox.setTextColor(ink);
                    searchBox.setHintTextColor(muted);
                    searchBox.setSingleLine(true);
                    searchBox.setMinHeight(dp(48));
                    body.addView(searchBox);
                    LinearLayout filterRow = equalHeightRow();
                    filterRow.setOrientation(LinearLayout.HORIZONTAL);
                    Button applySearch = action("Search", false, () -> {
                        usageSearch = searchBox.getText().toString();
                        render();
                    });
                    filterRow.addView(applySearch, new LinearLayout.LayoutParams(0, -2, 1));
                    filterRow.addView(new Space(this), new LinearLayout.LayoutParams(dp(8), 1));
                    Button sortBtn = action("Sort: " + usageSort.name().toLowerCase(java.util.Locale.ROOT), false, () -> {
                        String[] sortNames = {getString(R.string.polish_034), getString(R.string.polish_035), "Alphabetical", getString(R.string.polish_037)};
                        UiComponents.dialogBuilder(this).setTitle(getString(R.string.polish_033)).setItems(sortNames, (d, w) -> {
                            usageSort = AppUsageRepository.SortOrder.values()[w];
                            render();
                        }).show();
                    });
                    filterRow.addView(sortBtn, new LinearLayout.LayoutParams(0, -2, 1));
                    body.addView(filterRow);
                    gap(body, 6);
                    Button sysBtn = button(body, usageShowSystem ? "Hide system apps" : "Show system apps", false, () -> {
                        usageShowSystem = !usageShowSystem;
                        render();
                    });
                    sysBtn.setMinHeight(dp(48));
                    gap(body, 8);
                    long measuredSum = 0L;
                    for (var app : filteredApps) measuredSum += app.totalFor(usageTransport);
                    if (!appQuery.isAvailableFor(usageTransport)) {
                        label(body, "Usage statistics are unavailable for " + usageTransport.name().toLowerCase(java.util.Locale.ROOT) + " on this device or time range.", 14, muted, false);
                    } else if (filteredApps.isEmpty()) {
                        label(body, "No application usage found for this filter.", 14, muted, false);
                    } else {
                        String denomLabel = usageSearch.trim().isEmpty()
                                ? (usageShowSystem ? "all listed UIDs" : "listed user apps")
                                : "matching apps";
                        var topApp = AppUsageRepository.topConsumer(filteredApps, usageTransport);
                        double topPct = AppUsageRepository.sharePercent(topApp.totalFor(usageTransport), measuredSum);
                        label(body, "Listed subtotal (" + denomLabel + "): " + bytes(measuredSum), 13, muted, false);
                        label(body, "Top consumer: " + topApp.label() + " (" + bytes(topApp.totalFor(usageTransport))
                                + ", " + String.format(java.util.Locale.getDefault(), "%.1f%%", topPct) + " of " + denomLabel + ")", 14, accent, true);
                        gap(body, 6);
                        int maxApps = Math.min(40, filteredApps.size());
                        for (int i = 0; i < maxApps; i++) {
                            if (i > 0) divider(body);
                            var app = filteredApps.get(i);
                            long used = app.totalFor(usageTransport);
                            double sharePct = AppUsageRepository.sharePercent(used, measuredSum);
                            String sub = bytes(used) + " (" + String.format(java.util.Locale.getDefault(), "%.1f%%", sharePct) + " of listed)";
                            var pm = getPackageManager();
                            for (var b : appBudgets) {
                                if (b.uid() == app.uid() && (b.dailyMb() > 0 || b.monthlyMb() > 0)
                                        && AppBudgetStore.matchesCurrentUidIdentity(pm, b)) {
                                    sub += " - Budget active";
                                    break;
                                }
                            }
                            settingsRow(body, app.label(), sub, () -> showAppUsageDetails(app, appQuery.foregroundBreakdownSupported()));
                            if (measuredSum > 0 && used > 0) {
                                int barColor = app.systemApp() ? chartColor(5) : chartColor(0);
                                var barSlices = java.util.List.of(new Charts.Slice(app.label(), used, barColor));
                                long rest = Math.max(0L, measuredSum - used);
                                var fullSlices = rest > 0
                                        ? java.util.List.of(new Charts.Slice(app.label(), used, barColor), new Charts.Slice("Rest", rest, hairline))
                                        : barSlices;
                                View bar = Charts.proportionalBar(this, fullSlices, hairline,
                                        app.label() + " " + Math.round(sharePct) + "%", dp(5));
                                body.addView(bar);
                            }
                        }
                        if (filteredApps.size() > maxApps) {
                            label(body, "Showing top " + maxApps + " of " + filteredApps.size() + " UIDs. Use search or CSV export for full list.", 13, muted, false);
                        }
                    }
                    gap(body, 10);
                    button(body, "Export app usage CSV", false, () -> {
                        pendingAppUsageCsv = AppUsageRepository.exportCsv(filteredApps, usageTransport, rangeLabel, appQuery.foregroundBreakdownSupported());
                        startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT)
                                .addCategory(Intent.CATEGORY_OPENABLE)
                                .setType("text/csv")
                                .putExtra(Intent.EXTRA_TITLE, "5g-guard-app-usage.csv"), EXPORT_APP_USAGE);
                    });

                    gap(body, 16); label(body, getString(R.string.plan_title), 20, ink, true);
                    if (planConfig.type() == MobilePlanStore.PlanType.NONE) {
                        label(body, getString(R.string.empty_plan_title) + " - " + getString(R.string.empty_plan_body), 13, muted, false);
                    } else {
                        String pLabel = (planConfig.planName().isBlank() ? planConfig.type().label : planConfig.planName())
                                + " - Renewal " + planProgress.renewalDate() + " (" + planProgress.remainingDays() + " d left)";
                        label(body, pLabel, 14, ink, true);
                        if (planProgress.estimatedRemainingDailyBytes() != null) {
                            label(body, "Est. daily remaining: " + bytes(planProgress.estimatedRemainingDailyBytes()), 13, muted, false);
                        }
                        if (planProgress.estimatedRemainingCycleBytes() != null) {
                            label(body, "Est. cycle remaining: " + bytes(planProgress.estimatedRemainingCycleBytes()), 13, muted, false);
                        }
                        if (planProgress.estimatedFallbackBytes() > 0L) {
                            label(body, "Est. 4G fallback share today: " + bytes(planProgress.estimatedFallbackBytes()) + " (ratio estimate)", 12, muted, false);
                        }
                    }
                    gap(body, 6);
                    button(body, planConfig.type() == MobilePlanStore.PlanType.NONE ? "Configure mobile plan" : "Edit mobile plan", false,
                            () -> NetworkDialogs.showMobilePlanDialog(this, currentPalette, this::render));
                    gap(body, 14);
                    label(body, "Usage forecast & insights (estimates only)", 18, ink, true);
                    if (!forecast.sufficientHistory()) {
                        label(body, forecast.note(), 13, muted, false);
                    } else {
                        long obsCycle = cumCycleBytes.isEmpty() ? 0L : cumCycleBytes.get(cumCycleBytes.size() - 1);
                        String fcLine = "Observed so far: " + bytes(obsCycle)
                                + " | Projected (" + cycleDaysTotal + "-day cycle): " + bytes(forecast.estimatedCycleTotalBytes())
                                + " | Daily avg: " + bytes(Math.round(forecast.dailyAverageBytes())) + "/day";
                        if (forecast.limitBytes() > 0) {
                            fcLine += " | Configured limit: " + bytes(forecast.limitBytes())
                                    + " (suggested pace: " + bytes(forecast.suggestedDailyBytes()) + "/day)";
                        }
                        label(body, fcLine, 13, forecast.likelyToExceed() ? accent : muted, forecast.likelyToExceed());
                        gap(body, 6);
                        body.addView(Charts.forecastChart(this, cumCycleBytes, forecast.estimatedCycleTotalBytes(),
                                forecast.limitBytes(), cycleDaysTotal, chartColor(1), chartColor(0), accent, hairline,
                                "Usage forecast chart", dp(96)));
                    }
                    for (var ins : insights) {
                        gap(body, 6);
                        label(body, ins.title() + ": " + ins.detail(), 13, muted, false);
                    }
                    gap(body, 16); label(body, "Budgets - reminders only", 20, ink, true);
                    budgetProgress(body, "Daily", daily.mobile(), savedBudgetMb(true));
                    budgetProgress(body, "Monthly", monthly.mobile(), savedBudgetMb(false));
                    button(body, "Edit overall budgets", false, this::budget);
                    button(body, "Android data limit", false, () -> systemSettings(Settings.ACTION_DATA_USAGE_SETTINGS, Settings.ACTION_WIRELESS_SETTINGS));
                    restoreLoadedScroll();
                });
            } catch (RuntimeException error) { showLoadError(body, revision, "Usage is unavailable. Check Usage Access and try again."); }
        });
    }

    private long[] resolveUsageRange() {
        var now = java.time.ZonedDateTime.now();
        long until = now.toInstant().toEpochMilli();
        if (usageDateFilter == 1) {
            var yStart = now.toLocalDate().minusDays(1).atStartOfDay(now.getZone());
            var yEnd = now.toLocalDate().atStartOfDay(now.getZone());
            return new long[]{yStart.toInstant().toEpochMilli(), yEnd.toInstant().toEpochMilli()};
        }
        if (usageDateFilter == 2) {
            return new long[]{now.toLocalDate().minusDays(6).atStartOfDay(now.getZone()).toInstant().toEpochMilli(), until};
        }
        if (usageDateFilter == 3) {
            return new long[]{Usage.periodStart(now, GuardService.settings(this).getInt("resetDay", 1)).toInstant().toEpochMilli(), until};
        }
        if (usageDateFilter == 4 && customUsageFrom > 0 && customUsageUntil > customUsageFrom) {
            return new long[]{customUsageFrom, customUsageUntil};
        }
        return new long[]{Usage.periodStart(now, 0).toInstant().toEpochMilli(), until};
    }

    private void pickCustomUsageRange() {
        var cal = java.util.Calendar.getInstance();
        new DatePickerDialog(pickerContext(), (v, y, m, d) -> {
            var start = java.time.LocalDate.of(y, m + 1, d).atStartOfDay(java.time.ZoneId.systemDefault());
            if (start.toInstant().toEpochMilli() > System.currentTimeMillis()) {
                Toast.makeText(this, "Start date cannot be in the future.", Toast.LENGTH_SHORT).show();
                return;
            }
            new DatePickerDialog(pickerContext(), (v2, y2, m2, d2) -> {
                var end = java.time.LocalDate.of(y2, m2 + 1, d2).plusDays(1).atStartOfDay(java.time.ZoneId.systemDefault());
                if (end.isAfter(start)) {
                    customUsageFrom = start.toInstant().toEpochMilli();
                    customUsageUntil = Math.min(System.currentTimeMillis(), end.toInstant().toEpochMilli());
                    usageDateFilter = 4;
                    render();
                } else {
                    Toast.makeText(this, "End date must be on or after start date.", Toast.LENGTH_SHORT).show();
                }
            }, cal.get(java.util.Calendar.YEAR), cal.get(java.util.Calendar.MONTH), cal.get(java.util.Calendar.DAY_OF_MONTH)).show();
        }, cal.get(java.util.Calendar.YEAR), cal.get(java.util.Calendar.MONTH), cal.get(java.util.Calendar.DAY_OF_MONTH)).show();
    }

    private void showAppUsageDetails(AppUsageRepository.AppEntry app, boolean fgSupported) {
        ScrollView scroll = new ScrollView(this);
        LinearLayout details = column();
        details.setPadding(dp(20), dp(12), dp(20), dp(12));
        scroll.addView(details);
        label(details, bytes(app.combinedTotal()), 28, ink, true);
        label(details, getString(R.string.polish_009), 14, muted, false);
        gap(details, 12);
        label(details, "Mobile: " + bytes(app.mobileTotal()), 18, ink, true);
        label(details, "Wi-Fi: " + bytes(app.wifiTotal()), 18, ink, true);
        gap(details, 8);
        details.addView(Charts.proportionalBar(this, java.util.List.of(
                new Charts.Slice("Mobile", app.mobileTotal(), chartColor(0)),
                new Charts.Slice("Wi-Fi", app.wifiTotal(), chartColor(1))), hairline,
                "Mobile " + bytes(app.mobileTotal()) + ", Wi-Fi " + bytes(app.wifiTotal()), dp(18)));
        gap(details, 12);
        LinearLayout advanced = column();
        advanced.setVisibility(View.GONE);
        label(advanced, "Package: " + app.packageName(), 14, ink, false);
        label(advanced, "UID: " + app.uid() + (app.sharedUid() ? " (shared UID)" : ""), 14, ink, false);
        gap(advanced, 8);
        label(advanced, "Mobile Rx: " + bytes(app.mobileRx()) + "\nMobile Tx: " + bytes(app.mobileTx()), 14, ink, false);
        label(advanced, "Wi-Fi Rx: " + bytes(app.wifiRx()) + "\nWi-Fi Tx: " + bytes(app.wifiTx()), 14, ink, false);
        label(advanced, fgSupported
                ? "Mobile FG: " + bytes(app.mobileFg()) + " | Mobile BG: " + bytes(app.mobileBg())
                + "\nWi-Fi FG: " + bytes(app.wifiFg()) + " | Wi-Fi BG: " + bytes(app.wifiBg())
                + "\nCombined FG: " + bytes(app.foregroundBytes()) + " | Combined BG: " + bytes(app.backgroundBytes())
                : "Foreground/background unavailable for this device or range", 14, muted, false);
        Button more = button(details, "Technical details", false, () -> {});
        more.setOnClickListener(v -> {
            boolean expanded = advanced.getVisibility() != View.VISIBLE;
            advanced.setVisibility(expanded ? View.VISIBLE : View.GONE);
            more.setText(expanded ? "Hide technical details" : "Technical details");
        });
        details.addView(advanced);
        var existing = AppBudgetStore.find(this, app.uid());
        if (existing != null) {
            label(details, "Daily limit: " + existing.dailyMb() + " MB\nMonthly limit: " + existing.monthlyMb() + " MB", 14, ink, true);
            label(details, "Limits apply to mobile data. Alerts use the daily or billing-cycle period.", 13, muted, false);
        }
        var builder = UiComponents.dialogBuilder(this, currentPalette)
                .setTitle(app.label())
                .setView(scroll)
                .setPositiveButton(getString(R.string.polish_058), (d, w) -> editAppBudget(app, existing))
                .setNegativeButton(getString(R.string.polish_053), null);
        if (app.packageName() != null && !"android".equals(app.packageName())) {
            builder.setNeutralButton(getString(R.string.polish_059), (d, w) -> {
                try {
                    startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                            .setData(android.net.Uri.parse("package:" + app.packageName())));
                } catch (ActivityNotFoundException | SecurityException ignored) {
                    Toast.makeText(this, "App settings unavailable.", Toast.LENGTH_SHORT).show();
                }
            });
        }
        UiComponents.showThemed(builder, currentPalette);
    }

    private void editAppBudget(AppUsageRepository.AppEntry app, AppBudgetStore.AppBudget existing) {
        ScrollView formScroll = new ScrollView(this);
        LinearLayout form = column();
        form.setPadding(dp(20), dp(12), dp(20), dp(4));
        formScroll.addView(form);
        label(form, getString(R.string.polish_063), 14, muted, false);
        EditText dailyInput = new EditText(this);
        dailyInput.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        dailyInput.setHint(getString(R.string.polish_062));
        if (existing != null && existing.dailyMb() > 0) dailyInput.setText(String.format(java.util.Locale.US, "%d", existing.dailyMb()));
        form.addView(dailyInput);
        gap(form, 8);
        label(form, getString(R.string.polish_064), 14, muted, false);
        EditText monthlyInput = new EditText(this);
        monthlyInput.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        monthlyInput.setHint(getString(R.string.polish_062));
        if (existing != null && existing.monthlyMb() > 0) monthlyInput.setText(String.format(java.util.Locale.US, "%d", existing.monthlyMb()));
        form.addView(monthlyInput);
        AlertDialog appDialog = UiComponents.showThemed(UiComponents.dialogBuilder(this, currentPalette)
                .setTitle("Mobile budget for " + app.label())
                .setView(formScroll)
                .setPositiveButton(getString(R.string.polish_055), null)
                .setNeutralButton(getString(R.string.polish_056), (d, w) -> {
                    AppBudgetStore.remove(this, app.uid());
                    render();
                })
                .setNegativeButton(getString(R.string.polish_054), null), currentPalette);
        appDialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
            try {
                long daily = parseOptionalBudget(dailyInput);
                long monthly = parseOptionalBudget(monthlyInput);
                AppBudgetStore.save(this, new AppBudgetStore.AppBudget(
                        app.uid(), app.label(), app.packageName(), app.sharedUid(), daily, monthly, 80));
                if (GuardService.running) send(GuardService.REFRESH_BUDGET, 0);
                appDialog.dismiss();
                render();
            } catch (NumberFormatException ignored) { /* Keep validation visible. */ }
        });
    }

    private static long parseLongOrZero(String text) {
        try { return Math.max(0L, Long.parseLong(text.trim())); }
        catch (NumberFormatException ignored) { return 0L; }
    }

    private long savedBudgetMb(boolean daily) {
        var prefs = GuardService.settings(this);
        long legacy = prefs.getBoolean("budgetDaily", true) == daily ? prefs.getLong("budgetMb", 0) : 0;
        return prefs.getLong(daily ? "budgetDailyMb" : "budgetMonthlyMb", legacy);
    }

    private void budgetProgress(LinearLayout parent, String title, Long used, long limitMb) {
        gap(parent, 12);
        long usedVal = used == null ? -1L : used;
        double percent = used == null || limitMb == 0 ? 0 : used * 100.0 / (limitMb * 1000000.0);
        String statusText = Charts.formatBudgetStatus(usedVal, limitMb);
        label(parent, title + " - " + statusText, 16, ink, false);
        if (limitMb > 0 && used != null) {
            int semColor = percent >= 100.0 ? 0xFFAD351C : percent >= 80.0 ? 0xFFB36B00 : 0xFF2B7A78;
            ProgressBar bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
            bar.setProgress((int) Math.min(100, percent));
            bar.setProgressTintList(android.content.res.ColorStateList.valueOf(semColor));
            bar.setContentDescription(title + " budget " + statusText);
            parent.addView(bar, new LinearLayout.LayoutParams(-1, dp(12)));
        }
    }

    private static final int[] CHART_COLORS = {0xffad351c, 0xff2b7a78, 0xffb36b00, 0xff2768b2, 0xff8c2f5b, 0xff6e6a61};

    private void addDurationChart(LinearLayout parent, java.util.Map<String, Long> durations) {
        long total = 0;
        for (long value : durations.values()) total += value;
        if (total == 0) { label(parent, "Not enough observations to draw a chart.", 16, muted, false); return; }
        LinearLayout stack = new LinearLayout(this);
        StringBuilder description = new StringBuilder("Observed connection time. ");
        int index = 0;
        for (String name : ActivityData.CONNECTIONS) {
            long value = durations.getOrDefault(name, 0L);
            if (value > 0) {
                View segment = new View(this); segment.setBackgroundColor(chartColor(index));
                stack.addView(segment, new LinearLayout.LayoutParams(0, -1, (float)(value / (double)total)));
                description.append(name).append(": ").append(duration(value)).append(". ");
            }
            index++;
        }
        stack.setContentDescription(description.toString()); stack.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        parent.addView(stack, new LinearLayout.LayoutParams(-1, dp(24))); gap(parent, 12);
        index = 0;
        for (String name : ActivityData.CONNECTIONS) {
            long value = durations.getOrDefault(name, 0L);
            if (value > 0) {
                TextView legend = label(parent, name + " \u00b7 " + duration(value), 14, muted, false);
                GradientDrawable dot = new GradientDrawable();
                dot.setShape(GradientDrawable.OVAL);
                dot.setColor(chartColor(index));
                dot.setSize(dp(10), dp(10));
                legend.setCompoundDrawablesRelativeWithIntrinsicBounds(dot, null, null, null);
                legend.setCompoundDrawablePadding(dp(8));
            }
            index++;
        }
        LinearLayout text = column(); text.setVisibility(View.GONE);
        for (String name : ActivityData.CONNECTIONS) label(text, name + ": " + duration(durations.getOrDefault(name, 0L)), 14, ink, false);
        Button toggle = button(parent, getString(R.string.polish_025), false, () -> {});
        toggle.setOnClickListener(v -> { boolean open = text.getVisibility() != View.VISIBLE; text.setVisibility(open ? View.VISIBLE : View.GONE); toggle.setText(open ? getString(R.string.polish_026) : getString(R.string.polish_025)); });
        parent.addView(text);
    }

    private int chartColor(int index) {
        boolean dark = currentPalette != null ? currentPalette.dark : getResources().getConfiguration().isNightModeActive();
        return Charts.semanticColor(index, dark);
    }

    private void addUsageChart(LinearLayout parent, java.util.List<Usage.DayReading> days) {
        if (days.isEmpty()) { label(parent, "No historical usage bins are available.", 14, muted, false); return; }
        if (days.size() == 1) {
            var day = days.get(0);
            label(parent, getString(R.string.polish_031), 16, ink, true);
            label(parent, "Mobile: " + (day.mobile() == null ? "Unavailable" : bytes(day.mobile())), 16, ink, true);
            label(parent, "Wi-Fi: " + (day.wifi() == null ? "Unavailable" : bytes(day.wifi())), 16, ink, true);
            if (day.mobile() != null && day.wifi() != null) {
                gap(parent, 8);
                parent.addView(Charts.proportionalBar(this, java.util.List.of(
                        new Charts.Slice(getString(R.string.polish_010), day.mobile(), chartColor(0)),
                        new Charts.Slice("Wi-Fi", day.wifi(), chartColor(1))), hairline,
                        "Mobile " + bytes(day.mobile()) + ", Wi-Fi " + bytes(day.wifi()), dp(18)));
            }
            label(parent, getString(R.string.polish_032), 13, muted, false);
            return;
        }
        label(parent, "Daily usage \u00b7 tap a bar for details", 16, ink, true);
        label(parent, "Mobile \u00b7 solid     Wi-Fi \u00b7 outlined     - \u00b7 unavailable", 14, muted, false);
        long max = 0;
        for (var day : days) { if (day.mobile() != null) max = Math.max(max, day.mobile()); if (day.wifi() != null) max = Math.max(max, day.wifi()); }
        HorizontalScrollView scroller = new HorizontalScrollView(this);
        LinearLayout plot = new LinearLayout(this); plot.setGravity(Gravity.BOTTOM);
        LinearLayout details = column(); details.setVisibility(View.GONE);
        for (var day : days) {
            String date = DateFormat.getDateInstance(DateFormat.SHORT).format(new Date(day.from()));
            LinearLayout bucket = column(); bucket.setGravity(Gravity.CENTER_HORIZONTAL); bucket.setPadding(dp(4), dp(8), dp(4), dp(8));
            LinearLayout pair = new LinearLayout(this); pair.setGravity(Gravity.BOTTOM); pair.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            Long[] amounts = {day.mobile(), day.wifi()};
            for (int i = 0; i < 2; i++) {
                Long amount = amounts[i]; String transport = i == 0 ? getString(R.string.polish_010) : "Wi-Fi";
                FrameLayout track = new FrameLayout(this);
                if (amount == null) {
                    TextView missing = new TextView(this);
                    missing.setText("-");
                    missing.setTextSize(12);
                    missing.setTextColor(muted);
                    missing.setGravity(Gravity.CENTER);
                    track.addView(missing, new FrameLayout.LayoutParams(-1, dp(20), Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL));
                } else {
                    int height = max == 0 || amount == 0 ? dp(2) : Math.max(dp(4), (int)(dp(120) * amount / (double)max));
                    View bar = new View(this);
                    GradientDrawable shape = new GradientDrawable(); shape.setCornerRadius(dp(8));
                    shape.setColor(i == 0 ? accent : surface); if (i == 1) shape.setStroke(dp(2), accent);
                    bar.setBackground(shape); track.addView(bar, new FrameLayout.LayoutParams(dp(14), height, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL));
                }
                track.setContentDescription(date + ", " + transport + ": " + (amount == null ? "Unavailable" : bytes(amount)) + " reported by Android");
                track.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);

                pair.addView(track, new LinearLayout.LayoutParams(dp(20), dp(132)));
            }
            bucket.setMinimumHeight(getResources().getDimensionPixelSize(R.dimen.minimum_touch_target)); bucket.setFocusable(true); bucket.setClickable(true);
            String amountsText = "Mobile: " + (day.mobile() == null ? "Unavailable" : bytes(day.mobile())) + "\nWi-Fi: " + (day.wifi() == null ? "Unavailable" : bytes(day.wifi()));
            bucket.setContentDescription(date + ", " + amountsText + " reported by Android");
            bucket.setOnClickListener(v -> UiComponents.dialogBuilder(this).setTitle(date).setMessage(amountsText + "\nReported by Android").setPositiveButton(getString(R.string.polish_052), null).show());
            bucket.addView(pair);
            TextView dateLabel = label(bucket, new java.text.SimpleDateFormat("d MMM", java.util.Locale.getDefault()).format(new Date(day.from())), 12, muted, false); dateLabel.setGravity(Gravity.CENTER); dateLabel.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            plot.addView(bucket, new LinearLayout.LayoutParams(dp(56), -2));
            label(details, date + " \u00b7 Mobile: " + (day.mobile() == null ? "Unavailable" : bytes(day.mobile())) + " \u00b7 Wi-Fi: " + (day.wifi() == null ? "Unavailable" : bytes(day.wifi())), 14, ink, false);
        }
        scroller.addView(plot); parent.addView(scroller, new LinearLayout.LayoutParams(-1, -2));
        Button toggle = button(parent, getString(R.string.polish_025), false, () -> {});
        toggle.setOnClickListener(v -> { boolean open = details.getVisibility() != View.VISIBLE; details.setVisibility(open ? View.VISIBLE : View.GONE); toggle.setText(open ? getString(R.string.polish_026) : getString(R.string.polish_025)); });
        parent.addView(details);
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
        UiComponents.dialogBuilder(this).setTitle("Data usage")
                .setItems(new String[]{getString(R.string.polish_004), getString(R.string.polish_007), "Set data budget", "Open Android data limit settings"}, (d, item) -> {
                    switch (item) {
                        case 0 -> showUsage(0);
                        case 1 -> showUsage(GuardService.settings(this).getInt("resetDay", 1));
                        case 2 -> budget();
                        case 3 -> systemSettings(Settings.ACTION_DATA_USAGE_SETTINGS, Settings.ACTION_WIRELESS_SETTINGS);
                    }
                }).setNegativeButton(getString(R.string.polish_053), null).show();
    }

    private void showUsage(int resetDay) {
        if (!Usage.allowed(this)) {
            UiComponents.dialogBuilder(this).setTitle("Usage access")
                    .setMessage("Allow Usage Access to read Android’s mobile and Wi-Fi totals. The figures stay on this device. Return here to refresh.")
                    .setPositiveButton("Open Usage Access", (d, w) -> systemSettings(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                    .setNegativeButton(getString(R.string.polish_054), null).show();
            return;
        }
        AlertDialog dialog = UiComponents.dialogBuilder(this).setTitle(resetDay == 0 ? getString(R.string.polish_004) : getString(R.string.polish_007))
                .setMessage("Reading totals…").setPositiveButton(getString(R.string.polish_052), null).show();
        io.execute(() -> {
            var reading = Usage.read(this, resetDay, true);
            GuardService.settings(this).edit().putLong("lastUsageRefresh", System.currentTimeMillis()).apply();
            var prefs = GuardService.settings(this);
            long legacy = prefs.getLong("budgetMb", 0);
            boolean legacyDaily = prefs.getBoolean("budgetDaily", true);
            long mb = prefs.getLong(resetDay == 0 ? "budgetDailyMb" : "budgetMonthlyMb",
                    legacyDaily == (resetDay == 0) ? legacy : 0);
            boolean applies = mb > 0;
            String progress = applies && mb > 0 && reading.mobile() != null ?
                    "\nBudget: " + Math.round(reading.mobile() * 100.0 / (mb * 1000000L)) + "% of " + mb + " MB" : "";
            String range = DateFormat.getDateTimeInstance().format(new Date(reading.from()));
            String refreshed = DateFormat.getTimeInstance().format(new Date(reading.until()));
            runOnUiThread(() -> {
                if (dialog.isShowing() && !isDestroyed()) dialog.setMessage("Android-reported mobile total (may aggregate SIMs): " + bytes(reading.mobile())
                        + "\nAndroid-reported Wi-Fi total: " + bytes(reading.wifi()) + progress
                        + "\n\nSince " + range + "\nChecked at " + refreshed
                        + "\nAndroid totals may arrive with a delay and are not exact carrier-billed 4G/5G usage.");
            });
        });
    }

    private String bytes(Long value) {
        if (value == null) return "Unavailable";
        return android.text.format.Formatter.formatFileSize(this, value);
    }

    private void budget() {
        var prefs = GuardService.settings(this);
        ScrollView scroll = new ScrollView(this);
        LinearLayout form = column();
        form.setPadding(dp(20), dp(10), dp(20), dp(4));
        scroll.addView(form);
        label(form, getString(R.string.polish_065), 14, muted, false);
        EditText daily = new EditText(this);
        daily.setHint(getString(R.string.polish_062));
        daily.setSingleLine(false);
        daily.setContentDescription(getString(R.string.polish_065));
        daily.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        long legacy = prefs.getLong("budgetMb", 0);
        boolean legacyDaily = prefs.getBoolean("budgetDaily", true);
        long dailyValue = prefs.getLong("budgetDailyMb", legacyDaily ? legacy : 0);
        if (dailyValue > 0) daily.setText(String.format(java.util.Locale.getDefault(), "%d", dailyValue));
        form.addView(daily);
        label(form, getString(R.string.polish_066), 14, muted, false);
        EditText monthly = new EditText(this);
        monthly.setHint(getString(R.string.polish_062));
        monthly.setSingleLine(false);
        monthly.setContentDescription(getString(R.string.polish_066));
        monthly.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        long monthlyValue = prefs.getLong("budgetMonthlyMb", legacyDaily ? 0 : legacy);
        if (monthlyValue > 0) monthly.setText(String.format(java.util.Locale.getDefault(), "%d", monthlyValue));
        form.addView(monthly);
        label(form, getString(R.string.polish_067), 14, muted, false);
        EditText day = new EditText(this);
        day.setHint("1 - 31");
        day.setSingleLine(false);
        day.setContentDescription(getString(R.string.polish_067));
        day.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        day.setText(String.format(java.util.Locale.getDefault(), "%d", prefs.getInt("resetDay", 1)));
        form.addView(day);
        label(form, "80% and 100% reminders are checked every 15 minutes while monitoring is on and Usage Access is enabled. Budgets warn only; Android controls hard limits. Totals can be delayed and may combine SIMs.", 14, muted, false);
        AlertDialog dialog = UiComponents.showThemed(UiComponents.dialogBuilder(this, currentPalette)
                .setTitle(getString(R.string.polish_060)).setView(scroll)
                .setPositiveButton(getString(R.string.polish_055), null).setNegativeButton(getString(R.string.polish_054), null)
                .setNeutralButton(getString(R.string.polish_056), (d, w) -> removeBudgets(prefs)), currentPalette);
        dialog.setOnDismissListener(ignored -> render());
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
            try {
                if (daily.getText().toString().trim().isEmpty()
                        && monthly.getText().toString().trim().isEmpty()) {
                    removeBudgets(prefs);
                    dialog.dismiss();
                    Toast.makeText(this, "Budgets removed.", Toast.LENGTH_SHORT).show();
                    return;
                }
                long dailyLimit = parseOptionalBudget(daily);
                long monthlyLimit = parseOptionalBudget(monthly);
                int reset = Integer.parseInt(day.getText().toString());
                if (reset < 1 || reset > 31) { day.setError("Enter 1 to 31"); return; }
                prefs.edit().putLong("budgetDailyMb", dailyLimit).putLong("budgetMonthlyMb", monthlyLimit)
                        .putInt("resetDay", reset).remove("budgetMb").remove("budgetDaily").apply();
                if (GuardService.running) send(GuardService.REFRESH_BUDGET, 0);
                dialog.dismiss();
            } catch (NumberFormatException error) {
                Toast.makeText(this, "Enter a valid budget and reset day.", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void removeBudgets(SharedPreferences prefs) {
        prefs.edit().remove("budgetMb").remove("budgetDaily").remove("budgetDailyMb")
                .remove("budgetMonthlyMb").remove("budgetDailyCycle").remove("budgetDailyLevel")
                .remove("budgetMonthlyCycle").remove("budgetMonthlyLevel").apply();
        if (GuardService.running) send(GuardService.REFRESH_BUDGET, 0);
    }

    private long parseOptionalBudget(EditText field) {
        String value = field.getText().toString().trim();
        if (value.isEmpty()) return 0;
        long limit;
        try { limit = Long.parseLong(value); }
        catch (NumberFormatException error) {
            field.setError("Enter a whole number up to 100,000,000 MB");
            throw error;
        }
        if (limit < 0 || limit > 100000000) {
            field.setError("Enter 1 to 100,000,000 MB, or leave blank");
            throw new NumberFormatException();
        }
        return limit;
    }

    private void pinHomeWidget() {
        var manager = android.appwidget.AppWidgetManager.getInstance(this);
        var provider = new ComponentName(this, GuardWidgetProvider.class);
        if (manager != null && manager.isRequestPinAppWidgetSupported()) {
            manager.requestPinAppWidget(provider, null, null);
        } else {
            UiComponents.dialogBuilder(this).setTitle("Add home-screen widget")
                    .setMessage("Long-press an empty space on your home screen, open Widgets, and add 5G Guard.")
                    .setPositiveButton(getString(R.string.polish_052), null).show();
        }
    }

    private void settings() {
        label(page, settingsCategory.isEmpty() ? getString(R.string.nav_settings) : categoryLabel(settingsCategory), 28, ink, true).setAccessibilityHeading(true);
        gap(page, 18);

        var prefs = GuardService.settings(this);
        if (settingsCategory.isEmpty()) {
            LinearLayout searchRow = new LinearLayout(this);
            searchRow.setOrientation(LinearLayout.HORIZONTAL);
            searchRow.setGravity(Gravity.CENTER_VERTICAL);
            EditText searchBox = new EditText(this);
            searchBox.setHint(R.string.settings_search_hint);
            searchBox.setText(settingsSearchQuery);
            searchBox.setTextColor(ink);
            searchBox.setHintTextColor(muted);
            searchBox.setSingleLine(true);
            searchBox.setMinHeight(dp(48));
            searchRow.addView(searchBox, new LinearLayout.LayoutParams(0, -2, 1));
            Button clearBtn = action(getString(R.string.polish_057), false, () -> {
                settingsSearchQuery = "";
                searchBox.setText("");
            });
            clearBtn.setVisibility(settingsSearchQuery.isEmpty() ? View.GONE : View.VISIBLE);
            LinearLayout.LayoutParams clrLp = new LinearLayout.LayoutParams(-2, -2);
            clrLp.setMarginStart(dp(8));
            searchRow.addView(clearBtn, clrLp);
            page.addView(searchRow);
            gap(page, 6);
            LinearLayout searchHost = column();
            page.addView(searchHost);

            int themeMode = prefs.getInt(GuardPrefs.KEY_THEME_MODE, GuardPrefs.THEME_SYSTEM);
            String themeLabel = themeMode == GuardPrefs.THEME_LIGHT ? "Light"
                    : themeMode == GuardPrefs.THEME_DARK ? "Dark" : "Follow system";
            String profileLabel = prefs.getString(GuardPrefs.KEY_ALERT_PROFILE, GuardPrefs.PROFILE_BALANCED);
            int retentionDays = prefs.getInt(GuardPrefs.KEY_RETENTION_DAYS, GuardPrefs.DEFAULT_RETENTION_DAYS);
            String retentionLabel = retentionDays <= 0 ? "Unlimited" : retentionDays + " days";
            String[] summaries = {
                    GuardService.running ? "Monitoring active - permissions, widget, signal history" : "Monitoring stopped - permissions, widget, signal history",
                    "Drop " + prefs.getInt("dropSeconds", 5) + " s - recovery " + prefs.getInt("recoverySeconds", 10) + " s",
                    "Active profile: " + profileLabel,
                    prefs.getBoolean("quiet", false) ? "Quiet hours " + formatTime(prefs.getInt("quietStart", 1320)) + " - " + formatTime(prefs.getInt("quietEnd", 420)) : "Quiet hours off - call and battery pauses",
                    (Usage.allowed(this) ? "Usage Access on" : "Usage Access off") + " - mobile plan, budgets & insights",
                    themeLabel + (prefs.getBoolean(GuardPrefs.KEY_DYNAMIC_COLOR, false) ? " - Dynamic color" : ""),
                    "Retention: " + retentionLabel + " - backup, export, privacy",
                    getString(R.string.cat_help_summary),
                    "Version " + getPackageInfoVersion() + " - release notes, updates and project"
            };
            LinearLayout categories = card();
            for (int i = 0; i < CATEGORY_NAMES.length; i++) {
                final String category = CATEGORY_NAMES[i];
                settingsRow(categories, categoryLabel(category), summaries[i], () -> navigate(() -> settingsCategory = category));
                if (i < CATEGORY_NAMES.length - 1) divider(categories);
            }

            Runnable renderSearchResults = () -> {
                searchHost.removeAllViews();
                String q = settingsSearchQuery == null ? "" : settingsSearchQuery.trim();
                boolean searching = !q.isEmpty();
                clearBtn.setVisibility(searching ? View.VISIBLE : View.GONE);
                categories.setVisibility(searching ? View.GONE : View.VISIBLE);
                if (!searching) return;
                var results = SettingsSearchRegistry.search(q, this::getString);
                if (results.isEmpty()) {
                    LinearLayout emptyCard = cardInto(searchHost);
                    label(emptyCard, getString(R.string.settings_search_empty), 14, ink, false);
                    gap(emptyCard, 10);
                    button(emptyCard, getString(R.string.action_clear_search), false, () -> {
                        settingsSearchQuery = "";
                        searchBox.setText("");
                    });
                    gap(emptyCard, 6);
                    button(emptyCard, getString(R.string.cat_help_explanations), false,
                            () -> navigate(() -> settingsCategory = CATEGORY_NAMES[7]));
                    return;
                }
                LinearLayout resCard = cardInto(searchHost);
                for (int ri = 0; ri < results.size(); ri++) {
                    if (ri > 0) divider(resCard);
                    var item = results.get(ri);
                    String title = item.titleRes() != 0 ? getString(item.titleRes()) : item.titleEn();
                    settingsRow(resCard, title, item.subtitleEn(), () -> executeHelpAction(item.action()));
                }
            };
            renderSearchResults.run();
            searchBox.addTextChangedListener(new android.text.TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
                @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                    settingsSearchQuery = s == null ? "" : s.toString();
                    renderSearchResults.run();
                }
                @Override public void afterTextChanged(android.text.Editable s) { }
            });
            return;
        }
        button(page, getString(R.string.polish_050), false, () -> navigate(() -> settingsCategory = ""));
        gap(page, 12);
        if (settingsCategory.equals(CATEGORY_NAMES[0])) {
        LinearLayout monitoringCard = card();
        label(monitoringCard, "Monitoring & permissions", 18, ink, true).setAccessibilityHeading(true);
        gap(monitoringCard, 6);
        settingsRow(monitoringCard, "Monitoring status", GuardService.status, this::showDiagnostics);
        divider(monitoringCard);
        settingsRow(monitoringCard, "Why monitoring & permissions exist", "Read purpose, limitations & battery background behavior",
                () -> DialogHelper.showWhyThisDialog(this, R.string.help_why_monitoring_title, R.string.help_why_monitoring_body,
                        "Open Help Center", () -> navigate(() -> settingsCategory = CATEGORY_NAMES[7])));
        divider(monitoringCard);
        toggle(monitoringCard, "Signal history recording", "Store local RSRP/RSRQ/SINR samples for trend charts",
                GuardPrefs.KEY_SIGNAL_HISTORY_ENABLED, true);
        divider(monitoringCard);
        settingsRow(monitoringCard, "Connection intelligence", "Active transport, validation, captive portal & DNS",
                () -> NetworkDialogs.showConnectionInfo(this, currentPalette));
        divider(monitoringCard);
        settingsRow(monitoringCard, "Setup & onboarding guide", "Walk through purpose and permissions", () -> showOnboarding(true));
        divider(monitoringCard);
        settingsRow(monitoringCard, "Permission explanations", "Learn what each optional access enables", this::showPermissionGuide);
        divider(monitoringCard);
        settingsRow(monitoringCard, "Quick Settings tile", "Add or remove it from Android's Quick Settings editor",
                this::showQuickSettingsHelp);
        divider(monitoringCard);
        settingsRow(monitoringCard, "Add home-screen widget", "Pin the live 5G/4G widget directly to your launcher",
                this::pinHomeWidget);
        divider(monitoringCard);
        settingsRow(monitoringCard, "Battery and background help", "Check restrictions and system battery settings", this::showDiagnostics);

        gap(page, 16);
        }
        if (settingsCategory.equals(CATEGORY_NAMES[1])) {
        LinearLayout alertsCard = card();
        label(alertsCard, "Alerts & sounds", 18, ink, true).setAccessibilityHeading(true);
        gap(alertsCard, 6);
        toggle(alertsCard, "Ask what to do on 4G", "Choose Retry 5G for manual guidance or Stay on 4G", "checkIn", true);
        divider(alertsCard);
        toggle(alertsCard, "Alert when 5G returns", "Notify once Android reports stable 5G", "recovery", false);
        divider(alertsCard);
        toggle(alertsCard, "Outage alerts", "Notify once after 30 s with no internet connection", "outageAlert", false);
        divider(alertsCard);
        toggle(alertsCard, "Roaming reminder", "Notify once when active data SIM enters roaming", "roamingAlert", false);
        divider(alertsCard);
        toggle(alertsCard, "Weekly connection summary", "Local weekly digest of 5G share, fallbacks, and usage", GuardPrefs.KEY_WEEKLY_SUMMARY, false);
        divider(alertsCard);
        settingsRow(alertsCard, getString(R.string.polish_048),
                "Drop: " + prefs.getInt("dropSeconds", 5) + " s - Recovery: " + prefs.getInt("recoverySeconds", 10) + " s",
                this::alertTiming);
        divider(alertsCard);
        settingsRow(alertsCard, "Fallback reminder interval",
                prefs.getInt("reminderMinutes", 5) + " minutes while the incident remains active", this::reminderTiming);
        divider(alertsCard);
        settingsRow(alertsCard, "Fallback sound and vibration", "Choose system sounds in Android notification settings",
                () -> openNotificationChannelSettings("drops"));
        divider(alertsCard);
        settingsRow(alertsCard, "Test notification", "Check alert sound and visibility", () -> {
            if (!getSystemService(NotificationManager.class).areNotificationsEnabled()) {
                Toast.makeText(this, "Enable notifications in Android settings first.", Toast.LENGTH_LONG).show();
                return;
            }
            send("testAlert", 0);
        });
        divider(alertsCard);
        settingsRow(alertsCard, "All notification channels", "Android controls mute, sound, vibration, and DND behavior",
                () -> openNotificationChannelSettings(null));

        gap(page, 16);
        }
        if (settingsCategory.equals(CATEGORY_NAMES[2])) {
        LinearLayout profileCard = card();
        label(profileCard, "Alert profiles", 18, ink, true).setAccessibilityHeading(true);
        gap(profileCard, 6);
        String activeProfile = AlertProfile.resolveProfile(prefs);
        label(profileCard, "Active profile: " + activeProfile + ". Modifying individual timings or recovery/outage toggles switches to Custom.", 14, muted, false);
        gap(profileCard, 8);
        for (AlertProfile.Config preset : AlertProfile.presets()) {
            boolean selected = preset.id().equals(activeProfile);
            settingsRow(profileCard, preset.label() + (selected ? " (Active)" : ""), preset.summary(), () -> {
                AlertProfile.apply(prefs, preset);
                if (GuardService.running) send("refreshTiming", 0);
                render();
            });
            divider(profileCard);
        }
        settingsRow(profileCard, getString(R.string.polish_008), "Configure drop, recovery, and reminder delays manually", this::alertTiming);
        gap(page, 16);
        }
        if (settingsCategory.equals(CATEGORY_NAMES[3])) {
        LinearLayout pauseCard = card();
        label(pauseCard, "Quiet hours & pauses", 18, ink, true).setAccessibilityHeading(true);
        gap(pauseCard, 6);
        toggle(pauseCard, "Pause during calls on the data SIM", "Mute alerts while a phone call is active", "call", true);
        divider(pauseCard);
        toggle(pauseCard, "Pause in Battery Saver", "Mute alerts when Battery Saver is enabled", "battery", false);
        divider(pauseCard);
        toggle(pauseCard, "Quiet hours", "Log eligible changes silently during this window", "quiet", false);
        divider(pauseCard);
        int quietStart = prefs.getInt("quietStart", 22 * 60);
        int quietEnd = prefs.getInt("quietEnd", 7 * 60);
        settingsRow(pauseCard, getString(R.string.polish_049), formatTime(quietStart) + " - " + formatTime(quietEnd), this::quietSchedule);

        gap(page, 16);
        }
        if (settingsCategory.equals(CATEGORY_NAMES[4])) {
        LinearLayout dataCard = card();
        label(dataCard, "Data & budgets", 20, ink, true).setAccessibilityHeading(true);
        gap(dataCard, 6);
        settingsRow(dataCard, "Why Usage Access & plan tools exist", "How Android UID totals differ from carrier billing",
                () -> DialogHelper.showWhyThisDialog(this, R.string.help_why_usage_title, R.string.help_why_usage_body, null, null));
        divider(dataCard);
        settingsRow(dataCard, "Usage Access", Usage.allowed(this) ? "Enabled" : "Off - optional for usage totals", () -> systemSettings(Settings.ACTION_USAGE_ACCESS_SETTINGS));
        divider(dataCard);
        settingsRow(dataCard, "Mobile plan assistant", "Configure daily/cycle allowance, validity & notes",
                () -> NetworkDialogs.showMobilePlanDialog(this, currentPalette, this::render));
        divider(dataCard);
        settingsRow(dataCard, "Data usage", "Android-reported mobile and Wi-Fi totals", this::usageMenu);
        divider(dataCard);
        settingsRow(dataCard, "Daily and monthly budgets", "Local 80% and 100% reminders; does not block data", this::budget);
        divider(dataCard);
        toggle(dataCard, "Local usage insights", "Show factual on-device usage and forecast summaries",
                GuardPrefs.KEY_USAGE_INSIGHTS, true);
        divider(dataCard);
        settingsRow(dataCard, "Android data limit", "Open system-enforced limit settings", () ->
                systemSettings(Settings.ACTION_DATA_USAGE_SETTINGS, Settings.ACTION_WIRELESS_SETTINGS));

        gap(page, 16);
        }
        if (settingsCategory.equals(CATEGORY_NAMES[5])) {
        LinearLayout appearanceCard = card();
        label(appearanceCard, "Appearance & accessibility", 18, ink, true).setAccessibilityHeading(true);
        gap(appearanceCard, 6);
        settingsRow(appearanceCard, getString(R.string.language_title), getString(R.string.language_summary), () -> {
            if (Build.VERSION.SDK_INT >= 33) {
                try {
                    startActivity(new Intent(Settings.ACTION_APP_LOCALE_SETTINGS)
                            .setData(android.net.Uri.parse("package:" + getPackageName())));
                } catch (ActivityNotFoundException error) { systemSettings(Settings.ACTION_LOCALE_SETTINGS); }
            } else systemSettings(Settings.ACTION_LOCALE_SETTINGS);
        });
        divider(appearanceCard);
        int themeMode = prefs.getInt(GuardPrefs.KEY_THEME_MODE, GuardPrefs.THEME_SYSTEM);
        String themeName = themeMode == GuardPrefs.THEME_LIGHT ? "Light"
                : themeMode == GuardPrefs.THEME_DARK ? "Dark" : "Follow system";
        settingsRow(appearanceCard, getString(R.string.polish_045), themeName, () -> {
            UiComponents.dialogBuilder(this)
                    .setTitle("Choose theme")
                    .setSingleChoiceItems(new String[]{"Follow system", "Light", "Dark"}, themeMode, (d, which) -> {
                        prefs.edit().putInt(GuardPrefs.KEY_THEME_MODE, which).apply();
                        d.dismiss();
                        render();
                    })
                    .setNegativeButton(getString(R.string.polish_054), null)
                    .show();
        });
        divider(appearanceCard);
        toggle(appearanceCard, "Dynamic color", "Use Android 12+ system accent colors instead of warm orange", GuardPrefs.KEY_DYNAMIC_COLOR, false);
        divider(appearanceCard);
        toggle(appearanceCard, "Reduced motion", "Minimize visual transitions where supported", GuardPrefs.KEY_REDUCED_MOTION, false);
        divider(appearanceCard);
        settingsRow(appearanceCard, "Home dashboard layout", "Customize optional summary cards while keeping core controls visible",
                () -> NetworkDialogs.showHomeLayoutDialog(this, currentPalette, this::render));
        gap(page, 16);
        }
        if (settingsCategory.equals(CATEGORY_NAMES[6])) {
        LinearLayout historyCard = card();
        label(historyCard, "History, backup & privacy", 18, ink, true).setAccessibilityHeading(true);
        gap(historyCard, 6);
        settingsRow(historyCard, "Why local backup exists", "5G Guard has no cloud accounts and disables cloud auto-backup",
                () -> DialogHelper.showWhyThisDialog(this, R.string.help_why_backup_title, R.string.help_why_backup_body, null, null));
        divider(historyCard);
        int retDays = prefs.getInt(GuardPrefs.KEY_RETENTION_DAYS, GuardPrefs.DEFAULT_RETENTION_DAYS);
        String retLabel = retDays <= 0 ? "Unlimited" : getResources().getQuantityString(R.plurals.retention_days, retDays, retDays);
        settingsRow(historyCard, getString(R.string.polish_046), retLabel + " - DB size " + Formatters.formatDecimalBytes(History.databaseSizeBytes(this)), () -> {
            int[] dayOptions = {7, 30, 90, GuardPrefs.RETENTION_UNLIMITED};
            String[] dayNames = {getString(R.string.polish_006), "30 days (default)", "90 days", "Unlimited"};
            int sel = 1;
            for (int i = 0; i < dayOptions.length; i++) if (dayOptions[i] == retDays) sel = i;
            UiComponents.dialogBuilder(this).setTitle(getString(R.string.polish_046))
                    .setSingleChoiceItems(dayNames, sel, (d, w) -> {
                        int chosen = dayOptions[w];
                        prefs.edit().putInt(GuardPrefs.KEY_RETENTION_DAYS, chosen).apply();
                        io.execute(() -> {
                            History h = History.get(this);
                            h.setRetentionDays(chosen);
                            h.pruneNow(System.currentTimeMillis());
                        });
                        d.dismiss();
                        render();
                    }).setNegativeButton(getString(R.string.polish_054), null).show();
        });
        divider(historyCard);
        long lastBkp = prefs.getLong(GuardPrefs.KEY_LAST_BACKUP_AT, 0L);
        String bkpSub = lastBkp > 0L
                ? "Last backup: " + DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(new Date(lastBkp))
                : "Export full history, preferences & budgets (or Settings-only)";
        settingsRow(historyCard, "Back up local data", bkpSub, this::showBackupExportOptions);
        divider(historyCard);
        int remDays = prefs.getInt(GuardPrefs.KEY_BACKUP_REMINDER_DAYS, 0);
        settingsRow(historyCard, "Backup reminder", remDays <= 0 ? "Off (manual only)" : "Every " + remDays + " days (local reminder only)",
                () -> {
                    int[] opts = {0, 7, 30, 90};
                    String[] labels = {"Off", "Every 7 days", "Every 30 days", "Every 90 days"};
                    int sel = 0;
                    for (int i = 0; i < opts.length; i++) if (opts[i] == remDays) sel = i;
                    UiComponents.dialogBuilder(this).setTitle("Local backup reminder")
                            .setSingleChoiceItems(labels, sel, (dlg, w) -> {
                                prefs.edit().putInt(GuardPrefs.KEY_BACKUP_REMINDER_DAYS, opts[w]).apply();
                                dlg.dismiss();
                                render();
                            }).setNegativeButton(R.string.polish_054, null).show();
                });
        divider(historyCard);
        settingsRow(historyCard, "Restore from backup", "Preview and import a local 5G Guard backup file", () -> {
            startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT)
                    .addCategory(Intent.CATEGORY_OPENABLE)
                    .setType("*/*"), BACKUP_IMPORT);
        });
        divider(historyCard);
        settingsRow(historyCard, "Local database storage", "Tap to inspect events, observations, signal samples & speed tests", () -> io.execute(() -> {
            var st = History.get(this).storageStats(this);
            runOnUiThread(() -> UiComponents.dialogBuilder(this)
                    .setTitle("On-device storage breakdown")
                    .setMessage("Database size: " + Formatters.formatDecimalBytes(st.dbBytes())
                            + "\nEvents: " + st.eventCount()
                            + "\nObservation intervals: " + st.observationCount()
                            + "\nSignal samples: " + st.signalSampleCount()
                            + "\nSpeed tests: " + st.speedTestCount())
                    .setPositiveButton(R.string.polish_053, null)
                    .show());
        }));
        divider(historyCard);
        settingsRow(historyCard, "Privacy-safe diagnostic report", "Preview, redact device model, and share or copy", this::showDiagnosticReportDialog);
        divider(historyCard);
        settingsRow(historyCard, "Export activity CSV", "Preview fields and save as CSV", this::previewExport);
        divider(historyCard);
        settingsRow(historyCard, "On-device data and network requests", "No ads, tracking, analytics, or remote result storage", () ->
                document("Privacy policy", "privacy.txt"));
        divider(historyCard);
        settingsRow(historyCard, "Clear history, events, or signal samples", "Choose selective cleanup while keeping preferences", () -> UiComponents.dialogBuilder(this)
                .setTitle("Clear local history?")
                .setMessage("Your alert preferences and budgets will be kept.")
                .setPositiveButton("Clear all history", (dialog, which) -> io.execute(() -> {
                String message;
                    try { History.get(this).clear(); message = "All history cleared"; }
                    catch (RuntimeException error) { message = "Could not clear history"; }
                    String result = message;
                    runOnUiThread(() -> { Toast.makeText(this, result, Toast.LENGTH_SHORT).show(); render(); });
                }))
                .setNeutralButton("Clear signal samples only", (dialog, which) -> io.execute(() -> {
                String message;
                    try { History.get(this).clearSignalSamplesOnly(); message = "Signal samples cleared; events & budgets kept"; }
                    catch (RuntimeException error) { message = "Could not clear signal samples"; }
                    String result = message;
                    runOnUiThread(() -> { Toast.makeText(this, result, Toast.LENGTH_SHORT).show(); render(); });
                }))
                .setNegativeButton(getString(R.string.polish_054), null).show());

        gap(page, 16);
        }
        if (settingsCategory.equals(CATEGORY_NAMES[7])) {
        HelpCenter.render(this, page, currentPalette, helpSectionHolder, helpQueryHolder, expandedHelpTopics, this::executeHelpAction);
        gap(page, 16);
        }
        if (settingsCategory.equals(CATEGORY_NAMES[8])) {
        LinearLayout aboutCard = card();
        label(aboutCard, "About & updates", 18, ink, true).setAccessibilityHeading(true);
        gap(aboutCard, 6);
        settingsRow(aboutCard, "Offline release notes", "View v1.0.1 highlights, repairs, and platform limitations",
                () -> AboutAndHelp.showReleaseNotes(this, getPackageInfoVersion()));
        divider(aboutCard);
        settingsRow(aboutCard, "Check for updates", "Manual check on GitHub; no background update check", this::checkForUpdates);
        divider(aboutCard);
        settingsRow(aboutCard, "Release history", "View published versions on GitHub", () -> openLink(AppUpdates.REPO + "/releases"));
        divider(aboutCard);
        settingsRow(aboutCard, "About", "Version " + getPackageInfoVersion() + " - Privacy, license and project", () -> setAbout(true));
        }
    }

    private void showOnboarding(boolean fromSettings) {
        var prefs = GuardService.settings(this);
        boolean hasPhone = checkSelfPermission(Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED;
        boolean hasNotif = Build.VERSION.SDK_INT < 33 || checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED;
        boolean hasUsage = Usage.allowed(this);
        String body = "1. Monitor 5G/4G locally: Receive alerts when Android reports a sustained switch from 5G to 4G. No ads, accounts, or tracking.\n\n"
                + "2. Permissions:\n"
                + "- Phone state (" + (hasPhone ? "Granted" : "Required for 5G/4G") + "): reads reported network type and active SIM.\n"
                + "- Notifications (" + (hasNotif ? "Granted" : "Needed for alerts") + "): delivers fallback and budget alerts.\n"
                + "- Usage Access (" + (hasUsage ? "Granted" : "Optional") + "): enables app data usage and budgets.\n\n"
                + "3. Honest limits & help: 5G indicator reflects carrier signaling; detailed explanations are in Settings -> Help.";
        UiComponents.dialogBuilder(this)
                .setTitle(R.string.onboarding_title)
                .setMessage(body)
                .setPositiveButton(hasPhone ? "Start monitoring" : "Grant Phone permission", (d, w) -> {
                    GuardPrefs.markOnboardingDone(prefs);
                    if (!hasPhone) {
                        requestPermissions(new String[]{Manifest.permission.READ_PHONE_STATE}, 1);
                    } else if (!hasNotif) {
                        requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 2);
                    } else {
                        requestStart();
                    }
                })
                .setNeutralButton("Test notification", (d, w) -> {
                    GuardPrefs.markOnboardingDone(prefs);
                    send("testAlert", 0);
                })
                .setNegativeButton(fromSettings ? getString(R.string.polish_053) : "Skip", (d, w) -> GuardPrefs.markOnboardingDone(prefs))
                .show();
    }

    private void openNotificationChannelSettings(String channel) {
        NotificationManager notifications = getSystemService(NotificationManager.class);
        notifications.createNotificationChannel(new NotificationChannel("status", "Monitoring status", NotificationManager.IMPORTANCE_LOW));
        notifications.createNotificationChannel(new NotificationChannel("drops", "4G fallback alerts", NotificationManager.IMPORTANCE_HIGH));
        notifications.createNotificationChannel(new NotificationChannel("budget", getString(R.string.polish_060), NotificationManager.IMPORTANCE_DEFAULT));
        Intent intent = new Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName());
        if (channel != null) intent.putExtra(Settings.EXTRA_CHANNEL_ID, channel);
        try {
            startActivity(intent);
        } catch (ActivityNotFoundException | SecurityException error) {
            try {
                startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName()));
            } catch (ActivityNotFoundException | SecurityException unavailable) {
                Toast.makeText(this, "Android notification settings are unavailable.", Toast.LENGTH_LONG).show();
            }
        }
    }

    private void showQuickSettingsHelp() {
        DialogHelper.showQuickSettingsHelp(this);
    }

    private void showPermissionGuide() {
        DialogHelper.showPermissionGuide(this);
    }

    private void reminderTiming() {
        String[] options = {"5 minutes", "10 minutes", "15 minutes"};
        int[] values = {5, 10, 15};
        int current = GuardService.settings(this).getInt("reminderMinutes", 5);
        int selected = current == 10 ? 1 : current == 15 ? 2 : 0;
        UiComponents.dialogBuilder(this).setTitle("Fallback reminders")
                .setMessage("Reminders repeat only while monitoring reports the same active 4G incident. Stay on 4G suppresses them until stable recovery or a data-SIM change.")
                .setSingleChoiceItems(options, selected, (dialog, index) -> {
                    GuardService.settings(this).edit().putInt("reminderMinutes", values[index]).apply();
                    AlertProfile.markCustom(GuardService.settings(this));
                    if (GuardService.running) send(GuardService.REFRESH, 0);
                    dialog.dismiss();
                    render();
                }).setNegativeButton(getString(R.string.polish_054), null).show();
    }

    private void alertTiming() {
        var prefs = GuardService.settings(this);
        UiComponents.dialogBuilder(this).setTitle(getString(R.string.polish_048))
                .setMessage("Drop: " + prefs.getInt("dropSeconds", 5) + " seconds. Recovery: "
                        + prefs.getInt("recoverySeconds", 10) + " seconds. The connection must stay stable for the full delay.")
                .setPositiveButton("Drop delay", (d, w) -> pickDelay("dropSeconds", "Drop delay", 5))
                .setNeutralButton("Recovery delay", (d, w) -> pickDelay("recoverySeconds", "Recovery delay", 10))
                .setNegativeButton(getString(R.string.polish_052), null).show();
    }

    private void quietSchedule() {
        var prefs = GuardService.settings(this);
        int start = prefs.getInt("quietStart", 22 * 60);
        int end = prefs.getInt("quietEnd", 7 * 60);
        String message = "From: " + formatTime(start) + "\nTo: " + formatTime(end)
                + "\n\nEligible changes during this window are logged silently when Quiet hours is on.";
        if (start == end) message += "\n\nFrom and To are equal, so the quiet window is disabled.";
        UiComponents.dialogBuilder(this).setTitle(getString(R.string.polish_049))
                .setMessage(message)
                .setPositiveButton("From time", (d, w) -> pickQuietTime("quietStart", start))
                .setNeutralButton("To time", (d, w) -> pickQuietTime("quietEnd", end))
                .setNegativeButton(getString(R.string.polish_052), null).show();
    }

    private Context pickerContext() {
        return new android.view.ContextThemeWrapper(this,
                currentPalette.dark ? R.style.GuardDialogDark : R.style.GuardDialogLight);
    }

    private void pickQuietTime(String key, int currentMinutes) {
        var picker = new TimePickerDialog(pickerContext(), (view, hour, minute) -> {
            GuardService.settings(this).edit().putInt(key, hour * 60 + minute).apply();
            if (GuardService.running) send(GuardService.REFRESH, 0);
            render();
            quietSchedule();
        }, currentMinutes / 60, currentMinutes % 60, android.text.format.DateFormat.is24HourFormat(this));
        picker.setOnCancelListener(d -> quietSchedule());
        picker.show();
        UiComponents.applyDialogTheme(picker, currentPalette);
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
        UiComponents.dialogBuilder(this).setTitle(title).setSingleChoiceItems(names, selected, (dialog, index) -> {
            prefs.edit().putInt(key, seconds[index]).apply();
            AlertProfile.markCustom(prefs);
            if (GuardService.running) send("refreshTiming", 0);
            dialog.dismiss();
            render();
            alertTiming();
        }).setNegativeButton(getString(R.string.polish_054), (d, w) -> alertTiming()).show();
    }

    private void previewExport() {
        UiComponents.dialogBuilder(this).setTitle("Export activity")
                .setMessage("CSV fields\n• Start time (UTC)\n• Event and event type\n• Reported old/new state and subscription (if known)\n• Event source and incident ID (if available)\n• End time and suppression reason (if recorded)\n\nExports up to 200 events from the past 30 days.")
                .setPositiveButton("Choose file", (d, w) -> startActivityForResult(
                        new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                                .setType("text/csv").putExtra(Intent.EXTRA_TITLE, "5g-guard-activity.csv"), EXPORT_HISTORY))
                .setNegativeButton(getString(R.string.polish_054), null).show();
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
            if (aboutBack != null) getOnBackInvokedDispatcher().unregisterOnBackInvokedCallback(aboutBack);
            aboutBack = null;
            if (showingAbout || (tab == 1 && allActivity) || (tab == 2 && !settingsCategory.isEmpty())) {
                aboutBack = this::navigateBack;
                getOnBackInvokedDispatcher().registerOnBackInvokedCallback(android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT, aboutBack);
            }
        }
    }

    @android.annotation.SuppressLint("GestureBackNavigation")
    @Override public void onBackPressed() {
        if (tab == 2 && settingsCategory.isEmpty() && !settingsSearchQuery.isEmpty()) {
            settingsSearchQuery = "";
            render();
        } else if (showingAbout || (tab == 1 && allActivity) || (tab == 2 && !settingsCategory.isEmpty())) navigateBack();
        else super.onBackPressed();
    }

    private void about() {
        LinearLayout headerRow = new LinearLayout(this);
        headerRow.setOrientation(LinearLayout.HORIZONTAL);
        headerRow.setGravity(Gravity.CENTER_VERTICAL);
        ImageView appIcon = new ImageView(this);
        appIcon.setImageResource(R.mipmap.launcher);
        appIcon.setContentDescription("5G Guard icon");
        LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(dp(52), dp(52));
        iconLp.setMarginEnd(dp(14));
        headerRow.addView(appIcon, iconLp);
        LinearLayout titleCol = column();
        label(titleCol, "5G Guard", 28, ink, true).setAccessibilityHeading(true);
        label(titleCol, "Version " + getPackageInfoVersion() + " - MIT License", 14, muted, false);
        headerRow.addView(titleCol, new LinearLayout.LayoutParams(0, -2, 1));
        page.addView(headerRow);
        gap(page, 10);
        label(page, "Privacy-first 5G/4G connection monitor, stability analytics, app-wise data usage, and network diagnostics. No ads, no accounts, no tracking. Optional connection checks, speed tests, and update checks contact external servers only when you initiate them.", 14, muted, false);
        gap(page, 16);

        ThemePalette palette = ThemePalette.resolve(this,
                GuardService.settings(this).getInt(GuardPrefs.KEY_THEME_MODE, GuardPrefs.THEME_SYSTEM),
                GuardService.settings(this).getBoolean(GuardPrefs.KEY_DYNAMIC_COLOR, false));

        LinearLayout updatesCard = card();
        label(updatesCard, "Updates & project", 18, ink, true).setAccessibilityHeading(true);
        gap(updatesCard, 6);
        settingsRow(updatesCard, "Check for updates", "Manual GitHub Releases check", this::checkForUpdates);
        divider(updatesCard);
        settingsRow(updatesCard, "Changelog & release history", "View releases on GitHub", () -> openLink(AppUpdates.REPO + "/releases"));
        divider(updatesCard);
        settingsRow(updatesCard, "Official website", "sahaya-savari.github.io/5g-guard", () -> openLink("https://sahaya-savari.github.io/5g-guard/"));
        divider(updatesCard);
        settingsRow(updatesCard, "Source code (GitHub)", "github.com/sahaya-savari/5g-guard", () -> openLink(AppUpdates.REPO));
        divider(updatesCard);
        settingsRow(updatesCard, "Source mirror (GitLab)", "gitlab.com/sahaya-savari/5g-guard", () -> openLink("https://gitlab.com/sahaya-savari/5g-guard"));
        gap(page, 14);

        LinearLayout helpCard = card();
        label(helpCard, "Help & support", 18, ink, true).setAccessibilityHeading(true);
        gap(helpCard, 6);
        settingsRow(helpCard, getString(R.string.polish_051), "Offline answers on 5G SA/NSA, NR Only, permissions, and usage", () -> AboutAndHelp.showFaq(this, palette));
        divider(helpCard);
        settingsRow(helpCard, "Safe 5G Only & *#*#4636#*#* guide", "Guided manual tutorial with safety warning & restore steps", this::networkMode);
        divider(helpCard);
        settingsRow(helpCard, "Report a bug or compatibility issue", "Open GitHub Issues (external)", () -> openLink(AppUpdates.REPO + "/issues/new/choose"));
        divider(helpCard);
        settingsRow(helpCard, "Privacy-safe diagnostic report", "Preview, redact device model, and copy or share", this::showDiagnosticReportDialog);
        gap(page, 14);

        LinearLayout contribCard = card();
        label(contribCard, "Contribute & sponsor", 18, ink, true).setAccessibilityHeading(true);
        label(contribCard, "Maintainer: Sahaya Savari F", 14, muted, false);
        gap(contribCard, 6);
        settingsRow(contribCard, "Contribute to 5G Guard", "Bugs, docs, translations, PRs, and code review", () -> AboutAndHelp.showContribute(this, this::openLink));
        divider(contribCard);
        settingsRow(contribCard, "Support 5G Guard (GitHub Sponsors)", "Optional voluntary support; unlocks no features", () -> AboutAndHelp.showSponsor(this, this::openLink));
        divider(contribCard);
        settingsRow(contribCard, "Share 5G Guard", "Share official website link", () -> startActivity(Intent.createChooser(
                new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,
                        "5G Guard - free, open-source 5G/4G monitor & data usage utility for Android: https://sahaya-savari.github.io/5g-guard/"),
                "Share 5G Guard")));
        gap(page, 14);

        LinearLayout legalCard = card();
        label(legalCard, "Legal & licenses", 18, ink, true).setAccessibilityHeading(true);
        gap(legalCard, 6);
        settingsRow(legalCard, "Privacy policy", () -> document("Privacy policy", "privacy.txt"));
        divider(legalCard);
        settingsRow(legalCard, "Terms and conditions", () -> document("Terms and conditions", "terms.txt"));
        divider(legalCard);
        settingsRow(legalCard, "Open-source licenses & notices", "MIT License & third-party component notices", () -> AboutAndHelp.showThirdPartyNotices(this));
        divider(legalCard);
        settingsRow(legalCard, "Security policy", "View SECURITY.md on GitHub (external)", () -> openLink(AppUpdates.REPO + "/blob/main/SECURITY.md"));
    }

    private void checkForUpdates() {
        if (updateController == null) updateController = new UpdateController(this, io, this::openLink);
        updateController.checkForUpdates();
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

        if (java.util.Arrays.asList(CATEGORY_NAMES).contains(title)) {
            ImageView icon = new ImageView(this);
            int index = java.util.Arrays.asList(CATEGORY_NAMES).indexOf(title);
            icon.setImageResource(new int[]{R.drawable.ic_set_monitoring, R.drawable.ic_set_alerts, R.drawable.ic_signal, R.drawable.ic_set_quiet, R.drawable.ic_set_data, R.drawable.ic_tool_signal, R.drawable.ic_set_privacy, R.drawable.ic_tool_check, R.drawable.ic_set_about}[index]);
            icon.setImageTintList(android.content.res.ColorStateList.valueOf(accent));
            icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            LinearLayout.LayoutParams iconSlot = new LinearLayout.LayoutParams(dp(24), dp(24)); iconSlot.setMarginEnd(dp(12)); row.addView(icon, iconSlot);
        }
        LinearLayout textCol = column();
        label(textCol, categoryLabel(title), 16, ink, true);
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
        UiComponents.dialogBuilder(this).setTitle(title).setMessage(readDocument(file))
                .setPositiveButton(getString(R.string.polish_052), null).show();
    }

    private void openSource() {
        UiComponents.dialogBuilder(this).setTitle("Open-source details")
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

    private void showBackupExportOptions() {
        UiComponents.showThemed(UiComponents.dialogBuilder(this, currentPalette)
                .setTitle("Back up local data")
                .setMessage("Choose a full backup (preferences, plan setup, budgets, signal/activity history, and speed tests) or a lightweight Settings-only export.\n\nNo signing credentials, tokens, or hardware identifiers are included.")
                .setPositiveButton("Full backup", (d, w) -> startBackupExport())
                .setNeutralButton("Settings only", (d, w) -> startActivityForResult(
                        new Intent(Intent.ACTION_CREATE_DOCUMENT)
                                .addCategory(Intent.CATEGORY_OPENABLE)
                                .setType("text/plain")
                                .putExtra(Intent.EXTRA_TITLE, "5g-guard-settings-backup.txt"), BACKUP_EXPORT_SETTINGS))
                .setNegativeButton(getString(R.string.polish_054), null), currentPalette);
    }

    private void startBackupExport() {
        startActivityForResult(
                new Intent(Intent.ACTION_CREATE_DOCUMENT)
                        .addCategory(Intent.CATEGORY_OPENABLE)
                        .setType("text/plain")
                        .putExtra(Intent.EXTRA_TITLE, "5g-guard-backup.txt"), BACKUP_EXPORT);
    }

    private void executeHelpAction(HelpTopicRegistry.Action action) {
        if (action == null || action == HelpTopicRegistry.Action.NONE) return;
        switch (action) {
            case MONITORING -> navigate(() -> { tab = 2; settingsCategory = CATEGORY_NAMES[0]; });
            case ALERTS -> navigate(() -> { tab = 2; settingsCategory = CATEGORY_NAMES[1]; });
            case PROFILES -> navigate(() -> { tab = 2; settingsCategory = CATEGORY_NAMES[2]; });
            case QUIET -> navigate(() -> { tab = 2; settingsCategory = CATEGORY_NAMES[3]; });
            case PLAN_DATA -> navigate(() -> { tab = 2; settingsCategory = CATEGORY_NAMES[4]; });
            case APPEARANCE -> navigate(() -> { tab = 2; settingsCategory = CATEGORY_NAMES[5]; });
            case BACKUP_PRIVACY -> navigate(() -> { tab = 2; settingsCategory = CATEGORY_NAMES[6]; });
            case HELP_CENTER -> navigate(() -> { tab = 2; settingsCategory = CATEGORY_NAMES[7]; });
            case ABOUT -> setAbout(true);
            case LIVE_SIGNAL -> showLiveSignal();
            case LIVE_TRAFFIC -> showLiveTraffic();
            case SPEED_TEST -> showSpeedTest();
            case NETWORK_MODE -> networkMode();
            case DIAGNOSTICS -> showDiagnosticReportDialog();
            case ONBOARDING -> showOnboarding(true);
            case WIDGET_PIN -> pinHomeWidget();
            case BATTERY_SETTINGS -> openBatterySettings();
            case SIGNAL_HISTORY -> navigate(() -> { tab = 1; activitySection = 0; allActivity = false; });
            case MOBILE_PLAN -> NetworkDialogs.showMobilePlanDialog(this, currentPalette, this::render);
            case RELEASE_NOTES -> AboutAndHelp.showReleaseNotes(this, getPackageInfoVersion());
            case UPDATE_CHECK -> checkForUpdates();
        }
    }

    private void writeBackupToUri(android.net.Uri destination, boolean settingsOnly) {
        String outcome = BackupController.exportToUri(this, getPackageInfoVersion(), destination, settingsOnly);
        runOnUiThread(() -> { Toast.makeText(this, outcome, Toast.LENGTH_SHORT).show(); render(); });
    }

    private void previewBackupFromUri(android.net.Uri source) {
        try {
            var data = BackupController.readAndValidateUri(this, source);
            var preview = BackupManager.preview(data);
            boolean settingsOnly = BackupManager.isSettingsOnly(data);
            runOnUiThread(() -> UiComponents.dialogBuilder(this)
                    .setTitle(settingsOnly ? "Restore settings backup?" : "Restore backup?")
                    .setMessage("Schema v" + preview.schemaVersion() + " from app " + preview.appVersion()
                            + (settingsOnly ? " (Settings only)" : "") + "\n"
                            + "Preferences: " + preview.preferenceCount() + "\n"
                            + "Events: " + preview.eventCount() + "\n"
                            + "Observations: " + preview.observationCount() + "\n"
                            + "Gaps: " + preview.gapCount() + " | Signal samples: " + preview.signalSampleCount() + "\n"
                            + "Speed tests: " + preview.speedTestCount() + " | SIM labels: " + preview.simLabelCount() + "\n\n"
                            + "Merge keeps existing records and skips duplicates. Replace overwrites current history, budgets, and preferences.")
                    .setPositiveButton("Merge", (d, w) -> io.execute(() -> applyBackup(data, false)))
                    .setNeutralButton("Replace", (d, w) -> io.execute(() -> applyBackup(data, true)))
                    .setNegativeButton(getString(R.string.polish_054), null)
                    .show());
        } catch (Exception error) {
            String msg = error.getMessage() == null ? "Invalid backup file." : error.getMessage();
            runOnUiThread(() -> UiComponents.dialogBuilder(this)
                    .setTitle("Could not read backup")
                    .setMessage(msg)
                    .setPositiveButton("OK", null)
                    .show());
        }
    }

    private void recoverInterruptedRestoreIfNeeded() {
        BackupManager.RestoreOutcome outcome = BackupController.recoverIfNeeded(this, getPackageInfoVersion());
        if (outcome.message() != null && !outcome.message().isEmpty()) {
            runOnUiThread(() -> {
                if (!isDestroyed()) {
                    Toast.makeText(this, outcome.message(), Toast.LENGTH_LONG).show();
                    render();
                }
            });
        }
    }

    private void applyBackup(BackupManager.BackupData data, boolean replace) {
        BackupManager.RestoreOutcome outcome = BackupController.applyRestore(this, getPackageInfoVersion(), data, replace);
        runOnUiThread(() -> {
            Toast.makeText(this, outcome.message(), Toast.LENGTH_LONG).show();
            render();
        });
    }

    private void showDiagnosticReportDialog() {
        var prefs = GuardService.settings(this);
        long nowWall = System.currentTimeMillis();
        long nowElapsed = SystemClock.elapsedRealtime();
        var health = evaluateMonitoringHealth(prefs, nowWall, nowElapsed);
        boolean phonePerm = checkSelfPermission(Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED;
        NotificationManager nm = getSystemService(NotificationManager.class);
        boolean notifEnabled = nm != null && nm.areNotificationsEnabled();
        var drops = nm != null ? nm.getNotificationChannel("drops") : null;
        boolean channelEnabled = drops == null || drops.getImportance() != NotificationManager.IMPORTANCE_NONE;

        final boolean[] includeModel = {false};
        android.net.ConnectivityManager cm = getSystemService(android.net.ConnectivityManager.class);
        android.net.NetworkCapabilities caps = cm != null ? cm.getNetworkCapabilities(cm.getActiveNetwork()) : null;
        String transport = caps == null ? "Offline"
                : caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI) ? "Wi-Fi"
                : caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_CELLULAR) ? "Cellular" : "Other";

        java.util.function.Supplier<String> buildText = () -> DiagnosticReport.format(new DiagnosticReport.Input(
                getPackageInfoVersion(),
                Build.VERSION.SDK_INT,
                Build.VERSION.RELEASE,
                Build.MODEL,
                includeModel[0],
                phonePerm,
                notifEnabled,
                channelEnabled,
                Usage.allowed(this),
                health,
                transport,
                AlertProfile.resolveProfile(prefs),
                prefs.getInt(GuardPrefs.KEY_RETENTION_DAYS, GuardPrefs.DEFAULT_RETENTION_DAYS),
                History.DATABASE_VERSION,
                prefs.getBoolean(GuardPrefs.KEY_SIGNAL_HISTORY_ENABLED, true),
                MobilePlanStore.load(prefs).type() != MobilePlanStore.PlanType.NONE,
                GuardService.snapshot.rsrpDbm != NetworkSnapshot.UNAVAILABLE
        ));

        LinearLayout box = column();
        box.setPadding(dp(20), dp(12), dp(20), dp(4));
        TextView preview = label(box, buildText.get(), 13, ink, false);
        CheckBox modelBox = new CheckBox(this);
        modelBox.setText(getString(R.string.diagnostic_include_model, Build.MODEL));
        modelBox.setTextColor(ink);
        modelBox.setMinHeight(dp(48));
        modelBox.setOnCheckedChangeListener((btn, checked) -> {
            includeModel[0] = checked;
            preview.setText(buildText.get());
        });
        box.addView(modelBox);

        UiComponents.dialogBuilder(this)
                .setTitle("Diagnostic report preview")
                .setView(box)
                .setPositiveButton("Share", (d, w) -> {
                    Intent share = new Intent(Intent.ACTION_SEND)
                            .setType("text/plain")
                            .putExtra(Intent.EXTRA_SUBJECT, "5G Guard Diagnostic Report")
                            .putExtra(Intent.EXTRA_TEXT, buildText.get());
                    startActivity(Intent.createChooser(share, "Share diagnostic report"));
                })
                .setNeutralButton("Copy", (d, w) -> {
                    var cmgr = getSystemService(ClipboardManager.class);
                    if (cmgr != null) cmgr.setPrimaryClip(ClipData.newPlainText("5G Guard Diagnostics", buildText.get()));
                    Toast.makeText(this, "Copied to clipboard", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton(getString(R.string.polish_053), null)
                .show();
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (result != RESULT_OK || data == null || data.getData() == null) return;
        if (request == EXPORT_APP_USAGE) {
            android.net.Uri destination = data.getData();
            String csvPayload = pendingAppUsageCsv == null ? "" : pendingAppUsageCsv;
            pendingAppUsageCsv = null;
            io.execute(() -> {
            String message;
                try (var output = java.util.Objects.requireNonNull(getContentResolver().openOutputStream(destination, "wt"));
                     var writer = new java.io.OutputStreamWriter(output, java.nio.charset.StandardCharsets.UTF_8)) {
                    writer.write(csvPayload);
                    message = "App usage exported";
                } catch (java.io.IOException | RuntimeException error) {
                    message = "Could not export app usage";
                }
                String outcome = message;
                runOnUiThread(() -> Toast.makeText(this, outcome, Toast.LENGTH_SHORT).show());
            });
            return;
        }
        if (request == BACKUP_EXPORT) {
            android.net.Uri destination = data.getData();
            io.execute(() -> writeBackupToUri(destination, false));
            return;
        }
        if (request == BACKUP_EXPORT_SETTINGS) {
            android.net.Uri destination = data.getData();
            io.execute(() -> writeBackupToUri(destination, true));
            return;
        }
        if (request == EXPORT_SIGNAL_CSV) {
            android.net.Uri destination = data.getData();
            String csvPayload = pendingSignalCsv == null ? "" : pendingSignalCsv;
            pendingSignalCsv = null;
            io.execute(() -> {
            String message;
                try (var output = java.util.Objects.requireNonNull(getContentResolver().openOutputStream(destination, "wt"));
                     var writer = new java.io.OutputStreamWriter(output, java.nio.charset.StandardCharsets.UTF_8)) {
                    writer.write(csvPayload);
                    message = "Signal history exported";
                } catch (java.io.IOException | RuntimeException error) {
                    message = "Could not export signal history";
                }
                String outcome = message;
                runOnUiThread(() -> Toast.makeText(this, outcome, Toast.LENGTH_SHORT).show());
            });
            return;
        }
        if (request == BACKUP_IMPORT) {
            android.net.Uri source = data.getData();
            io.execute(() -> previewBackupFromUri(source));
            return;
        }
        if (request == EXPORT_SPEED_TESTS) {
            android.net.Uri destination = data.getData();
            String csvPayload = pendingSpeedTestCsv == null ? "" : pendingSpeedTestCsv;
            pendingSpeedTestCsv = null;
            io.execute(() -> {
            String message;
                try (var output = java.util.Objects.requireNonNull(getContentResolver().openOutputStream(destination, "wt"));
                     var writer = new java.io.OutputStreamWriter(output, java.nio.charset.StandardCharsets.UTF_8)) {
                    writer.write(csvPayload);
                    message = "Speed tests exported";
                } catch (java.io.IOException | RuntimeException error) {
                    message = "Could not export speed tests";
                }
                String outcome = message;
                runOnUiThread(() -> Toast.makeText(this, outcome, Toast.LENGTH_SHORT).show());
            });
            return;
        }
        if (request != EXPORT_HISTORY) return;
        android.net.Uri destination = data.getData();
        io.execute(() -> {
            String message;
            try (var output = java.util.Objects.requireNonNull(getContentResolver().openOutputStream(destination, "wt"));
                 var writer = new java.io.OutputStreamWriter(output, java.nio.charset.StandardCharsets.UTF_8)) {
                writer.write(ActivityData.csv("start_utc", "event", "event_type", "old_state", "new_state",
                        "subscription_id", "source", "incident_id", "end_utc", "suppression_reason"));
                for (History.Entry entry : History.get(this).recent()) {
                    writer.write(ActivityData.csv(java.time.Instant.ofEpochMilli(entry.time()).toString(), entry.title(),
                            entry.eventType(), entry.oldState(), entry.newState(),
                            entry.subscription() == null ? null : Integer.toString(entry.subscription()),
                            entry.source(), entry.incidentId(),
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
        if (java.util.Arrays.asList(CATEGORY_NAMES).contains(title)) {
            ImageView icon = new ImageView(this);
            int index = java.util.Arrays.asList(CATEGORY_NAMES).indexOf(title);
            icon.setImageResource(new int[]{R.drawable.ic_set_monitoring, R.drawable.ic_set_alerts, R.drawable.ic_signal, R.drawable.ic_set_quiet, R.drawable.ic_set_data, R.drawable.ic_tool_signal, R.drawable.ic_set_privacy, R.drawable.ic_tool_check, R.drawable.ic_set_about}[index]);
            icon.setImageTintList(android.content.res.ColorStateList.valueOf(accent));
            icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            LinearLayout.LayoutParams iconSlot = new LinearLayout.LayoutParams(dp(24), dp(24)); iconSlot.setMarginEnd(dp(12)); row.addView(icon, iconSlot);
        }
        LinearLayout textCol = column();
        label(textCol, categoryLabel(title), 16, ink, true);
        if (subtitle != null && !subtitle.isEmpty()) {
            gap(textCol, 2);
            label(textCol, subtitle, 13, muted, false);
        }
        row.addView(textCol, new LinearLayout.LayoutParams(0, -2, 1));
        MaterialSwitch control = new MaterialSwitch(this);
        control.setChecked(GuardService.settings(this).getBoolean(key, initial));
        control.setContentDescription(title);
        control.setMinHeight(dp(48));
        int[][] states = {{android.R.attr.state_checked}, {}};
        control.setThumbTintList(new android.content.res.ColorStateList(states, new int[]{onAccent, muted}));
        control.setTrackTintList(new android.content.res.ColorStateList(states, new int[]{accent, hairline}));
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
        UiComponents.dialogBuilder(this).setTitle(getString(R.string.polish_047)).setItems(options, (dialog, index) ->
                send(GuardService.PAUSE, index == 3 ? Long.MAX_VALUE : System.currentTimeMillis() + minutes[index] * 60000L))
                .setNegativeButton(getString(R.string.polish_054), null).show();
    }
    private void requestStart() {
        if (!getPackageManager().hasSystemFeature(PackageManager.FEATURE_TELEPHONY)) {
            Toast.makeText(this, "Cellular monitoring requires a phone with a mobile radio.", Toast.LENGTH_LONG).show();
            return;
        }
        if (checkSelfPermission(Manifest.permission.READ_PHONE_STATE) != PackageManager.PERMISSION_GRANTED) {
            UiComponents.dialogBuilder(this).setTitle("Phone access for monitoring")
                    .setMessage("Phone state access lets 5G Guard read Android-reported cellular status, identify the active data SIM where available, and suppress alerts during supported calls. The readings stay on this device. Monitoring cannot start without this access.")
                    .setPositiveButton("Continue", (d, w) -> requestPermissions(new String[]{Manifest.permission.READ_PHONE_STATE}, 1))
                    .setNegativeButton(getString(R.string.polish_054), null).show();
        } else requestNotifications();
    }
    private void requestNotifications() {
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                && !GuardService.settings(this).getBoolean("notificationAsked", false)) {
            GuardService.settings(this).edit().putBoolean("notificationAsked", true).apply();
            UiComponents.dialogBuilder(this).setTitle("Notifications")
                    .setMessage("Notifications show fallback and recovery alerts plus the ongoing monitoring status. You can start without granting this access, but visible alerts will be unavailable. Android controls channel sound, vibration, and Do Not Disturb.")
                    .setPositiveButton("Allow notifications", (d, w) -> requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 2))
                    .setNegativeButton("Start without alerts", (d, w) -> send(GuardService.START, 0)).show();
        } else send(GuardService.START, 0);
    }
    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(requestCode, permissions, results);
        if (requestCode == 2) send(GuardService.START, 0);
        else if (requestCode == 1 && results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) requestNotifications();
        else if (requestCode == 1) UiComponents.dialogBuilder(this).setTitle("Phone access needed")
                .setMessage("5G Guard uses phone access to observe the active data SIM and reported network changes.")
                .setNegativeButton(getString(R.string.polish_054), null).setPositiveButton("App settings", (dialog, index) ->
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
    private LinearLayout column() { return UiComponents.column(this); }
    private LinearLayout card() { return cardInto(page); }
    private LinearLayout cardInto(LinearLayout parent) {
        MaterialCardView cardView = new MaterialCardView(this);
        cardView.setCardBackgroundColor(surface);
        cardView.setRadius(getResources().getDimension(R.dimen.card_radius));
        cardView.setStrokeColor(hairline);
        cardView.setStrokeWidth(dp(1));
        cardView.setCardElevation(0f);
        cardView.setUseCompatPadding(false);
        LinearLayout card = column();
        card.setPadding(dp(16), dp(16), dp(16), dp(16));
        cardView.addView(card, new LinearLayout.LayoutParams(-1, -2));
        parent.addView(cardView, new LinearLayout.LayoutParams(-1, -2));
        return card;
    }

    private void divider(LinearLayout parent) {
        View line = new View(this);
        line.setBackgroundColor(hairline);
        parent.addView(line, new LinearLayout.LayoutParams(-1, Math.max(1, dp(1))));
    }
    private TextView label(LinearLayout parent, String text, int size, int color, boolean bold) {
        TextView view = UiComponents.text(this, text, size, color, bold);
        parent.addView(view, new LinearLayout.LayoutParams(-1, -2));
        return view;
    }
    private void gap(LinearLayout parent, int dp) { parent.addView(new Space(this), new LinearLayout.LayoutParams(1, dp(dp))); }
    private GradientDrawable background(int color) {
        return UiComponents.surface(this, color);
    }
    private Button action(String text, boolean primary, Runnable callback) {
        MaterialButton view = new MaterialButton(this, null,
                primary ? com.google.android.material.R.attr.materialButtonStyle
                        : com.google.android.material.R.attr.materialButtonOutlinedStyle);
        view.setText(text);
        view.setAllCaps(false);
        view.setTextSize(16);
        view.setTypeface(UiComponents.typeface(true, false));
        view.setMinHeight(dp(52));
        view.setPadding(dp(16), dp(12), dp(16), dp(12));
        view.setCornerRadius(Math.round(getResources().getDimension(R.dimen.control_radius)));
        view.setTextColor(primary ? onAccent : ink);
        view.setBackgroundTintList(android.content.res.ColorStateList.valueOf(primary ? accent : surface));
        if (!primary) {
            view.setStrokeColor(android.content.res.ColorStateList.valueOf(hairline));
            view.setStrokeWidth(dp(1));
        }
        view.setRippleColor(android.content.res.ColorStateList.valueOf(hairline));
        view.setElevation(0f);
        view.setStateListAnimator(null);
        view.setOnClickListener(ignored -> callback.run());
        return view;
    }
    private Button button(LinearLayout parent, String title, boolean primary, Runnable action) {
        Button button = action(title, primary, action);
        parent.addView(button, new LinearLayout.LayoutParams(-1, -2));
        return button;
    }
    private LinearLayout equalHeightRow() {
        return new LinearLayout(this) {
            @Override protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
                super.onMeasure(widthMeasureSpec, heightMeasureSpec);
                int innerHeight = Math.max(0, getMeasuredHeight() - getPaddingTop() - getPaddingBottom());
                for (int i = 0; i < getChildCount(); i++) {
                    View child = getChildAt(i);
                    if (child.getVisibility() == GONE || child instanceof Space) continue;
                    if (child.getMeasuredHeight() != innerHeight) {
                        child.measure(
                                MeasureSpec.makeMeasureSpec(child.getMeasuredWidth(), MeasureSpec.EXACTLY),
                                MeasureSpec.makeMeasureSpec(innerHeight, MeasureSpec.EXACTLY));
                    }
                }
            }
        };
    }
    private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }
}
