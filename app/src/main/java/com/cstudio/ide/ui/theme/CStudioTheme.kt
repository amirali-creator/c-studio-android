package com.cstudio.ide.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.cstudio.ide.model.ThemeMode

data class CStudioPalette(
    val canvas: Color,
    val surface: Color,
    val elevated: Color,
    val border: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val purple: Color,
    val blue: Color,
    val green: Color,
    val orange: Color,
    val red: Color,
    val isLight: Boolean
)

val PureBlackPalette = CStudioPalette(
    canvas = Color(0xFF000000),
    surface = Color(0xFF07080B),
    elevated = Color(0xFF0E1016),
    border = Color(0xFF232735),
    textPrimary = Color(0xFFF8FAFC),
    textSecondary = Color(0xFFCBD5E1),
    textMuted = Color(0xFF8B95AB),
    purple = Color(0xFFC084FC),
    blue = Color(0xFF38BDF8),
    green = Color(0xFF4ADE80),
    orange = Color(0xFFFB923C),
    red = Color(0xFFF87171),
    isLight = false
)

val CharcoalPalette = PureBlackPalette.copy(
    canvas = Color(0xFF101218),
    surface = Color(0xFF151821),
    elevated = Color(0xFF1C202C),
    border = Color(0xFF2A3040)
)

val LightPalette = CStudioPalette(
    canvas = Color(0xFFFFFFFF),
    surface = Color(0xFFF8FAFC),
    elevated = Color(0xFFF1F5F9),
    border = Color(0xFFCBD5E1),
    textPrimary = Color(0xFF0F172A),
    textSecondary = Color(0xFF334155),
    textMuted = Color(0xFF64748B),
    purple = Color(0xFF7E22CE),
    blue = Color(0xFF0284C7),
    green = Color(0xFF16A34A),
    orange = Color(0xFFEA580C),
    red = Color(0xFFDC2626),
    isLight = true
)

val LocalCStudioPalette = staticCompositionLocalOf { PureBlackPalette }

@Composable
fun CStudioTheme(
    mode: ThemeMode,
    content: @Composable () -> Unit
) {
    val palette = when (mode) {
        ThemeMode.PURE_BLACK -> PureBlackPalette
        ThemeMode.CHARCOAL -> CharcoalPalette
        ThemeMode.LIGHT -> LightPalette
    }

    val colorScheme = if (palette.isLight) {
        lightColorScheme(
            primary = palette.purple,
            secondary = palette.blue,
            tertiary = palette.green,
            background = palette.canvas,
            surface = palette.surface,
            onBackground = palette.textPrimary,
            onSurface = palette.textPrimary
        )
    } else {
        darkColorScheme(
            primary = palette.purple,
            secondary = palette.blue,
            tertiary = palette.green,
            background = palette.canvas,
            surface = palette.surface,
            onBackground = palette.textPrimary,
            onSurface = palette.textPrimary
        )
    }

    CompositionLocalProvider(LocalCStudioPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            content = content
        )
    }
}
