package com.example.ui

import android.app.Activity
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ImportanceLevel
import com.example.data.RepeatInterval
import com.example.data.TaskEntity
import com.example.i18n.AppLanguage
import com.example.i18n.LanguageManager
import com.example.i18n.labelRes
import com.example.i18n.shortLabelRes
import com.example.reminder.AlertHardwareHelper
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalPulseColors
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.TimeZone

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskEditorScreen(
    existingTask: TaskEntity?,
    currentLanguage: AppLanguage,
    onBack: () -> Unit,
    onSave: (TaskEntity) -> Unit,
    onDelete: ((TaskEntity) -> Unit)? = null,
    onTestAlert: (TaskEntity) -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val pulseColors = LocalPulseColors.current
    val activeLocale = remember(currentLanguage) { LanguageManager.resolveLocale(currentLanguage) }
    val hasFlashHardware = remember { AlertHardwareHelper.hasFlashlight(context) }

    val defaultDueMillis = remember {
        System.currentTimeMillis() + 15 * 60_000L
    }
    val defaultRingtoneStr = stringResource(R.string.default_ringtone_label)

    var title by remember(existingTask?.id) { mutableStateOf(existingTask?.title ?: "") }
    var comment by remember(existingTask?.id) { mutableStateOf(existingTask?.comment ?: "") }
    var importance by remember(existingTask?.id) {
        mutableStateOf(existingTask?.importanceLevel ?: ImportanceLevel.MEDIUM)
    }
    var dueTimeMillis by remember(existingTask?.id) {
        mutableLongStateOf(existingTask?.dueTimeMillis ?: defaultDueMillis)
    }
    var repeatInterval by remember(existingTask?.id) {
        mutableStateOf(existingTask?.repeat ?: RepeatInterval.NONE)
    }
    var notifyVibration by remember(existingTask?.id) {
        mutableStateOf(existingTask?.notifyVibration ?: true)
    }
    var notifyRingtone by remember(existingTask?.id) {
        mutableStateOf(existingTask?.notifyRingtone ?: true)
    }
    var ringtoneUri by remember(existingTask?.id) {
        mutableStateOf(existingTask?.ringtoneUri)
    }
    var ringtoneTitle by remember(existingTask?.id) {
        mutableStateOf(existingTask?.ringtoneTitle ?: defaultRingtoneStr)
    }
    var notifyFlashlight by remember(existingTask?.id) {
        mutableStateOf(existingTask?.notifyFlashlight ?: false)
    }
    var notifyWhatsApp by remember(existingTask?.id) {
        mutableStateOf(existingTask?.notifyWhatsApp ?: false)
    }
    var whatsAppPhone by remember(existingTask?.id) {
        mutableStateOf(existingTask?.whatsAppPhone ?: "")
    }
    var showTitleError by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }

    val displayRingtoneTitle = if (ringtoneUri.isNullOrBlank()) defaultRingtoneStr else ringtoneTitle

    val ringtonePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val pickedUri: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                result.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                result.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            }
            ringtoneUri = pickedUri?.toString()
            ringtoneTitle = AlertHardwareHelper.getRingtoneTitle(context, pickedUri)
        }
    }

    fun buildCurrentDraft(): TaskEntity {
        return TaskEntity(
            id = existingTask?.id ?: 0L,
            title = title.trim().ifBlank { context.getString(R.string.app_name) },
            comment = comment.trim(),
            importance = importance.level,
            dueTimeMillis = dueTimeMillis,
            repeatInterval = repeatInterval.name,
            isCompleted = existingTask?.isCompleted ?: false,
            notifyVibration = notifyVibration,
            notifyRingtone = notifyRingtone,
            ringtoneUri = ringtoneUri,
            ringtoneTitle = displayRingtoneTitle,
            notifyFlashlight = notifyFlashlight,
            notifyWhatsApp = notifyWhatsApp,
            whatsAppPhone = whatsAppPhone.trim(),
            createdAtMillis = existingTask?.createdAtMillis ?: System.currentTimeMillis()
        )
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (existingTask == null) {
                            stringResource(R.string.editor_new_title)
                        } else {
                            stringResource(R.string.editor_edit_title)
                        },
                        style = MaterialTheme.typography.titleLarge
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("editor_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back)
                        )
                    }
                },
                actions = {
                    if (existingTask != null && onDelete != null) {
                        IconButton(
                            onClick = { onDelete(existingTask) },
                            modifier = Modifier.testTag("editor_delete_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = stringResource(R.string.cd_delete),
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 6.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.28f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { onTestAlert(buildCurrentDraft()) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .height(50.dp)
                            .testTag("editor_test_alert_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = stringResource(R.string.action_test_alert),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.action_test_alert))
                    }

                    Button(
                        onClick = {
                            if (title.trim().isEmpty()) {
                                showTitleError = true
                            } else {
                                onSave(buildCurrentDraft())
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("editor_save_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (existingTask == null) {
                                stringResource(R.string.action_save)
                            } else {
                                stringResource(R.string.action_update)
                            }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                // Task Title & Comment Card
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        OutlinedTextField(
                            value = title,
                            onValueChange = {
                                title = it
                                if (showTitleError && it.isNotBlank()) showTitleError = false
                            },
                            label = { Text(stringResource(R.string.field_task_title)) },
                            placeholder = { Text(stringResource(R.string.field_task_title_placeholder)) },
                            isError = showTitleError,
                            supportingText = if (showTitleError) {
                                { Text(stringResource(R.string.error_title_required)) }
                            } else null,
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("editor_title_input")
                        )

                        OutlinedTextField(
                            value = comment,
                            onValueChange = { comment = it },
                            label = { Text(stringResource(R.string.field_comment)) },
                            placeholder = { Text(stringResource(R.string.field_comment_placeholder)) },
                            minLines = 3,
                            maxLines = 6,
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("editor_comment_input")
                        )
                    }
                }

                // Importance Selector
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(R.string.section_importance),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ImportanceLevel.entries.forEach { level ->
                            val selected = importance == level
                            val accent = pulseColors.colorFor(level)
                            Surface(
                                onClick = { importance = level },
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) accent else MaterialTheme.colorScheme.surface,
                                border = BorderStroke(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) accent else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("importance_option_${level.name.lowercase()}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 12.dp, horizontal = 4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(if (selected) Color.White else accent)
                                    )
                                    Text(
                                        text = stringResource(level.shortLabelRes()),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }

                // Schedule Date, Time & Presets
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(R.string.section_schedule),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )

                    val dateText = remember(dueTimeMillis, activeLocale) {
                        SimpleDateFormat("EEE, d MMM yyyy", activeLocale).format(Date(dueTimeMillis))
                    }
                    val timeText = remember(dueTimeMillis, activeLocale) {
                        SimpleDateFormat("HH:mm", activeLocale).format(Date(dueTimeMillis))
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            onClick = { showDatePicker = true },
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .weight(1.35f)
                                .testTag("pick_date_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CalendarToday,
                                    contentDescription = stringResource(R.string.field_date),
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column {
                                    Text(
                                        text = stringResource(R.string.field_date),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = dateText,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }

                        Surface(
                            onClick = { showTimePicker = true },
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("pick_time_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AccessTime,
                                    contentDescription = stringResource(R.string.field_time),
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column {
                                    Text(
                                        text = stringResource(R.string.field_time),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = timeText,
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontFamily = JetBrainsMonoFontFamily
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        QuickTimeChip(stringResource(R.string.preset_1m), Modifier.weight(1f)) {
                            dueTimeMillis = System.currentTimeMillis() + 60_000L
                        }
                        QuickTimeChip(stringResource(R.string.preset_15m), Modifier.weight(1f)) {
                            dueTimeMillis = System.currentTimeMillis() + 15 * 60_000L
                        }
                        QuickTimeChip(stringResource(R.string.preset_1h), Modifier.weight(1f)) {
                            dueTimeMillis = System.currentTimeMillis() + 60 * 60_000L
                        }
                        QuickTimeChip(stringResource(R.string.preset_tmrw_9), Modifier.weight(1.25f)) {
                            dueTimeMillis = Calendar.getInstance().apply {
                                add(Calendar.DAY_OF_YEAR, 1)
                                set(Calendar.HOUR_OF_DAY, 9)
                                set(Calendar.MINUTE, 0)
                                set(Calendar.SECOND, 0)
                            }.timeInMillis
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        RepeatInterval.entries.forEach { option ->
                            val selected = repeatInterval == option
                            Surface(
                                onClick = { repeatInterval = option },
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surface
                                },
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                                    }
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("repeat_option_${option.name.lowercase()}")
                            ) {
                                Box(
                                    modifier = Modifier.padding(vertical = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = stringResource(option.labelRes()),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                // Alert Channels Card
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(R.string.section_notifications),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )

                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            AlertToggleRow(
                                icon = Icons.Default.Vibration,
                                accent = MaterialTheme.colorScheme.secondary,
                                title = stringResource(R.string.alert_vibration),
                                subtitle = "${stringResource(R.string.alert_vibration_desc)} (${stringResource(importance.labelRes())})",
                                checked = notifyVibration,
                                onCheckedChange = { notifyVibration = it },
                                testTag = "toggle_vibration"
                            )

                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                            )

                            AlertToggleRow(
                                icon = Icons.Default.NotificationsActive,
                                accent = MaterialTheme.colorScheme.primary,
                                title = stringResource(R.string.alert_ringtone),
                                subtitle = if (notifyRingtone) {
                                    stringResource(R.string.sound_prefix, displayRingtoneTitle)
                                } else {
                                    stringResource(R.string.alert_ringtone_desc)
                                },
                                checked = notifyRingtone,
                                onCheckedChange = { notifyRingtone = it },
                                testTag = "toggle_ringtone"
                            )
                            AnimatedVisibility(visible = notifyRingtone) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 60.dp, end = 16.dp, bottom = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = displayRingtoneTitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(
                                        onClick = {
                                            val pickerIntent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                                                putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALL)
                                                putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                                                putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                                                putExtra(
                                                    RingtoneManager.EXTRA_RINGTONE_EXISTING_URI,
                                                    AlertHardwareHelper.resolveRingtoneUri(ringtoneUri)
                                                )
                                            }
                                            ringtonePickerLauncher.launch(pickerIntent)
                                        },
                                        modifier = Modifier.testTag("pick_ringtone_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.MusicNote,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(stringResource(R.string.action_pick_ringtone))
                                    }
                                }
                            }

                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                            )

                            AlertToggleRow(
                                icon = Icons.Default.FlashlightOn,
                                accent = pulseColors.flashlightAccent,
                                title = stringResource(R.string.alert_flashlight),
                                subtitle = if (hasFlashHardware) {
                                    stringResource(R.string.alert_flashlight_desc)
                                } else {
                                    stringResource(R.string.alert_flashlight_missing)
                                },
                                checked = notifyFlashlight,
                                onCheckedChange = { notifyFlashlight = it },
                                testTag = "toggle_flashlight"
                            )

                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                            )

                            AlertToggleRow(
                                icon = Icons.AutoMirrored.Filled.Chat,
                                accent = pulseColors.whatsAppAccent,
                                title = stringResource(R.string.alert_whatsapp),
                                subtitle = stringResource(R.string.alert_whatsapp_desc),
                                checked = notifyWhatsApp,
                                onCheckedChange = { notifyWhatsApp = it },
                                testTag = "toggle_whatsapp"
                            )

                            AnimatedVisibility(visible = notifyWhatsApp) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedTextField(
                                        value = whatsAppPhone,
                                        onValueChange = { whatsAppPhone = it },
                                        label = { Text(stringResource(R.string.whatsapp_phone_label)) },
                                        placeholder = { Text(stringResource(R.string.whatsapp_phone_placeholder)) },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Default.Phone,
                                                contentDescription = stringResource(R.string.whatsapp_phone_label)
                                            )
                                        },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("whatsapp_phone_input")
                                    )
                                    Text(
                                        text = stringResource(R.string.whatsapp_helper_note),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    val confirmLabel = stringResource(R.string.action_confirm)
    val cancelLabel = stringResource(R.string.action_cancel)
    val selectTimeTitle = stringResource(R.string.dialog_select_time)
    val setTimeLabel = stringResource(R.string.action_set_time)

    if (showDatePicker) {
        val localCal = Calendar.getInstance().apply { timeInMillis = dueTimeMillis }
        val utcInitMillis = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(
                localCal.get(Calendar.YEAR),
                localCal.get(Calendar.MONTH),
                localCal.get(Calendar.DAY_OF_MONTH)
            )
        }.timeInMillis
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = utcInitMillis)

        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { selectedUtc ->
                            val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                                timeInMillis = selectedUtc
                            }
                            val updated = Calendar.getInstance().apply {
                                timeInMillis = dueTimeMillis
                                set(Calendar.YEAR, utcCal.get(Calendar.YEAR))
                                set(Calendar.MONTH, utcCal.get(Calendar.MONTH))
                                set(Calendar.DAY_OF_MONTH, utcCal.get(Calendar.DAY_OF_MONTH))
                            }
                            dueTimeMillis = updated.timeInMillis
                        }
                        showDatePicker = false
                    }
                ) {
                    Text(confirmLabel)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(cancelLabel)
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showTimePicker) {
        val cal = Calendar.getInstance().apply { timeInMillis = dueTimeMillis }
        val timePickerState = rememberTimePickerState(
            initialHour = cal.get(Calendar.HOUR_OF_DAY),
            initialMinute = cal.get(Calendar.MINUTE),
            is24Hour = true
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text(selectTimeTitle) },
            text = {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    TimePicker(state = timePickerState)
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val updated = Calendar.getInstance().apply {
                            timeInMillis = dueTimeMillis
                            set(Calendar.HOUR_OF_DAY, timePickerState.hour)
                            set(Calendar.MINUTE, timePickerState.minute)
                            set(Calendar.SECOND, 0)
                            set(Calendar.MILLISECOND, 0)
                        }
                        dueTimeMillis = updated.timeInMillis
                        showTimePicker = false
                    }
                ) {
                    Text(setTimeLabel)
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) {
                    Text(cancelLabel)
                }
            }
        )
    }
}

@Composable
private fun QuickTimeChip(
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = modifier.minimumInteractiveComponentSize()
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 9.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun AlertToggleRow(
    icon: ImageVector,
    accent: Color,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(accent.copy(alpha = if (checked) 0.16f else 0.08f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = if (checked) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}
