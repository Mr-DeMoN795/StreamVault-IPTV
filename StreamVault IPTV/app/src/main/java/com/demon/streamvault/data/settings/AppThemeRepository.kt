package com.demon.streamvault.data.settings

import android.content.Context
import androidx.compose.ui.graphics.Color
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Stores lightweight UI settings (accent/app color).
 * We keep it simple: SharedPreferences + an in-memory StateFlow for instant UI updates.
 */
@Singleton
class AppThemeRepository @Inject constructor(
    @ApplicationContext context: Context
) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _primary = MutableStateFlow(loadPrimaryColor())
    val primary: StateFlow<Color> = _primary.asStateFlow()

    fun setPrimaryColor(option: AppColorOption) {
        prefs.edit().putString(KEY_PRIMARY, option.name).apply()
        _primary.value = option.color
    }

    fun getPrimaryOption(): AppColorOption {
        val name = prefs.getString(KEY_PRIMARY, null) ?: return AppColorOption.ORANGE
        return AppColorOption.entries.firstOrNull { it.name == name } ?: AppColorOption.ORANGE
    }

    private fun loadPrimaryColor(): Color = getPrimaryOption().color

    private companion object {
        private const val PREFS_NAME = "theme_prefs"
        private const val KEY_PRIMARY = "accent_color"
    }
}

enum class AppColorOption(val label: String, val color: Color) {
    RED("Red", Color(0xFFE53935)),
    GREEN("Green", Color(0xFF43A047)),
    PURPLE("Purple", Color(0xFF8E24AA)),
    BLACK("Black", Color(0xFF000000)),
    WHITE("White", Color(0xFFFFFFFF)),
    ORANGE("Orange", Color(0xFFFF6D00)),
    YELLOW("Yellow", Color(0xFFFFD600));
}
