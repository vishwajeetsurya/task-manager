package com.example

import com.example.alarm.AlarmMath
import com.example.data.backup.BackupValidationResult
import com.example.data.backup.DailyReflectionDto
import com.example.data.backup.FocusSessionDto
import com.example.data.backup.GoalDto
import com.example.data.backup.HabitDto
import com.example.data.backup.HabitLogDto
import com.example.data.backup.MilestoneDto
import com.example.data.backup.PreferencesDto
import com.example.data.backup.RecurrenceRuleDto
import com.example.data.backup.TaskDto
import com.example.data.backup.TaskLogDto
import com.example.data.backup.UdayaBackupCodec
import com.example.data.backup.UdayaBackupPayload
import com.example.data.local.entity.HabitEntity
import com.example.data.local.entity.HabitLogEntity
import com.example.data.local.entity.HabitWithLogs
import com.example.data.local.entity.RecurrenceRuleEntity
import com.example.data.local.entity.TaskEntity
import com.example.data.local.entity.TaskLogEntity
import com.example.data.local.entity.TaskWithRecurrence
import com.example.data.model.AppLanguage
import com.example.data.model.FocusMode
import com.example.data.model.GoalStatus
import com.example.data.model.HabitFrequency
import com.example.data.model.RecurrenceFrequency
import com.example.data.model.ReminderMode
import com.example.data.model.TaskLogStatus
import com.example.data.model.TaskPriority
import com.example.data.model.ThemeMode
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.AnalyticsCalculator
import com.example.data.repository.TimeBlock
import com.example.data.repository.UdayaRepository
import com.example.ui.state.FocusTimerUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZonedDateTime

class UdayaCoreLogicTest {

    @Test
    fun recurrence_daily_weekly_monthly_and_custom_days() {
        val start = LocalDate.of(2026, 12, 1) // Tuesday

        val daily = TaskWithRecurrence(
            task = TaskEntity(id = "t1", title = "Daily", dueDate = start),
            recurrenceRule = RecurrenceRuleEntity(frequency = RecurrenceFrequency.DAILY, startDate = start)
        )
        assertFalse(UdayaRepository.isTaskScheduledOnDate(daily, start.minusDays(1)))
        assertTrue(UdayaRepository.isTaskScheduledOnDate(daily, start))
        assertTrue(UdayaRepository.isTaskScheduledOnDate(daily, start.plusDays(10)))

        val weekly = TaskWithRecurrence(
            task = TaskEntity(id = "t2", title = "Weekly", dueDate = start),
            recurrenceRule = RecurrenceRuleEntity(
                frequency = RecurrenceFrequency.WEEKLY,
                startDate = start,
                daysOfWeekMask = UdayaRepository.dayOfWeekMask(setOf(DayOfWeek.TUESDAY))
            )
        )
        assertTrue(UdayaRepository.isTaskScheduledOnDate(weekly, start))
        assertFalse(UdayaRepository.isTaskScheduledOnDate(weekly, start.plusDays(1)))
        assertTrue(UdayaRepository.isTaskScheduledOnDate(weekly, start.plusWeeks(2)))

        val monthly = TaskWithRecurrence(
            task = TaskEntity(id = "t3", title = "Monthly", dueDate = start),
            recurrenceRule = RecurrenceRuleEntity(frequency = RecurrenceFrequency.MONTHLY, startDate = start)
        )
        assertTrue(UdayaRepository.isTaskScheduledOnDate(monthly, LocalDate.of(2027, 1, 1)))
        assertFalse(UdayaRepository.isTaskScheduledOnDate(monthly, LocalDate.of(2027, 1, 2)))

        val custom = TaskWithRecurrence(
            task = TaskEntity(id = "t4", title = "Custom", dueDate = start),
            recurrenceRule = RecurrenceRuleEntity(
                frequency = RecurrenceFrequency.CUSTOM_DAYS,
                startDate = start,
                daysOfWeekMask = UdayaRepository.dayOfWeekMask(setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY))
            )
        )
        assertFalse(UdayaRepository.isTaskScheduledOnDate(custom, LocalDate.of(2026, 12, 1))) // Tue
        assertTrue(UdayaRepository.isTaskScheduledOnDate(custom, LocalDate.of(2026, 12, 2))) // Wed

        // Archived tasks are never scheduled
        val archived = daily.copy(task = daily.task.copy(isArchived = true))
        assertFalse(UdayaRepository.isTaskScheduledOnDate(archived, start))
    }

    @Test
    fun scheduled_day_streak_ignores_unscheduled_days_and_supports_grace_today() {
        val wed = LocalDate.of(2026, 12, 2) // Wednesday
        val mon = LocalDate.of(2026, 11, 30) // Monday
        val friPrev = LocalDate.of(2026, 11, 27) // Friday
        val habit = HabitEntity(
            id = "h1",
            title = "Strength",
            frequency = HabitFrequency.WEEKLY,
            daysOfWeekMask = UdayaRepository.dayOfWeekMask(setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY))
        )
        val logs = listOf(
            HabitLogEntity(habitId = "h1", date = friPrev, completedCount = 1, isCompleted = true),
            HabitLogEntity(habitId = "h1", date = mon, completedCount = 1, isCompleted = true),
            HabitLogEntity(habitId = "h1", date = wed, completedCount = 1, isCompleted = true)
        )
        // Tue/Thu/Sat/Sun are unscheduled so streak stays 3 even on Thursday before Friday is logged
        assertEquals(3, UdayaRepository.computeHabitStreak(logs, LocalDate.of(2026, 12, 3), habit))
        // Friday grace: today (Fri) not done yet, streak from Wed/Mon/FriPrev is still 3
        assertEquals(3, UdayaRepository.computeHabitStreak(logs, LocalDate.of(2026, 12, 4), habit))
        // Missing Friday breaks the streak on Monday
        assertEquals(0, UdayaRepository.computeHabitStreak(logs, LocalDate.of(2026, 12, 7), habit))
    }

    @Test
    fun monthly_consistency_counts_only_scheduled_days() {
        val mon = LocalDate.of(2026, 12, 7)
        val habit = HabitEntity(
            id = "h2",
            title = "MonOnly",
            frequency = HabitFrequency.WEEKLY,
            daysOfWeekMask = UdayaRepository.dayOfWeekMask(setOf(DayOfWeek.MONDAY))
        )
        // In Dec 1..14, Mondays are Dec 7 and Dec 14 (2 scheduled days).
        val logs = listOf(
            HabitLogEntity(habitId = "h2", date = mon, completedCount = 1, isCompleted = true)
        )
        assertEquals(
            50,
            UdayaRepository.computeHabitMonthlyConsistency(habit, logs, YearMonth.of(2026, 12), LocalDate.of(2026, 12, 14))
        )
    }

    @Test
    fun time_block_and_quiet_hours_overnight_boundaries() {
        assertEquals(TimeBlock.ANYTIME, UdayaRepository.timeBlockFor(null))
        assertEquals(TimeBlock.MORNING, UdayaRepository.timeBlockFor(LocalTime.of(0, 0)))
        assertEquals(TimeBlock.MORNING, UdayaRepository.timeBlockFor(LocalTime.of(11, 59)))
        assertEquals(TimeBlock.AFTERNOON, UdayaRepository.timeBlockFor(LocalTime.of(12, 0)))
        assertEquals(TimeBlock.AFTERNOON, UdayaRepository.timeBlockFor(LocalTime.of(16, 59)))
        assertEquals(TimeBlock.EVENING, UdayaRepository.timeBlockFor(LocalTime.of(17, 0)))
        assertEquals(TimeBlock.EVENING, UdayaRepository.timeBlockFor(LocalTime.of(23, 59)))

        // Overnight quiet window 22:00 (1320) -> 07:00 (420)
        assertTrue(UserPreferencesRepository.isWithinQuietHours(22 * 60, 22 * 60, 7 * 60))
        assertTrue(UserPreferencesRepository.isWithinQuietHours(2 * 60 + 30, 22 * 60, 7 * 60))
        assertTrue(UserPreferencesRepository.isWithinQuietHours(6 * 60 + 59, 22 * 60, 7 * 60))
        assertFalse(UserPreferencesRepository.isWithinQuietHours(7 * 60, 22 * 60, 7 * 60))
        assertFalse(UserPreferencesRepository.isWithinQuietHours(14 * 60, 22 * 60, 7 * 60))
        assertFalse(UserPreferencesRepository.isWithinQuietHours(21 * 60 + 59, 22 * 60, 7 * 60))

        // Daytime window 13:00 -> 15:00
        assertTrue(UserPreferencesRepository.isWithinQuietHours(13 * 60, 13 * 60, 15 * 60))
        assertFalse(UserPreferencesRepository.isWithinQuietHours(15 * 60, 13 * 60, 15 * 60))
        // Equal start and end means inactive window
        assertFalse(UserPreferencesRepository.isWithinQuietHours(12 * 60, 12 * 60, 12 * 60))
    }

    @Test
    fun focus_timer_elapsed_and_remaining_math() {
        val state = FocusTimerUiState(
            mode = FocusMode.QUICK_5,
            targetSeconds = 300,
            accumulatedElapsedMs = 45_000L,
            runStartElapsedMs = 10_000L,
            isRunning = true
        )
        assertEquals(65, state.currentElapsedSeconds(nowElapsedMs = 30_000L))
        assertEquals(235, state.remainingSeconds(nowElapsedMs = 30_000L))
        // Clamped cleanly past target duration
        assertEquals(300, state.currentElapsedSeconds(nowElapsedMs = 900_000L))
        assertEquals(0, state.remainingSeconds(nowElapsedMs = 900_000L))
        // Paused state ignores clock movement
        val paused = state.copy(isRunning = false, runStartElapsedMs = null)
        assertEquals(45, paused.currentElapsedSeconds(nowElapsedMs = 900_000L))
    }

    @Test
    fun goal_progress_combines_milestones_and_linked_tasks() {
        assertEquals(
            0.5f,
            AnalyticsCalculator.computeGoalProgress(
                milestonesDone = 1,
                milestonesTotal = 2,
                linkedTasksDone = 1,
                linkedTasksTotal = 2,
                status = GoalStatus.ACTIVE
            ),
            0.0001f
        )
        assertEquals(
            1f,
            AnalyticsCalculator.computeGoalProgress(
                milestonesDone = 0,
                milestonesTotal = 0,
                linkedTasksDone = 0,
                linkedTasksTotal = 0,
                status = GoalStatus.COMPLETED
            ),
            0.0001f
        )
        assertEquals(
            0f,
            AnalyticsCalculator.computeGoalProgress(
                milestonesDone = 0,
                milestonesTotal = 0,
                linkedTasksDone = 0,
                linkedTasksTotal = 0,
                status = GoalStatus.ACTIVE
            ),
            0.0001f
        )
    }

    @Test
    fun analytics_strictly_excludes_unscheduled_and_archived_tasks() {
        val today = LocalDate.of(2026, 12, 22)
        val scheduledDone = TaskWithRecurrence(
            task = TaskEntity(id = "s1", title = "Due today done", dueDate = today, isCompleted = true)
        )
        val scheduledPending = TaskWithRecurrence(
            task = TaskEntity(id = "s2", title = "Due today pending", dueDate = today, isCompleted = false)
        )
        val unscheduledDone = TaskWithRecurrence(
            task = TaskEntity(id = "u1", title = "Tomorrow done", dueDate = today.plusDays(1), isCompleted = true)
        )
        val archivedPending = TaskWithRecurrence(
            task = TaskEntity(id = "a1", title = "Archived", dueDate = today, isArchived = true)
        )
        val day = AnalyticsCalculator.computeDayPoint(
            date = today,
            activeTasks = listOf(scheduledDone, scheduledPending, unscheduledDone, archivedPending),
            taskLogs = emptyList(),
            activeHabits = emptyList<HabitWithLogs>(),
            focusSessions = emptyList()
        )
        assertEquals(2, day.scheduledCount)
        assertEquals(1, day.completedCount)
        assertEquals(0.5f, day.completionRate, 0.0001f)
    }

    @Test
    fun offline_routine_suggestions_trigger_after_3_skips_and_respect_dismiss() {
        val today = LocalDate.of(2026, 12, 22)
        val task = TaskWithRecurrence(
            task = TaskEntity(id = "r1", title = "Read", dueTime = LocalTime.of(8, 0), estimatedMinutes = 30)
        )
        val logs = (1..3).map { i ->
            TaskLogEntity(
                taskId = "r1",
                occurrenceDate = today.minusDays(i.toLong()),
                status = TaskLogStatus.SKIPPED,
                completedAt = Instant.now()
            )
        }
        val detected = UdayaRepository.detectRoutineSuggestions(listOf(task), logs, emptySet(), today)
        assertEquals(1, detected.size)
        assertEquals(15, detected.first().suggestedMinutes)
        assertEquals(TimeBlock.AFTERNOON, detected.first().suggestedNextSlot)

        val dismissed = UdayaRepository.detectRoutineSuggestions(
            listOf(task),
            logs,
            setOf(detected.first().key),
            today
        )
        assertTrue(dismissed.isEmpty())
    }

    @Test
    fun json_backup_round_trip_and_schema_validation() {
        val nowMs = 1_766_000_000_000L
        val original = UdayaBackupPayload(
            schemaVersion = UdayaBackupPayload.CURRENT_SCHEMA_VERSION,
            exportedAtEpochMs = nowMs,
            recurrenceRules = listOf(
                RecurrenceRuleDto("rule-1", RecurrenceFrequency.DAILY.name, 1, 127, "2026-12-01", null, nowMs)
            ),
            tasks = listOf(
                TaskDto("task-1", "Morning walk", "Calm", "2026-12-22", "07:00", "07:30", TaskPriority.HIGH.name, 30, "Health", "rule-1", "goal-1", false, false, ReminderMode.ALARM.name, 0, null, "UTC", nowMs, nowMs)
            ),
            taskLogs = listOf(
                TaskLogDto("tl-1", "task-1", "2026-12-21", TaskLogStatus.COMPLETED.name, nowMs, "", "UTC")
            ),
            habits = listOf(
                HabitDto("hab-1", "Water", "", 8, "glasses", HabitFrequency.DAILY.name, 7, 127, "08:00", ReminderMode.NOTIFICATION.name, "#123B35", "spa", false, 0, nowMs, nowMs)
            ),
            habitLogs = listOf(
                HabitLogDto("hl-1", "hab-1", "2026-12-22", 8, true, "", nowMs, "UTC")
            ),
            goals = listOf(
                GoalDto("goal-1", "Run 5K", "Steady", "FITNESS", "2027-02-05", 45, "Good week", "#123B35", GoalStatus.ACTIVE.name, nowMs, nowMs)
            ),
            milestones = listOf(
                MilestoneDto("ms-1", "goal-1", "Run 2K", null, true, nowMs, 0, nowMs)
            ),
            focusSessions = listOf(
                FocusSessionDto("fs-1", "task-1", null, 1500, 1500, FocusMode.POMODORO.name, nowMs, nowMs + 1500_000L, "2026-12-22", "UTC", true)
            ),
            dailyReflections = listOf(
                DailyReflectionDto("dr-1", "2026-12-22", 4, 4, "Quiet dawn", "Great focus", "Walk", "Finished draft", "Walk\nRead", "UTC", nowMs)
            ),
            preferences = PreferencesDto(
                displayName = "Ankush",
                primaryGoal = "consistency",
                themeMode = ThemeMode.DARK.name,
                dynamicColor = false,
                language = AppLanguage.MARATHI.name,
                quietHoursEnabled = true,
                quietHoursStartMinutes = 22 * 60,
                quietHoursEndMinutes = 7 * 60,
                allowAlarmsDuringQuietHours = false
            )
        )

        val encoded = UdayaBackupCodec.encode(original)
        val decoded = UdayaBackupCodec.decodeAndValidate(encoded)
        assertTrue(decoded is BackupValidationResult.Valid)
        assertEquals(original, (decoded as BackupValidationResult.Valid).payload)

        // Reject unsupported future schema version
        val badVersion = encoded.replace("\"schemaVersion\": 1", "\"schemaVersion\": 99")
        assertTrue(UdayaBackupCodec.decodeAndValidate(badVersion) is BackupValidationResult.Invalid)

        // Reject malformed JSON and empty input
        assertTrue(UdayaBackupCodec.decodeAndValidate("{not valid") is BackupValidationResult.Invalid)
        assertTrue(UdayaBackupCodec.decodeAndValidate("") is BackupValidationResult.Invalid)
    }

    @Test
    fun alarm_next_trigger_for_one_time_daily_weekly_custom_and_archived() {
        val zone = ZoneId.of("UTC")
        val now = ZonedDateTime.of(2026, 12, 22, 9, 0, 0, 0, zone) // Tuesday

        // Future one-time ALARM
        val futureTask = TaskEntity(
            id = "a1",
            title = "Standup",
            dueDate = LocalDate.of(2026, 12, 22),
            dueTime = LocalTime.of(10, 30),
            reminderMode = ReminderMode.ALARM
        )
        assertEquals(
            ZonedDateTime.of(2026, 12, 22, 10, 30, 0, 0, zone).toInstant().toEpochMilli(),
            AlarmMath.computeNextTaskTriggerEpochMs(futureTask, null, now, zone)
        )

        // Past one-time task returns null
        val pastTask = futureTask.copy(dueTime = LocalTime.of(8, 0))
        assertEquals(null, AlarmMath.computeNextTaskTriggerEpochMs(pastTask, null, now, zone))

        // Completed or archived or OFF returns null
        assertEquals(null, AlarmMath.computeNextTaskTriggerEpochMs(futureTask.copy(isCompleted = true), null, now, zone))
        assertEquals(null, AlarmMath.computeNextTaskTriggerEpochMs(futureTask.copy(isArchived = true), null, now, zone))
        assertEquals(null, AlarmMath.computeNextTaskTriggerEpochMs(futureTask.copy(reminderMode = ReminderMode.OFF), null, now, zone))

        // Daily recurring after today's time schedules tomorrow
        val dailyRule = RecurrenceRuleEntity(
            frequency = RecurrenceFrequency.DAILY,
            startDate = LocalDate.of(2026, 12, 20)
        )
        assertEquals(
            ZonedDateTime.of(2026, 12, 23, 8, 0, 0, 0, zone).toInstant().toEpochMilli(),
            AlarmMath.computeNextTaskTriggerEpochMs(pastTask, dailyRule, now, zone)
        )

        // Weekly recurring on Tuesday schedules next Tuesday when today's time passed
        val weeklyRule = RecurrenceRuleEntity(
            frequency = RecurrenceFrequency.WEEKLY,
            startDate = LocalDate.of(2026, 12, 22)
        )
        assertEquals(
            ZonedDateTime.of(2026, 12, 29, 8, 0, 0, 0, zone).toInstant().toEpochMilli(),
            AlarmMath.computeNextTaskTriggerEpochMs(pastTask, weeklyRule, now, zone)
        )

        // Custom days (Wed/Fri): from Tuesday 09:00, picks Wednesday 08:00
        val customRule = RecurrenceRuleEntity(
            frequency = RecurrenceFrequency.CUSTOM_DAYS,
            startDate = LocalDate.of(2026, 12, 1),
            daysOfWeekMask = UdayaRepository.dayOfWeekMask(setOf(DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY))
        )
        assertEquals(
            ZonedDateTime.of(2026, 12, 23, 8, 0, 0, 0, zone).toInstant().toEpochMilli(),
            AlarmMath.computeNextTaskTriggerEpochMs(pastTask, customRule, now, zone)
        )
    }

    @Test
    fun alarm_habit_trigger_and_snooze_math() {
        val zone = ZoneId.of("UTC")
        val now = ZonedDateTime.of(2026, 12, 22, 9, 0, 0, 0, zone) // Tuesday

        val weeklyHabit = HabitEntity(
            id = "h_alarm",
            title = "Run",
            frequency = HabitFrequency.WEEKLY,
            daysOfWeekMask = UdayaRepository.dayOfWeekMask(setOf(DayOfWeek.THURSDAY)),
            reminderTime = LocalTime.of(6, 30),
            reminderMode = ReminderMode.ALARM
        )
        assertEquals(
            ZonedDateTime.of(2026, 12, 24, 6, 30, 0, 0, zone).toInstant().toEpochMilli(),
            AlarmMath.computeNextHabitTriggerEpochMs(weeklyHabit, now, zone)
        )
        assertEquals(
            null,
            AlarmMath.computeNextHabitTriggerEpochMs(weeklyHabit.copy(reminderMode = ReminderMode.OFF), now, zone)
        )

        val baseMs = 1_766_000_000_000L
        assertEquals(baseMs + 5 * 60_000L, AlarmMath.computeSnoozeTriggerEpochMs(baseMs, 5))
        assertEquals(baseMs + 10 * 60_000L, AlarmMath.computeSnoozeTriggerEpochMs(baseMs, 10))
        // Clamped min 1 / max 60
        assertEquals(baseMs + 60_000L, AlarmMath.computeSnoozeTriggerEpochMs(baseMs, 0))
        assertEquals(baseMs + 60 * 60_000L, AlarmMath.computeSnoozeTriggerEpochMs(baseMs, 999))
    }

    @Test
    fun custom_goal_horizon_validation_and_date_sync() {
        assertFalse(AlarmMath.isValidGoalHorizonDays(null))
        assertFalse(AlarmMath.isValidGoalHorizonDays(0))
        assertTrue(AlarmMath.isValidGoalHorizonDays(1))
        assertTrue(AlarmMath.isValidGoalHorizonDays(45))
        assertTrue(AlarmMath.isValidGoalHorizonDays(1825))
        assertFalse(AlarmMath.isValidGoalHorizonDays(1826))

        val base = LocalDate.of(2026, 12, 22)
        val syncedDate = AlarmMath.syncTargetDateFromDays(base, 45)
        assertEquals(LocalDate.of(2027, 2, 5), syncedDate)
        assertEquals(45, AlarmMath.syncDaysFromTargetDate(base, syncedDate))
        assertEquals(1, AlarmMath.syncDaysFromTargetDate(base, base.minusDays(5)))
        assertEquals(1825, AlarmMath.syncDaysFromTargetDate(base, base.plusDays(3000)))
    }

    @Test
    fun mandatory_display_name_validation() {
        assertFalse(AlarmMath.isValidDisplayName(""))
        assertFalse(AlarmMath.isValidDisplayName("   \t\n "))
        assertTrue(AlarmMath.isValidDisplayName("A"))
        assertTrue(AlarmMath.isValidDisplayName("  Aarav  "))
    }
}
