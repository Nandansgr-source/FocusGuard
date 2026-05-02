package org.focusguard.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Bundle;
import android.util.Log;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.chaquo.python.Python;
import com.chaquo.python.PyObject;
import com.chaquo.python.android.AndroidPlatform;
import com.github.mikephil.charting.charts.BarChart;
import com.github.mikephil.charting.charts.PieChart;
import com.github.mikephil.charting.data.*;
import com.github.mikephil.charting.formatter.IndexAxisValueFormatter;

import java.text.SimpleDateFormat;
import java.util.*;

public class DashboardActivity extends AppCompatActivity {

    private static final String TAG = "FocusGuard_Dashboard";
    private static final String PREFS_NAME = "focusguard_prefs";

    private TextView tvDate, tvProductivityScore, tvTotalFocusTime,
            tvSessionsCompleted, tvAppsBlocked, tvCurrentStreak,
            tvTotalXP, tvLevel, tvAIInsight;


    private BarChart weeklyChart;
    private PieChart dailyPieChart;

    private SharedPreferences prefs;
    private Python py;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_dashboard);

        if (!Python.isStarted()) {
            Python.start(new AndroidPlatform(this));
        }
        py = Python.getInstance();

        prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);

        initViews();
        updateDate();
        loadAndDisplayStats();
        setupCharts();
        loadAIInsight();
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadAndDisplayStats();
        setupCharts();
        loadAIInsight();
    }

    private void initViews() {
        tvDate = findViewById(R.id.tvDate);
        tvProductivityScore = findViewById(R.id.tvProductivityScore);
        tvTotalFocusTime = findViewById(R.id.tvTotalFocusTime);
        tvSessionsCompleted = findViewById(R.id.tvSessionsCompleted);
        tvAppsBlocked = findViewById(R.id.tvAppsBlocked);
        tvCurrentStreak = findViewById(R.id.tvCurrentStreak);
        tvTotalXP = findViewById(R.id.tvTotalXP);
        tvLevel = findViewById(R.id.tvLevel);
        tvAIInsight = findViewById(R.id.tvAIInsight);

        weeklyChart = findViewById(R.id.weeklyChart);
        dailyPieChart = findViewById(R.id.dailyPieChart);
    }

    private void updateDate() {
        SimpleDateFormat df = new SimpleDateFormat("EEEE, MMMM dd, yyyy", Locale.getDefault());
        tvDate.setText(df.format(new Date()));
    }

    private void loadAndDisplayStats() {
        int focus = getTotalFocusMinutes();
        int sessions = getSessionsCompleted();
        int blocked = getAppsBlockedToday();
        int streak = getCurrentStreak();
        int xp = getTotalXP();
        int level = (int) Math.sqrt(xp / 100.0) + 1;

        tvTotalFocusTime.setText(focus + " min");
        tvSessionsCompleted.setText(String.valueOf(sessions));
        tvAppsBlocked.setText(String.valueOf(blocked));
        tvCurrentStreak.setText(streak + " days");
        tvTotalXP.setText(String.valueOf(xp));
        tvLevel.setText("Level " + level);

        int score = calculateProductivityScore();
        tvProductivityScore.setText(score + "%");

        if (score >= 80) tvProductivityScore.setTextColor(Color.GREEN);
        else if (score >= 50) tvProductivityScore.setTextColor(Color.YELLOW);
        else tvProductivityScore.setTextColor(Color.RED);
    }

    private int calculateProductivityScore() {
        try {
            return py.getModule("tracker")
                    .callAttr("calculate_productivity_score")
                    .toInt();
        } catch (Exception e) {
            Log.e(TAG, "Score error", e);
            return 50;
        }
    }

    private int getTotalFocusMinutes() {
        try {
            return py.getModule("database")
                    .callAttr("get_today_focus_minutes")
                    .toInt();
        } catch (Exception e) {
            return prefs.getInt("today_focus_minutes", 0);
        }
    }

    private int getSessionsCompleted() {
        try {
            return py.getModule("database")
                    .callAttr("get_today_sessions_count")
                    .toInt();
        } catch (Exception e) {
            return 0;
        }
    }

    private int getAppsBlockedToday() {
        try {
            return py.getModule("blocker")
                    .callAttr("get_blocked_count_today")
                    .toInt();
        } catch (Exception e) {
            return 0;
        }
    }

    private int getCurrentStreak() {
        try {
            return py.getModule("gamification")
                    .callAttr("calculate_streak")
                    .toInt();
        } catch (Exception e) {
            return 0;
        }
    }

    private int getTotalXP() {
        try {
            return py.getModule("database")
                    .callAttr("get_total_xp")
                    .toInt();
        } catch (Exception e) {
            return 0;
        }
    }

    // ---------------- CHARTS ----------------

    private void setupCharts() {
        setupWeeklyChart();
        setupPieChart();
    }

    private void setupWeeklyChart() {
        List<BarEntry> entries = new ArrayList<>();

        try {
            PyObject result = py.getModule("database")
                    .callAttr("get_weekly_focus_data");

            if (result != null) {
                List<PyObject> list = result.asList();
                if (list != null) {
                    for (int i = 0; i < list.size(); i++) {
                        entries.add(new BarEntry(i, list.get(i).toFloat()));
                    }
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "Chart error", e);
        }

        BarDataSet dataSet = new BarDataSet(entries, "Focus");
        dataSet.setColor(Color.GREEN);

        BarData data = new BarData(dataSet);
        weeklyChart.setData(data);

        weeklyChart.getXAxis().setValueFormatter(
                new IndexAxisValueFormatter(
                        new String[]{"Mon","Tue","Wed","Thu","Fri","Sat","Sun"}));

        weeklyChart.getXAxis().setGranularity(1f);
        weeklyChart.getXAxis().setGranularityEnabled(true);
        weeklyChart.getAxisLeft().setAxisMinimum(0f);
        weeklyChart.getAxisRight().setEnabled(false);

        weeklyChart.invalidate();
    }

    private void setupPieChart() {
        List<PieEntry> entries = new ArrayList<>();

        entries.add(new PieEntry(40f, "Focus"));
        entries.add(new PieEntry(20f, "Break"));
        entries.add(new PieEntry(30f, "Distraction"));

        PieDataSet set = new PieDataSet(entries, "Usage");
        set.setColors(Color.GREEN, Color.RED, Color.BLUE);

        dailyPieChart.setData(new PieData(set));
        dailyPieChart.invalidate();
    }

    // ---------------- AI ----------------

    private void loadAIInsight() {
        try {
            PyObject result = py.getModule("ai_coach")
                    .callAttr("generate_daily_insight");

            tvAIInsight.setText(result != null ? result.toString() : "No insight");
        } catch (Exception e) {
            tvAIInsight.setText("No AI insight available");
        }
    }
}