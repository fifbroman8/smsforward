package com.fifbroman8.smsforward;

import android.Manifest;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;

public final class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction()) && MainActivity.isEnabled(context)) {
            NotificationHelper.createChannel(context);
            if (context.checkSelfPermission(Manifest.permission.RECEIVE_SMS) == PackageManager.PERMISSION_GRANTED
                    && NotificationHelper.notificationsEnabled(context)) {
                NotificationHelper.showActive(context, "已恢复启用；收到短信后发送至钉钉");
            } else {
                context.getSharedPreferences(MainActivity.PREFS_NAME, Context.MODE_PRIVATE)
                        .edit().putBoolean(MainActivity.PREF_ENABLED, false).apply();
            }
        }
    }
}
