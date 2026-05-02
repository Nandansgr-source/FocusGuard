"""
FocusGuard Blocker Module
Handles app blocking logic, overlay management, and blocked app tracking.
"""

from datetime import datetime

blocked_apps_cache = set()
blocked_count_today = 0
last_blocked_app = None
block_history = []

def initialize_blocker():
    """Initialize the blocker module."""
    global blocked_apps_cache, blocked_count_today
    load_blocked_apps()
    blocked_count_today = 0

def load_blocked_apps():
    """Load blocked apps list from SharedPreferences."""
    global blocked_apps_cache

    from com.chaquo.python import Python
    python = Python.getInstance()
    context = python.getApplicationContext()

    prefs = context.getSharedPreferences("focusguard_prefs", 0)
    blocked_set = prefs.getStringSet("blocked_apps", None)

    if blocked_set:
        blocked_apps_cache = set()
        for item in blocked_set:
            blocked_apps_cache.add(str(item))
    else:
        blocked_apps_cache = {
            "com.instagram.android",
            "com.facebook.katana",
            "com.snapchat.android",
            "com.twitter.android",
            "com.zhiliaoapp.musically",
            "com.facebook.orca",
            "com.whatsapp",
            "com.google.android.youtube",
            "com.reddit.frontpage",
            "com.tiktok"
        }

    return blocked_apps_cache

def is_app_blocked(package_name):
    """Check if an app is in the blocked list."""
    if not blocked_apps_cache:
        load_blocked_apps()

    return package_name in blocked_apps_cache

def add_blocked_app(package_name):
    """Add an app to the blocked list."""
    global blocked_apps_cache
    blocked_apps_cache.add(package_name)

    from com.chaquo.python import Python
    python = Python.getInstance()
    context = python.getApplicationContext()

    prefs = context.getSharedPreferences("focusguard_prefs", 0)
    editor = prefs.edit()

    current_set = prefs.getStringSet("blocked_apps", None)
    if current_set:
        new_set = set(current_set)
        new_set.add(package_name)
    else:
        new_set = {package_name}

    editor.putStringSet("blocked_apps", new_set)
    editor.apply()

def remove_blocked_app(package_name):
    """Remove an app from the blocked list."""
    global blocked_apps_cache

    if package_name in blocked_apps_cache:
        blocked_apps_cache.remove(package_name)

    from com.chaquo.python import Python
    python = Python.getInstance()
    context = python.getApplicationContext()

    prefs = context.getSharedPreferences("focusguard_prefs", 0)
    editor = prefs.edit()

    current_set = prefs.getStringSet("blocked_apps", None)
    if current_set and package_name in current_set:
        new_set = set(current_set)
        new_set.remove(package_name)
        editor.putStringSet("blocked_apps", new_set)
        editor.apply()

def log_blocked_app(package_name):
    """Log a blocked app attempt."""
    global blocked_count_today, last_blocked_app, block_history

    blocked_count_today += 1
    last_blocked_app = package_name

    block_event = {
        "package": package_name,
        "timestamp": datetime.now().isoformat(),
        "date": datetime.now().strftime("%Y-%m-%d")
    }
    block_history.append(block_event)

    from com.chaquo.python import Python
    try:
        db_module = Python.getInstance().getModule("database")
        db_module.callAttr("log_blocked_app", package_name)
    except Exception as e:
        pass

    return blocked_count_today

def get_blocked_count_today():
    """Get number of apps blocked today."""
    global blocked_count_today

    from com.chaquo.python import Python
    try:
        db_module = Python.getInstance().getModule("database")
        db_count = db_module.callAttr("get_blocked_count_today").toInt()
        return max(blocked_count_today, db_count)
    except:
        return blocked_count_today

def get_last_blocked_app():
    """Get the last blocked app package name."""
    global last_blocked_app
    return last_blocked_app

def get_blocked_apps_list():
    """Get list of all blocked apps."""
    if not blocked_apps_cache:
        load_blocked_apps()

    from com.chaquo.python import Python
    list_module = Python.getInstance().getModule("builtins")
    return list_module.list(list(blocked_apps_cache))

def get_block_history():
    """Get history of blocked app attempts."""
    from com.chaquo.python import Python
    list_module = Python.getInstance().getModule("builtins")
    return list_module.list(block_history)

def reset_daily_count():
    """Reset the daily block count."""
    global blocked_count_today, block_history
    blocked_count_today = 0
    block_history = []

def should_show_overlay(package_name):
    """Determine if overlay should be shown for an app."""
    if not is_app_blocked(package_name):
        return False

    from com.chaquo.python import Python
    python = Python.getInstance()
    context = python.getApplicationContext()

    prefs = context.getSharedPreferences("focusguard_prefs", 0)
    overlay_enabled = prefs.getBoolean("overlay_block_enabled", True)

    return overlay_enabled

def get_app_friendly_name(package_name):
    """Get user-friendly app name from package name."""
    name_map = {
        "com.instagram.android": "Instagram",
        "com.facebook.katana": "Facebook",
        "com.snapchat.android": "Snapchat",
        "com.twitter.android": "Twitter/X",
        "com.zhiliaoapp.musically": "TikTok",
        "com.facebook.orca": "Messenger",
        "com.whatsapp": "WhatsApp",
        "com.google.android.youtube": "YouTube",
        "com.reddit.frontpage": "Reddit",
        "com.google.android.apps.maps": "Google Maps",
        "com.netflix.mediaclient": "Netflix",
        "com.spotify.music": "Spotify",
        "com.discord": "Discord",
        "com.telegram.messenger": "Telegram",
        "org.telegram.messenger": "Telegram"
    }

    return name_map.get(package_name, package_name.split(".")[-1])

def create_block_message(package_name):
    """Create a motivational block message."""
    app_name = get_app_friendly_name(package_name)

    messages = [
        f"{app_name} is blocked. Stay focused!",
        f"Resist the urge! {app_name} can wait.",
        f"You're doing great! Don't let {app_name} distract you.",
        f"Focus mode active. {app_name} is temporarily unavailable.",
        f"Stay strong! {app_name} will be there after your session."
    ]

    import random
    return random.choice(messages)

def get_blocking_stats():
    """Get statistics about app blocking."""
    from com.chaquo.python import Python

    try:
        db_module = Python.getInstance().getModule("database")

        total_blocked = db_module.callAttr("get_blocked_count_today").toInt()

        return {
            "today": total_blocked,
            "blocked_apps_count": len(blocked_apps_cache),
            "last_blocked": last_blocked_app
        }
    except:
        return {
            "today": blocked_count_today,
            "blocked_apps_count": len(blocked_apps_cache),
            "last_blocked": last_blocked_app
        }

initialize_blocker()
