package com.example.ui.state

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.entity.DailyReflectionEntity
import com.example.data.local.entity.FocusSessionEntity
import com.example.data.local.entity.GoalEntity
import com.example.data.local.entity.GoalWithMilestones
import com.example.data.local.entity.HabitEntity
import com.example.data.local.entity.HabitWithLogs
import com.example.data.local.entity.TaskEntity
import com.example.data.local.entity.TaskLogEntity
import com.example.data.local.entity.TaskWithRecurrence
import com.example.alarm.AlarmScheduler
import com.example.data.model.AppLanguage
import com.example.data.model.FocusMode
import com.example.data.model.HabitFrequency
import com.example.data.model.RecurrenceFrequency
import com.example.data.model.ReminderMode
import com.example.data.model.TaskPriority
import com.example.data.model.ThemeMode
import com.example.data.preferences.UserPreferences
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.backup.BackupValidationResult
import com.example.data.backup.UdayaBackupCodec
import com.example.data.backup.UdayaBackupPayload
import com.example.data.backup.UdayaBackupRepository
import com.example.data.repository.AnalyticsCalculator
import com.example.data.repository.InsightsAnalytics
import com.example.data.repository.RoutineSuggestion
import com.example.data.repository.RoutineTemplate
import com.example.data.repository.TaskUndoSnapshot
import com.example.data.repository.TimeBlock
import com.example.data.repository.UdayaRepository
import com.example.worker.ReminderScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import javax.inject.Inject

data class TodayCounters(
    val completed: Int = 0,
    val pending: Int = 0,
    val skipped: Int = 0
) {
    val total: Int get() = completed + pending + skipped
    val progress: Float get() = if (total > 0) completed.toFloat() / total else 0f
}

data class StarterTemplateSeed(
    val habits: List<StarterHabitSeed> = emptyList(),
    val tasks: List<StarterTaskSeed> = emptyList()
)

data class StarterHabitSeed(
    val title: String,
    val targetCount: Int,
    val unit: String,
    val frequency: HabitFrequency = HabitFrequency.DAILY
)

data class StarterTaskSeed(
    val title: String,
    val startTime: LocalTime,
    val estimatedMinutes: Int,
    val priority: TaskPriority,
    val recurrence: RecurrenceFrequency? = RecurrenceFrequency.DAILY
)

sealed interface UdayaEvent {
    data class TaskUndoAvailable(
        val messageType: TaskUndoMessage,
        val snapshot: TaskUndoSnapshot
    ) : UdayaEvent
}

enum class TaskUndoMessage {
    COMPLETED,
    REOPENED,
    SKIPPED,
    ARCHIVED
}

data class FocusTimerUiState(
    val mode: FocusMode = FocusMode.POMODORO,
    val customMinutes: Int = 20,
    val targetSeconds: Int = FocusMode.POMODORO.durationMinutes * 60,
    val accumulatedElapsedMs: Long = 0L,
    val runStartElapsedMs: Long? = null,
    val startedAtInstant: Instant? = null,
    val linkedTaskId: String? = null,
    val isRunning: Boolean = false,
    val sessionSaved: Boolean = false
) {
    fun currentElapsedSeconds(nowElapsedMs: Long = SystemClock.elapsedRealtime()): Int {
        val activeMs = runStartElapsedMs?.let { (nowElapsedMs - it).coerceAtLeast(0L) } ?: 0L
        return ((accumulatedElapsedMs + activeMs) / 1_000L).toInt().coerceIn(0, targetSeconds)
    }

    fun remainingSeconds(nowElapsedMs: Long = SystemClock.elapsedRealtime()): Int =
        (targetSeconds - currentElapsedSeconds(nowElapsedMs)).coerceAtLeast(0)
}

data class UdayaUiState(
    val isLoading: Boolean = true,
    val today: LocalDate = LocalDate.now(ZoneId.systemDefault()),
    val selectedCalendarDate: LocalDate = LocalDate.now(ZoneId.systemDefault()),
    val tasks: List<TaskWithRecurrence> = emptyList(),
    val taskLogs: List<TaskLogEntity> = emptyList(),
    val habits: List<HabitWithLogs> = emptyList(),
    val goals: List<GoalWithMilestones> = emptyList(),
    val focusSessions: List<FocusSessionEntity> = emptyList(),
    val reflections: List<DailyReflectionEntity> = emptyList(),
    val preferences: UserPreferences = UserPreferences(),
    val insights: InsightsAnalytics = InsightsAnalytics(),
    val routineSuggestions: List<RoutineSuggestion> = emptyList()
) {
    val activeHabits: List<HabitWithLogs>
        get() = habits.filter { !it.habit.isArchived }

    val archivedHabits: List<HabitWithLogs>
        get() = habits.filter { it.habit.isArchived }

    val todayActiveHabits: List<HabitWithLogs>
        get() = activeHabits.filter { UdayaRepository.isHabitScheduledOnDate(it.habit, today) }

    val archivedTasks: List<TaskWithRecurrence>
        get() = tasks.filter { it.task.isArchived }

    val todayTasks: List<TaskWithRecurrence>
        get() = tasks
            .filter { !it.task.isArchived }
            .filter {
                UdayaRepository.isTaskScheduledOnDate(it, today) ||
                    (it.task.dueDate == null && it.recurrenceRule == null)
            }
            .sortedWith(compareBy<TaskWithRecurrence> { it.task.sortOrder }.thenBy { it.task.dueTime ?: LocalTime.MAX })

    val todayTasksByBlock: Map<TimeBlock, List<TaskWithRecurrence>>
        get() = todayTasks.groupBy { UdayaRepository.timeBlockFor(it.task.dueTime) }

    val todayReflection: DailyReflectionEntity?
        get() = reflections.firstOrNull { it.date == today }

    val todayCounters: TodayCounters
        get() {
            val habitsDone = todayActiveHabits.count { hw -> hw.logs.any { it.date == today && it.isCompleted } }
            val habitsPending = todayActiveHabits.size - habitsDone
            val tasksDone = todayTasks.count { UdayaRepository.isTaskCompletedOnDate(it, taskLogs, today) }
            val tasksSkipped = todayTasks.count { UdayaRepository.isTaskSkippedOnDate(it, taskLogs, today) }
            val tasksPending = (todayTasks.size - tasksDone - tasksSkipped).coerceAtLeast(0)
            return TodayCounters(
                completed = habitsDone + tasksDone,
                pending = habitsPending + tasksPending,
                skipped = tasksSkipped
            )
        }

    val todayCompletionPair: Pair<Int, Int>
        get() = todayCounters.completed to todayCounters.total
}

private data class DatabaseSnapshot(
    val tasks: List<TaskWithRecurrence>,
    val taskLogs: List<TaskLogEntity>,
    val habits: List<HabitWithLogs>,
    val goals: List<GoalWithMilestones>,
    val focusSessions: List<FocusSessionEntity>,
    val reflections: List<DailyReflectionEntity>
)

@HiltViewModel
class UdayaViewModel @Inject constructor(
    private val repository: UdayaRepository,
    private val preferencesRepository: UserPreferencesRepository,
    private val reminderScheduler: ReminderScheduler,
    private val alarmScheduler: AlarmScheduler,
    private val backupRepository: UdayaBackupRepository
) : ViewModel() {

    private val selectedCalendarDate = MutableStateFlow(LocalDate.now(ZoneId.systemDefault()))
    private val _focusTimer = MutableStateFlow(FocusTimerUiState())
    val focusTimer: StateFlow<FocusTimerUiState> = _focusTimer
    private val _events = MutableSharedFlow<UdayaEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<UdayaEvent> = _events.asSharedFlow()

    private val coreDbFlow = combine(
        repository.allTasksWithRecurrence,
        repository.allTaskLogs,
        repository.allHabitsWithLogs,
        repository.allGoalsWithMilestones,
        repository.allFocusSessions
    ) { tasks, taskLogs, habits, goals, focusSessions ->
        DatabaseSnapshot(
            tasks = tasks,
            taskLogs = taskLogs,
            habits = habits,
            goals = goals,
            focusSessions = focusSessions,
            reflections = emptyList()
        )
    }

    private val fullDbFlow = combine(coreDbFlow, repository.allReflections) { snapshot, reflections ->
        snapshot.copy(reflections = reflections)
    }

    val uiState: StateFlow<UdayaUiState> = combine(
        fullDbFlow,
        preferencesRepository.preferences,
        selectedCalendarDate
    ) { db, prefs, calendarDate ->
        val today = LocalDate.now(ZoneId.systemDefault())
        val insights = AnalyticsCalculator.calculate(
            tasks = db.tasks,
            taskLogs = db.taskLogs,
            habits = db.habits,
            goals = db.goals,
            focusSessions = db.focusSessions,
            reflections = db.reflections,
            today = today
        )
        val suggestions = UdayaRepository.detectRoutineSuggestions(
            tasks = db.tasks,
            taskLogs = db.taskLogs,
            dismissedKeys = prefs.dismissedSuggestionKeys,
            today = today
        )
        UdayaUiState(
            isLoading = false,
            today = today,
            selectedCalendarDate = calendarDate,
            tasks = db.tasks,
            taskLogs = db.taskLogs,
            habits = db.habits,
            goals = db.goals,
            focusSessions = db.focusSessions,
            reflections = db.reflections,
            preferences = prefs,
            insights = insights,
            routineSuggestions = suggestions
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = UdayaUiState()
    )

    fun selectCalendarDate(date: LocalDate) {
        selectedCalendarDate.value = date
    }

    // --- Onboarding ---
    fun completeOnboarding(
        primaryGoal: String,
        template: RoutineTemplate,
        seed: StarterTemplateSeed,
        displayName: String = ""
    ) {
        viewModelScope.launch {
            if (template != RoutineTemplate.BLANK) {
                seed.habits.forEach { h ->
                    repository.createHabit(
                        title = h.title,
                        targetCount = h.targetCount,
                        unit = h.unit,
                        frequency = h.frequency
                    )
                }
                val today = LocalDate.now(ZoneId.systemDefault())
                seed.tasks.forEach { t ->
                    repository.createTask(
                        title = t.title,
                        dueDate = today,
                        dueTime = t.startTime,
                        estimatedMinutes = t.estimatedMinutes,
                        priority = t.priority,
                        recurrenceFrequency = t.recurrence
                    )
                }
            }
            if (displayName.isNotBlank()) {
                preferencesRepository.setDisplayName(displayName.trim())
            }
            preferencesRepository.setOnboardingCompleted(true, primaryGoal.trim())
        }
    }

    fun replayOnboarding() {
        viewModelScope.launch {
            preferencesRepository.setOnboardingCompleted(false)
        }
    }

    // --- Tasks CRUD + Undo + Skip + Archive + Reorder ---
    fun createTask(
        title: String,
        notes: String,
        dueDate: LocalDate?,
        dueTime: LocalTime?,
        endTime: LocalTime? = null,
        priority: TaskPriority,
        estimatedMinutes: Int = 15,
        category: String,
        recurrence: RecurrenceFrequency?,
        daysOfWeekMask: Int = 127,
        goalId: String? = null,
        reminderMode: ReminderMode = ReminderMode.OFF
    ) {
        viewModelScope.launch {
            val saved = repository.createTask(
                title = title,
                notes = notes,
                dueDate = dueDate,
                dueTime = dueTime,
                endTime = endTime,
                priority = priority,
                estimatedMinutes = estimatedMinutes,
                category = category,
                recurrenceFrequency = recurrence,
                daysOfWeekMask = daysOfWeekMask,
                goalId = goalId,
                reminderMode = reminderMode
            )
            saved?.let { (task, rule) ->
                alarmScheduler.scheduleTaskReminder(task, rule)
            }
        }
    }

    fun updateTask(
        existingTask: TaskEntity,
        title: String,
        notes: String,
        dueDate: LocalDate?,
        dueTime: LocalTime?,
        endTime: LocalTime?,
        priority: TaskPriority,
        estimatedMinutes: Int,
        category: String,
        recurrence: RecurrenceFrequency?,
        daysOfWeekMask: Int,
        goalId: String? = existingTask.goalId,
        reminderMode: ReminderMode = existingTask.reminderMode
    ) {
        viewModelScope.launch {
            val saved = repository.updateTask(
                existingTask = existingTask,
                title = title,
                notes = notes,
                dueDate = dueDate,
                dueTime = dueTime,
                endTime = endTime,
                priority = priority,
                estimatedMinutes = estimatedMinutes,
                category = category,
                recurrenceFrequency = recurrence,
                daysOfWeekMask = daysOfWeekMask,
                goalId = goalId,
                reminderMode = reminderMode
            )
            if (saved != null) {
                alarmScheduler.scheduleTaskReminder(saved.first, saved.second)
            } else {
                alarmScheduler.cancelTaskReminder(existingTask.id)
            }
        }
    }

    fun toggleTask(taskId: String, date: LocalDate) {
        viewModelScope.launch {
            val snapshot = repository.captureTaskUndoSnapshot(taskId, date)
            val wasCompleted = snapshot?.let {
                if (it.task.recurrenceRuleId != null) {
                    it.previousLog?.status == com.example.data.model.TaskLogStatus.COMPLETED
                } else {
                    it.task.isCompleted
                }
            } ?: false
            repository.toggleTaskForDate(taskId, date)
            repository.getTaskWithRecurrenceById(taskId)?.let { (task, rule) ->
                alarmScheduler.scheduleTaskReminder(task, rule)
            }
            if (snapshot != null) {
                _events.emit(
                    UdayaEvent.TaskUndoAvailable(
                        messageType = if (wasCompleted) TaskUndoMessage.REOPENED else TaskUndoMessage.COMPLETED,
                        snapshot = snapshot
                    )
                )
            }
        }
    }

    fun skipTask(taskId: String, date: LocalDate, reason: String) {
        viewModelScope.launch {
            val snapshot = repository.captureTaskUndoSnapshot(taskId, date)
            repository.skipTaskForDate(taskId, date, reason)
            repository.getTaskWithRecurrenceById(taskId)?.let { (task, rule) ->
                alarmScheduler.scheduleTaskReminder(task, rule)
            }
            if (snapshot != null) {
                _events.emit(
                    UdayaEvent.TaskUndoAvailable(
                        messageType = TaskUndoMessage.SKIPPED,
                        snapshot = snapshot
                    )
                )
            }
        }
    }

    fun unskipTask(taskId: String, date: LocalDate) {
        viewModelScope.launch {
            repository.unskipTaskForDate(taskId, date)
            repository.getTaskWithRecurrenceById(taskId)?.let { (task, rule) ->
                alarmScheduler.scheduleTaskReminder(task, rule)
            }
        }
    }

    fun setTaskArchived(taskId: String, archived: Boolean) {
        viewModelScope.launch {
            val snapshot = if (archived) repository.captureTaskUndoSnapshot(taskId, LocalDate.now()) else null
            repository.setTaskArchived(taskId, archived)
            if (archived) {
                alarmScheduler.cancelTaskReminder(taskId)
            } else {
                repository.getTaskWithRecurrenceById(taskId)?.let { (task, rule) ->
                    alarmScheduler.scheduleTaskReminder(task, rule)
                }
            }
            if (snapshot != null && archived) {
                _events.emit(
                    UdayaEvent.TaskUndoAvailable(
                        messageType = TaskUndoMessage.ARCHIVED,
                        snapshot = snapshot
                    )
                )
            }
        }
    }

    fun undoTaskAction(snapshot: TaskUndoSnapshot) {
        viewModelScope.launch {
            repository.restoreTaskUndoSnapshot(snapshot)
            repository.getTaskWithRecurrenceById(snapshot.task.id)?.let { (task, rule) ->
                alarmScheduler.scheduleTaskReminder(task, rule)
            }
        }
    }

    fun reorderTasks(orderedIds: List<String>) {
        viewModelScope.launch {
            repository.reorderTasks(orderedIds)
        }
    }

    fun deleteTask(taskId: String) {
        viewModelScope.launch {
            alarmScheduler.cancelTaskReminder(taskId)
            repository.deleteTask(taskId)
        }
    }

    // --- Habits CRUD + AlarmManager Reminders ---
    fun createHabit(
        title: String,
        description: String,
        targetCount: Int,
        unit: String,
        frequency: HabitFrequency,
        targetDaysPerWeek: Int = 7,
        daysOfWeekMask: Int = 127,
        reminderTime: LocalTime? = null,
        reminderMode: ReminderMode = if (reminderTime != null) ReminderMode.NOTIFICATION else ReminderMode.OFF
    ) {
        viewModelScope.launch {
            val saved = repository.createHabit(
                title = title,
                description = description,
                targetCount = targetCount,
                unit = unit,
                frequency = frequency,
                targetDaysPerWeek = targetDaysPerWeek,
                daysOfWeekMask = daysOfWeekMask,
                reminderTime = reminderTime,
                reminderMode = reminderMode
            )
            if (saved != null) {
                // Cancel any legacy WorkManager reminder so AlarmScheduler owns per-habit scheduling cleanly
                reminderScheduler.cancelHabitReminder(saved.id)
                alarmScheduler.scheduleHabitReminder(saved)
            }
        }
    }

    fun updateHabit(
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
    ) {
        viewModelScope.launch {
            reminderScheduler.cancelHabitReminder(existing.id)
            val saved = repository.updateHabit(
                existing = existing,
                title = title,
                description = description,
                targetCount = targetCount,
                unit = unit,
                frequency = frequency,
                targetDaysPerWeek = targetDaysPerWeek,
                daysOfWeekMask = daysOfWeekMask,
                reminderTime = reminderTime,
                reminderMode = reminderMode
            )
            if (saved != null) {
                alarmScheduler.scheduleHabitReminder(saved)
            } else {
                alarmScheduler.cancelHabitReminder(existing.id)
            }
        }
    }

    fun incrementHabit(habitId: String, date: LocalDate, delta: Int = 1) {
        viewModelScope.launch {
            repository.incrementHabit(habitId, date, delta)
            repository.getHabitById(habitId)?.let { alarmScheduler.scheduleHabitReminder(it) }
        }
    }

    fun toggleHabit(habitId: String, date: LocalDate) {
        viewModelScope.launch {
            repository.toggleHabit(habitId, date)
            repository.getHabitById(habitId)?.let { alarmScheduler.scheduleHabitReminder(it) }
        }
    }

    fun setHabitArchived(habitId: String, archived: Boolean) {
        viewModelScope.launch {
            repository.setHabitArchived(habitId, archived)
            reminderScheduler.cancelHabitReminder(habitId)
            if (archived) {
                alarmScheduler.cancelHabitReminder(habitId)
            } else {
                repository.getHabitById(habitId)?.let { alarmScheduler.scheduleHabitReminder(it) }
            }
        }
    }

    fun deleteHabit(habitId: String) {
        viewModelScope.launch {
            reminderScheduler.cancelHabitReminder(habitId)
            alarmScheduler.cancelHabitReminder(habitId)
            repository.deleteHabit(habitId)
        }
    }

    // --- Goals ---
    fun createGoal(
        title: String,
        description: String,
        category: String,
        targetDate: LocalDate?,
        firstMilestone: String?,
        horizonDays: Int = 30
    ) {
        viewModelScope.launch {
            repository.createGoal(
                title = title,
                description = description,
                category = category,
                targetDate = targetDate,
                horizonDays = horizonDays,
                firstMilestoneTitle = firstMilestone
            )
        }
    }

    fun updateGoal(
        existing: GoalEntity,
        title: String,
        description: String,
        category: String,
        horizonDays: Int,
        targetDate: LocalDate?
    ) {
        viewModelScope.launch {
            repository.updateGoal(existing, title, description, category, horizonDays, targetDate)
        }
    }

    fun setGoalArchived(goalId: String, archived: Boolean) {
        viewModelScope.launch { repository.setGoalArchived(goalId, archived) }
    }

    fun saveGoalWeeklyReview(goalId: String, note: String) {
        viewModelScope.launch { repository.saveGoalWeeklyReview(goalId, note) }
    }

    fun linkTaskToGoal(taskId: String, goalId: String?) {
        viewModelScope.launch { repository.linkTaskToGoal(taskId, goalId) }
    }

    fun addMilestone(goalId: String, title: String) {
        viewModelScope.launch { repository.addMilestone(goalId, title) }
    }

    fun toggleMilestone(milestoneId: String) {
        viewModelScope.launch { repository.toggleMilestone(milestoneId) }
    }

    fun deleteMilestone(milestoneId: String) {
        viewModelScope.launch { repository.deleteMilestone(milestoneId) }
    }

    fun deleteGoal(goalId: String) {
        viewModelScope.launch { repository.deleteGoal(goalId) }
    }

    // --- Smart Routine Suggestions (100% Offline, User-Approved Only) ---
    fun applySuggestionShorter(suggestion: RoutineSuggestion) {
        viewModelScope.launch {
            val task = suggestion.task.task
            val saved = repository.updateTask(
                existingTask = task,
                title = task.title,
                notes = task.notes,
                dueDate = task.dueDate,
                dueTime = task.dueTime,
                endTime = task.dueTime?.plusMinutes(suggestion.suggestedMinutes.toLong()),
                priority = task.priority,
                estimatedMinutes = suggestion.suggestedMinutes,
                category = task.category,
                recurrenceFrequency = suggestion.task.recurrenceRule?.frequency,
                daysOfWeekMask = suggestion.task.recurrenceRule?.daysOfWeekMask ?: 127,
                reminderMode = task.reminderMode
            )
            saved?.let { alarmScheduler.scheduleTaskReminder(it.first, it.second) }
            preferencesRepository.dismissSuggestionKey(suggestion.key)
        }
    }

    fun applySuggestionMoveSlot(suggestion: RoutineSuggestion) {
        viewModelScope.launch {
            val task = suggestion.task.task
            val newStart = UdayaRepository.defaultStartTimeFor(suggestion.suggestedNextSlot)
            val newEnd = newStart.plusMinutes(task.estimatedMinutes.toLong().coerceAtLeast(5))
            val saved = repository.updateTask(
                existingTask = task,
                title = task.title,
                notes = task.notes,
                dueDate = task.dueDate,
                dueTime = newStart,
                endTime = newEnd,
                priority = task.priority,
                estimatedMinutes = task.estimatedMinutes,
                category = task.category,
                recurrenceFrequency = suggestion.task.recurrenceRule?.frequency,
                daysOfWeekMask = suggestion.task.recurrenceRule?.daysOfWeekMask ?: 127,
                reminderMode = task.reminderMode
            )
            saved?.let { alarmScheduler.scheduleTaskReminder(it.first, it.second) }
            preferencesRepository.dismissSuggestionKey(suggestion.key)
        }
    }

    fun applySuggestionSplit(suggestion: RoutineSuggestion, part1Title: String, part2Title: String) {
        viewModelScope.launch {
            val task = suggestion.task.task
            val halfMinutes = (task.estimatedMinutes / 2).coerceAtLeast(5)
            val rule = suggestion.task.recurrenceRule
            val saved1 = repository.updateTask(
                existingTask = task,
                title = part1Title,
                notes = task.notes,
                dueDate = task.dueDate,
                dueTime = task.dueTime,
                endTime = task.dueTime?.plusMinutes(halfMinutes.toLong()),
                priority = task.priority,
                estimatedMinutes = halfMinutes,
                category = task.category,
                recurrenceFrequency = rule?.frequency,
                daysOfWeekMask = rule?.daysOfWeekMask ?: 127,
                reminderMode = task.reminderMode
            )
            val saved2 = repository.createTask(
                title = part2Title,
                notes = task.notes,
                dueDate = task.dueDate ?: LocalDate.now(ZoneId.systemDefault()),
                dueTime = task.dueTime?.plusMinutes(halfMinutes.toLong()),
                endTime = task.dueTime?.plusMinutes((halfMinutes * 2).toLong()),
                priority = task.priority,
                estimatedMinutes = halfMinutes,
                category = task.category,
                recurrenceFrequency = rule?.frequency,
                daysOfWeekMask = rule?.daysOfWeekMask ?: 127,
                reminderMode = task.reminderMode
            )
            saved1?.let { alarmScheduler.scheduleTaskReminder(it.first, it.second) }
            saved2?.let { alarmScheduler.scheduleTaskReminder(it.first, it.second) }
            preferencesRepository.dismissSuggestionKey(suggestion.key)
        }
    }

    fun dismissSuggestion(key: String) {
        viewModelScope.launch { preferencesRepository.dismissSuggestionKey(key) }
    }

    // --- Reflections ---
    fun saveReflection(
        date: LocalDate,
        mood: Int,
        energy: Int,
        gratitude: String,
        highlights: String,
        tomorrowFocus: String,
        dailyWins: String = "",
        tomorrowTop3: String = ""
    ) {
        viewModelScope.launch {
            repository.saveReflection(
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
    }

    // --- Focus Mode (SystemClock.elapsedRealtime backed) ---
    fun selectFocusPreset(mode: FocusMode) {
        val current = _focusTimer.value
        if (current.isRunning) return
        val minutes = if (mode == FocusMode.CUSTOM) current.customMinutes else mode.durationMinutes
        _focusTimer.value = current.copy(
            mode = mode,
            targetSeconds = minutes.coerceIn(1, 180) * 60,
            accumulatedElapsedMs = 0L,
            runStartElapsedMs = null,
            startedAtInstant = null,
            sessionSaved = false
        )
    }

    fun setFocusCustomMinutes(minutes: Int) {
        val current = _focusTimer.value
        if (current.isRunning) return
        val clamped = minutes.coerceIn(1, 180)
        _focusTimer.value = current.copy(
            mode = FocusMode.CUSTOM,
            customMinutes = clamped,
            targetSeconds = clamped * 60,
            accumulatedElapsedMs = 0L,
            runStartElapsedMs = null,
            startedAtInstant = null,
            sessionSaved = false
        )
    }

    fun setFocusLinkedTask(taskId: String?) {
        _focusTimer.value = _focusTimer.value.copy(linkedTaskId = taskId)
    }

    fun startOrResumeFocus() {
        val current = _focusTimer.value
        if (current.isRunning || current.remainingSeconds() <= 0) return
        val nowElapsed = SystemClock.elapsedRealtime()
        _focusTimer.value = current.copy(
            isRunning = true,
            runStartElapsedMs = nowElapsed,
            startedAtInstant = current.startedAtInstant ?: Instant.now(),
            sessionSaved = false
        )
    }

    fun pauseFocus() {
        val current = _focusTimer.value
        if (!current.isRunning) return
        val nowElapsed = SystemClock.elapsedRealtime()
        val delta = current.runStartElapsedMs?.let { (nowElapsed - it).coerceAtLeast(0L) } ?: 0L
        _focusTimer.value = current.copy(
            isRunning = false,
            accumulatedElapsedMs = current.accumulatedElapsedMs + delta,
            runStartElapsedMs = null
        )
    }

    fun resetFocus() {
        val current = _focusTimer.value
        _focusTimer.value = FocusTimerUiState(
            mode = current.mode,
            customMinutes = current.customMinutes,
            targetSeconds = current.targetSeconds,
            linkedTaskId = current.linkedTaskId
        )
    }

    fun checkAndCompleteFocusIfDue() {
        val current = _focusTimer.value
        if (!current.isRunning || current.sessionSaved) return
        val nowElapsed = SystemClock.elapsedRealtime()
        val elapsedSec = current.currentElapsedSeconds(nowElapsed)
        if (elapsedSec >= current.targetSeconds) {
            val start = current.startedAtInstant ?: Instant.now().minusSeconds(current.targetSeconds.toLong())
            _focusTimer.value = current.copy(
                isRunning = false,
                accumulatedElapsedMs = current.targetSeconds * 1_000L,
                runStartElapsedMs = null,
                sessionSaved = true
            )
            viewModelScope.launch {
                repository.recordFocusSession(
                    mode = current.mode,
                    durationSeconds = current.targetSeconds,
                    targetSeconds = current.targetSeconds,
                    startedAt = start,
                    completed = true,
                    taskId = current.linkedTaskId
                )
            }
        }
    }

    fun savePartialFocusSession() {
        val current = _focusTimer.value
        val nowElapsed = SystemClock.elapsedRealtime()
        val elapsedSec = current.currentElapsedSeconds(nowElapsed)
        if (elapsedSec < 30 || current.sessionSaved) return
        val start = current.startedAtInstant ?: Instant.now().minusSeconds(elapsedSec.toLong())
        _focusTimer.value = current.copy(
            isRunning = false,
            accumulatedElapsedMs = elapsedSec * 1_000L,
            runStartElapsedMs = null,
            sessionSaved = true
        )
        viewModelScope.launch {
            repository.recordFocusSession(
                mode = current.mode,
                durationSeconds = elapsedSec,
                targetSeconds = current.targetSeconds,
                startedAt = start,
                completed = elapsedSec >= current.targetSeconds,
                taskId = current.linkedTaskId
            )
        }
    }

    fun recordFocusSession(
        mode: FocusMode,
        durationSeconds: Int,
        targetSeconds: Int,
        startedAt: Instant,
        completed: Boolean,
        taskId: String? = null
    ) {
        viewModelScope.launch {
            repository.recordFocusSession(
                mode = mode,
                durationSeconds = durationSeconds,
                targetSeconds = targetSeconds,
                startedAt = startedAt,
                completed = completed,
                taskId = taskId
            )
        }
    }

    // --- Preferences ---
    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { preferencesRepository.setThemeMode(mode) }
    }

    fun setDynamicColor(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setDynamicColor(enabled) }
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch { preferencesRepository.setLanguage(language) }
    }

    fun setDisplayName(name: String) {
        viewModelScope.launch { preferencesRepository.setDisplayName(name) }
    }

    fun setMorningReminder(enabled: Boolean, hour: Int = 7, minute: Int = 0) {
        viewModelScope.launch {
            preferencesRepository.setMorningReminder(enabled, hour, minute)
            if (enabled) {
                reminderScheduler.scheduleMorningReminder(hour, minute)
            } else {
                reminderScheduler.cancelMorningReminder()
            }
        }
    }

    fun setQuietHours(enabled: Boolean, startMinutes: Int, endMinutes: Int) {
        viewModelScope.launch {
            preferencesRepository.setQuietHours(enabled, startMinutes, endMinutes)
        }
    }

    fun setAllowAlarmsDuringQuietHours(allow: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setAllowAlarmsDuringQuietHours(allow)
        }
    }

    suspend fun exportBackupJson(): String = backupRepository.exportJson(uiState.value.preferences)

    fun validateBackupJson(raw: String): BackupValidationResult = UdayaBackupCodec.decodeAndValidate(raw)

    fun importBackupPayload(payload: UdayaBackupPayload, onComplete: (Boolean) -> Unit) {
        viewModelScope.launch {
            val ok = runCatching {
                alarmScheduler.cancelAllAlarms()
                backupRepository.importPayload(payload)
                alarmScheduler.rescheduleAllFromDatabase()
            }.isSuccess
            onComplete(ok)
        }
    }

    fun deleteAllLocalData(onComplete: () -> Unit) {
        viewModelScope.launch {
            reminderScheduler.cancelAllReminders()
            alarmScheduler.cancelAllAlarms()
            backupRepository.deleteAllData()
            resetFocus()
            onComplete()
        }
    }
}
