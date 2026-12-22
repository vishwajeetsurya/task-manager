package com.example.alarm

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.example.R
import com.example.data.local.UdayaDatabase
import com.example.data.model.TaskLogStatus
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

@AndroidEntryPoint
class AlarmRingingService : Service() {

    @Inject lateinit var database: UdayaDatabase
    @Inject lateinit var alarmScheduler: AlarmScheduler

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mainHandler = Handler(Looper.getMainLooper())

    private var mediaPlayer: MediaPlayer? = null
    private var vibrator: Vibrator? = null
    private var wakeLock: PowerManager.WakeLock? = null

    private var activeItemId: String = ""
    private var activeItemType: String = AlarmScheduler.ITEM_TYPE_TASK
    private var activeTitle: String = ""
    private var activeCategory: String = ""

    private val autoStopRunnable = Runnable {
        stopRingingAndSelf()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP, AlarmScheduler.ACTION_DISMISS -> {
                stopRingingAndSelf()
                return START_NOT_STICKY
            }
            AlarmScheduler.ACTION_SNOOZE -> {
                val id = intent.getStringExtra(AlarmScheduler.EXTRA_ITEM_ID) ?: activeItemId
                val type = intent.getStringExtra(AlarmScheduler.EXTRA_ITEM_TYPE) ?: activeItemType
                val title = intent.getStringExtra(AlarmScheduler.EXTRA_TITLE) ?: activeTitle
                val category = intent.getStringExtra(AlarmScheduler.EXTRA_CATEGORY) ?: activeCategory
                val minutes = intent.getIntExtra(
                    AlarmScheduler.EXTRA_SNOOZE_MINUTES,
                    AlarmMath.DEFAULT_SNOOZE_MINUTES
                )
                if (id.isNotBlank()) {
                    alarmScheduler.scheduleSnooze(id, type, title, category, minutes)
                }
                stopRingingAndSelf()
                return START_NOT_STICKY
            }
            AlarmScheduler.ACTION_MARK_DONE -> {
                val id = intent.getStringExtra(AlarmScheduler.EXTRA_ITEM_ID) ?: activeItemId
                val type = intent.getStringExtra(AlarmScheduler.EXTRA_ITEM_TYPE) ?: activeItemType
                serviceScope.launch {
                    markItemDoneInRoom(id, type)
                    mainHandler.post { stopRingingAndSelf() }
                }
                return START_NOT_STICKY
            }
            else -> {
                activeItemId = intent?.getStringExtra(AlarmScheduler.EXTRA_ITEM_ID).orEmpty()
                activeItemType = intent?.getStringExtra(AlarmScheduler.EXTRA_ITEM_TYPE)
                    ?: AlarmScheduler.ITEM_TYPE_TASK
                activeTitle = intent?.getStringExtra(AlarmScheduler.EXTRA_TITLE)
                    ?.takeIf { it.isNotBlank() } ?: getString(R.string.app_name)
                activeCategory = intent?.getStringExtra(AlarmScheduler.EXTRA_CATEGORY).orEmpty()

                startForegroundAlarm()
                acquireWakeLock()
                startAudioLoop()
                startVibrationLoop()
                scheduleAutoStop()
            }
        }
        return START_STICKY
    }

    private fun startForegroundAlarm() {
        ensureAlarmChannel(this)

        val fullScreenIntent = AlarmActivity.createIntent(
            context = this,
            itemId = activeItemId,
            itemType = activeItemType,
            title = activeTitle,
            category = activeCategory
        )
        val fullScreenPendingIntent = PendingIntent.getActivity(
            this,
            activeItemId.hashCode(),
            fullScreenIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val dismissIntent = Intent(this, AlarmRingingService::class.java).apply {
            action = AlarmScheduler.ACTION_DISMISS
        }
        val dismissPendingIntent = PendingIntent.getService(
            this,
            (activeItemId + ":dismiss").hashCode(),
            dismissIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val snoozeIntent = Intent(this, AlarmRingingService::class.java).apply {
            action = AlarmScheduler.ACTION_SNOOZE
            putExtra(AlarmScheduler.EXTRA_ITEM_ID, activeItemId)
            putExtra(AlarmScheduler.EXTRA_ITEM_TYPE, activeItemType)
            putExtra(AlarmScheduler.EXTRA_TITLE, activeTitle)
            putExtra(AlarmScheduler.EXTRA_CATEGORY, activeCategory)
            putExtra(AlarmScheduler.EXTRA_SNOOZE_MINUTES, AlarmMath.DEFAULT_SNOOZE_MINUTES)
        }
        val snoozePendingIntent = PendingIntent.getService(
            this,
            (activeItemId + ":snooze").hashCode(),
            snoozeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(this, ALARM_CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(activeTitle)
            .setContentText(
                if (activeCategory.isNotBlank()) activeCategory
                else getString(R.string.alarm_notification_ringing_body)
            )
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setContentIntent(fullScreenPendingIntent)
            .addAction(
                0,
                getString(R.string.alarm_action_snooze_5m),
                snoozePendingIntent
            )
            .addAction(
                0,
                getString(R.string.alarm_action_dismiss),
                dismissPendingIntent
            )

        val perms = AlarmPermissions.check(this)
        if (perms.hasFullScreenIntent) {
            builder.setFullScreenIntent(fullScreenPendingIntent, true)
        }

        val notification = builder.build()
        val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
        } else {
            0
        }
        runCatching {
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, fgsType)
        }
    }

    private fun acquireWakeLock() {
        runCatching {
            val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
            wakeLock?.let { if (it.isHeld) it.release() }
            wakeLock = pm.newWakeLock(
                PowerManager.PARTIAL_WAKE_LOCK,
                "daymark:alarm_ringing"
            ).apply {
                acquire(AUTO_STOP_TIMEOUT_MS + 10_000L)
            }
        }
    }

    private fun startAudioLoop() {
        stopAudio()
        val alarmUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            ?: return

        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        runCatching {
            mediaPlayer = MediaPlayer().apply {
                setAudioAttributes(attributes)
                setDataSource(applicationContext, alarmUri)
                isLooping = true
                prepare()
                start()
            }
        }.onFailure {
            stopAudio()
        }
    }

    private fun startVibrationLoop() {
        stopVibration()
        val v = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
            vm.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }
        vibrator = v
        runCatching {
            if (v.hasVibrator()) {
                val pattern = longArrayOf(0L, 600L, 400L, 600L, 600L)
                val effect = VibrationEffect.createWaveform(pattern, 0)
                v.vibrate(effect)
            }
        }
    }

    private fun scheduleAutoStop() {
        mainHandler.removeCallbacks(autoStopRunnable)
        mainHandler.postDelayed(autoStopRunnable, AUTO_STOP_TIMEOUT_MS)
    }

    private suspend fun markItemDoneInRoom(id: String, type: String) {
        if (id.isBlank()) return
        val today = LocalDate.now(ZoneId.systemDefault())
        if (type == AlarmScheduler.ITEM_TYPE_HABIT) {
            val habit = database.habitDao().getHabitById(id) ?: return
            val existing = database.habitDao().getLogForDate(id, today)
            if (existing?.isCompleted != true) {
                database.habitDao().toggleHabitCompletion(id, today)
            }
            alarmScheduler.scheduleHabitReminder(habit)
        } else {
            val task = database.taskDao().getTaskById(id) ?: return
            val existingLog = database.taskDao().getTaskLog(id, if (task.recurrenceRuleId != null) today else (task.dueDate ?: today))
            if (existingLog?.status != TaskLogStatus.COMPLETED) {
                database.taskDao().toggleTaskCompletionForDate(id, today)
            }
            val updatedTask = database.taskDao().getTaskById(id) ?: task
            val rule = updatedTask.recurrenceRuleId?.let { database.taskDao().getRecurrenceRuleById(it) }
            alarmScheduler.scheduleTaskReminder(updatedTask, rule)
        }
    }

    private fun stopAudio() {
        runCatching {
            mediaPlayer?.let {
                if (it.isPlaying) it.stop()
                it.reset()
                it.release()
            }
        }
        mediaPlayer = null
    }

    private fun stopVibration() {
        runCatching { vibrator?.cancel() }
        vibrator = null
    }

    private fun stopRingingAndSelf() {
        mainHandler.removeCallbacks(autoStopRunnable)
        stopAudio()
        stopVibration()
        runCatching {
            wakeLock?.let { if (it.isHeld) it.release() }
        }
        wakeLock = null
        sendBroadcast(Intent(ACTION_ALARM_STOPPED).setPackage(packageName))
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        mainHandler.removeCallbacks(autoStopRunnable)
        stopAudio()
        stopVibration()
        runCatching { wakeLock?.let { if (it.isHeld) it.release() } }
        wakeLock = null
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ALARM_CHANNEL_ID = "daymark_alarms"
        const val NOTIFICATION_ID = 2001
        const val AUTO_STOP_TIMEOUT_MS = 3 * 60_000L // 3-minute safety timeout

        const val ACTION_START = "com.udaya.habittracker.action.RING_START"
        const val ACTION_STOP = "com.udaya.habittracker.action.RING_STOP"
        const val ACTION_ALARM_STOPPED = "com.udaya.habittracker.action.ALARM_STOPPED"

        fun ensureAlarmChannel(context: Context) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val existing = nm.getNotificationChannel(ALARM_CHANNEL_ID)
            if (existing == null) {
                val channel = NotificationChannel(
                    ALARM_CHANNEL_ID,
                    context.getString(R.string.alarm_channel_name),
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = context.getString(R.string.alarm_channel_desc)
                    lockscreenVisibility = NotificationCompat.VISIBILITY_PUBLIC
                    setBypassDnd(true)
                    setSound(null, null) // Audio handled by MediaPlayer on USAGE_ALARM
                    enableVibration(false) // Vibration handled explicitly in service
                }
                nm.createNotificationChannel(channel)
            }
        }
    }
}
