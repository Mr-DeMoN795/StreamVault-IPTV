package com.demon.streamvault.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.demon.streamvault.ui.util.isTvMode

private val DarkColorScheme = darkColorScheme(
    primary = AppPrimary,
    onPrimary = AppOnDark,
    primaryContainer = AppPrimaryDark,
    onPrimaryContainer = AppOnDark,
    secondary = AppPrimaryLight,
    onSecondary = AppOnDark,
    tertiary = AppPrimary,
    onTertiary = AppOnDark,
    background = AppBackgroundDark,
    onBackground = AppOnDark,
    surface = AppSurfaceDark,
    onSurface = AppOnDark,
    surfaceVariant = AppSurfaceVariantDark,
    onSurfaceVariant = AppOnDarkVariant
)

private val LightColorScheme = lightColorScheme(
    primary = AppPrimary,
    onPrimary = AppOnLight,
    primaryContainer = AppPrimaryLight,
    onPrimaryContainer = AppOnLight,
    secondary = AppPrimaryDark,
    onSecondary = AppOnLight,
    tertiary = AppPrimary,
    onTertiary = AppOnLight,
    background = AppBackgroundLight,
    onBackground = AppOnLight,
    surface = AppSurfaceLight,
    onSurface = AppOnLight,
    surfaceVariant = AppSurfaceVariantLight,
    onSurfaceVariant = AppOnLight
)

@Composable
fun StreamVaultTheme(
    darkTheme: Boolean = true,
    dynamicColor: Boolean = false,
    primaryOverride: Color? = null,
    content: @Composable () -> Unit
) {
    val baseScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    // Allow the user to override the accent/app color from Settings.
    val colorScheme = if (primaryOverride != null) {
        baseScheme.copy(
            primary = primaryOverride,
            secondary = primaryOverride,
            tertiary = primaryOverride,
            primaryContainer = primaryOverride.copy(alpha = 0.35f),
            secondaryContainer = primaryOverride.copy(alpha = 0.25f)
        )
    } else baseScheme

    val isTv = isTvMode()
    
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            window.statusBarColor = colorScheme.surface.toArgb()
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !darkTheme
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        shapes = if (isTv) TvShapes else Shapes,
        typography = if (isTv) TvTypography else Typography,
        content = content
    )
}
