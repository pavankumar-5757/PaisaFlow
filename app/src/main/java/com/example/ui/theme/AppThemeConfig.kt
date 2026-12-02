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
    // 1. Emerald Luxe (Default: Sophisticated Gemstone Teal & Mint)
    val EmeraldTheme = AppThemeOption(
        id = "default",
        displayName = "Emerald Luxe",
        isGradient = false,
        previewColors = listOf(Color(0xFF0F766E), Color(0xFF2DD4BF)),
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
            tertiaryContainer = SleekTertiaryContainerLight,
            onTertiaryContainer = SleekOnTertiaryContainerLight,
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
            tertiaryContainer = SleekTertiaryContainerDark,
            onTertiaryContainer = SleekOnTertiaryContainerDark,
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

    // 2. Royal Sapphire (Vibrant Indigo & Cyan)
    val SapphireTheme = AppThemeOption(
        id = "sapphire",
        displayName = "Royal Sapphire",
        isGradient = false,
        previewColors = listOf(Color(0xFF4338CA), Color(0xFF38BDF8)),
        lightColorScheme = lightColorScheme(
            primary = Color(0xFF4338CA),
            onPrimary = Color.White,
            primaryContainer = Color(0xFFE0E7FF),
            onPrimaryContainer = Color(0xFF312E81),
            secondary = Color(0xFF0284C7),
            onSecondary = Color.White,
            secondaryContainer = Color(0xFFE0F2FE),
            onSecondaryContainer = Color(0xFF0369A1),
            tertiary = Color(0xFF0D9488),
            onTertiary = Color.White,
            background = Color(0xFFF8FAFC),
            surface = Color.White,
            surfaceVariant = Color(0xFFF1F5F9),
            onBackground = Color(0xFF0F172A),
            onSurface = Color(0xFF0F172A),
            onSurfaceVariant = Color(0xFF475569),
            outline = Color(0xFFCBD5E1),
            outlineVariant = Color(0xFFE2E8F0),
            error = ExpenseRedLight,
            onError = Color.White
        ),
        darkColorScheme = darkColorScheme(
            primary = Color(0xFF818CF8),
            onPrimary = Color(0xFF1E1B4B),
            primaryContainer = Color(0xFF312E81),
            onPrimaryContainer = Color(0xFFE0E7FF),
            secondary = Color(0xFF38BDF8),
            onSecondary = Color(0xFF082F49),
            secondaryContainer = Color(0xFF0C4A6E),
            onSecondaryContainer = Color(0xFFBAE6FD),
            tertiary = Color(0xFF2DD4BF),
            onTertiary = Color(0xFF042F2C),
            background = Color(0xFF0B0F19),
            surface = Color(0xFF111827),
            surfaceVariant = Color(0xFF1E293B),
            onBackground = Color(0xFFF8FAFC),
            onSurface = Color(0xFFF8FAFC),
            onSurfaceVariant = Color(0xFF94A3B8),
            outline = Color(0xFF334155),
            outlineVariant = Color(0xFF1E293B),
            error = ExpenseRed,
            onError = Color(0xFF450A0A)
        )
    )

    // 3. Midnight Amber (Executive Gold & Warm Slate)
    val AmberTheme = AppThemeOption(
        id = "amber",
        displayName = "Midnight Amber",
        isGradient = false,
        previewColors = listOf(Color(0xFFD97706), Color(0xFFFBBF24)),
        lightColorScheme = lightColorScheme(
            primary = Color(0xFFB45309),
            onPrimary = Color.White,
            primaryContainer = Color(0xFFFEF3C7),
            onPrimaryContainer = Color(0xFF78350F),
            secondary = Color(0xFF0F766E),
            onSecondary = Color.White,
            secondaryContainer = Color(0xFFCCFBF1),
            onSecondaryContainer = Color(0xFF115E59),
            tertiary = Color(0xFFBE123C),
            onTertiary = Color.White,
            background = Color(0xFFFAFAF9),
            surface = Color.White,
            surfaceVariant = Color(0xFFF5F5F4),
            onBackground = Color(0xFF1C1917),
            onSurface = Color(0xFF1C1917),
            onSurfaceVariant = Color(0xFF57534E),
            outline = Color(0xFFD6D3D1),
            outlineVariant = Color(0xFFE7E5E4),
            error = ExpenseRedLight,
            onError = Color.White
        ),
        darkColorScheme = darkColorScheme(
            primary = Color(0xFFFBBF24),
            onPrimary = Color(0xFF451A03),
            primaryContainer = Color(0xFF78350F),
            onPrimaryContainer = Color(0xFFFEF3C7),
            secondary = Color(0xFF2DD4BF),
            onSecondary = Color(0xFF042F2C),
            secondaryContainer = Color(0xFF134E4A),
            onSecondaryContainer = Color(0xFF99F6E4),
            tertiary = Color(0xFFFB7185),
            onTertiary = Color(0xFF4C0519),
            background = Color(0xFF14120E),
            surface = Color(0xFF1C1A14),
            surfaceVariant = Color(0xFF29251E),
            onBackground = Color(0xFFFAF8F5),
            onSurface = Color(0xFFFAF8F5),
            onSurfaceVariant = Color(0xFFA8A29E),
            outline = Color(0xFF44403C),
            outlineVariant = Color(0xFF29251E),
            error = ExpenseRed,
            onError = Color(0xFF450A0A)
        )
    )

    // 4. Cyber Violet (Luminous Purple & Electric Rose)
    val VioletTheme = AppThemeOption(
        id = "violet",
        displayName = "Cyber Violet",
        isGradient = false,
        previewColors = listOf(Color(0xFF7C3AED), Color(0xFFEC4899)),
        lightColorScheme = lightColorScheme(
            primary = Color(0xFF7C3AED),
            onPrimary = Color.White,
            primaryContainer = Color(0xFFEDE9FE),
            onPrimaryContainer = Color(0xFF4C1D95),
            secondary = Color(0xFFDB2777),
            onSecondary = Color.White,
            secondaryContainer = Color(0xFFFCE7F3),
            onSecondaryContainer = Color(0xFF831843),
            tertiary = Color(0xFF0D9488),
            onTertiary = Color.White,
            background = Color(0xFFFAF5FF),
            surface = Color.White,
            surfaceVariant = Color(0xFFF3E8FF),
            onBackground = Color(0xFF1E1035),
            onSurface = Color(0xFF1E1035),
            onSurfaceVariant = Color(0xFF584970),
            outline = Color(0xFFD8B4FE),
            outlineVariant = Color(0xFFE9D5FF),
            error = ExpenseRedLight,
            onError = Color.White
        ),
        darkColorScheme = darkColorScheme(
            primary = Color(0xFFA78BFA),
            onPrimary = Color(0xFF2E1065),
            primaryContainer = Color(0xFF4C1D95),
            onPrimaryContainer = Color(0xFFEDE9FE),
            secondary = Color(0xFFF472B6),
            onSecondary = Color(0xFF500724),
            secondaryContainer = Color(0xFF831843),
            onSecondaryContainer = Color(0xFFFCE7F3),
            tertiary = Color(0xFF2DD4BF),
            onTertiary = Color(0xFF042F2C),
            background = Color(0xFF0D0A18),
            surface = Color(0xFF171328),
            surfaceVariant = Color(0xFF251F3D),
            onBackground = Color(0xFFF5F3FF),
            onSurface = Color(0xFFF5F3FF),
            onSurfaceVariant = Color(0xFFA79BC4),
            outline = Color(0xFF4C3E6E),
            outlineVariant = Color(0xFF251F3D),
            error = ExpenseRed,
            onError = Color(0xFF450A0A)
        )
    )

    val DefaultTheme = EmeraldTheme

    val allThemes = listOf(EmeraldTheme, SapphireTheme, AmberTheme, VioletTheme)

    fun getThemeById(id: String?): AppThemeOption {
        if (id.isNullOrBlank()) return EmeraldTheme
        return allThemes.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: EmeraldTheme
    }
}
