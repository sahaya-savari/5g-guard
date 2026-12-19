package com.guard5g;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.widget.RemoteViews;
import com.guard5g.analytics.SignalQualityEvaluator;
import com.guard5g.preferences.GuardPrefs;

public final class GuardWidgetProvider extends AppWidgetProvider {

    static void requestUpdate(Context context) {
        AppWidgetManager manager = AppWidgetManager.getInstance(context);
        int[] ids = manager.getAppWidgetIds(new ComponentName(context, GuardWidgetProvider.class));
        if (ids != null && ids.length > 0) {
            updateAll(context, manager, ids);
        }
    }

    @Override
    public void onUpdate(Context context, AppWidgetManager appWidgetManager, int[] appWidgetIds) {
        updateAll(context, appWidgetManager, appWidgetIds);
    }

    private static void updateAll(Context context, AppWidgetManager manager, int[] ids) {
        long now = System.currentTimeMillis();
        long nowElapsed = android.os.SystemClock.elapsedRealtime();
        boolean running = GuardService.running;
        boolean paused = running && GuardService.pauseUntil(context) > now;
        NetworkSnapshot snap = GuardService.snapshot;
        boolean stale = running && !NetworkDialogs.current(snap.displayUpdatedElapsed, nowElapsed);

        String headline;
        String detail;
        String actionLabel;
        Intent actionIntent;
        String freshness = NetworkDialogs.age(context, snap.displayUpdatedElapsed, nowElapsed);
        var prefs = GuardPrefs.get(context);
        var date = java.time.LocalDate.now();
        int todayKey = date.getDayOfMonth() + date.getMonthValue() * 100;
        int fallbacksToday = prefs.getInt("widgetTodayKey", -1) == todayKey
                && prefs.getInt("widgetTodayYear", date.getYear()) == date.getYear() ? prefs.getInt("widgetTodayFallbacks", 0) : 0;
        var sigAssess = SignalQualityEvaluator.evaluate(snap, nowElapsed, 120_000L);
        String sigPart = sigAssess.quality() != SignalQualityEvaluator.Quality.UNAVAILABLE
                && sigAssess.quality() != SignalQualityEvaluator.Quality.STALE
                ? " - " + localizedQuality(context, sigAssess.quality()) : "";
        String fbPart = fallbacksToday > 0 ? " - " + context.getString(R.string.ux_widget_drops, fallbacksToday) : "";
        if (!running) {
            headline = context.getString(R.string.widget_default_status);
            detail = context.getString(R.string.widget_default_detail);
            actionLabel = context.getString(R.string.widget_default_action);
            actionIntent = new Intent(context, GuardService.class).setAction(GuardService.START);
        } else if (paused) {
            headline = context.getString(R.string.widget_paused_status);
            detail = snap.carrier + sigPart + " - " + freshness;
            actionLabel = context.getString(R.string.notif_action_resume);
            actionIntent = new Intent(context, GuardService.class).setAction(GuardService.RESUME);
        } else if (stale) {
            headline = context.getString(R.string.widget_stale_status);
            detail = snap.carrier + " - " + freshness;
            actionLabel = context.getString(R.string.notif_action_pause_1h);
            actionIntent = new Intent(context, GuardService.class).setAction(GuardService.PAUSE);
        } else {
            headline = snap.radioDetail;
            detail = snap.carrier + sigPart + fbPart + " - " + freshness;
            actionLabel = context.getString(R.string.notif_action_pause_1h);
            actionIntent = new Intent(context, GuardService.class).setAction(GuardService.PAUSE);
        }

        PendingIntent openApp = PendingIntent.getActivity(context, 10,
                new Intent(context, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
        PendingIntent quickAction = PendingIntent.getForegroundService(context, 11,
                actionIntent, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);

        for (int id : ids) {
            RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.guard_widget);
            views.setTextViewText(R.id.widget_status, headline);
            views.setTextViewText(R.id.widget_detail, detail);
            views.setTextViewText(R.id.widget_action, actionLabel);
            views.setOnClickPendingIntent(R.id.widget_root, openApp);
            views.setOnClickPendingIntent(R.id.widget_action, quickAction);
            manager.updateAppWidget(id, views);
        }
    }

    static String localizedQuality(Context context, SignalQualityEvaluator.Quality q) {
        return context.getString(switch (q) {
            case STRONG -> R.string.signal_strong;
            case GOOD -> R.string.signal_good;
            case FAIR -> R.string.signal_fair;
            case WEAK -> R.string.signal_weak;
            case STALE -> R.string.signal_stale;
            case UNAVAILABLE -> R.string.signal_unavailable;
        });
    }
}
