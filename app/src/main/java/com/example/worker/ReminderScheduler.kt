package com.example.worker

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Duration
import java.time.LocalTime
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ReminderScheduler @Inject constructor(
    @ApplicationContext private val context: Context
) {
    fun scheduleMorningReminder(hour: Int, minute: Int) {
        val delayMinutes = computeInitialDelayMinutes(hour, minute)
        val request = PeriodicWorkRequestBuilder<DailyReminderWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(delayMinutes, TimeUnit.MINUTES)
            .build()

        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            DailyReminderWorker.UNIQUE_WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }

    fun cancelMorningReminder() {
        WorkManager.getInstance(context).cancelUniqueWork(DailyReminderWorker.UNIQUE_WORK_NAME)
    }

    fun scheduleHabitReminder(habitId: String, habitTitle: String, time: LocalTime) {
        val delayMinutes = computeInitialDelayMinutes(time.hour, time.minute)
        val request = PeriodicWorkRequestBuilder<HabitReminderWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(delayMinutes, TimeUnit.MINUTES)
            .setInputData(
                workDataOf(
                    HabitReminderWorker.KEY_HABIT_ID to habitId,
                    HabitReminderWorker.KEY_HABIT_TITLE to habitTitle
                )
            )
            .build()

        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            HabitReminderWorker.uniqueWorkName(habitId),
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }

    fun cancelHabitReminder(habitId: String) {
        WorkManager.getInstance(context).cancelUniqueWork(HabitReminderWorker.uniqueWorkName(habitId))
    }

    fun cancelAllReminders() {
        WorkManager.getInstance(context).cancelAllWork()
    }

    private fun computeInitialDelayMinutes(hour: Int, minute: Int): Long {
        val now = ZonedDateTime.now()
        var nextRun = now.withHour(hour.coerceIn(0, 23))
            .withMinute(minute.coerceIn(0, 59))
            .withSecond(0)
            .withNano(0)
        if (!nextRun.isAfter(now)) {
            nextRun = nextRun.plusDays(1)
        }
        return Duration.between(now, nextRun).toMinutes().coerceAtLeast(1)
    }
}
