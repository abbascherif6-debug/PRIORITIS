package com.example.ui

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ImportanceLevel
import com.example.data.TaskEntity
import com.example.i18n.AppLanguage
import com.example.i18n.labelRes
import com.example.reminder.AlertHardwareHelper
import com.example.ui.theme.LocalPulseColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun DeviceSetupScreen(
    currentLanguage: AppLanguage,
    onSelectLanguage: (AppLanguage) -> Unit,
    notificationsGranted: Boolean,
    exactAlarmsGranted: Boolean,
    onRequestNotifications: () -> Unit,
    onOpenExactAlarmSettings: () -> Unit,
    onRescheduleAllAlarms: () -> Unit,
    onTriggerFullTestAlert: (TaskEntity) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val pulseColors = LocalPulseColors.current
    val scope = rememberCoroutineScope()

    val hasFlashlight = remember { AlertHardwareHelper.hasFlashlight(context) }
    val whatsAppInstalled = remember { AlertHardwareHelper.findInstalledWhatsAppPackage(context) != null }
    val isBatteryUnrestricted = remember {
        val pm = context.getSystemService(PowerManager::class.java)
        pm?.isIgnoringBatteryOptimizations(context.packageName) == true
    }
    var testingFlash by remember { mutableStateOf(false) }

    val msgVibrationTested = stringResource(R.string.msg_vibration_tested)
    val msgNoFlashlight = stringResource(R.string.msg_no_flashlight)
    val msgFlashlightTested = stringResource(R.string.msg_flashlight_tested)
    val msgWhatsAppError = stringResource(R.string.msg_whatsapp_error)
    val msgAlarmsResynced = stringResource(R.string.msg_alarms_resynced)
    val testAlarmTitle = stringResource(R.string.test_alarm_title)
    val testAlarmComment = stringResource(R.string.test_alarm_comment)
    val testWaTitle = stringResource(R.string.test_wa_title)
    val testWaComment = stringResource(R.string.test_wa_comment)

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // PRIORITIS Branded Setup Header
            item(key = "setup_header") {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = pulseColors.heroStart,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(pulseColors.heroStart, pulseColors.heroMid, pulseColors.heroEnd)
                                )
                            )
                            .padding(20.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_prioritis_logo),
                            contentDescription = stringResource(R.string.cd_logo),
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .size(54.dp)
                                .clip(RoundedCornerShape(14.dp))
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.setup_header_title),
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = stringResource(R.string.setup_header_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                        }
                    }
                }
            }

            // Language Switcher Card (System / English / Français)
            item(key = "language_card") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.section_language),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Language,
                                        contentDescription = stringResource(R.string.section_language),
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Text(
                                    text = stringResource(R.string.language_subtitle),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                AppLanguage.entries.forEach { lang ->
                                    val selected = currentLanguage == lang
                                    Surface(
                                        onClick = { onSelectLanguage(lang) },
                                        shape = RoundedCornerShape(14.dp),
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.surfaceVariant
                                        },
                                        border = BorderStroke(
                                            1.dp,
                                            if (selected) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                                            }
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .minimumInteractiveComponentSize()
                                            .testTag("language_option_${lang.code}")
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(vertical = 11.dp, horizontal = 6.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Text(
                                                text = lang.badge,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (selected) {
                                                    Color(0xFFFFE57F)
                                                } else {
                                                    MaterialTheme.colorScheme.primary
                                                }
                                            )
                                            Text(
                                                text = stringResource(lang.labelRes()),
                                                style = MaterialTheme.typography.labelMedium,
                                                color = if (selected) {
                                                    MaterialTheme.colorScheme.onPrimary
                                                } else {
                                                    MaterialTheme.colorScheme.onSurface
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Permissions & System Reliability Section
            item(key = "permissions_card") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.section_permissions),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column {
                            DiagnosticRow(
                                icon = Icons.Default.NotificationsActive,
                                title = stringResource(R.string.perm_notif_title),
                                subtitle = if (notificationsGranted) {
                                    stringResource(R.string.perm_notif_ready)
                                } else {
                                    stringResource(R.string.perm_notif_needed)
                                },
                                isReady = notificationsGranted,
                                actionLabel = if (notificationsGranted) null else stringResource(R.string.action_grant),
                                onAction = onRequestNotifications,
                                testTag = "setup_notifications_button"
                            )

                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                            )

                            DiagnosticRow(
                                icon = Icons.Default.Alarm,
                                title = stringResource(R.string.perm_exact_title),
                                subtitle = if (exactAlarmsGranted) {
                                    stringResource(R.string.perm_exact_ready)
                                } else {
                                    stringResource(R.string.perm_exact_needed)
                                },
                                isReady = exactAlarmsGranted,
                                actionLabel = if (exactAlarmsGranted) null else stringResource(R.string.action_enable),
                                onAction = onOpenExactAlarmSettings,
                                testTag = "setup_exact_alarms_button"
                            )

                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                            )

                            DiagnosticRow(
                                icon = Icons.Default.BatteryChargingFull,
                                title = stringResource(R.string.perm_battery_title),
                                subtitle = if (isBatteryUnrestricted) {
                                    stringResource(R.string.perm_battery_ready)
                                } else {
                                    stringResource(R.string.perm_battery_tip)
                                },
                                isReady = isBatteryUnrestricted,
                                actionLabel = stringResource(R.string.action_app_info),
                                onAction = {
                                    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                        data = Uri.fromParts("package", context.packageName, null)
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    }
                                    runCatching { context.startActivity(intent) }
                                },
                                testTag = "setup_battery_info_button"
                            )
                        }
                    }
                }
            }

            // Hardware & Channel Live Diagnostics
            item(key = "hardware_tests") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.section_hw_tests),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                HardwareTestButton(
                                    icon = Icons.Default.Vibration,
                                    label = stringResource(R.string.alert_vibration_short),
                                    accent = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("hw_test_vibration"),
                                    onClick = {
                                        AlertHardwareHelper.startVibration(
                                            context,
                                            ImportanceLevel.HIGH,
                                            repeat = false
                                        )
                                        onShowMessage(msgVibrationTested)
                                    }
                                )

                                HardwareTestButton(
                                    icon = Icons.Default.FlashlightOn,
                                    label = if (testingFlash) {
                                        stringResource(R.string.hw_flashing)
                                    } else {
                                        stringResource(R.string.alert_flashlight)
                                    },
                                    accent = pulseColors.flashlightAccent,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("hw_test_flashlight"),
                                    onClick = {
                                        if (!hasFlashlight) {
                                            onShowMessage(msgNoFlashlight)
                                        } else if (!testingFlash) {
                                            testingFlash = true
                                            scope.launch(Dispatchers.Default) {
                                                val camId = AlertHardwareHelper.findFlashCameraId(context)
                                                repeat(3) {
                                                    AlertHardwareHelper.setTorchState(context, camId, true)
                                                    delay(220)
                                                    AlertHardwareHelper.setTorchState(context, camId, false)
                                                    delay(180)
                                                }
                                                testingFlash = false
                                            }
                                            onShowMessage(msgFlashlightTested)
                                        }
                                    }
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                HardwareTestButton(
                                    icon = Icons.Default.NotificationsActive,
                                    label = stringResource(R.string.hw_full_alarm),
                                    accent = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("hw_test_full_alert"),
                                    onClick = {
                                        onTriggerFullTestAlert(
                                            TaskEntity(
                                                id = -1L,
                                                title = testAlarmTitle,
                                                comment = testAlarmComment,
                                                importance = ImportanceLevel.HIGH.level,
                                                dueTimeMillis = System.currentTimeMillis(),
                                                notifyVibration = true,
                                                notifyRingtone = true,
                                                notifyFlashlight = hasFlashlight,
                                                notifyWhatsApp = true
                                            )
                                        )
                                    }
                                )

                                HardwareTestButton(
                                    icon = Icons.AutoMirrored.Filled.Chat,
                                    label = if (whatsAppInstalled) {
                                        stringResource(R.string.alert_whatsapp)
                                    } else {
                                        stringResource(R.string.hw_wa_share)
                                    },
                                    accent = pulseColors.whatsAppAccent,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("hw_test_whatsapp"),
                                    onClick = {
                                        val intent = AlertHardwareHelper.createWhatsAppIntent(
                                            context = context,
                                            phone = "",
                                            message = AlertHardwareHelper.buildWhatsAppMessage(
                                                context = context,
                                                title = testWaTitle,
                                                comment = testWaComment,
                                                importance = ImportanceLevel.MEDIUM,
                                                dueTimeMillis = System.currentTimeMillis()
                                            )
                                        )
                                        runCatching { context.startActivity(intent) }
                                            .onFailure { onShowMessage(msgWhatsAppError) }
                                    }
                                )
                            }

                            OutlinedButton(
                                onClick = {
                                    onRescheduleAllAlarms()
                                    onShowMessage(msgAlarmsResynced)
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("reschedule_all_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(stringResource(R.string.hw_resync_alarms))
                            }
                        }
                    }
                }
            }

            // Local Sideload Install Guide Card
            item(key = "sideload_guide") {
                val flashStatus = if (hasFlashlight) {
                    stringResource(R.string.status_detected)
                } else {
                    stringResource(R.string.status_unavailable)
                }
                val waStatus = if (whatsAppInstalled) {
                    stringResource(R.string.status_installed)
                } else {
                    stringResource(R.string.status_not_detected)
                }
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.sideload_guide_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.sideload_guide_body),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = stringResource(
                                R.string.device_status_line,
                                Build.VERSION.SDK_INT,
                                flashStatus,
                                waStatus
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DiagnosticRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    isReady: Boolean,
    actionLabel: String?,
    onAction: () -> Unit,
    testTag: String
) {
    val pulseColors = LocalPulseColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(
                    if (isReady) pulseColors.whatsAppAccent.copy(alpha = 0.14f)
                    else MaterialTheme.colorScheme.secondaryContainer
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isReady) Icons.Default.CheckCircle else icon,
                contentDescription = title,
                tint = if (isReady) pulseColors.whatsAppAccent else MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.size(20.dp)
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (!isReady) {
                    Icon(
                        imageVector = Icons.Default.WarningAmber,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (actionLabel != null) {
            FilledTonalButton(
                onClick = onAction,
                modifier = Modifier.testTag(testTag)
            ) {
                Text(actionLabel)
            }
        }
    }
}

@Composable
private fun HardwareTestButton(
    icon: ImageVector,
    label: String,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = accent.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.32f)),
        modifier = modifier.height(56.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = accent,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = accent,
                maxLines = 1
            )
        }
    }
}
