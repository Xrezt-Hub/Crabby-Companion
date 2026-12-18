package com.crabby.companion.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.crabby.companion.data.CrabbyThemeId
import com.crabby.companion.luau.LuauSyntaxColors

data class CrabbyPalette(
    val background: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val border: Color,
    val primary: Color,
    val primaryMuted: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val success: Color,
    val warning: Color,
    val error: Color,
    val syntax: LuauSyntaxColors
)

val LocalCrabbyPalette = staticCompositionLocalOf { paletteFor(CrabbyThemeId.OBSIDIAN_VIOLET) }

fun paletteFor(id: CrabbyThemeId): CrabbyPalette = when (id) {
    CrabbyThemeId.OBSIDIAN_VIOLET -> CrabbyPalette(
        background = Color(0xFF0E0D14),
        surface = Color(0xFF161522),
        surfaceElevated = Color(0xFF1F1E2E),
        border = Color(0xFF2D2B42),
        primary = Color(0xFF8B6EFF),
        primaryMuted = Color(0xFF2B2447),
        textPrimary = Color(0xFFF2F1F8),
        textSecondary = Color(0xFF9C99B3),
        success = Color(0xFF4ADE80),
        warning = Color(0xFFFBBF24),
        error = Color(0xFFF87171),
        syntax = LuauSyntaxColors(
            keyword = Color(0xFFB392F0),
            builtin = Color(0xFF79C0FF),
            typeName = Color(0xFF7EE787),
            string = Color(0xFFA5D6FF),
            number = Color(0xFFFFAB70),
            comment = Color(0xFF70758A),
            operator = Color(0xFFD2A8FF),
            identifier = Color(0xFFECEBF5),
            punctuation = Color(0xFF9E9BB3)
        )
    )
    CrabbyThemeId.MIDNIGHT_SLATE -> CrabbyPalette(
        background = Color(0xFF0B111A),
        surface = Color(0xFF121B28),
        surfaceElevated = Color(0xFF1B2738),
        border = Color(0xFF2A3A50),
        primary = Color(0xFF5B9CF6),
        primaryMuted = Color(0xFF1A2F4D),
        textPrimary = Color(0xFFEFF4FA),
        textSecondary = Color(0xFF93A5BC),
        success = Color(0xFF34D399),
        warning = Color(0xFFFBBF24),
        error = Color(0xFFF87171),
        syntax = LuauSyntaxColors(
            keyword = Color(0xFF79B8FF),
            builtin = Color(0xFF9ECBFF),
            typeName = Color(0xFF85E89D),
            string = Color(0xFFFFEA7F),
            number = Color(0xFFFFAB70),
            comment = Color(0xFF6A7B91),
            operator = Color(0xFFB392F0),
            identifier = Color(0xFFEBF2FA),
            punctuation = Color(0xFF8DA2BA)
        )
    )
    CrabbyThemeId.CARBON_EMERALD -> CrabbyPalette(
        background = Color(0xFF0B0F0D),
        surface = Color(0xFF131A16),
        surfaceElevated = Color(0xFF1B2620),
        border = Color(0xFF2A3B32),
        primary = Color(0xFF38B884),
        primaryMuted = Color(0xFF193529),
        textPrimary = Color(0xFFEEF5F1),
        textSecondary = Color(0xFF93A89D),
        success = Color(0xFF4ADE80),
        warning = Color(0xFFEAB308),
        error = Color(0xFFF87171),
        syntax = LuauSyntaxColors(
            keyword = Color(0xFF56D39A),
            builtin = Color(0xFF79C0FF),
            typeName = Color(0xFFA7F3D0),
            string = Color(0xFFFCD34D),
            number = Color(0xFFFB923C),
            comment = Color(0xFF64786E),
            operator = Color(0xFF93C5FD),
            identifier = Color(0xFFEBF4EF),
            punctuation = Color(0xFF8FA59A)
        )
    )
    CrabbyThemeId.GRAPHITE_AMBER -> CrabbyPalette(
        background = Color(0xFF11100E),
        surface = Color(0xFF1B1916),
        surfaceElevated = Color(0xFF26231F),
        border = Color(0xFF3A352E),
        primary = Color(0xFFE59A46),
        primaryMuted = Color(0xFF3D2C19),
        textPrimary = Color(0xFFF6F2EC),
        textSecondary = Color(0xFFAFA699),
        success = Color(0xFF4ADE80),
        warning = Color(0xFFF59E0B),
        error = Color(0xFFF87171),
        syntax = LuauSyntaxColors(
            keyword = Color(0xFFF3B266),
            builtin = Color(0xFF7DD3FC),
            typeName = Color(0xFF86EFAC),
            string = Color(0xFFFDE68A),
            number = Color(0xFFFCA5A5),
            comment = Color(0xFF7E766B),
            operator = Color(0xFFE59A46),
            identifier = Color(0xFFF4EFE8),
            punctuation = Color(0xFFA89F92)
        )
    )
}

private val CrabbyTypography = Typography(
    headlineMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 24.sp),
    titleLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 19.sp),
    titleMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 16.sp),
    bodyMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 14.sp),
    bodySmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 12.sp),
    labelMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 12.sp)
)

@Composable
fun CrabbyTheme(
    themeId: CrabbyThemeId,
    content: @Composable () -> Unit
) {
    val palette = paletteFor(themeId)
    val colorScheme = darkColorScheme(
        primary = palette.primary,
        onPrimary = Color(0xFF0E0D14),
        background = palette.background,
        onBackground = palette.textPrimary,
        surface = palette.surface,
        onSurface = palette.textPrimary,
        surfaceVariant = palette.surfaceElevated,
        onSurfaceVariant = palette.textSecondary,
        outline = palette.border,
        error = palette.error
    )
    CompositionLocalProvider(LocalCrabbyPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = CrabbyTypography,
            content = content
        )
    }
}
