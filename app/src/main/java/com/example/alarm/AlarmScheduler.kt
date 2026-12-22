package com.example.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.MainActivity
import com.example.data.local.UdayaDatabase
import com.example.data.local.entity.HabitEntity
import com.example.data.local.entity.RecurrenceRuleEntity
import com.example.data.local.entity.TaskEntity
import com.example.data.model.ReminderMode
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Instant
import java.time.ZonedDateTime
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Reliable AlarmManager scheduler for Daymark.
 * - ReminderMode.ALARM uses AlarmManager.setAlarmClock() (graceful fallback if exact permission denied).
 * - ReminderMode.NOTIFICATION schedules exact/inexact RTC_WAKEUP reminders via AlarmManager.
 */
@Singleton
class AlarmScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val database: UdayaDatabase
) {
    private val alarmManager: AlarmManager
        get() = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    fun scheduleTaskReminder(task: TaskEntity, recurrenceRule: RecurrenceRuleEntity?) {
        cancelTaskReminder(task.id)
        if (task.isArchived || task.reminderMode == ReminderMode.OFF || task.dueTime == null) return
        val triggerMs = AlarmMath.computeNextTaskTriggerEpochMs(
            task = task,
            recurrenceRule = recurrenceRule,
            now = ZonedDateTime.now()
        ) ?: return

        val payload = AlarmPayload(
            itemId = task.id,
            itemType = ITEM_TYPE_TASK,
            title = task.title,
            category = task.category,
            reminderMode = task.reminderMode,
            isSnooze = false
        )
        scheduleInternal(
            requestCode = taskRequestCode(task.id),
            triggerAtMs = triggerMs,
            payload = payload
        )
    }

    fun cancelTaskReminder(taskId: String) {
        cancelInternal(taskRequestCode(taskId))
        cancelInternal(snoozeRequestCode(ITEM_TYPE_TASK, taskId))
    }

    fun scheduleHabitReminder(habit: HabitEntity) {
        cancelHabitReminder(habit.id)
        if (habit.isArchived || habit.reminderMode == ReminderMode.OFF || habit.reminderTime == null) return
        val triggerMs = AlarmMath.computeNextHabitTriggerEpochMs(
            habit = habit,
            now = ZonedDateTime.now()
        ) ?: return

        val payload = AlarmPayload(
            itemId = habit.id,
            itemType = ITEM_TYPE_HABIT,
            title = habit.title,
            category = "",
            reminderMode = habit.reminderMode,
            isSnooze = false
        )
        scheduleInternal(
            requestCode = habitRequestCode(habit.id),
            triggerAtMs = triggerMs,
            payload = payload
        )
    }

    fun cancelHabitReminder(habitId: String) {
        cancelInternal(habitRequestCode(habitId))
        cancelInternal(snoozeRequestCode(ITEM_TYPE_HABIT, habitId))
    }

    fun scheduleSnooze(
        itemId: String,
        itemType: String,
        title: String,
        category: String,
        snoozeMinutes: Int = AlarmMath.DEFAULT_SNOOZE_MINUTES
    ) {
        val triggerMs = AlarmMath.computeSnoozeTriggerEpochMs(
            nowEpochMs = Instant.now().toEpochMilli(),
            snoozeMinutes = snoozeMinutes
        )
        val payload = AlarmPayload(
            itemId = itemId,
            itemType = itemType,
            title = title,
            category = category,
            reminderMode = ReminderMode.ALARM,
            isSnooze = true
        )
        scheduleInternal(
            requestCode = snoozeRequestCode(itemType, itemId),
            triggerAtMs = triggerMs,
            payload = payload
        )
    }

    suspend fun rescheduleAllFromDatabase() {
        val rulesById = database.taskDao().getAllRecurrenceRules().associateBy { it.id }
        val tasks = database.taskDao().getAllTasks()
        tasks.forEach { task ->
            val rule = task.recurrenceRuleId?.let { rulesById[it] }
            scheduleTaskReminder(task, rule)
        }
        val habits = database.habitDao().getAllHabits()
        habits.forEach { habit ->
            scheduleHabitReminder(habit)
        }
    }

    suspend fun cancelAllAlarms() {
        database.taskDao().getAllTasks().forEach { cancelTaskReminder(it.id) }
        database.habitDao().getAllHabits().forEach { cancelHabitReminder(it.id) }
    }

    private fun scheduleInternal(
        requestCode: Int,
        triggerAtMs: Long,
        payload: AlarmPayload
    ) {
        val intent = Intent(context, AlarmTriggerReceiver::class.java).apply {
            action = ACTION_ALARM_FIRED
            putExtra(EXTRA_ITEM_ID, payload.itemId)
            putExtra(EXTRA_ITEM_TYPE, payload.itemType)
            putExtra(EXTRA_TITLE, payload.title)
            putExtra(EXTRA_CATEGORY, payload.category)
            putExtra(EXTRA_REMINDER_MODE, payload.reminderMode.name)
            putExtra(EXTRA_IS_SNOOZE, payload.isSnooze)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }

        runCatching {
            if (payload.reminderMode == ReminderMode.ALARM && canExact) {
                val showIntent = PendingIntent.getActivity(
                    context,
                    requestCode,
                    Intent(context, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    },
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                alarmManager.setAlarmClock(
                    AlarmManager.AlarmClockInfo(triggerAtMs, showIntent),
                    pendingIntent
                )
            } else if (canExact) {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMs,
                    pendingIntent
                )
            } else {
                // Graceful fallback when exact alarm permission is denied
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMs,
                    pendingIntent
                )
            }
        }
    }

    private fun cancelInternal(requestCode: Int) {
        val intent = Intent(context, AlarmTriggerReceiver::class.java).apply {
            action = ACTION_ALARM_FIRED
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pendingIntent != null) {
            runCatching { alarmManager.cancel(pendingIntent) }
            pendingIntent.cancel()
        }
    }

    private data class AlarmPayload(
        val itemId: String,
        val itemType: String,
        val title: String,
        val category: String,
        val reminderMode: ReminderMode,
        val isSnooze: Boolean
    )

    companion object {
        const val ACTION_ALARM_FIRED = "com.udaya.habittracker.action.ALARM_FIRED"
        const val ACTION_DISMISS = "com.udaya.habittracker.action.ALARM_DISMISS"
        const val ACTION_SNOOZE = "com.udaya.habittracker.action.ALARM_SNOOZE"
        const val ACTION_MARK_DONE = "com.udaya.habittracker.action.ALARM_MARK_DONE"

        const val EXTRA_ITEM_ID = "extra_item_id"
        const val EXTRA_ITEM_TYPE = "extra_item_type"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_CATEGORY = "extra_category"
        const val EXTRA_REMINDER_MODE = "extra_reminder_mode"
        const val EXTRA_IS_SNOOZE = "extra_is_snooze"
        const val EXTRA_SNOOZE_MINUTES = "extra_snooze_minutes"

        const val ITEM_TYPE_TASK = "task"
        const val ITEM_TYPE_HABIT = "habit"

        fun taskRequestCode(taskId: String): Int = ("daymark_task:$taskId").hashCode()
        fun habitRequestCode(habitId: String): Int = ("daymark_habit:$habitId").hashCode()
        fun snoozeRequestCode(type: String, id: String): Int = ("daymark_snooze:$type:$id").hashCode()
    }
}
