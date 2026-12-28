package com.matchdaytips.app.ui

import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val Bg = Color(0xFF080D0B)
val Surface1 = Color(0xFF111A16)
val Surface2 = Color(0xFF18241F)
val Line = Color(0xFF243630)
val TextHi = Color(0xFFF1F7F3)
val Muted = Color(0xFF8A9E95)

val Brand = Color(0xFF19C37D)
val BankerColor = Color(0xFFB794FF)
val SafeColor = Color(0xFF19C37D)
val DoubleColor = Color(0xFF3BA4FF)
val MultiColor = Color(0xFFF5B941)
val LiveColor = Color(0xFFFF4D5E)
val Gold = Color(0xFFF5B941)
val Win = Color(0xFF19C37D)
val Loss = Color(0xFFFF4D5E)

fun slipColor(id: String) = when (id) {
    "banker" -> BankerColor
    "safe" -> SafeColor
    "double" -> DoubleColor
    "multi" -> MultiColor
    else -> Brand
}

private val Colors = darkColorScheme(
    primary = Brand,
    onPrimary = Color(0xFF00170C),
    secondary = Gold,
    background = Bg,
    onBackground = TextHi,
    surface = Surface1,
    onSurface = TextHi,
    surfaceVariant = Surface2,
    onSurfaceVariant = Muted,
    outline = Line,
    error = Loss,
)

private val Type = Typography(
    headlineMedium = TextStyle(fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.5).sp),
    titleLarge = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Bold),
    titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    labelSmall = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp),
)

@Composable
fun MatchdayTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Colors, typography = Type) {
        // Light text by default everywhere (nothing else sets it outside a Surface).
        CompositionLocalProvider(LocalContentColor provides TextHi, content = content)
    }
}
