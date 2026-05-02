package org.focusguard.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.NotificationCompat;

import com.chaquo.python.Python;
import com.chaquo.python.PyObject;
import com.chaquo.python.android.AndroidPlatform;
import java.util.Locale;

public class FocusActivity extends AppCompatActivity {

    private static final String TAG = "FocusGuard_Focus";
    private static final String NOTIFICATION_CHANNEL_ID = "focus_channel";
    private static final int NOTIFICATION_ID = 1001;

    private TextView tvTimerDisplay;
    private TextView tvSessionType;
    private TextView tvSessionStatus;
    private ProgressBar progressBar;
    private Button btnPauseResume;
    private Button btnEndSession;
    private TextView tvXPEarned;
    private TextView tvCurrentStreak;

    private SharedPreferences prefs;
    private Python py;
    private Vibrator vibrator;
    private PowerManager.WakeLock wakeLock;

    private boolean isFocusSession = true;
    private boolean isPaused = false;
    private long focusDurationMs;
    private long breakDurationMs;
    private long remainingTimeMs;
    private CountDownTimer timer;

    private long sessionStartTime;
    private long totalFocusTimeThisSession;

    private final Handler handler = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_focus);

        if (!Python.isStarted()) {
            Python.start(new AndroidPlatform(this));
        }

        py = Python.getInstance();

        prefs = getSharedPreferences("focusguard_prefs", Context.MODE_PRIVATE);
        vibrator = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
        PowerManager powerManager = (PowerManager) getSystemService(Context.POWER_SERVICE);
        wakeLock = powerManager.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "FocusGuard::FocusTimer");

        initViews();
        createNotificationChannel();
        loadSettings();
        startFocusSession();
    }

    private void initViews() {
        tvTimerDisplay = findViewById(R.id.tvTimerDisplay);
        tvSessionType = findViewById(R.id.tvSessionType);
        tvSessionStatus = findViewById(R.id.tvSessionStatus);
        progressBar = findViewById(R.id.progressBar);
        btnPauseResume = findViewById(R.id.btnPauseResume);
        btnEndSession = findViewById(R.id.btnEndSession);
        tvXPEarned = findViewById(R.id.tvXPEarned);
        tvCurrentStreak = findViewById(R.id.tvCurrentStreak);
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    NOTIFICATION_CHANNEL_ID,
                    getString(R.string.notification_channel_name),
                    NotificationManager.IMPORTANCE_LOW
            );
            channel.setDescription(getString(R.string.notification_channel_description));
            channel.enableLights(false);
            channel.enableVibration(false);
            channel.setLockscreenVisibility(Notification.VISIBILITY_PRIVATE);

            NotificationManager manager = getSystemService(NotificationManager.class);
            if (manager != null) {
                manager.createNotificationChannel(channel);
            }
        }
    }

    private void loadSettings() {
        int focusDurationMin = prefs.getInt("focus_duration", 25);
        int breakDurationMin = prefs.getInt("break_duration", 5);
        focusDurationMs = focusDurationMin * 60 * 1000L;
        breakDurationMs = breakDurationMin * 60 * 1000L;
    }

    private void startFocusSession() {
        isFocusSession = true;
        isPaused = false;
        remainingTimeMs = focusDurationMs;
        sessionStartTime = System.currentTimeMillis();
        totalFocusTimeThisSession = 0;

        updateSessionDisplay();
        startTimer();
        startForegroundNotification();
        startTrackingService();

        tvSessionStatus.setText("Focus on your task!");
        tvSessionType.setText("FOCUS TIME");
        tvSessionType.setTextColor(Color.parseColor("#4CAF50"));
    }

    private void startBreakSession() {
        isFocusSession = false;
        isPaused = false;
        remainingTimeMs = breakDurationMs;

        updateSessionDisplay();
        startTimer();

        tvSessionStatus.setText("Take a short break");
        tvSessionType.setText("BREAK TIME");
        tvSessionType.setTextColor(Color.parseColor("#2196F3"));
    }

    private void startTimer() {
        if (timer != null) {
            timer.cancel();
        }

        timer = new CountDownTimer(remainingTimeMs, 1000) {
            @Override
            public void onTick(long millisUntilFinished) {
                remainingTimeMs = millisUntilFinished;
                updateTimerDisplay(millisUntilFinished);
                updateProgressBar();

                if (!isPaused) {
                    if (isFocusSession) {
                        totalFocusTimeThisSession = System.currentTimeMillis() - sessionStartTime;
                    }
                }
            }

            @Override
            public void onFinish() {
                onSessionComplete();
            }
        }.start();

        if (!isPaused && wakeLock != null && !wakeLock.isHeld()) {
            wakeLock.acquire(30 * 60 * 1000L);
        }
    }

    private void updateTimerDisplay(long millisUntilFinished) {
        long seconds = (millisUntilFinished / 1000) % 60;
        long minutes = (millisUntilFinished / (1000 * 60)) % 60;
        long hours = millisUntilFinished / (1000 * 60 * 60);

        String timeStr;
        if (hours > 0) {
            timeStr = String.format(Locale.getDefault(), "%02d:%02d:%02d", hours, minutes, seconds);
        } else {
            timeStr = String.format(Locale.getDefault(), "%02d:%02d", minutes, seconds);
        }

        tvTimerDisplay.setText(timeStr);
    }

    private void updateProgressBar() {
        long totalDuration = isFocusSession ? focusDurationMs : breakDurationMs;
        int progress = (int) ((remainingTimeMs * 100) / totalDuration);
        progressBar.setProgress(progress);
    }

    private void updateSessionDisplay() {
        long totalDuration = isFocusSession ? focusDurationMs : breakDurationMs;
        updateTimerDisplay(totalDuration);
        updateProgressBar();

        int xpEarned = calculateXPEarned();
        tvXPEarned.setText(String.format(Locale.getDefault(), "Potential XP: %d", xpEarned));

        int streak = getCurrentStreak();
        tvCurrentStreak.setText(String.format(Locale.getDefault(), "Streak: %d days", streak));
    }

    private void onSessionComplete() {
        if (wakeLock != null && wakeLock.isHeld()) {
            wakeLock.release();
        }

        if (vibrator != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator.vibrate(VibrationEffect.createOneShot(500, VibrationEffect.DEFAULT_AMPLITUDE));
        } else if (vibrator != null) {
            vibrator.vibrate(500);
        }

        if (isFocusSession) {
            saveFocusSession();
            showSessionCompleteDialog("Focus Session Complete!", "Great job! Time for a short break.");
            startBreakSession();
        } else {
            showSessionCompleteDialog("Break Over!", "Ready to focus again?");
            startFocusSession();
        }
    }

    private void saveFocusSession() {
        long focusMinutes = totalFocusTimeThisSession / (1000 * 60);
        if (focusMinutes < 1) focusMinutes = 1;

        int xpEarned = calculateXPEarned();

        try {
            PyObject dbModule = py.getModule("database");
            dbModule.callAttr("save_focus_session", focusMinutes, xpEarned);
        } catch (Exception e) {
            Log.e(TAG, "Error saving session to Python", e);
            SharedPreferences.Editor editor = prefs.edit();
            editor.putInt("total_xp", prefs.getInt("total_xp", 0) + xpEarned);
            editor.putLong("total_focus_time", prefs.getLong("total_focus_time", 0) + focusMinutes * 60 * 1000);
            editor.apply();
        }

        runOnUiThread(() -> {
            Toast.makeText(this, String.format(Locale.getDefault(),
                    "Session saved! +%d XP", xpEarned), Toast.LENGTH_SHORT).show();
        });
    }

    private int calculateXPEarned() {
        long focusMinutes = totalFocusTimeThisSession / (1000 * 60);
        if (focusMinutes < 1) focusMinutes = 1;

        int baseXP = (int) (focusMinutes * 2);
        int sessionBonus = 10;

        SharedPreferences.Editor editor = prefs.edit();
        int sessionsToday = prefs.getInt("sessions_today", 0);
        if (sessionsToday >= 3) {
            sessionBonus += 5;
        }
        editor.putInt("sessions_today", sessionsToday + 1);
        editor.apply();

        return baseXP + sessionBonus;
    }

    private int getCurrentStreak() {
        try {
            PyObject gamificationModule = py.getModule("gamification");
            PyObject result = gamificationModule.callAttr("calculate_streak");
            return result.toInt();
        } catch (Exception e) {
            Log.e(TAG, "Error getting streak", e);
            return prefs.getInt("current_streak", 0);
        }
    }

    private void showSessionCompleteDialog(String title, String message) {
        runOnUiThread(() -> new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle(title)
                .setMessage(message)
                .setPositiveButton("Continue", (dialog, which) -> {
                })
                .show());
    }

    private void startForegroundNotification() {
        Intent notificationIntent = new Intent(this, FocusActivity.class);
        PendingIntent pendingIntent = PendingIntent.getActivity(this, 0,
                notificationIntent, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);

        Notification notification = new NotificationCompat.Builder(this, NOTIFICATION_CHANNEL_ID)
                .setContentTitle(getString(R.string.focus_session_active))
                .setContentText(isFocusSession ? "Focus in progress..." : "Break time")
                .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setContentIntent(pendingIntent)
                .setOngoing(true)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .build();

       // startForeground(NOTIFICATION_ID, notification);
    }

    private void startTrackingService() {
        Intent serviceIntent = new Intent(this, FocusTrackingService.class);
        serviceIntent.putExtra("session_type", isFocusSession ? "focus" : "break");
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(serviceIntent);
        } else {
            startService(serviceIntent);
        }
    }

    public void onPauseResumeClick(View view) {
        if (isPaused) {
            timer.start();
            btnPauseResume.setText("Pause");
            tvSessionStatus.setText(isFocusSession ? "Focus on your task!" : "Take a short break");
            isPaused = false;
        } else {
            timer.cancel();
            btnPauseResume.setText("Resume");
            tvSessionStatus.setText("Paused");
            isPaused = true;
            if (wakeLock != null && wakeLock.isHeld()) {
                wakeLock.release();
            }
        }
    }

    public void onEndSessionClick(View view) {
        if (timer != null) {
            timer.cancel();
        }
        if (wakeLock != null && wakeLock.isHeld()) {
            wakeLock.release();
        }

        if (totalFocusTimeThisSession > 60000) {
            saveFocusSession();
        }

       // stopForeground(true);
        stopTrackingService();

        Intent intent = new Intent(this, MainActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(intent);
        finish();
    }

    private void stopTrackingService() {
        Intent serviceIntent = new Intent(this, FocusTrackingService.class);
        stopService(serviceIntent);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (timer != null) {
            timer.cancel();
        }
        if (wakeLock != null && wakeLock.isHeld()) {
            wakeLock.release();
        }
    }

    @Override
    public void onBackPressed() {
        new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("End Session?")
                .setMessage("Are you sure you want to end the current session? Progress will be saved.")
                .setPositiveButton("End", (dialog, which) -> {
                    super.onBackPressed(); // ✅ correct place
                })
                .setNegativeButton("Continue", null)
                .show();
    }
}
