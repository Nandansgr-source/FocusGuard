package org.focusguard.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.chaquo.python.Python;
import com.chaquo.python.PyObject;
import com.chaquo.python.android.AndroidPlatform;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class RewardsActivity extends AppCompatActivity {

    private static final String TAG = "FocusGuard_Rewards";
    private static final String PREFS_NAME = "focusguard_prefs";

    private TextView tvTotalXP;
    private TextView tvCurrentLevel;
    private ProgressBar levelProgressBar;
    private TextView tvXPToNextLevel;
    private GridView gvAchievements;
    private GridView gvBadges;

    private SharedPreferences prefs;
    private Python py;

    private List<Achievement> achievementsList;
    private List<Badge> badgesList;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_rewards);

        if (!Python.isStarted()) {
            Python.start(new AndroidPlatform(this));        }
        py = Python.getInstance();

        prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);

        initViews();
        loadAchievements();
        loadBadges();
        updateRewardsDisplay();
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateRewardsDisplay();
    }

    private void initViews() {
        tvTotalXP = findViewById(R.id.tvTotalXP);
        tvCurrentLevel = findViewById(R.id.tvCurrentLevel);
        levelProgressBar = findViewById(R.id.levelProgressBar);
        tvXPToNextLevel = findViewById(R.id.tvXPToNextLevel);
        gvAchievements = findViewById(R.id.gvAchievements);
        gvBadges = findViewById(R.id.gvBadges);
    }

    private void loadAchievements() {
        achievementsList = new ArrayList<>();
        achievementsList.add(new Achievement("First Focus", "Complete your first focus session", 1, "first_focus"));
        achievementsList.add(new Achievement("Focus Novice", "Complete 5 focus sessions", 5, "novice"));
        achievementsList.add(new Achievement("Focus Enthusiast", "Complete 10 focus sessions", 10, "enthusiast"));
        achievementsList.add(new Achievement("Focus Master", "Complete 25 focus sessions", 25, "master"));
        achievementsList.add(new Achievement("Focus Legend", "Complete 50 focus sessions", 50, "legend"));
        achievementsList.add(new Achievement("Streak Starter", "Maintain a 3-day streak", 3, "streak_3"));
        achievementsList.add(new Achievement("Streak Warrior", "Maintain a 7-day streak", 7, "streak_7"));
        achievementsList.add(new Achievement("Streak Champion", "Maintain a 14-day streak", 14, "streak_14"));
        achievementsList.add(new Achievement("Streak Legend", "Maintain a 30-day streak", 30, "streak_30"));
        achievementsList.add(new Achievement("Early Bird", "Complete a session before 8 AM", 0, "early_bird"));
        achievementsList.add(new Achievement("Night Owl", "Complete a session after 10 PM", 0, "night_owl"));
        achievementsList.add(new Achievement("Marathon", "Complete a 60-minute session", 60, "marathon"));
    }

    private void loadBadges() {
        badgesList = new ArrayList<>();
        badgesList.add(new Badge("Productivity King", "Reach 90% productivity score", "productivity_king"));
        badgesList.add(new Badge("Distraction Free", "Go a day with 0 blocked apps", "distraction_free"));
        badgesList.add(new Badge("Quick Starter", "Start 3 sessions in one day", "quick_starter"));
        badgesList.add(new Badge("Weekend Warrior", "Complete sessions on weekend", "weekend_warrior"));
        badgesList.add(new Badge("Consistency King", "Complete sessions 5 days in a row", "consistency_king"));
        badgesList.add(new Badge("XP Hunter", "Earn 500 XP in a day", "xp_hunter"));
    }

    private void updateRewardsDisplay() {
        int totalXP = getTotalXP();
        int level = calculateLevel(totalXP);
        int xpForCurrentLevel = getXPForLevel(level);
        int xpForNextLevel = getXPForLevel(level + 1);
        int xpInCurrentLevel = totalXP - xpForCurrentLevel;
        int xpNeeded = xpForNextLevel - xpForCurrentLevel;

        tvTotalXP.setText(String.valueOf(totalXP));
        tvCurrentLevel.setText(String.format(Locale.getDefault(), "Level %d", level));
        tvXPToNextLevel.setText(String.format(Locale.getDefault(), "%d / %d XP to Level %d",
                xpInCurrentLevel, xpNeeded, level + 1));

        int progress = (xpInCurrentLevel * 100) / xpNeeded;
        levelProgressBar.setProgress(progress);

        updateAchievements();
        updateBadges();
    }

    private int getTotalXP() {
        try {
            PyObject dbModule = py.getModule("database");
            PyObject result = dbModule.callAttr("get_total_xp");
            return result.toInt();
        } catch (Exception e) {
            Log.e(TAG, "Error getting total XP", e);
            return prefs.getInt("total_xp", 0);
        }
    }

    private int calculateLevel(int totalXP) {
        return (int) Math.sqrt(totalXP / 100.0) + 1;
    }

    private int getXPForLevel(int level) {
        return (int) Math.pow(level - 1, 2) * 100;
    }

    private void updateAchievements() {
        int totalSessions = getTotalSessions();
        int currentStreak = getCurrentStreak();
        int totalFocusMinutes = getTotalFocusMinutes();

        for (Achievement achievement : achievementsList) {
            switch (achievement.id) {
                case "first_focus":
                    achievement.unlocked = totalSessions >= 1;
                    break;
                case "novice":
                    achievement.unlocked = totalSessions >= 5;
                    break;
                case "enthusiast":
                    achievement.unlocked = totalSessions >= 10;
                    break;
                case "master":
                    achievement.unlocked = totalSessions >= 25;
                    break;
                case "legend":
                    achievement.unlocked = totalSessions >= 50;
                    break;
                case "streak_3":
                    achievement.unlocked = currentStreak >= 3;
                    break;
                case "streak_7":
                    achievement.unlocked = currentStreak >= 7;
                    break;
                case "streak_14":
                    achievement.unlocked = currentStreak >= 14;
                    break;
                case "streak_30":
                    achievement.unlocked = currentStreak >= 30;
                    break;
                case "marathon":
                    achievement.unlocked = totalFocusMinutes >= 60;
                    break;
                default:
                    achievement.unlocked = checkSpecialAchievement(achievement.id);
            }
        }

        gvAchievements.setAdapter(new AchievementAdapter());
    }

    private boolean checkSpecialAchievement(String achievementId) {
        try {
            PyObject dbModule = py.getModule("database");
            PyObject result = dbModule.callAttr("check_achievement", achievementId);
            return result.toBoolean();
        } catch (Exception e) {
            Log.e(TAG, "Error checking achievement", e);
            return false;
        }
    }

    private int getTotalSessions() {
        try {
            PyObject dbModule = py.getModule("database");
            PyObject result = dbModule.callAttr("get_total_sessions");
            return result.toInt();
        } catch (Exception e) {
            Log.e(TAG, "Error getting total sessions", e);
            return prefs.getInt("total_sessions", 0);
        }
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

    private int getTotalFocusMinutes() {
        try {
            PyObject dbModule = py.getModule("database");
            PyObject result = dbModule.callAttr("get_total_focus_minutes");
            return result.toInt();
        } catch (Exception e) {
            Log.e(TAG, "Error getting total focus minutes", e);
            return prefs.getInt("total_focus_minutes", 0);
        }
    }

    private void updateBadges() {
        int productivityScore = calculateProductivityScore();
        int blockedAppsToday = getBlockedAppsToday();
        int sessionsToday = getSessionsToday();
        int xpToday = getXPToday();

        for (Badge badge : badgesList) {
            switch (badge.id) {
                case "productivity_king":
                    badge.unlocked = productivityScore >= 90;
                    break;
                case "distraction_free":
                    badge.unlocked = blockedAppsToday == 0;
                    break;
                case "quick_starter":
                    badge.unlocked = sessionsToday >= 3;
                    break;
                case "xp_hunter":
                    badge.unlocked = xpToday >= 500;
                    break;
                default:
                    badge.unlocked = checkBadge(badge.id);
            }
        }

        gvBadges.setAdapter(new BadgeAdapter());
    }

    private int calculateProductivityScore() {
        try {
            PyObject trackerModule = py.getModule("tracker");
            PyObject result = trackerModule.callAttr("calculate_productivity_score");
            return result.toInt();
        } catch (Exception e) {
            Log.e(TAG, "Error calculating productivity", e);
            return 0;
        }
    }

    private int getBlockedAppsToday() {
        try {
            PyObject blockerModule = py.getModule("blocker");
            PyObject result = blockerModule.callAttr("get_blocked_count_today");
            return result.toInt();
        } catch (Exception e) {
            Log.e(TAG, "Error getting blocked count", e);
            return 0;
        }
    }

    private int getSessionsToday() {
        try {
            PyObject dbModule = py.getModule("database");
            PyObject result = dbModule.callAttr("get_today_sessions_count");
            return result.toInt();
        } catch (Exception e) {
            Log.e(TAG, "Error getting sessions today", e);
            return 0;
        }
    }

    private int getXPToday() {
        try {
            PyObject dbModule = py.getModule("database");
            PyObject result = dbModule.callAttr("get_xp_today");
            return result.toInt();
        } catch (Exception e) {
            Log.e(TAG, "Error getting XP today", e);
            return 0;
        }
    }

    private boolean checkBadge(String badgeId) {
        try {
            PyObject dbModule = py.getModule("database");
            PyObject result = dbModule.callAttr("check_badge", badgeId);
            return result.toBoolean();
        } catch (Exception e) {
            Log.e(TAG, "Error checking badge", e);
            return false;
        }
    }

    private static class Achievement {
        String name;
        String description;
        int threshold;
        String id;
        boolean unlocked;

        Achievement(String name, String description, int threshold, String id) {
            this.name = name;
            this.description = description;
            this.threshold = threshold;
            this.id = id;
            this.unlocked = false;
        }
    }

    private static class Badge {
        String name;
        String description;
        String id;
        boolean unlocked;

        Badge(String name, String description, String id) {
            this.name = name;
            this.description = description;
            this.id = id;
            this.unlocked = false;
        }
    }

    private class AchievementAdapter extends BaseAdapter {
        @Override
        public int getCount() {
            return achievementsList.size();
        }

        @Override
        public Object getItem(int position) {
            return achievementsList.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            View view = getLayoutInflater().inflate(R.layout.item_achievement, parent, false);

            Achievement achievement = achievementsList.get(position);

            TextView tvName = view.findViewById(R.id.tvAchievementName);
            TextView tvDescription = view.findViewById(R.id.tvAchievementDescription);
            ImageView ivIcon = view.findViewById(R.id.ivAchievementIcon);

            tvName.setText(achievement.name);
            tvDescription.setText(achievement.description);

            if (achievement.unlocked) {
                ivIcon.setColorFilter(Color.parseColor("#4CAF50"));
            } else {
                ivIcon.setColorFilter(Color.parseColor("#BDBDBD"));
            }

            return view;
        }
    }

    private class BadgeAdapter extends BaseAdapter {
        @Override
        public int getCount() {
            return badgesList.size();
        }

        @Override
        public Object getItem(int position) {
            return badgesList.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            View view = getLayoutInflater().inflate(R.layout.item_badge, parent, false);
            Badge badge = badgesList.get(position);

            TextView tvName = view.findViewById(R.id.tvBadgeName);
            TextView tvDescription = view.findViewById(R.id.tvBadgeDescription);
            ImageView ivIcon = view.findViewById(R.id.ivBadgeIcon);

            tvName.setText(badge.name);
            tvDescription.setText(badge.description);

            if (badge.unlocked) {
                ivIcon.setColorFilter(Color.parseColor("#FF9800"));
            } else {
                ivIcon.setColorFilter(Color.parseColor("#BDBDBD"));
            }

            return view;
        }
    }
}
