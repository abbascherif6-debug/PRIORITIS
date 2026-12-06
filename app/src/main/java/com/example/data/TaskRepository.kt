package com.example.data

import com.example.reminder.ReminderScheduler
import kotlinx.coroutines.flow.Flow

class TaskRepository(
    private val taskDao: TaskDao,
    private val scheduler: ReminderScheduler
) {
    val allTasks: Flow<List<TaskEntity>> = taskDao.getAllTasks()

    suspend fun getTaskById(id: Long): TaskEntity? = taskDao.getTaskById(id)

    suspend fun saveTask(task: TaskEntity): Long {
        return if (task.id == 0L) {
            val insertedId = taskDao.insertTask(task)
            scheduler.schedule(task.copy(id = insertedId))
            insertedId
        } else {
            taskDao.updateTask(task)
            if (task.isCompleted) {
                scheduler.cancel(task.id)
            } else {
                scheduler.schedule(task)
            }
            task.id
        }
    }

    suspend fun toggleCompleted(taskId: Long, completed: Boolean) {
        taskDao.setTaskCompleted(taskId, completed)
        if (completed) {
            scheduler.cancel(taskId)
        } else {
            val task = taskDao.getTaskById(taskId)
            if (task != null) {
                scheduler.schedule(task.copy(isCompleted = false))
            }
        }
    }

    suspend fun deleteTask(task: TaskEntity) {
        scheduler.cancel(task.id)
        taskDao.deleteTaskById(task.id)
    }

    suspend fun restoreTask(task: TaskEntity) {
        val insertedId = taskDao.insertTask(task.copy(id = 0L))
        if (!task.isCompleted) {
            scheduler.schedule(task.copy(id = insertedId))
        }
    }

    suspend fun rescheduleAll() {
        scheduler.rescheduleAllPending(taskDao)
    }
}
