package com.example.data.model

enum class TaskPriority(val weight: Int) {
    LOW(1),
    MEDIUM(2),
    HIGH(3)
}

enum class RecurrenceFrequency {
    DAILY,
    WEEKLY,
    MONTHLY,
    CUSTOM_DAYS
}

enum class TaskLogStatus {
    COMPLETED,
    SKIPPED,
    MISSED
}

enum class HabitFrequency {
    DAILY,
    WEEKLY
}

enum class GoalStatus {
    ACTIVE,
    COMPLETED,
    PAUSED,
    ARCHIVED
}

enum class FocusMode(val durationMinutes: Int) {
    QUICK_5(5),
    QUICK(10),
    POMODORO(25),
    DEEP_WORK(45),
    CUSTOM(20)
}

enum class GoalCategory {
    CAREER,
    FITNESS,
    LEARNING,
    PERSONAL
}

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}

enum class AppLanguage(val tag: String) {
    SYSTEM(""),
    ENGLISH("en"),
    MARATHI("mr")
}

enum class ReminderMode {
    OFF,
    NOTIFICATION,
    ALARM
}

