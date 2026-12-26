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
                        surfaceVariant = Color(0xFF141821)
                    )
                } else base
            }
            useDark && isAmoled -> darkColorScheme(
                primary = palette.darkPrimary,
                onPrimary = Color(0xFF090D16),
                primaryContainer = palette.darkContainer,
                onPrimaryContainer = Color(0xFFF1F5F9),
                secondary = palette.darkPrimary,
                onSecondary = Color(0xFF090D16),
                secondaryContainer = Color(0xFF141821),
                onSecondaryContainer = Color(0xFFE2E8F0),
                background = Color(0xFF000000),
                onBackground = Color(0xFFF8FAFC),
                surface = Color(0xFF0E1117),
                onSurface = Color(0xFFF1F5F9),
                surfaceVariant = Color(0xFF151923),
                onSurfaceVariant = Color(0xFF94A3B8),
                outline = Color(0xFF262D3D),
                outlineVariant = Color(0x14FFFFFF)
            )
            useDark -> darkColorScheme(
                primary = palette.darkPrimary,
                onPrimary = LinkPadOnPrimaryDark,
                primaryContainer = palette.darkContainer,
                onPrimaryContainer = Color(0xFFF1F5F9),
                secondary = LinkPadSecondaryDark,
                onSecondary = LinkPadOnSecondaryDark,
                secondaryContainer = LinkPadSecondaryContainerDark,
                onSecondaryContainer = LinkPadOnSecondaryContainerDark,
                background = LinkPadBackgroundDark,
                onBackground = LinkPadOnBackgroundDark,
                surface = LinkPadSurfaceDark,
                onSurface = LinkPadOnSurfaceDark,
                surfaceVariant = LinkPadSurfaceVariantDark,
                onSurfaceVariant = LinkPadOnSurfaceVariantDark,
                outline = LinkPadOutlineDark,
                outlineVariant = LinkPadOutlineVariantDark
            )
            else -> lightColorScheme(
                primary = palette.lightPrimary,
                onPrimary = Color.White,
                primaryContainer = palette.lightContainer,
                onPrimaryContainer = Color(0xFF0F172A),
                secondary = LinkPadSecondaryLight,
                onSecondary = LinkPadOnSecondaryLight,
                secondaryContainer = LinkPadSecondaryContainerLight,
                onSecondaryContainer = LinkPadOnSecondaryContainerLight,
                background = LinkPadBackgroundLight,
                onBackground = LinkPadOnBackgroundLight,
                surface = LinkPadSurfaceLight,
                onSurface = LinkPadOnSurfaceLight,
                surfaceVariant = LinkPadSurfaceVariantLight,
                onSurfaceVariant = LinkPadOnSurfaceVariantLight,
                outline = LinkPadOutlineLight,
                outlineVariant = LinkPadOutlineVariantLight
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
