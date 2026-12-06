package com.example.reminder

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import com.example.R
import com.example.data.ImportanceLevel
import com.example.data.TaskEntity
import com.example.i18n.LanguageManager
import com.example.i18n.localizedLabel
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date

object AlertHardwareHelper {
    private const val TAG = "AlertHardwareHelper"

    fun hasFlashlight(context: Context): Boolean {
        return context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_FLASH)
    }

    fun findFlashCameraId(context: Context): String? {
        return try {
            val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
                ?: return null
            cameraManager.cameraIdList.firstOrNull { id ->
                val chars = cameraManager.getCameraCharacteristics(id)
                val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                val isBack = chars.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
                hasFlash && isBack
            } ?: cameraManager.cameraIdList.firstOrNull { id ->
                val chars = cameraManager.getCameraCharacteristics(id)
                chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        } catch (e: Exception) {
            Log.w(TAG, "Unable to inspect camera flash", e)
            null
        }
    }

    fun setTorchState(context: Context, cameraId: String?, enabled: Boolean): Boolean {
        if (cameraId == null) return false
        return try {
            val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
                ?: return false
            cameraManager.setTorchMode(cameraId, enabled)
            true
        } catch (e: Exception) {
            Log.w(TAG, "Torch toggle failed (enabled=$enabled)", e)
            false
        }
    }

    fun getVibrator(context: Context): Vibrator? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    fun vibrationPatternFor(importance: ImportanceLevel): LongArray {
        return when (importance) {
            ImportanceLevel.LOW -> longArrayOf(0, 260, 500, 260, 900)
            ImportanceLevel.MEDIUM -> longArrayOf(0, 350, 220, 350, 700)
            ImportanceLevel.HIGH -> longArrayOf(0, 400, 150, 400, 150, 500, 550)
            ImportanceLevel.CRITICAL -> longArrayOf(0, 220, 100, 220, 100, 600, 150, 220, 100, 220, 450)
        }
    }

    fun startVibration(context: Context, importance: ImportanceLevel, repeat: Boolean = true) {
        val vibrator = getVibrator(context) ?: return
        if (!vibrator.hasVibrator()) return
        val pattern = vibrationPatternFor(importance)
        val repeatIndex = if (repeat) 0 else -1
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createWaveform(pattern, repeatIndex))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(pattern, repeatIndex)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Vibration failed", e)
        }
    }

    fun stopVibration(context: Context) {
        try {
            getVibrator(context)?.cancel()
        } catch (e: Exception) {
            Log.w(TAG, "Stop vibration failed", e)
        }
    }

    fun resolveRingtoneUri(ringtoneUriString: String?): Uri? {
        if (!ringtoneUriString.isNullOrBlank()) {
            return runCatching { Uri.parse(ringtoneUriString) }.getOrNull()
        }
        return RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
    }

    fun getRingtoneTitle(context: Context, uri: Uri?): String {
        val localized = LanguageManager.wrapContext(context)
        if (uri == null) return localized.getString(R.string.default_ringtone_label)
        return try {
            RingtoneManager.getRingtone(context, uri)?.getTitle(context)?.takeIf { it.isNotBlank() }
                ?: localized.getString(R.string.custom_ringtone_label)
        } catch (_: Exception) {
            localized.getString(R.string.custom_ringtone_label)
        }
    }

    fun createAlarmMediaPlayer(context: Context, ringtoneUriString: String?, looping: Boolean = true): MediaPlayer? {
        val uri = resolveRingtoneUri(ringtoneUriString) ?: return null
        return try {
            MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                setDataSource(context, uri)
                isLooping = looping
                prepare()
                start()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed playing custom ringtone, retrying default", e)
            val fallback = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION) ?: return null
            try {
                MediaPlayer().apply {
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ALARM)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    setDataSource(context, fallback)
                    isLooping = looping
                    prepare()
                    start()
                }
            } catch (ex: Exception) {
                Log.w(TAG, "Fallback ringtone playback failed", ex)
                null
            }
        }
    }

    fun findInstalledWhatsAppPackage(context: Context): String? {
        val pm = context.packageManager
        val candidates = listOf("com.whatsapp", "com.whatsapp.w4b")
        return candidates.firstOrNull { pkg ->
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0))
                } else {
                    @Suppress("DEPRECATION")
                    pm.getPackageInfo(pkg, 0)
                }
                true
            } catch (_: PackageManager.NameNotFoundException) {
                false
            }
        }
    }

    fun buildWhatsAppMessage(
        context: Context,
        title: String,
        comment: String,
        importance: ImportanceLevel,
        dueTimeMillis: Long
    ): String {
        val localized = LanguageManager.wrapContext(context)
        val locale = LanguageManager.resolveLocale(LanguageManager.getSavedLanguage(context))
        val formattedTime = SimpleDateFormat("EEE, d MMM • HH:mm", locale)
            .format(Date(dueTimeMillis))
        val importanceText = importance.localizedLabel(localized).uppercase(locale)
        return buildString {
            append(localized.getString(R.string.whatsapp_msg_header, importanceText))
            append("\n")
            append(localized.getString(R.string.whatsapp_msg_task, title))
            append("\n")
            append(localized.getString(R.string.whatsapp_msg_scheduled, formattedTime))
            if (comment.isNotBlank()) {
                append("\n")
                append(localized.getString(R.string.whatsapp_msg_note, comment))
            }
        }
    }

    fun buildWhatsAppMessage(context: Context, task: TaskEntity): String =
        buildWhatsAppMessage(context, task.title, task.comment, task.importanceLevel, task.dueTimeMillis)

    fun createWhatsAppIntent(context: Context, phone: String, message: String): Intent {
        val localized = LanguageManager.wrapContext(context)
        val cleanPhone = phone.filter { it.isDigit() }
        val whatsAppPkg = findInstalledWhatsAppPackage(context)
        val encodedText = URLEncoder.encode(message, Charsets.UTF_8.name())

        return if (cleanPhone.isNotBlank()) {
            val uri = Uri.parse("https://api.whatsapp.com/send?phone=$cleanPhone&text=$encodedText")
            Intent(Intent.ACTION_VIEW, uri).apply {
                if (whatsAppPkg != null) {
                    setPackage(whatsAppPkg)
                }
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } else if (whatsAppPkg != null) {
            Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, message)
                setPackage(whatsAppPkg)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } else {
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, message)
            }
            Intent.createChooser(sendIntent, localized.getString(R.string.whatsapp_chooser_title)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
    }
}
