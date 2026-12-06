package com.example.reminder

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.AlarmOff
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Snooze
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ImportanceLevel
import com.example.data.TaskEntity
import com.example.i18n.LanguageManager
import com.example.i18n.labelRes
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalPulseColors
import com.example.ui.theme.PulseTaskTheme
import java.text.SimpleDateFormat
import java.util.Date

class ReminderAlertActivity : ComponentActivity() {

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LanguageManager.wrapContext(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        configureLockscreenFlags()

        val task = extractTaskFromIntent(intent)

        setContent {
            PulseTaskTheme(darkTheme = true) {
                ReminderAlertScreen(
                    task = task,
                    onDismiss = {
                        startService(ReminderAlertService.createDismissIntent(this))
                        finish()
                    },
                    onSnooze = {
                        val snoozeIntent = Intent(this, ReminderAlertService::class.java).apply {
                            action = ReminderAlertService.ACTION_SNOOZE
                            ReminderAlertService.putTaskExtras(this, task)
                        }
                        startService(snoozeIntent)
                        finish()
                    },
                    onComplete = {
                        val completeIntent = Intent(this, ReminderAlertService::class.java).apply {
                            action = ReminderAlertService.ACTION_COMPLETE
                            putExtra(ReminderAlertService.EXTRA_TASK_ID, task.id)
                        }
                        startService(completeIntent)
                        finish()
                    },
                    onOpenWhatsApp = {
                        startService(ReminderAlertService.createDismissIntent(this))
                        val waIntent = AlertHardwareHelper.createWhatsAppIntent(
                            context = this,
                            phone = task.whatsAppPhone,
                            message = AlertHardwareHelper.buildWhatsAppMessage(this, task)
                        )
                        runCatching { startActivity(waIntent) }
                        finish()
                    }
                )
            }
        }
    }

    private fun configureLockscreenFlags() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
            )
        }
    }

    private fun extractTaskFromIntent(intent: Intent?): TaskEntity {
        return TaskEntity(
            id = intent?.getLongExtra(ReminderAlertService.EXTRA_TASK_ID, -1L) ?: -1L,
            title = intent?.getStringExtra(ReminderAlertService.EXTRA_TITLE) ?: getString(R.string.app_name),
            comment = intent?.getStringExtra(ReminderAlertService.EXTRA_COMMENT) ?: "",
            importance = intent?.getIntExtra(
                ReminderAlertService.EXTRA_IMPORTANCE,
                ImportanceLevel.MEDIUM.level
            ) ?: ImportanceLevel.MEDIUM.level,
            dueTimeMillis = intent?.getLongExtra(
                ReminderAlertService.EXTRA_DUE_TIME,
                System.currentTimeMillis()
            ) ?: System.currentTimeMillis(),
            notifyVibration = intent?.getBooleanExtra(ReminderAlertService.EXTRA_VIBRATION, true) ?: true,
            notifyRingtone = intent?.getBooleanExtra(ReminderAlertService.EXTRA_RINGTONE, true) ?: true,
            ringtoneUri = intent?.getStringExtra(ReminderAlertService.EXTRA_RINGTONE_URI),
            notifyFlashlight = intent?.getBooleanExtra(ReminderAlertService.EXTRA_FLASHLIGHT, false) ?: false,
            notifyWhatsApp = intent?.getBooleanExtra(ReminderAlertService.EXTRA_WHATSAPP, false) ?: false,
            whatsAppPhone = intent?.getStringExtra(ReminderAlertService.EXTRA_WHATSAPP_PHONE) ?: ""
        )
    }
}

@Composable
private fun ReminderAlertScreen(
    task: TaskEntity,
    onDismiss: () -> Unit,
    onSnooze: () -> Unit,
    onComplete: () -> Unit,
    onOpenWhatsApp: () -> Unit
) {
    val pulseColors = LocalPulseColors.current
    val accent = pulseColors.colorFor(task.importanceLevel)
    val locale = LanguageManager.resolveLocale(LanguageManager.languageFlow.value)
    val timeLabel = SimpleDateFormat("HH:mm", locale).format(Date(task.dueTimeMillis))
    val importanceUpper = stringResource(task.importanceLevel.labelRes()).uppercase(locale)

    val infiniteTransition = rememberInfiniteTransition(label = "alertPulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 750),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseScale"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(pulseColors.alertBgStart, pulseColors.alertBgEnd)
                )
            )
            .safeDrawingPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 500.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Priority Banner
            Surface(
                shape = RoundedCornerShape(50),
                color = accent.copy(alpha = 0.2f),
                border = BorderStroke(1.dp, accent.copy(alpha = 0.65f))
            ) {
                Text(
                    text = stringResource(R.string.alert_priority_banner, importanceUpper),
                    style = MaterialTheme.typography.labelSmall,
                    color = accent,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }

            // Center PRIORITIS Logo Emblem + Details
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Box(
                        modifier = Modifier
                            .size(144.dp)
                            .scale(pulseScale)
                            .clip(CircleShape)
                            .background(pulseColors.goldAccent.copy(alpha = 0.18f))
                    )
                    Image(
                        painter = painterResource(id = R.drawable.ic_prioritis_logo),
                        contentDescription = stringResource(R.string.cd_logo),
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .size(98.dp)
                            .clip(RoundedCornerShape(24.dp))
                    )
                }

                Text(
                    text = timeLabel,
                    style = MaterialTheme.typography.displaySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = Color.White
                )

                Text(
                    text = task.title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = Color.White,
                    textAlign = TextAlign.Center
                )

                if (task.comment.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color.White.copy(alpha = 0.08f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = task.comment,
                            style = MaterialTheme.typography.bodyLarge,
                            color = Color.White.copy(alpha = 0.9f),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (task.notifyVibration) {
                        Icon(
                            imageVector = Icons.Default.Vibration,
                            contentDescription = stringResource(R.string.alert_vibration),
                            tint = Color.White.copy(alpha = 0.8f),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    if (task.notifyRingtone) {
                        Icon(
                            imageVector = Icons.Default.NotificationsActive,
                            contentDescription = stringResource(R.string.alert_ringtone),
                            tint = Color.White.copy(alpha = 0.8f),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    if (task.notifyFlashlight) {
                        Icon(
                            imageVector = Icons.Default.FlashlightOn,
                            contentDescription = stringResource(R.string.alert_flashlight),
                            tint = pulseColors.flashlightAccent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    if (task.notifyWhatsApp) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Chat,
                            contentDescription = stringResource(R.string.alert_whatsapp),
                            tint = pulseColors.whatsAppAccent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            // Bottom Action Controls
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (task.notifyWhatsApp) {
                    Button(
                        onClick = onOpenWhatsApp,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = pulseColors.whatsAppAccent,
                            contentColor = Color(0xFF00240C)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("alert_whatsapp_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Chat,
                            contentDescription = null
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.action_open_whatsapp))
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onSnooze,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .testTag("alert_snooze_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Snooze,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.action_snooze_10))
                    }

                    if (task.id > 0L) {
                        OutlinedButton(
                            onClick = onComplete,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, pulseColors.whatsAppAccent.copy(alpha = 0.65f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = pulseColors.whatsAppAccent),
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                                .testTag("alert_complete_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.action_mark_done))
                        }
                    }
                }

                Button(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = pulseColors.goldAccent,
                        contentColor = Color(0xFF2B1C00)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .testTag("alert_dismiss_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.AlarmOff,
                        contentDescription = null
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.action_stop_alert))
                }
            }
        }
    }
}
