package com.example.alarm

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.local.UdayaDatabase
import com.example.data.model.ReminderMode
import com.example.data.model.TaskLogStatus
import com.example.data.preferences.UserPreferencesRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import javax.inject.Inject

@AndroidEntryPoint
class AlarmTriggerReceiver : BroadcastReceiver() {

    @Inject lateinit var database: UdayaDatabase
    @Inject lateinit var preferencesRepository: UserPreferencesRepository
    @Inject lateinit var alarmScheduler: AlarmScheduler

    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        scope.launch {
            try {
                handleAlarmBroadcast(context, intent)
            } finally {
                pendingResult.finish()
            }
        }
    }

    private suspend fun handleAlarmBroadcast(context: Context, intent: Intent) {
        val itemId = intent.getStringExtra(AlarmScheduler.EXTRA_ITEM_ID).orEmpty()
        val itemType = intent.getStringExtra(AlarmScheduler.EXTRA_ITEM_TYPE)
            ?: AlarmScheduler.ITEM_TYPE_TASK
        val fallbackTitle = intent.getStringExtra(AlarmScheduler.EXTRA_TITLE).orEmpty()
        val fallbackCategory = intent.getStringExtra(AlarmScheduler.EXTRA_CATEGORY).orEmpty()
        val mode = intent.getStringExtra(AlarmScheduler.EXTRA_REMINDER_MODE)
            ?.let { runCatching { ReminderMode.valueOf(it) }.getOrNull() }
            ?: ReminderMode.NOTIFICATION
        val isSnooze = intent.getBooleanExtra(AlarmScheduler.EXTRA_IS_SNOOZE, false)

        if (itemId.isBlank()) return

        val today = LocalDate.now(ZoneId.systemDefault())
        var resolvedTitle = fallbackTitle
        var resolvedCategory = fallbackCategory
        var resolvedMode = mode

        // Verify item is still active/incomplete and immediately schedule next recurring trigger.
        if (itemType == AlarmScheduler.ITEM_TYPE_TASK) {
            val task = database.taskDao().getTaskById(itemId) ?: return
            if (task.isArchived) return
            val targetDate = if (task.recurrenceRuleId != null) today else (task.dueDate ?: today)
            val log = database.taskDao().getTaskLog(itemId, targetDate)
            val rule = task.recurrenceRuleId?.let { database.taskDao().getRecurrenceRuleById(it) }
            if (!isSnooze) {
                alarmScheduler.scheduleTaskReminder(task, rule)
            }
            if (!isSnooze && (task.isCompleted && task.recurrenceRuleId == null)) return
            if (!isSnooze && (log?.status == TaskLogStatus.COMPLETED || log?.status == TaskLogStatus.SKIPPED)) return
            resolvedTitle = task.title
            resolvedCategory = task.category
            resolvedMode = if (isSnooze) ReminderMode.ALARM else task.reminderMode
        } else {
            val habit = database.habitDao().getHabitById(itemId) ?: return
            if (habit.isArchived) return
            val log = database.habitDao().getLogForDate(itemId, today)
            if (!isSnooze) {
                alarmScheduler.scheduleHabitReminder(habit)
            }
            if (!isSnooze && log?.isCompleted == true) return
            resolvedTitle = habit.title
            resolvedCategory = ""
            resolvedMode = if (isSnooze) ReminderMode.ALARM else habit.reminderMode
        }

        val prefs = preferencesRepository.preferences.first()
        val inQuietHours = if (prefs.quietHoursEnabled) {
            val now = LocalTime.now()
            UserPreferencesRepository.isWithinQuietHours(
                nowMinutes = now.hour * 60 + now.minute,
                startMinutes = prefs.quietHoursStartMinutes,
                endMinutes = prefs.quietHoursEndMinutes
            )
        } else {
            false
        }

        if (resolvedMode == ReminderMode.ALARM) {
            // Respect user's Quiet Hours override setting for explicit Alarm mode items
            if (inQuietHours && !prefs.allowAlarmsDuringQuietHours) {
                return
            }
            val serviceIntent = Intent(context, AlarmRingingService::class.java).apply {
                action = AlarmRingingService.ACTION_START
                putExtra(AlarmScheduler.EXTRA_ITEM_ID, itemId)
                putExtra(AlarmScheduler.EXTRA_ITEM_TYPE, itemType)
                putExtra(AlarmScheduler.EXTRA_TITLE, resolvedTitle)
                putExtra(AlarmScheduler.EXTRA_CATEGORY, resolvedCategory)
            }
            runCatching {
                ContextCompat.startForegroundService(context, serviceIntent)
            }.onFailure {
                // Safe fallback to high-priority notification if FGS launch is blocked
                postFallbackNotification(context, itemId, resolvedTitle, resolvedCategory, highPriority = true)
            }
        } else if (resolvedMode == ReminderMode.NOTIFICATION) {
            // Standard notifications stay muted during Quiet Hours
            if (inQuietHours) return
            postFallbackNotification(context, itemId, resolvedTitle, resolvedCategory, highPriority = false)
        }
    }

    private fun postFallbackNotification(
        context: Context,
        itemId: String,
        title: String,
        category: String,
        highPriority: Boolean
    ) {
        val perms = AlarmPermissions.check(context)
        if (!perms.hasNotifications) return

        val channelId = if (highPriority) HIGH_REMINDER_CHANNEL_ID else NORMAL_REMINDER_CHANNEL_ID
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (nm.getNotificationChannel(channelId) == null) {
            val channel = NotificationChannel(
                channelId,
                context.getString(
                    if (highPriority) R.string.alarm_channel_name else R.string.notif_channel_name
                ),
                if (highPriority) NotificationManager.IMPORTANCE_HIGH else NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = context.getString(R.string.notif_channel_desc)
            }
            nm.createNotificationChannel(channel)
        }

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(
            context,
            itemId.hashCode(),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(
                category.takeIf { it.isNotBlank() } ?: context.getString(R.string.alarm_notification_reminder_body)
            )
            .setPriority(if (highPriority) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(itemId.hashCode(), notification)
        }
    }

    companion object {
        const val NORMAL_REMINDER_CHANNEL_ID = "udaya_daily_reminders"
        const val HIGH_REMINDER_CHANNEL_ID = "daymark_alarms_fallback"
    }
}
