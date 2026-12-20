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
import com.guard5g.budget.PlanInput;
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
    private int tab;
    private volatile int generation;
    private boolean showingAbout;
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
    private boolean showingTools;
    private final java.util.ArrayList<Bundle> origins = new java.util.ArrayList<>();

    // Cross-links can originate from a filtered Activity, a Help topic or a search.
    private void openLinked(Runnable destination) {
        Bundle origin = new Bundle();
        origin.putInt("tab", tab);
        origin.putInt("section", activitySection);
        origin.putInt("detail", activityDetail);
        origin.putBoolean("tools", showingTools);
        origin.putString("category", settingsCategory);
        origin.putInt("help", helpSectionHolder[0]);
        origins.add(origin);
        navigate(() -> {
            showingTools = false;
            activityDetail = 0;
            destination.run();
        });
    }

    private void returnToOrigin() {
        Bundle origin = origins.remove(origins.size() - 1);
        navigate(() -> {
            tab = origin.getInt("tab");
            activitySection = origin.getInt("section");
            activityDetail = origin.getInt("detail");
            showingTools = origin.getBoolean("tools");
            settingsCategory = origin.getString("category", "");
            helpSectionHolder[0] = origin.getInt("help");
        });
    }

    private String route() { return showingSetup ? "setup" : showingAbout ? "about" : speedResultId >= 0 ? "speed:" + speedResultId : speedSetup != null ? "speedTest" : appDetail != null ? "appDetail" : planDraft != null ? (planDraft.getBoolean("review") ? "planReview" : "plan") : selectedIncident != null ? "incident:" + selectedIncident : showingTools || tab == 3 ? "tools" : activityDetail != 0 ? "detail:" + activityDetail : tab == 1 ? "activity:" + activitySection + ":" + allActivity : tab == 2 ? "settings:" + settingsCategory : "home"; }
    private void navigate(Runnable change) {
        if (currentScroll != null) scrollPositions.put(currentRoute, currentScroll.getScrollY());
        change.run(); updateAboutBack(); render();
    }
    private boolean handlesBack() {
        return showingSetup || showingAbout || speedSetup != null || speedResultId >= 0 || appDetail != null || planDraft != null || selectedIncident != null || showingTools || !origins.isEmpty() || activityDetail != 0 || (tab == 1 && allActivity)
                || (tab == 2 && (!settingsCategory.isEmpty() || !settingsSearchQuery.isEmpty()));
    }

    private void navigateBack() {
        View decor = getWindow().getDecorView();
        WindowInsets insets = decor.getRootWindowInsets();
        if (insets != null && insets.isVisible(WindowInsets.Type.ime())) {
            decor.getWindowInsetsController().hide(WindowInsets.Type.ime());
            return;
        }
        if (showingSetup) finishSetup();
        else if (showingAbout) setAbout(false);
        else if (speedResultId >= 0) navigate(() -> speedResultId = -1);
        else if (activeSpeedTest != null) cancelSpeed();
        else if (speedSetup != null && speedSetup.getBoolean("editing")) closeServerEditor();
        else if (speedSetup != null) navigate(() -> speedSetup = null);
        else if (appDetail != null) navigate(() -> appDetail = null);
        else if (planDraft != null) {
            if (planDraft.getBoolean("review")) navigate(() -> planDraft.putBoolean("review", false));
            else if (planDraft.getBoolean("choosing") && !planDraft.getString("type").equals("none")) {
                planDraft.putBoolean("choosing", false); render();
            } else exitPlan();
        }
        else if (selectedIncident != null) navigate(() -> selectedIncident = null);
        else if (!origins.isEmpty()) returnToOrigin();
        else if (showingTools) navigate(() -> showingTools = false);
        else if (activityDetail != 0) navigate(() -> activityDetail = 0);
        else if (tab == 1 && allActivity) navigate(() -> allActivity = false);
        else if (tab == 2 && !settingsCategory.isEmpty()) navigate(() -> settingsCategory = "");
        else if (tab == 2 && !settingsSearchQuery.isEmpty()) navigate(() -> settingsSearchQuery = "");
    }

    private String activityFilter = "All activity";
    private Integer activitySimFilter;
    private AppUsageRepository.TransportFilter usageTransport = AppUsageRepository.TransportFilter.COMBINED;
    private AppUsageRepository.SortOrder usageSort = AppUsageRepository.SortOrder.HIGHEST;
    private boolean usageShowSystem;
    private String usageSearch = "";
    private int usageLimit = 5;
    private int usageDateFilter; // 0=Today, 1=Yesterday, 2=7d, 3=Cycle, 4=Custom
    private long customUsageFrom, customUsageUntil;
    private String pendingAppUsageCsv;
    private String pendingSpeedTestCsv;
    private String pendingSignalCsv;
    private SpeedTestProvider activeSpeedTest;
    private String selectedIncident;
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
    private Button homeData;
    private long lastHomeQuery;
    private boolean homeQueryPending;
    private LinearLayout homeControls;
    private LinearLayout homeRecSlot;
    private TextView detailsCarrier, detailsRadio, detailsSignal, detailsRoaming, detailsFreshness;
    private LinearLayout networkDetailsPanel;
    private Button networkDetailsToggle;
    private boolean networkDetailsExpanded;
    private int activityDetail;
    private static final int[] DETAIL_TITLES = {0, R.string.ux_reliability, R.string.ux_compare,
            R.string.ux_timeline, R.string.ux_signals};
    private TextView budgetSummary;
    private LinearLayout monitorIntro, pauseControls;
    private Button monitorButton, pauseButton, stopSecondaryButton;
    private boolean onboardingChecked;
    private boolean showingSetup, setupReopened, setupHelp;
    private final Runnable updates = () -> { if (tab == 0 && connectionName != null) {
        updateHome();
        if (!homeQueryPending && SystemClock.elapsedRealtime() - lastHomeQuery >= 60000L) loadHomeTodaySummary();
    } };

    @Override public void onCreate(Bundle state) {
        if (GuardService.settings(this).getBoolean(GuardPrefs.KEY_DYNAMIC_COLOR, false)) {
            DynamicColors.applyToActivityIfAvailable(this);
        }
        super.onCreate(state);
        if (state != null) {
            tab = state.getInt("tab");
            showingSetup = state.getBoolean("showingSetup");
            setupReopened = state.getBoolean("setupReopened");
            setupHelp = state.getBoolean("setupHelp");
            onboardingChecked = showingSetup;
            var topics = state.getStringArrayList("expandedHelp");
            if (topics != null) expandedHelpTopics.addAll(topics);
            showingTools = state.getBoolean("tools");
            java.util.ArrayList<Bundle> savedOrigins = state.getParcelableArrayList("origins");
            if (savedOrigins != null) origins.addAll(savedOrigins);
            showingAbout = state.getBoolean("about");
            activityDetail = state.getInt("detail");
            signalTechIdx = state.getInt("signalTech");
            signalMetricIdx = state.getInt("signalMetric");
            heatmapCoverageMode = state.getBoolean("exposure");
            usageDateFilter = state.getInt("usageDate");
            usageTransport = AppUsageRepository.TransportFilter.values()[state.getInt("transport")];
            usageSort = AppUsageRepository.SortOrder.values()[state.getInt("sort")];
            usageShowSystem = state.getBoolean("systemApps");
            usageSearch = state.getString("appQuery", "");
            usageLimit = state.getInt("appLimit", 5);
            customUsageFrom = state.getLong("customFrom");
            customUsageUntil = state.getLong("customUntil");
            if (state.containsKey("simFilter")) activitySimFilter = state.getInt("simFilter");
            activityPeriod = state.getInt("period"); activitySection = state.getInt("section");
            allActivity = state.getBoolean("allActivity"); historyLimit = state.getInt("historyLimit", 20);
            settingsCategory = state.getString("settingsCategory", ""); activityFilter = state.getString("filter", "All");
            settingsSearchQuery = state.getString("settingsSearchQuery", "");
            helpSectionHolder[0] = state.getInt("helpSection", 0);
            helpQueryHolder[0] = state.getString("helpQuery", "");
            speedFilterIdx = state.getInt("speedFilter");
            speedResultId = state.getLong("speedResult", -1);
            speedSetup = state.getBundle("speedSetup");
            appDetail = state.getBundle("appDetail");
            planDraft = state.getBundle("planDraft");
            selectedIncident = state.getString("incident");
            incidentSearch = state.getString("incidentSearch", "");
            android.os.Bundle positions = state.getBundle("scrollPositions");
            if (positions != null) for (String key : positions.keySet()) scrollPositions.put(key, positions.getInt(key));
            updateAboutBack();
        }
    }
    @Override protected void onSaveInstanceState(Bundle state) {
        state.putInt("tab", tab);
        state.putBoolean("showingSetup", showingSetup);
        state.putBoolean("setupReopened", setupReopened);
        state.putBoolean("setupHelp", setupHelp);
        state.putStringArrayList("expandedHelp", new java.util.ArrayList<>(expandedHelpTopics));
        state.putBoolean("tools", showingTools);
        state.putParcelableArrayList("origins", new java.util.ArrayList<>(origins));
        state.putBoolean("about", showingAbout);
        state.putInt("detail", activityDetail);
        state.putInt("signalTech", signalTechIdx);
        state.putInt("signalMetric", signalMetricIdx);
        state.putBoolean("exposure", heatmapCoverageMode);
        state.putInt("usageDate", usageDateFilter);
        state.putInt("transport", usageTransport.ordinal());
        state.putInt("sort", usageSort.ordinal());
        state.putBoolean("systemApps", usageShowSystem);
        state.putString("appQuery", usageSearch);
        state.putInt("appLimit", usageLimit);
        state.putLong("customFrom", customUsageFrom);
        state.putLong("customUntil", customUsageUntil);
        if (activitySimFilter != null) state.putInt("simFilter", activitySimFilter);
        state.putInt("period", activityPeriod); state.putInt("section", activitySection);
        state.putBoolean("allActivity", allActivity); state.putInt("historyLimit", historyLimit);
        state.putString("settingsCategory", settingsCategory); state.putString("filter", activityFilter);
        state.putString("settingsSearchQuery", settingsSearchQuery);
        state.putInt("helpSection", helpSectionHolder[0]);
        state.putString("helpQuery", helpQueryHolder[0]);
        state.putInt("speedFilter", speedFilterIdx);
        state.putLong("speedResult", speedResultId);
        if (speedSetup != null) {
            Bundle copy = new Bundle(speedSetup);
            if (activeSpeedTest != null) copy.putBoolean("interrupted", true);
            state.putBundle("speedSetup", copy);
        }
        state.putBundle("appDetail", appDetail);
        state.putBundle("planDraft", planDraft);
        state.putString("incident", selectedIncident);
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
        runIo(this::recoverInterruptedRestoreIfNeeded);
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
        generation++;
        if (currentCheck != null) currentCheck.cancel();
        cancelSpeed();
        stopLiveTraffic();
        if (updateController != null) updateController.cancel();
        com.guard5g.ui.UiComponents.dismissTrackedDialogs(this);
        io.shutdown();
        diagnostics.shutdownNow();
        super.onDestroy();
    }

    private void runIo(Runnable task) {
        if (isDestroyed() || isFinishing() || io.isShutdown()) return;
        try {
            io.execute(task);
        } catch (java.util.concurrent.RejectedExecutionException ignored) {
        }
    }

    private void render() {
        if (isDestroyed() || isFinishing() || io.isShutdown()) return;
        generation++;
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
        boolean replacingEditor = getCurrentFocus() instanceof EditText;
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
        // Give the input method a non-editor target when replacing a search form.
        // Otherwise Tab may reopen the keyboard for a detached editor.
        if (replacingEditor) {
            scroll.setFocusableInTouchMode(true);
            scroll.requestFocus();
        }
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

        if (showingSetup) {
            shell.addView(mainHost, new LinearLayout.LayoutParams(-1, -1));
            setupScreen();
            return;
        }
        if (showingAbout) {
            shell.addView(mainHost, new LinearLayout.LayoutParams(-1, -1));
            about();
            return;
        }
        connectionName = null; connectionTransport = null; connectionSignal = null; budgetSummary = null;
        homeTodaySummary = null; homeData = null; homeQueryPending = false; homeRecSlot = null;
        if (speedResultId >= 0 || speedSetup != null) {
            shell.addView(mainHost, new LinearLayout.LayoutParams(-1, -1));
            if (speedResultId >= 0) speedResult();
            else speedScreen();
            return;
        }
        if (appDetail != null) {
            shell.addView(mainHost, new LinearLayout.LayoutParams(-1, -1));
            secondaryHeading(R.string.ux_app_details);
            appDetails();
            return;
        }
        if (planDraft != null) {
            shell.addView(mainHost, new LinearLayout.LayoutParams(-1, -1));
            planScreen();
            return;
        }
        if (selectedIncident != null) {
            shell.addView(mainHost, new LinearLayout.LayoutParams(-1, -1));
            secondaryHeading(R.string.ux_event_detail);
            // Loading and filtering replace the timeline, never the navigation bar.
            LinearLayout timeline = column();
            page.addView(timeline, new LinearLayout.LayoutParams(-1, -2));
            loadIncidents(timeline);
            return;
        }
        if (showingTools) {
            shell.addView(mainHost, new LinearLayout.LayoutParams(-1, -1));
            toolsDirectory(false);
            return;
        }
        if (tab == 0) home();
        else if (tab == 1) activity();
        else if (tab == 3) toolsDirectory(true);
        else settings();

        if (activityDetail != 0) {
            shell.addView(mainHost, new LinearLayout.LayoutParams(-1, -1));
            return;
        }
        String[] names = {getString(R.string.nav_home), getString(R.string.nav_activity), getString(R.string.nav_tools), getString(R.string.nav_settings)};
        int[] icons = {R.drawable.ic_nav_home, R.drawable.ic_nav_activity, R.drawable.ic_nav_tools, R.drawable.ic_nav_settings};
        int[] tabIds = {0, 1, 3, 2};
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
            android.view.MenuItem mi = menu.add(0, tabIds[index] + 1, index, names[index]);
            mi.setIcon(icons[index]);
        }
        navBar.setSelectedItemId(tab + 1);
        navBar.setOnItemSelectedListener(item -> {
            int destination = item.getItemId() - 1;
            if (destination >= 0 && destination < 4 && tab != destination) {
                navigate(() -> { origins.clear(); tab = destination; });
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

    private boolean canPairSections() {
        var config = getResources().getConfiguration();
        int rail = UiComponents.useNavigationRail(config.screenWidthDp) ? 85 : 0;
        int padding = getResources().getDimensionPixelSize(R.dimen.page_padding);
        int available = dp(Math.min(config.screenWidthDp - rail, rail == 0 ? 640 : 840)) - 2 * padding;
        return available >= dp(16) + 2 * dp(Math.round(300 * Math.max(1f, config.fontScale)));
    }

    private void arrangeSections(LinearLayout parent, LinearLayout first, LinearLayout second) {
        if (canPairSections()) {
            LinearLayout spread = new LinearLayout(this);
            parent.addView(spread);
            spread.addView(first, new LinearLayout.LayoutParams(0, -2, 1));
            spread.addView(new Space(this), new LinearLayout.LayoutParams(dp(16), 1));
            spread.addView(second, new LinearLayout.LayoutParams(0, -2, 1));
        } else {
            parent.addView(first);
            parent.addView(second);
        }
    }

    private void home() {
        var prefs = GuardService.settings(this);
        boolean compact = prefs.getBoolean(GuardPrefs.KEY_HOME_COMPACT, false);
        boolean showToday = prefs.getBoolean(GuardPrefs.KEY_HOME_SHOW_TODAY, true);
        boolean showBudget = prefs.getBoolean(GuardPrefs.KEY_HOME_SHOW_BUDGET, true);

        LinearLayout header = equalHeightRow();
        page.addView(header);
        header.addView(UiComponents.text(this, "5G Guard", 22, ink, true), new LinearLayout.LayoutParams(0,-2,1));
        header.addView(textAction(R.string.ux_help, () -> executeHelpAction(HelpTopicRegistry.Action.HELP_CENTER)));
        LinearLayout main = column();
        LinearLayout today = column();
        arrangeSections(page, main, today);
        LinearLayout card = column();
        main.addView(card);
        card.setBackground(UiComponents.cardDrawable(this, surface, hairline, 22f));
        card.setPadding(dp(16), dp(14), dp(16), dp(16));
        LinearLayout state = new LinearLayout(this);
        state.setGravity(Gravity.CENTER_VERTICAL);
        card.addView(state);
        connectionCaption = UiComponents.text(this, "", 13, accent, true);
        state.addView(connectionCaption, new LinearLayout.LayoutParams(0,-2,1));
        networkDetailsToggle = textAction(R.string.ux_details, () -> {
            networkDetailsExpanded = !networkDetailsExpanded;
            updateHome();
        });
        state.addView(networkDetailsToggle);
        connectionName = label(card, "", compact ? 22 : 26, ink, true);
        connectionSignal = label(card, "", 14, ink, false);
        connectionTransport = label(card, "", 14, muted, false);
        connectionStatus = label(card, "", 14, muted, false);
        monitorIntro = column();
        card.addView(monitorIntro);
        gap(monitorIntro, 4);
        label(monitorIntro, getString(R.string.home_monitor_intro), 14, muted, false);
        gap(card, 12);
        homeControls = new LinearLayout(this);
        homeControls.setGravity(Gravity.CENTER_VERTICAL);
        card.addView(homeControls);
        monitorButton = action("", true, () -> {
            if (!GuardService.running) requestStart();
            else if (GuardService.pauseUntil(this) > System.currentTimeMillis()) send(GuardService.RESUME, 0);
            else pauseOptions();
        });
        homeControls.addView(monitorButton, new LinearLayout.LayoutParams(0,-2,1));
        pauseControls = column();
        homeControls.addView(pauseControls);
        stopSecondaryButton = textAction(R.string.notif_action_stop, () -> send(GuardService.STOP, 0));
        pauseControls.addView(stopSecondaryButton);
        healthTitle = label(card, "", 14, ink, true);
        healthActionBtn = textAction(R.string.action_review, () -> {});
        card.addView(healthActionBtn);
        homeRecSlot = column();
        main.addView(homeRecSlot);

        if (showToday) {
            gap(today, 12);
            LinearLayout todayCard = column();
            todayCard.setBackground(UiComponents.cardDrawable(this, surface, hairline, 20f));
            todayCard.setPadding(dp(16), dp(12), dp(16), dp(12));
            today.addView(todayCard);
            LinearLayout heading = new LinearLayout(this);
            heading.setGravity(Gravity.CENTER_VERTICAL);
            todayCard.addView(heading);
            heading.addView(UiComponents.text(this, getString(R.string.polish_004), 18, ink, true),
                    new LinearLayout.LayoutParams(0,-2,1));
            heading.addView(textAction(R.string.nav_activity, () -> openLinked(() -> {
                tab = 1; activityPeriod = 0; activitySection = 0; allActivity = false;
            })));
            homeTodaySummary = label(todayCard, "", 15, ink, false);
            gap(todayCard, 6);
            divider(todayCard);
            homeData = textAction(R.string.polish_001, this::openTodayUsage);
            homeData.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
            homeData.setTextColor(ink);
            homeData.setTextSize(14);
            homeData.setPaddingRelative(0, dp(8), 0, dp(4));
            todayCard.addView(homeData, new LinearLayout.LayoutParams(-1,-2));
        }
        if (showBudget) {
            budgetSummary = label(today, "", 14, muted, false);
            budgetSummary.setMinHeight(dp(48));
            budgetSummary.setGravity(Gravity.CENTER_VERTICAL);
            budgetSummary.setFocusable(true);
            budgetSummary.setOnClickListener(v -> openTodayUsage());
        }
        gap(today, 12);
        LinearLayout toolsHeading = column();
        today.addView(toolsHeading);
        buildTools(toolsHeading);
        gap(today, 10);
        Button allToolsBtn = action(getString(R.string.ux_tools), false, this::showAllToolsHub);
        today.addView(allToolsBtn, new LinearLayout.LayoutParams(-1,-2));
        loadHomeTodaySummary();
        LinearLayout detailsCard = card;
        networkDetailsPanel = column();
        detailsCard.addView(networkDetailsPanel);
        healthDetail = label(networkDetailsPanel, "", 14, muted, false);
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
        button(networkDetailsPanel, getString(R.string.ux_flow_connection), false,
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
            scroll.post(() -> toolsHeading.requestRectangleOnScreen(new android.graphics.Rect(0,0,toolsHeading.getWidth(),toolsHeading.getHeight())));
        }
    }

    private void loadHomeTodaySummary() {
        homeQueryPending = true;
        lastHomeQuery = SystemClock.elapsedRealtime();
        int revision = generation;
        runIo(() -> {
            try {
                long from = Usage.periodStart(java.time.ZonedDateTime.now(), 0).toInstant().toEpochMilli();
                long now = System.currentTimeMillis();
                var historyDb = History.get(this);
                if (revision != generation) return;
                var intervals = historyDb.observations(from, now);
                var summary = historyDb.summarizeWindow(from, now, null, intervals);
                var events = historyDb.analyticsEvents(from, now);
                var stability = StabilityAnalytics.compute(summary, intervals, events, from, now, java.time.ZoneId.systemDefault());
                var reliability = MonitoringReliability.summarize(summary, events, Math.max(1L, now - from));
                var prefs = GuardService.settings(this);
                var plan = MobilePlanStore.load(prefs);
                var recs = prefs.getBoolean("showAdaptiveTips", true)
                        ? AdaptiveRecommendations.evaluate(stability, reliability, plan, prefs.getInt(GuardPrefs.KEY_DROP_SECONDS, 5))
                        : java.util.List.<AdaptiveRecommendations.Recommendation>of();
                var suggestions = AdaptiveRecommendations.identify(recs, events, plan.startEpochDay());
                String share = stability.observedMobileMs() == 0 ? getString(R.string.ux_empty)
                        : getString(R.string.ux_share, Math.round(stability.mobileFiveGSharePercent()));
                String text = share + "\n" + getString(R.string.ux_coverage,
                        Math.round(stability.coveragePercent()), stability.fallbackCount());
                var reading = Usage.readRange(this, from, now);
                long total = reading.mobile() == null || reading.wifi() == null ? -1
                        : ActivityData.totalTrafficBytes(reading.mobile(), reading.wifi());
                String data = getString(R.string.ux_data, total < 0 ? getString(R.string.ux_unknown) : bytes(total));
                String checked = getString(R.string.ux_source, DateFormat.getTimeInstance(DateFormat.SHORT).format(new Date(now)));
                runOnUiThread(() -> {
                    if (revision != generation || isDestroyed()) return;
                    homeQueryPending = false;
                    if (homeTodaySummary != null) {
                        setTextIfChanged(homeTodaySummary, text);
                        setTextIfChanged(homeData, total < 0 ? data : data + " · " + checked);
                    }
                    showHomeSuggestion(suggestions);
                });
            } catch (RuntimeException ignored) {
                runOnUiThread(() -> {
                    if (revision == generation && !isDestroyed()) {
                        homeQueryPending = false;
                        if (homeTodaySummary == null) return;
                        setTextIfChanged(homeTodaySummary, getString(R.string.ux_unknown));
                        setTextIfChanged(homeData, getString(R.string.ux_data, getString(R.string.ux_unknown)));
                    }
                });
            }
        });
    }

    private void showHomeSuggestion(java.util.List<AdaptiveRecommendations.Suggestion> suggestions) {
        if (homeRecSlot == null) return;
        homeRecSlot.removeAllViews();
        var prefs = GuardService.settings(this);
        for (var suggestion : suggestions) {
            if (prefs.getLong(suggestion.key(), Long.MIN_VALUE) == suggestion.identity()) continue;
            String target = suggestion.recommendation().actionTarget();
            int title = switch (target) {
                case "alerts_timing" -> R.string.ux_dips;
                case "monitoring_battery" -> R.string.ux_gaps;
                default -> R.string.ux_limit;
            };
            LinearLayout actions = new LinearLayout(this);
            actions.addView(textAction(title, () -> {
                if ("alerts_timing".equals(target)) executeHelpAction(HelpTopicRegistry.Action.ALERTS);
                else if ("monitoring_battery".equals(target)) showDiagnostics();
                else executeHelpAction(HelpTopicRegistry.Action.MOBILE_PLAN);
            }), new LinearLayout.LayoutParams(0, -2, 1));
            actions.addView(textAction(R.string.action_dismiss, () -> {
                prefs.edit().putLong(suggestion.key(), suggestion.identity()).apply();
                showHomeSuggestion(suggestions);
            }));
            homeRecSlot.addView(actions);
            break;
        }
    }

    private void showRecoveryGuideFromIntent() {
        Intent intent = getIntent();
        if (handlingRecoveryGuide || intent == null || !ACTION_RECOVERY_GUIDE.equals(intent.getAction())) return;
        handlingRecoveryGuide = true;
        String incident = intent.getDataString();
        setIntent(new Intent(this, MainActivity.class));
        if (!GuardService.isCurrentCheckIn(incident)) {
            showRecoveryGuideDialog(UiComponents.dialogBuilder(this).setTitle(R.string.ux_old_alert)
                .setMessage(R.string.ux_old_alert_body)
                .setPositiveButton(getString(R.string.polish_052), null).create());
            return;
        }
        String linkedIncident = android.net.Uri.parse(incident).getLastPathSegment();
        runIo(() -> {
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
        showRecoveryGuideDialog(UiComponents.dialogBuilder(this).setTitle(R.string.ux_manual_title)
                .setMessage(R.string.ux_manual_body)
                .setPositiveButton(getString(R.string.polish_071), (dialog, which) -> {
                    recordIncidentAction("Recovery network settings opened", "recovery_guide", linkedIncident);
                    systemSettings(Settings.ACTION_DATA_ROAMING_SETTINGS, Settings.ACTION_WIRELESS_SETTINGS);
                })
                .setNegativeButton(R.string.ux_later, null).create());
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
        runIo(() -> {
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
        NetworkSnapshot snap = GuardService.snapshot;
        var prefs = GuardService.settings(this);
        var health = evaluateMonitoringHealth(prefs, nowWall, nowElapsed);
        int index = health.state().ordinal();
        String state = getResources().getStringArray(R.array.health_titles)[index];
        setTextIfChanged(connectionCaption, running ? getString(R.string.home_monitoring_active) : state);
        String radio = snap.radioDetail == null ? "" : snap.radioDetail;
        String headline = "No active SIM".equals(snap.carrier) ? getString(R.string.ux_nosim)
                : !NetworkDialogs.current(snap.displayUpdatedElapsed, nowElapsed) ? getString(R.string.ux_unknown)
                : radio.startsWith("5G") ? getString(R.string.ux_radio)
                : radio.startsWith("4G") ? "4G / LTE" : getString(R.string.ux_unknown);
        connectionName.setVisibility(running ? View.VISIBLE : View.GONE);
        setTextIfChanged(connectionName, headline);
        connectionStatus.setVisibility(paused ? View.VISIBLE : View.GONE);
        if (paused) setTextIfChanged(connectionStatus, getString(R.string.home_monitoring_paused,
                DateFormat.getTimeInstance(DateFormat.SHORT).format(new Date(GuardService.pauseUntil(this)))));
        if (connectionTransport != null) {
            var transport = NetworkIntelligence.inspect(getSystemService(android.net.ConnectivityManager.class));
            String internetText = !transport.internetCapability()
                    ? getString(R.string.home_internet_none)
                    : getString(transport.validated() ? R.string.home_internet_via_checked : R.string.home_internet_via_unchecked,
                    NetworkDialogs.transportLabel(this, transport.activeTransport()));
            setTextIfChanged(connectionTransport, internetText);
        }
        if (connectionSignal != null) {
            if (!running) {
                connectionSignal.setVisibility(View.GONE);
            } else {
                connectionSignal.setVisibility(View.VISIBLE);
                var sigQuality = SignalQualityEvaluator.evaluate(snap, nowElapsed, 120_000L);
                int quality = switch (sigQuality.quality()) {
                    case STRONG -> R.string.ux_strong;
                    case GOOD -> R.string.ux_good;
                    case FAIR -> R.string.ux_fair;
                    case WEAK -> R.string.ux_weak;
                    case STALE -> R.string.ux_stale;
                    default -> R.string.home_signal_unavailable;
                };
                String tech = switch (snap.signalSource) {
                    case LTE -> " · LTE";
                    case NR_SS -> " · NR SS";
                    case NR_CSI -> " · NR CSI";
                    default -> "";
                };
                setTextIfChanged(connectionSignal, getString(quality) + tech);
            }
        }
        boolean warning = health.severity() == MonitoringHealth.Severity.ACTION_REQUIRED
                || health.severity() == MonitoringHealth.Severity.WARNING;
        homeRecSlot.setVisibility(warning ? View.GONE : View.VISIBLE);
        healthTitle.setVisibility(warning && running ? View.VISIBLE : View.GONE);
        boolean resumeFromHero = !running && health.actionType() == MonitoringHealth.ActionType.RESUME_MONITORING;
        setTextIfChanged(monitorButton, resumeFromHero ? getString(R.string.action_resume_monitoring)
                : !running ? getString(R.string.action_start_monitoring)
                : paused ? getString(R.string.action_resume_alerts) : getString(R.string.action_pause_alerts));
        if (healthTitle != null && healthDetail != null && healthActionBtn != null) {
            int healthIndex = health.state().ordinal();
            setTextIfChanged(healthTitle, getResources().getStringArray(R.array.health_titles)[healthIndex]);
            setTextIfChanged(healthDetail, getResources().getStringArray(R.array.health_details)[healthIndex]);
            if (!running || paused && health.actionType() == MonitoringHealth.ActionType.RESUME_ALERTS || health.actionType() == MonitoringHealth.ActionType.NONE || health.actionLabel() == null) {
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
        if (budgetSummary != null) {
            budgetSummary.setVisibility(daily > 0 || monthly > 0 ? View.VISIBLE : View.GONE);
            String dailyText = daily > 0 ? getString(R.string.ux_daily, daily) : "";
            String cycleText = monthly > 0 ? getString(R.string.ux_monthly, monthly) : "";
            setTextIfChanged(budgetSummary, dailyText + (daily > 0 && monthly > 0 ? " · " : "") + cycleText);
        }
        monitorIntro.setVisibility(running ? View.GONE : View.VISIBLE);
        pauseControls.setVisibility(running ? View.VISIBLE : View.GONE);
        if (networkDetailsToggle != null) {
            setTextIfChanged(networkDetailsToggle, networkDetailsExpanded ? getString(R.string.polish_024) : getString(R.string.ux_details));
        }
        if (networkDetailsPanel != null) {
            networkDetailsPanel.setVisibility(networkDetailsExpanded ? View.VISIBLE : View.GONE);
            if (networkDetailsExpanded) {
                var sigQuality = SignalQualityEvaluator.evaluate(snap, nowElapsed, 120_000L);
                String qualTag = GuardWidgetProvider.localizedQuality(this, sigQuality.quality())
                        + " (" + NetworkDialogs.source(this, snap, nowElapsed) + ")";
                setTextIfChanged(detailsCarrier, getString(R.string.ux_net_carrier) + " · " + (running ? snap.carrier : getString(R.string.ux_diag_off)));
                setTextIfChanged(detailsRadio, getString(R.string.ux_net_radio) + " · " + (running && NetworkDialogs.current(snap.displayUpdatedElapsed, nowElapsed) ? snap.radioDetail : getString(R.string.ux_unknown)));
                setTextIfChanged(detailsSignal, getString(R.string.ux_net_signal) + " · " + (running && NetworkDialogs.current(snap.signalUpdatedElapsed, nowElapsed) ? qualTag + " - " + NetworkDialogs.measurements(this, snap) : getString(R.string.ux_unknown)));
                setTextIfChanged(detailsRoaming, getString(R.string.ux_net_roam) + " · " + (running && NetworkDialogs.current(snap.serviceStateUpdatedElapsed, nowElapsed) ? (getString(snap.roaming ? R.string.ux_net_yes : R.string.ux_net_home)) : getString(R.string.ux_unknown)));
                setTextIfChanged(detailsFreshness, getString(R.string.ux_net_fresh) + " · " + (running ? NetworkDialogs.freshness(this, snap, nowElapsed) : getString(R.string.ux_diag_off)));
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
        boolean readingsAvailable = snap.displayUpdatedElapsed > 0 && snap.displayUpdatedElapsed <= nowElapsed;
        boolean readingsStale = NetworkSnapshot.isStale(snap.displayUpdatedElapsed, nowElapsed, 120_000L);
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
                .setMessage(getString(R.string.ux_flow_check_info, ConnectionCheck.ENDPOINT))
                .setNegativeButton(getString(R.string.polish_054), null)
                .setNeutralButton(R.string.tool_speed_title, (dialog, which) -> showSpeedTest())
                .setPositiveButton(getString(R.string.ux_flow_run), (dialog, which) -> runConnectionCheck())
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
                () -> executeHelpAction(HelpTopicRegistry.Action.SIGNAL_HISTORY),
                () -> openLinked(() -> { tab = 2; settingsCategory = CATEGORY_NAMES[7]; helpSectionHolder[0] = 1; helpQueryHolder[0] = ""; }));
        liveTrafficHandler = hRef[0];
        liveTrafficUpdate = rRef[0];
        liveTrafficDialog = dRef[0];
    }

    @Override protected void onPause() {
        if (liveTrafficDialog != null) liveTrafficDialog.dismiss();
        stopLiveTraffic();
        super.onPause();
    }

    private Bundle speedSetup;
    private long speedResultId = -1;
    private TextView speedPhase, speedBytes;
    private Button speedCancel;
    private final java.util.concurrent.atomic.AtomicBoolean acceptingResult = new java.util.concurrent.atomic.AtomicBoolean();

    private void showSpeedTest() {
        if (speedSetup != null || activeSpeedTest != null) return;
        var prefs = GuardService.settings(this);
        Bundle setup = new Bundle();
        setup.putString("url", prefs.getString(GuardPrefs.KEY_SPEED_TEST_SERVER_URL, ""));
        setup.putString("name", prefs.getString(GuardPrefs.KEY_SPEED_TEST_SERVER_NAME, ""));
        setup.putString("origin", setup.getString("url"));
        setup.putString("ping", prefs.getString("speedTestPingPath", "empty.php"));
        setup.putString("down", prefs.getString("speedTestDlPath", "garbage.php?ckSize=64"));
        setup.putString("up", prefs.getString("speedTestUlPath", "empty.php"));
        navigate(() -> speedSetup = setup);
    }

    private void cancelSpeed() {
        if (activeSpeedTest != null && acceptingResult.compareAndSet(true, false)) {
            if (speedPhase != null) speedPhase.setText(R.string.ux_speed_cancel_wait);
            if (speedCancel != null) speedCancel.setEnabled(false);
            activeSpeedTest.cancel();
        }
    }

    private void speedScreen() {
        secondaryHeading(R.string.speedtest_title);
        Bundle setup = speedSetup;
        gap(page, 12);
        String path = NetworkIntelligence.inspect(getSystemService(android.net.ConnectivityManager.class)).activeTransport();
        label(page, NetworkDialogs.transportLabel(this, path), 20, ink, true);
        String url = setup.getString("url", "");
        String name = setup.getString("name", "");
        if (!url.isBlank()) label(page, name.isBlank() ? url : name + " · " + url, 15, muted, false);
        gap(page, 12);
        var modes = SpeedTestProvider.DataMode.values();
        int[] titles = {R.string.ux_saver, R.string.ux_balanced, R.string.ux_full};
        String[] choices = new String[modes.length];
        for (int i = 0; i < modes.length; i++)
            choices[i] = getString(titles[i]) + " · " + Formatters.formatDecimalBytes(modes[i].maxTotalBytes);
        int index = setup.getInt("mode");
        if (activeSpeedTest != null) {
            label(page, choices[index], 16, ink, true);
            gap(page, 16);
            speedPhase = label(page, setup.getString("phase", getString(R.string.speed_checking_response)), 22, ink, true);
            speedPhase.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
            speedBytes = label(page, getString(R.string.speed_transferred,
                    Formatters.formatDecimalBytes(setup.getLong("bytes"))), 15, muted, false);
            ProgressBar progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
            progress.setIndeterminate(true);
            page.addView(progress, new LinearLayout.LayoutParams(-1, dp(16)));
            speedCancel = button(page, getString(R.string.speedtest_cancel), false, this::cancelSpeed);
            speedCancel.setEnabled(acceptingResult.get());
            return;
        }
        if (setup.getBoolean("interrupted")) label(page, getString(R.string.ux_speed_interrupted), 16, ink, true);
        if (setup.getBoolean("cancelled")) label(page, getString(R.string.ux_speed_cancelled), 16, ink, true);
        if (setup.getBoolean("failed")) {
            int message = setup.getBoolean("unsaved") ? R.string.ux_speed_unsaved
                    : setup.getBoolean("tls") ? R.string.ux_speed_cert
                    : setup.getBoolean("routeChanged") ? R.string.ux_speed_changed : R.string.ux_speed_stopped;
            label(page, getString(message), 16, ink, true);
            String detail = setup.getString("reason", "");
            if (!detail.isBlank()) page.addView(textAction(R.string.ux_app_tech, () ->
                    UiComponents.dialogBuilder(this).setTitle(R.string.ux_app_tech).setMessage(detail)
                            .setPositiveButton(R.string.polish_052, null).show()));
        }
        if (setup.getBoolean("editing")) {
            serverEditor(setup);
            return;
        }
        label(page, getString(R.string.ux_speed_mode), 14, muted, false);
        button(page, choices[index], false, () -> UiComponents.dialogBuilder(this)
                .setTitle(R.string.ux_speed_mode)
                .setSingleChoiceItems(choices, index, (dialog, selected) -> {
                    setup.putInt("mode", selected);
                    dialog.dismiss(); render();
                }).setNegativeButton(R.string.action_cancel, null).show());
        gap(page, 12);
        label(page, getString(R.string.ux_speed_disclose), 14, muted, false);
        gap(page, 12);
        Runnable change = () -> { setup.putBoolean("editing", true); render(); };
        if (url.isBlank()) button(page, getString(R.string.ux_speed_select), true, change);
        else {
            button(page, getString(setup.getBoolean("failed") ? R.string.ux_speed_retry : R.string.speedtest_start),
                    true, () -> {
                        try {
                            confirmAndRunSpeedTest(LibreSpeedHttpEngine.normalizeAndValidateServerUrl(url), name, modes[index]);
                        } catch (IllegalArgumentException invalid) {
                            Toast.makeText(this, R.string.ux_speed_url, Toast.LENGTH_LONG).show();
                            change.run();
                        }
                    });
            page.addView(textAction(R.string.speed_change_server, change));
        }
        gap(page, 16);
        settingsRow(page, getString(R.string.ux_speed_history), () -> {
            navigate(() -> speedSetup = null);
            if (tab != 1 || activitySection != 3 || showingTools)
                openLinked(() -> { tab = 1; activitySection = 3; allActivity = false; });
        });
    }

    private void serverEditor(Bundle setup) {
        label(page, getString(R.string.ux_speed_directory), 14, muted, false);
        Button discover = button(page, getString(R.string.speedtest_load_servers), false, () -> {});
        discover.setOnClickListener(view -> {
            discover.setEnabled(false);
            discover.setText(R.string.ux_speed_loading);
            int revision = generation;
            runIo(() -> {
                try {
                    var servers = LibreSpeedDirectory.fetchPublicServers();
                    runOnUiThread(() -> {
                        if (revision != generation || isDestroyed() || isFinishing()) return;
                        discover.setEnabled(true);
                        discover.setText(R.string.speedtest_load_servers);
                        if (servers.isEmpty()) {
                            Toast.makeText(this, R.string.ux_speed_empty, Toast.LENGTH_LONG).show();
                            return;
                        }
                        String[] labels = new String[servers.size()];
                        for (int i = 0; i < labels.length; i++) {
                            var item = servers.get(i);
                            labels[i] = item.name() + (item.sponsorName().isBlank() ? "" : " · " + item.sponsorName());
                        }
                        UiComponents.dialogBuilder(this).setTitle(R.string.polish_069)
                                .setItems(labels, (d, which) -> {
                                    var item = servers.get(which);
                                    selectServer(setup, item.baseUrl(), item.name(), item.pingPath(), item.dlPath(), item.ulPath());
                                }).setNegativeButton(R.string.action_cancel, null).show();
                    });
                } catch (Exception unavailable) {
                    runOnUiThread(() -> {
                        if (revision != generation || isDestroyed() || isFinishing()) return;
                        discover.setEnabled(true);
                        discover.setText(R.string.speedtest_load_servers);
                        Toast.makeText(this, R.string.ux_speed_empty, Toast.LENGTH_LONG).show();
                    });
                }
            });
        });
        gap(page, 12);
        EditText address = serverField(setup, "url", "HTTPS URL");
        EditText title = serverField(setup, "name", getString(R.string.ux_speed_label));
        button(page, getString(R.string.polish_055), true, () -> {
            try {
                String url = LibreSpeedHttpEngine.normalizeAndValidateServerUrl(address.getText().toString());
                boolean original = url.equals(setup.getString("origin"));
                selectServer(setup, url, title.getText().toString().trim(),
                        original ? setup.getString("ping") : "empty.php",
                        original ? setup.getString("down") : "garbage.php?ckSize=64",
                        original ? setup.getString("up") : "empty.php");
            } catch (IllegalArgumentException invalid) {
                address.setError(getString(R.string.ux_speed_url));
                address.requestFocus();
            }
        });
        page.addView(textAction(R.string.action_cancel, this::closeServerEditor));
    }

    private EditText serverField(Bundle setup, String key, String title) {
        var caption = label(page, title, 15, ink, true);
        EditText field = new EditText(this);
        field.setId(View.generateViewId());
        caption.setLabelFor(field.getId());
        field.setTextColor(ink);
        field.setMinHeight(dp(48));
        field.setInputType(android.text.InputType.TYPE_CLASS_TEXT |
                ("url".equals(key) ? android.text.InputType.TYPE_TEXT_VARIATION_URI : 0));
        field.setSingleLine(false);
        field.setMaxLines(4);
        field.setText(setup.getString("draft" + key, setup.getString(key)));
        field.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence text, int start, int count, int after) {}
            public void afterTextChanged(android.text.Editable text) {}
            public void onTextChanged(CharSequence text, int start, int before, int count) {
                setup.putString("draft" + key, text.toString());
            }
        });
        page.addView(field);
        gap(page, 8);
        return field;
    }

    private void closeServerEditor() {
        speedSetup.remove("drafturl");
        speedSetup.remove("draftname");
        speedSetup.putBoolean("editing", false);
        render();
    }

    private void selectServer(Bundle setup, String url, String name, String ping, String down, String up) {
        String normalized;
        try { normalized = LibreSpeedHttpEngine.normalizeAndValidateServerUrl(url); }
        catch (IllegalArgumentException invalid) {
            Toast.makeText(this, R.string.ux_speed_url, Toast.LENGTH_LONG).show();
            return;
        }
        setup.putString("url", normalized);
        setup.putString("origin", normalized);
        setup.putString("name", name);
        setup.putString("ping", ping);
        setup.putString("down", down);
        setup.putString("up", up);
        GuardService.settings(this).edit().putString(GuardPrefs.KEY_SPEED_TEST_SERVER_URL, normalized)
                .putString(GuardPrefs.KEY_SPEED_TEST_SERVER_NAME, name).putString("speedTestPingPath", ping)
                .putString("speedTestDlPath", down).putString("speedTestUlPath", up).apply();
        closeServerEditor();
    }

    private void confirmAndRunSpeedTest(String serverUrl, String serverName, SpeedTestProvider.DataMode mode) {
        var cm = getSystemService(android.net.ConnectivityManager.class);
        var caps = cm != null ? cm.getNetworkCapabilities(cm.getActiveNetwork()) : null;
        boolean onMobile = caps != null && caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_CELLULAR);
        if (onMobile && mode != SpeedTestProvider.DataMode.DATA_SAVER) {
            UiComponents.dialogBuilder(this)
                    .setTitle(R.string.ux_speed_confirm)
                    .setMessage(getString(R.string.ux_speed_cost, NetworkDialogs.modeName(this, mode.label),
                            Formatters.formatDecimalBytes(mode.maxTotalBytes), serverUrl))
                    .setPositiveButton(R.string.speedtest_start, (d, w) -> executeSpeedTest(serverUrl, serverName, mode))
                    .setNegativeButton(getString(R.string.polish_054), null)
                    .show();
        } else {
            executeSpeedTest(serverUrl, serverName, mode);
        }
    }

    private void executeSpeedTest(String serverUrl, String serverName, SpeedTestProvider.DataMode mode) {
        if (activeSpeedTest != null || speedSetup == null) return;
        var engine = new LibreSpeedHttpEngine();
        var cm = getSystemService(android.net.ConnectivityManager.class);
        String path = NetworkIntelligence.inspect(cm).activeTransport();
        var snap = GuardService.snapshot;
        String carrier = snap.monitoring && path.startsWith("Cellular") ? snap.carrier : "";
        Bundle setup = speedSetup;
        String ping = setup.getString("ping"), down = setup.getString("down"), up = setup.getString("up");
        setup.remove("failed");
        setup.remove("cancelled");
        setup.remove("interrupted");
        setup.remove("phase");
        setup.remove("bytes");
        activeSpeedTest = engine;
        acceptingResult.set(true);
        render();
        runIo(() -> {
            boolean saving = false;
            try {
                // Limit UI work on fast connections without skipping any phase transition.
                long[] nextUpdate = {0L};
                SpeedTestProvider.Phase[] previousPhase = {null};
                var result = engine.run(cm, serverUrl, serverName, ping, down, up, path, carrier, mode, progress -> {
                        long now = android.os.SystemClock.elapsedRealtime();
                        if (progress.phase() == previousPhase[0] && now < nextUpdate[0]) return;
                        previousPhase[0] = progress.phase();
                        nextUpdate[0] = now + 200;
                        runOnUiThread(() -> {
                            if (isDestroyed() || activeSpeedTest != engine || !acceptingResult.get()) return;
                            String phase = switch (progress.phase()) {
                                case LATENCY -> progress.latencyMs() == null ? getString(R.string.speed_checking_response)
                                        : getString(R.string.speed_checking_response) + String.format(
                                                java.util.Locale.getDefault(), " %.1f ms", progress.latencyMs());
                                case DOWNLOAD, UPLOAD -> getString(R.string.speed_phase_rate,
                                        getString(progress.phase() == SpeedTestProvider.Phase.DOWNLOAD
                                                ? R.string.ux_speed_down : R.string.ux_speed_up),
                                        Formatters.formatSpeedMbps(progress.currentMbps()));
                                default -> null;
                            };
                            if (phase == null) return;
                            setup.putString("phase", phase);
                            setup.putLong("bytes", progress.bytesTransferred());
                            speedPhase.setText(phase);
                            speedBytes.setText(getString(R.string.speed_transferred,
                                    Formatters.formatDecimalBytes(progress.bytesTransferred())));
                        });
                });
                if (!acceptingResult.compareAndSet(true, false)) throw new java.util.concurrent.CancellationException();
                saving = true;
                runOnUiThread(() -> {
                    if (isDestroyed() || activeSpeedTest != engine) return;
                    speedCancel.setEnabled(false);
                    speedPhase.setText(R.string.ux_speed_saving);
                    speedBytes.setText(getString(R.string.speed_transferred, Formatters.formatDecimalBytes(result.bytesTransferred())));
                });
                long id = History.get(this).addSpeedTest(result);
                runOnUiThread(() -> {
                    if (isDestroyed() || activeSpeedTest != engine) return;
                    activeSpeedTest = null;
                    navigate(() -> speedResultId = id);
                });
            } catch (Exception error) {
                boolean unsaved = saving;
                boolean cancelled = !saving && !acceptingResult.getAndSet(false);
                runOnUiThread(() -> {
                    if (isDestroyed() || activeSpeedTest != engine) return;
                    activeSpeedTest = null;
                    setup.putBoolean("cancelled", cancelled);
                    setup.putBoolean("failed", !cancelled);
                    setup.putBoolean("unsaved", unsaved);
                    setup.putBoolean("tls", error instanceof javax.net.ssl.SSLException);
                    setup.putBoolean("routeChanged", error instanceof LibreSpeedHttpEngine.RouteChangedException);
                    setup.putString("reason", unsaved || cancelled || error.getMessage() == null ? "" : error.getMessage());
                    render();
                });
            }
        });
    }

    private void speedResult() {
        secondaryHeading(R.string.ux_speed_result);
        int revision = generation;
        long id = speedResultId;
        LinearLayout details = column();
        page.addView(details);
        label(details, getString(R.string.ux_speed_loading), 15, muted, false);
        runIo(() -> {
            try {
                var record = History.get(this).speedTest(id);
                runOnUiThread(() -> {
                    if (isDestroyed() || revision != generation) return;
                    details.removeAllViews();
                    if (record == null) label(details, getString(R.string.ux_unknown), 16, muted, false);
                    else renderSpeedResult(details, record);
                    restoreLoadedScroll();
                });
            } catch (RuntimeException unavailable) {
                showLoadError(details, revision, getString(R.string.ux_event_error));
            }
        });
    }

    private void renderSpeedResult(LinearLayout body, History.SpeedTestEntry t) {
        String when = DateFormat.getDateTimeInstance().format(new Date(t.time()));
        label(body, when, 14, muted, false);
        gap(body, 12);
        label(body, getString(R.string.ux_speed_down), 15, muted, false);
        String download = Formatters.formatSpeedMbps(t.downloadMbps());
        String upload = Formatters.formatSpeedMbps(t.uploadMbps());
        label(body, download, 30, ink, true);
        label(body, getString(R.string.ux_speed_up), 15, muted, false);
        label(body, upload, 24, ink, true);
        gap(body, 12);
        String latency = String.format(java.util.Locale.getDefault(), "%.1f ms", t.latencyMs());
        String jitter = t.jitterMs() < 0 ? getString(R.string.ux_unknown)
                : String.format(java.util.Locale.getDefault(), "%.1f ms", t.jitterMs());
        eventField(body, R.string.ux_speed_latency, latency);
        eventField(body, R.string.ux_speed_jitter, jitter);
        label(body, getString(R.string.speed_transferred, Formatters.formatDecimalBytes(t.bytesTransferred())), 15, ink, false);
        eventField(body, R.string.ux_event_duration, duration(t.durationMs()));
        label(body, t.connectionType() + " · " + NetworkDialogs.modeName(this, t.mode()), 15, ink, true);
        if (t.carrier() != null && !t.carrier().isBlank()) label(body, t.carrier(), 14, muted, false);
        eventField(body, R.string.ux_speed_server, t.serverName() + " · " + t.provider());
        label(body, t.serverUrl(), 14, muted, false);
        if (t.notes() != null && !t.notes().isBlank()) label(body, t.notes(), 15, ink, false);
        gap(body, 12);
        button(body, getString(R.string.ux_speed_again), true, () -> {
            if (speedSetup == null) showSpeedTest();
            navigate(() -> speedResultId = -1);
        });
        button(body, getString(R.string.ux_speed_edit), false, () -> {
            EditText note = new EditText(this);
            note.setText(t.notes());
            UiComponents.dialogBuilder(this).setTitle(R.string.ux_speed_edit).setView(note)
                    .setPositiveButton(R.string.polish_055, (dialog, which) -> {
                        String value = note.getText().toString();
                        runIo(() -> {
                            History.get(this).updateSpeedTestNote(t.id(), value);
                            runOnUiThread(() -> { if (!isDestroyed() && speedResultId == t.id()) render(); });
                        });
                    }).setNegativeButton(R.string.action_cancel, null).show();
        });
        button(body, getString(R.string.ux_speed_share), false, () -> {
            String text = when + "\n" + t.serverName() + " · " + NetworkDialogs.modeName(this, t.mode()) + "\n"
                    + getString(R.string.ux_speed_down) + " " + download + "\n"
                    + getString(R.string.ux_speed_up) + " " + upload + "\n"
                    + getString(R.string.ux_speed_latency) + " " + latency + "\n"
                    + getString(R.string.ux_speed_jitter) + " " + jitter + "\n"
                    + getString(R.string.speed_transferred, Formatters.formatDecimalBytes(t.bytesTransferred()));
            UiComponents.dialogBuilder(this).setTitle(R.string.ux_speed_share).setMessage(text)
                    .setPositiveButton(R.string.ux_speed_share, (dialog, which) -> startActivity(Intent.createChooser(
                            new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text),
                            getString(R.string.ux_speed_share))))
                    .setNegativeButton(R.string.action_cancel, null).show();
        });
        body.addView(textAction(R.string.ux_speed_delete, () ->
                UiComponents.dialogBuilder(this).setTitle(R.string.ux_speed_delete).setMessage(when + " · " + t.serverName())
                        .setPositiveButton(R.string.ux_speed_delete, (dialog, which) -> runIo(() -> {
                            History.get(this).deleteSpeedTest(t.id());
                            runOnUiThread(() -> {
                                if (!isDestroyed() && speedResultId == t.id()) navigate(() -> speedResultId = -1);
                            });
                        })).setNegativeButton(R.string.action_cancel, null).show()));
    }

    private void showStreamingGuide() {
        DialogHelper.showStreamingGuide(this, this::showDataCalculator);
    }

    private void showDataCalculator() {
        DialogHelper.showDataCalculator(this, ink, muted, dp(20));
    }

    private void showDiagnostics() {
        int revision = generation;
        long until = System.currentTimeMillis();
        long from = until - 24 * 60 * 60 * 1000L;
        runIo(() -> {
            if (revision != generation) return;
            String message;
            try {
                var summary = History.get(this).summary(from, until);
                long refreshed = GuardService.settings(this).getLong("lastUsageRefresh", 0);
                String lastRefresh = refreshed == 0 ? getString(R.string.ux_diag_none)
                        : DateFormat.getDateTimeInstance().format(new Date(refreshed));
                message = getString(GuardService.running ? R.string.ux_diag_on : R.string.ux_diag_off)
                        + "\n\n" + getString(R.string.ux_diag_times, duration(summary.observed()),
                                duration(summary.gaps()), lastRefresh)
                        + "\n\n" + getString(R.string.ux_diag_power);
            } catch (RuntimeException error) {
                message = getString(R.string.ux_diag_unavailable);
            }
            String result = message;
            runOnUiThread(() -> {
                if (isDestroyed() || isFinishing() || revision != generation) return;
                UiComponents.dialogBuilder(this).setTitle(getString(R.string.polish_040)).setMessage(result)
                        .setPositiveButton(R.string.ux_battery, (d, w) -> openBatterySettings())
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
        AlertDialog progress = UiComponents.dialogBuilder(this).setTitle(getString(R.string.ux_flow_checking))
                .setMessage(getString(R.string.ux_flow_sending)).setNegativeButton(getString(R.string.polish_054), (dialog, which) -> {}).create();
        progress.setOnDismissListener(dialog -> {
            check.cancel();
            if (currentCheck == check) currentCheck = null;
        });
        progress.show();
        Runnable timeout = () -> {
            if (!progress.isShowing()) return;
            progress.dismiss();
            UiComponents.dialogBuilder(this).setTitle(getString(R.string.polish_041)).setMessage(getString(R.string.ux_flow_timeout))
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
                Button techBtn = button(box, getString(R.string.ux_app_tech), false, () -> {});
                techBtn.setOnClickListener(v -> {
                    boolean show = techBox.getVisibility() != View.VISIBLE;
                    techBox.setVisibility(show ? View.VISIBLE : View.GONE);
                    techBtn.setText(show ? getString(R.string.ux_flow_hide) : getString(R.string.ux_app_tech));
                });
                box.addView(techBox);
                UiComponents.dialogBuilder(this).setTitle(getString(R.string.polish_041)).setView(box)
                        .setPositiveButton(getString(R.string.polish_052), null).show();
            });
        });
    }

    private void activity() {
        final int detail = activityDetail;
        if (detail != 0) {
            secondaryHeading(DETAIL_TITLES[detail]);
        } else {
        label(page, allActivity ? getString(R.string.ux_flow_events) : getString(R.string.activity_title), 28, ink, true).setAccessibilityHeading(true);
        gap(page, 12);
        if (allActivity) {
            button(page, getString(R.string.ux_flow_return_activity), false, () -> navigate(() -> allActivity = false));
            gap(page, 12);
            buildHistory();
            return;
        }
        int section = Math.min(3, Math.max(0, activitySection));
        sectionChoices(page, new String[]{getString(R.string.polish_000), getString(R.string.polish_001), getString(R.string.polish_002), getString(R.string.polish_003)}, section,
                selected -> navigate(() -> { activitySection = selected; allActivity = false; }));
        gap(page, 8);
        }
        int section = activitySection;
        if (section != 1 && section != 3) {
            sectionChoices(page, new String[]{getString(R.string.polish_004), getString(R.string.polish_006), getString(R.string.polish_007)}, activityPeriod,
                    selected -> { activityPeriod = selected; render(); });
            gap(page, 12);
        }
        if (section == 1) { buildUsage(); return; }
        if (section == 2) { buildHistory(); return; }
        if (section == 3) { buildSpeedTestHistorySection(); return; }
        LinearLayout body = column();
        page.addView(body);
        label(body, getString(R.string.ux_cmp_loading), 14, muted, false);
        int revision = generation;
        int period = activityPeriod;
        Integer sim = activitySimFilter;
        int sourceIndex = signalTechIdx, metricIndex = signalMetricIdx;
        runIo(() -> {
            if (revision != generation) return;
            try {
                long from = selectedPeriodStart(period);
                long wall = System.currentTimeMillis();
                var zone = java.time.ZoneId.systemDefault();
                var start = java.time.Instant.ofEpochMilli(from).atZone(zone);
                var previous = period == 2 ? Usage.periodStart(start.minusNanos(1),
                        GuardService.settings(this).getInt("resetDay", 1)) : start.minusDays(period == 0 ? 1 : 7);
                long prevFrom = previous.toInstant().toEpochMilli();
                long now = detail == 2 ? from + PeriodComparisonAnalytics.matchedDuration(prevFrom, from, wall) : wall;
                long span = Math.max(1L, now - from);
                long prevUntil = prevFrom + Math.max(0L, now - from);
                var historyDb = History.get(this);
                var intervals = historyDb.observations(from, now, sim);
                var result = historyDb.summarizeWindow(from, now, sim, intervals);
                var prevIntervals = detail == 2 ? historyDb.observations(prevFrom, prevUntil, sim) : intervals;
                var prevResult = detail == 2 ? historyDb.summarizeWindow(prevFrom, prevUntil, sim, prevIntervals) : result;
                if (revision != generation) return;
                var knownSims = detail == 0 ? historyDb.knownSims() : java.util.List.<History.SimInfo>of();
                var entries = historyDb.analyticsEvents(detail == 2 ? prevFrom : from, now);
                if (sim != null) {
                    entries = entries.stream()
                            .filter(e -> sim.equals(e.subscription()))
                            .collect(java.util.stream.Collectors.toList());
                }
                var analytics = StabilityAnalytics.compute(result, intervals, entries, from, now, java.time.ZoneId.systemDefault());
                var prevAnalytics = detail == 2 ? StabilityAnalytics.compute(prevResult, prevIntervals, entries, prevFrom, prevUntil, zone) : analytics;
                var reliability = MonitoringReliability.summarize(result, entries.stream().filter(e -> e.time() >= from && e.time() < now).collect(java.util.stream.Collectors.toList()), span);
                Usage.Reading curUsage = detail == 2 && Usage.allowed(this) ? Usage.readRange(this, from, now) : new Usage.Reading(null, null, from, now);
                Usage.Reading prevUsage = detail == 2 && Usage.allowed(this) ? Usage.readRange(this, prevFrom, prevUntil) : new Usage.Reading(null, null, prevFrom, prevUntil);
                String prevLabel = getString(R.string.ux_cmp_previous);
                var comparison = detail == 2 ? PeriodComparisonAnalytics.compare(
                        new PeriodComparisonAnalytics.PeriodSnapshot(getString(R.string.ux_cmp_now), analytics.coveragePercent(), analytics.mobileFiveGSharePercent(),
                                analytics.fallbackCount(), result.durations().getOrDefault("4G", 0L), analytics.longestStable5gMs(),
                                curUsage.mobile(), curUsage.wifi()),
                        new PeriodComparisonAnalytics.PeriodSnapshot(prevLabel, prevAnalytics.coveragePercent(), prevAnalytics.mobileFiveGSharePercent(),
                                prevAnalytics.fallbackCount(), prevResult.durations().getOrDefault("4G", 0L), prevAnalytics.longestStable5gMs(),
                                prevUsage.mobile(), prevUsage.wifi())) : null;
                int[] hourly = detail == 3 ? Charts.hourlyFallbacks(entries, from, now, zone) : null;
                long[] exposure = detail == 3 ? com.guard5g.analytics.ObservationHours.duration(intervals, from, now, zone) : null;
                String techFilter = new String[]{"NR_SS", "NR_CSI", "LTE"}[sourceIndex];
                var allSignal = detail == 4 ? historyDb.signalSamples(from, now, null, sim)
                        : java.util.List.<SignalAnalytics.Sample>of();
                var techSignal = allSignal.stream().filter(sample -> techFilter.equals(sample.source())
                                && sample.time() >= from && sample.time() <= now)
                        .sorted(java.util.Comparator.comparingLong(SignalAnalytics.Sample::time))
                        .collect(java.util.stream.Collectors.toList());
                SignalAnalytics.Metric activeMetric = switch (metricIndex) {
                    case 1 -> SignalAnalytics.Metric.RSRQ;
                    case 2 -> SignalAnalytics.Metric.SINR;
                    default -> SignalAnalytics.Metric.RSRP;
                };
                var signalStats = SignalAnalytics.summarize(techSignal, activeMetric, from, now, 10 * 60_000L);
                var signalSegments = SignalAnalytics.splitSegments(techSignal, activeMetric, 10 * 60_000L, 120);
                runOnUiThread(() -> {
                    if (revision != generation || isDestroyed()) return;
                    body.removeAllViews(); gap(body, 12);
                    if (detail == 0) {
                        LinearLayout observations = column();
                        LinearLayout destinations = column();
                        arrangeSections(body, observations, destinations);
                        if (result.observed() == 0) {
                            label(observations, getString(R.string.empty_observations_title), 16, ink, true);
                            gap(observations, 4);
                            label(observations, getString(R.string.empty_observations_body), 14, muted, false);
                            if (!GuardService.running) {
                                gap(observations, 8);
                                button(observations, getString(R.string.action_start_monitoring), true, this::requestStart);
                            }
                            gap(observations, 12);
                        }
                        if (result.observed() > 0) {
                            String share = analytics.observedMobileMs() > 0
                                    ? getString(R.string.ux_share, Math.round(analytics.mobileFiveGSharePercent()))
                                    : getString(R.string.ux_empty);
                            label(observations, share, 20, ink, true);
                            label(observations, getString(R.string.ux_coverage, Math.round(analytics.coveragePercent()),
                                    analytics.fallbackCount()), 15, ink, false);
                            label(observations, getString(R.string.ux_observed, duration(result.observed()),
                                    duration(Math.max(0, span - result.observed()))), 14, muted, false);
                            if (analytics.observedMobileMs() > 0) {
                                var slices = new java.util.ArrayList<Charts.Slice>();
                                for (int i = 0; i < 3; i++) {
                                    String key = ActivityData.CONNECTIONS.get(i);
                                    long ms = result.durations().getOrDefault(key, 0L);
                                    if (ms > 0) slices.add(new Charts.Slice(i == 2 ? getString(R.string.ux_other) : key, ms, chartColor(i)));
                                }
                                gap(observations, 12);
                                observations.addView(Charts.proportionalBar(this, slices, hairline, share, dp(18)));
                                for (var slice : slices) label(observations, slice.label() + " · " + duration(slice.value()), 14, muted, false);
                            }
                        }
                        gap(destinations, 12);
                        LinearLayout destCard = column();
                        destCard.setBackground(UiComponents.cardDrawable(this, surface, hairline, 18f));
                        destCard.setPadding(dp(12), dp(6), dp(12), dp(6));
                        destinations.addView(destCard, new LinearLayout.LayoutParams(-1, -2));
                        for (int i = 1; i < DETAIL_TITLES.length; i++) {
                            final int destination = i;
                            settingsRow(destCard, getString(DETAIL_TITLES[i]), () -> openLinked(() -> activityDetail = destination));
                            if (i < DETAIL_TITLES.length - 1) divider(destCard);
                        }
                        gap(destinations, 10);
                        if (!knownSims.isEmpty()) {
                            String simBtnLabel = activitySimFilter == null ? getString(R.string.activity_sim_all) : getString(R.string.activity_sim_named, "ID " + activitySimFilter);
                            for (var s : knownSims) if (activitySimFilter != null && s.subscriptionId() == activitySimFilter) simBtnLabel = getString(R.string.activity_sim_named, s.label());
                            button(destinations, simBtnLabel, false, () -> {
                                String[] simLabels = new String[knownSims.size() + 1];
                                simLabels[0] = getString(R.string.activity_sim_all);
                                for (int i = 0; i < knownSims.size(); i++) {
                                    simLabels[i + 1] = knownSims.get(i).label() + " (ID " + knownSims.get(i).subscriptionId() + ")";
                                }
                                UiComponents.dialogBuilder(this).setTitle(R.string.ux_sim_filter)
                                        .setItems(simLabels, (d, w) -> {
                                            activitySimFilter = w == 0 ? null : knownSims.get(w - 1).subscriptionId();
                                            render();
                                        }).show();
                            });
                            gap(destinations, 8);
                        }
                        destinations.addView(textAction(R.string.ux_export, this::previewExport));
                    } else if (detail == 1) {
                        LinearLayout obsCard = column();
                        obsCard.setBackground(UiComponents.cardDrawable(this, surface, hairline, 18f));
                        obsCard.setPadding(dp(16), dp(14), dp(16), dp(14));
                        body.addView(obsCard, new LinearLayout.LayoutParams(-1, -2));
                        label(obsCard, getString(R.string.ux_observed, duration(result.observed()),
                                duration(Math.max(0, span - result.observed()))), 15, ink, true);

                        gap(body, 10);
                        LinearLayout intCard = column();
                        intCard.setBackground(UiComponents.cardDrawable(this, surface, hairline, 18f));
                        intCard.setPadding(dp(16), dp(14), dp(16), dp(14));
                        body.addView(intCard, new LinearLayout.LayoutParams(-1, -2));
                        label(intCard, getString(R.string.ux_interrupt, reliability.totalInterruptions()), 18, ink, true);
                        gap(intCard, 4);
                        label(intCard, getString(R.string.ux_interrupt_details, reliability.userStops(),
                                reliability.rebootsOrUpdates(), reliability.permissionRevocations(),
                                reliability.clockAdjustments(), reliability.unknownInterruptions()), 14, muted, false);

                        gap(body, 10);
                        LinearLayout rateCard = column();
                        rateCard.setBackground(UiComponents.cardDrawable(this, surface, hairline, 18f));
                        rateCard.setPadding(dp(16), dp(14), dp(16), dp(14));
                        body.addView(rateCard, new LinearLayout.LayoutParams(-1, -2));
                        if (analytics.observedMobileMs() == 0) {
                            label(rateCard, getString(R.string.ux_empty), 15, muted, false);
                        } else {
                            label(rateCard, getString(R.string.ux_coverage, Math.round(analytics.coveragePercent()),
                                    analytics.fallbackCount()), 16, ink, true);
                            gap(rateCard, 6);
                            label(rateCard, getString(R.string.ux_hour_rate) + " · " + String.format(java.util.Locale.getDefault(),
                                    "%.2f", analytics.fallbacksPerObservedHour()), 14, muted, false);
                            gap(rateCard, 4);
                            label(rateCard, getString(R.string.ux_longest, duration(analytics.longestStable5gMs())), 14, muted, false);
                            if (analytics.fallbackCount() > 0) {
                                gap(rateCard, 4);
                                label(rateCard, getString(R.string.ux_fallback_avg, duration(analytics.averageFallbackMs())), 14, muted, false);
                                gap(rateCard, 4);
                                label(rateCard, getString(R.string.ux_unresolved, analytics.unresolvedCount()), 14, muted, false);
                                if (analytics.mostUnstableHour() >= 0) {
                                    gap(rateCard, 4);
                                    label(rateCard, getString(R.string.ux_peak, String.format(java.util.Locale.getDefault(),
                                            "%02d:00–%02d:59", analytics.mostUnstableHour(), analytics.mostUnstableHour())), 14, muted, false);
                                }
                            }
                        }
                    } else if (detail == 2) {
                        var dates = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT);
                        LinearLayout periodsCard = column();
                        periodsCard.setBackground(UiComponents.cardDrawable(this, surface, hairline, 18f));
                        periodsCard.setPadding(dp(16), dp(14), dp(16), dp(14));
                        body.addView(periodsCard, new LinearLayout.LayoutParams(-1, -2));
                        label(periodsCard, getString(R.string.ux_cmp_now), 15, ink, true);
                        gap(periodsCard, 2);
                        label(periodsCard, getString(R.string.ux_range, dates.format(new Date(from)), dates.format(new Date(now))), 13, muted, false);
                        gap(periodsCard, 10);
                        divider(periodsCard);
                        gap(periodsCard, 10);
                        label(periodsCard, getString(R.string.ux_cmp_previous), 15, ink, true);
                        gap(periodsCard, 2);
                        label(periodsCard, getString(R.string.ux_range, dates.format(new Date(prevFrom)), dates.format(new Date(prevUntil))), 13, muted, false);

                        gap(body, 12);
                        LinearLayout deltasCard = column();
                        deltasCard.setBackground(UiComponents.cardDrawable(this, surface, hairline, 18f));
                        deltasCard.setPadding(dp(16), dp(14), dp(16), dp(14));
                        body.addView(deltasCard, new LinearLayout.LayoutParams(-1, -2));
                        boolean cellular = analytics.observedMobileMs() > 0 && prevAnalytics.observedMobileMs() > 0;
                        if (cellular) {
                            label(deltasCard, getString(R.string.ux_cmp_share, getString(R.string.ux_cmp_diff,
                                    comparison.fiveGShareDiffPp())), 15, ink, true);
                            gap(deltasCard, 6);
                            label(deltasCard, getString(R.string.ux_cmp_count, comparison.fallbackCountDiff()), 14, ink, false);
                        } else {
                            label(deltasCard, getString(R.string.ux_cmp_share, getString(R.string.ux_unknown)), 15, ink, true);
                        }
                        gap(deltasCard, 6);
                        label(deltasCard, getString(R.string.ux_cmp_coverage, getString(R.string.ux_cmp_diff,
                                comparison.coverageDiffPp())), 14, ink, false);
                        if (comparison.mobilePercentChange() != null) {
                            gap(deltasCard, 6);
                            label(deltasCard, getString(R.string.ux_cmp_mobile, comparison.mobilePercentChange()), 14, ink, false);
                        }
                        if (comparison.unequalCoverage()) {
                            gap(deltasCard, 10);
                            divider(deltasCard);
                            gap(deltasCard, 8);
                            label(deltasCard, getString(comparison.insufficientData() ? R.string.ux_cmp_low : R.string.ux_cmp_unequal), 13, muted, false);
                        }
                    } else if (detail == 3) {
                        var dates = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT);
                        String range = getString(R.string.ux_range, dates.format(new Date(from)), dates.format(new Date(now)));
                        LinearLayout stripCard = column();
                        stripCard.setBackground(UiComponents.cardDrawable(this, surface, hairline, 18f));
                        stripCard.setPadding(dp(16), dp(14), dp(16), dp(14));
                        body.addView(stripCard, new LinearLayout.LayoutParams(-1, -2));
                        label(stripCard, range, 14, ink, true);
                        gap(stripCard, 2);
                        String coverage = getString(R.string.ux_observed, duration(result.observed()),
                                duration(Math.max(0, span - result.observed())));
                        label(stripCard, coverage, 13, muted, false);
                        gap(stripCard, 10);
                        stripCard.addView(Charts.timelineStrip(this, intervals, from, now,
                                currentPalette.dark, chartColor(0), hairline, range + " · " + coverage, dp(22)));
                        gap(stripCard, 6);
                        label(stripCard, getString(R.string.ux_missing_key), 13, muted, false);
                        addDurationChart(stripCard, result.durations());

                        gap(body, 12);
                        sectionChoices(body, new String[]{getString(R.string.ux_hour_rate_tab), getString(R.string.ux_exposure)},
                                heatmapCoverageMode ? 1 : 0, i -> { heatmapCoverageMode = i == 1; render(); });
                        gap(body, 6);
                        label(body, getString(heatmapCoverageMode ? R.string.ux_exposure_key : R.string.ux_rate_key), 13, muted, false);
                        if (heatmapCoverageMode) label(body, getString(R.string.ux_hours_format), 13, ink, true);
                        gap(body, 8);
                        LinearLayout gridCard = column();
                        gridCard.setBackground(UiComponents.cardDrawable(this, surface, hairline, 18f));
                        gridCard.setPadding(dp(8), dp(8), dp(8), dp(8));
                        body.addView(gridCard, new LinearLayout.LayoutParams(-1, -2));
                        float cellWidth = (heatmapCoverageMode ? 102 : 82) * getResources().getConfiguration().fontScale;
                        int columns = Math.max(1, Math.min(4, (int) ((getResources().getConfiguration().screenWidthDp - 64) / cellWidth)));
                        LinearLayout row = null;
                        for (int h = 0; h < 24; h++) {
                            if (h % columns == 0) {
                                row = equalHeightRow();
                                gridCard.addView(row);
                            }
                            long ms = exposure[h];
                            double rate = ms == 0 ? 0 : hourly[h] * 3600000.0 / ms;
                            String value = ms == 0 ? "—" : heatmapCoverageMode
                                    ? String.format(java.util.Locale.getDefault(), "%d:%02d:%02d",
                                            ms / 3600000, ms / 60000 % 60, ms / 1000 % 60)
                                    : String.format(java.util.Locale.getDefault(), "%.1f", rate);
                            String description = getString(R.string.ux_hour_info, h, duration(ms), hourly[h]);
                            TextView cell = UiComponents.text(this, String.format(java.util.Locale.getDefault(),
                                    "%02d:00%n%s", h, value), 13, ink, false);
                            cell.setMinHeight(dp(52));
                            cell.setGravity(Gravity.CENTER);
                            cell.setContentDescription(description + " · " + value);
                            cell.setFocusable(true);
                            cell.setOnClickListener(v -> Toast.makeText(this, description, Toast.LENGTH_LONG).show());
                            if (ms > 0) {
                                boolean high = heatmapCoverageMode ? ms >= 3600000L : rate >= 1;
                                cell.setBackground(background(high ? accent : currentPalette.primaryContainer));
                                cell.setTextColor(high ? onAccent : currentPalette.onPrimaryContainer);
                            }
                            var lp = new LinearLayout.LayoutParams(0, -2, 1);
                            lp.setMargins(dp(2), dp(2), dp(2), dp(2));
                            row.addView(cell, lp);
                        }
                    } else {
                    label(body, techFilter.replace('_', ' ') + " · " + activeMetric.name(), 15, ink, true);
                    sectionChoices(body, new String[]{"NR SS", "NR CSI", "LTE"}, signalTechIdx, idx -> { signalTechIdx = idx; render(); });
                    gap(body, 6);
                    sectionChoices(body, new String[]{"RSRP", "RSRQ", "SINR"}, signalMetricIdx, idx -> { signalMetricIdx = idx; render(); });
                    gap(body, 6);
                    if (signalStats.sampleCount() == 0) {
                        label(body, allSignal.isEmpty()
                                ? getString(R.string.empty_signal_title) + " · " + getString(R.string.empty_signal_body)
                                : getString(R.string.ux_signal_none), 14, muted, false);
                    } else {
                        String unit = activeMetric == SignalAnalytics.Metric.RSRP ? " dBm" : " dB";
                        var dates = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.MEDIUM);
                        String first = dates.format(new Date(signalStats.firstTime()));
                        String last = dates.format(new Date(signalStats.lastTime()));
                        String range = getString(R.string.ux_range, first, last);
                        int plotted = signalSegments.stream().mapToInt(java.util.List::size).sum();
                        String summary = getString(R.string.ux_signal_stats, signalStats.sampleCount(),
                                signalStats.gapCount(), signalStats.min(),
                                java.text.NumberFormat.getNumberInstance().format(signalStats.median()), signalStats.max(), unit);
                        label(body, summary, 14, muted, false);
                        gap(body, 6);
                        String plot = getString(R.string.ux_signal_plot, techFilter.replace('_', ' '),
                                activeMetric.name() + unit, plotted);
                        label(body, plot, 14, ink, true);
                        TextView reading = UiComponents.text(this, "", 14, ink, false);
                        reading.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
                        java.util.function.Consumer<SignalAnalytics.Sample> select = pt ->
                                reading.setText(getString(R.string.signal_tap_sample, dates.format(new Date(pt.time())),
                                        pt.source(), pt.metricValue(activeMetric), unit));
                        select.accept(signalSegments.get(0).get(0));
                        if (signalStats.firstTime() != signalStats.lastTime()) {
                            body.addView(Charts.signalLineChart(this, signalSegments, activeMetric,
                                    signalStats.firstTime(), signalStats.lastTime(),
                                    chartColor(signalTechIdx == 0 ? 0 : 1), hairline, muted,
                                    plot + " · " + range, dp(144), select));
                            LinearLayout axis = new LinearLayout(this);
                            body.addView(axis);
                            axis.addView(UiComponents.text(this, first, 13, muted, false), new LinearLayout.LayoutParams(0,-2,1));
                            TextView end = UiComponents.text(this, last, 13, muted, false);
                            end.setGravity(Gravity.END);
                            axis.addView(end, new LinearLayout.LayoutParams(0,-2,1));
                        }
                        body.addView(reading);
                    }
                    gap(body, 8);
                    if (!allSignal.isEmpty()) {
                        button(body, getString(R.string.ux_signal_export), false, () -> {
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
                    }
                    restoreLoadedScroll();
                });
            } catch (RuntimeException error) { showLoadError(body, revision, "Connection summary unavailable. Try another period or return later."); }
        });
    }

    private void buildSpeedTestHistorySection() {
        LinearLayout card = column();
        page.addView(card);
        label(card, getString(R.string.ux_speed_history), 20, ink, true).setAccessibilityHeading(true);
        gap(card, 10);
        button(card, getString(R.string.speed_run_btn), true, this::showSpeedTest);
        gap(card, 10);
        int filter = speedFilterIdx;
        sectionChoices(card, new String[]{getString(R.string.ux_speed_all), getString(R.string.ux_mobile), "Wi-Fi"},
                filter, idx -> { speedFilterIdx = idx; render(); });
        LinearLayout body = column();
        card.addView(body);
        gap(body, 12);
        body.addView(UiComponents.loadingCard(this, currentPalette, getString(R.string.ux_speed_loading)));
        int revision = generation;
        runIo(() -> {
            try {
                var allTests = History.get(this).speedTests();
                var tests = new java.util.ArrayList<History.SpeedTestEntry>();
                for (var t : allTests) {
                    String ct = t.connectionType() == null ? "" : t.connectionType().toLowerCase(java.util.Locale.ROOT);
                    if (filter == 1 && !(ct.contains("cellular") || ct.contains("mobile") || ct.contains("lte")
                            || ct.contains("5g") || ct.contains("4g") || ct.equals("nr"))) continue;
                    if (filter == 2 && !ct.contains("wi-fi") && !ct.contains("wifi")) continue;
                    tests.add(t);
                }
                runOnUiThread(() -> {
                    if (revision != generation || isDestroyed()) return;
                    body.removeAllViews();
                    if (tests.isEmpty()) {
                        gap(body, 12);
                        LinearLayout emptyCard = column();
                        emptyCard.setBackground(UiComponents.cardDrawable(this, surface, hairline, 18f));
                        emptyCard.setPadding(dp(18), dp(18), dp(18), dp(18));
                        label(emptyCard, getString(R.string.empty_speed_title), 16, ink, true);
                        gap(emptyCard, 6);
                        label(emptyCard, getString(R.string.empty_speed_body), 14, muted, false);
                        body.addView(emptyCard);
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
                        button(body, getString(R.string.ux_speed_compare), false, () -> NetworkDialogs.showSpeedComparisonDialog(this, currentPalette, tests));
                        gap(body, 8);
                        label(body, getString(R.string.ux_speed_dl_trend, tests.size()), 13, muted, false);
                        gap(body, 4);
                        body.addView(Charts.sparkline(this, dlTrend, accent, hairline,
                                getString(R.string.ux_speed_dl_trend, tests.size()), dp(44)));
                        gap(body, 6);
                        label(body, getString(R.string.ux_speed_ul_trend, tests.size()), 13, muted, false);
                        gap(body, 4);
                        body.addView(Charts.sparkline(this, ulTrend, chartColor(1), hairline,
                                getString(R.string.ux_speed_ul_trend, tests.size()), dp(40)));
                        gap(body, 8);
                    }
                    for (int i = 0; i < tests.size(); i++) {
                        if (i > 0) divider(body);
                        var t = tests.get(i);
                        String title = "DL " + Formatters.formatSpeedMbps(t.downloadMbps())
                                + " / UL " + Formatters.formatSpeedMbps(t.uploadMbps());
                        String sub = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(new Date(t.time()))
                                + " - " + t.connectionType() + " - " + NetworkDialogs.modeName(this, t.mode()) + " - " + t.serverName()
                                + (t.notes() != null && !t.notes().isBlank() ? " [" + t.notes() + "]" : "");
                        settingsRow(body, title, sub, () -> navigate(() -> speedResultId = t.id()));
                    }
                    restoreLoadedScroll();
                    gap(body, 10);
                    button(body, getString(R.string.ux_speed_csv), false, () -> {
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
                    button(body, getString(R.string.ux_speed_clear), false, () -> UiComponents.dialogBuilder(this)
                            .setTitle(R.string.ux_speed_clear_all)
                            .setPositiveButton(getString(R.string.polish_057), (d, w) -> runIo(() -> {
                                History.get(this).clearSpeedTests();
                                runOnUiThread(this::render);
                            }))
                            .setNegativeButton(getString(R.string.polish_054), null)
                            .show());
                    restoreLoadedScroll();
                });
            } catch (RuntimeException error) {
                showLoadError(body, revision, getString(R.string.ux_net_history_error));
            }
        });
    }

    private void sectionChoices(LinearLayout parent, String[] labels, int selection, java.util.function.IntConsumer selected) {
        LinearLayout track = equalHeightRow();
        track.setOrientation(LinearLayout.HORIZONTAL);
        track.setBaselineAligned(false);
        track.setGravity(Gravity.CENTER_VERTICAL);
        track.setPadding(dp(4), dp(4), dp(4), dp(4));
        GradientDrawable trackBg = new GradientDrawable();
        trackBg.setColor(currentPalette.surfaceContainer);
        trackBg.setCornerRadius(dp(14));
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
            choice.setMinimumWidth(dp(48));
            choice.setMinHeight(Math.max(dp(42), minHeight - dp(4)));
            choice.setMinimumHeight(Math.max(dp(42), minHeight - dp(4)));
            choice.setPadding(dp(12), dp(8), dp(12), dp(8));
            choice.setTextColor(active ? currentPalette.onPrimaryContainer : muted);
            choice.setTypeface(UiComponents.typeface(active, false));
            choice.setSelected(active);
            choice.setContentDescription(active ? getString(R.string.a11y_selected, labels[i]) : labels[i]);
            GradientDrawable segmentBg = new GradientDrawable();
            segmentBg.setColor(active ? currentPalette.primaryContainer : Color.TRANSPARENT);
            segmentBg.setCornerRadius(dp(10));
            choice.setBackground(new android.graphics.drawable.RippleDrawable(
                    android.content.res.ColorStateList.valueOf(hairline), segmentBg, null));
            choice.setStateListAnimator(null);
            choice.setOnClickListener(ignored -> { if (selection != index) selected.accept(index); });
            if (active) selectedView = choice;
            track.addView(choice, new LinearLayout.LayoutParams(-2, -1, 1f));
        }
        HorizontalScrollView scroller = new HorizontalScrollView(this);
        scroller.setHorizontalScrollBarEnabled(false);
        scroller.setHorizontalFadingEdgeEnabled(true);
        scroller.setFadingEdgeLength(dp(20));
        scroller.setFillViewport(true);
        scroller.addView(track, new FrameLayout.LayoutParams(-2, -2));
        parent.addView(scroller, new LinearLayout.LayoutParams(-1, -2));
        if (selectedView != null) {
            Button target = selectedView;
            scroller.post(() -> scroller.scrollTo(Math.max(0,
                    target.getLeft() - (scroller.getWidth() - target.getWidth()) / 2), 0));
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
        LinearLayout history = column();
        page.addView(history);
        label(history, getString(R.string.ux_events), 20, ink, true).setAccessibilityHeading(true);
        label(history, getString(R.string.ux_event_limit), 14, muted, false);
        gap(history, 8);
        String[] keys = {"All activity", "Switches & incidents", "Monitoring gaps", "User actions"};
        String[] filters = {getString(R.string.ux_event_all), getString(R.string.ux_event_switches),
                getString(R.string.ux_event_gaps), getString(R.string.ux_event_user)};
        int index = Math.max(0, java.util.Arrays.asList(keys).indexOf(activityFilter));
        button(history, filters[index], false, () -> UiComponents.dialogBuilder(this)
                .setTitle(R.string.ux_event_filter)
                .setSingleChoiceItems(filters, index, (dialog, chosen) -> {
                    activityFilter = keys[chosen]; historyLimit = 20;
                    dialog.dismiss(); render();
                }).setNegativeButton(R.string.action_cancel, null).show());
        gap(history, 6);
        EditText search = new EditText(this);
        int incidentSearchId = View.generateViewId();
        search.setId(incidentSearchId);
        search.setHint(R.string.ux_event_search);
        search.setText(incidentSearch);
        search.setSingleLine(true);
        search.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
        history.addView(UiComponents.pillSearchContainer(this, search, currentPalette));
        gap(history, 8);
        LinearLayout results = column();
        Runnable apply = () -> {
            getWindow().getDecorView().getWindowInsetsController().hide(WindowInsets.Type.ime());
            historyLimit = 20;
            render();
        };
        search.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            public void afterTextChanged(android.text.Editable s) {}
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                incidentSearch = s.toString();
                historyLimit = 20;
                if (revision == generation && incidentGroups != null) renderTimeline(results, incidentGroups);
            }
            private final int revision = generation;
        });
        search.setOnEditorActionListener((v, action, event) -> {
            if (action != android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH) return false;
            apply.run(); return true;
        });
        button(history, getString(R.string.ux_event_filter), false, apply);
        history.addView(results);
        loadIncidents(results);
        gap(page, 12);
        page.addView(textAction(R.string.ux_export, this::previewExport));
    }

    private java.util.List<IncidentGroup> incidentGroups;

    private void loadIncidents(LinearLayout results) {
        int revision = generation;
        incidentGroups = null;
        long from = selectedPeriodStart(activityPeriod);
        long until = System.currentTimeMillis() + 1;
        label(results, getString(R.string.ux_event_loading), 14, muted, false);
        runIo(() -> {
            try {
                var groups = IncidentGroup.group(History.get(this).recent(from, until));
                runOnUiThread(() -> {
                    if (revision != generation || isDestroyed()) return;
                    incidentGroups = groups;
                    renderTimeline(results, groups);
                    restoreLoadedScroll();
                });
            } catch (RuntimeException error) {
                showLoadError(results, revision, getString(R.string.ux_event_error));
            }
        });
    }

    private String incidentKey(IncidentGroup group) {
        var first = group.timeline.get(0);
        return group.incidentId != null && !group.incidentId.isEmpty() ? "id:" + group.incidentId
                : first.time() + ":" + first.subscription() + ":" + first.eventType() + ":" + first.title();
    }

    private void renderTimeline(LinearLayout target, java.util.List<IncidentGroup> allGroups) {
        target.removeAllViews();
        if (selectedIncident != null) {
            for (var group : allGroups) {
                if (selectedIncident.equals(incidentKey(group))) {
                    incidentDetails(target, group);
                    return;
                }
            }
            label(target, getString(R.string.ux_event_none), 16, ink, true);
            return;
        }
        int filterIndex = switch (activityFilter) {
            case "Switches & incidents" -> 1;
            case "Monitoring gaps" -> 2;
            case "User actions" -> 3;
            default -> 0;
        };
        var groups = new java.util.ArrayList<IncidentGroup>();
        for (var group : allGroups) {
            if (ActivityData.matchesIncident(group.timeline, filterIndex, incidentSearch, this::eventText)) groups.add(group);
        }
        if (groups.isEmpty()) {
            label(target, getString(allGroups.isEmpty() && incidentSearch.trim().isEmpty() && filterIndex == 0
                    ? R.string.empty_incidents_title : R.string.ux_event_none), 16, ink, true);
            if (allGroups.isEmpty()) label(target, getString(R.string.empty_incidents_body), 13, muted, false);
            return;
        }
        int limit = historyLimit;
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
                subtitle += " - " + duration(group.endTime - group.startTime);
            }
            if (group.outcome != null) subtitle += " - " + incidentOutcome(group.outcome);
            var single = group.timeline.get(0);
            if ("monitoring_gap".equals(single.eventType()) || "clock_adjustment".equals(single.eventType())) {
                subtitle += " · " + ActivityData.gapReasonLabel(single);
            }
            settingsRow(target, eventText(group.summaryTitle), subtitle, () -> navigate(() -> selectedIncident = incidentKey(group)));
        }
        if (groups.size() > limit) {
            gap(target, 8);
            button(target, getString(R.string.ux_event_more), false, () -> {
                historyLimit += 20; renderTimeline(target, allGroups);
            });
        }
    }

    // Keep historical titles intact in storage and exports. Translate known system values only.
    private String eventText(String value) {
        if (value == null) return null;
        return switch (value) {
            case "Monitoring started" -> getString(R.string.ux_event_start);
            case "Monitoring stopped" -> getString(R.string.ux_event_stop);
            case "Alerts paused" -> getString(R.string.ux_event_pause);
            case "Alerts resumed" -> getString(R.string.ux_event_resume);
            case "Data SIM changed" -> getString(R.string.ux_event_sim);
            case "Phone permission revoked" -> getString(R.string.ux_event_revoked);
            case "Phone rebooted; monitoring stopped" -> getString(R.string.ux_event_reboot);
            case "App updated; monitoring stopped" -> getString(R.string.ux_event_update);
            case "Stay on 4G selected" -> getString(R.string.ux_event_stay);
            case "Sustained outage detected" -> getString(R.string.ux_event_outage);
            case "Recovery guide opened" -> getString(R.string.ux_event_guide);
            case "Retry 5G unavailable; manual recovery offered" -> getString(R.string.ux_event_manual);
            case "Switched to 4G" -> getString(R.string.ux_event_drop);
            case "Recovered to reported 5G" -> getString(R.string.ux_event_reported);
            case "Recovered to 5G" -> getString(R.string.ux_event_recovered);
            case "Monitoring gap detected" -> getString(R.string.ux_event_gap);
            case "Quiet hours" -> getString(R.string.ux_event_quiet);
            case "Alert cooldown" -> getString(R.string.ux_event_cooldown);
            default -> value;
        };
    }

    private String incidentOutcome(String outcome) {
        return switch (outcome) {
            case "Closed" -> getString(R.string.ux_event_closed);
            case "Open or interrupted" -> getString(R.string.ux_event_open);
            default -> outcome.replace("Recovered to 5G", getString(R.string.ux_event_recovered));
        };
    }

    private void incidentDetails(LinearLayout target, IncidentGroup group) {
        label(target, eventText(group.summaryTitle), 22, ink, true).setAccessibilityHeading(true);
        if (group.outcome != null) label(target, incidentOutcome(group.outcome), 16, accent, true);
        label(target, getString(R.string.ux_event_note), 14, muted, false);
        for (var step : group.timeline) {
            gap(target, 16);
            label(target, DateFormat.getDateTimeInstance().format(new Date(step.time())), 14, muted, false);
            label(target, eventText(step.title()), 16, ink, true);
            if (step.end() != null && step.end() >= step.time())
                eventField(target, R.string.ux_event_duration, duration(step.end() - step.time()));
            if (step.oldState() != null || step.newState() != null)
                eventField(target, R.string.ux_event_state, (step.oldState() == null ? "—" : step.oldState())
                        + " → " + (step.newState() == null ? "—" : step.newState()));
            if (step.subscription() != null) label(target, "SIM · " + step.subscription(), 14, muted, false);
            eventField(target, R.string.ux_event_suppressed, eventText(step.suppression()));
            eventField(target, R.string.ux_event_source, step.source());
            eventField(target, R.string.ux_event_type, step.eventType());
            if (step.netValidated() != null)
                eventField(target, R.string.ux_event_net, getString(step.netValidated() == 1 ? android.R.string.yes : android.R.string.no));
            if (step.sigSource() != null) label(target, step.sigSource(), 14, ink, true);
            if (step.sigRsrp() != null) label(target, "RSRP · " + step.sigRsrp() + " dBm", 14, ink, false);
            if (step.sigRsrq() != null) label(target, "RSRQ · " + step.sigRsrq() + " dB", 14, ink, false);
            if (step.sigSinr() != null) label(target, "SINR · " + step.sigSinr() + " dB", 14, ink, false);
        }
        if (group.incidentId != null) label(target, "ID · " + group.incidentId, 13, muted, false);
    }

    private void eventField(LinearLayout target, int title, String value) {
        if (value != null && !value.trim().isEmpty()) label(target, getString(title) + " · " + value, 14, muted, false);
    }

    private Button textAction(int title, Runnable callback) {
        MaterialButton button = new MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
        button.setStrokeWidth(0);
        button.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.TRANSPARENT));
        button.setText(title);
        button.setTextColor(accent);
        button.setTypeface(UiComponents.typeface(true, false));
        button.setAllCaps(false);
        button.setMinHeight(dp(48));
        button.setMinimumWidth(dp(48));
        button.setPaddingRelative(dp(8),dp(4),dp(8),dp(4));
        button.setOnClickListener(view -> callback.run());
        return button;
    }

    private void openTodayUsage() {
        openLinked(() -> { tab = 1; activitySection = 1; usageDateFilter = 0; usageTransport = AppUsageRepository.TransportFilter.COMBINED; allActivity = false; });
    }

    private void buildTools(LinearLayout host) {
        boolean stack = getResources().getConfiguration().fontScale >= 1.5f;
        int[] titles = {
                R.string.tool_speed_title, R.string.polish_041, R.string.polish_001,
                R.string.ux_signals, R.string.plan_title, R.string.polish_043
        };
        int[] icons = {
                R.drawable.ic_tool_speed, R.drawable.ic_tool_check, R.drawable.ic_tool_usage,
                R.drawable.ic_signal, R.drawable.ic_set_data, R.drawable.ic_nav_activity
        };
        Runnable[] destinations = {
                this::showSpeedTest, this::showConnectionCheck, this::openTodayUsage,
                () -> executeHelpAction(HelpTopicRegistry.Action.SIGNAL_HISTORY),
                this::openPlan, this::showDataCalculator
        };
        int perRow = stack ? 1 : 3;
        for (int rowStart = 0; rowStart < titles.length; rowStart += perRow) {
            LinearLayout row = stack ? column() : equalHeightRow();
            row.setOrientation(stack ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
            for (int c = 0; c < perRow && (rowStart + c) < titles.length; c++) {
                final int index = rowStart + c;
                LinearLayout tile = column();
                tile.setBackground(UiComponents.cardDrawable(this, surface, hairline, 16f));
                tile.setGravity(stack ? Gravity.CENTER_VERTICAL : Gravity.TOP | Gravity.CENTER_HORIZONTAL);
                tile.setOrientation(stack ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
                tile.setPadding(dp(10), dp(14), dp(10), dp(12));
                tile.setMinimumHeight(dp(stack ? 56 : 92));
                tile.setClickable(true);
                tile.setFocusable(true);
                tile.setOnClickListener(v -> destinations[index].run());
                android.widget.ImageView icon = new android.widget.ImageView(this);
                icon.setImageResource(icons[index]);
                icon.setImageTintList(android.content.res.ColorStateList.valueOf(accent));
                icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(24), dp(24));
                if (stack) ilp.setMarginEnd(dp(12));
                else ilp.bottomMargin = dp(8);
                tile.addView(icon, ilp);
                TextView tv = UiComponents.text(this, getString(titles[index]), 13, ink, true);
                tv.setGravity(stack ? Gravity.START | Gravity.CENTER_VERTICAL : Gravity.CENTER_HORIZONTAL);
                tv.setMaxLines(2);
                tile.addView(tv, new LinearLayout.LayoutParams(stack ? 0 : -1, -2, stack ? 1f : 0f));
                LinearLayout.LayoutParams lp = stack
                        ? new LinearLayout.LayoutParams(-1, -2)
                        : new LinearLayout.LayoutParams(0, -1, (index == 1) ? 1.15f : 1f);
                if (!stack && c < perRow - 1) lp.setMarginEnd(dp(8));
                if (stack && index < titles.length - 1) lp.bottomMargin = dp(8);
                row.addView(tile, lp);
            }
            if (rowStart > 0 && !stack) gap(host, 8);
            host.addView(row);
        }
    }

    private Bundle planDraft;
    private static final int[] PLAN_TYPES = {R.string.ux_plan_none, R.string.ux_plan_5g,
            R.string.ux_plan_day, R.string.ux_plan_month, R.string.ux_plan_cycle, R.string.ux_plan_free};
    private static final int[] PLAN_FIELDS = {R.string.ux_plan_daily, R.string.ux_plan_total,
            R.string.ux_plan_validity, R.string.ux_plan_reset, R.string.ux_plan_hour,
            R.string.ux_plan_warn, R.string.ux_plan_name, R.string.ux_plan_notes};

    private void openPlan() {
        var cfg = MobilePlanStore.load(GuardService.settings(this));
        Bundle draft = new Bundle();
        draft.putString("type", cfg.type().id);
        draft.putBoolean("choosing", cfg.type() == MobilePlanStore.PlanType.NONE);
        draft.putLong("start", cfg.startEpochDay());
        draft.putString("original", cfg.toString());
        draft.putString("DAILY", PlanInput.gb(cfg.dailyAllowanceMb()));
        draft.putString("CYCLE", PlanInput.gb(cfg.cycleAllowanceMb()));
        draft.putString("VALIDITY", Integer.toString(cfg.validityDays()));
        draft.putString("DAY", Integer.toString(cfg.resetDay()));
        draft.putString("HOUR", Integer.toString(cfg.resetHour()));
        draft.putString("WARN", Integer.toString(cfg.warnPercent()));
        draft.putString("NAME", cfg.planName());
        draft.putString("NOTES", cfg.notes());
        navigate(() -> planDraft = draft);
    }

    private void exitPlan() {
        navigate(() -> {
            planDraft = null;
            scrollPositions.remove("plan");
            scrollPositions.remove("planReview");
        });
    }

    private void planScreen() {
        Bundle draft = planDraft;
        var type = MobilePlanStore.PlanType.fromId(draft.getString("type"));
        var start = java.time.LocalDate.ofEpochDay(draft.getLong("start"));
        boolean advanced = draft.getBoolean("advanced");
        boolean review = draft.getBoolean("review");
        boolean daily = PlanInput.daily(type), cycle = PlanInput.cycle(type);
        boolean active = type != MobilePlanStore.PlanType.NONE;
        secondaryHeading(review ? R.string.ux_plan_review : R.string.plan_title);
        gap(page, 12);
        String[] labels = new String[PLAN_TYPES.length];
        for (int i = 0; i < labels.length; i++) labels[i] = getString(PLAN_TYPES[i]);
        if (review) label(page, labels[type.ordinal()], 20, ink, true);
        else {
            if (draft.getBoolean("choosing")) {
                label(page, getString(R.string.plan_type_label, labels[type.ordinal()]), 14, muted, true);
                gap(page, 8);
                for (var choice : MobilePlanStore.PlanType.values()) {
                    var option = button(page, labels[choice.ordinal()], choice == type, () -> {
                        draft.putString("type", choice.id);
                        draft.putBoolean("choosing", false);
                        render();
                    });
                    option.setSelected(choice == type);
                }
                page.addView(textAction(R.string.action_cancel, this::exitPlan));
                return;
            }
            button(page, getString(R.string.plan_type_label, labels[type.ordinal()]), false, () -> {
                draft.putBoolean("choosing", true);
                render();
            });
        }
        if (type == MobilePlanStore.PlanType.UNLIMITED_5G_DAILY)
            label(page, getString(R.string.ux_plan_est), 14, muted, false);
        if (!active && !review) label(page, getString(R.string.plan_select_prompt), 14, muted, false);
        var inputs = new java.util.EnumMap<PlanInput.Field, EditText>(PlanInput.Field.class);
        if (daily || cycle) {
            planField(daily ? PlanInput.Field.DAILY : PlanInput.Field.CYCLE, inputs);
            if (!review) label(page, getString(R.string.ux_plan_units), 13, muted, false);
        }
        if (active) {
            planField(PlanInput.Field.VALIDITY, inputs);
            if (review) {
                label(page, getString(R.string.ux_plan_start, start), 16, ink, false);
                label(page, getString(R.string.ux_plan_end, start.plusDays(
                        Long.parseLong(draft.getString("VALIDITY").trim()))), 16, ink, false);
            } else {
                button(page, getString(R.string.ux_plan_start, start), false, () ->
                        new android.app.DatePickerDialog(this, (picker, year, month, day) -> {
                            draft.putLong("start", java.time.LocalDate.of(year, month + 1, day).toEpochDay());
                            render();
                        }, start.getYear(), start.getMonthValue()-1, start.getDayOfMonth()).show());
                page.addView(textAction(advanced ? R.string.ux_plan_hide : R.string.plan_advanced_toggle,
                        () -> { draft.putBoolean("advanced", !advanced); render(); }));
            }
            if (advanced || review) {
                if (cycle) planField(PlanInput.Field.DAY, inputs);
                if (daily || cycle) {
                    planField(PlanInput.Field.HOUR, inputs);
                    planField(PlanInput.Field.WARN, inputs);
                }
                planField(PlanInput.Field.NAME, inputs);
                planField(PlanInput.Field.NOTES, inputs);
            }
        }
        gap(page, 12);
        label(page, getString(R.string.ux_plan_keep), 14, muted, false);
        gap(page, 8);
        button(page, getString(review ? R.string.polish_055 : R.string.ux_plan_review), true, () -> {
            var prefs = GuardService.settings(this);
            var original = MobilePlanStore.load(prefs);
            if (!original.toString().equals(draft.getString("original"))) {
                Toast.makeText(this, R.string.ux_plan_changed, Toast.LENGTH_LONG).show();
                return;
            }
            var values = new java.util.EnumMap<PlanInput.Field, String>(PlanInput.Field.class);
            for (var field : PlanInput.Field.values()) values.put(field, draft.getString(field.name()));
            MobilePlanStore.PlanConfig next;
            try {
                next = PlanInput.config(original, type, start, values);
            } catch (IllegalArgumentException invalid) {
                var field = PlanInput.Field.valueOf(invalid.getMessage());
                EditText input = inputs.get(field);
                if (input == null) {
                    draft.putBoolean("advanced", true);
                    draft.putString("error", field.name());
                    render();
                } else {
                    input.setError(getString(R.string.ux_plan_invalid));
                    input.requestFocus();
                }
                return;
            }
            if (!review) {
                navigate(() -> draft.putBoolean("review", true));
                return;
            }
            MobilePlanStore.save(prefs, next);
            if (GuardService.running) startService(new Intent(this, GuardService.class).setAction(GuardService.REFRESH_BUDGET));
            Toast.makeText(this, R.string.ux_plan_saved, Toast.LENGTH_SHORT).show();
            exitPlan();
        });
        if (review) button(page, getString(R.string.ux_plan_edit), false, this::navigateBack);
        page.addView(textAction(R.string.action_cancel, this::exitPlan));
        page.addView(textAction(R.string.help_why_btn, () -> DialogHelper.showWhyThisDialog(
                this, R.string.help_why_plan_title, R.string.help_why_plan_body, null, null)));
    }

    private void planField(PlanInput.Field field, java.util.Map<PlanInput.Field, EditText> inputs) {
        Bundle draft = planDraft;
        String key = field.name();
        String value = draft.getString(key, "");
        String title = getString(PLAN_FIELDS[field.ordinal()]);
        if (draft.getBoolean("review")) {
            if (!value.isBlank()) {
                gap(page, 10);
                label(page, title, 14, muted, false);
                label(page, value, 17, ink, true);
            }
            return;
        }
        gap(page, 12);
        TextView caption = label(page, title, 15, ink, true);
        EditText input = new EditText(this);
        inputs.put(field, input);
        input.setId(View.generateViewId());
        input.setSaveEnabled(false);
        caption.setLabelFor(input.getId());
        input.setMinHeight(dp(48));
        input.setTextColor(ink);
        input.setSingleLine(field != PlanInput.Field.NOTES);
        if (field != PlanInput.Field.NAME && field != PlanInput.Field.NOTES) {
            // Keep pasted invalid text intact for validation instead of silently removing signs or separators.
            input.setRawInputType(android.text.InputType.TYPE_CLASS_NUMBER |
                    (field == PlanInput.Field.DAILY || field == PlanInput.Field.CYCLE
                            ? android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL : 0));
        }
        input.setText(value);
        input.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence text, int start, int count, int after) {}
            public void afterTextChanged(android.text.Editable text) {}
            public void onTextChanged(CharSequence text, int start, int before, int count) {
                draft.putString(key, text.toString());
            }
        });
        page.addView(input, new LinearLayout.LayoutParams(-1, -2));
        if (key.equals(draft.getString("error"))) {
            draft.remove("error");
            input.setError(getString(R.string.ux_plan_invalid));
            input.post(input::requestFocus);
        }
    }

    private void showAllToolsHub() {
        openLinked(() -> tab = 3);
    }

    private void secondaryHeading(int title) {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        page.addView(bar);
        android.widget.ImageButton back = new android.widget.ImageButton(this);
        back.setImageResource(R.drawable.ic_chevron);
        back.setRotation(180f);
        back.setImageTintList(android.content.res.ColorStateList.valueOf(ink));
        back.setBackground(UiComponents.cardDrawable(this, currentPalette.surfaceContainer, hairline, 999f));
        back.setContentDescription(getString(R.string.ux_back));
        back.setOnClickListener(v -> navigateBack());
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(dp(44), dp(44));
        blp.setMarginEnd(dp(12));
        bar.addView(back, blp);
        TextView heading = UiComponents.text(this, getString(title), 22, ink, true);
        heading.setAccessibilityHeading(true);
        bar.addView(heading, new LinearLayout.LayoutParams(0, -2, 1f));
        gap(page, 12);
    }

    private void toolsDirectory(boolean asRootTab) {
        if (asRootTab) {
            label(page, getString(R.string.nav_tools), 28, ink, true).setAccessibilityHeading(true);
            gap(page, 14);
        } else {
            secondaryHeading(R.string.ux_tools);
            gap(page, 12);
        }
        label(page, getString(R.string.all_tools_everyday), 14, accent, true).setAccessibilityHeading(true);
        gap(page, 8);
        LinearLayout everydayCard = column();
        everydayCard.setBackground(UiComponents.cardDrawable(this, surface, hairline, 18f));
        everydayCard.setPadding(dp(12), dp(6), dp(12), dp(6));
        page.addView(everydayCard, new LinearLayout.LayoutParams(-1, -2));
        tool(everydayCard, R.drawable.ic_tool_speed, R.string.tool_speed_title, this::showSpeedTest, true);
        tool(everydayCard, R.drawable.ic_tool_check, R.string.polish_041, this::showConnectionCheck, true);
        tool(everydayCard, R.drawable.ic_tool_usage, R.string.polish_012, this::openTodayUsage, true);
        tool(everydayCard, R.drawable.ic_set_data, R.string.plan_title, () -> executeHelpAction(HelpTopicRegistry.Action.MOBILE_PLAN), true);
        tool(everydayCard, R.drawable.ic_set_data, R.string.polish_043, this::showDataCalculator, true);
        tool(everydayCard, R.drawable.ic_set_about, R.string.streaming_guide_title, this::showStreamingGuide, true);
        tool(everydayCard, R.drawable.ic_set_about, R.string.cat_help_explanations, () -> executeHelpAction(HelpTopicRegistry.Action.HELP_CENTER), false);

        gap(page, 18);
        label(page, getString(R.string.all_tools_advanced), 14, accent, true).setAccessibilityHeading(true);
        gap(page, 8);
        LinearLayout advancedCard = column();
        advancedCard.setBackground(UiComponents.cardDrawable(this, surface, hairline, 18f));
        advancedCard.setPadding(dp(12), dp(6), dp(12), dp(6));
        page.addView(advancedCard, new LinearLayout.LayoutParams(-1, -2));
        tool(advancedCard, R.drawable.ic_tool_network, R.string.ux_internet, () -> NetworkDialogs.showConnectionInfo(this, currentPalette), true);
        tool(advancedCard, R.drawable.ic_tool_signal, R.string.polish_039, this::showLiveSignal, true);
        tool(advancedCard, R.drawable.ic_signal, R.string.ux_signals, () -> executeHelpAction(HelpTopicRegistry.Action.SIGNAL_HISTORY), true);
        tool(advancedCard, R.drawable.ic_nav_activity, R.string.polish_038, this::showLiveTraffic, true);
        tool(advancedCard, R.drawable.ic_set_monitoring, R.string.ux_reliability, () -> openLinked(() -> {
            tab = 1; activitySection = 0; activityDetail = 1; allActivity = false;
        }), true);
        tool(advancedCard, R.drawable.ic_tool_usage, R.string.activity_title, () -> openLinked(() -> {
            tab = 1; activitySection = 0; allActivity = false;
        }), true);
        tool(advancedCard, R.drawable.ic_nav_settings, R.string.ux_network_guide, this::networkMode, true);
        tool(advancedCard, R.drawable.ic_tool_check, R.string.polish_040, this::showDiagnostics, true);
        tool(advancedCard, R.drawable.ic_set_privacy, R.string.ux_backup, () -> executeHelpAction(HelpTopicRegistry.Action.BACKUP_PRIVACY), false);
    }

    private void tool(LinearLayout group, int icon, int title, Runnable callback, boolean withDivider) {
        settingsRow(group, getString(title), null, callback, icon);
        if (withDivider) divider(group);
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

    private void buildUsage() {
        LinearLayout usage = column();
        page.addView(usage);
        if (!Usage.allowed(this)) {
            label(usage, getString(R.string.usage_title), 20, ink, true).setAccessibilityHeading(true);
            gap(usage, 12);
            label(usage, getString(R.string.ux_usage_off), 16, muted, false);
            gap(usage, 8);
            button(usage, getString(R.string.usage_enable_access), true, () -> systemSettings(Settings.ACTION_USAGE_ACCESS_SETTINGS));
            usage.addView(textAction(R.string.ux_usage_why, () -> DialogHelper.showWhyThisDialog(
                    this, R.string.help_why_usage_title, R.string.help_why_usage_body, null, null)));
            settingsRow(usage, getString(R.string.plan_title), this::openPlan);
            return;
        }
        String[] dateLabels = {getString(R.string.polish_004), getString(R.string.polish_005), getString(R.string.polish_006), getString(R.string.polish_007), getString(R.string.polish_008)};
        LinearLayout topFilterRow = new LinearLayout(this);
        topFilterRow.setOrientation(LinearLayout.HORIZONTAL);
        topFilterRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout transportHost = column();
        sectionChoices(transportHost, new String[]{getString(R.string.polish_009), getString(R.string.polish_010), "Wi-Fi"}, usageTransport.ordinal(),
                idx -> { usageTransport = AppUsageRepository.TransportFilter.values()[idx]; usageLimit = 5; render(); });
        topFilterRow.addView(transportHost, new LinearLayout.LayoutParams(0, -2, 1f));
        Button rangeChip = action(dateLabels[usageDateFilter] + " ▾", false, () -> {
            UiComponents.dialogBuilder(this, currentPalette)
                    .setTitle(getString(R.string.polish_004))
                    .setSingleChoiceItems(dateLabels, usageDateFilter, (d, idx) -> {
                        d.dismiss();
                        if (idx == 4) { pickCustomUsageRange(); return; }
                        usageDateFilter = idx; usageLimit = 5;
                        render();
                    })
                    .setNegativeButton(getString(R.string.polish_053), null)
                    .show();
        });
        rangeChip.setTextSize(13);
        rangeChip.setPadding(dp(12), dp(8), dp(12), dp(8));
        rangeChip.setMinHeight(dp(48));
        LinearLayout.LayoutParams rclp = new LinearLayout.LayoutParams(-2, -2);
        rclp.setMarginStart(dp(8));
        topFilterRow.addView(rangeChip, rclp);
        usage.addView(topFilterRow);
        LinearLayout body = column(); usage.addView(body); gap(body, 12);
        body.addView(UiComponents.loadingCard(this, currentPalette, getString(R.string.ux_usage_loading)));
        int revision = generation;
        var range = resolveUsageRange();
        long from = range[0], until = range[1];
        String rangeLabel = dateLabels[usageDateFilter];
        var transport = usageTransport;
        var sort = usageSort;
        boolean showSystem = usageShowSystem;
        String query = usageSearch;
        runIo(() -> {
            try {
                if (revision != generation) return;
                var days = Usage.daysInRange(this, from, until, () -> revision == generation);
                if (revision != generation) return;
                var totals = Usage.readRange(this, from, until);
                var daily = Usage.read(this, 0, false);
                var monthly = Usage.read(this, GuardService.settings(this).getInt("resetDay", 1), false);
                if (revision != generation) return;
                var appQuery = AppUsageRepository.query(this, from, until);
                if (revision != generation) return;
                var filteredApps = AppUsageRepository.filterAndSort(appQuery.entries(), transport, sort, showSystem, query);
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
                var zone = java.time.ZoneId.systemDefault();
                var cycleStart = java.time.Instant.ofEpochMilli(monthly.from()).atZone(zone).toLocalDate();
                var currentDay = java.time.Instant.ofEpochMilli(monthly.until()).atZone(zone).toLocalDate();
                var nextReset = Usage.nextReset(cycleStart, planConfig.resetDay());
                int cycleDaysTotal = (int) java.time.temporal.ChronoUnit.DAYS.between(cycleStart, nextReset);
                int elapsedDays = (int) java.time.temporal.ChronoUnit.DAYS.between(cycleStart, currentDay) + 1;
                var completedDailyBytes = new java.util.ArrayList<Long>();
                for (var day : Usage.daysInRange(this, monthly.from(), currentDay.atStartOfDay(zone).toInstant().toEpochMilli(), () -> revision == generation))
                    completedDailyBytes.add(day.mobile());
                var cycle = DataForecastEngine.cycle(completedDailyBytes, monthly.mobile(), savedBudgetMb(false), elapsedDays, cycleDaysTotal);
                var forecast = cycle.forecast();
                var insights = prefs.getBoolean(GuardPrefs.KEY_USAGE_INSIGHTS, true)
                        ? UsageInsightsEngine.evaluate(completedDailyBytes, daily.mobile(), daily.wifi(), filteredApps, transport, forecast)
                        : java.util.List.<UsageInsightsEngine.Insight>of();
                runOnUiThread(() -> {
                    if (revision != generation || isDestroyed()) return;
                    body.removeAllViews(); gap(body, 12);
                    Long selected = switch (transport) {
                        case COMBINED -> Usage.combined(totals.mobile(), totals.wifi());
                        case MOBILE -> totals.mobile();
                        case WIFI -> totals.wifi();
                    };
                    String total = selected != null ? bytes(selected) : getString(R.string.ux_unknown);
                    if (transport == AppUsageRepository.TransportFilter.COMBINED && (totals.mobile() == null ^ totals.wifi() == null))
                        total = getString(R.string.ux_usage_partial, bytes(totals.mobile() == null ? totals.wifi() : totals.mobile()));
                    LinearLayout summaryCard = column();
                    summaryCard.setBackground(UiComponents.cardDrawable(this, surface, hairline, 20f));
                    summaryCard.setPadding(dp(16), dp(14), dp(16), dp(14));
                    body.addView(summaryCard);
                    label(summaryCard, total, 30, ink, true).setAccessibilityHeading(true);
                    gap(summaryCard, 4);
                    label(summaryCard, getString(R.string.ux_usage_split,
                            totals.mobile() == null ? getString(R.string.ux_unknown) : bytes(totals.mobile()),
                            totals.wifi() == null ? getString(R.string.ux_unknown) : bytes(totals.wifi())), 14, ink, false);
                    long mobVal = totals.mobile() == null ? 0L : Math.max(0L, totals.mobile());
                    long wifiVal = totals.wifi() == null ? 0L : Math.max(0L, totals.wifi());
                    if (mobVal + wifiVal > 0L) {
                        gap(summaryCard, 10);
                        summaryCard.addView(Charts.proportionalBar(this, java.util.List.of(
                                new Charts.Slice(getString(R.string.polish_010), mobVal, chartColor(0)),
                                new Charts.Slice("Wi-Fi", wifiVal, chartColor(1))),
                                currentPalette.surfaceContainer,
                                getString(R.string.ux_usage_split, bytes(mobVal), bytes(wifiVal)), dp(8)));
                    }
                    gap(summaryCard, 6);
                    label(summaryCard, getString(R.string.ux_source, DateFormat.getTimeInstance(DateFormat.SHORT)
                            .format(new Date(appQuery.queriedAtWall()))), 12, muted, false);
                    gap(body, 16);
                    label(body, getString(R.string.usage_top_apps), 20, ink, true).setAccessibilityHeading(true);
                    gap(body, 8);
                    EditText searchBox = new EditText(this);
                    searchBox.setHint(R.string.ux_usage_search);
                    searchBox.setText(usageSearch);
                    searchBox.setSingleLine(true);
                    LinearLayout searchPill = UiComponents.pillSearchContainer(this, searchBox, currentPalette);
                    Button applySearch = action(getString(R.string.ux_usage_find), false, () -> {
                        usageSearch = searchBox.getText().toString(); usageLimit = 5;
                        render();
                    });
                    applySearch.setMinHeight(dp(40));
                    applySearch.setTextSize(13);
                    applySearch.setPadding(dp(12), dp(6), dp(12), dp(6));
                    LinearLayout.LayoutParams aslp = new LinearLayout.LayoutParams(-2, -2);
                    aslp.setMarginEnd(dp(4));
                    searchPill.addView(applySearch, aslp);
                    body.addView(searchPill);
                    gap(body, 8);
                    LinearLayout filterRow = equalHeightRow();
                    filterRow.setOrientation(LinearLayout.HORIZONTAL);
                    String[] sortNames = {getString(R.string.polish_034), getString(R.string.polish_035), getString(R.string.ux_app_sort), getString(R.string.polish_037)};
                    Button sortBtn = action(sortNames[usageSort.ordinal()] + " ▾", false, () -> {
                        UiComponents.dialogBuilder(this).setTitle(getString(R.string.polish_033)).setItems(sortNames, (d, w) -> {
                            usageSort = AppUsageRepository.SortOrder.values()[w];
                            render();
                        }).show();
                    });
                    sortBtn.setTextSize(13);
                    filterRow.addView(sortBtn, new LinearLayout.LayoutParams(0, -2, 1));
                    filterRow.addView(new Space(this), new LinearLayout.LayoutParams(dp(8), 1));
                    Button sysBtn = action(getString(usageShowSystem ? R.string.ux_usage_hide : R.string.ux_usage_show), usageShowSystem, () -> {
                        usageShowSystem = !usageShowSystem;
                        render();
                    });
                    sysBtn.setTextSize(13);
                    filterRow.addView(sysBtn, new LinearLayout.LayoutParams(0, -2, 1));
                    body.addView(filterRow);
                    gap(body, 10);
                    long measuredSum = 0L;
                    for (var app : filteredApps) measuredSum += app.totalFor(usageTransport);
                    if (!appQuery.isAvailableFor(usageTransport)) {
                        label(body, getString(R.string.ux_flow_missing), 14, muted, false);
                    } else if (filteredApps.isEmpty()) {
                        label(body, getString(R.string.ux_usage_none), 14, muted, false);
                    } else {
                        Long attributed = switch (transport) {
                            case MOBILE -> appQuery.totalMobile();
                            case WIFI -> appQuery.totalWifi();
                            case COMBINED -> Usage.combined(appQuery.totalMobile(), appQuery.totalWifi());
                        };
                        String attributedTotal = attributed == null ? getString(R.string.ux_unknown) : bytes(attributed);
                        if (transport == AppUsageRepository.TransportFilter.COMBINED && appQuery.isPartial())
                            attributedTotal = getString(R.string.ux_usage_partial, attributedTotal);
                        label(body, getString(R.string.ux_app_attributed, attributedTotal), 14, ink, true);
                        label(body, getString(R.string.ux_usage_apps, bytes(measuredSum)), 14, muted, false);
                        gap(body, 8);
                        LinearLayout appsCard = column();
                        appsCard.setBackground(UiComponents.cardDrawable(this, surface, hairline, 18f));
                        appsCard.setPadding(dp(14), dp(8), dp(14), dp(10));
                        body.addView(appsCard);
                        int maxApps = Math.min(usageLimit, filteredApps.size());
                        for (int i = 0; i < maxApps; i++) {
                            if (i > 0) { gap(appsCard, 6); divider(appsCard); }
                            var app = filteredApps.get(i);
                            long used = app.totalFor(usageTransport);
                            double sharePct = AppUsageRepository.sharePercent(used, measuredSum);
                            String sub = getString(R.string.ux_app_share, bytes(used), sharePct);
                            var pm = getPackageManager();
                            for (var b : appBudgets) {
                                if (b.uid() == app.uid() && (b.dailyMb() > 0 || b.monthlyMb() > 0)
                                        && AppBudgetStore.matchesCurrentUidIdentity(pm, b)) {
                                    sub += " · " + getString(R.string.ux_app_active);
                                    break;
                                }
                            }
                            settingsRow(appsCard, (i + 1) + ". " + appTitle(app), sub, () ->
                                    openAppDetail(app, appQuery.mobileAvailable(), appQuery.wifiAvailable(),
                                            appQuery.foregroundBreakdownSupported(), from, until));
                            if (measuredSum > 0 && used > 0) {
                                int barColor = app.systemApp() ? chartColor(5) : chartColor(0);
                                var barSlices = java.util.List.of(new Charts.Slice(app.label(), used, barColor));
                                long rest = Math.max(0L, measuredSum - used);
                                var fullSlices = rest > 0
                                        ? java.util.List.of(new Charts.Slice(app.label(), used, barColor), new Charts.Slice("Rest", rest, currentPalette.surfaceContainer))
                                        : barSlices;
                                View bar = Charts.proportionalBar(this, fullSlices, currentPalette.surfaceContainer,
                                        appTitle(app) + " " + Math.round(sharePct) + "%", dp(6));
                                appsCard.addView(bar);
                            }
                        }
                        if (filteredApps.size() > maxApps) {
                            button(body, getString(R.string.ux_usage_more, maxApps, filteredApps.size()), false, () -> {
                                usageLimit += 20; render();
                            });
                        }
                    }
                    gap(body, 12);
                    addUsageChart(body, days);
                    label(body, getString(R.string.ux_usage_note), 14, muted, false);
                    body.addView(textAction(R.string.ux_usage_why, () -> DialogHelper.showWhyThisDialog(
                            this, R.string.help_why_usage_title, R.string.help_why_usage_body, null, null)));
                    button(body, getString(R.string.ux_usage_csv), false, () -> {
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
                        String pLabel = getString(R.string.ux_flow_renew,
                                planConfig.planName().isBlank() ? getString(PLAN_TYPES[planConfig.type().ordinal()]) : planConfig.planName(),
                                planProgress.renewalDate(), planProgress.remainingDays());
                        label(body, pLabel, 14, ink, true);
                        if (PlanInput.daily(planConfig.type()) && planProgress.estimatedRemainingDailyBytes() != null) {
                            label(body, getString(R.string.ux_flow_left_day, bytes(planProgress.estimatedRemainingDailyBytes())), 13, muted, false);
                        }
                        if (PlanInput.cycle(planConfig.type()) && planProgress.estimatedRemainingCycleBytes() != null) {
                            label(body, getString(R.string.ux_flow_left_cycle, bytes(planProgress.estimatedRemainingCycleBytes())), 13, muted, false);
                        }
                        if (planConfig.type() == MobilePlanStore.PlanType.UNLIMITED_5G_DAILY && planProgress.estimatedFallbackBytes() > 0L) {
                            label(body, getString(R.string.ux_flow_share_today, bytes(planProgress.estimatedFallbackBytes())), 12, muted, false);
                        }
                    }
                    gap(body, 6);
                    button(body, getString(planConfig.type() == MobilePlanStore.PlanType.NONE ? R.string.plan_title : R.string.ux_plan_edit), false,
                            this::openPlan);
                    gap(body, 14);
                    renderForecast(body, cycle, cycleStart, nextReset, elapsedDays);
                    for (var ins : insights) {
                        gap(body, 6);
                        label(body, ins.title() + ": " + ins.detail(), 13, muted, false);
                    }
                    gap(body, 16); label(body, getString(R.string.ux_flow_reminders), 20, ink, true);
                    budgetProgress(body, getString(R.string.ux_flow_daily), daily.mobile(), savedBudgetMb(true));
                    budgetProgress(body, getString(R.string.ux_flow_monthly), monthly.mobile(), savedBudgetMb(false));
                    button(body, getString(R.string.ux_flow_edit), false, this::budget);
                    button(body, getString(R.string.ux_flow_system_limit), false, () -> systemSettings(Settings.ACTION_DATA_USAGE_SETTINGS, Settings.ACTION_WIRELESS_SETTINGS));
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

    private Bundle appDetail;

    private String appTitle(AppUsageRepository.AppEntry app) {
        if (app.uid() == android.app.usage.NetworkStats.Bucket.UID_REMOVED) return getString(R.string.ux_app_removed);
        if (app.uid() == android.app.usage.NetworkStats.Bucket.UID_TETHERING) return getString(R.string.ux_app_tether);
        if (app.uid() == android.os.Process.SYSTEM_UID) return getString(R.string.ux_app_system);
        if (app.packageName() == null) return getString(R.string.ux_app_restricted);
        if (!app.sharedUid()) return app.label();
        return app.label().replaceFirst(" [(][+]?[0-9]+ shared UID[)]$", "")
                + " · " + getString(R.string.ux_app_shared, app.packageCount());
    }

    private void openAppDetail(AppUsageRepository.AppEntry app, boolean mobile, boolean wifi,
                               boolean split, long from, long until) {
        Bundle state = new Bundle();
        state.putBoolean("mobile", mobile);
        state.putBoolean("wifi", wifi);
        state.putBoolean("split", split);
        state.putLong("from", from);
        state.putLong("until", until);
        state.putInt("uid", app.uid());
        state.putString("label", app.label());
        state.putString("package", app.packageName());
        state.putBoolean("system", app.systemApp());
        state.putBoolean("shared", app.sharedUid());
        state.putInt("count", app.packageCount());
        state.putLongArray("bytes", new long[]{app.mobileRx(), app.mobileTx(), app.wifiRx(), app.wifiTx(),
                app.mobileFg(), app.mobileBg(), app.wifiFg(), app.wifiBg()});
        navigate(() -> { scrollPositions.remove("appDetail"); appDetail = state; });
    }

    private void appDetails() {
        if (!Usage.allowed(this)) {
            label(page, getString(R.string.ux_usage_off), 16, muted, false);
            return;
        }
        Bundle state = appDetail;
        long[] values = state.getLongArray("bytes");
        var app = new AppUsageRepository.AppEntry(state.getInt("uid"), state.getString("label"),
                state.getString("package"), state.getBoolean("system"), state.getBoolean("shared"),
                state.getInt("count"), values[0], values[1], values[2], values[3], values[4], values[5], values[6], values[7]);
        var df = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT);
        label(page, appTitle(app), 22, ink, true).setAccessibilityHeading(true);
        label(page, getString(R.string.ux_range, df.format(new Date(state.getLong("from"))),
                df.format(new Date(state.getLong("until")))), 14, muted, false);
        boolean mobile = state.getBoolean("mobile"), wifi = state.getBoolean("wifi");
        String amount = bytes(app.totalFor(usageTransport));
        if (usageTransport == AppUsageRepository.TransportFilter.COMBINED && (!mobile || !wifi))
            amount = getString(R.string.ux_usage_partial, amount);
        gap(page, 16);
        label(page, amount, 30, ink, true);
        label(page, switch (usageTransport) {
            case COMBINED -> getString(R.string.polish_009);
            case MOBILE -> getString(R.string.polish_010);
            case WIFI -> "Wi-Fi";
        }, 15, muted, false);
        gap(page, 8);
        if (mobile && wifi) page.addView(Charts.proportionalBar(this, java.util.List.of(
                new Charts.Slice(getString(R.string.ux_mobile), app.mobileTotal(), chartColor(0)),
                new Charts.Slice("Wi-Fi", app.wifiTotal(), chartColor(1))), hairline,
                getString(R.string.ux_usage_split, bytes(app.mobileTotal()), bytes(app.wifiTotal())), dp(16)));
        transportDetails(getString(R.string.ux_mobile), mobile, app.mobileRx(), app.mobileTx(), app.mobileFg(), app.mobileBg());
        transportDetails("Wi-Fi", wifi, app.wifiRx(), app.wifiTx(), app.wifiFg(), app.wifiBg());
        gap(page, 16);
        var existing = AppBudgetStore.find(this, app.uid());
        boolean valid = existing == null || AppBudgetStore.matchesCurrentUidIdentity(getPackageManager(), existing);
        if (existing != null && valid) {
            label(page, getString(R.string.ux_daily, existing.dailyMb()), 15, ink, true);
            label(page, getString(R.string.ux_monthly, existing.monthlyMb()), 15, ink, true);
        }
        if (valid && app.uid() >= 0) button(page, getString(R.string.polish_058), true, () -> editAppBudget(app, existing));
        else label(page, getString(R.string.ux_app_identity), 14, muted, false);
        if (app.packageName() != null && !"android".equals(app.packageName())) {
            button(page, getString(R.string.polish_059), false, () -> {
                try {
                    startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                            .setData(android.net.Uri.parse("package:" + app.packageName())));
                } catch (ActivityNotFoundException | SecurityException ignored) {
                    Toast.makeText(this, R.string.ux_unknown, Toast.LENGTH_SHORT).show();
                }
            });
        }
        var technical = column();
        technical.setVisibility(state.getBoolean("technical") ? View.VISIBLE : View.GONE);
        if (app.packageName() != null) label(technical, app.packageName(), 14, ink, false);
        label(technical, "UID · " + app.uid(), 14, ink, false);
        if (mobile && wifi && state.getBoolean("split")
                && app.foregroundBytes() + app.backgroundBytes() == app.combinedTotal()) {
            eventField(technical, R.string.ux_app_fg, bytes(app.foregroundBytes()));
            eventField(technical, R.string.ux_app_bg, bytes(app.backgroundBytes()));
        }
        page.addView(textAction(R.string.ux_app_tech, () -> {
            state.putBoolean("technical", !state.getBoolean("technical"));
            technical.setVisibility(state.getBoolean("technical") ? View.VISIBLE : View.GONE);
        }));
        page.addView(technical);
    }

    private void transportDetails(String name, boolean available, long rx, long tx, long fg, long bg) {
        gap(page, 16);
        String missing = getString(R.string.ux_unknown);
        label(page, name + " · " + (available ? bytes(rx + tx) : missing), 18, ink, true);
        if (!available) return;
        eventField(page, R.string.ux_app_download, bytes(rx));
        eventField(page, R.string.ux_app_upload, bytes(tx));
        boolean split = appDetail.getBoolean("split") && fg + bg == rx + tx;
        eventField(page, R.string.ux_app_fg, split ? bytes(fg) : missing);
        eventField(page, R.string.ux_app_bg, split ? bytes(bg) : missing);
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
                .setTitle(getString(R.string.ux_flow_app_budget, app.label()))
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
                        app.uid(), app.label(), app.packageName(), app.sharedUid(), daily, monthly, existing == null ? 80 : existing.warnPercent()));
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

    private void renderForecast(LinearLayout body, DataForecastEngine.Cycle cycle,
                                java.time.LocalDate cycleStart, java.time.LocalDate nextReset, int elapsedDays) {
        int cycleDaysTotal = (int) java.time.temporal.ChronoUnit.DAYS.between(cycleStart, nextReset);
        var forecast = cycle.forecast();
        label(body, getString(R.string.ux_forecast), 20, ink, true);
        label(body, getString(R.string.ux_range, cycleStart, nextReset.minusDays(1)), 14, muted, false);
        if (!forecast.sufficientHistory()) {
            label(body, getString(R.string.ux_fc_missing), 14, muted, false);
        } else {
            String used = getString(R.string.ux_fc_used, Formatters.formatDecimalBytes(forecast.usedBytes()));
            String projection = getString(R.string.ux_fc_end, Formatters.formatDecimalBytes(forecast.estimatedCycleTotalBytes()));
            String basis = getString(R.string.ux_basis, forecast.validDaysUsed(),
                    Formatters.formatDecimalBytes(Math.round(forecast.dailyAverageBytes())), cycleDaysTotal - elapsedDays);
            label(body, used, 16, ink, true);
            label(body, projection, 16, ink, true);
            body.addView(Charts.forecastChart(this, cycle.cumulative(), forecast.estimatedCycleTotalBytes(),
                    forecast.limitBytes(), cycleDaysTotal, chartColor(1), chartColor(0), accent, hairline,
                    used + ". " + projection + ". " + basis, dp(136)));
            label(body, getString(R.string.ux_fc_scale, Formatters.formatDecimalBytes(Math.max(1L, Math.max(forecast.limitBytes(),
                    forecast.estimatedCycleTotalBytes()))), cycleDaysTotal), 13, muted, false);
            label(body, basis, 14, muted, false);
            if (forecast.limitBytes() > 0) {
                label(body, getString(R.string.ux_fc_limit, Formatters.formatDecimalBytes(forecast.limitBytes()),
                        Formatters.formatDecimalBytes(forecast.suggestedDailyBytes())), 14, muted, false);
                if (forecast.likelyToExceed()) label(body, getString(R.string.ux_fc_over), 16, accent, true);
            }
        }
    }

    private void budgetProgress(LinearLayout parent, String title, Long used, long limitMb) {
        gap(parent, 12);
        long usedVal = used == null ? -1L : used;
        double percent = used == null || limitMb == 0 ? 0 : used * 100.0 / (limitMb * 1000000.0);
        String statusText = Charts.formatBudgetStatus(usedVal, limitMb);
        label(parent, title + " - " + statusText, 16, ink, false);
        if (limitMb > 0 && used != null) {
            int semColor = percent >= 100.0 ? currentPalette.error : percent >= 80.0 ? currentPalette.warning : currentPalette.ok;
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
        if (total == 0) { label(parent, getString(R.string.ux_flow_empty_chart), 16, muted, false); return; }
        int index = 0;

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
        int safeIndex = Math.floorMod(index, 6);
        if (safeIndex == 0 && currentPalette != null) return currentPalette.accent;
        int color = Charts.semanticColor(safeIndex, dark);
        // Ensure secondary series stays clearly distinct when dynamic accent is near-teal.
        if (safeIndex == 1 && currentPalette != null && colorDistance(currentPalette.accent, color) < 95) {
            return Charts.semanticColor(2, dark);
        }
        return color;
    }

    private static double colorDistance(int a, int b) {
        int dr = android.graphics.Color.red(a) - android.graphics.Color.red(b);
        int dg = android.graphics.Color.green(a) - android.graphics.Color.green(b);
        int db = android.graphics.Color.blue(a) - android.graphics.Color.blue(b);
        return Math.sqrt(dr * dr + dg * dg + db * db);
    }

    private void addUsageChart(LinearLayout parent, java.util.List<Usage.DayReading> days) {
        if (days.isEmpty()) { label(parent, getString(R.string.ux_flow_empty_usage), 14, muted, false); return; }
        if (days.size() == 1) {
            var day = days.get(0);
            label(parent, getString(R.string.polish_031), 16, ink, true);
            label(parent, getString(R.string.ux_mobile) + " · " + (day.mobile() == null ? getString(R.string.ux_unknown) : bytes(day.mobile())), 16, ink, true);
            label(parent, "Wi-Fi: " + (day.wifi() == null ? getString(R.string.ux_unknown) : bytes(day.wifi())), 16, ink, true);
            if (day.mobile() != null && day.wifi() != null) {
                gap(parent, 8);
                parent.addView(Charts.proportionalBar(this, java.util.List.of(
                        new Charts.Slice(getString(R.string.polish_010), day.mobile(), chartColor(0)),
                        new Charts.Slice("Wi-Fi", day.wifi(), chartColor(1))), hairline,
                        getString(R.string.ux_mobile) + " " + bytes(day.mobile()) + ", Wi-Fi " + bytes(day.wifi()), dp(18)));
            }
            label(parent, getString(R.string.polish_032), 13, muted, false);
            return;
        }
        label(parent, getString(R.string.ux_bars_label), 16, ink, true);
        label(parent, getString(R.string.ux_bars_key), 14, muted, false);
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
                track.setContentDescription(date + ", " + transport + ": " + (amount == null ? getString(R.string.ux_unknown) : bytes(amount)) + " · " + getString(R.string.ux_android_report));
                track.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);

                pair.addView(track, new LinearLayout.LayoutParams(dp(20), dp(132)));
            }
            bucket.setMinimumHeight(getResources().getDimensionPixelSize(R.dimen.minimum_touch_target)); bucket.setFocusable(true); bucket.setClickable(true);
            String amountsText = getString(R.string.ux_mobile) + " · " + (day.mobile() == null ? getString(R.string.ux_unknown) : bytes(day.mobile())) + "\nWi-Fi: " + (day.wifi() == null ? getString(R.string.ux_unknown) : bytes(day.wifi()));
            bucket.setContentDescription(date + ", " + amountsText + " · " + getString(R.string.ux_android_report));
            bucket.setOnClickListener(v -> UiComponents.dialogBuilder(this).setTitle(date).setMessage(amountsText + "\n" + getString(R.string.ux_android_report)).setPositiveButton(getString(R.string.polish_052), null).show());
            bucket.addView(pair);
            TextView dateLabel = label(bucket, new java.text.SimpleDateFormat("d MMM", java.util.Locale.getDefault()).format(new Date(day.from())), 12, muted, false); dateLabel.setGravity(Gravity.CENTER); dateLabel.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            plot.addView(bucket, new LinearLayout.LayoutParams(dp(56), -2));
            label(details, date + " · " + getString(R.string.ux_mobile) + " · " + (day.mobile() == null ? getString(R.string.ux_unknown) : bytes(day.mobile())) + " \u00b7 Wi-Fi: " + (day.wifi() == null ? getString(R.string.ux_unknown) : bytes(day.wifi())), 14, ink, false);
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
        var format = android.icu.text.MeasureFormat.getInstance(
                getResources().getConfiguration().getLocales().get(0), android.icu.text.MeasureFormat.FormatWidth.SHORT);
        if (seconds < 60) return format.formatMeasures(new android.icu.util.Measure(seconds, android.icu.util.MeasureUnit.SECOND));
        var minutes = new android.icu.util.Measure(seconds / 60 % 60, android.icu.util.MeasureUnit.MINUTE);
        return seconds < 3600 ? format.formatMeasures(minutes)
                : format.formatMeasures(new android.icu.util.Measure(seconds / 3600, android.icu.util.MeasureUnit.HOUR), minutes);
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
            UiComponents.dialogBuilder(this).setTitle(getString(R.string.ux_flow_access))
                    .setMessage(getString(R.string.ux_flow_access_body))
                    .setPositiveButton(getString(R.string.ux_flow_access_action), (d, w) -> systemSettings(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                    .setNegativeButton(getString(R.string.polish_054), null).show();
            return;
        }
        AlertDialog dialog = UiComponents.dialogBuilder(this).setTitle(resetDay == 0 ? getString(R.string.polish_004) : getString(R.string.polish_007))
                .setMessage(getString(R.string.ux_flow_reading)).setPositiveButton(getString(R.string.polish_052), null).show();
        runIo(() -> {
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
        if (value == null) return getString(R.string.ux_unknown);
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
        label(form, getString(R.string.ux_budget_guide), 14, muted, false);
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
                    Toast.makeText(this, getString(R.string.ux_budget_removed), Toast.LENGTH_SHORT).show();
                    return;
                }
                long dailyLimit = parseOptionalBudget(daily);
                long monthlyLimit = parseOptionalBudget(monthly);
                int reset = Integer.parseInt(day.getText().toString());
                if (reset < 1 || reset > 31) { day.setError(getString(R.string.ux_budget_day)); return; }
                prefs.edit().putLong("budgetDailyMb", dailyLimit).putLong("budgetMonthlyMb", monthlyLimit)
                        .putInt("resetDay", reset).remove("budgetMb").remove("budgetDaily").apply();
                if (GuardService.running) send(GuardService.REFRESH_BUDGET, 0);
                dialog.dismiss();
            } catch (NumberFormatException error) {
                Toast.makeText(this, getString(R.string.ux_budget_check), Toast.LENGTH_SHORT).show();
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
            field.setError(getString(R.string.ux_budget_number));
            throw error;
        }
        if (limit < 0 || limit > 100000000) {
            field.setError(getString(R.string.ux_budget_number));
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
            UiComponents.dialogBuilder(this).setTitle(getString(R.string.ux_flow_widget))
                    .setMessage(R.string.ux_widget_guide)
                    .setPositiveButton(getString(R.string.polish_052), null).show();
        }
    }

    private String profileName(String id) {
        return getString(switch (id) {
            case GuardPrefs.PROFILE_SENSITIVE -> R.string.ux_sensitive;
            case GuardPrefs.PROFILE_BALANCED -> R.string.ux_profile_balanced;
            case GuardPrefs.PROFILE_MINIMAL -> R.string.ux_minimal;
            default -> R.string.polish_008;
        });
    }

    private void settings() {
        if (settingsCategory.isEmpty()) {
            label(page, getString(R.string.nav_settings), 28, ink, true).setAccessibilityHeading(true);
            gap(page, 14);
        } else {
            LinearLayout bar = new LinearLayout(this);
            bar.setOrientation(LinearLayout.HORIZONTAL);
            bar.setGravity(Gravity.CENTER_VERTICAL);
            android.widget.ImageButton back = new android.widget.ImageButton(this);
            back.setImageResource(R.drawable.ic_chevron);
            back.setRotation(180f);
            back.setImageTintList(android.content.res.ColorStateList.valueOf(ink));
            back.setBackground(UiComponents.cardDrawable(this, currentPalette.surfaceContainer, hairline, 999f));
            back.setContentDescription(getString(origins.isEmpty() || origins.get(origins.size()-1).getInt("tab") == 2 && origins.get(origins.size()-1).getString("category", "").isEmpty() ? R.string.polish_050 : R.string.ux_back));
            back.setOnClickListener(v -> navigateBack());
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(dp(44), dp(44));
            blp.setMarginEnd(dp(12));
            bar.addView(back, blp);
            TextView heading = UiComponents.text(this, categoryLabel(settingsCategory), 22, ink, true);
            heading.setAccessibilityHeading(true);
            bar.addView(heading, new LinearLayout.LayoutParams(0, -2, 1f));
            page.addView(bar);
            gap(page, 14);
        }

        var prefs = GuardService.settings(this);
        if (settingsCategory.isEmpty()) {
            EditText searchBox = new EditText(this);
            searchBox.setHint(R.string.settings_search_hint);
            searchBox.setText(settingsSearchQuery);
            searchBox.setSelection(settingsSearchQuery.length());
            searchBox.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);
            searchBox.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                    | android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
            searchBox.setSingleLine(true);
            LinearLayout searchRow = UiComponents.pillSearchContainer(this, searchBox, currentPalette);
            Button clearBtn = action(getString(R.string.polish_057), false, () -> {
                settingsSearchQuery = "";
                searchBox.setText("");
            });
            clearBtn.setVisibility(settingsSearchQuery.isEmpty() ? View.GONE : View.VISIBLE);
            clearBtn.setMinHeight(dp(40));
            LinearLayout.LayoutParams clrLp = new LinearLayout.LayoutParams(-2, -2);
            clrLp.setMarginEnd(dp(4));
            searchRow.addView(clearBtn, clrLp);
            page.addView(searchRow);
            gap(page, 10);
            LinearLayout searchHost = column();
            page.addView(searchHost);

            String[] summaries = {
                    getString(R.string.ux_prefs_monitor),
                    getString(R.string.ux_prefs_delay, prefs.getInt("dropSeconds", 5), prefs.getInt("recoverySeconds", 10)),
                    getString(R.string.ux_prefs_profile),
                    prefs.getBoolean("quiet", false) ? formatTime(prefs.getInt("quietStart", 1320)) + " – "
                            + formatTime(prefs.getInt("quietEnd", 420)) : getString(R.string.ux_prefs_quiet),
                    getString(R.string.ux_prefs_data), getString(R.string.ux_prefs_theme),
                    getString(R.string.ux_prefs_privacy), getString(R.string.cat_help_summary),
                    getString(R.string.ux_prefs_version, getPackageInfoVersion())
            };
            LinearLayout categories = column();
            categories.setBackground(UiComponents.cardDrawable(this, surface, hairline, 18f));
            categories.setPadding(dp(12), dp(6), dp(12), dp(6));
            page.addView(categories);
            LinearLayout first = column();
            LinearLayout second = column();
            arrangeSections(categories, first, second);
            int split = (CATEGORY_NAMES.length + 1) / 2;
            for (int i = 0; i < CATEGORY_NAMES.length; i++) {
                final String category = CATEGORY_NAMES[i];
                LinearLayout group = i < split ? first : second;
                settingsRow(group, category, summaries[i], () -> navigate(() -> settingsCategory = category));
                if (i < CATEGORY_NAMES.length - 1 && (i != split - 1 || !canPairSections())) divider(group);
            }

            Runnable renderSearchResults = () -> {
                searchHost.removeAllViews();
                String q = settingsSearchQuery == null ? "" : SettingsSearchRegistry.normalize(settingsSearchQuery);
                boolean searching = !q.isEmpty();
                clearBtn.setVisibility(!settingsSearchQuery.isEmpty() ? View.VISIBLE : View.GONE);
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
                            () -> openLinked(() -> settingsCategory = CATEGORY_NAMES[7]));
                    return;
                }
                LinearLayout resCard = cardInto(searchHost);
                for (int ri = 0; ri < results.size(); ri++) {
                    if (ri > 0) divider(resCard);
                    var item = results.get(ri);
                    String title = item.titleRes() != 0 ? getString(item.titleRes()) : item.titleEn();
                    int category = switch (item.action()) {
                        case MONITORING -> 0;
                        case ALERTS -> 1;
                        case PROFILES -> 2;
                        case QUIET -> 3;
                        case PLAN_DATA -> 4;
                        case APPEARANCE -> 5;
                        case BACKUP_PRIVACY -> 6;
                        case HELP_CENTER -> 7;
                        case ABOUT -> 8;
                        default -> -1;
                    };
                    settingsRow(resCard, title, category < 0 ? null : summaries[category], () -> executeHelpAction(item.action()));
                }
            };
            renderSearchResults.run();
            searchBox.addTextChangedListener(new android.text.TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
                @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                    if (searchBox.getRootView() != getWindow().getDecorView()) return;
                    settingsSearchQuery = s == null ? "" : s.toString();
                    updateAboutBack();
                    currentScroll.scrollTo(0, 0);
                    renderSearchResults.run();
                }
                @Override public void afterTextChanged(android.text.Editable s) { }
            });
            return;
        }
        if (settingsCategory.equals(CATEGORY_NAMES[0])) {
        LinearLayout monitoringCard = card();
        settingsRow(monitoringCard, getString(R.string.ux_setting_status), GuardService.status, this::showDiagnostics);
        divider(monitoringCard);
        settingsRow(monitoringCard, getString(R.string.ux_setting_why), getString(R.string.ux_setting_why_detail),
                () -> DialogHelper.showWhyThisDialog(this, R.string.help_why_monitoring_title, R.string.help_why_monitoring_body,
                        getString(R.string.ux_setting_help), () -> openLinked(() -> settingsCategory = CATEGORY_NAMES[7])));
        divider(monitoringCard);
        toggle(monitoringCard, getString(R.string.ux_setting_signal), getString(R.string.ux_setting_signal_detail),
                GuardPrefs.KEY_SIGNAL_HISTORY_ENABLED, true);
        divider(monitoringCard);
        settingsRow(monitoringCard, getString(R.string.ux_setting_connection), getString(R.string.ux_setting_connection_detail),
                () -> NetworkDialogs.showConnectionInfo(this, currentPalette));
        divider(monitoringCard);
        settingsRow(monitoringCard, getString(R.string.ux_guide), getString(R.string.ux_purpose), () -> showOnboarding(true));
        divider(monitoringCard);
        settingsRow(monitoringCard, getString(R.string.ux_setting_permissions), getString(R.string.ux_setting_permissions_detail), this::showPermissionGuide);
        divider(monitoringCard);
        settingsRow(monitoringCard, getString(R.string.ux_setting_tile), getString(R.string.ux_setting_tile_detail),
                this::showQuickSettingsHelp);
        divider(monitoringCard);
        settingsRow(monitoringCard, getString(R.string.ux_setting_widget), getString(R.string.ux_setting_widget_detail),
                this::pinHomeWidget);
        divider(monitoringCard);
        settingsRow(monitoringCard, getString(R.string.ux_setting_battery), getString(R.string.ux_setting_battery_detail), this::showDiagnostics);

        gap(page, 16);
        }
        if (settingsCategory.equals(CATEGORY_NAMES[1])) {
        LinearLayout alertsCard = card();
        toggle(alertsCard, getString(R.string.ux_setting_ask), getString(R.string.ux_setting_ask_detail), "checkIn", true);
        divider(alertsCard);
        toggle(alertsCard, getString(R.string.ux_setting_recover), getString(R.string.ux_setting_recover_detail), "recovery", false);
        divider(alertsCard);
        toggle(alertsCard, getString(R.string.ux_setting_outage), getString(R.string.ux_setting_outage_detail), "outageAlert", false);
        divider(alertsCard);
        toggle(alertsCard, getString(R.string.ux_setting_roam), getString(R.string.ux_setting_roam_detail), "roamingAlert", false);
        divider(alertsCard);
        toggle(alertsCard, getString(R.string.ux_setting_weekly), getString(R.string.ux_setting_weekly_detail), GuardPrefs.KEY_WEEKLY_SUMMARY, false);
        divider(alertsCard);
        settingsRow(alertsCard, getString(R.string.polish_048),
                getString(R.string.ux_prefs_delay, prefs.getInt("dropSeconds", 5), prefs.getInt("recoverySeconds", 10)),
                this::alertTiming);
        divider(alertsCard);
        settingsRow(alertsCard, getString(R.string.ux_setting_interval),
                getString(R.string.ux_repeat_minutes, prefs.getInt("reminderMinutes", 5)), this::reminderTiming);
        divider(alertsCard);
        settingsRow(alertsCard, getString(R.string.ux_setting_sound), getString(R.string.ux_setting_sound_detail),
                () -> openNotificationChannelSettings("drops"));
        divider(alertsCard);
        settingsRow(alertsCard, getString(R.string.ux_setting_test), getString(R.string.ux_setting_test_detail), () -> {
            if (!getSystemService(NotificationManager.class).areNotificationsEnabled()) {
                Toast.makeText(this, getString(R.string.ux_setting_enable), Toast.LENGTH_LONG).show();
                return;
            }
            send("testAlert", 0);
        });
        divider(alertsCard);
        settingsRow(alertsCard, getString(R.string.ux_setting_channels), getString(R.string.ux_setting_channels_detail),
                () -> openNotificationChannelSettings(null));

        gap(page, 16);
        }
        if (settingsCategory.equals(CATEGORY_NAMES[2])) {
        LinearLayout profileCard = card();
        String activeProfile = AlertProfile.resolveProfile(prefs);
        label(profileCard, getString(R.string.ux_profile_edit, profileName(activeProfile)), 14, muted, false);
        gap(profileCard, 8);
        for (AlertProfile.Config preset : AlertProfile.presets()) {
            boolean selected = preset.id().equals(activeProfile);
            String name = profileName(preset.id());
            String summary = getString(R.string.ux_prefs_delay, preset.dropSeconds(), preset.recoverySeconds())
                    + " · " + getString(R.string.ux_repeat_minutes, preset.reminderMinutes())
                    + " · " + getString(R.string.ux_profile_flags,
                            getString(preset.recoveryAlert() ? R.string.ux_setting_enabled : R.string.ux_setting_off),
                            getString(preset.outageAlert() ? R.string.ux_setting_enabled : R.string.ux_setting_off));
            settingsRow(profileCard, selected ? getString(R.string.ux_profile_active, name) : name, summary, () -> {
                AlertProfile.apply(prefs, preset);
                if (GuardService.running) send("refreshTiming", 0);
                render();
            });
            divider(profileCard);
        }
        settingsRow(profileCard, getString(R.string.polish_008), getString(R.string.ux_profile_custom), this::alertTiming);
        gap(page, 16);
        }
        if (settingsCategory.equals(CATEGORY_NAMES[3])) {
        LinearLayout pauseCard = card();
        toggle(pauseCard, getString(R.string.ux_setting_call), getString(R.string.ux_setting_call_detail), "call", true);
        divider(pauseCard);
        toggle(pauseCard, getString(R.string.ux_setting_saver), getString(R.string.ux_setting_saver_detail), "battery", false);
        divider(pauseCard);
        toggle(pauseCard, getString(R.string.ux_setting_quiet), getString(R.string.ux_setting_quiet_detail), "quiet", false);
        divider(pauseCard);
        int quietStart = prefs.getInt("quietStart", 22 * 60);
        int quietEnd = prefs.getInt("quietEnd", 7 * 60);
        settingsRow(pauseCard, getString(R.string.polish_049), formatTime(quietStart) + " - " + formatTime(quietEnd), this::quietSchedule);

        gap(page, 16);
        }
        if (settingsCategory.equals(CATEGORY_NAMES[4])) {
        LinearLayout dataCard = card();
        settingsRow(dataCard, getString(R.string.ux_setting_why_data), getString(R.string.ux_setting_why_data_detail),
                () -> DialogHelper.showWhyThisDialog(this, R.string.help_why_usage_title, R.string.help_why_usage_body, null, null));
        divider(dataCard);
        settingsRow(dataCard, getString(R.string.ux_setting_access), Usage.allowed(this) ? getString(R.string.ux_setting_enabled) : getString(R.string.ux_setting_disabled), () -> systemSettings(Settings.ACTION_USAGE_ACCESS_SETTINGS));
        divider(dataCard);
        settingsRow(dataCard, getString(R.string.plan_title), getString(PLAN_TYPES[MobilePlanStore.load(prefs).type().ordinal()]),
                this::openPlan);
        divider(dataCard);
        settingsRow(dataCard, getString(R.string.ux_setting_usage), getString(R.string.ux_setting_usage_detail), this::usageMenu);
        divider(dataCard);
        settingsRow(dataCard, getString(R.string.ux_setting_budgets), getString(R.string.ux_setting_budgets_detail), this::budget);
        divider(dataCard);
        toggle(dataCard, getString(R.string.ux_setting_insights), getString(R.string.ux_setting_insights_detail),
                GuardPrefs.KEY_USAGE_INSIGHTS, true);
        divider(dataCard);
        settingsRow(dataCard, getString(R.string.ux_setting_limit), getString(R.string.ux_setting_limit_detail), () ->
                systemSettings(Settings.ACTION_DATA_USAGE_SETTINGS, Settings.ACTION_WIRELESS_SETTINGS));

        gap(page, 16);
        }
        if (settingsCategory.equals(CATEGORY_NAMES[5])) {
        LinearLayout appearanceCard = card();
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
        String themeName = themeMode == GuardPrefs.THEME_LIGHT ? getString(R.string.ux_setting_light)
                : themeMode == GuardPrefs.THEME_DARK ? getString(R.string.ux_setting_dark) : getString(R.string.ux_setting_system);
        settingsRow(appearanceCard, getString(R.string.polish_045), themeName, () -> {
            UiComponents.dialogBuilder(this)
                    .setTitle(getString(R.string.ux_setting_theme))
                    .setSingleChoiceItems(new String[]{getString(R.string.ux_setting_system), getString(R.string.ux_setting_light), getString(R.string.ux_setting_dark)}, themeMode, (d, which) -> {
                        prefs.edit().putInt(GuardPrefs.KEY_THEME_MODE, which).apply();
                        androidx.appcompat.app.AppCompatDelegate.setDefaultNightMode(
                                which == GuardPrefs.THEME_LIGHT ? androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_NO
                                        : which == GuardPrefs.THEME_DARK ? androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_YES
                                        : androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);
                        d.dismiss();
                        recreate();
                    })
                    .setNegativeButton(getString(R.string.polish_054), null)
                    .show();
        });
        divider(appearanceCard);
        toggle(appearanceCard, getString(R.string.ux_setting_dynamic), getString(R.string.ux_setting_dynamic_detail), GuardPrefs.KEY_DYNAMIC_COLOR, false);
        divider(appearanceCard);
        toggle(appearanceCard, getString(R.string.ux_setting_motion), getString(R.string.ux_setting_motion_detail), GuardPrefs.KEY_REDUCED_MOTION, false);
        divider(appearanceCard);
        settingsRow(appearanceCard, getString(R.string.ux_setting_layout), getString(R.string.ux_setting_layout_detail),
                () -> NetworkDialogs.showHomeLayoutDialog(this, currentPalette, this::render));
        gap(page, 16);
        }
        if (settingsCategory.equals(CATEGORY_NAMES[6])) {
        LinearLayout historyCard = card();
        settingsRow(historyCard, getString(R.string.ux_setting_why_backup), getString(R.string.ux_setting_why_backup_detail),
                () -> DialogHelper.showWhyThisDialog(this, R.string.help_why_backup_title, R.string.help_why_backup_body, null, null));
        divider(historyCard);
        int retDays = prefs.getInt(GuardPrefs.KEY_RETENTION_DAYS, GuardPrefs.DEFAULT_RETENTION_DAYS);
        String retLabel = retDays <= 0 ? getString(R.string.ux_setting_unlimited) : getResources().getQuantityString(R.plurals.retention_days, retDays, retDays);
        settingsRow(historyCard, getString(R.string.polish_046), retLabel + " - DB size " + Formatters.formatDecimalBytes(History.databaseSizeBytes(this)), () -> {
            int[] dayOptions = {7, 30, 90, GuardPrefs.RETENTION_UNLIMITED};
            String[] dayNames = {getString(R.string.polish_006), getString(R.string.ux_setting_thirty), getString(R.string.ux_setting_ninety), getString(R.string.ux_setting_unlimited)};
            int sel = 1;
            for (int i = 0; i < dayOptions.length; i++) if (dayOptions[i] == retDays) sel = i;
            UiComponents.dialogBuilder(this).setTitle(getString(R.string.polish_046))
                    .setSingleChoiceItems(dayNames, sel, (d, w) -> {
                        int chosen = dayOptions[w];
                        prefs.edit().putInt(GuardPrefs.KEY_RETENTION_DAYS, chosen).apply();
                        runIo(() -> {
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
                ? getString(R.string.ux_backup_time, DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(new Date(lastBkp)))
                : getString(R.string.ux_setting_backup_detail);
        settingsRow(historyCard, getString(R.string.ux_setting_backup), bkpSub, this::showBackupExportOptions);
        divider(historyCard);
        int remDays = prefs.getInt(GuardPrefs.KEY_BACKUP_REMINDER_DAYS, 0);
        settingsRow(historyCard, getString(R.string.ux_setting_reminder), remDays <= 0 ? getString(R.string.ux_setting_manual) : getString(R.string.ux_backup_days, remDays),
                () -> {
                    int[] opts = {0, 7, 30, 90};
                    String[] labels = {getString(R.string.ux_setting_off), getString(R.string.ux_setting_week), getString(R.string.ux_setting_month), getString(R.string.ux_setting_quarter)};
                    int sel = 0;
                    for (int i = 0; i < opts.length; i++) if (opts[i] == remDays) sel = i;
                    UiComponents.dialogBuilder(this).setTitle(getString(R.string.ux_setting_reminder_title))
                            .setSingleChoiceItems(labels, sel, (dlg, w) -> {
                                prefs.edit().putInt(GuardPrefs.KEY_BACKUP_REMINDER_DAYS, opts[w]).apply();
                                dlg.dismiss();
                                render();
                            }).setNegativeButton(R.string.polish_054, null).show();
                });
        divider(historyCard);
        settingsRow(historyCard, getString(R.string.ux_setting_restore), getString(R.string.ux_setting_restore_detail), () -> {
            startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT)
                    .addCategory(Intent.CATEGORY_OPENABLE)
                    .setType("*/*"), BACKUP_IMPORT);
        });
        divider(historyCard);
        settingsRow(historyCard, getString(R.string.ux_setting_storage), getString(R.string.ux_setting_storage_detail), () -> runIo(() -> {
            var st = History.get(this).storageStats(this);
            runOnUiThread(() -> UiComponents.dialogBuilder(this)
                    .setTitle(getString(R.string.ux_setting_storage_title))
                    .setMessage(getString(R.string.ux_storage_info, Formatters.formatDecimalBytes(st.dbBytes()),
                                    st.eventCount(), st.observationCount(), st.signalSampleCount(), st.speedTestCount()))
                    .setPositiveButton(R.string.polish_053, null)
                    .show());
        }));
        divider(historyCard);
        settingsRow(historyCard, getString(R.string.ux_setting_report), getString(R.string.ux_setting_report_detail), this::showDiagnosticReportDialog);
        divider(historyCard);
        settingsRow(historyCard, getString(R.string.ux_setting_export), getString(R.string.ux_setting_export_detail), this::previewExport);
        divider(historyCard);
        settingsRow(historyCard, getString(R.string.ux_setting_privacy), getString(R.string.ux_setting_privacy_detail), () ->
                document(getString(R.string.ux_setting_privacy_title), "privacy.txt"));
        divider(historyCard);
        settingsRow(historyCard, getString(R.string.ux_setting_cleanup), getString(R.string.ux_setting_cleanup_detail), () -> UiComponents.dialogBuilder(this)
                .setTitle(getString(R.string.ux_setting_clear_title))
                .setMessage(getString(R.string.ux_setting_clear_note))
                .setPositiveButton(getString(R.string.ux_setting_clear_all), (dialog, which) -> runIo(() -> {
                String message;
                    try { History.get(this).clear(); message = getString(R.string.ux_setting_cleared); }
                    catch (RuntimeException error) { message = getString(R.string.ux_setting_clear_error); }
                    String result = message;
                    runOnUiThread(() -> { Toast.makeText(this, result, Toast.LENGTH_SHORT).show(); render(); });
                }))
                .setNeutralButton(getString(R.string.ux_setting_clear_samples), (dialog, which) -> runIo(() -> {
                String message;
                    try { History.get(this).clearSignalSamplesOnly(); message = getString(R.string.ux_setting_samples_done); }
                    catch (RuntimeException error) { message = getString(R.string.ux_setting_samples_error); }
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
        settingsRow(aboutCard, getString(R.string.ux_notes_title), getString(R.string.ux_notes_sub),
                () -> AboutAndHelp.showReleaseNotes(this, getPackageInfoVersion()));
        divider(aboutCard);
        settingsRow(aboutCard, getString(R.string.ux_update_check), getString(R.string.ux_update_manual), this::checkForUpdates);
        divider(aboutCard);
        settingsRow(aboutCard, getString(R.string.ux_release_history), getString(R.string.ux_release_sub), () -> openLink(AppUpdates.REPO + "/releases"));
        divider(aboutCard);
        settingsRow(aboutCard, getString(R.string.ux_about_app), getString(R.string.ux_about_version, getPackageInfoVersion()), () -> setAbout(true));
        }
    }

    private void showOnboarding(boolean fromSettings) {
        navigate(() -> {
            showingSetup = true;
            setupReopened = fromSettings;
            setupHelp = false;
            scrollPositions.remove("setup");
        });
    }

    private void finishSetup() {
        GuardPrefs.markOnboardingDone(GuardService.settings(this));
        navigate(() -> showingSetup = false);
    }

    private void setupScreen() {
        var icon = new ImageView(this);
        icon.setImageResource(R.drawable.ic_set_monitoring);
        icon.setImageTintList(android.content.res.ColorStateList.valueOf(accent));
        icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        page.addView(icon, new LinearLayout.LayoutParams(dp(48), dp(48)));
        gap(page, 12);
        label(page, getString(R.string.onboarding_title), 28, ink, true).setAccessibilityHeading(true);
        label(page, getString(R.string.ux_purpose), 18, ink, false);
        gap(page, 16);
        boolean phone = checkSelfPermission(Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED;
        boolean alerts = Build.VERSION.SDK_INT < 33 || checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED;
        label(page, getString(R.string.ux_phone) + (phone ? " · " + getString(R.string.ux_granted) : ""), 16, ink, true);
        label(page, getString(R.string.ux_phone_why), 15, muted, false);
        gap(page, 12);
        label(page, getString(R.string.ux_alerts) + (alerts ? " · " + getString(R.string.ux_granted) : ""), 16, ink, true);
        label(page, getString(R.string.ux_alerts_why), 15, muted, false);
        gap(page, 12);
        label(page, getString(R.string.ux_limits), 14, muted, false);
        gap(page, 16);
        if (!GuardService.running) {
            button(page, getString(R.string.action_start_monitoring), true, () -> {
                finishSetup();
                if (!phone && getPackageManager().hasSystemFeature(PackageManager.FEATURE_TELEPHONY))
                    requestPermissions(new String[]{Manifest.permission.READ_PHONE_STATE}, 1);
                else requestStart();
            });
        }
        button(page, getString(setupReopened ? R.string.polish_053 : R.string.ux_skip), GuardService.running, this::finishSetup);
        var help = textAction(R.string.ux_help, () -> { setupHelp = !setupHelp; render(); });
        help.setStateDescription(getString(setupHelp ? R.string.ux_expanded : R.string.ux_collapsed));
        page.addView(help);
        if (setupHelp) {
            label(page, getString(R.string.ux_optional), 15, muted, false);
            page.addView(textAction(R.string.ux_test_alert, () -> {
                finishSetup();
                send("testAlert", 0);
            }));
        }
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
        UiComponents.dialogBuilder(this).setTitle(getString(R.string.ux_flow_limits))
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
                .setMessage(getString(R.string.ux_flow_timing, prefs.getInt("dropSeconds", 5),
                        prefs.getInt("recoverySeconds", 10)))
                .setPositiveButton(getString(R.string.ux_flow_drop), (d, w) -> pickDelay("dropSeconds", getString(R.string.ux_flow_drop), 5))
                .setNeutralButton(getString(R.string.ux_flow_recover), (d, w) -> pickDelay("recoverySeconds", getString(R.string.ux_flow_recover), 10))
                .setNegativeButton(getString(R.string.polish_052), null).show();
    }

    private void quietSchedule() {
        var prefs = GuardService.settings(this);
        int start = prefs.getInt("quietStart", 22 * 60);
        int end = prefs.getInt("quietEnd", 7 * 60);
        String message = getString(R.string.ux_flow_quiet, formatTime(start), formatTime(end));
        if (start == end) message += "\n\n" + getString(R.string.ux_flow_same);
        UiComponents.dialogBuilder(this).setTitle(getString(R.string.polish_049))
                .setMessage(message)
                .setPositiveButton(getString(R.string.ux_flow_start_at), (d, w) -> pickQuietTime("quietStart", start))
                .setNeutralButton(getString(R.string.ux_flow_end_at), (d, w) -> pickQuietTime("quietEnd", end))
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
        String[] names = new String[seconds.length];
        for (int i = 0; i < seconds.length; i++) names[i] = getString(R.string.ux_flow_duration, seconds[i]);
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
        UiComponents.dialogBuilder(this).setTitle(getString(R.string.ux_flow_export))
                .setMessage(getString(R.string.ux_flow_export_body))
                .setPositiveButton(getString(R.string.ux_flow_choose), (d, w) -> startActivityForResult(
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
            if (handlesBack() == (aboutBack != null)) return;
            if (aboutBack != null) getOnBackInvokedDispatcher().unregisterOnBackInvokedCallback(aboutBack);
            aboutBack = null;
            if (handlesBack()) {
                aboutBack = this::navigateBack;
                getOnBackInvokedDispatcher().registerOnBackInvokedCallback(android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT, aboutBack);
            }
        }
    }

    @android.annotation.SuppressLint("GestureBackNavigation")
    @Override public void onBackPressed() {
        if (handlesBack()) navigateBack();
        else super.onBackPressed();
    }

    private void about() {
        LinearLayout headerRow = new LinearLayout(this);
        headerRow.setOrientation(LinearLayout.HORIZONTAL);
        headerRow.setGravity(Gravity.CENTER_VERTICAL);
        ImageView appIcon = new ImageView(this);
        appIcon.setImageResource(R.mipmap.launcher);
        appIcon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(dp(52), dp(52));
        iconLp.setMarginEnd(dp(14));
        headerRow.addView(appIcon, iconLp);
        LinearLayout titleCol = column();
        label(titleCol, "5G Guard", 28, ink, true).setAccessibilityHeading(true);
        label(titleCol, getString(R.string.ux_about_license, getPackageInfoVersion()), 14, muted, false);
        headerRow.addView(titleCol, new LinearLayout.LayoutParams(0, -2, 1));
        page.addView(headerRow);
        gap(page, 10);
        label(page, getString(R.string.ux_about_summary), 14, muted, false);
        gap(page, 16);

        ThemePalette palette = ThemePalette.resolve(this,
                GuardService.settings(this).getInt(GuardPrefs.KEY_THEME_MODE, GuardPrefs.THEME_SYSTEM),
                GuardService.settings(this).getBoolean(GuardPrefs.KEY_DYNAMIC_COLOR, false));

        LinearLayout updatesCard = card();
        label(updatesCard, getString(R.string.ux_project), 18, ink, true).setAccessibilityHeading(true);
        gap(updatesCard, 6);
        settingsRow(updatesCard, getString(R.string.ux_update_check), getString(R.string.ux_update_manual), this::checkForUpdates);
        divider(updatesCard);
        settingsRow(updatesCard, getString(R.string.ux_release_history), getString(R.string.ux_release_sub), () -> openLink(AppUpdates.REPO + "/releases"));
        divider(updatesCard);
        settingsRow(updatesCard, getString(R.string.ux_site), "sahaya-savari.github.io/5g-guard", () -> openLink("https://sahaya-savari.github.io/5g-guard/"));
        divider(updatesCard);
        settingsRow(updatesCard, getString(R.string.ux_project_source), "github.com/sahaya-savari/5g-guard", () -> openLink(AppUpdates.REPO));
        divider(updatesCard);
        settingsRow(updatesCard, getString(R.string.ux_mirror), "gitlab.com/sahaya-savari/5g-guard", () -> openLink("https://gitlab.com/sahaya-savari/5g-guard"));
        gap(page, 14);

        LinearLayout helpCard = card();
        label(helpCard, getString(R.string.ux_support_title), 18, ink, true).setAccessibilityHeading(true);
        gap(helpCard, 6);
        settingsRow(helpCard, getString(R.string.polish_051), getString(R.string.ux_faq_sub), () -> AboutAndHelp.showFaq(this, palette));
        divider(helpCard);
        settingsRow(helpCard, getString(R.string.ux_network_guide), getString(R.string.ux_mode_sub), this::networkMode);
        divider(helpCard);
        settingsRow(helpCard, getString(R.string.ux_report_bug), getString(R.string.ux_external_issue), () -> openLink(AppUpdates.REPO + "/issues/new/choose"));
        divider(helpCard);
        settingsRow(helpCard, getString(R.string.ux_setting_report), "Preview, redact device model, and copy or share", this::showDiagnosticReportDialog);
        gap(page, 14);

        LinearLayout contribCard = card();
        label(contribCard, getString(R.string.ux_contribute_title), 18, ink, true).setAccessibilityHeading(true);
        label(contribCard, "Maintainer: Sahaya Savari F", 14, muted, false);
        gap(contribCard, 6);
        settingsRow(contribCard, getString(R.string.ux_contribute), getString(R.string.ux_contribute_sub), () -> AboutAndHelp.showContribute(this, this::openLink));
        divider(contribCard);
        settingsRow(contribCard, getString(R.string.ux_sponsor), getString(R.string.ux_sponsor_sub), () -> AboutAndHelp.showSponsor(this, this::openLink));
        divider(contribCard);
        settingsRow(contribCard, getString(R.string.ux_share_app), getString(R.string.ux_share_sub), () -> startActivity(Intent.createChooser(
                new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,
                        "5G Guard - free, open-source 5G/4G monitor & data usage utility for Android: https://sahaya-savari.github.io/5g-guard/"),
                getString(R.string.ux_share_app))));
        gap(page, 14);

        LinearLayout legalCard = card();
        label(legalCard, getString(R.string.ux_legal), 18, ink, true).setAccessibilityHeading(true);
        gap(legalCard, 6);
        settingsRow(legalCard, getString(R.string.ux_privacy_doc), () -> document(getString(R.string.ux_privacy_doc), "privacy.txt"));
        divider(legalCard);
        settingsRow(legalCard, getString(R.string.ux_terms_doc), () -> document(getString(R.string.ux_terms_doc), "terms.txt"));
        divider(legalCard);
        settingsRow(legalCard, getString(R.string.ux_notices), getString(R.string.ux_notices_sub), () -> AboutAndHelp.showThirdPartyNotices(this));
        divider(legalCard);
        settingsRow(legalCard, getString(R.string.ux_security_doc), getString(R.string.ux_security_link), () -> openLink(AppUpdates.REPO + "/blob/main/SECURITY.md"));
    }

    private void checkForUpdates() {
        if (updateController == null) updateController = new UpdateController(this, io, this::openLink);
        updateController.checkForUpdates();
    }

    private void settingsRow(LinearLayout group, String title, Runnable callback) {
        settingsRow(group, title, null, callback);
    }

    private void settingsRow(LinearLayout group, String title, String subtitle, Runnable callback) {
        settingsRow(group, title, subtitle, callback, 0);
    }

    private void settingsRow(LinearLayout group, String title, String subtitle, Runnable callback, int iconId) {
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

        if (iconId != 0 || java.util.Arrays.asList(CATEGORY_NAMES).contains(title)) {
            ImageView icon = new ImageView(this);
            int index = java.util.Arrays.asList(CATEGORY_NAMES).indexOf(title);
            icon.setImageResource(iconId != 0 ? iconId : new int[]{R.drawable.ic_set_monitoring, R.drawable.ic_set_alerts, R.drawable.ic_signal, R.drawable.ic_set_quiet, R.drawable.ic_set_data, R.drawable.ic_tool_signal, R.drawable.ic_set_privacy, R.drawable.ic_tool_check, R.drawable.ic_set_about}[index]);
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
        var drawable = androidx.appcompat.content.res.AppCompatResources.getDrawable(this, R.drawable.ic_chevron).mutate();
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
        UiComponents.dialogBuilder(this).setTitle(getString(R.string.ux_flow_oss))
                .setMessage(R.string.ux_license_info)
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
                .setTitle(getString(R.string.ux_flow_backup))
                .setMessage(getString(R.string.ux_flow_backup_body))
                .setPositiveButton(getString(R.string.ux_flow_full), (d, w) -> startBackupExport())
                .setNeutralButton(getString(R.string.ux_flow_only), (d, w) -> startActivityForResult(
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
            case MONITORING -> openLinked(() -> { tab = 2; settingsCategory = CATEGORY_NAMES[0]; });
            case ALERTS -> openLinked(() -> { tab = 2; settingsCategory = CATEGORY_NAMES[1]; });
            case PROFILES -> openLinked(() -> { tab = 2; settingsCategory = CATEGORY_NAMES[2]; });
            case QUIET -> openLinked(() -> { tab = 2; settingsCategory = CATEGORY_NAMES[3]; });
            case PLAN_DATA -> openLinked(() -> { tab = 2; settingsCategory = CATEGORY_NAMES[4]; });
            case APPEARANCE -> openLinked(() -> { tab = 2; settingsCategory = CATEGORY_NAMES[5]; });
            case BACKUP_PRIVACY -> openLinked(() -> { tab = 2; settingsCategory = CATEGORY_NAMES[6]; });
            case HELP_CENTER -> openLinked(() -> { tab = 2; settingsCategory = CATEGORY_NAMES[7]; });
            case ABOUT -> setAbout(true);
            case LIVE_SIGNAL -> showLiveSignal();
            case LIVE_TRAFFIC -> showLiveTraffic();
            case SPEED_TEST -> showSpeedTest();
            case NETWORK_MODE -> networkMode();
            case DIAGNOSTICS -> showDiagnosticReportDialog();
            case ONBOARDING -> showOnboarding(true);
            case WIDGET_PIN -> pinHomeWidget();
            case BATTERY_SETTINGS -> openBatterySettings();
            case SIGNAL_HISTORY -> openLinked(() -> { tab = 1; activitySection = 0; activityDetail = 4; allActivity = false; });
            case MOBILE_PLAN -> openPlan();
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
                    .setTitle(settingsOnly ? getString(R.string.ux_flow_restore_settings) : getString(R.string.ux_flow_restore))
                    .setMessage(getString(R.string.ux_flow_preview, preview.schemaVersion(), preview.appVersion(),
                            preview.preferenceCount(), preview.eventCount(), preview.observationCount(), preview.gapCount(),
                            preview.signalSampleCount(), preview.speedTestCount(), preview.simLabelCount())
                            + "\n\n" + getString(R.string.ux_flow_restore_warning))
                    .setPositiveButton(getString(R.string.ux_flow_merge), (d, w) -> runIo(() -> applyBackup(data, false)))
                    .setNeutralButton(getString(R.string.ux_flow_replace), (d, w) -> runIo(() -> applyBackup(data, true)))
                    .setNegativeButton(getString(R.string.polish_054), null)
                    .show());
        } catch (Exception error) {
            String msg = error.getMessage() == null ? getString(R.string.ux_flow_invalid) : error.getMessage();
            runOnUiThread(() -> UiComponents.dialogBuilder(this)
                    .setTitle(getString(R.string.ux_flow_cant_read))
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
                .setTitle(getString(R.string.ux_flow_diagnostic))
                .setView(box)
                .setPositiveButton(getString(R.string.ux_flow_share), (d, w) -> {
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
            runIo(() -> {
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
            runIo(() -> writeBackupToUri(destination, false));
            return;
        }
        if (request == BACKUP_EXPORT_SETTINGS) {
            android.net.Uri destination = data.getData();
            runIo(() -> writeBackupToUri(destination, true));
            return;
        }
        if (request == EXPORT_SIGNAL_CSV) {
            android.net.Uri destination = data.getData();
            String csvPayload = pendingSignalCsv == null ? "" : pendingSignalCsv;
            pendingSignalCsv = null;
            runIo(() -> {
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
            runIo(() -> previewBackupFromUri(source));
            return;
        }
        if (request == EXPORT_SPEED_TESTS) {
            android.net.Uri destination = data.getData();
            String csvPayload = pendingSpeedTestCsv == null ? "" : pendingSpeedTestCsv;
            pendingSpeedTestCsv = null;
            runIo(() -> {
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
        runIo(() -> {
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
        control.setTrackTintList(new android.content.res.ColorStateList(states, new int[]{accent, currentPalette.surfaceContainer}));
        control.setOnCheckedChangeListener((view, checked) -> {
            GuardService.settings(this).edit().putBoolean(key, checked).apply();
            if (GuardService.running) send(GuardService.REFRESH, 0);
            if (GuardPrefs.KEY_DYNAMIC_COLOR.equals(key) || GuardPrefs.KEY_REDUCED_MOTION.equals(key)) {
                recreate();
            }
        });
        row.setOnClickListener(ignored -> control.toggle());
        LinearLayout.LayoutParams switchParams = new LinearLayout.LayoutParams(-2, -2);
        switchParams.setMarginStart(dp(12));
        row.addView(control, switchParams);
        group.addView(row, new LinearLayout.LayoutParams(-1, -2));
    }
    private void pauseOptions() {
        String[] options = {getString(R.string.ux_flow_pause30), getString(R.string.ux_flow_pause1), getString(R.string.ux_flow_pause4), getString(R.string.ux_flow_pause_manual)};
        long[] minutes = {30, 60, 240};
        UiComponents.dialogBuilder(this).setTitle(getString(R.string.polish_047)).setItems(options, (dialog, index) ->
                send(GuardService.PAUSE, index == 3 ? Long.MAX_VALUE : System.currentTimeMillis() + minutes[index] * 60000L))
                .setNegativeButton(getString(R.string.polish_054), null).show();
    }
    private void requestStart() {
        if (!getPackageManager().hasSystemFeature(PackageManager.FEATURE_TELEPHONY)) {
            Toast.makeText(this, getString(R.string.ux_no_radio), Toast.LENGTH_LONG).show();
            return;
        }
        if (checkSelfPermission(Manifest.permission.READ_PHONE_STATE) != PackageManager.PERMISSION_GRANTED) {
            UiComponents.dialogBuilder(this).setTitle(getString(R.string.ux_phone))
                    .setMessage(getString(R.string.ux_phone_why))
                    .setPositiveButton(getString(R.string.ux_allow), (d, w) -> requestPermissions(new String[]{Manifest.permission.READ_PHONE_STATE}, 1))
                    .setNegativeButton(getString(R.string.polish_054), null).show();
        } else requestNotifications();
    }
    private void requestNotifications() {
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                && !GuardService.settings(this).getBoolean("notificationAsked", false)) {
            GuardService.settings(this).edit().putBoolean("notificationAsked", true).apply();
            UiComponents.dialogBuilder(this).setTitle(getString(R.string.ux_alerts))
                    .setMessage(getString(R.string.ux_alerts_why))
                    .setPositiveButton(getString(R.string.ux_allow), (d, w) -> requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 2))
                    .setNegativeButton(getString(R.string.ux_without), (d, w) -> send(GuardService.START, 0)).show();
        } else send(GuardService.START, 0);
    }
    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(requestCode, permissions, results);
        if (requestCode == 2) send(GuardService.START, 0);
        else if (requestCode == 1 && results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) requestNotifications();
        else if (requestCode == 1) UiComponents.dialogBuilder(this).setTitle(getString(R.string.ux_phone))
                .setMessage(getString(R.string.ux_phone_why))
                .setNegativeButton(getString(R.string.polish_054), null).setPositiveButton(getString(R.string.ux_settings_app), (dialog, index) ->
                        startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:" + getPackageName())))).show();
    }
    private void send(String action, long until) {
        Intent intent = new Intent(this, GuardService.class).setAction(action);
        if (until != 0) intent.putExtra("until", until);
        try {
            if (action.equals(GuardService.START)) startForegroundService(intent);
            else startService(intent);
        } catch (RuntimeException error) {
            Toast.makeText(this, R.string.ux_monitor_change_error, Toast.LENGTH_LONG).show();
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
