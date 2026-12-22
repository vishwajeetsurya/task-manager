package com.example.alarm

import com.example.data.local.entity.HabitEntity
import com.example.data.local.entity.RecurrenceRuleEntity
import com.example.data.local.entity.TaskEntity
import com.example.data.model.HabitFrequency
import com.example.data.model.RecurrenceFrequency
import com.example.data.model.ReminderMode
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit

/**
 * Pure JVM math & validation helpers for alarms, snoozes, custom goal horizons,
 * and mandatory user display names.
 */
object AlarmMath {
    const val MIN_GOAL_HORIZON_DAYS = 1
    const val MAX_GOAL_HORIZON_DAYS = 1825
    const val DEFAULT_SNOOZE_MINUTES = 5
    const val EXTENDED_SNOOZE_MINUTES = 10
    const val MAX_LOOKAHEAD_DAYS = 370L

    /**
     * Computes the next trigger timestamp (epoch millis) for [task] strictly after [now].
     * Returns null when the task is archived, has reminders OFF, lacks a time,
     * is a completed one-time task, or has no future scheduled occurrence.
     */
    fun computeNextTaskTriggerEpochMs(
        task: TaskEntity,
        recurrenceRule: RecurrenceRuleEntity?,
        now: ZonedDateTime = ZonedDateTime.now(),
        zone: ZoneId = now.zone
    ): Long? {
        if (task.isArchived) return null
        if (task.reminderMode == ReminderMode.OFF) return null
        val triggerTime = task.dueTime ?: return null

        val localNow = now.withZoneSameInstant(zone)
        if (recurrenceRule == null) {
            if (task.isCompleted) return null
            val targetDate = task.dueDate ?: localNow.toLocalDate()
            val candidate = ZonedDateTime.of(targetDate, triggerTime, zone)
            return if (candidate.isAfter(localNow)) candidate.toInstant().toEpochMilli() else null
        }

        val startDate = if (recurrenceRule.startDate.isAfter(localNow.toLocalDate())) {
            recurrenceRule.startDate
        } else {
            localNow.toLocalDate()
        }

        var dayOffset = 0L
        while (dayOffset <= MAX_LOOKAHEAD_DAYS) {
            val date = startDate.plusDays(dayOffset)
            if (recurrenceRule.endDate != null && date.isAfter(recurrenceRule.endDate)) {
                return null
            }
            if (isDateMatchingRecurrence(recurrenceRule, date)) {
                val candidate = ZonedDateTime.of(date, triggerTime, zone)
                if (candidate.isAfter(localNow)) {
                    return candidate.toInstant().toEpochMilli()
                }
            }
            dayOffset++
        }
        return null
    }

    /**
     * Computes the next trigger timestamp (epoch millis) for [habit] strictly after [now].
     * Returns null when the habit is archived, has reminders OFF, or lacks a reminderTime.
     */
    fun computeNextHabitTriggerEpochMs(
        habit: HabitEntity,
        now: ZonedDateTime = ZonedDateTime.now(),
        zone: ZoneId = now.zone
    ): Long? {
        if (habit.isArchived) return null
        if (habit.reminderMode == ReminderMode.OFF) return null
        val triggerTime = habit.reminderTime ?: return null

        val localNow = now.withZoneSameInstant(zone)
        var dayOffset = 0L
        while (dayOffset <= 8L) {
            val date = localNow.toLocalDate().plusDays(dayOffset)
            val scheduled = when (habit.frequency) {
                HabitFrequency.DAILY -> true
                HabitFrequency.WEEKLY -> {
                    val mask = if (habit.daysOfWeekMask == 0) 127 else habit.daysOfWeekMask
                    (mask and (1 shl (date.dayOfWeek.value - 1))) != 0
                }
            }
            if (scheduled) {
                val candidate = ZonedDateTime.of(date, triggerTime, zone)
                if (candidate.isAfter(localNow)) {
                    return candidate.toInstant().toEpochMilli()
                }
            }
            dayOffset++
        }
        return null
    }

    fun computeSnoozeTriggerEpochMs(
        nowEpochMs: Long = Instant.now().toEpochMilli(),
        snoozeMinutes: Int = DEFAULT_SNOOZE_MINUTES
    ): Long {
        val safeMinutes = snoozeMinutes.coerceIn(1, 60)
        return nowEpochMs + safeMinutes * 60_000L
    }

    private fun isDateMatchingRecurrence(rule: RecurrenceRuleEntity, date: LocalDate): Boolean {
        if (date.isBefore(rule.startDate)) return false
        val step = rule.interval.coerceAtLeast(1)
        return when (rule.frequency) {
            RecurrenceFrequency.DAILY -> ChronoUnit.DAYS.between(rule.startDate, date) % step == 0L
            RecurrenceFrequency.WEEKLY -> {
                val weeksBetween = ChronoUnit.WEEKS.between(rule.startDate, date)
                date.dayOfWeek == rule.startDate.dayOfWeek && weeksBetween % step == 0L
            }
            RecurrenceFrequency.MONTHLY -> {
                val monthsBetween = ChronoUnit.MONTHS.between(rule.startDate, date)
                date.dayOfMonth == rule.startDate.dayOfMonth && monthsBetween % step == 0L
            }
            RecurrenceFrequency.CUSTOM_DAYS -> {
                val mask = if (rule.daysOfWeekMask == 0) 127 else rule.daysOfWeekMask
                (mask and (1 shl (date.dayOfWeek.value - 1))) != 0
            }
        }
    }

    /** Validates custom goal horizon days within [MIN_GOAL_HORIZON_DAYS]..[MAX_GOAL_HORIZON_DAYS]. */
    fun isValidGoalHorizonDays(days: Int?): Boolean =
        days != null && days in MIN_GOAL_HORIZON_DAYS..MAX_GOAL_HORIZON_DAYS

    fun syncTargetDateFromDays(baseDate: LocalDate, days: Int): LocalDate =
        baseDate.plusDays(days.coerceIn(MIN_GOAL_HORIZON_DAYS, MAX_GOAL_HORIZON_DAYS).toLong())

    fun syncDaysFromTargetDate(baseDate: LocalDate, targetDate: LocalDate): Int =
        ChronoUnit.DAYS.between(baseDate, targetDate).toInt()
            .coerceIn(MIN_GOAL_HORIZON_DAYS, MAX_GOAL_HORIZON_DAYS)

    /** Returns trimmed non-empty display name validity (compulsory setup & Settings edit). */
    fun isValidDisplayName(raw: String): Boolean = raw.trim().isNotEmpty()

    /** Computes elapsed fraction (0f..1f) between [startDate] and [targetDate] relative to [today]. */
    fun computeGoalTimeElapsedFraction(
        startDate: LocalDate,
        targetDate: LocalDate,
        today: LocalDate
    ): Float {
        val totalDays = ChronoUnit.DAYS.between(startDate, targetDate).coerceAtLeast(1L)
        val elapsedDays = ChronoUnit.DAYS.between(startDate, today).coerceIn(0L, totalDays)
        return elapsedDays.toFloat() / totalDays.toFloat()
    }

    fun nextReminderDisplayTime(time: LocalTime, now: ZonedDateTime = ZonedDateTime.now()): ZonedDateTime {
        val candidate = now.with(time).withSecond(0).withNano(0)
        return if (candidate.isAfter(now)) candidate else candidate.plusDays(1)
    }
}
