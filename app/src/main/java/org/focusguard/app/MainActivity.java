package org.focusguard.app;

import android.Manifest;
import android.app.AppOpsManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.chaquo.python.Python;
import com.chaquo.python.PyObject;
import com.chaquo.python.android.AndroidPlatform;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.Map;

public class MainActivity extends AppCompatActivity {

    private static final String TAG = "FocusGuard_Main";
    private static final String PREFS_NAME = "focusguard_prefs";

    private TextView tvWelcome;
    private TextView tvCurrentDate;
    private TextView tvCurrentStreak;
    private TextView tvTotalXP;
    private TextView tvTodayFocus;
    private Button btnStartFocus;
    private Button btnDashboard;
    private Button btnSettings;
    private Button btnRewards;

    private SharedPreferences prefs;
    private Python py;

    private final ActivityResultLauncher<Intent> overlayLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (Settings.canDrawOverlays(this)) {
                    Toast.makeText(this, "Overlay permission granted", Toast.LENGTH_SHORT).show();
                } else {
                    Toast.makeText(this, "Overlay permission denied - blocking won't work", Toast.LENGTH_LONG).show();
                }
            }
    );

    private final ActivityResultLauncher<String[]> permissionLauncher = registerForActivityResult(
            new ActivityResultContracts.RequestMultiplePermissions(),
            permissions -> {
                boolean allGranted = permissions.entrySet().stream().allMatch(Map.Entry::getValue);
                if (allGranted) {
                    Toast.makeText(this, "All permissions granted", Toast.LENGTH_SHORT).show();
                } else {
                    Toast.makeText(this, "Some permissions denied - features may not work", Toast.LENGTH_LONG).show();
                }
            }
    );

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        if (!Python.isStarted()) {
            Python.start(new AndroidPlatform(this));        }
        py = Python.getInstance();

        prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);

        initViews();
        setupClickListeners();
        requestRequiredPermissions();
        updateDashboard();
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateDashboard();
    }

    private void initViews() {
        tvWelcome = findViewById(R.id.tvWelcome);
        tvCurrentDate = findViewById(R.id.tvCurrentDate);
        tvCurrentStreak = findViewById(R.id.tvCurrentStreak);
        tvTotalXP = findViewById(R.id.tvTotalXP);
        tvTodayFocus = findViewById(R.id.tvTodayFocus);
        btnStartFocus = findViewById(R.id.btnStartFocus);
        btnDashboard = findViewById(R.id.btnDashboard);
        btnSettings = findViewById(R.id.btnSettings);
        btnRewards = findViewById(R.id.btnRewards);

        SimpleDateFormat dateFormat = new SimpleDateFormat("EEEE, MMMM dd, yyyy", Locale.getDefault());
        tvCurrentDate.setText(dateFormat.format(new Date()));
    }

    private void setupClickListeners() {
        btnStartFocus.setOnClickListener(v -> {
            if (isAccessibilityServiceEnabled()) {
                startFocusSession();
            } else {
                showAccessibilityServiceDialog();
            }
        });

        btnDashboard.setOnClickListener(v -> {
            Intent intent = new Intent(MainActivity.this, DashboardActivity.class);
            startActivity(intent);
        });

        btnSettings.setOnClickListener(v -> {
            Intent intent = new Intent(MainActivity.this, SettingsActivity.class);
            startActivity(intent);
        });

        btnRewards.setOnClickListener(v -> {
            Intent intent = new Intent(MainActivity.this, RewardsActivity.class);
            startActivity(intent);
        });
    }

    private void requestRequiredPermissions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            String[] permissions = {
                    Manifest.permission.PACKAGE_USAGE_STATS,
                    Manifest.permission.POST_NOTIFICATIONS
            };

            boolean needsUsageStats = ContextCompat.checkSelfPermission(this,
                    Manifest.permission.PACKAGE_USAGE_STATS) != PackageManager.PERMISSION_GRANTED;

            boolean needsNotifications = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    ContextCompat.checkSelfPermission(this,
                            Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED;

            if (needsUsageStats || needsNotifications) {
                if (needsUsageStats) {
                    requestUsageStatsPermission();
                }
                if (needsNotifications) {
                    permissionLauncher.launch(new String[]{Manifest.permission.POST_NOTIFICATIONS});
                }
            }
        }

        checkOverlayPermission();
    }

    private void requestUsageStatsPermission() {
        AppOpsManager appOps = (AppOpsManager) getSystemService(Context.APP_OPS_SERVICE);
        int mode = appOps.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS,
                android.os.Process.myUid(), getPackageName());

        if (mode != AppOpsManager.MODE_ALLOWED) {
            Intent intent = new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS);
            startActivity(intent);
        }
    }

    private void checkOverlayPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            if (!Settings.canDrawOverlays(this)) {
                new AlertDialog.Builder(this)
                        .setTitle("Overlay Permission Required")
                        .setMessage("FocusGuard needs overlay permission to block distracting apps. Grant this permission in the next screen.")
                        .setPositiveButton("Grant", (dialog, which) -> {
                            Intent intent = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                    Uri.parse("package:" + getPackageName()));
                            overlayLauncher.launch(intent);
                        })
                        .setNegativeButton("Later", null)
                        .show();
            }
        }
    }

    private boolean isAccessibilityServiceEnabled() {
        int accessibilityEnabled = 0;
        try {
            accessibilityEnabled = Settings.Secure.getInt(
                    getContentResolver(),
                    Settings.Secure.ACCESSIBILITY_ENABLED);
        } catch (Settings.SettingNotFoundException e) {
            Log.e(TAG, "Error checking accessibility service", e);
        }

        if (accessibilityEnabled == 1) {
            String enabledServices = Settings.Secure.getString(
                    getContentResolver(),
                    Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
            if (enabledServices != null && !enabledServices.isEmpty()) {
                return enabledServices.contains(getPackageName() + "/" +
                        FocusGuardAccessibilityService.class.getCanonicalName());
            }
        }
        return false;
    }

    private void showAccessibilityServiceDialog() {
        new AlertDialog.Builder(this)
                .setTitle("Accessibility Service Required")
                .setMessage("FocusGuard needs Accessibility Service to detect and block distracting apps in real-time. Enable this service to continue.")
                .setPositiveButton("Enable", (dialog, which) -> {
                    Intent intent = new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS);
                    startActivity(intent);
                })
                .setNegativeButton("Later", null)
                .show();
    }

    private void startFocusSession() {
        Intent intent = new Intent(MainActivity.this, FocusActivity.class);
        startActivity(intent);
    }

    private void updateDashboard() {
        PyObject pyModule;
        try {
            pyModule = py.getModule("database");
        } catch (Exception e) {
            Log.e(TAG, "Error loading Python module", e);
            pyModule = null;
        }

        int streak = calculateStreak();
        int totalXP = calculateTotalXP();
        int todayFocusMinutes = getTodayFocusMinutes();

        tvCurrentStreak.setText(String.format(Locale.getDefault(), "%d %s", streak, getString(R.string.days)));
        tvTotalXP.setText(String.format(Locale.getDefault(), "%d XP", totalXP));
        tvTodayFocus.setText(String.format(Locale.getDefault(), "%d min", todayFocusMinutes));

        String userName = prefs.getString("user_name", "Focus Warrior");
        tvWelcome.setText(String.format(Locale.getDefault(), "Hello, %s!", userName));
    }

    private int calculateStreak() {
        PyObject dbModule;
        try {
            dbModule = py.getModule("database");
            PyObject result = dbModule.callAttr("calculate_streak");
            return result.toInt();
        } catch (Exception e) {
            Log.e(TAG, "Error calculating streak", e);
            return prefs.getInt("current_streak", 0);
        }
    }

    private int calculateTotalXP() {
        PyObject dbModule;
        try {
            dbModule = py.getModule("database");
            PyObject result = dbModule.callAttr("get_total_xp");
            return result.toInt();
        } catch (Exception e) {
            Log.e(TAG, "Error getting total XP", e);
            return prefs.getInt("total_xp", 0);
        }
    }

    private int getTodayFocusMinutes() {
        PyObject dbModule;
        try {
            dbModule = py.getModule("database");
            PyObject result = dbModule.callAttr("get_today_focus_minutes");
            return result.toInt();
        } catch (Exception e) {
            Log.e(TAG, "Error getting today's focus minutes", e);
            return 0;
        }
    }

    public void grantOverlayPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            if (!Settings.canDrawOverlays(this)) {
                Intent intent = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:" + getPackageName()));
                overlayLauncher.launch(intent);
            }
        }
    }
}
