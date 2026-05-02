"""
FocusGuard Timer Module
Handles Pomodoro timer logic with real-time countdown and session management.
"""

import time
from datetime import datetime, timedelta

class FocusTimer:
    """Real-time Pomodoro timer with pause/resume functionality."""

    def __init__(self, focus_duration_minutes=25, break_duration_minutes=5):
        self.focus_duration = focus_duration_minutes * 60
        self.break_duration = break_duration_minutes * 60
        self.remaining_time = self.focus_duration
        self.is_focus_session = True
        self.is_running = False
        self.is_paused = False
        self.start_time = None
        self.session_start_time = None

    def start_session(self, is_focus=True):
        """Start a new session."""
        self.is_focus_session = is_focus
        self.remaining_time = self.focus_duration if is_focus else self.break_duration
        self.is_running = True
        self.is_paused = False
        self.start_time = time.time()
        self.session_start_time = datetime.now()

    def pause(self):
        """Pause the timer."""
        if self.is_running and not self.is_paused:
            elapsed = time.time() - self.start_time
            self.remaining_time -= int(elapsed)
            self.is_paused = True

    def resume(self):
        """Resume the paused timer."""
        if self.is_paused:
            self.start_time = time.time()
            self.is_paused = False

    def stop(self):
        """Stop the timer."""
        self.is_running = False
        self.is_paused = False

    def get_remaining_seconds(self):
        """Get remaining time in seconds."""
        if not self.is_running or self.is_paused:
            return max(0, self.remaining_time)

        elapsed = time.time() - self.start_time
        return max(0, int(self.remaining_time - elapsed))

    def get_remaining_formatted(self):
        """Get remaining time as formatted string (MM:SS or HH:MM:SS)."""
        remaining = self.get_remaining_seconds()

        hours = remaining // 3600
        minutes = (remaining % 3600) // 60
        seconds = remaining % 60

        if hours > 0:
            return f"{hours:02d}:{minutes:02d}:{seconds:02d}"
        return f"{minutes:02d}:{seconds:02d}"

    def get_progress_percent(self):
        """Get session progress as percentage."""
        total = self.focus_duration if self.is_focus_session else self.break_duration
        remaining = self.get_remaining_seconds()
        return int(((total - remaining) / total) * 100) if total > 0 else 0

    def is_complete(self):
        """Check if session is complete."""
        return self.get_remaining_seconds() == 0

    def get_session_type(self):
        """Get current session type."""
        return "focus" if self.is_focus_session else "break"

    def get_elapsed_seconds(self):
        """Get elapsed time in seconds."""
        if not self.is_running or self.session_start_time is None:
            return 0

        if self.is_paused:
            return self.focus_duration - self.remaining_time

        elapsed = time.time() - self.start_time
        if self.is_focus_session:
            return int(elapsed)
        return int((self.break_duration - self.remaining_time) + elapsed)


def calculate_xp_for_session(duration_seconds, completed=True):
    """Calculate XP earned for a session."""
    duration_minutes = duration_seconds / 60

    base_xp = int(duration_minutes * 2)

    if completed:
        base_xp += 10

    if duration_minutes >= 60:
        base_xp += 20

    time_of_day = datetime.now().hour
    if time_of_day < 8 or time_of_day > 22:
        base_xp += 5

    return max(base_xp, int(duration_minutes))


def get_session_multiplier(consecutive_sessions):
    """Get XP multiplier based on consecutive sessions."""
    if consecutive_sessions >= 5:
        return 2.0
    elif consecutive_sessions >= 3:
        return 1.5
    elif consecutive_sessions >= 2:
        return 1.25
    return 1.0


def create_timer(focus_minutes=25, break_minutes=5):
    """Create a new timer instance."""
    return FocusTimer(focus_minutes, break_minutes)


def get_current_timestamp():
    """Get current timestamp in milliseconds."""
    return int(time.time() * 1000)


def get_session_end_time(duration_minutes):
    """Get the expected end time for a session."""
    return datetime.now() + timedelta(minutes=duration_minutes)
