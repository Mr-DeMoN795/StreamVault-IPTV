package com.demon.streamvault.data.settings

import android.content.Context
import android.content.res.Configuration
import java.util.Locale

object AppLanguageManager {
    private const val PREFS_NAME = "app_prefs"
    private const val KEY_LANGUAGE = "app_language"

    fun getSavedLanguage(context: Context): String? {
        val value = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_LANGUAGE, null)
            ?.trim()
            .orEmpty()
        return value.ifBlank { null }
    }

    fun getEffectiveLanguage(context: Context): String {
        return getSavedLanguage(context)
            ?: if (Locale.getDefault().language.equals("ar", ignoreCase = true)) "ar" else "en"
    }

    fun setLanguage(context: Context, languageTag: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LANGUAGE, languageTag)
            .apply()
    }

    fun wrapContext(base: Context): Context {
        val tag = getSavedLanguage(base) ?: return base
        val locale = Locale.forLanguageTag(tag)
        Locale.setDefault(locale)
        val config = Configuration(base.resources.configuration)
        config.setLocale(locale)
        return base.createConfigurationContext(config)
    }
}
