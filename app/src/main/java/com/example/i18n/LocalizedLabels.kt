package com.example.i18n

import android.content.Context
import androidx.annotation.StringRes
import com.example.R
import com.example.data.ImportanceLevel
import com.example.data.RepeatInterval
import com.example.ui.TaskSortMode
import com.example.ui.TaskTabFilter

@StringRes
fun ImportanceLevel.labelRes(): Int = when (this) {
    ImportanceLevel.LOW -> R.string.importance_low
    ImportanceLevel.MEDIUM -> R.string.importance_medium
    ImportanceLevel.HIGH -> R.string.importance_high
    ImportanceLevel.CRITICAL -> R.string.importance_critical
}

@StringRes
fun ImportanceLevel.shortLabelRes(): Int = when (this) {
    ImportanceLevel.LOW -> R.string.importance_low_short
    ImportanceLevel.MEDIUM -> R.string.importance_medium_short
    ImportanceLevel.HIGH -> R.string.importance_high_short
    ImportanceLevel.CRITICAL -> R.string.importance_critical_short
}

fun ImportanceLevel.localizedLabel(context: Context): String = context.getString(labelRes())

fun ImportanceLevel.localizedShortLabel(context: Context): String = context.getString(shortLabelRes())

@StringRes
fun RepeatInterval.labelRes(): Int = when (this) {
    RepeatInterval.NONE -> R.string.repeat_none
    RepeatInterval.DAILY -> R.string.repeat_daily
    RepeatInterval.WEEKLY -> R.string.repeat_weekly
}

@StringRes
fun TaskTabFilter.labelRes(): Int = when (this) {
    TaskTabFilter.ALL -> R.string.filter_active
    TaskTabFilter.TODAY -> R.string.filter_today
    TaskTabFilter.UPCOMING -> R.string.filter_upcoming
    TaskTabFilter.COMPLETED -> R.string.filter_done
}

@StringRes
fun TaskSortMode.labelRes(): Int = when (this) {
    TaskSortMode.BY_TIME -> R.string.sort_soonest
    TaskSortMode.BY_IMPORTANCE -> R.string.sort_importance
}

@StringRes
fun AppLanguage.labelRes(): Int = when (this) {
    AppLanguage.SYSTEM -> R.string.language_system
    AppLanguage.ENGLISH -> R.string.language_english
    AppLanguage.FRENCH -> R.string.language_french
}
