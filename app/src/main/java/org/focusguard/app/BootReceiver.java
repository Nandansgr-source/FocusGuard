package org.focusguard.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.util.Log;

public class BootReceiver extends BroadcastReceiver {

    private static final String TAG = "FocusGuard_Boot";
    private static final String PREFS_NAME = "focusguard_prefs";

    @Override
    public void onReceive(Context context, Intent intent) {
        if (Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction()) ||
                "android.intent.action.QUICKBOOT_POWERON".equals(intent.getAction())) {

            Log.d(TAG, "Boot completed, initializing FocusGuard");

            SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);

            boolean wasTracking = prefs.getBoolean("was_tracking", false);
            if (wasTracking) {
                prefs.edit().putBoolean("was_tracking", false).apply();

                Intent serviceIntent = new Intent(context, FocusTrackingService.class);
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                    context.startForegroundService(serviceIntent);
                } else {
                    context.startService(serviceIntent);
                }
            }

            SharedPreferences.Editor editor = prefs.edit();
            editor.putInt("sessions_today", 0);
            editor.putInt("apps_blocked_today", 0);

            String lastDate = prefs.getString("last_active_date", "");
            String today = getTodayDate();
            if (!lastDate.equals(today)) {
                editor.putString("last_active_date", today);
                editor.putInt("daily_focus_minutes", 0);
                editor.putInt("daily_xp", 0);
            }
            editor.apply();

            Log.d(TAG, "FocusGuard initialized after boot");
        }
    }

    private String getTodayDate() {
        java.text.SimpleDateFormat sdf = new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault());
        return sdf.format(new java.util.Date());
    }
}
