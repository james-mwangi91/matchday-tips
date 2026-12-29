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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.matchdaytips.app.R

/**
 * Colour tokens of the design system. Every screen reads them through [pal].
 *
 * One accent, and only for what can be tapped or is selected. Rings and bars are neutral.
 * Green and red mean won and lost and nothing else; [live] is only for games being played.
 */
@Immutable
data class Palette(
    val dark: Boolean,
    // Surfaces, from the page upwards.
    val bg: Color,
    val card: Color,
    val raised: Color,
    /** Hairlines around and inside cards. */
    val line: Color,
    /** Outline of a neutral button. */
    val edge: Color,
    val text: Color,
    val muted: Color,
    /** Filled part of rings and bars, over [track]. */
    val meter: Color,
    val track: Color,
    val accent: Color,
    val onAccent: Color,
    /** Background of whatever is selected. */
    val accentSoft: Color,
    val win: Color,
    val winSoft: Color,
    val loss: Color,
    val lossSoft: Color,
    /** Fill behind white text, so darker than [loss]. */
    val live: Color,
)

val DarkPalette = Palette(
    dark = true,
    bg = Color(0xFF0B0F19),
    card = Color(0xFF141B29),
    raised = Color(0xFF1E283A),
    line = Color(0xFF263146),
    edge = Color(0xFF61718D),
    text = Color(0xFFF5F7FA),
    muted = Color(0xFF9AA7BC),
    meter = Color(0xFFD5DDEA),
    track = Color(0xFF334058),
    accent = Color(0xFF5B9DFF),
    onAccent = Color(0xFF07101F),
    accentSoft = Color(0xFF1A2A45),
    win = Color(0xFF34D399),
    winSoft = Color(0xFF183235),
    loss = Color(0xFFF87171),
    lossSoft = Color(0xFF36232F),
    live = Color(0xFFDC2626),
)

val LightPalette = Palette(
    dark = false,
    bg = Color(0xFFF4F6FA),
    card = Color(0xFFFFFFFF),
    raised = Color(0xFFEDF1F7),
    line = Color(0xFFDDE3EC),
    edge = Color(0xFF8592A6),
    text = Color(0xFF0F172A),
    muted = Color(0xFF526077),
    meter = Color(0xFF33415C),
    track = Color(0xFFD5DCE8),
    accent = Color(0xFF1D4ED8),
    onAccent = Color(0xFFFFFFFF),
    accentSoft = Color(0xFFE8EFFD),
    win = Color(0xFF047857),
    winSoft = Color(0xFFE3F4EE),
    loss = Color(0xFFC81E1E),
    lossSoft = Color(0xFFFCE9E9),
    live = Color(0xFFDC2626),
)

val LocalPalette = staticCompositionLocalOf { DarkPalette }

val pal: Palette
    @Composable @ReadOnlyComposable get() = LocalPalette.current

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
    labelSmall = style(12, FontWeight.Medium, 0.5),
)

@Composable
fun MatchdayTheme(dark: Boolean = true, content: @Composable () -> Unit) {
    val p = if (dark) DarkPalette else LightPalette
    val scheme = if (dark) {
        darkColorScheme(
            primary = p.accent, onPrimary = p.onAccent, background = p.bg, onBackground = p.text,
            surface = p.card, onSurface = p.text, surfaceVariant = p.raised, onSurfaceVariant = p.muted,
            surfaceContainerHigh = p.raised, outline = p.line, error = p.loss,
        )
    } else {
        lightColorScheme(
            primary = p.accent, onPrimary = p.onAccent, background = p.bg, onBackground = p.text,
            surface = p.card, onSurface = p.text, surfaceVariant = p.raised, onSurfaceVariant = p.muted,
            surfaceContainerHigh = p.card, outline = p.line, error = p.loss,
        )
    }
    MaterialTheme(colorScheme = scheme, typography = Type) {
        CompositionLocalProvider(LocalPalette provides p, LocalContentColor provides p.text, content = content)
    }
}
