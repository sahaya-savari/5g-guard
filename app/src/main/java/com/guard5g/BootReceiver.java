package com.guard5g;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public final class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        String action = intent == null ? null : intent.getAction();
        if (!Intent.ACTION_BOOT_COMPLETED.equals(action)
                && !Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)) return;
        GuardWidgetProvider.requestUpdate(context);
        if (!GuardService.settings(context).getBoolean("wasMonitoring", false) || GuardService.running) return;
        String title = Intent.ACTION_BOOT_COMPLETED.equals(action)
                ? "Phone rebooted; monitoring stopped" : "App updated; monitoring stopped";
        History.get(context).add(System.currentTimeMillis(), title, "Reboot or update",
                "monitoring_gap", null, "Stopped", null, "boot_receiver", null);
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        if (manager == null || !manager.areNotificationsEnabled()) return;
        manager.createNotificationChannel(
                new NotificationChannel("status", "Monitoring status", NotificationManager.IMPORTANCE_LOW));
        PendingIntent open = PendingIntent.getActivity(context, 20,
                new Intent(context, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
        PendingIntent restart = PendingIntent.getForegroundService(context, 21,
                new Intent(context, GuardService.class).setAction(GuardService.START),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Notification note = new Notification.Builder(context, "status")
                .setSmallIcon(R.drawable.ic_signal)
                .setContentTitle(title)
                .setContentText("Tap Resume to restart 5G/4G monitoring.")
                .setContentIntent(open)
                .setAutoCancel(true)
                .addAction(new Notification.Action.Builder(null, "Resume", restart).build())
                .build();
        manager.notify(GuardService.NOTIFY_REBOOT, note);
    }
}
