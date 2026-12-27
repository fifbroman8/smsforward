package com.fifbroman8.smsforward;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

final class NotificationHelper {
    private static final String CHANNEL_ID = "sms_forwarding";
    private static final int NOTIFICATION_ID = 47;

    private NotificationHelper() {}

    static void createChannel(Context context) {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID, "短信转发状态", NotificationManager.IMPORTANCE_LOW);
            channel.setDescription("显示短信转发是否已启用及最近一次转发状态");
            manager(context).createNotificationChannel(channel);
        }
    }

    static void showActive(Context context, String message) {
        if (Build.VERSION.SDK_INT >= 33 && !manager(context).areNotificationsEnabled()) {
            return;
        }
        Intent intent = new Intent(context, MainActivity.class);
        PendingIntent pendingIntent = PendingIntent.getActivity(context, 0, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder builder = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(context, CHANNEL_ID)
                : new Notification.Builder(context);
        Notification notification = builder
                .setSmallIcon(android.R.drawable.ic_dialog_email)
                .setContentTitle("SMS Forward 转发状态")
                .setContentText(message)
                .setContentIntent(pendingIntent)
                .setOngoing(true)
                .setShowWhen(false)
                .build();
        manager(context).notify(NOTIFICATION_ID, notification);
    }

    static void cancel(Context context) {
        manager(context).cancel(NOTIFICATION_ID);
    }

    static boolean notificationsEnabled(Context context) {
        NotificationManager notificationManager = manager(context);
        if (Build.VERSION.SDK_INT >= 24 && !notificationManager.areNotificationsEnabled()) {
            return false;
        }
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel channel = notificationManager.getNotificationChannel(CHANNEL_ID);
            return channel != null && channel.getImportance() != NotificationManager.IMPORTANCE_NONE;
        }
        return true;
    }

    private static NotificationManager manager(Context context) {
        return (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
    }
}
