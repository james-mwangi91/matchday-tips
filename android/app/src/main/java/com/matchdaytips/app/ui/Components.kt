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
import androidx.compose.material3.LocalTextStyle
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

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
    radius: Dp = 16.dp,
    border: Color = pal.line,
    borderWidth: Dp = 1.dp,
    background: Color = pal.card,
    padding: PaddingValues = PaddingValues(16.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(radius)
    Column(
        modifier
            .then(if (pal.dark) Modifier else Modifier.shadow(2.dp, shape, ambientColor = Color(0xFF334155), spotColor = Color(0xFF94A3B8)))
            .clip(shape)
            .background(background)
            .border(borderWidth, border, shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(padding),
        content = content,
    )
}

/** Neutral circle with a team's initials, standing in for a crest. */
@Composable
fun TeamBadge(name: String, size: Dp = 24.dp) {
    Box(
        Modifier.size(size).background(pal.raised, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(initials(name), color = pal.muted, fontSize = (size.value * 0.4f).sp, fontWeight = FontWeight.SemiBold)
    }
}

/** A team's badge and name on one line. */
@Composable
fun TeamLine(name: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        TeamBadge(name)
        Spacer(Modifier.width(10.dp))
        Text(name, fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Odds, scores and percentages: bold, with digits of equal width so they line up down a list. */
@Composable
fun Figure(text: String, size: Int, modifier: Modifier = Modifier) {
    Text(
        text, modifier,
        fontSize = size.sp, lineHeight = (size * 1.25f).sp, fontWeight = FontWeight.Bold, maxLines = 1,
        style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum", letterSpacing = if (size >= 24) (-0.5).sp else 0.sp),
    )
}

@Composable
fun Pill(
    text: String,
    icon: ImageVector,
    color: Color = pal.text,
    fill: Color = pal.raised,
    iconTint: Color = color,
) {
    Row(
        Modifier.background(fill, CircleShape).padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = iconTint, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(4.dp))
        Text(text, color = color, fontSize = 12.sp, lineHeight = 15.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun ResultChip(result: String) {
    when (result) {
        "won" -> Pill("Won", Icons.Rounded.Check, pal.win, pal.winSoft)
        "lost" -> Pill("Lost", Icons.Rounded.Close, pal.loss, pal.lossSoft)
        "void" -> Pill("Void", Icons.Outlined.RemoveCircleOutline, pal.muted)
        "pending" -> Pill("Pending", Icons.Outlined.Schedule, pal.muted)
    }
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(text.uppercase(), modifier, style = MaterialTheme.typography.labelSmall, color = pal.muted)
}

// ---- Rings and bars ----

/** Progress ring. A null [percent] draws an empty dashed circle. */
@Composable
fun Ring(percent: Int?, size: Dp, stroke: Dp, content: @Composable ColumnScope.() -> Unit) {
    val meter = pal.meter
    val track = pal.track
    val dash = pal.edge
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
                    drawArc(meter, -90f, 3.6f * percent.coerceAtMost(100), false, at, box, style = Stroke(w, cap = StrokeCap.Butt))
                }
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, content = content)
    }
}

@Composable
fun Bar(fraction: Float, height: Dp = 8.dp, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(height).clip(CircleShape).background(pal.track)) {
        Box(Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).height(height).clip(CircleShape).background(pal.meter))
    }
}

// ---- Buttons ----

/** The main action of a card or screen. */
@Composable
fun FilledAction(text: String, icon: ImageVector, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Row(
        modifier
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(pal.accent)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = pal.onAccent, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Text(text, color = pal.onAccent, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

/** A second action. [accent] marks the leading one of a pair, or one that is switched on. */
@Composable
fun OutlineAction(
    text: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    accent: Boolean = false,
    compact: Boolean = false,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(10.dp)
    val color = if (accent) pal.accent else pal.text
    Row(
        modifier
            .height(if (compact) 36.dp else 44.dp)
            .clip(shape)
            .border(1.dp, if (accent) pal.accent else pal.edge, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = if (compact) 10.dp else 6.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = color, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(5.dp))
        Text(text, color = color, fontSize = if (compact) 12.5.sp else 12.sp, lineHeight = 15.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center)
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
            .background(pal.raised)
            .border(1.dp, pal.line, CircleShape)
            .clickable(role = Role.Switch) { onChange(!dark) }
            .semantics { contentDescription = if (dark) "Switch to light mode" else "Switch to dark mode" },
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(Modifier.offset(x = x).size(28.dp).background(if (dark) pal.bg else pal.card, CircleShape))
        Row(Modifier.padding(horizontal = 3.dp)) {
            Box(Modifier.size(28.dp), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.LightMode, null, tint = if (dark) pal.muted else pal.accent, modifier = Modifier.size(17.dp))
            }
            Box(Modifier.size(28.dp), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.DarkMode, null, tint = if (dark) pal.accent else pal.muted, modifier = Modifier.size(17.dp))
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
