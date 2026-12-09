package com.guard5g.notifications;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import com.guard5g.GuardService;
import com.guard5g.MainActivity;
import com.guard5g.R;

/** Constructs notification channels and notifications for GuardService. */
public final class GuardNotifications {
    public static final String CHANNEL_STATUS = "status";
    public static final String CHANNEL_DROPS = "drops";
    public static final String CHANNEL_BUDGET = "budget";

    private GuardNotifications() { }

    public static void createChannels(Context context, NotificationManager manager) {
        if (manager == null) return;
        manager.createNotificationChannel(new NotificationChannel(
                CHANNEL_STATUS, context.getString(R.string.channel_status_name), NotificationManager.IMPORTANCE_LOW));
        createDropChannel(context, manager);
        manager.createNotificationChannel(new NotificationChannel(
                CHANNEL_BUDGET, context.getString(R.string.channel_budget_name), NotificationManager.IMPORTANCE_DEFAULT));
    }

    public static void createDropChannel(Context context, NotificationManager manager) {
        if (manager == null) return;
        manager.createNotificationChannel(new NotificationChannel(
                CHANNEL_DROPS, context.getString(R.string.channel_drops_name), NotificationManager.IMPORTANCE_HIGH));
    }

    public static Notification build(Context context, String channel, String title, boolean ongoing, boolean paused) {
        PendingIntent open = PendingIntent.getActivity(
                context, 0, new Intent(context, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder builder = new Notification.Builder(context, channel)
                .setSmallIcon(R.drawable.ic_signal)
                .setContentTitle(title)
                .setContentIntent(open)
                .setVisibility(Notification.VISIBILITY_PRIVATE)
                .setCategory(ongoing ? Notification.CATEGORY_SERVICE : Notification.CATEGORY_STATUS)
                .setOnlyAlertOnce(ongoing)
                .setOngoing(ongoing)
                .setAutoCancel(!ongoing);
        if (ongoing) {
            builder.addAction(new Notification.Action.Builder(null,
                    paused ? context.getString(R.string.notif_action_resume) : context.getString(R.string.notif_action_pause_1h),
                    command(context, paused ? GuardService.RESUME : GuardService.PAUSE, 1)).build());
            builder.addAction(new Notification.Action.Builder(null,
                    context.getString(R.string.notif_action_stop),
                    command(context, GuardService.STOP, 2)).build());
        }
        return builder.build();
    }

    private static PendingIntent command(Context context, String action, int id) {
        return PendingIntent.getService(
                context, id, new Intent(context, GuardService.class).setAction(action), PendingIntent.FLAG_IMMUTABLE);
    }
}
