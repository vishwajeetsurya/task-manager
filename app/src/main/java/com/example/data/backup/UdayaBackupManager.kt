package com.example.data.backup

import androidx.room.withTransaction
import com.example.data.local.UdayaDatabase
import com.example.data.local.entity.DailyReflectionEntity
import com.example.data.local.entity.FocusSessionEntity
import com.example.data.local.entity.GoalEntity
import com.example.data.local.entity.HabitEntity
import com.example.data.local.entity.HabitLogEntity
import com.example.data.local.entity.MilestoneEntity
import com.example.data.local.entity.RecurrenceRuleEntity
import com.example.data.local.entity.TaskEntity
import com.example.data.local.entity.TaskLogEntity
import com.example.data.model.AppLanguage
import com.example.data.model.FocusMode
import com.example.data.model.GoalStatus
import com.example.data.model.HabitFrequency
import com.example.data.model.RecurrenceFrequency
import com.example.data.model.ReminderMode
import com.example.data.model.TaskLogStatus
import com.example.data.model.TaskPriority
import com.example.data.model.ThemeMode
import com.example.data.preferences.UserPreferences
import com.example.data.preferences.UserPreferencesRepository
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class UdayaBackupPayload(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val exportedAtEpochMs: Long,
    val appId: String = "com.udaya.habittracker",
    val recurrenceRules: List<RecurrenceRuleDto> = emptyList(),
    val tasks: List<TaskDto> = emptyList(),
    val taskLogs: List<TaskLogDto> = emptyList(),
    val habits: List<HabitDto> = emptyList(),
    val habitLogs: List<HabitLogDto> = emptyList(),
    val goals: List<GoalDto> = emptyList(),
    val milestones: List<MilestoneDto> = emptyList(),
    val focusSessions: List<FocusSessionDto> = emptyList(),
    val dailyReflections: List<DailyReflectionDto> = emptyList(),
    val preferences: PreferencesDto = PreferencesDto()
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
        const val MIN_SUPPORTED_VERSION = 1
    }
}

@Serializable
data class RecurrenceRuleDto(
    val id: String,
    val frequency: String,
    val interval: Int = 1,
    val daysOfWeekMask: Int = 127,
    val startDate: String,
    val endDate: String? = null,
    val createdAtEpochMs: Long
)

@Serializable
data class TaskDto(
    val id: String,
    val title: String,
    val notes: String = "",
    val dueDate: String? = null,
    val dueTime: String? = null,
    val endTime: String? = null,
    val priority: String = TaskPriority.MEDIUM.name,
    val estimatedMinutes: Int = 15,
    val category: String = "",
    val recurrenceRuleId: String? = null,
    val goalId: String? = null,
    val isCompleted: Boolean = false,
    val isArchived: Boolean = false,
    val reminderMode: String = ReminderMode.OFF.name,
    val sortOrder: Int = 0,
    val completedAtEpochMs: Long? = null,
    val zoneId: String = ZoneId.systemDefault().id,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long
)

@Serializable
data class TaskLogDto(
    val id: String,
    val taskId: String,
    val occurrenceDate: String,
    val status: String,
    val completedAtEpochMs: Long,
    val note: String = "",
    val zoneId: String = ZoneId.systemDefault().id
)

@Serializable
data class HabitDto(
    val id: String,
    val title: String,
    val description: String = "",
    val targetCount: Int = 1,
    val unit: String = "times",
    val frequency: String = HabitFrequency.DAILY.name,
    val targetDaysPerWeek: Int = 7,
    val daysOfWeekMask: Int = 127,
    val reminderTime: String? = null,
    val reminderMode: String = ReminderMode.OFF.name,
    val colorHex: String = "#123B35",
    val iconName: String = "spa",
    val isArchived: Boolean = false,
    val sortOrder: Int = 0,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long
)

@Serializable
data class HabitLogDto(
    val id: String,
    val habitId: String,
    val date: String,
    val completedCount: Int,
    val isCompleted: Boolean,
    val note: String = "",
    val loggedAtEpochMs: Long,
    val zoneId: String = ZoneId.systemDefault().id
)

@Serializable
data class GoalDto(
    val id: String,
    val title: String,
    val description: String = "",
    val category: String = "",
    val targetDate: String? = null,
    val horizonDays: Int = 30,
    val weeklyReviewNote: String = "",
    val colorHex: String = "#123B35",
    val status: String = GoalStatus.ACTIVE.name,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long
)

@Serializable
data class MilestoneDto(
    val id: String,
    val goalId: String,
    val title: String,
    val dueDate: String? = null,
    val isCompleted: Boolean = false,
    val completedAtEpochMs: Long? = null,
    val sortOrder: Int = 0,
    val createdAtEpochMs: Long
)

@Serializable
data class FocusSessionDto(
    val id: String,
    val taskId: String? = null,
    val habitId: String? = null,
    val durationSeconds: Int,
    val targetSeconds: Int,
    val mode: String = FocusMode.POMODORO.name,
    val startedAtEpochMs: Long,
    val endedAtEpochMs: Long,
    val date: String,
    val zoneId: String = ZoneId.systemDefault().id,
    val completed: Boolean = true
)

@Serializable
data class DailyReflectionDto(
    val id: String,
    val date: String,
    val mood: Int = 3,
    val energy: Int = 3,
    val gratitudeText: String = "",
    val highlightsText: String = "",
    val tomorrowFocusText: String = "",
    val dailyWinsText: String = "",
    val tomorrowTop3Text: String = "",
    val zoneId: String = ZoneId.systemDefault().id,
    val updatedAtEpochMs: Long
)

@Serializable
data class PreferencesDto(
    val displayName: String = "",
    val primaryGoal: String = "",
    val themeMode: String = ThemeMode.SYSTEM.name,
    val dynamicColor: Boolean = false,
    val language: String = AppLanguage.SYSTEM.name,
    val quietHoursEnabled: Boolean = false,
    val quietHoursStartMinutes: Int = 22 * 60,
    val quietHoursEndMinutes: Int = 7 * 60,
    val allowAlarmsDuringQuietHours: Boolean = true
)

sealed interface BackupValidationResult {
    data class Valid(val payload: UdayaBackupPayload) : BackupValidationResult
    data class Invalid(val reason: String) : BackupValidationResult
}

object UdayaBackupCodec {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encode(payload: UdayaBackupPayload): String = json.encodeToString(payload)

    fun decodeAndValidate(raw: String): BackupValidationResult {
        if (raw.isBlank()) return BackupValidationResult.Invalid("Empty backup file")
        val payload = runCatching { json.decodeFromString<UdayaBackupPayload>(raw) }
            .getOrElse { return BackupValidationResult.Invalid(it.message ?: "Malformed JSON") }

        if (payload.schemaVersion < UdayaBackupPayload.MIN_SUPPORTED_VERSION ||
            payload.schemaVersion > UdayaBackupPayload.CURRENT_SCHEMA_VERSION
        ) {
            return BackupValidationResult.Invalid("Unsupported schema version: ${payload.schemaVersion}")
        }
        return BackupValidationResult.Valid(payload)
    }

    fun RecurrenceRuleEntity.toDto() = RecurrenceRuleDto(
        id = id,
        frequency = frequency.name,
        interval = interval,
        daysOfWeekMask = daysOfWeekMask,
        startDate = startDate.toString(),
        endDate = endDate?.toString(),
        createdAtEpochMs = createdAt.toEpochMilli()
    )

    fun RecurrenceRuleDto.toEntity() = RecurrenceRuleEntity(
        id = id,
        frequency = enumOrDefault(frequency, RecurrenceFrequency.DAILY),
        interval = interval.coerceAtLeast(1),
        daysOfWeekMask = daysOfWeekMask,
        startDate = LocalDate.parse(startDate),
        endDate = endDate?.let { LocalDate.parse(it) },
        createdAt = Instant.ofEpochMilli(createdAtEpochMs)
    )

    fun TaskEntity.toDto() = TaskDto(
        id = id,
        title = title,
        notes = notes,
        dueDate = dueDate?.toString(),
        dueTime = dueTime?.toString(),
        endTime = endTime?.toString(),
        priority = priority.name,
        estimatedMinutes = estimatedMinutes,
        category = category,
        recurrenceRuleId = recurrenceRuleId,
        goalId = goalId,
        isCompleted = isCompleted,
        isArchived = isArchived,
        reminderMode = reminderMode.name,
        sortOrder = sortOrder,
        completedAtEpochMs = completedAt?.toEpochMilli(),
        zoneId = zoneId.id,
        createdAtEpochMs = createdAt.toEpochMilli(),
        updatedAtEpochMs = updatedAt.toEpochMilli()
    )

    fun TaskDto.toEntity() = TaskEntity(
        id = id,
        title = title,
        notes = notes,
        dueDate = dueDate?.let { LocalDate.parse(it) },
        dueTime = dueTime?.let { LocalTime.parse(it) },
        endTime = endTime?.let { LocalTime.parse(it) },
        priority = enumOrDefault(priority, TaskPriority.MEDIUM),
        estimatedMinutes = estimatedMinutes.coerceAtLeast(1),
        category = category,
        recurrenceRuleId = recurrenceRuleId,
        goalId = goalId,
        isCompleted = isCompleted,
        isArchived = isArchived,
        reminderMode = enumOrDefault(reminderMode, ReminderMode.OFF),
        sortOrder = sortOrder,
        completedAt = completedAtEpochMs?.let { Instant.ofEpochMilli(it) },
        zoneId = safeZoneId(zoneId),
        createdAt = Instant.ofEpochMilli(createdAtEpochMs),
        updatedAt = Instant.ofEpochMilli(updatedAtEpochMs)
    )

    fun TaskLogEntity.toDto() = TaskLogDto(
        id = id,
        taskId = taskId,
        occurrenceDate = occurrenceDate.toString(),
        status = status.name,
        completedAtEpochMs = completedAt.toEpochMilli(),
        note = note,
        zoneId = zoneId.id
    )

    fun TaskLogDto.toEntity() = TaskLogEntity(
        id = id,
        taskId = taskId,
        occurrenceDate = LocalDate.parse(occurrenceDate),
        status = enumOrDefault(status, TaskLogStatus.COMPLETED),
        completedAt = Instant.ofEpochMilli(completedAtEpochMs),
        note = note,
        zoneId = safeZoneId(zoneId)
    )

    fun HabitEntity.toDto() = HabitDto(
        id = id,
        title = title,
        description = description,
        targetCount = targetCount,
        unit = unit,
        frequency = frequency.name,
        targetDaysPerWeek = targetDaysPerWeek,
        daysOfWeekMask = daysOfWeekMask,
        reminderTime = reminderTime?.toString(),
        reminderMode = reminderMode.name,
        colorHex = colorHex,
        iconName = iconName,
        isArchived = isArchived,
        sortOrder = sortOrder,
        createdAtEpochMs = createdAt.toEpochMilli(),
        updatedAtEpochMs = updatedAt.toEpochMilli()
    )

    fun HabitDto.toEntity() = HabitEntity(
        id = id,
        title = title,
        description = description,
        targetCount = targetCount.coerceAtLeast(1),
        unit = unit,
        frequency = enumOrDefault(frequency, HabitFrequency.DAILY),
        targetDaysPerWeek = targetDaysPerWeek.coerceIn(1, 7),
        daysOfWeekMask = daysOfWeekMask,
        reminderTime = reminderTime?.let { LocalTime.parse(it) },
        reminderMode = enumOrDefault(reminderMode, ReminderMode.OFF),
        colorHex = colorHex,
        iconName = iconName,
        isArchived = isArchived,
        sortOrder = sortOrder,
        createdAt = Instant.ofEpochMilli(createdAtEpochMs),
        updatedAt = Instant.ofEpochMilli(updatedAtEpochMs)
    )

    fun HabitLogEntity.toDto() = HabitLogDto(
        id = id,
        habitId = habitId,
        date = date.toString(),
        completedCount = completedCount,
        isCompleted = isCompleted,
        note = note,
        loggedAtEpochMs = loggedAt.toEpochMilli(),
        zoneId = zoneId.id
    )

    fun HabitLogDto.toEntity() = HabitLogEntity(
        id = id,
        habitId = habitId,
        date = LocalDate.parse(date),
        completedCount = completedCount.coerceAtLeast(0),
        isCompleted = isCompleted,
        note = note,
        loggedAt = Instant.ofEpochMilli(loggedAtEpochMs),
        zoneId = safeZoneId(zoneId)
    )

    fun GoalEntity.toDto() = GoalDto(
        id = id,
        title = title,
        description = description,
        category = category,
        targetDate = targetDate?.toString(),
        horizonDays = horizonDays,
        weeklyReviewNote = weeklyReviewNote,
        colorHex = colorHex,
        status = status.name,
        createdAtEpochMs = createdAt.toEpochMilli(),
        updatedAtEpochMs = updatedAt.toEpochMilli()
    )

    fun GoalDto.toEntity() = GoalEntity(
        id = id,
        title = title,
        description = description,
        category = category,
        targetDate = targetDate?.let { LocalDate.parse(it) },
        horizonDays = horizonDays,
        weeklyReviewNote = weeklyReviewNote,
        colorHex = colorHex,
        status = enumOrDefault(status, GoalStatus.ACTIVE),
        createdAt = Instant.ofEpochMilli(createdAtEpochMs),
        updatedAt = Instant.ofEpochMilli(updatedAtEpochMs)
    )

    fun MilestoneEntity.toDto() = MilestoneDto(
        id = id,
        goalId = goalId,
        title = title,
        dueDate = dueDate?.toString(),
        isCompleted = isCompleted,
        completedAtEpochMs = completedAt?.toEpochMilli(),
        sortOrder = sortOrder,
        createdAtEpochMs = createdAt.toEpochMilli()
    )

    fun MilestoneDto.toEntity() = MilestoneEntity(
        id = id,
        goalId = goalId,
        title = title,
        dueDate = dueDate?.let { LocalDate.parse(it) },
        isCompleted = isCompleted,
        completedAt = completedAtEpochMs?.let { Instant.ofEpochMilli(it) },
        sortOrder = sortOrder,
        createdAt = Instant.ofEpochMilli(createdAtEpochMs)
    )

    fun FocusSessionEntity.toDto() = FocusSessionDto(
        id = id,
        taskId = taskId,
        habitId = habitId,
        durationSeconds = durationSeconds,
        targetSeconds = targetSeconds,
        mode = mode.name,
        startedAtEpochMs = startedAt.toEpochMilli(),
        endedAtEpochMs = endedAt.toEpochMilli(),
        date = date.toString(),
        zoneId = zoneId.id,
        completed = completed
    )

    fun FocusSessionDto.toEntity() = FocusSessionEntity(
        id = id,
        taskId = taskId,
        habitId = habitId,
        durationSeconds = durationSeconds.coerceAtLeast(1),
        targetSeconds = targetSeconds.coerceAtLeast(1),
        mode = enumOrDefault(mode, FocusMode.POMODORO),
        startedAt = Instant.ofEpochMilli(startedAtEpochMs),
        endedAt = Instant.ofEpochMilli(endedAtEpochMs),
        date = LocalDate.parse(date),
        zoneId = safeZoneId(zoneId),
        completed = completed
    )

    fun DailyReflectionEntity.toDto() = DailyReflectionDto(
        id = id,
        date = date.toString(),
        mood = mood,
        energy = energy,
        gratitudeText = gratitudeText,
        highlightsText = highlightsText,
        tomorrowFocusText = tomorrowFocusText,
        dailyWinsText = dailyWinsText,
        tomorrowTop3Text = tomorrowTop3Text,
        zoneId = zoneId.id,
        updatedAtEpochMs = updatedAt.toEpochMilli()
    )

    fun DailyReflectionDto.toEntity() = DailyReflectionEntity(
        id = id,
        date = LocalDate.parse(date),
        mood = mood.coerceIn(1, 5),
        energy = energy.coerceIn(1, 5),
        gratitudeText = gratitudeText,
        highlightsText = highlightsText,
        tomorrowFocusText = tomorrowFocusText,
        dailyWinsText = dailyWinsText,
        tomorrowTop3Text = tomorrowTop3Text,
        zoneId = safeZoneId(zoneId),
        updatedAt = Instant.ofEpochMilli(updatedAtEpochMs)
    )

    private inline fun <reified T : Enum<T>> enumOrDefault(value: String, default: T): T =
        runCatching { enumValueOf<T>(value) }.getOrDefault(default)

    private fun safeZoneId(id: String): ZoneId =
        runCatching { ZoneId.of(id) }.getOrDefault(ZoneId.systemDefault())
}

@Singleton
class UdayaBackupRepository @Inject constructor(
    private val database: UdayaDatabase,
    private val preferencesRepository: UserPreferencesRepository
) {
    suspend fun exportJson(currentPrefs: UserPreferences): String {
        val payload = buildPayload(currentPrefs)
        return UdayaBackupCodec.encode(payload)
    }

    suspend fun buildPayload(currentPrefs: UserPreferences): UdayaBackupPayload = with(UdayaBackupCodec) {
        val rules = database.taskDao().getAllRecurrenceRules().map { it.toDto() }
        val tasks = database.taskDao().getAllTasks().map { it.toDto() }
        val taskLogs = database.taskDao().getAllTaskLogs().map { it.toDto() }
        val habits = database.habitDao().getAllHabits().map { it.toDto() }
        val habitLogs = database.habitDao().getAllHabitLogs().map { it.toDto() }
        val goals = database.goalDao().getAllGoals().map { it.toDto() }
        val milestones = database.goalDao().getAllMilestones().map { it.toDto() }
        val sessions = database.focusDao().getAllSessions().map { it.toDto() }
        val reflections = database.reflectionDao().getAllReflections().map { it.toDto() }

        UdayaBackupPayload(
            schemaVersion = UdayaBackupPayload.CURRENT_SCHEMA_VERSION,
            exportedAtEpochMs = System.currentTimeMillis(),
            recurrenceRules = rules,
            tasks = tasks,
            taskLogs = taskLogs,
            habits = habits,
            habitLogs = habitLogs,
            goals = goals,
            milestones = milestones,
            focusSessions = sessions,
            dailyReflections = reflections,
            preferences = PreferencesDto(
                displayName = currentPrefs.displayName,
                primaryGoal = currentPrefs.primaryGoal,
                themeMode = currentPrefs.themeMode.name,
                dynamicColor = currentPrefs.dynamicColor,
                language = currentPrefs.language.name,
                quietHoursEnabled = currentPrefs.quietHoursEnabled,
                quietHoursStartMinutes = currentPrefs.quietHoursStartMinutes,
                quietHoursEndMinutes = currentPrefs.quietHoursEndMinutes,
                allowAlarmsDuringQuietHours = currentPrefs.allowAlarmsDuringQuietHours
            )
        )
    }

    /** Atomically replaces local Room records with validated backup payload. */
    suspend fun importPayload(payload: UdayaBackupPayload) = with(UdayaBackupCodec) {
        database.withTransaction {
            database.clearAllTables()

            val taskDao = database.taskDao()
            payload.recurrenceRules.forEach { taskDao.insertRecurrenceRule(it.toEntity()) }
            val ruleIds = payload.recurrenceRules.map { it.id }.toSet()
            payload.tasks.forEach { dto ->
                val sanitized = if (dto.recurrenceRuleId != null && dto.recurrenceRuleId !in ruleIds) {
                    dto.copy(recurrenceRuleId = null)
                } else dto
                taskDao.insertTask(sanitized.toEntity())
            }
            val taskIds = payload.tasks.map { it.id }.toSet()
            payload.taskLogs.filter { it.taskId in taskIds }.forEach { taskDao.upsertTaskLog(it.toEntity()) }

            val habitDao = database.habitDao()
            payload.habits.forEach { habitDao.insertHabit(it.toEntity()) }
            val habitIds = payload.habits.map { it.id }.toSet()
            payload.habitLogs.filter { it.habitId in habitIds }.forEach { habitDao.upsertHabitLog(it.toEntity()) }

            val goalDao = database.goalDao()
            payload.goals.forEach { goalDao.insertGoal(it.toEntity()) }
            val goalIds = payload.goals.map { it.id }.toSet()
            payload.milestones.filter { it.goalId in goalIds }.forEach { goalDao.insertMilestone(it.toEntity()) }

            val focusDao = database.focusDao()
            payload.focusSessions.forEach { dto ->
                val sanitized = dto.copy(
                    taskId = dto.taskId?.takeIf { it in taskIds },
                    habitId = dto.habitId?.takeIf { it in habitIds }
                )
                focusDao.insertSession(sanitized.toEntity())
            }

            val reflectionDao = database.reflectionDao()
            payload.dailyReflections.forEach { reflectionDao.upsertReflection(it.toEntity()) }
        }

        val p = payload.preferences
        preferencesRepository.setDisplayName(p.displayName)
        preferencesRepository.setOnboardingCompleted(completed = true, primaryGoal = p.primaryGoal)
        runCatching { ThemeMode.valueOf(p.themeMode) }.getOrNull()?.let {
            preferencesRepository.setThemeMode(it)
        }
        preferencesRepository.setDynamicColor(p.dynamicColor)
        runCatching { AppLanguage.valueOf(p.language) }.getOrNull()?.let {
            preferencesRepository.setLanguage(it)
        }
        preferencesRepository.setQuietHours(
            enabled = p.quietHoursEnabled,
            startMinutes = p.quietHoursStartMinutes,
            endMinutes = p.quietHoursEndMinutes
        )
        preferencesRepository.setAllowAlarmsDuringQuietHours(p.allowAlarmsDuringQuietHours)
    }

    suspend fun deleteAllData() {
        database.withTransaction {
            database.clearAllTables()
        }
        preferencesRepository.resetAllData(keepOnboardingDone = true)
    }
}
