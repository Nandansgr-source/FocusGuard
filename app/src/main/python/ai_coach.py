"""
FocusGuard AI Coach Module
Generates personalized productivity insights and recommendations
based on usage history, streaks, blocked apps, and focus patterns.
"""

from datetime import datetime, timedelta
# noinspection PyUnresolvedReferences
from com.chaquo.python import Python
def generate_daily_insight():
    """
    Generate a personalized daily insight based on current data.
    Analyzes usage history, streaks, blocked apps, and focus sessions.
    """

    insights = []

    try:
        db_module = Python.getInstance().getModule("database")

        focus_minutes = db_module.callAttr("get_today_focus_minutes").toInt()
        sessions = db_module.callAttr("get_today_sessions_count").toInt()
        blocked_count = db_module.callAttr("get_blocked_count_today").toInt()
        total_xp = db_module.callAttr("get_total_xp").toInt()

        try:
            gamification = Python.getInstance().getModule("gamification")
            streak = gamification.callAttr("calculate_streak").toInt()
        except:
            streak = 0

        if sessions == 0 and focus_minutes == 0:
            return "You haven't started any focus sessions today. Start with a 25-minute session to build momentum!"

        if sessions >= 5:
            insights.append(f"Amazing! You've completed {sessions} sessions today. You're on fire!")
        elif sessions >= 3:
            insights.append(f"Great job! {sessions} sessions completed. Keep the momentum going!")
        elif sessions >= 1:
            insights.append(f"You've completed {sessions} session(s) today. Try to complete one more!")

        if focus_minutes >= 120:
            insights.append(f"Incredible {focus_minutes} minutes of focus! You're a productivity champion!")
        elif focus_minutes >= 60:
            insights.append(f"Solid {focus_minutes} minutes of focus time. Well done!")
        elif focus_minutes >= 25:
            insights.append(f"Good start with {focus_minutes} minutes. Aim for 60+ minutes tomorrow!")
        elif focus_minutes > 0:
            insights.append(f"You've focused for {focus_minutes} minutes. Try a full 25-minute session next time!")

        if streak >= 30:
            insights.append(f"🏆 {streak} day streak! You're a Focus Legend!")
        elif streak >= 14:
            insights.append(f"🔥 {streak} days in a row! Your consistency is impressive!")
        elif streak >= 7:
            insights.append(f"Great {streak}-day streak! Keep it going!")
        elif streak >= 3:
            insights.append(f"{streak} day streak! You're building a great habit!")
        elif streak == 1:
            insights.append("You've started a streak! Focus tomorrow to keep it going!")

        if blocked_count > 0:
            insights.append(f"You resisted distractions {blocked_count} times today. Stay strong!")

        if len(insights) == 0:
            return "Keep building your focus habits! Every session counts."

        return " ".join(insights)

    except Exception as e:
        return "Complete more focus sessions to get personalized insights!"


def get_personalized_advice():
    """Generate personalized advice based on usage patterns."""

    advice = []

    try:
        db_module = Python.getInstance().getModule("database")

        focus_minutes = db_module.callAttr("get_today_focus_minutes").toInt()
        sessions = db_module.callAttr("get_today_sessions_count").toInt()

        weekly_data = db_module.callAttr("get_weekly_focus_data")
        weekly_total = sum(x.toFloat() for x in weekly_data.asList()) if weekly_data else 0

        avg_daily = weekly_total / 7 if weekly_total > 0 else 0

        if focus_minutes < avg_daily * 0.5 and datetime.now().hour >= 14:
            advice.append(f"You're below your daily average ({int(avg_daily)} min). Consider a focus session this afternoon!")

        if sessions == 0 and datetime.now().hour >= 10:
            advice.append("Morning is passing without focus sessions. Start with a quick 25-minute session!")

        hour = datetime.now().hour
        if hour >= 22:
            advice.append("It's late! Consider wrapping up and preparing for a productive tomorrow.")
        elif hour <= 6:
            advice.append("Early bird! Perfect time for a focused deep work session.")
        elif 9 <= hour <= 11:
            advice.append("Peak morning hours - ideal for your most important task!")
        elif 14 <= hour <= 16:
            advice.append("Afternoon slump approaching. A focus session can help you power through!")

        if not advice:
            advice.append("Keep up the great work! Consistency is key to building lasting focus habits.")

        return " ".join(advice)

    except:
        return "Stay focused and keep building your habits!"


def analyze_weekly_performance():
    """Analyze weekly performance and provide insights."""

    try:
        db_module = Python.getInstance().getModule("database")
        weekly_data = db_module.callAttr("get_weekly_focus_data")

        if not weekly_data:
            return "Start tracking your focus sessions to see weekly insights!"

        data = [x.toFloat() for x in weekly_data.asList()]
        total = sum(data)
        avg = total / len(data) if data else 0
        best_day = max(data) if data else 0
        best_day_index = data.index(best_day) if best_day > 0 else -1

        days = ["Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday"]

        analysis = []
        analysis.append(f"This week: {int(total)} minutes of focus across {sum(1 for x in data if x > 0)} days.")

        if avg >= 60:
            analysis.append(f"Excellent! You average {int(avg)} minutes daily.")
        elif avg >= 30:
            analysis.append(f"Good progress with {int(avg)} minutes daily average.")
        else:
            analysis.append("Try to increase your daily focus time.")

        if best_day_index >= 0:
            analysis.append(f"Your best day was {days[best_day_index]} with {int(best_day)} minutes.")

        return " ".join(analysis)

    except:
        return "Complete more sessions for weekly analysis!"


def get_motivational_message():
    """Get a motivational message based on current state."""

    messages = [
        "Every minute of focus brings you closer to your goals!",
        "Champions are made in moments of focus!",
        "Stay focused, stay unstoppable!",
        "Your future self will thank you for this focus session!",
        "One session at a time, you're building greatness!",
        "Focus is the superpower of achievers!",
        "Small focused efforts compound into massive results!",
        "You've got this! Stay present and focused!"
    ]

    try:
        db_module = Python.getInstance().getModule("database")
        total_xp = db_module.callAttr("get_total_xp").toInt()

        if total_xp >= 1000:
            messages.append("You're a Focus Master! Keep crushing it!")
        elif total_xp >= 500:
            messages.append("You're becoming a focus champion!")
        elif total_xp >= 100:
            messages.append("Great progress! Keep building momentum!")
    except:
        pass

    import random
    return random.choice(messages)


def suggest_optimal_session_time():
    """Suggest the optimal time for the next focus session."""
    hour = datetime.now().hour

    if hour < 8:
        return "Early morning (6-8 AM) is perfect for deep work with minimal distractions!"
    elif hour < 12:
        return "Late morning is great! Your brain is at peak alertness."
    elif hour < 14:
        return "Consider a session after lunch. The Pomodoro technique works great post-meal!"
    elif hour < 17:
        return "Afternoon sessions help combat the post-lunch slump. Go for it!"
    else:
        return "Evening sessions are perfect for wrapping up tasks and planning tomorrow!"


def get_focus_tips():
    """Return a list of focus tips."""
    tips = [
        "Use the 25/5 rule: 25 minutes focus, 5 minutes break.",
        "Keep your phone in another room during focus sessions.",
        "Start with a clear goal for each session.",
        "Use noise-canceling headphones or white noise.",
        "Break large tasks into smaller, manageable chunks.",
        "Reward yourself after completing sessions.",
        "Track your progress to stay motivated.",
        "Practice mindfulness to improve focus over time."
    ]
    try:
        db_module = Python.getInstance().getModule("database")
        sessions = db_module.callAttr("get_today_sessions_count").toInt()

        if sessions == 0:
            return tips[0]
        elif sessions < 3:
            return tips[1]
        else:
            return tips[7]
    except:
        return tips[0]
