package com.fifbroman8.smsforward;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.telephony.SmsMessage;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;

final class SmsReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (!isSmsReceivedAction(intent.getAction()) || !MainActivity.isEnabled(context)) {
            return;
        }
        if (!NotificationHelper.notificationsEnabled(context)) {
            context.getSharedPreferences(MainActivity.PREFS_NAME, Context.MODE_PRIVATE)
                    .edit().putBoolean(MainActivity.PREF_ENABLED, false).apply();
            return;
        }
        SmsMessage[] messages = android.provider.Telephony.Sms.Intents.getMessagesFromIntent(intent);
        if (messages == null || messages.length == 0) {
            return;
        }
        StringBuilder body = new StringBuilder();
        String sender = null;
        for (SmsMessage message : messages) {
            if (message != null) {
                if (sender == null) {
                    sender = message.getOriginatingAddress();
                }
                if (message.getMessageBody() != null) {
                    body.append(message.getMessageBody());
                }
            }
        }
        if (body.length() == 0) {
            return;
        }
        String messageBody = body.toString();
        String messageSender = sender;
        Context appContext = context.getApplicationContext();
        PendingResult pendingResult = goAsync();
        Thread thread = new Thread(() -> {
            try {
                if (!MainActivity.isEnabled(appContext)) {
                    return;
                }
                String webhook = new SecretStore(appContext).load();
                if (webhook == null || !MainActivity.isDingTalkWebhook(webhook)) {
                    showIfEnabled(appContext, "转发配置无效，请打开应用检查");
                    return;
                }
                send(webhook, messageSender, messageBody);
                showIfEnabled(appContext, "最近一条短信已转发到钉钉");
            } catch (IOException | GeneralSecurityException | JSONException exception) {
                showIfEnabled(appContext, "最近转发失败，请检查网络和 Webhook");
            } finally {
                pendingResult.finish();
            }
        }, "sms-forwarder");
        thread.start();
    }

    private static boolean isSmsReceivedAction(String action) {
        return "android.provider.Telephony.SMS_RECEIVED".equals(action);
    }

    private static void showIfEnabled(Context context, String message) {
        if (MainActivity.isEnabled(context)) {
            NotificationHelper.showActive(context, message);
        }
    }

    private static void send(String webhook, String sender, String body)
            throws IOException, JSONException {
        JSONObject text = new JSONObject();
        text.put("content", "收到新短信\n发件人：" + (sender == null ? "未知" : sender) + "\n内容：" + body);
        JSONObject payload = new JSONObject();
        payload.put("msgtype", "text");
        payload.put("text", text);

        HttpURLConnection connection = (HttpURLConnection) new URL(webhook).openConnection();
        try {
            connection.setRequestMethod("POST");
            connection.setConnectTimeout(3000);
            connection.setReadTimeout(3000);
            connection.setInstanceFollowRedirects(false);
            connection.setDoOutput(true);
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            byte[] bytes = payload.toString().getBytes(StandardCharsets.UTF_8);
            connection.setFixedLengthStreamingMode(bytes.length);
            try (OutputStream output = connection.getOutputStream()) {
                output.write(bytes);
            }
            int status = connection.getResponseCode();
            if (status < 200 || status >= 300) {
                throw new IOException("DingTalk returned HTTP " + status);
            }
            String response = readResponse(connection);
            if (new JSONObject(response).optInt("errcode", -1) != 0) {
                throw new IOException("DingTalk rejected the message");
            }
        } finally {
            connection.disconnect();
        }
    }

    private static String readResponse(HttpURLConnection connection) throws IOException {
        byte[] buffer = new byte[1024];
        ByteArrayOutputStream response = new ByteArrayOutputStream();
        try (java.io.InputStream input = connection.getInputStream()) {
            int read;
            while ((read = input.read(buffer)) != -1) {
                if (response.size() + read > 65536) {
                    throw new IOException("DingTalk response was too large");
                }
                response.write(buffer, 0, read);
            }
        }
        return new String(response.toByteArray(), StandardCharsets.UTF_8);
    }
}
