package com.example

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.TaskEntity
import com.example.i18n.AppLanguage
import com.example.i18n.LanguageManager
import com.example.reminder.ReminderAlertService
import com.example.ui.DeviceSetupScreen
import com.example.ui.TaskEditorScreen
import com.example.ui.TaskViewModel
import com.example.ui.TasksScreen
import com.example.ui.theme.PulseTaskTheme
import kotlinx.coroutines.launch

private enum class AppDestination {
    TASKS,
    SETUP
}

class MainActivity : ComponentActivity() {

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LanguageManager.wrapContext(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as PulseTaskApplication

        setContent {
            val currentLanguage by LanguageManager.languageFlow.collectAsStateWithLifecycle()
            val localizedConfig = remember(currentLanguage) {
                LanguageManager.localizedConfiguration(this, currentLanguage)
            }
            val localizedContext = remember(currentLanguage) {
                LanguageManager.wrapActivityContext(this, currentLanguage)
            }

            CompositionLocalProvider(
                LocalConfiguration provides localizedConfig,
                LocalContext provides localizedContext,
                LocalActivityResultRegistryOwner provides this@MainActivity,
                LocalOnBackPressedDispatcherOwner provides this@MainActivity
            ) {
                PulseTaskTheme {
                    val viewModel: TaskViewModel = viewModel(
                        factory = TaskViewModel.Factory(app.repository)
                    )
                    PrioritisApp(
                        viewModel = viewModel,
                        currentLanguage = currentLanguage,
                        onSelectLanguage = { lang ->
                            LanguageManager.setLanguage(this@MainActivity, lang)
                            ReminderAlertService.createNotificationChannel(
                                LanguageManager.wrapContext(this@MainActivity, lang)
                            )
                        },
                        onToggleLanguage = {
                            LanguageManager.toggleEnglishFrench(this@MainActivity)
                            ReminderAlertService.createNotificationChannel(
                                LanguageManager.wrapContext(this@MainActivity)
                            )
                        },
                        canScheduleExactAlarms = { app.reminderScheduler.canScheduleExactAlarms() }
                    )
                }
            }
        }
    }
}

@Composable
private fun PrioritisApp(
    viewModel: TaskViewModel,
    currentLanguage: AppLanguage,
    onSelectLanguage: (AppLanguage) -> Unit,
    onToggleLanguage: () -> Unit,
    canScheduleExactAlarms: () -> Boolean
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    var currentDestination by remember { mutableStateOf(AppDestination.TASKS) }
    var isEditorOpen by remember { mutableStateOf(false) }
    var editingTask by remember { mutableStateOf<TaskEntity?>(null) }

    fun checkNotificationsPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    var notificationsGranted by remember { mutableStateOf(checkNotificationsPermission()) }
    var exactAlarmsGranted by remember { mutableStateOf(canScheduleExactAlarms()) }

    val snackbarEnableNotifications = stringResource(R.string.snackbar_enable_notifications)
    val snackbarReminderScheduled = stringResource(R.string.snackbar_reminder_scheduled)
    val undoActionLabel = stringResource(R.string.action_undo)

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        notificationsGranted = granted
        if (!granted) {
            scope.launch {
                snackbarHostState.showSnackbar(snackbarEnableNotifications)
            }
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                notificationsGranted = checkNotificationsPermission()
                exactAlarmsGranted = canScheduleExactAlarms()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    fun requestNotifications() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    fun openExactAlarmSettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                data = Uri.fromParts("package", context.packageName, null)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(intent) }
        }
    }

    fun handleDeleteWithUndo(task: TaskEntity) {
        viewModel.deleteTask(task)
        val deletedMsg = context.getString(R.string.snackbar_task_deleted, task.title)
        scope.launch {
            val result = snackbarHostState.showSnackbar(
                message = deletedMsg,
                actionLabel = undoActionLabel,
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) {
                viewModel.undoDelete()
            }
        }
    }

    if (isEditorOpen) {
        TaskEditorScreen(
            existingTask = editingTask,
            currentLanguage = currentLanguage,
            onBack = {
                isEditorOpen = false
                editingTask = null
            },
            onSave = { task ->
                viewModel.saveTask(task)
                isEditorOpen = false
                editingTask = null
                if (!notificationsGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    requestNotifications()
                }
                scope.launch {
                    snackbarHostState.showSnackbar(snackbarReminderScheduled)
                }
            },
            onDelete = editingTask?.let { target ->
                {
                    isEditorOpen = false
                    editingTask = null
                    handleDeleteWithUndo(target)
                }
            },
            onTestAlert = { draft ->
                if (!notificationsGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    requestNotifications()
                }
                viewModel.triggerAlertNow(context, draft)
            }
        )
        return
    }

    if (currentDestination != AppDestination.TASKS) {
        BackHandler {
            currentDestination = AppDestination.TASKS
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            floatingActionButton = {
                if (currentDestination == AppDestination.TASKS) {
                    ExtendedFloatingActionButton(
                        onClick = {
                            editingTask = null
                            isEditorOpen = true
                        },
                        icon = {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = stringResource(R.string.fab_new_task)
                            )
                        },
                        text = { Text(stringResource(R.string.fab_new_task)) },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.testTag("create_task_fab")
                    )
                }
            },
            bottomBar = {
                if (!useNavigationRail) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        NavigationBarItem(
                            selected = currentDestination == AppDestination.TASKS,
                            onClick = { currentDestination = AppDestination.TASKS },
                            icon = {
                                Icon(
                                    imageVector = if (currentDestination == AppDestination.TASKS) {
                                        Icons.Filled.Checklist
                                    } else {
                                        Icons.Outlined.Checklist
                                    },
                                    contentDescription = stringResource(R.string.nav_tasks)
                                )
                            },
                            label = { Text(stringResource(R.string.nav_tasks)) },
                            modifier = Modifier.testTag("nav_tab_tasks")
                        )
                        NavigationBarItem(
                            selected = currentDestination == AppDestination.SETUP,
                            onClick = { currentDestination = AppDestination.SETUP },
                            icon = {
                                Icon(
                                    imageVector = if (currentDestination == AppDestination.SETUP) {
                                        Icons.Filled.Tune
                                    } else {
                                        Icons.Outlined.Tune
                                    },
                                    contentDescription = stringResource(R.string.nav_setup)
                                )
                            },
                            label = { Text(stringResource(R.string.nav_setup)) },
                            modifier = Modifier.testTag("nav_tab_setup")
                        )
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavigationRail) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                        NavigationRailItem(
                            selected = currentDestination == AppDestination.TASKS,
                            onClick = { currentDestination = AppDestination.TASKS },
                            icon = {
                                Icon(
                                    imageVector = if (currentDestination == AppDestination.TASKS) {
                                        Icons.Filled.Checklist
                                    } else {
                                        Icons.Outlined.Checklist
                                    },
                                    contentDescription = stringResource(R.string.nav_tasks)
                                )
                            },
                            label = { Text(stringResource(R.string.nav_tasks)) },
                            modifier = Modifier.testTag("rail_tab_tasks")
                        )
                        NavigationRailItem(
                            selected = currentDestination == AppDestination.SETUP,
                            onClick = { currentDestination = AppDestination.SETUP },
                            icon = {
                                Icon(
                                    imageVector = if (currentDestination == AppDestination.SETUP) {
                                        Icons.Filled.Tune
                                    } else {
                                        Icons.Outlined.Tune
                                    },
                                    contentDescription = stringResource(R.string.nav_setup)
                                )
                            },
                            label = { Text(stringResource(R.string.nav_setup)) },
                            modifier = Modifier.testTag("rail_tab_setup")
                        )
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    when (currentDestination) {
                        AppDestination.TASKS -> {
                            TasksScreen(
                                uiState = uiState,
                                currentLanguage = currentLanguage,
                                notificationsGranted = notificationsGranted,
                                exactAlarmsGranted = exactAlarmsGranted,
                                onToggleLanguage = onToggleLanguage,
                                onRequestPermissions = { requestNotifications() },
                                onOpenExactAlarmSettings = { openExactAlarmSettings() },
                                onSelectFilter = viewModel::setFilter,
                                onSelectImportance = viewModel::setImportanceFilter,
                                onToggleSort = viewModel::toggleSortMode,
                                onSearchChange = viewModel::setSearchQuery,
                                onToggleComplete = viewModel::toggleCompleted,
                                onEditTask = { task ->
                                    editingTask = task
                                    isEditorOpen = true
                                },
                                onDeleteTask = { task -> handleDeleteWithUndo(task) },
                                onTestAlert = { task ->
                                    if (!notificationsGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        requestNotifications()
                                    }
                                    viewModel.triggerAlertNow(context, task)
                                },
                                onOpenWhatsApp = { task -> viewModel.openWhatsApp(context, task) }
                            )
                        }
                        AppDestination.SETUP -> {
                            DeviceSetupScreen(
                                currentLanguage = currentLanguage,
                                onSelectLanguage = onSelectLanguage,
                                notificationsGranted = notificationsGranted,
                                exactAlarmsGranted = exactAlarmsGranted,
                                onRequestNotifications = { requestNotifications() },
                                onOpenExactAlarmSettings = { openExactAlarmSettings() },
                                onRescheduleAllAlarms = { viewModel.rescheduleAllAlarms() },
                                onTriggerFullTestAlert = { testTask ->
                                    if (!notificationsGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        requestNotifications()
                                    }
                                    viewModel.triggerAlertNow(context, testTask)
                                },
                                onShowMessage = { msg ->
                                    scope.launch { snackbarHostState.showSnackbar(msg) }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
