package org.focusguard.app;

import android.app.AppOpsManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.util.Log;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.chaquo.python.Python;
import com.chaquo.python.PyObject;
import com.chaquo.python.android.AndroidPlatform;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class SettingsActivity extends AppCompatActivity {

    private static final String TAG = "FocusGuard_Settings";
    private static final String PREFS_NAME = "focusguard_prefs";

    private EditText etUserName;
    private SeekBar seekFocusDuration;
    private SeekBar seekBreakDuration;
    private TextView tvFocusDurationValue;
    private TextView tvBreakDurationValue;
    private ListView lvBlockedApps;
    private Switch swNotifications;
    private Switch swSound;
    private Switch swOverlayBlock;
    private Button btnSaveSettings;
    private Button btnSelectBlockedApps;

    private SharedPreferences prefs;
    private SharedPreferences.Editor editor;
    private Python py;

    private List<String> blockedAppsList;
    private BlockedAppsAdapter blockedAppsAdapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);

        if (!Python.isStarted()) {
            Python.start(new AndroidPlatform(this));
        }
        py = Python.getInstance();

        prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        editor = prefs.edit();

        blockedAppsList = new ArrayList<>();
        loadBlockedApps();

        initViews();
        loadSettings();
        setupListeners();
    }

    private void initViews() {
        etUserName = findViewById(R.id.etUserName);
        seekFocusDuration = findViewById(R.id.seekFocusDuration);
        seekBreakDuration = findViewById(R.id.seekBreakDuration);
        tvFocusDurationValue = findViewById(R.id.tvFocusDurationValue);
        tvBreakDurationValue = findViewById(R.id.tvBreakDurationValue);
        lvBlockedApps = findViewById(R.id.lvBlockedApps);
        swNotifications = findViewById(R.id.swNotifications);
        swSound = findViewById(R.id.swSound);
        swOverlayBlock = findViewById(R.id.swOverlayBlock);
        btnSaveSettings = findViewById(R.id.btnSaveSettings);
        btnSelectBlockedApps = findViewById(R.id.btnSelectBlockedApps);

        blockedAppsAdapter = new BlockedAppsAdapter(this, blockedAppsList);
        lvBlockedApps.setAdapter(blockedAppsAdapter);
    }

    private void loadSettings() {
        String userName = prefs.getString("user_name", "Focus Warrior");
        int focusDuration = prefs.getInt("focus_duration", 25);
        int breakDuration = prefs.getInt("break_duration", 5);
        boolean notificationsEnabled = prefs.getBoolean("notifications_enabled", true);
        boolean soundEnabled = prefs.getBoolean("sound_enabled", true);
        boolean overlayBlockEnabled = prefs.getBoolean("overlay_block_enabled", true);

        etUserName.setText(userName);
        seekFocusDuration.setProgress(focusDuration - 5);
        tvFocusDurationValue.setText(String.format(Locale.getDefault(), "%d min", focusDuration));
        seekBreakDuration.setProgress(breakDuration - 1);
        tvBreakDurationValue.setText(String.format(Locale.getDefault(), "%d min", breakDuration));
        swNotifications.setChecked(notificationsEnabled);
        swSound.setChecked(soundEnabled);
        swOverlayBlock.setChecked(overlayBlockEnabled);
    }

    private void loadBlockedApps() {
        Set<String> blockedSet = prefs.getStringSet("blocked_apps", null);
        if (blockedSet != null) {
            blockedAppsList.clear();
            blockedAppsList.addAll(blockedSet);
        }

        if (blockedAppsList.isEmpty()) {
            blockedAppsList.add("com.instagram.android");
            blockedAppsList.add("com.facebook.katana");
            blockedAppsList.add("com.snapchat.android");
            blockedAppsList.add("com.twitter.android");
            blockedAppsList.add("com.zhiliaoapp.musically");
            blockedAppsList.add("com.facebook.orca");
            blockedAppsList.add("com.whatsapp");
            blockedAppsList.add("com.google.android.youtube");
        }
    }

    private void setupListeners() {
        seekFocusDuration.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                int duration = progress + 5;
                tvFocusDurationValue.setText(String.format(Locale.getDefault(), "%d min", duration));
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {}

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        seekBreakDuration.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                int duration = progress + 1;
                tvBreakDurationValue.setText(String.format(Locale.getDefault(), "%d min", duration));
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {}

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        btnSelectBlockedApps.setOnClickListener(v -> showBlockedAppsDialog());
        btnSaveSettings.setOnClickListener(v -> saveSettings());
    }

    private void showBlockedAppsDialog() {
        PackageManager pm = getPackageManager();
        Intent mainIntent = new Intent(Intent.ACTION_MAIN, null);
        mainIntent.addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> installedApps = pm.queryIntentActivities(mainIntent, 0);

        List<String> appNames = new ArrayList<>();
        List<String> appPackages = new ArrayList<>();

        for (ResolveInfo info : installedApps) {
            String packageName = info.activityInfo.packageName;
            String appName = info.loadLabel(pm).toString();
            appNames.add(appName);
            appPackages.add(packageName);
        }

        boolean[] checkedItems = new boolean[appNames.size()];
        for (int i = 0; i < appPackages.size(); i++) {
            if (blockedAppsList.contains(appPackages.get(i))) {
                checkedItems[i] = true;
            }
        }

        new AlertDialog.Builder(this)
                .setTitle("Select Apps to Block")
                .setMultiChoiceItems(appNames.toArray(new String[0]), checkedItems, (dialog, which, isChecked) -> {
                    if (isChecked) {
                        if (!blockedAppsList.contains(appPackages.get(which))) {
                            blockedAppsList.add(appPackages.get(which));
                        }
                    } else {
                        blockedAppsList.remove(appPackages.get(which));
                    }
                    blockedAppsAdapter.notifyDataSetChanged();
                })
                .setPositiveButton("Done", null)
                .show();
    }

    private void saveSettings() {
        String userName = etUserName.getText().toString().trim();
        if (userName.isEmpty()) {
            userName = "Focus Warrior";
        }

        int focusDuration = seekFocusDuration.getProgress() + 5;
        int breakDuration = seekBreakDuration.getProgress() + 1;
        boolean notificationsEnabled = swNotifications.isChecked();
        boolean soundEnabled = swSound.isChecked();
        boolean overlayBlockEnabled = swOverlayBlock.isChecked();

        editor.putString("user_name", userName);
        editor.putInt("focus_duration", focusDuration);
        editor.putInt("break_duration", breakDuration);
        editor.putBoolean("notifications_enabled", notificationsEnabled);
        editor.putBoolean("sound_enabled", soundEnabled);
        editor.putBoolean("overlay_block_enabled", overlayBlockEnabled);
        editor.putStringSet("blocked_apps", Set.copyOf(blockedAppsList));
        editor.apply();

        saveSettingsToPython(userName, focusDuration, breakDuration);

        Toast.makeText(this, "Settings saved successfully!", Toast.LENGTH_SHORT).show();
        finish();
    }

    private void saveSettingsToPython(String userName, int focusDuration, int breakDuration) {
        try {
            PyObject dbModule = py.getModule("database");
            dbModule.callAttr("initialize_database");

            PyObject settingsModule = py.getModule("tracker");
            settingsModule.callAttr("update_settings", userName, focusDuration, breakDuration);
        } catch (Exception e) {
            Log.e(TAG, "Error saving settings to Python", e);
        }
    }

    public void onRequestUsagePermission(View view) {
        Intent intent = new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS);
        startActivity(intent);
    }

    public void onRequestOverlayPermission(View view) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Intent intent = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getPackageName()));
            startActivity(intent);
        }
    }

    public void onAccessibilitySettings(View view) {
        Intent intent = new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS);
        startActivity(intent);
    }

    private static class BlockedAppsAdapter extends android.widget.BaseAdapter {
        private final Context context;
        private final List<String> apps;

        BlockedAppsAdapter(Context context, List<String> apps) {
            this.context = context;
            this.apps = apps;
        }

        @Override
        public int getCount() {
            return apps.size();
        }

        @Override
        public Object getItem(int position) {
            return apps.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int position, View convertView, @NonNull android.view.ViewGroup parent) {
            TextView textView;
            if (convertView == null) {
                textView = new TextView(context);
                textView.setPadding(16, 16, 16, 16);
                textView.setTextSize(14);
            } else {
                textView = (TextView) convertView;
            }

            String packageName = apps.get(position);
            String appName = getAppName(packageName);
            textView.setText(String.format(Locale.getDefault(), "%s\n(%s)", appName, packageName));
            return textView;
        }

        private String getAppName(String packageName) {
            try {
                PackageManager pm = context.getPackageManager();
                return pm.getApplicationLabel(pm.getApplicationInfo(packageName, 0)).toString();
            } catch (PackageManager.NameNotFoundException e) {
                return packageName;
            }
        }
    }
}
