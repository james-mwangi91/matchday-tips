package com.matchdaytips.app.ui

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.RemoveCircleOutline
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs

private val BadgePalette = listOf(
    Color(0xFF6D3FC4), Color(0xFF2563EB), Color(0xFFB4232F), Color(0xFFA67C37),
    Color(0xFF0F8A80), Color(0xFFC2560C), Color(0xFF1D6FA5), Color(0xFF9D2B5B),
)

private val Filler = setOf("fc", "afc", "cf", "sc", "ac", "as", "cd", "ss", "sv", "vfb", "vfl", "rc", "1.", "club", "de", "and")

private fun coreWords(name: String): List<String> {
    val words = name.split(" ", "-").filter { it.isNotBlank() }
    return words.filter { it.lowercase() !in Filler }.ifEmpty { words }
}

/** "West Bromwich Albion" -> "WB". */
fun initials(name: String): String {
    val core = coreWords(name)
    return when {
        core.size >= 2 -> "${core[0].first()}${core[1].first()}"
        core.isNotEmpty() -> core[0].take(2)
        else -> "?"
    }.uppercase()
}

/** First words shared by several clubs, so their code needs the second word too. */
private val SharedFirst = setOf("manchester", "real", "west", "atletico", "atlético", "sporting", "borussia")

/** "Leeds United" -> "LEE", "Manchester City" -> "MCI". */
fun shortCode(name: String): String {
    val core = coreWords(name)
    return when {
        core.size >= 2 && core[0].lowercase() in SharedFirst -> core[0].take(1) + core[1].take(2)
        core.isNotEmpty() -> core[0].take(3)
        else -> "?"
    }.uppercase()
}

// ---- Cards and badges ----

@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    radius: Dp = 14.dp,
    border: Color = pal.line,
    borderWidth: Dp = 1.dp,
    background: Brush = Brush.verticalGradient(listOf(pal.cardTop, pal.cardBottom)),
    glow: Color? = null,
    padding: PaddingValues = PaddingValues(16.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(radius)
    val shadow = when {
        glow != null -> Modifier.shadow(10.dp, shape, ambientColor = glow, spotColor = glow)
        !pal.dark -> Modifier.shadow(3.dp, shape, ambientColor = Color(0xFF334155), spotColor = Color(0xFF94A3B8))
        else -> Modifier
    }
    Column(
        modifier
            .then(shadow)
            .clip(shape)
            .background(background)
            .border(borderWidth, border, shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(padding),
        content = content,
    )
}

/** Coloured circle with a team's initials, standing in for a crest. */
@Composable
fun TeamBadge(name: String, size: Dp = 24.dp) {
    val color = BadgePalette[abs(name.hashCode()) % BadgePalette.size]
    Box(
        Modifier.size(size).background(color, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(initials(name), color = Color.White, fontSize = (size.value * 0.4f).sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun Pill(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
    border: Color = Color.Transparent,
    icon: ImageVector? = null,
    fill: Color = color.copy(alpha = if (pal.dark) 0.18f else 0.14f),
) {
    Row(
        modifier
            .background(fill, RoundedCornerShape(50))
            .border(1.dp, border, RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        icon?.let {
            Icon(it, null, tint = color, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(4.dp))
        }
        Text(text, color = color, fontSize = 12.sp, lineHeight = 15.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun ResultChip(result: String) {
    when (result) {
        "won" -> Pill("Won", if (pal.dark) Color(0xFF34D399) else pal.win, icon = Icons.Rounded.Check)
        "lost" -> Pill("Lost", if (pal.dark) Color(0xFFF87171) else pal.loss, icon = Icons.Rounded.Close)
        "void" -> Pill("Void", pal.muted, icon = Icons.Outlined.RemoveCircleOutline)
        "pending" -> Pill("Pending", pal.muted, icon = Icons.Outlined.Schedule)
    }
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier, dot: Boolean = false) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Text(text.uppercase(), style = MaterialTheme.typography.labelSmall, color = if (pal.dark) Color(0xFFCBD5E1) else Color(0xFF334155))
        if (dot) {
            Spacer(Modifier.width(7.dp))
            Box(Modifier.size(6.dp).background(pal.cyan, CircleShape))
        }
    }
}

// ---- Rings and bars ----

/** Progress ring. A null [percent] draws an empty dashed circle. */
@Composable
fun Ring(
    percent: Int?,
    color: Color,
    size: Dp,
    stroke: Dp,
    track: Color = color.copy(alpha = if (pal.dark) 0.22f else 0.2f),
    content: @Composable ColumnScope.() -> Unit,
) {
    val dash = pal.muted.copy(alpha = 0.55f)
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val w = stroke.toPx()
            val box = Size(this.size.width - w, this.size.height - w)
            val at = Offset(w / 2, w / 2)
            if (percent == null) {
                drawArc(
                    dash, 0f, 360f, false, at, box,
                    style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 3.dp.toPx()))),
                )
            } else {
                drawArc(track, 0f, 360f, false, at, box, style = Stroke(w))
                if (percent > 0) {
                    drawArc(color, -90f, 3.6f * percent.coerceAtMost(100), false, at, box, style = Stroke(w, cap = StrokeCap.Butt))
                }
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, content = content)
    }
}

@Composable
fun Bar(fraction: Float, brush: Brush, height: Dp = 8.dp, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(height).clip(CircleShape).background(pal.inner)) {
        Box(Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).height(height).clip(CircleShape).background(brush))
    }
}

// ---- Buttons ----

@Composable
fun FilledAction(text: String, icon: ImageVector, brush: Brush, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Row(
        modifier
            .height(44.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(brush)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Text(text, color = Color.White, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
fun OutlineAction(
    text: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    accent: Color? = null,
    compact: Boolean = false,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(8.dp)
    Row(
        modifier
            .height(if (compact) 34.dp else 42.dp)
            .clip(shape)
            .background(accent?.copy(alpha = if (pal.dark) 0.14f else 0.06f) ?: if (pal.dark) pal.inner.copy(alpha = 0.6f) else pal.cardTop)
            .border(1.dp, accent?.copy(alpha = 0.75f) ?: if (pal.dark) Color(0xFF3B475E) else Color(0xFFCBD5E1), shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = if (compact) 10.dp else 6.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = accent ?: pal.text, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(5.dp))
        Text(text, color = accent ?: pal.text, fontSize = if (compact) 12.5.sp else 12.sp, lineHeight = 15.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center)
    }
}

/** Sun / moon switch between the light and dark themes. */
@Composable
fun ThemeToggle(dark: Boolean, onChange: (Boolean) -> Unit) {
    val x by animateDpAsState(if (dark) 31.dp else 3.dp, label = "theme")
    Box(
        Modifier
            .size(width = 62.dp, height = 34.dp)
            .clip(CircleShape)
            .background(pal.inner)
            .border(1.dp, pal.line, CircleShape)
            .clickable(role = Role.Switch) { onChange(!dark) }
            .semantics { contentDescription = if (dark) "Switch to light mode" else "Switch to dark mode" },
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(Modifier.offset(x = x).size(28.dp).background(if (dark) Color(0xFF0F172A) else Color.White, CircleShape))
        Row(Modifier.padding(horizontal = 3.dp)) {
            Box(Modifier.size(28.dp), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.LightMode, null, tint = if (dark) pal.muted else Color(0xFFF59E0B), modifier = Modifier.size(17.dp))
            }
            Box(Modifier.size(28.dp), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.DarkMode, null, tint = if (dark) Color.White else pal.muted, modifier = Modifier.size(17.dp))
            }
        }
    }
}

/** Page title with the theme switch beside it. */
@Composable
fun PageHeader(title: String, subtitle: String, dark: Boolean, onDark: (Boolean) -> Unit) {
    Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.headlineMedium)
            Text(subtitle, color = pal.muted, fontSize = 13.sp)
        }
        Spacer(Modifier.width(12.dp))
        ThemeToggle(dark, onDark)
    }
}

@Composable
fun EmptyState(title: String, body: String) {
    Column(
        Modifier.fillMaxWidth().padding(vertical = 40.dp, horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Text(body, color = pal.muted, textAlign = TextAlign.Center, fontSize = 13.sp, lineHeight = 18.sp)
    }
}

@Composable
fun Disclaimer() {
    Text(
        "Tips are predictions, not guarantees. 18+ only. Bet only what you can afford to lose.",
        color = pal.muted, fontSize = 11.5.sp, lineHeight = 16.sp, textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp, horizontal = 12.dp),
    )
}
