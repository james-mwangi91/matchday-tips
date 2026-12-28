package com.matchdaytips.app.ui

import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.matchdaytips.app.R

/** Colour tokens of the design system. Every screen reads them through [pal]. */
@Immutable
data class Palette(
    val dark: Boolean,
    val bg: Color,
    val cardTop: Color,
    val cardBottom: Color,
    val inner: Color,
    val line: Color,
    val nav: Color,
    val text: Color,
    val muted: Color,
    val cyan: Color,
    /** Cyan for small text: the light theme's cyan is too pale to read on white. */
    val cyanText: Color,
    val blue: Color,
    val gold: Color,
    val win: Color,
    val loss: Color,
    val purple: Color,
)

val DarkPalette = Palette(
    dark = true,
    bg = Color(0xFF0B0F19),
    cardTop = Color(0xFF1A2335),
    cardBottom = Color(0xFF141C2C),
    inner = Color(0xFF252F43),
    line = Color(0xFF2A354A),
    nav = Color(0xFF0F1525),
    text = Color(0xFFF8FAFC),
    muted = Color(0xFF94A3B8),
    cyan = Color(0xFF00D2FF),
    cyanText = Color(0xFF22D3EE),
    blue = Color(0xFF3B82F6),
    gold = Color(0xFFF59E0B),
    win = Color(0xFF10B981),
    loss = Color(0xFFEF4444),
    purple = Color(0xFFA78BFA),
)

val LightPalette = Palette(
    dark = false,
    bg = Color(0xFFF8FAFC),
    cardTop = Color(0xFFFFFFFF),
    cardBottom = Color(0xFFFFFFFF),
    inner = Color(0xFFEEF2F7),
    line = Color(0xFFDCE3ED),
    nav = Color(0xFFFFFFFF),
    text = Color(0xFF0F172A),
    muted = Color(0xFF52627A),
    cyan = Color(0xFF00B4D8),
    cyanText = Color(0xFF0284C7),
    blue = Color(0xFF1D4ED8),
    gold = Color(0xFFD97706),
    win = Color(0xFF059669),
    loss = Color(0xFFDC2626),
    purple = Color(0xFF7C3AED),
)

val LocalPalette = staticCompositionLocalOf { DarkPalette }

val pal: Palette
    @Composable @ReadOnlyComposable get() = LocalPalette.current

/** [color] at [amount] strength over the card colour, as a solid colour. */
fun Palette.tint(color: Color, amount: Float): Color = color.copy(alpha = amount).compositeOver(cardBottom)

@Composable
@ReadOnlyComposable
fun slipColor(id: String): Color = when (id) {
    "banker" -> pal.purple
    "safe" -> pal.win
    "double" -> pal.blue
    "multi" -> pal.gold
    else -> pal.cyan
}

val Inter = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
    Font(R.font.inter_bold, FontWeight.Bold),
    Font(R.font.inter_extrabold, FontWeight.ExtraBold),
)

private fun style(size: Int, weight: FontWeight, spacing: Double = 0.0) =
    TextStyle(fontFamily = Inter, fontSize = size.sp, fontWeight = weight, letterSpacing = spacing.sp)

private val Type = Typography(
    headlineMedium = style(26, FontWeight.Bold, -0.4),
    titleLarge = style(18, FontWeight.SemiBold, -0.1),
    titleMedium = style(15, FontWeight.SemiBold),
    bodyLarge = style(14, FontWeight.Normal), // the default for every Text
    bodyMedium = style(14, FontWeight.Normal),
    bodySmall = style(12, FontWeight.Normal),
    labelLarge = style(14, FontWeight.SemiBold),
    labelMedium = style(12, FontWeight.Medium),
    labelSmall = style(12, FontWeight.Medium, 0.2),
)

@Composable
fun MatchdayTheme(dark: Boolean = true, content: @Composable () -> Unit) {
    val p = if (dark) DarkPalette else LightPalette
    val scheme = if (dark) {
        darkColorScheme(
            primary = p.cyan, onPrimary = Color(0xFF00202A), background = p.bg, onBackground = p.text,
            surface = p.cardBottom, onSurface = p.text, surfaceVariant = p.inner, onSurfaceVariant = p.muted,
            surfaceContainerHigh = p.inner, outline = p.line, error = p.loss,
        )
    } else {
        lightColorScheme(
            primary = p.blue, onPrimary = Color.White, background = p.bg, onBackground = p.text,
            surface = p.cardBottom, onSurface = p.text, surfaceVariant = p.inner, onSurfaceVariant = p.muted,
            surfaceContainerHigh = p.cardTop, outline = p.line, error = p.loss,
        )
    }
    MaterialTheme(colorScheme = scheme, typography = Type) {
        CompositionLocalProvider(LocalPalette provides p, LocalContentColor provides p.text, content = content)
    }
}
