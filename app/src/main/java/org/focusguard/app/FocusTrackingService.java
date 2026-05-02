package org.focusguard.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.util.Log;

import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;

import com.chaquo.python.Python;
import com.chaquo.python.PyObject;
import com.chaquo.python.android.AndroidPlatform;

import java.util.Locale;

public class FocusTrackingService extends Service {

    private static final String TAG = "FocusGuard_Tracking";
    private static final String NOTIFICATION_CHANNEL_ID = "tracking_channel";
    private static final int NOTIFICATION_ID = 1002;
    private static final String PREFS_NAME = "focusguard_prefs";

    private SharedPreferences prefs;
    private Python py;
    private Handler handler;
    private Runnable trackingRunnable;

    private UsageStatsManager usageStatsManager;
    private boolean isTracking = false;
    private String sessionType = "focus";

    private long trackingStartTime;

    @Override
    public void onCreate() {
        super.onCreate();

        prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        handler = new Handler(Looper.getMainLooper());

        if (!Python.isStarted()) {
            Python.start(new AndroidPlatform(this));        }
        py = Python.getInstance();

        usageStatsManager = (UsageStatsManager) getSystemService(Context.USAGE_STATS_SERVICE);

        createNotificationChannel();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null) {
            String action = intent.getAction();
            if ("APP_BLOCKED".equals(action)) {
                String blockedPackage = intent.getStringExtra("blocked_package");
                showBlockedNotification(blockedPackage);
            }

            sessionType = intent.getStringExtra("session_type");
            if (sessionType == null) {
                sessionType = "focus";
            }
        }

        startForeground(NOTIFICATION_ID, createNotification());

        if (!isTracking) {
            startTracking();
        }

        return START_STICKY;
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    NOTIFICATION_CHANNEL_ID,
                    "Focus Tracking",
                    NotificationManager.IMPORTANCE_LOW
            );
            channel.setDescription("Real-time focus session tracking");
            channel.setLockscreenVisibility(Notification.VISIBILITY_PRIVATE);

            NotificationManager manager = getSystemService(NotificationManager.class);
            if (manager != null) {
                manager.createNotificationChannel(channel);
            }
        }
    }

    private Notification createNotification() {
        Intent notificationIntent = new Intent(this, FocusActivity.class);
        PendingIntent pendingIntent = PendingIntent.getActivity(this, 0,
                notificationIntent, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);

        return new NotificationCompat.Builder(this, NOTIFICATION_CHANNEL_ID)
                .setContentTitle("Focus Guard Active")
                .setContentText("Tracking your focus session...")
                .setSmallIcon(android.R.drawable.ic_menu_recent_history)
                .setContentIntent(pendingIntent)
                .setOngoing(true)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .build();
    }

    private void showBlockedNotification(String blockedPackage) {
        String appName = getAppName(blockedPackage);

        Intent notificationIntent = new Intent(this, MainActivity.class);
        PendingIntent pendingIntent = PendingIntent.getActivity(this, 0,
                notificationIntent, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);

        Notification notification = new NotificationCompat.Builder(this, NOTIFICATION_CHANNEL_ID)
                .setContentTitle("App Blocked!")
                .setContentText(String.format(Locale.getDefault(),
                        "%s is blocked during focus sessions", appName))
                .setSmallIcon(android.R.drawable.ic_lock_lock)
                .setContentIntent(pendingIntent)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .build();

        NotificationManager manager = getSystemService(NotificationManager.class);
        if (manager != null) {
            manager.notify(1003, notification);
        }
    }

    private String getAppName(String packageName) {
        try {
            return getPackageManager().getApplicationLabel(
                    getPackageManager().getApplicationInfo(packageName, 0)).toString();
        } catch (Exception e) {
            return packageName;
        }
    }

    private void startTracking() {
        isTracking = true;
        trackingStartTime = System.currentTimeMillis();

        trackingRunnable = new Runnable() {
            @Override
            public void run() {
                trackUsage();
                handler.postDelayed(this, 5000);
            }
        };
        handler.post(trackingRunnable);

        Log.d(TAG, "Started real-time tracking");
    }

    private void trackUsage() {
        long endTime = System.currentTimeMillis();
        long beginTime = endTime - 60000;

        UsageEvents usageEvents = usageStatsManager.queryEvents(beginTime, endTime);
        UsageEvents.Event event = new UsageEvents.Event();

        while (usageEvents.hasNextEvent()) {
            usageEvents.getNextEvent(event);
            if (event.getEventType() == UsageEvents.Event.MOVE_TO_FOREGROUND) {
                String packageName = event.getPackageName();
                long timeStamp = event.getTimeStamp();

                saveUsageEvent(packageName, timeStamp);
            }
        }
    }

    private void saveUsageEvent(String packageName, long timeStamp) {
        try {
            PyObject trackerModule = py.getModule("tracker");
            trackerModule.callAttr("log_app_usage", packageName, timeStamp);
        } catch (Exception e) {
            Log.e(TAG, "Error saving usage event to Python", e);

            SharedPreferences.Editor editor = prefs.edit();
            editor.putLong("last_tracked_time", timeStamp);
            editor.putString("last_tracked_app", packageName);
            editor.apply();
        }
    }

    public void stopTracking() {
        isTracking = false;
        if (handler != null && trackingRunnable != null) {
            handler.removeCallbacks(trackingRunnable);
        }

        saveSessionEnd();
        stopForeground(true);
        stopSelf();

        Log.d(TAG, "Stopped tracking service");
    }

    private void saveSessionEnd() {
        long sessionDuration = System.currentTimeMillis() - trackingStartTime;
        long focusMinutes = sessionDuration / (1000 * 60);

        try {
            PyObject dbModule = py.getModule("database");
            dbModule.callAttr("save_session_duration", focusMinutes);
        } catch (Exception e) {
            Log.e(TAG, "Error saving session duration", e);
        }
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        stopTracking();
    }
}
