package com.example.ui

import android.content.Context
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.ImportanceLevel
import com.example.data.TaskEntity
import com.example.data.TaskRepository
import com.example.reminder.AlertHardwareHelper
import com.example.reminder.ReminderAlertService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar

enum class TaskTabFilter(val label: String) {
    ALL("Active"),
    TODAY("Today"),
    UPCOMING("Upcoming"),
    COMPLETED("Done")
}

enum class TaskSortMode(val label: String) {
    BY_TIME("Soonest"),
    BY_IMPORTANCE("Importance")
}

data class TasksUiState(
    val allTasks: List<TaskEntity> = emptyList(),
    val visibleTasks: List<TaskEntity> = emptyList(),
    val activeFilter: TaskTabFilter = TaskTabFilter.ALL,
    val selectedImportance: ImportanceLevel? = null,
    val sortMode: TaskSortMode = TaskSortMode.BY_TIME,
    val searchQuery: String = "",
    val pendingCount: Int = 0,
    val urgentCount: Int = 0,
    val completedCount: Int = 0
)

class TaskViewModel(
    private val repository: TaskRepository
) : ViewModel() {

    private val activeFilter = MutableStateFlow(TaskTabFilter.ALL)
    private val selectedImportance = MutableStateFlow<ImportanceLevel?>(null)
    private val sortMode = MutableStateFlow(TaskSortMode.BY_TIME)
    private val searchQuery = MutableStateFlow("")
    private var lastDeletedTask: TaskEntity? = null

    val uiState: StateFlow<TasksUiState> = combine(
        repository.allTasks,
        activeFilter,
        selectedImportance,
        sortMode,
        searchQuery
    ) { tasks, filter, importanceFilter, sort, query ->
        val startOfTomorrow = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val pending = tasks.filter { !it.isCompleted }
        val completed = tasks.filter { it.isCompleted }
        val urgent = pending.count { it.importance >= ImportanceLevel.HIGH.level }

        val filtered = tasks.filter { task ->
            val matchesTab = when (filter) {
                TaskTabFilter.ALL -> !task.isCompleted
                TaskTabFilter.TODAY -> !task.isCompleted && task.dueTimeMillis < startOfTomorrow
                TaskTabFilter.UPCOMING -> !task.isCompleted && task.dueTimeMillis >= startOfTomorrow
                TaskTabFilter.COMPLETED -> task.isCompleted
            }
            val matchesImportance = importanceFilter == null || task.importance == importanceFilter.level
            val matchesQuery = query.isBlank() ||
                task.title.contains(query, ignoreCase = true) ||
                task.comment.contains(query, ignoreCase = true)
            matchesTab && matchesImportance && matchesQuery
        }

        val sorted = when (sort) {
            TaskSortMode.BY_TIME -> filtered.sortedWith(
                compareBy<TaskEntity> { it.isCompleted }.thenBy { it.dueTimeMillis }
            )
            TaskSortMode.BY_IMPORTANCE -> filtered.sortedWith(
                compareBy<TaskEntity> { it.isCompleted }
                    .thenByDescending { it.importance }
                    .thenBy { it.dueTimeMillis }
            )
        }

        TasksUiState(
            allTasks = tasks,
            visibleTasks = sorted,
            activeFilter = filter,
            selectedImportance = importanceFilter,
            sortMode = sort,
            searchQuery = query,
            pendingCount = pending.size,
            urgentCount = urgent,
            completedCount = completed.size
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TasksUiState()
    )

    fun setFilter(filter: TaskTabFilter) {
        activeFilter.value = filter
    }

    fun setImportanceFilter(level: ImportanceLevel?) {
        selectedImportance.value = if (selectedImportance.value == level) null else level
    }

    fun toggleSortMode() {
        sortMode.value = when (sortMode.value) {
            TaskSortMode.BY_TIME -> TaskSortMode.BY_IMPORTANCE
            TaskSortMode.BY_IMPORTANCE -> TaskSortMode.BY_TIME
        }
    }

    fun setSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun saveTask(task: TaskEntity) {
        viewModelScope.launch {
            repository.saveTask(task)
        }
    }

    fun toggleCompleted(task: TaskEntity) {
        viewModelScope.launch {
            repository.toggleCompleted(task.id, !task.isCompleted)
        }
    }

    fun deleteTask(task: TaskEntity) {
        lastDeletedTask = task
        viewModelScope.launch {
            repository.deleteTask(task)
        }
    }

    fun undoDelete() {
        val toRestore = lastDeletedTask ?: return
        lastDeletedTask = null
        viewModelScope.launch {
            repository.restoreTask(toRestore)
        }
    }

    fun rescheduleAllAlarms() {
        viewModelScope.launch {
            repository.rescheduleAll()
        }
    }

    fun triggerAlertNow(context: Context, task: TaskEntity) {
        val serviceIntent = ReminderAlertService.createStartIntent(context, task)
        ContextCompat.startForegroundService(context, serviceIntent)
    }

    fun openWhatsApp(context: Context, task: TaskEntity) {
        val intent = AlertHardwareHelper.createWhatsAppIntent(
            context = context,
            phone = task.whatsAppPhone,
            message = AlertHardwareHelper.buildWhatsAppMessage(context, task)
        )
        runCatching { context.startActivity(intent) }
    }

    class Factory(private val repository: TaskRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return TaskViewModel(repository) as T
        }
    }
}
