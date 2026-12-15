package uz.gapir.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

@Immutable
data class Palette(
    val dark: Boolean,
    val background: Color,
    val grouped: Color,
    val elevated: Color,
    val label: Color,
    val secondaryLabel: Color,
    val tertiaryLabel: Color,
    val separator: Color,
    val fill: Color,
    val tint: Color,
    val red: Color,
    val green: Color,
    val orange: Color,
    val indigo: Color,
    val teal: Color,
    val bar: Color,
)

private val Light = Palette(
    dark = false,
    background = Color(0xFFF2F2F7),
    grouped = Color.White,
    elevated = Color.White,
    label = Color.Black,
    secondaryLabel = Color(0x993C3C43),
    tertiaryLabel = Color(0x4D3C3C43),
    separator = Color(0x4A3C3C43),
    fill = Color(0x1F767680),
    tint = Color(0xFF007AFF),
    red = Color(0xFFFF3B30),
    green = Color(0xFF34C759),
    orange = Color(0xFFFF9500),
    indigo = Color(0xFF5856D6),
    teal = Color(0xFF30B0C7),
    bar = Color(0xFFF9F9F9),
)

private val Dark = Palette(
    dark = true,
    background = Color.Black,
    grouped = Color(0xFF1C1C1E),
    elevated = Color(0xFF2C2C2E),
    label = Color.White,
    secondaryLabel = Color(0x99EBEBF5),
    tertiaryLabel = Color(0x4DEBEBF5),
    separator = Color(0x99545458),
    fill = Color(0x3D767680),
    tint = Color(0xFF0A84FF),
    red = Color(0xFFFF453A),
    green = Color(0xFF30D158),
    orange = Color(0xFFFF9F0A),
    indigo = Color(0xFF5E5CE6),
    teal = Color(0xFF40C8E0),
    bar = Color(0xFF161618),
)

@Immutable
class Type(private val color: Color) {
    private fun style(size: Int, line: Int, weight: FontWeight, tracking: Double) = TextStyle(
        color = color,
        fontSize = size.sp,
        lineHeight = line.sp,
        fontWeight = weight,
        letterSpacing = tracking.em,
    )

    val largeTitle = style(34, 41, FontWeight.Bold, -0.012)
    val title1 = style(28, 34, FontWeight.Bold, -0.01)
    val title2 = style(22, 28, FontWeight.Bold, -0.008)
    val title3 = style(20, 25, FontWeight.SemiBold, -0.006)
    val headline = style(17, 22, FontWeight.SemiBold, -0.004)
    val body = style(17, 22, FontWeight.Normal, -0.004)
    val callout = style(16, 21, FontWeight.Normal, -0.003)
    val subheadline = style(15, 20, FontWeight.Normal, -0.002)
    val footnote = style(13, 18, FontWeight.Normal, 0.0)
    val caption = style(12, 16, FontWeight.Normal, 0.0)
    val reading = style(19, 29, FontWeight.Normal, -0.004)
}

private val LocalPalette = staticCompositionLocalOf { Light }
private val LocalType = staticCompositionLocalOf { Type(Color.Black) }

object Gapir {
    val colors: Palette
        @Composable @ReadOnlyComposable get() = LocalPalette.current
    val type: Type
        @Composable @ReadOnlyComposable get() = LocalType.current
}

@Composable
fun GapirTheme(content: @Composable () -> Unit) {
    val palette = if (isSystemInDarkTheme()) Dark else Light
    val material = if (palette.dark) {
        darkColorScheme(
            primary = palette.tint,
            onPrimary = Color.White,
            background = palette.background,
            surface = palette.grouped,
            onSurface = palette.label,
            onSurfaceVariant = palette.secondaryLabel,
            surfaceContainer = palette.elevated,
            surfaceContainerHigh = palette.elevated,
            error = palette.red,
        )
    } else {
        lightColorScheme(
            primary = palette.tint,
            onPrimary = Color.White,
            background = palette.background,
            surface = palette.grouped,
            onSurface = palette.label,
            onSurfaceVariant = palette.secondaryLabel,
            surfaceContainer = palette.grouped,
            surfaceContainerHigh = palette.grouped,
            error = palette.red,
        )
    }
    MaterialTheme(colorScheme = material) {
        CompositionLocalProvider(
            LocalPalette provides palette,
            LocalType provides Type(palette.label),
            LocalTextSelectionColors provides TextSelectionColors(palette.tint, palette.tint.copy(alpha = 0.3f)),
            content = content,
        )
    }
}
