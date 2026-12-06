package com.example.i18n

import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

enum class AppLanguage(val code: String, val badge: String) {
    SYSTEM("system", "AUTO"),
    ENGLISH("en", "EN"),
    FRENCH("fr", "FR");

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code == code } ?: SYSTEM
    }
}

/**
 * Wraps an Activity (or any Context) while overriding only its Resources with a localized
 * configuration. Preserving the Activity as baseContext ensures Window tokens, Dialogs,
 * ActivityResultRegistryOwner, and OnBackPressedDispatcherOwner all resolve safely.
 */
class LocalizedContextWrapper(
    base: Context,
    private val localizedResources: Resources
) : ContextWrapper(base) {
    override fun getResources(): Resources = localizedResources
}

object LanguageManager {
    private const val PREFS_NAME = "prioritis_language_prefs"
    private const val KEY_LANGUAGE = "selected_language"

    private val _languageFlow = MutableStateFlow(AppLanguage.SYSTEM)
    val languageFlow: StateFlow<AppLanguage> = _languageFlow.asStateFlow()

    fun init(context: Context) {
        val saved = getSavedLanguage(context)
        _languageFlow.value = saved
        Locale.setDefault(resolveLocale(saved))
    }

    fun getSavedLanguage(context: Context): AppLanguage {
        val safeCtx = context.applicationContext ?: context
        val prefs = safeCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return AppLanguage.fromCode(prefs.getString(KEY_LANGUAGE, AppLanguage.SYSTEM.code))
    }

    fun setLanguage(context: Context, language: AppLanguage) {
        val safeCtx = context.applicationContext ?: context
        val prefs = safeCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_LANGUAGE, language.code).apply()
        _languageFlow.value = language
        Locale.setDefault(resolveLocale(language))
    }

    fun toggleEnglishFrench(context: Context) {
        val activeLocale = resolveLocale(_languageFlow.value)
        val next = if (activeLocale.language.equals("fr", ignoreCase = true)) {
            AppLanguage.ENGLISH
        } else {
            AppLanguage.FRENCH
        }
        setLanguage(context, next)
    }

    fun resolveLocale(language: AppLanguage): Locale {
        return when (language) {
            AppLanguage.ENGLISH -> Locale.ENGLISH
            AppLanguage.FRENCH -> Locale.FRENCH
            AppLanguage.SYSTEM -> {
                val sysConfig = Resources.getSystem().configuration
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                    sysConfig.locales[0] ?: Locale.ENGLISH
                } else {
                    @Suppress("DEPRECATION")
                    sysConfig.locale ?: Locale.ENGLISH
                }
            }
        }
    }

    fun localizedConfiguration(base: Context, language: AppLanguage = getSavedLanguage(base)): Configuration {
        val locale = resolveLocale(language)
        Locale.setDefault(locale)
        return Configuration(base.resources.configuration).apply {
            setLocale(locale)
            setLayoutDirection(locale)
        }
    }

    fun wrapContext(base: Context, language: AppLanguage = getSavedLanguage(base)): Context {
        val config = localizedConfiguration(base, language)
        return base.createConfigurationContext(config)
    }

    fun wrapActivityContext(activity: Context, language: AppLanguage): Context {
        val configContext = wrapContext(activity, language)
        return LocalizedContextWrapper(activity, configContext.resources)
    }
}
