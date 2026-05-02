"""
FocusGuard Tracker Module
Handles real-time app usage tracking, UsageStatsManager integration,
and productivity score calculations.
"""

import time
from datetime import datetime, timedelta
from collections import defaultdict

app_usage_cache = {}
current_foreground_app = None
session_start_time = None
blocked_apps_set = set()

def update_settings(user_name, focus_duration, break_duration):
    """Update tracker settings."""
    from com.chaquo.python import Python
    python = Python.getInstance()
    context = python.getApplicationContext()

    prefs = context.getSharedPreferences("focusguard_prefs", 0)
    editor = prefs.edit()
    editor.putString("user_name", user_name)
    editor.putInt("focus_duration", focus_duration)
    editor.putInt("break_duration", break_duration)
    editor.apply()

def log_app_usage(package_name, timestamp_ms):
    """Log app usage event from UsageStatsManager."""
    global app_usage_cache, current_foreground_app

    timestamp_sec = int(timestamp_ms) / 1000
    date = datetime.fromtimestamp(timestamp_sec).strftime("%Y-%m-%d")

    current_foreground_app = package_name

    if package_name not in app_usage_cache:
        app_usage_cache[package_name] = {
            "total_seconds": 0,
            "last_timestamp": timestamp_ms,
            "sessions": []
        }

    app_usage_cache[package_name]["last_timestamp"] = timestamp_ms

    from com.chaquo.python import Python
    try:
        db_module = Python.getInstance().getModule("database")
        db_module.callAttr("log_app_usage", package_name, timestamp_ms)
    except Exception as e:
        pass

def get_total_phone_usage_minutes():
    """Get total phone usage time for today in minutes."""
    from com.chaquo.python import Python

    try:
        db_module = Python.getInstance().getModule("database")
        today_focus = db_module.callAttr("get_today_focus_minutes").toInt()

        total_usage = today_focus

        for app, data in app_usage_cache.items():
            total_usage += data["total_seconds"] / 60

        return max(int(total_usage), today_focus)
    except:
        return 0

def get_daily_time_distribution():
    """Get time distribution across categories for today."""
    from com.chaquo.python import Python

    try:
        db_module = Python.getInstance().getModule("database")
        result = db_module.callAttr("get_daily_time_distribution")

        if result:
            py_list = result.asList()
            from com.chaquo.python import Python
            list_module = Python.getInstance().getModule("builtins")
            return list_module.list([float(x.toFloat()) for x in py_list])
    except:
        pass

    focus_time = float(sum(
        data["total_seconds"] for app, data in app_usage_cache.items()
        if app not in blocked_apps_set
    ) / 60)

    distraction_time = float(sum(
        data["total_seconds"] for app, data in app_usage_cache.items()
        if app in blocked_apps_set
    ) / 60)

    break_time = focus_time * 0.2

    from com.chaquo.python import Python
    list_module = Python.getInstance().getModule("builtins")
    return list_module.list([focus_time, distraction_time, break_time, float(60)])

def calculate_productivity_score():
    """
    Calculate real-time productivity score (0-100).
    Based on: focus_time / total_phone_time * 100
    """
    from com.chaquo.python import Python

    try:
        db_module = Python.getInstance().getModule("database")
        focus_minutes = db_module.callAttr("get_today_focus_minutes").toInt()
        sessions_count = db_module.callAttr("get_today_sessions_count").toInt()
    except:
        focus_minutes = 0
        sessions_count = 0

    total_usage = get_total_phone_usage_minutes()

    if total_usage == 0:
        if focus_minutes > 0:
            return 100
        return 0

    base_score = int((focus_minutes / total_usage) * 100)

    session_bonus = min(20, sessions_count * 5)

    streak_bonus = 0
    try:
        gamification = Python.getInstance().getModule("gamification")
        streak = gamification.callAttr("calculate_streak").toInt()
        streak_bonus = min(10, streak)
    except:
        pass

    final_score = min(100, base_score + session_bonus + streak_bonus)

    return final_score

def get_current_foreground_app():
    """Get the current foreground app package name."""
    global current_foreground_app
    return current_foreground_app

def is_app_blocked(package_name):
    """Check if an app is in the blocked list."""
    global blocked_apps_set

    if not blocked_apps_set:
        from com.chaquo.python import Python
        python = Python.getInstance()
        context = python.getApplicationContext()

        prefs = context.getSharedPreferences("focusguard_prefs", 0)
        blocked_set = prefs.getStringSet("blocked_apps", None)

        if blocked_set:
            for item in blocked_set:
                blocked_apps_set.add(str(item))
        else:
            blocked_apps_set = {
                "com.instagram.android",
                "com.facebook.katana",
                "com.snapchat.android",
                "com.twitter.android",
                "com.zhiliaoapp.musically",
                "com.facebook.orca",
                "com.whatsapp",
                "com.google.android.youtube"
            }

    return package_name in blocked_apps_set

def get_distracting_apps_today():
    """Get list of distracting apps used today with their usage time."""
    from com.chaquo.python import Python

    distracting_apps = []

    try:
        db_module = Python.getInstance().getModule("database")

        for app in blocked_apps_set:
            app_name = app.split(".")[-1]
            usage_seconds = app_usage_cache.get(app, {}).get("total_seconds", 0)

            if usage_seconds > 0:
                distracting_apps.append({
                    "package": app,
                    "name": app_name,
                    "usage_minutes": int(usage_seconds / 60)
                })
    except:
        pass

    return sorted(distracting_apps, key=lambda x: x["usage_minutes"], reverse=True)

def get_focus_efficiency():
    """Calculate focus efficiency ratio."""
    from com.chaquo.python import Python

    try:
        db_module = Python.getInstance().getModule("database")
        focus_minutes = db_module.callAttr("get_today_focus_minutes").toInt()
        sessions = db_module.callAttr("get_today_sessions_count").toInt()

        if sessions == 0:
            return 0.0

        avg_session_length = focus_minutes / sessions
        ideal_length = 25

        efficiency = min(1.0, avg_session_length / ideal_length)
        return round(efficiency, 2)
    except:
        return 0.0

def reset_daily_cache():
    """Reset the daily usage cache."""
    global app_usage_cache, session_start_time
    app_usage_cache = {}
    session_start_time = datetime.now()

def start_tracking_session():
    """Start a new tracking session."""
    global session_start_time
    session_start_time = datetime.now()
    reset_daily_cache()

def get_session_duration_seconds():
    """Get current session duration in seconds."""
    global session_start_time

    if session_start_time is None:
        return 0

    return int((datetime.now() - session_start_time).total_seconds())
