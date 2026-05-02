"""
FocusGuard Gamification Module
Handles XP system, streaks, levels, achievements, and rewards.
"""

from datetime import datetime, timedelta

def calculate_streak():
    """
    Calculate current streak based on consecutive days with focus sessions.
    A streak is maintained by completing at least one session per day.
    """
    from com.chaquo.python import Python

    try:
        db_module = Python.getInstance().getModule("database")
        streak = db_module.callAttr("calculate_streak").toInt()
        return streak
    except:
        return 0


def calculate_level(total_xp):
    """
    Calculate user level based on total XP.
    Level formula: level = sqrt(total_xp / 100) + 1
    """
    import math
    return int(math.sqrt(total_xp / 100)) + 1


def get_xp_for_level(level):
    """Get total XP required to reach a specific level."""
    return int(math.pow(level - 1, 2) * 100)


def calculate_xp_gain(focus_minutes, completed_session=True):
    """
    Calculate XP gained from a focus session.
    Formula: XP = focus_minutes * 2 + session_bonus
    """
    base_xp = int(focus_minutes * 2)

    if completed_session:
        base_xp += 10

    hour = datetime.now().hour
    if hour < 6 or hour > 22:
        base_xp += 5

    if focus_minutes >= 60:
        base_xp = int(base_xp * 1.5)

    return base_xp


def check_achievements():
    """Check and unlock achievements based on current stats."""
    from com.chaquo.python import Python

    unlocked = []

    try:
        db_module = Python.getInstance().getModule("database")

        total_sessions = db_module.callAttr("get_total_sessions").toInt()
        total_focus = db_module.callAttr("get_total_focus_minutes").toInt()
        total_xp = db_module.callAttr("get_total_xp").toInt()
        streak = calculate_streak()

        achievements = [
            ("first_focus", total_sessions >= 1),
            ("novice", total_sessions >= 5),
            ("enthusiast", total_sessions >= 10),
            ("master", total_sessions >= 25),
            ("legend", total_sessions >= 50),
            ("streak_3", streak >= 3),
            ("streak_7", streak >= 7),
            ("streak_14", streak >= 14),
            ("streak_30", streak >= 30),
            ("marathon", total_focus >= 60),
            ("xp_100", total_xp >= 100),
            ("xp_500", total_xp >= 500),
            ("xp_1000", total_xp >= 1000),
        ]

        for achievement_id, condition in achievements:
            if condition:
                try:
                    db_module.callAttr("check_achievement", achievement_id)
                    unlocked.append(achievement_id)
                except:
                    pass

    except Exception as e:
        pass

    return unlocked


def check_badges():
    """Check and unlock badges based on special accomplishments."""
    from com.chaquo.python import Python

    unlocked = []

    try:
        db_module = Python.getInstance().getModule("database")

        try:
            tracker = Python.getInstance().getModule("tracker")
            productivity = tracker.callAttr("calculate_productivity_score").toInt()
        except:
            productivity = 0

        blocked_today = db_module.callAttr("get_blocked_count_today").toInt()
        sessions_today = db_module.callAttr("get_today_sessions_count").toInt()
        xp_today = db_module.callAttr("get_xp_today").toInt()

        badges = [
            ("productivity_king", productivity >= 90),
            ("distraction_free", blocked_today == 0 and sessions_today > 0),
            ("quick_starter", sessions_today >= 3),
            ("xp_hunter", xp_today >= 500),
        ]

        for badge_id, condition in badges:
            if condition:
                unlocked.append(badge_id)

    except:
        pass

    return unlocked


def get_level_progress(total_xp):
    """Get progress towards next level as a percentage."""
    current_level = calculate_level(total_xp)
    next_level = current_level + 1

    xp_current_level = get_xp_for_level(current_level)
    xp_next_level = get_xp_for_level(next_level)

    xp_in_level = total_xp - xp_current_level
    xp_needed = xp_next_level - xp_current_level

    if xp_needed == 0:
        return 100

    return int((xp_in_level / xp_needed) * 100)


def get_reward_tier(total_xp):
    """Get reward tier based on total XP."""
    if total_xp >= 2000:
        return "legend"
    elif total_xp >= 1000:
        return "master"
    elif total_xp >= 500:
        return "expert"
    elif total_xp >= 200:
        return "intermediate"
    elif total_xp >= 50:
        return "beginner"
    else:
        return "novice"


def calculate_daily_bonus(base_xp, streak):
    """Calculate daily streak bonus for XP."""
    if streak >= 30:
        return int(base_xp * 0.5)
    elif streak >= 14:
        return int(base_xp * 0.3)
    elif streak >= 7:
        return int(base_xp * 0.2)
    elif streak >= 3:
        return int(base_xp * 0.1)
    return 0


def get_milestone_rewards(total_xp):
    """Get list of milestone rewards earned."""
    milestones = [
        (100, "First 100 XP"),
        (250, "Rising Star"),
        (500, "XP Hunter"),
        (1000, "Focus Master"),
        (2000, "Productivity Legend"),
        (5000, "Focus God"),
    ]

    earned = []
    for xp, reward in milestones:
        if total_xp >= xp:
            earned.append(reward)

    return earned


def get_next_milestone(total_xp):
    """Get next milestone to achieve."""
    milestones = [
        (100, "First 100 XP"),
        (250, "Rising Star"),
        (500, "XP Hunter"),
        (1000, "Focus Master"),
        (2000, "Productivity Legend"),
        (5000, "Focus God"),
    ]

    for xp, reward in milestones:
        if total_xp < xp:
            remaining = xp - total_xp
            return {"xp": xp, "reward": reward, "remaining": remaining}

    return {"xp": 10000, "reward": "Ultimate Focus", "remaining": 10000 - total_xp}


def format_level_display(level):
    """Get formatted level title."""
    titles = {
        1: "Novice",
        2: "Learner",
        3: "Practitioner",
        4: "Expert",
        5: "Master",
        6: "Champion",
        7: "Legend",
        8: "Mythical",
        9: "Divine",
        10: "Ultimate"
    }
    return titles.get(min(level, 10), f"Level {level}")
