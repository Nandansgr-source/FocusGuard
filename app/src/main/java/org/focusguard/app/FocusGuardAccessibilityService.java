package org.focusguard.app;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.util.Log;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;

import androidx.core.content.ContextCompat;

import com.chaquo.python.Python;
import com.chaquo.python.PyObject;
import com.chaquo.python.android.AndroidPlatform;

import java.util.Set;

public class FocusGuardAccessibilityService extends AccessibilityService {

    private static final String TAG = "FocusGuard_A11y";
    private static final String PREFS_NAME = "focusguard_prefs";

    private SharedPreferences prefs;
    private Python py;
    private String currentForegroundApp;
    private boolean isFocusSessionActive = false;
    private boolean isOverlayBlockEnabled = true;

    @Override
    public void onServiceConnected() {
        super.onServiceConnected();

        prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);

        if (!Python.isStarted()) {
            Python.start(new AndroidPlatform(this));        }
        py = Python.getInstance();

        AccessibilityServiceInfo info = new AccessibilityServiceInfo();
        info.eventTypes = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED |
                AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED;
        info.feedbackType = AccessibilityServiceInfo.FEEDBACK_GENERIC;
        info.flags = AccessibilityServiceInfo.FLAG_INCLUDE_NOT_IMPORTANT_VIEWS |
                AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS;
        info.notificationTimeout = 100;
        setServiceInfo(info);

        Log.d(TAG, "Accessibility Service connected");
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event == null) return;

        if (event.getEventType() == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            String packageName = getForegroundAppPackage();
            if (packageName != null && !packageName.equals(currentForegroundApp)) {
                currentForegroundApp = packageName;
                Log.d(TAG, "Foreground app changed to: " + packageName);

                if (isFocusSessionActive && isBlockedApp(packageName)) {
                    handleBlockedAppDetected(packageName);
                }
            }
        }
    }

    @Override
    public void onInterrupt() {
        Log.e(TAG, "Accessibility Service interrupted");
    }

    private String getForegroundAppPackage() {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.LOLLIPOP) {
            AccessibilityNodeInfo nodeInfo = getRootInActiveWindow();
            if (nodeInfo != null) {
                String packageName = nodeInfo.getPackageName() != null ?
                        nodeInfo.getPackageName().toString() : null;
                nodeInfo.recycle();
                return packageName;
            }
        }
        return null;
    }

    private boolean isBlockedApp(String packageName) {
        if (packageName == null) return false;

        Set<String> blockedApps = prefs.getStringSet("blocked_apps", null);
        if (blockedApps == null || blockedApps.isEmpty()) {
            blockedApps = getDefaultBlockedApps();
        }

        return blockedApps.contains(packageName);
    }

    private Set<String> getDefaultBlockedApps() {
        return Set.of(
                "com.instagram.android",
                "com.facebook.katana",
                "com.snapchat.android",
                "com.twitter.android",
                "com.zhiliaoapp.musically",
                "com.facebook.orca",
                "com.whatsapp",
                "com.google.android.youtube"
        );
    }

    private void handleBlockedAppDetected(String packageName) {
        Log.w(TAG, "Blocked app detected during focus session: " + packageName);

        saveBlockedAppEvent(packageName);

        if (isOverlayBlockEnabled) {
            showOverlayBlock();
        }

        sendNotification(packageName);
    }

    private void saveBlockedAppEvent(String packageName) {
        try {
            PyObject blockerModule = py.getModule("blocker");
            blockerModule.callAttr("log_blocked_app", packageName);
        } catch (Exception e) {
            Log.e(TAG, "Error saving blocked app event", e);

            int count = prefs.getInt("apps_blocked_today", 0);
            prefs.edit().putInt("apps_blocked_today", count + 1).apply();
        }
    }

    private void showOverlayBlock() {
        Intent overlayIntent = new Intent(this, OverlayBlockActivity.class);
        overlayIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        overlayIntent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
        overlayIntent.putExtra("blocked_package", currentForegroundApp);
        ContextCompat.startActivity(this, overlayIntent, null);
    }

    private void sendNotification(String packageName) {
        Intent notificationIntent = new Intent(this, FocusTrackingService.class);
        notificationIntent.setAction("APP_BLOCKED");
        notificationIntent.putExtra("blocked_package", packageName);
        startService(notificationIntent);
    }

    public void setFocusSessionActive(boolean active) {
        isFocusSessionActive = active;
        Log.d(TAG, "Focus session active: " + active);
    }

    public void setOverlayBlockEnabled(boolean enabled) {
        isOverlayBlockEnabled = enabled;
        Log.d(TAG, "Overlay block enabled: " + enabled);
    }

    public String getCurrentForegroundApp() {
        return currentForegroundApp;
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        Log.d(TAG, "Accessibility Service destroyed");
    }
}
