package com.example.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

data class AppThemeOption(
    val id: String,
    val displayName: String,
    val isGradient: Boolean = false,
    val previewColors: List<Color>,
    val lightColorScheme: ColorScheme,
    val darkColorScheme: ColorScheme
) {
    val gradientBrush: Brush
        get() = Brush.linearGradient(previewColors)
}

object AppThemes {
    val DefaultTheme = AppThemeOption(
        id = "default",
        displayName = "Default",
        isGradient = false,
        previewColors = listOf(Color(0xFF6750A4), Color(0xFF9A82DB)),
        lightColorScheme = lightColorScheme(
            primary = SleekPrimaryLight,
            onPrimary = SleekOnPrimaryLight,
            primaryContainer = SleekPrimaryContainerLight,
            onPrimaryContainer = SleekOnPrimaryContainerLight,
            secondary = SleekSecondaryLight,
            onSecondary = SleekOnSecondaryLight,
            secondaryContainer = SleekSecondaryContainerLight,
            onSecondaryContainer = SleekOnSecondaryContainerLight,
            tertiary = SleekTertiaryLight,
            onTertiary = SleekOnTertiaryLight,
            background = BackgroundLight,
            surface = SurfaceLight,
            surfaceVariant = SurfaceVariantLight,
            onBackground = TextPrimaryLight,
            onSurface = TextPrimaryLight,
            onSurfaceVariant = TextSecondaryLight,
            outline = OutlineLight,
            outlineVariant = OutlineVariantLight,
            error = ExpenseRedLight,
            onError = Color.White
        ),
        darkColorScheme = darkColorScheme(
            primary = SleekPrimaryDark,
            onPrimary = SleekOnPrimaryDark,
            primaryContainer = SleekPrimaryContainerDark,
            onPrimaryContainer = SleekOnPrimaryContainerDark,
            secondary = SleekSecondaryDark,
            onSecondary = SleekOnSecondaryDark,
            secondaryContainer = SleekSecondaryContainerDark,
            onSecondaryContainer = SleekOnSecondaryContainerDark,
            tertiary = SleekTertiaryDark,
            onTertiary = SleekOnTertiaryDark,
            background = BackgroundDark,
            surface = SurfaceDark,
            surfaceVariant = SurfaceVariantDark,
            onBackground = TextPrimaryDark,
            onSurface = TextPrimaryDark,
            onSurfaceVariant = TextSecondaryDark,
            outline = OutlineDark,
            outlineVariant = OutlineVariantDark,
            error = ExpenseRed,
            onError = SleekOnPrimaryDark
        )
    )

    val allThemes = listOf(DefaultTheme)

    fun getThemeById(id: String?): AppThemeOption {
        return DefaultTheme
    }
}
