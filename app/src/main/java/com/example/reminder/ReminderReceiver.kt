package com.example.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.data.AppDatabase
import com.example.data.ImportanceLevel
import com.example.data.TaskEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val taskId = intent.getLongExtra(ReminderAlertService.EXTRA_TASK_ID, -1L)
                val dao = AppDatabase.getInstance(context).taskDao()
                val dbTask = if (taskId > 0L) dao.getTaskById(taskId) else null

                if (dbTask != null && dbTask.isCompleted) {
                    return@launch
                }

                val taskToFire = dbTask ?: TaskEntity(
                    id = taskId,
                    title = intent.getStringExtra(ReminderAlertService.EXTRA_TITLE) ?: "PRIORITIS",
                    comment = intent.getStringExtra(ReminderAlertService.EXTRA_COMMENT) ?: "",
                    importance = intent.getIntExtra(
                        ReminderAlertService.EXTRA_IMPORTANCE,
                        ImportanceLevel.MEDIUM.level
                    ),
                    dueTimeMillis = intent.getLongExtra(
                        ReminderAlertService.EXTRA_DUE_TIME,
                        System.currentTimeMillis()
                    ),
                    notifyVibration = intent.getBooleanExtra(ReminderAlertService.EXTRA_VIBRATION, true),
                    notifyRingtone = intent.getBooleanExtra(ReminderAlertService.EXTRA_RINGTONE, true),
                    ringtoneUri = intent.getStringExtra(ReminderAlertService.EXTRA_RINGTONE_URI),
                    notifyFlashlight = intent.getBooleanExtra(ReminderAlertService.EXTRA_FLASHLIGHT, false),
                    notifyWhatsApp = intent.getBooleanExtra(ReminderAlertService.EXTRA_WHATSAPP, false),
                    whatsAppPhone = intent.getStringExtra(ReminderAlertService.EXTRA_WHATSAPP_PHONE) ?: ""
                )

                // If repeating task, schedule the next occurrence right away
                if (dbTask != null) {
                    val scheduler = ReminderScheduler(context)
                    val nextTime = scheduler.computeNextOccurrence(dbTask)
                    if (nextTime != null) {
                        val updated = dbTask.copy(dueTimeMillis = nextTime)
                        dao.updateTask(updated)
                        scheduler.schedule(updated)
                    }
                }

                val serviceIntent = ReminderAlertService.createStartIntent(context, taskToFire)
                ContextCompat.startForegroundService(context, serviceIntent)
            } catch (e: Exception) {
                Log.e(TAG, "Failed handling scheduled reminder alarm", e)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private const val TAG = "ReminderReceiver"
        const val ACTION_TRIGGER_REMINDER = "com.example.action.TRIGGER_REMINDER"
    }
}
