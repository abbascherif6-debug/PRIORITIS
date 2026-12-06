package com.example

import android.app.Application
import com.example.data.AppDatabase
import com.example.data.TaskRepository
import com.example.i18n.LanguageManager
import com.example.reminder.ReminderAlertService
import com.example.reminder.ReminderScheduler

class PulseTaskApplication : Application() {

    val database: AppDatabase by lazy { AppDatabase.getInstance(this) }
    val reminderScheduler: ReminderScheduler by lazy { ReminderScheduler(this) }
    val repository: TaskRepository by lazy { TaskRepository(database.taskDao(), reminderScheduler) }

    override fun onCreate() {
        super.onCreate()
        LanguageManager.init(this)
        ReminderAlertService.createNotificationChannel(LanguageManager.wrapContext(this))
    }
}
