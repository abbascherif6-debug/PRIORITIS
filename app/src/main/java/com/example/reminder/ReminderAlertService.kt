package com.example.reminder

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.MediaPlayer
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.example.PulseTaskApplication
import com.example.R
import com.example.data.ImportanceLevel
import com.example.data.TaskEntity
import com.example.i18n.LanguageManager
import com.example.i18n.localizedLabel
import com.example.i18n.localizedShortLabel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class ReminderAlertService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var mediaPlayer: MediaPlayer? = null
    private var flashlightJob: Job? = null
    private var autoStopJob: Job? = null
    private var activeFlashCameraId: String? = null
    private var currentTaskId: Long = -1L

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_DISMISS -> {
                stopHardwareAlerts()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_SNOOZE -> {
                val taskId = intent.getLongExtra(EXTRA_TASK_ID, currentTaskId)
                val fallbackTask = extractPayloadTask(intent, taskId)
                stopHardwareAlerts()
                serviceScope.launch(Dispatchers.IO) {
                    val app = application as? PulseTaskApplication
                    val task = if (taskId > 0L) app?.database?.taskDao()?.getTaskById(taskId) else null
                    val target = task ?: fallbackTask
                    if (task != null && app != null) {
                        val snoozed = task.copy(dueTimeMillis = System.currentTimeMillis() + 10 * 60_000L)
                        app.database.taskDao().updateTask(snoozed)
                        app.reminderScheduler.schedule(snoozed)
                    } else {
                        ReminderScheduler(applicationContext).scheduleSnooze(target, 10)
                    }
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                }
                return START_NOT_STICKY
            }
            ACTION_COMPLETE -> {
                val taskId = intent.getLongExtra(EXTRA_TASK_ID, currentTaskId)
                stopHardwareAlerts()
                serviceScope.launch(Dispatchers.IO) {
                    if (taskId > 0L) {
                        val app = application as? PulseTaskApplication
                        app?.repository?.toggleCompleted(taskId, true)
                    }
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                }
                return START_NOT_STICKY
            }
            else -> {
                val taskId = intent?.getLongExtra(EXTRA_TASK_ID, -1L) ?: -1L
                currentTaskId = taskId
                val task = extractPayloadTask(intent, taskId)
                startAlertExecution(task)
                return START_NOT_STICKY
            }
        }
    }

    private fun extractPayloadTask(intent: Intent?, taskId: Long): TaskEntity {
        val localized = LanguageManager.wrapContext(this)
        return TaskEntity(
            id = taskId,
            title = intent?.getStringExtra(EXTRA_TITLE) ?: localized.getString(R.string.app_name),
            comment = intent?.getStringExtra(EXTRA_COMMENT) ?: "",
            importance = intent?.getIntExtra(EXTRA_IMPORTANCE, ImportanceLevel.MEDIUM.level)
                ?: ImportanceLevel.MEDIUM.level,
            dueTimeMillis = intent?.getLongExtra(EXTRA_DUE_TIME, System.currentTimeMillis())
                ?: System.currentTimeMillis(),
            notifyVibration = intent?.getBooleanExtra(EXTRA_VIBRATION, true) ?: true,
            notifyRingtone = intent?.getBooleanExtra(EXTRA_RINGTONE, true) ?: true,
            ringtoneUri = intent?.getStringExtra(EXTRA_RINGTONE_URI),
            notifyFlashlight = intent?.getBooleanExtra(EXTRA_FLASHLIGHT, false) ?: false,
            notifyWhatsApp = intent?.getBooleanExtra(EXTRA_WHATSAPP, false) ?: false,
            whatsAppPhone = intent?.getStringExtra(EXTRA_WHATSAPP_PHONE) ?: ""
        )
    }

    private fun startAlertExecution(task: TaskEntity) {
        stopHardwareAlerts()
        val localized = LanguageManager.wrapContext(this)
        createNotificationChannel(localized)

        val notification = buildAlertNotification(localized, task)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceCompat.startForeground(
                    this,
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Unable to enter foreground for reminder alert", e)
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            nm?.notify(NOTIFICATION_ID, notification)
        }

        if (task.notifyVibration) {
            AlertHardwareHelper.startVibration(this, task.importanceLevel, repeat = true)
        }
        if (task.notifyRingtone) {
            mediaPlayer = AlertHardwareHelper.createAlarmMediaPlayer(
                context = this,
                ringtoneUriString = task.ringtoneUri,
                looping = true
            )
        }
        if (task.notifyFlashlight && AlertHardwareHelper.hasFlashlight(this)) {
            startFlashlightPulse(task.importanceLevel)
        }

        autoStopJob = serviceScope.launch {
            delay(45_000L)
            stopHardwareAlerts()
        }
    }

    private fun startFlashlightPulse(importance: ImportanceLevel) {
        val cameraId = AlertHardwareHelper.findFlashCameraId(this) ?: return
        activeFlashCameraId = cameraId
        val onMs = when (importance) {
            ImportanceLevel.CRITICAL -> 180L
            ImportanceLevel.HIGH -> 260L
            ImportanceLevel.MEDIUM -> 350L
            ImportanceLevel.LOW -> 450L
        }
        val offMs = when (importance) {
            ImportanceLevel.CRITICAL -> 160L
            ImportanceLevel.HIGH -> 280L
            ImportanceLevel.MEDIUM -> 450L
            ImportanceLevel.LOW -> 650L
        }
        flashlightJob = serviceScope.launch(Dispatchers.Default) {
            try {
                while (isActive) {
                    AlertHardwareHelper.setTorchState(applicationContext, cameraId, true)
                    delay(onMs)
                    AlertHardwareHelper.setTorchState(applicationContext, cameraId, false)
                    delay(offMs)
                }
            } finally {
                AlertHardwareHelper.setTorchState(applicationContext, cameraId, false)
            }
        }
    }

    private fun stopHardwareAlerts() {
        autoStopJob?.cancel()
        autoStopJob = null

        flashlightJob?.cancel()
        flashlightJob = null
        AlertHardwareHelper.setTorchState(applicationContext, activeFlashCameraId, false)
        activeFlashCameraId = null

        AlertHardwareHelper.stopVibration(applicationContext)

        try {
            mediaPlayer?.let { mp ->
                if (mp.isPlaying) mp.stop()
                mp.release()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Error stopping media player", e)
        }
        mediaPlayer = null
    }

    private fun buildAlertNotification(localized: Context, task: TaskEntity): Notification {
        val fullScreenIntent = Intent(this, ReminderAlertActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putTaskExtras(this, task)
        }
        val fullScreenPendingIntent = PendingIntent.getActivity(
            this,
            1001,
            fullScreenIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val dismissIntent = Intent(this, ReminderAlertService::class.java).apply {
            action = ACTION_DISMISS
            putExtra(EXTRA_TASK_ID, task.id)
        }
        val dismissPi = PendingIntent.getService(
            this,
            1002,
            dismissIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val snoozeIntent = Intent(this, ReminderAlertService::class.java).apply {
            action = ACTION_SNOOZE
            putTaskExtras(this, task)
        }
        val snoozePi = PendingIntent.getService(
            this,
            1003,
            snoozeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val activeModes = buildList {
            if (task.notifyVibration) add(localized.getString(R.string.alert_vibration_short))
            if (task.notifyRingtone) add(localized.getString(R.string.alert_ringtone))
            if (task.notifyFlashlight) add(localized.getString(R.string.alert_flashlight_short))
            if (task.notifyWhatsApp) add(localized.getString(R.string.alert_whatsapp))
        }.joinToString(" • ")

        val locale = LanguageManager.resolveLocale(LanguageManager.getSavedLanguage(this))
        val importanceFull = task.importanceLevel.localizedLabel(localized)
        val importanceShort = task.importanceLevel.localizedShortLabel(localized).uppercase(locale)

        val contentText = buildString {
            if (task.comment.isNotBlank()) {
                append(task.comment)
            } else {
                append(localized.getString(R.string.notification_importance_prefix, importanceFull))
            }
            if (activeModes.isNotBlank()) {
                append("\n$activeModes")
            }
        }

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_bell)
            .setContentTitle("$importanceShort • ${task.title}")
            .setContentText(task.comment.ifBlank { localized.getString(R.string.notification_tap_to_open) })
            .setStyle(NotificationCompat.BigTextStyle().bigText(contentText))
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setContentIntent(fullScreenPendingIntent)
            .setFullScreenIntent(fullScreenPendingIntent, true)
            .addAction(0, localized.getString(R.string.action_stop_alert), dismissPi)
            .addAction(0, localized.getString(R.string.action_snooze_10), snoozePi)

        if (task.notifyWhatsApp) {
            val waIntent = AlertHardwareHelper.createWhatsAppIntent(
                context = localized,
                phone = task.whatsAppPhone,
                message = AlertHardwareHelper.buildWhatsAppMessage(localized, task)
            )
            val waPi = PendingIntent.getActivity(
                this,
                1004,
                waIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(0, localized.getString(R.string.action_open_whatsapp), waPi)
        } else if (task.id > 0L) {
            val doneIntent = Intent(this, ReminderAlertService::class.java).apply {
                action = ACTION_COMPLETE
                putExtra(EXTRA_TASK_ID, task.id)
            }
            val donePi = PendingIntent.getService(
                this,
                1005,
                doneIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(0, localized.getString(R.string.action_mark_done), donePi)
        }

        return builder.build()
    }

    override fun onDestroy() {
        stopHardwareAlerts()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "ReminderAlertService"
        const val CHANNEL_ID = "prioritis_reminder_alerts_v1"
        const val NOTIFICATION_ID = 4201

        const val ACTION_START_ALERT = "com.example.action.START_ALERT"
        const val ACTION_DISMISS = "com.example.action.DISMISS_ALERT"
        const val ACTION_SNOOZE = "com.example.action.SNOOZE_ALERT"
        const val ACTION_COMPLETE = "com.example.action.COMPLETE_ALERT"

        const val EXTRA_TASK_ID = "extra_task_id"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_COMMENT = "extra_comment"
        const val EXTRA_IMPORTANCE = "extra_importance"
        const val EXTRA_DUE_TIME = "extra_due_time"
        const val EXTRA_VIBRATION = "extra_vibration"
        const val EXTRA_RINGTONE = "extra_ringtone"
        const val EXTRA_RINGTONE_URI = "extra_ringtone_uri"
        const val EXTRA_FLASHLIGHT = "extra_flashlight"
        const val EXTRA_WHATSAPP = "extra_whatsapp"
        const val EXTRA_WHATSAPP_PHONE = "extra_whatsapp_phone"

        fun putTaskExtras(intent: Intent, task: TaskEntity) {
            intent.putExtra(EXTRA_TASK_ID, task.id)
            intent.putExtra(EXTRA_TITLE, task.title)
            intent.putExtra(EXTRA_COMMENT, task.comment)
            intent.putExtra(EXTRA_IMPORTANCE, task.importance)
            intent.putExtra(EXTRA_DUE_TIME, task.dueTimeMillis)
            intent.putExtra(EXTRA_VIBRATION, task.notifyVibration)
            intent.putExtra(EXTRA_RINGTONE, task.notifyRingtone)
            intent.putExtra(EXTRA_RINGTONE_URI, task.ringtoneUri)
            intent.putExtra(EXTRA_FLASHLIGHT, task.notifyFlashlight)
            intent.putExtra(EXTRA_WHATSAPP, task.notifyWhatsApp)
            intent.putExtra(EXTRA_WHATSAPP_PHONE, task.whatsAppPhone)
        }

        fun createStartIntent(context: Context, task: TaskEntity): Intent {
            return Intent(context, ReminderAlertService::class.java).apply {
                action = ACTION_START_ALERT
                putTaskExtras(this, task)
            }
        }

        fun createDismissIntent(context: Context): Intent {
            return Intent(context, ReminderAlertService::class.java).apply {
                action = ACTION_DISMISS
            }
        }

        fun createNotificationChannel(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                    ?: return
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    context.getString(R.string.channel_alerts_name),
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = context.getString(R.string.channel_alerts_desc)
                    setSound(null, null)
                    enableVibration(false)
                    lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                    setBypassDnd(true)
                }
                nm.createNotificationChannel(channel)
            }
        }
    }
}
