package org.focusguard.app;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.view.WindowManager;
import android.widget.TextView;

import java.util.Locale;

public class OverlayBlockActivity extends Activity {

    private static final String PREFS_NAME = "focusguard_prefs";

    private TextView tvBlockedMessage;
    private TextView tvBlockedApp;
    private TextView tvCountdown;

    private SharedPreferences prefs;
    private Handler handler;
    private Runnable countdownRunnable;
    private int countdownSeconds = 5;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            setShowWhenLocked(true);
            setTurnScreenOn(true);
        } else {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED);
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
        }

        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);

        prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        handler = new Handler();

        setContentView(R.layout.activity_overlay_block);

        tvBlockedMessage = findViewById(R.id.tvBlockedMessage);
        tvBlockedApp = findViewById(R.id.tvBlockedApp);
        tvCountdown = findViewById(R.id.tvCountdown);

        String blockedPackage = getIntent().getStringExtra("blocked_package");
        String appName = getAppName(blockedPackage);

        tvBlockedApp.setText(appName);
        tvCountdown.setText(String.format(Locale.getDefault(),
                "Returning in %d seconds...", countdownSeconds));

        startCountdown();
    }

    private String getAppName(String packageName) {
        if (packageName == null) {
            return "Distracting App";
        }

        try {
            android.content.pm.PackageManager pm = getPackageManager();
            return pm.getApplicationLabel(pm.getApplicationInfo(packageName, 0)).toString();
        } catch (Exception e) {
            return packageName;
        }
    }

    private void startCountdown() {
        countdownRunnable = new Runnable() {
            @Override
            public void run() {
                if (countdownSeconds > 0) {
                    tvCountdown.setText(String.format(Locale.getDefault(),
                            "Returning in %d seconds...", countdownSeconds));
                    countdownSeconds--;
                    handler.postDelayed(this, 1000);
                } else {
                    finish();
                }
            }
        };
        handler.post(countdownRunnable);
    }

    @Override
    public void onBackPressed() {
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (handler != null && countdownRunnable != null) {
            handler.removeCallbacks(countdownRunnable);
        }
    }
}
