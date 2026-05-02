"""
FocusGuard Database Module
Handles all SQLite database operations for focus sessions, XP, streaks, and app usage.
"""

import sqlite3
import os
from datetime import datetime, timedelta

DB_PATH = None

def get_db_path():
    """Get the database path - initialized from Android context."""
    global DB_PATH
    if DB_PATH is None:
        from com.chaquo.python import Python
        python = Python.getInstance()
        context = python.getApplicationContext()
        DB_PATH = os.path.join(context.getFilesDir().getPath(), "focusguard.db")
    return DB_PATH

def get_connection():
    """Get a database connection."""
    conn = sqlite3.connect(get_db_path())
    conn.row_factory = sqlite3.Row
    return conn

def initialize_database():
    """Initialize the database with all required tables."""
    conn = get_connection()
    cursor = conn.cursor()

    cursor.execute('''
        CREATE TABLE IF NOT EXISTS focus_sessions (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            date TEXT NOT NULL,
            duration_minutes INTEGER NOT NULL,
            xp_earned INTEGER NOT NULL,
            completed INTEGER DEFAULT 1,
            created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
        )
    ''')

    cursor.execute('''
        CREATE TABLE IF NOT EXISTS app_usage (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            package_name TEXT NOT NULL,
            timestamp INTEGER NOT NULL,
            duration_seconds INTEGER DEFAULT 0,
            is_blocked_app INTEGER DEFAULT 0,
            date TEXT NOT NULL,
            created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
        )
    ''')

    cursor.execute('''
        CREATE TABLE IF NOT EXISTS blocked_apps (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            package_name TEXT NOT NULL,
            app_name TEXT,
            blocked_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
            date TEXT NOT NULL,
            session_id INTEGER
        )
    ''')

    cursor.execute('''
        CREATE TABLE IF NOT EXISTS user_stats (
            id INTEGER PRIMARY KEY,
            total_xp INTEGER DEFAULT 0,
            total_focus_minutes INTEGER DEFAULT 0,
            total_sessions INTEGER DEFAULT 0,
            current_streak INTEGER DEFAULT 0,
            best_streak INTEGER DEFAULT 0,
            last_session_date TEXT,
            created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
            updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
        )
    ''')

    cursor.execute('''
        CREATE TABLE IF NOT EXISTS achievements (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            achievement_id TEXT UNIQUE NOT NULL,
            unlocked INTEGER DEFAULT 0,
            unlocked_at TIMESTAMP
        )
    ''')

    cursor.execute('''
        CREATE TABLE IF NOT EXISTS badges (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            badge_id TEXT UNIQUE NOT NULL,
            unlocked INTEGER DEFAULT 0,
            unlocked_at TIMESTAMP
        )
    ''')

    cursor.execute('''
        CREATE TABLE IF NOT EXISTS settings (
            key TEXT PRIMARY KEY,
            value TEXT
        )
    ''')

    cursor.execute('''
        INSERT OR IGNORE INTO user_stats (id, total_xp, total_focus_minutes, total_sessions, current_streak, best_streak)
        VALUES (1, 0, 0, 0, 0, 0)
    ''')

    conn.commit()
    conn.close()

def save_focus_session(duration_minutes, xp_earned):
    """Save a completed focus session."""
    conn = get_connection()
    cursor = conn.cursor()

    today = datetime.now().strftime("%Y-%m-%d")

    cursor.execute('''
        INSERT INTO focus_sessions (date, duration_minutes, xp_earned, completed)
        VALUES (?, ?, ?, 1)
    ''', (today, int(duration_minutes), int(xp_earned)))

    session_id = cursor.lastrowid

    cursor.execute('''
        UPDATE user_stats SET
            total_xp = total_xp + ?,
            total_focus_minutes = total_focus_minutes + ?,
            total_sessions = total_sessions + 1,
            last_session_date = ?,
            updated_at = CURRENT_TIMESTAMP
        WHERE id = 1
    ''', (int(xp_earned), int(duration_minutes), today))

    update_streak()

    conn.commit()
    conn.close()

    return session_id

def update_streak():
    """Update the current streak based on session history."""
    conn = get_connection()
    cursor = conn.cursor()

    today = datetime.now().strftime("%Y-%m-%d")
    yesterday = (datetime.now() - timedelta(days=1)).strftime("%Y-%m-%d")

    cursor.execute('''
        SELECT last_session_date, current_streak FROM user_stats WHERE id = 1
    ''')
    row = cursor.fetchone()

    if row:
        last_date = row[0]
        current_streak = row[1] or 0

        if last_date == today:
            pass
        elif last_date == yesterday:
            current_streak += 1
            cursor.execute('''
                UPDATE user_stats SET current_streak = ? WHERE id = 1
            ''', (current_streak,))
        elif last_date and last_date < yesterday:
            current_streak = 1
            cursor.execute('''
                UPDATE user_stats SET current_streak = ? WHERE id = 1
            ''', (current_streak,))
        else:
            current_streak = 1
            cursor.execute('''
                UPDATE user_stats SET current_streak = ? WHERE id = 1
            ''', (current_streak,))

        cursor.execute('''
            UPDATE user_stats SET best_streak = MAX(best_streak, current_streak) WHERE id = 1
        ''')

    conn.commit()
    conn.close()

def calculate_streak():
    """Calculate and return the current streak."""
    conn = get_connection()
    cursor = conn.cursor()

    cursor.execute('SELECT current_streak FROM user_stats WHERE id = 1')
    row = cursor.fetchone()

    conn.close()

    return row[0] if row else 0

def get_total_xp():
    """Get total XP earned."""
    conn = get_connection()
    cursor = conn.cursor()

    cursor.execute('SELECT total_xp FROM user_stats WHERE id = 1')
    row = cursor.fetchone()

    conn.close()

    return row[0] if row else 0

def get_today_focus_minutes():
    """Get total focus minutes for today."""
    conn = get_connection()
    cursor = conn.cursor()

    today = datetime.now().strftime("%Y-%m-%d")

    cursor.execute('''
        SELECT COALESCE(SUM(duration_minutes), 0) FROM focus_sessions
        WHERE date = ?
    ''', (today,))

    row = cursor.fetchone()
    conn.close()

    return row[0] if row else 0

def get_today_sessions_count():
    """Get number of sessions completed today."""
    conn = get_connection()
    cursor = conn.cursor()

    today = datetime.now().strftime("%Y-%m-%d")

    cursor.execute('''
        SELECT COUNT(*) FROM focus_sessions WHERE date = ? AND completed = 1
    ''', (today,))

    row = cursor.fetchone()
    conn.close()

    return row[0] if row else 0

def get_total_sessions():
    """Get total number of sessions completed."""
    conn = get_connection()
    cursor = conn.cursor()

    cursor.execute('SELECT total_sessions FROM user_stats WHERE id = 1')
    row = cursor.fetchone()

    conn.close()

    return row[0] if row else 0

def get_total_focus_minutes():
    """Get total focus minutes across all sessions."""
    conn = get_connection()
    cursor = conn.cursor()

    cursor.execute('SELECT total_focus_minutes FROM user_stats WHERE id = 1')
    row = cursor.fetchone()

    conn.close()

    return row[0] if row else 0

def get_weekly_focus_data():
    """Get focus minutes for the last 7 days."""
    conn = get_connection()
    cursor = conn.cursor()

    today = datetime.now()
    data = [0.0] * 7

    for i in range(7):
        date = (today - timedelta(days=6-i)).strftime("%Y-%m-%d")
        day_index = i

        cursor.execute('''
            SELECT COALESCE(SUM(duration_minutes), 0) FROM focus_sessions
            WHERE date = ?
        ''', (date,))

        row = cursor.fetchone()
        if row:
            data[day_index] = float(row[0])

    conn.close()

    from com.chaquo.python import Python
    list_module = Python.getInstance().getModule("builtins")
    return list_module.list(data)

def log_app_usage(package_name, timestamp):
    """Log app usage event."""
    conn = get_connection()
    cursor = conn.cursor()

    date = datetime.fromtimestamp(timestamp / 1000).strftime("%Y-%m-%d")

    cursor.execute('''
        INSERT INTO app_usage (package_name, timestamp, date)
        VALUES (?, ?, ?)
    ''', (package_name, int(timestamp), date))

    conn.commit()
    conn.close()

def log_blocked_app(package_name, session_id=None):
    """Log a blocked app attempt."""
    conn = get_connection()
    cursor = conn.cursor()

    today = datetime.now().strftime("%Y-%m-%d")

    app_name = package_name.split('.')[-1]

    cursor.execute('''
        INSERT INTO blocked_apps (package_name, app_name, date, session_id)
        VALUES (?, ?, ?, ?)
    ''', (package_name, app_name, today, session_id))

    cursor.execute('''
        UPDATE user_stats SET total_sessions = total_sessions
        WHERE id = 1
    ''')

    conn.commit()
    conn.close()

def get_blocked_count_today():
    """Get number of apps blocked today."""
    conn = get_connection()
    cursor = conn.cursor()

    today = datetime.now().strftime("%Y-%m-%d")

    cursor.execute('''
        SELECT COUNT(*) FROM blocked_apps WHERE date = ?
    ''', (today,))

    row = cursor.fetchone()
    conn.close()

    return row[0] if row else 0

def get_daily_time_distribution():
    """Get time distribution for today (focus, distraction, break, other)."""
    conn = get_connection()
    cursor = conn.cursor()

    today = datetime.now().strftime("%Y-%m-%d")

    cursor.execute('''
        SELECT COALESCE(SUM(duration_minutes), 0) FROM focus_sessions
        WHERE date = ?
    ''', (today,))
    focus_time = cursor.fetchone()[0] if cursor.fetchone() else 0

    cursor.execute('''
        SELECT COALESCE(SUM(duration_seconds), 0) / 60 FROM app_usage
        WHERE date = ? AND is_blocked_app = 1
    ''', (today,))
    distraction_time = cursor.fetchone()[0] if cursor.fetchone() else 0

    break_time = focus_time * 0.2

    other_time = max(0, 1440 - focus_time - distraction_time - break_time)

    conn.close()

    from com.chaquo.python import Python
    list_module = Python.getInstance().getModule("builtins")
    return list_module.list([float(focus_time), float(distraction_time), float(break_time), float(other_time)])

def get_xp_today():
    """Get XP earned today."""
    conn = get_connection()
    cursor = conn.cursor()

    today = datetime.now().strftime("%Y-%m-%d")

    cursor.execute('''
        SELECT COALESCE(SUM(xp_earned), 0) FROM focus_sessions WHERE date = ?
    ''', (today,))

    row = cursor.fetchone()
    conn.close()

    return row[0] if row else 0

def check_achievement(achievement_id):
    """Check if an achievement is unlocked."""
    conn = get_connection()
    cursor = conn.cursor()

    cursor.execute('''
        SELECT unlocked FROM achievements WHERE achievement_id = ?
    ''', (achievement_id,))

    row = cursor.fetchone()
    conn.close()

    return row[0] == 1 if row else False

def check_badge(badge_id):
    """Check if a badge is unlocked."""
    conn = get_connection()
    cursor = conn.cursor()

    cursor.execute('''
        SELECT unlocked FROM badges WHERE badge_id = ?
    ''', (badge_id,))

    row = cursor.fetchone()
    conn.close()

    return row[0] == 1 if row else False

def save_session_duration(minutes):
    """Save session duration for tracking."""
    pass

def update_settings(user_name, focus_duration, break_duration):
    """Update user settings."""
    conn = get_connection()
    cursor = conn.cursor()

    cursor.execute('''
        INSERT OR REPLACE INTO settings (key, value) VALUES (?, ?)
    ''', ('user_name', user_name))

    cursor.execute('''
        INSERT OR REPLACE INTO settings (key, value) VALUES (?, ?)
    ''', ('focus_duration', str(focus_duration)))

    cursor.execute('''
        INSERT OR REPLACE INTO settings (key, value) VALUES (?, ?)
    ''', ('break_duration', str(break_duration)))

    conn.commit()
    conn.close()

def get_settings():
    """Get user settings."""
    conn = get_connection()
    cursor = conn.cursor()

    cursor.execute('SELECT key, value FROM settings')
    rows = cursor.fetchall()

    settings = {}
    for row in rows:
        settings[row[0]] = row[1]

    conn.close()
    return settings

initialize_database()
