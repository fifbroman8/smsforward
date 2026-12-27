package com.fifbroman8.smsforward;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.text.InputType;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.net.MalformedURLException;
import java.net.URL;
import java.security.GeneralSecurityException;

public final class MainActivity extends Activity {
    static final String PREFS_NAME = "forwarding";
    static final String PREF_ENABLED = "enabled";
    private static final int PERMISSION_REQUEST = 100;

    private SecretStore secretStore;
    private EditText webhookField;
    private TextView statusView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        NotificationHelper.createChannel(this);
        secretStore = new SecretStore(this);
        buildUi();
        refreshStatus();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshStatus();
    }

    private void buildUi() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        int padding = dp(24);
        layout.setPadding(padding, padding, padding, padding);

        TextView title = new TextView(this);
        title.setText("短信转发到钉钉");
        title.setTextSize(24);
        layout.addView(title, matchWrap());

        TextView explanation = new TextView(this);
        explanation.setText(
                "仅在你明确开启并授予权限后转发收到的短信。启用期间会显示常驻通知；"
                        + "短信内容将发送到你配置的钉钉机器人。请仅在你拥有或获准管理的设备上使用。");
        explanation.setTextSize(16);
        explanation.setPadding(0, dp(16), 0, dp(16));
        layout.addView(explanation, matchWrap());

        webhookField = new EditText(this);
        webhookField.setSingleLine(true);
        webhookField.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        webhookField.setHint("钉钉机器人 HTTPS Webhook");
        layout.addView(webhookField, matchWrap());

        Button saveButton = new Button(this);
        saveButton.setText("安全保存 Webhook");
        saveButton.setOnClickListener(view -> saveWebhook());
        layout.addView(saveButton, matchWrap());

        Button enableButton = new Button(this);
        enableButton.setText("开启短信转发");
        enableButton.setOnClickListener(view -> requestPermissionsAndEnable());
        layout.addView(enableButton, matchWrap());

        Button pauseButton = new Button(this);
        pauseButton.setText("暂停转发");
        pauseButton.setOnClickListener(view -> disableForwarding());
        layout.addView(pauseButton, matchWrap());

        statusView = new TextView(this);
        statusView.setTextSize(16);
        statusView.setPadding(0, dp(16), 0, 0);
        layout.addView(statusView, matchWrap());

        setContentView(layout);
    }

    private void saveWebhook() {
        String value = webhookField.getText().toString().trim();
        if (!isDingTalkWebhook(value)) {
            statusView.setText("请输入有效的 https://oapi.dingtalk.com/robot/send Webhook。");
            return;
        }
        try {
            secretStore.save(value);
            webhookField.setText("");
            refreshStatus();
            statusView.setText("Webhook 已使用 Android Keystore 加密保存。");
        } catch (GeneralSecurityException exception) {
            statusView.setText("无法安全保存 Webhook，请重试或重启应用。");
        }
    }

    private void requestPermissionsAndEnable() {
        String webhook;
        try {
            webhook = secretStore.load();
        } catch (GeneralSecurityException exception) {
            statusView.setText("无法读取已保存的 Webhook，请重新保存。");
            return;
        }
        if (webhook == null) {
            statusView.setText("请先保存钉钉机器人 Webhook。");
            return;
        }
        if (!isDingTalkWebhook(webhook)) {
            statusView.setText("已保存的 Webhook 无效，请重新保存。");
            return;
        }
        String[] permissions = Build.VERSION.SDK_INT >= 33
                ? new String[]{Manifest.permission.RECEIVE_SMS, Manifest.permission.POST_NOTIFICATIONS}
                : new String[]{Manifest.permission.RECEIVE_SMS};
        requestPermissions(permissions, PERMISSION_REQUEST);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode != PERMISSION_REQUEST) {
            return;
        }
        boolean granted = checkSelfPermission(Manifest.permission.RECEIVE_SMS) == PackageManager.PERMISSION_GRANTED;
        if (Build.VERSION.SDK_INT >= 33) {
            granted &= checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED;
        }
        if (!granted) {
            statusView.setText("需要短信和通知权限才能开启可见的短信转发。");
            return;
        }
        getSharedPreferences(PREFS_NAME, MODE_PRIVATE).edit().putBoolean(PREF_ENABLED, true).apply();
        NotificationHelper.showActive(this, "已开启；收到短信后发送至钉钉");
        refreshStatus();
    }

    private void disableForwarding() {
        getSharedPreferences(PREFS_NAME, MODE_PRIVATE).edit().putBoolean(PREF_ENABLED, false).apply();
        NotificationHelper.cancel(this);
        refreshStatus();
    }

    private void refreshStatus() {
        boolean enabled = getSharedPreferences(PREFS_NAME, MODE_PRIVATE).getBoolean(PREF_ENABLED, false);
        if (enabled && (checkSelfPermission(Manifest.permission.RECEIVE_SMS) != PackageManager.PERMISSION_GRANTED
                || !NotificationHelper.notificationsEnabled(this))) {
            getSharedPreferences(PREFS_NAME, MODE_PRIVATE).edit().putBoolean(PREF_ENABLED, false).apply();
            NotificationHelper.cancel(this);
            enabled = false;
        }
        statusView.setText(enabled ? "状态：短信转发已开启。" : "状态：短信转发已暂停。");
    }

    static boolean isEnabled(Context context) {
        return context.getSharedPreferences(PREFS_NAME, MODE_PRIVATE).getBoolean(PREF_ENABLED, false);
    }

    static boolean isDingTalkWebhook(String value) {
        try {
            URL url = new URL(value);
            return "https".equalsIgnoreCase(url.getProtocol())
                    && "oapi.dingtalk.com".equalsIgnoreCase(url.getHost())
                    && "/robot/send".equals(url.getPath())
                    && (url.getPort() == -1 || url.getPort() == 443)
                    && url.getUserInfo() == null
                    && hasAccessToken(url.getQuery());
        } catch (MalformedURLException exception) {
            return false;
        }
    }

    private static boolean hasAccessToken(String query) {
        if (query == null) {
            return false;
        }
        for (String parameter : query.split("&")) {
            if (parameter.startsWith("access_token=") && parameter.length() > "access_token=".length()) {
                return true;
            }
        }
        return false;
    }

    private LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }
}
