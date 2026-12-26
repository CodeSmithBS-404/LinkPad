package com.example.linkpad.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import com.example.linkpad.data.preferences.AccentPalette
import com.example.linkpad.data.preferences.AppearanceConfig
import com.example.linkpad.data.preferences.ThemeMode

val LocalAppearanceConfig = staticCompositionLocalOf { AppearanceConfig() }

@Composable
fun LinkPadTheme(
    appearanceConfig: AppearanceConfig = AppearanceConfig(),
    dynamicColor: Boolean = appearanceConfig.accentPalette == AccentPalette.DYNAMIC,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = when (appearanceConfig.themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.AMOLED -> true
    }
    val isAmoled = appearanceConfig.themeMode == ThemeMode.AMOLED
    val context = LocalContext.current

    val colorScheme: ColorScheme = remember(useDark, isAmoled, appearanceConfig.accentPalette, dynamicColor) {
        val useDynamic = (appearanceConfig.accentPalette == AccentPalette.DYNAMIC || dynamicColor) &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            appearanceConfig.accentPalette == AccentPalette.DYNAMIC

        val palette = appearanceConfig.accentPalette
        when {
            useDynamic -> {
                val base = if (useDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
                if (isAmoled) {
                    base.copy(
                        background = Color(0xFF000000),
                        surface = Color(0xFF0E1117),
                        surfaceVariant = Color(0xFF171C27),
                        surfaceContainerHigh = Color(0xFF1E2433),
                        outlineVariant = Color(0x2EFFFFFF)
                    )
                } else base
            }
            useDark && isAmoled -> darkColorScheme(
                primary = palette.darkPrimary,
                onPrimary = Color(0xFF070A12),
                primaryContainer = palette.darkContainer,
                onPrimaryContainer = Color(0xFFF8FAFC),
                secondary = palette.darkPrimary,
                onSecondary = Color(0xFF070A12),
                secondaryContainer = Color(0xFF1C2333),
                onSecondaryContainer = Color(0xFFF1F5F9),
                background = Color(0xFF000000),
                onBackground = Color(0xFFF8FAFC),
                surface = Color(0xFF0E1117),
                onSurface = Color(0xFFF8FAFC),
                surfaceVariant = Color(0xFF171C27),
                surfaceContainerHigh = Color(0xFF1F2636),
                onSurfaceVariant = Color(0xFFB4C0D2),
                outline = Color(0xFF475569),
                outlineVariant = Color(0x2EFFFFFF)
            )
            useDark -> darkColorScheme(
                primary = palette.darkPrimary,
                onPrimary = Color(0xFF070A12),
                primaryContainer = palette.darkContainer,
                onPrimaryContainer = Color(0xFFF8FAFC),
                secondary = LinkPadSecondaryDark,
                onSecondary = Color(0xFF0A0E2A),
                secondaryContainer = Color(0xFF232B45),
                onSecondaryContainer = Color(0xFFE2E8F0),
                background = LinkPadBackgroundDark,
                onBackground = Color(0xFFF8FAFC),
                surface = LinkPadSurfaceDark,
                onSurface = Color(0xFFF8FAFC),
                surfaceVariant = Color(0xFF1B2231),
                surfaceContainerHigh = Color(0xFF21293B),
                onSurfaceVariant = Color(0xFFB4C0D2),
                outline = Color(0xFF4C5A73),
                outlineVariant = Color(0x2AFFFFFF)
            )
            else -> lightColorScheme(
                primary = palette.lightPrimary,
                onPrimary = Color.White,
                primaryContainer = palette.lightContainer,
                onPrimaryContainer = Color(0xFF0F172A),
                secondary = LinkPadSecondaryLight,
                onSecondary = Color.White,
                secondaryContainer = LinkPadSecondaryContainerLight,
                onSecondaryContainer = Color(0xFF1E1B4B),
                background = LinkPadBackgroundLight,
                onBackground = Color(0xFF0F172A),
                surface = LinkPadSurfaceLight,
                onSurface = Color(0xFF0F172A),
                surfaceVariant = Color(0xFFE7ECF4),
                surfaceContainerHigh = Color(0xFFE2E8F0),
                onSurfaceVariant = Color(0xFF334155),
                outline = Color(0xFF94A3B8),
                outlineVariant = Color(0xFFCBD5E1)
            )
        }
    }

    val scaledTypography = remember(appearanceConfig.textSizeScale) {
        scaleTypography(Typography, appearanceConfig.textSizeScale.multiplier)
    }

    CompositionLocalProvider(LocalAppearanceConfig provides appearanceConfig) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = scaledTypography,
            content = content
        )
    }
}

private fun scaleTypography(base: Typography, scale: Float): Typography {
    if (scale == 1.0f) return base
    fun TextStyle.s() = copy(fontSize = fontSize * scale, lineHeight = lineHeight * scale)
    return Typography(
        displayLarge = base.displayLarge.s(),
        displayMedium = base.displayMedium.s(),
        displaySmall = base.displaySmall.s(),
        headlineLarge = base.headlineLarge.s(),
        headlineMedium = base.headlineMedium.s(),
        headlineSmall = base.headlineSmall.s(),
        titleLarge = base.titleLarge.s(),
        titleMedium = base.titleMedium.s(),
        titleSmall = base.titleSmall.s(),
        bodyLarge = base.bodyLarge.s(),
        bodyMedium = base.bodyMedium.s(),
        bodySmall = base.bodySmall.s(),
        labelLarge = base.labelLarge.s(),
        labelMedium = base.labelMedium.s(),
        labelSmall = base.labelSmall.s()
    )
}
