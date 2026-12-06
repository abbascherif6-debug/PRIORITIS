package com.example.reminder

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.example.MainActivity
import com.example.data.RepeatInterval
import com.example.data.TaskDao
import com.example.data.TaskEntity
import java.util.Calendar

class ReminderScheduler(private val context: Context) {

    private val alarmManager: AlarmManager?
        get() = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager

    fun canScheduleExactAlarms(): Boolean {
        val am = alarmManager ?: return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            am.canScheduleExactAlarms()
        } else {
            true
        }
    }

    fun schedule(task: TaskEntity) {
        if (task.isCompleted || task.id <= 0L) {
            cancel(task.id)
            return
        }
        val am = alarmManager ?: return
        val now = System.currentTimeMillis()
        if (task.dueTimeMillis <= now - 60_000L) {
            // Past task older than 1 minute; skip auto-firing old alarms on reschedule
            return
        }
        val triggerAt = maxOf(task.dueTimeMillis, now + 1_500L)
        val pendingIntent = buildAlarmPendingIntent(task.id)

        try {
            if (canScheduleExactAlarms()) {
                val showIntent = PendingIntent.getActivity(
                    context,
                    requestCodeFor(task.id) + 100_000,
                    Intent(context, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    },
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                am.setAlarmClock(
                    AlarmManager.AlarmClockInfo(triggerAt, showIntent),
                    pendingIntent
                )
            } else {
                am.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAt,
                    pendingIntent
                )
            }
        } catch (e: SecurityException) {
            Log.w(TAG, "Exact alarm permission missing, falling back to inexact idle alarm", e)
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
        }
    }

    fun scheduleSnooze(task: TaskEntity, delayMinutes: Int = 10) {
        val am = alarmManager ?: return
        val triggerAt = System.currentTimeMillis() + delayMinutes * 60_000L
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ReminderReceiver.ACTION_TRIGGER_REMINDER
            putExtra(ReminderAlertService.EXTRA_TASK_ID, task.id)
            putExtra(ReminderAlertService.EXTRA_TITLE, task.title)
            putExtra(ReminderAlertService.EXTRA_COMMENT, task.comment)
            putExtra(ReminderAlertService.EXTRA_IMPORTANCE, task.importance)
            putExtra(ReminderAlertService.EXTRA_DUE_TIME, triggerAt)
            putExtra(ReminderAlertService.EXTRA_VIBRATION, task.notifyVibration)
            putExtra(ReminderAlertService.EXTRA_RINGTONE, task.notifyRingtone)
            putExtra(ReminderAlertService.EXTRA_RINGTONE_URI, task.ringtoneUri)
            putExtra(ReminderAlertService.EXTRA_FLASHLIGHT, task.notifyFlashlight)
            putExtra(ReminderAlertService.EXTRA_WHATSAPP, task.notifyWhatsApp)
            putExtra(ReminderAlertService.EXTRA_WHATSAPP_PHONE, task.whatsAppPhone)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            requestCodeFor(task.id),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        try {
            if (canScheduleExactAlarms()) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
            }
        } catch (e: SecurityException) {
            Log.w(TAG, "Snooze exact alarm failed, using fallback", e)
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
        }
    }

    fun cancel(taskId: Long) {
        if (taskId <= 0L) return
        val am = alarmManager ?: return
        am.cancel(buildAlarmPendingIntent(taskId))
    }

    suspend fun rescheduleAllPending(dao: TaskDao) {
        val pending = dao.getPendingTasksSnapshot()
        pending.forEach { task ->
            schedule(task)
        }
    }

    fun computeNextOccurrence(task: TaskEntity): Long? {
        val calendar = Calendar.getInstance().apply {
            timeInMillis = task.dueTimeMillis
        }
        val now = System.currentTimeMillis()
        return when (task.repeat) {
            RepeatInterval.NONE -> null
            RepeatInterval.DAILY -> {
                do {
                    calendar.add(Calendar.DAY_OF_YEAR, 1)
                } while (calendar.timeInMillis <= now)
                calendar.timeInMillis
            }
            RepeatInterval.WEEKLY -> {
                do {
                    calendar.add(Calendar.WEEK_OF_YEAR, 1)
                } while (calendar.timeInMillis <= now)
                calendar.timeInMillis
            }
        }
    }

    private fun buildAlarmPendingIntent(taskId: Long): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ReminderReceiver.ACTION_TRIGGER_REMINDER
            putExtra(ReminderAlertService.EXTRA_TASK_ID, taskId)
        }
        return PendingIntent.getBroadcast(
            context,
            requestCodeFor(taskId),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun requestCodeFor(taskId: Long): Int = (taskId and 0x7FFFFFFF).toInt()

    companion object {
        private const val TAG = "ReminderScheduler"
    }
}
