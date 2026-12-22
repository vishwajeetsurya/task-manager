package com.example.data.repository

import com.example.data.local.dao.FocusDao
import com.example.data.local.dao.GoalDao
import com.example.data.local.dao.HabitDao
import com.example.data.local.dao.ReflectionDao
import com.example.data.local.dao.TaskDao
import com.example.data.local.entity.DailyReflectionEntity
import com.example.data.local.entity.FocusSessionEntity
import com.example.data.local.entity.GoalEntity
import com.example.data.local.entity.GoalWithMilestones
import com.example.data.local.entity.HabitEntity
import com.example.data.local.entity.HabitLogEntity
import com.example.data.local.entity.HabitWithLogs
import com.example.data.local.entity.MilestoneEntity
import com.example.data.local.entity.RecurrenceRuleEntity
import com.example.data.local.entity.TaskEntity
import com.example.data.local.entity.TaskLogEntity
import com.example.data.local.entity.TaskWithRecurrence
import com.example.data.model.FocusMode
import com.example.data.model.GoalStatus
import com.example.data.model.HabitFrequency
import com.example.data.model.RecurrenceFrequency
import com.example.data.model.ReminderMode
import com.example.data.model.TaskLogStatus
import com.example.data.model.TaskPriority
import kotlinx.coroutines.flow.Flow
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

enum class TimeBlock {
    MORNING,
    AFTERNOON,
    EVENING,
    ANYTIME
}

enum class RoutineTemplate {
    BLANK,
    CALM_MORNING,
    DEEP_FOCUS,
    MINDFUL_WELLNESS
}

data class TaskUndoSnapshot(
    val task: TaskEntity,
    val previousLog: TaskLogEntity?,
    val targetDate: LocalDate
)

data class RoutineSuggestion(
    val key: String,
    val task: TaskWithRecurrence,
    val skipCount: Int,
    val suggestedMinutes: Int,
    val suggestedNextSlot: TimeBlock
)

@Singleton
class UdayaRepository @Inject constructor(
    private val taskDao: TaskDao,
    private val habitDao: HabitDao,
    private val goalDao: GoalDao,
    private val focusDao: FocusDao,
    private val reflectionDao: ReflectionDao
) {
    val allTasksWithRecurrence: Flow<List<TaskWithRecurrence>> = taskDao.observeAllTasksWithRecurrence()
    val allTaskLogs: Flow<List<TaskLogEntity>> = taskDao.observeAllTaskLogs()
    val allHabitsWithLogs: Flow<List<HabitWithLogs>> = habitDao.observeAllHabitsWithLogs()
    val allGoalsWithMilestones: Flow<List<GoalWithMilestones>> = goalDao.observeAllGoalsWithMilestones()
    val allFocusSessions: Flow<List<FocusSessionEntity>> = focusDao.observeAllSessions()
    val allReflections: Flow<List<DailyReflectionEntity>> = reflectionDao.observeAllReflections()

    fun observeReflection(date: LocalDate): Flow<DailyReflectionEntity?> =
        reflectionDao.observeReflectionByDate(date)

    suspend fun createTask(
        title: String,
        notes: String = "",
        dueDate: LocalDate? = LocalDate.now(ZoneId.systemDefault()),
        dueTime: LocalTime? = null,
        endTime: LocalTime? = null,
        priority: TaskPriority = TaskPriority.MEDIUM,
        estimatedMinutes: Int = 15,
        category: String = "",
        recurrenceFrequency: RecurrenceFrequency? = null,
        daysOfWeekMask: Int = 127,
        goalId: String? = null,
        reminderMode: ReminderMode = ReminderMode.OFF
    ): Pair<TaskEntity, RecurrenceRuleEntity?>? {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) return null
        val now = Instant.now()
        val zone = ZoneId.systemDefault()
        val rule = recurrenceFrequency?.let { freq ->
            RecurrenceRuleEntity(
                frequency = freq,
                interval = 1,
                daysOfWeekMask = when (freq) {
                    RecurrenceFrequency.CUSTOM_DAYS -> if (daysOfWeekMask == 0) 127 else daysOfWeekMask
                    RecurrenceFrequency.WEEKLY -> if (dueDate != null) 1 shl (dueDate.dayOfWeek.value - 1) else 127
                    else -> 127
                },
                startDate = dueDate ?: LocalDate.now(zone),
                createdAt = now
            )
        }
        val effectiveReminder = if (dueTime != null) reminderMode else ReminderMode.OFF
        val task = TaskEntity(
            title = cleanTitle,
            notes = notes.trim(),
            dueDate = dueDate,
            dueTime = dueTime,
            endTime = endTime,
            priority = priority,
            estimatedMinutes = estimatedMinutes.coerceAtLeast(1),
            category = category.trim(),
            goalId = goalId,
            reminderMode = effectiveReminder,
            zoneId = zone,
            createdAt = now,
            updatedAt = now
        )
        taskDao.createTaskWithRecurrence(task, rule)
        return task.copy(recurrenceRuleId = rule?.id) to rule
    }

    suspend fun updateTask(
        existingTask: TaskEntity,
        title: String,
        notes: String,
        dueDate: LocalDate?,
        dueTime: LocalTime?,
        endTime: LocalTime?,
        priority: TaskPriority,
        estimatedMinutes: Int,
        category: String,
        recurrenceFrequency: RecurrenceFrequency?,
        daysOfWeekMask: Int,
        goalId: String? = existingTask.goalId,
        reminderMode: ReminderMode = existingTask.reminderMode
    ): Pair<TaskEntity, RecurrenceRuleEntity?>? {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) return null
        val now = Instant.now()
        val zone = ZoneId.systemDefault()
        val effectiveReminder = if (dueTime != null) reminderMode else ReminderMode.OFF
        val updatedTask = existingTask.copy(
            title = cleanTitle,
            notes = notes.trim(),
            dueDate = dueDate,
            dueTime = dueTime,
            endTime = endTime,
            priority = priority,
            estimatedMinutes = estimatedMinutes.coerceAtLeast(1),
            category = category.trim(),
            goalId = goalId,
            reminderMode = effectiveReminder,
            updatedAt = now
        )
        val newRule = recurrenceFrequency?.let { freq ->
            val prevRule = existingTask.recurrenceRuleId?.let { taskDao.getRecurrenceRuleById(it) }
            RecurrenceRuleEntity(
                id = prevRule?.id ?: UUID.randomUUID().toString(),
                frequency = freq,
                interval = 1,
                daysOfWeekMask = when (freq) {
                    RecurrenceFrequency.CUSTOM_DAYS -> if (daysOfWeekMask == 0) 127 else daysOfWeekMask
                    RecurrenceFrequency.WEEKLY -> if (dueDate != null) 1 shl (dueDate.dayOfWeek.value - 1) else 127
                    else -> 127
                },
                startDate = prevRule?.startDate ?: (dueDate ?: LocalDate.now(zone)),
                createdAt = prevRule?.createdAt ?: now
            )
        }
        taskDao.updateTaskWithRecurrence(
            task = updatedTask,
            newRule = newRule,
            clearRecurrence = recurrenceFrequency == null && existingTask.recurrenceRuleId != null
        )
        val finalRuleId = when {
            newRule != null -> newRule.id
            recurrenceFrequency == null -> null
            else -> updatedTask.recurrenceRuleId
        }
        return updatedTask.copy(recurrenceRuleId = finalRuleId) to newRule
    }

    suspend fun getTaskWithRecurrenceById(taskId: String): Pair<TaskEntity, RecurrenceRuleEntity?>? {
        val task = taskDao.getTaskById(taskId) ?: return null
        val rule = task.recurrenceRuleId?.let { taskDao.getRecurrenceRuleById(it) }
        return task to rule
    }

    suspend fun getHabitById(habitId: String): HabitEntity? = habitDao.getHabitById(habitId)

    suspend fun captureTaskUndoSnapshot(taskId: String, date: LocalDate): TaskUndoSnapshot? {
        val task = taskDao.getTaskById(taskId) ?: return null
        val targetDate = if (task.recurrenceRuleId != null) date else (task.dueDate ?: date)
        val prevLog = taskDao.getTaskLog(taskId, targetDate)
        return TaskUndoSnapshot(task = task, previousLog = prevLog, targetDate = targetDate)
    }

    suspend fun restoreTaskUndoSnapshot(snapshot: TaskUndoSnapshot) {
        taskDao.restoreTaskSnapshot(snapshot.task, snapshot.previousLog, snapshot.targetDate)
    }

    suspend fun toggleTaskForDate(taskId: String, date: LocalDate) {
        taskDao.toggleTaskCompletionForDate(taskId, date)
    }

    suspend fun skipTaskForDate(taskId: String, date: LocalDate, reason: String) {
        taskDao.skipTaskForDate(taskId, date, reason)
    }

    suspend fun unskipTaskForDate(taskId: String, date: LocalDate) {
        taskDao.unskipTaskForDate(taskId, date)
    }

    suspend fun setTaskArchived(taskId: String, archived: Boolean) {
        taskDao.setTaskArchived(taskId, archived)
    }

    suspend fun reorderTasks(orderedIds: List<String>) {
        if (orderedIds.isEmpty()) return
        taskDao.updateTaskSortOrders(orderedIds)
    }

    suspend fun deleteTask(taskId: String) {
        taskDao.deleteTaskWithCleanup(taskId)
    }

    suspend fun createHabit(
        title: String,
        description: String = "",
        targetCount: Int = 1,
        unit: String = "times",
        frequency: HabitFrequency = HabitFrequency.DAILY,
        targetDaysPerWeek: Int = 7,
        daysOfWeekMask: Int = 127,
        reminderTime: LocalTime? = null,
        reminderMode: ReminderMode = if (reminderTime != null) ReminderMode.NOTIFICATION else ReminderMode.OFF,
        colorHex: String = "#123B35",
        iconName: String = "spa"
    ): HabitEntity? {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) return null
        val now = Instant.now()
        val id = UUID.randomUUID().toString()
        val mask = if (frequency == HabitFrequency.DAILY) 127 else (if (daysOfWeekMask == 0) 127 else daysOfWeekMask)
        val effectiveReminder = if (reminderTime != null) reminderMode else ReminderMode.OFF
        val entity = HabitEntity(
            id = id,
            title = cleanTitle,
            description = description.trim(),
            targetCount = targetCount.coerceAtLeast(1),
            unit = unit.trim().ifEmpty { "times" },
            frequency = frequency,
            targetDaysPerWeek = if (frequency == HabitFrequency.DAILY) 7 else targetDaysPerWeek.coerceIn(1, 7),
            daysOfWeekMask = mask,
            reminderTime = reminderTime,
            reminderMode = effectiveReminder,
            colorHex = colorHex,
            iconName = iconName,
            createdAt = now,
            updatedAt = now
        )
        habitDao.insertHabit(entity)
        return entity
    }

    suspend fun updateHabit(
        existing: HabitEntity,
        title: String,
        description: String,
        targetCount: Int,
        unit: String,
        frequency: HabitFrequency,
        targetDaysPerWeek: Int,
        daysOfWeekMask: Int,
        reminderTime: LocalTime?,
        reminderMode: ReminderMode = existing.reminderMode
    ): HabitEntity? {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) return null
        val mask = if (frequency == HabitFrequency.DAILY) 127 else (if (daysOfWeekMask == 0) 127 else daysOfWeekMask)
        val effectiveReminder = if (reminderTime != null) reminderMode else ReminderMode.OFF
        val updated = existing.copy(
            title = cleanTitle,
            description = description.trim(),
            targetCount = targetCount.coerceAtLeast(1),
            unit = unit.trim().ifEmpty { "times" },
            frequency = frequency,
            targetDaysPerWeek = if (frequency == HabitFrequency.DAILY) 7 else targetDaysPerWeek.coerceIn(1, 7),
            daysOfWeekMask = mask,
            reminderTime = reminderTime,
            reminderMode = effectiveReminder,
            updatedAt = Instant.now()
        )
        habitDao.updateHabit(updated)
        return updated
    }

    suspend fun incrementHabit(habitId: String, date: LocalDate, delta: Int = 1) {
        habitDao.incrementHabitProgress(habitId, date, delta)
    }

    suspend fun toggleHabit(habitId: String, date: LocalDate) {
        habitDao.toggleHabitCompletion(habitId, date)
    }

    suspend fun setHabitArchived(habitId: String, archived: Boolean) {
        habitDao.setHabitArchived(habitId, archived)
    }

    suspend fun deleteHabit(habitId: String) {
        habitDao.deleteHabitById(habitId)
    }

    suspend fun linkTaskToGoal(taskId: String, goalId: String?) {
        taskDao.setTaskGoalId(taskId, goalId)
    }

    suspend fun createGoal(
        title: String,
        description: String = "",
        category: String = "",
        targetDate: LocalDate? = null,
        horizonDays: Int = 30,
        colorHex: String = "#123B35",
        firstMilestoneTitle: String? = null
    ) {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) return
        val now = Instant.now()
        val goalId = UUID.randomUUID().toString()
        val resolvedTarget = targetDate ?: LocalDate.now(ZoneId.systemDefault()).plusDays(horizonDays.toLong())
        val goal = GoalEntity(
            id = goalId,
            title = cleanTitle,
            description = description.trim(),
            category = category.trim(),
            targetDate = resolvedTarget,
            horizonDays = horizonDays,
            colorHex = colorHex,
            status = GoalStatus.ACTIVE,
            createdAt = now,
            updatedAt = now
        )
        val initialMilestones = firstMilestoneTitle
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?.let { listOf(MilestoneEntity(goalId = goalId, title = it, sortOrder = 0, createdAt = now)) }
            ?: emptyList()
        goalDao.insertGoalWithMilestones(goal, initialMilestones)
    }

    suspend fun updateGoal(
        existing: GoalEntity,
        title: String,
        description: String,
        category: String,
        horizonDays: Int,
        targetDate: LocalDate?
    ) {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) return
        goalDao.updateGoal(
            existing.copy(
                title = cleanTitle,
                description = description.trim(),
                category = category.trim(),
                horizonDays = horizonDays,
                targetDate = targetDate ?: LocalDate.now(ZoneId.systemDefault()).plusDays(horizonDays.toLong()),
                updatedAt = Instant.now()
            )
        )
    }

    suspend fun setGoalArchived(goalId: String, archived: Boolean) {
        goalDao.updateGoalStatus(goalId, if (archived) GoalStatus.ARCHIVED else GoalStatus.ACTIVE)
    }

    suspend fun saveGoalWeeklyReview(goalId: String, note: String) {
        goalDao.updateWeeklyReviewNote(goalId, note.trim())
    }

    suspend fun addMilestone(goalId: String, title: String) {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) return
        val current = goalDao.getMilestonesForGoal(goalId)
        goalDao.insertMilestone(
            MilestoneEntity(
                goalId = goalId,
                title = cleanTitle,
                sortOrder = current.size,
                createdAt = Instant.now()
            )
        )
    }

    suspend fun toggleMilestone(milestoneId: String) {
        goalDao.toggleMilestoneAndSyncGoalStatus(milestoneId)
    }

    suspend fun deleteMilestone(milestoneId: String) {
        goalDao.deleteMilestoneById(milestoneId)
    }

    suspend fun deleteGoal(goalId: String) {
        goalDao.deleteGoalWithUnlink(goalId)
    }

    suspend fun saveReflection(
        date: LocalDate,
        mood: Int,
        energy: Int,
        gratitude: String,
        highlights: String,
        tomorrowFocus: String,
        dailyWins: String = "",
        tomorrowTop3: String = ""
    ) {
        reflectionDao.saveReflectionForDate(
            date = date,
            mood = mood,
            energy = energy,
            gratitude = gratitude,
            highlights = highlights,
            tomorrowFocus = tomorrowFocus,
            dailyWins = dailyWins,
            tomorrowTop3 = tomorrowTop3
        )
    }

    suspend fun recordFocusSession(
        mode: FocusMode,
        durationSeconds: Int,
        targetSeconds: Int,
        startedAt: Instant,
        completed: Boolean,
        taskId: String? = null,
        habitId: String? = null
    ) {
        val zone = ZoneId.systemDefault()
        focusDao.insertSession(
            FocusSessionEntity(
                taskId = taskId,
                habitId = habitId,
                durationSeconds = durationSeconds.coerceAtLeast(1),
                targetSeconds = targetSeconds.coerceAtLeast(1),
                mode = mode,
                startedAt = startedAt,
                endedAt = Instant.now(),
                date = LocalDate.now(zone),
                zoneId = zone,
                completed = completed
            )
        )
    }

    companion object {
        fun timeBlockFor(time: LocalTime?): TimeBlock = when {
            time == null -> TimeBlock.ANYTIME
            time.hour < 12 -> TimeBlock.MORNING
            time.hour < 17 -> TimeBlock.AFTERNOON
            else -> TimeBlock.EVENING
        }

        /** Checks whether a task (one-time or recurring) occurs on [date]. */
        fun isTaskScheduledOnDate(item: TaskWithRecurrence, date: LocalDate): Boolean {
            if (item.task.isArchived) return false
            val rule = item.recurrenceRule
            if (rule == null) {
                return item.task.dueDate == date
            }
            if (date.isBefore(rule.startDate)) return false
            if (rule.endDate != null && date.isAfter(rule.endDate)) return false
            val interval = rule.interval.coerceAtLeast(1)
            return when (rule.frequency) {
                RecurrenceFrequency.DAILY -> {
                    val days = ChronoUnit.DAYS.between(rule.startDate, date)
                    days % interval == 0L
                }
                RecurrenceFrequency.WEEKLY -> {
                    val dayBit = 1 shl (date.dayOfWeek.value - 1)
                    val weeks = ChronoUnit.WEEKS.between(rule.startDate, date)
                    (rule.daysOfWeekMask and dayBit) != 0 && weeks % interval == 0L
                }
                RecurrenceFrequency.MONTHLY -> {
                    val months = ChronoUnit.MONTHS.between(rule.startDate, date)
                    date.dayOfMonth == rule.startDate.dayOfMonth && months % interval == 0L
                }
                RecurrenceFrequency.CUSTOM_DAYS -> {
                    val dayBit = 1 shl (date.dayOfWeek.value - 1)
                    (rule.daysOfWeekMask and dayBit) != 0
                }
            }
        }

        fun getTaskLogForDate(
            item: TaskWithRecurrence,
            logs: List<TaskLogEntity>,
            date: LocalDate
        ): TaskLogEntity? {
            val lookupDate = if (item.recurrenceRule != null) date else (item.task.dueDate ?: date)
            return logs.firstOrNull { it.taskId == item.task.id && it.occurrenceDate == lookupDate }
        }

        fun isTaskCompletedOnDate(
            item: TaskWithRecurrence,
            logs: List<TaskLogEntity>,
            date: LocalDate
        ): Boolean {
            return if (item.recurrenceRule != null) {
                getTaskLogForDate(item, logs, date)?.status == TaskLogStatus.COMPLETED
            } else {
                item.task.isCompleted
            }
        }

        fun isTaskSkippedOnDate(
            item: TaskWithRecurrence,
            logs: List<TaskLogEntity>,
            date: LocalDate
        ): Boolean {
            return getTaskLogForDate(item, logs, date)?.status == TaskLogStatus.SKIPPED
        }

        fun isHabitScheduledOnDate(habit: HabitEntity, date: LocalDate): Boolean {
            if (habit.frequency == HabitFrequency.DAILY) return true
            val bit = 1 shl (date.dayOfWeek.value - 1)
            return (habit.daysOfWeekMask and bit) != 0
        }

        /**
         * Computes scheduled-day-aware streak:
         * Non-scheduled days do not break a weekly habit's streak.
         */
        fun computeHabitStreak(
            logs: List<HabitLogEntity>,
            referenceDate: LocalDate = LocalDate.now(),
            habit: HabitEntity? = null
        ): Int {
            val completedDates = logs.filter { it.isCompleted }.map { it.date }.toSet()
            if (completedDates.isEmpty()) return 0
            var cursor = referenceDate
            var streak = 0
            var safety = 0
            while (safety < 730) {
                safety++
                val scheduled = habit?.let { isHabitScheduledOnDate(it, cursor) } ?: true
                if (!scheduled) {
                    if (cursor in completedDates) streak++
                    cursor = cursor.minusDays(1)
                    continue
                }
                if (cursor in completedDates) {
                    streak++
                    cursor = cursor.minusDays(1)
                } else if (cursor == referenceDate) {
                    // Grace: if today isn't done yet, check yesterday backwards
                    cursor = cursor.minusDays(1)
                } else {
                    break
                }
            }
            return streak
        }

        /** Computes completion consistency % (0..100) for scheduled days in [month] up to [today]. */
        fun computeHabitMonthlyConsistency(
            habit: HabitEntity,
            logs: List<HabitLogEntity>,
            month: YearMonth,
            today: LocalDate = LocalDate.now()
        ): Int {
            val completedDates = logs.filter { it.isCompleted }.map { it.date }.toSet()
            val start = month.atDay(1)
            val end = if (month == YearMonth.from(today)) today else month.atEndOfMonth()
            if (end.isBefore(start)) return 0
            var scheduledCount = 0
            var doneCount = 0
            var cursor = start
            while (!cursor.isAfter(end)) {
                if (isHabitScheduledOnDate(habit, cursor)) {
                    scheduledCount++
                    if (cursor in completedDates) doneCount++
                }
                cursor = cursor.plusDays(1)
            }
            if (scheduledCount == 0) return 0
            return ((doneCount * 100f) / scheduledCount).toInt().coerceIn(0, 100)
        }

        fun dayOfWeekMask(days: Set<DayOfWeek>): Int =
            days.fold(0) { acc, day -> acc or (1 shl (day.value - 1)) }

        fun daysFromMask(mask: Int): Set<DayOfWeek> =
            DayOfWeek.entries.filter { (mask and (1 shl (it.value - 1))) != 0 }.toSet()

        /**
         * 100% offline deterministic rule engine:
         * Detects active tasks skipped >= 3 times in the recent 30-day window.
         * Never mutates tasks automatically.
         */
        fun detectRoutineSuggestions(
            tasks: List<TaskWithRecurrence>,
            taskLogs: List<TaskLogEntity>,
            dismissedKeys: Set<String>,
            today: LocalDate = LocalDate.now()
        ): List<RoutineSuggestion> {
            val windowStart = today.minusDays(30)
            return tasks
                .filter { !it.task.isArchived }
                .mapNotNull { item ->
                    val skipCount = taskLogs.count {
                        it.taskId == item.task.id &&
                            it.status == TaskLogStatus.SKIPPED &&
                            !it.occurrenceDate.isBefore(windowStart)
                    }
                    if (skipCount < 3) return@mapNotNull null
                    val key = "${item.task.id}:$skipCount"
                    if (key in dismissedKeys || "task:${item.task.id}" in dismissedKeys) {
                        return@mapNotNull null
                    }
                    val currentMinutes = item.task.estimatedMinutes.coerceAtLeast(10)
                    val reducedMinutes = (currentMinutes / 2).coerceAtLeast(5)
                    val currentBlock = timeBlockFor(item.task.dueTime)
                    val nextBlock = when (currentBlock) {
                        TimeBlock.MORNING -> TimeBlock.AFTERNOON
                        TimeBlock.AFTERNOON -> TimeBlock.EVENING
                        TimeBlock.EVENING -> TimeBlock.MORNING
                        TimeBlock.ANYTIME -> TimeBlock.MORNING
                    }
                    RoutineSuggestion(
                        key = key,
                        task = item,
                        skipCount = skipCount,
                        suggestedMinutes = reducedMinutes,
                        suggestedNextSlot = nextBlock
                    )
                }
        }

        fun defaultStartTimeFor(block: TimeBlock): LocalTime = when (block) {
            TimeBlock.MORNING -> LocalTime.of(8, 0)
            TimeBlock.AFTERNOON -> LocalTime.of(14, 0)
            TimeBlock.EVENING -> LocalTime.of(19, 0)
            TimeBlock.ANYTIME -> LocalTime.of(9, 0)
        }
    }
}
