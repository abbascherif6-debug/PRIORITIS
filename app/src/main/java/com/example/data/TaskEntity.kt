package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class ImportanceLevel(val level: Int, val label: String, val shortLabel: String) {
    LOW(1, "Low", "Low"),
    MEDIUM(2, "Medium", "Med"),
    HIGH(3, "High", "High"),
    CRITICAL(4, "Critical", "Urgent");

    companion object {
        fun fromLevel(level: Int): ImportanceLevel =
            entries.firstOrNull { it.level == level } ?: MEDIUM
    }
}

enum class RepeatInterval(val label: String) {
    NONE("One-time"),
    DAILY("Daily"),
    WEEKLY("Weekly");

    companion object {
        fun fromName(name: String): RepeatInterval =
            entries.firstOrNull { it.name == name } ?: NONE
    }
}

@Entity(tableName = "tasks")
data class TaskEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val title: String,
    val comment: String = "",
    val importance: Int = ImportanceLevel.MEDIUM.level,
    val dueTimeMillis: Long,
    val repeatInterval: String = RepeatInterval.NONE.name,
    val isCompleted: Boolean = false,
    val notifyVibration: Boolean = true,
    val notifyRingtone: Boolean = true,
    val ringtoneUri: String? = null,
    val ringtoneTitle: String = "Default Alarm",
    val notifyFlashlight: Boolean = false,
    val notifyWhatsApp: Boolean = false,
    val whatsAppPhone: String = "",
    val createdAtMillis: Long = System.currentTimeMillis()
) {
    val importanceLevel: ImportanceLevel
        get() = ImportanceLevel.fromLevel(importance)

    val repeat: RepeatInterval
        get() = RepeatInterval.fromName(repeatInterval)

    val hasAnyAlert: Boolean
        get() = notifyVibration || notifyRingtone || notifyFlashlight || notifyWhatsApp
}
