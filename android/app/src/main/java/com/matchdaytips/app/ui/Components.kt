package com.matchdaytips.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.outlined.RemoveCircleOutline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs

private val BadgePalette = listOf(
    Color(0xFF2E7D5B), Color(0xFF2B5DA8), Color(0xFF8E3B46), Color(0xFF7A5A1E),
    Color(0xFF5B3F8F), Color(0xFF1F7A84), Color(0xFF9A4A1F), Color(0xFF3C6E2F),
)

private val Filler = setOf("fc", "afc", "cf", "sc", "ac", "as", "cd", "ss", "sv", "vfb", "vfl", "rc", "1.", "real", "club", "de")

fun initials(name: String): String {
    val words = name.split(" ", "-").filter { it.isNotBlank() }
    val core = words.filter { it.lowercase() !in Filler }.ifEmpty { words }
    return when {
        core.size >= 2 -> "${core[0].first()}${core[1].first()}"
        core.isNotEmpty() -> core[0].take(2)
        else -> "?"
    }.uppercase()
}

/** Coloured circle with a team's initials, standing in for a crest. */
@Composable
fun TeamBadge(name: String, size: Dp = 28.dp) {
    val color = BadgePalette[abs(name.hashCode()) % BadgePalette.size]
    Box(
        Modifier
            .size(size)
            .background(color, CircleShape)
            .border(1.dp, Color.White.copy(alpha = 0.15f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(initials(name), color = Color.White, fontSize = (size.value * 0.38f).sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun Pill(text: String, color: Color, modifier: Modifier = Modifier, filled: Boolean = false) {
    Text(
        text,
        color = if (filled) Color(0xFF07110C) else color,
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        modifier = modifier
            .background(if (filled) color else color.copy(alpha = 0.14f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

@Composable
fun WinRing(percent: Int, color: Color, size: Dp = 76.dp) {
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(
            progress = { percent.coerceIn(0, 100) / 100f },
            modifier = Modifier.size(size),
            color = color,
            trackColor = color.copy(alpha = 0.15f),
            strokeWidth = 6.dp,
            strokeCap = StrokeCap.Round,
        )
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("$percent%", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = TextHi)
            Text("to win", fontSize = 10.sp, color = Muted)
        }
    }
}

/** Torn-ticket line: dashed rule with notches cut into both edges. */
@Composable
fun Perforation(notch: Color = Bg) {
    Canvas(Modifier.fillMaxWidth().height(20.dp)) {
        val r = size.height / 2
        drawLine(
            color = Line,
            start = Offset(r + 6, r),
            end = Offset(size.width - r - 6, r),
            strokeWidth = 2f,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f)),
        )
        drawCircle(notch, radius = r, center = Offset(0f, r))
        drawCircle(notch, radius = r, center = Offset(size.width, r))
    }
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(text.uppercase(), style = MaterialTheme.typography.labelSmall, color = Muted, modifier = modifier)
}

@Composable
fun StatusChip(icon: ImageVector, color: Color, text: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .background(color.copy(alpha = 0.14f), RoundedCornerShape(50))
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(13.dp))
        Spacer4()
        Text(text, color = color, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun ResultChip(result: String, score: String? = null) {
    when (result) {
        "won" -> StatusChip(Icons.Filled.CheckCircle, Win, listOfNotNull(score, "Won").joinToString(" · "))
        "lost" -> StatusChip(Icons.Filled.Cancel, Loss, listOfNotNull(score, "Lost").joinToString(" · "))
        "void" -> StatusChip(Icons.Outlined.RemoveCircleOutline, Muted, "Void")
        "pending" -> StatusChip(Icons.Filled.Schedule, Muted, "Pending")
    }
}

@Composable
private fun Spacer4() = androidx.compose.foundation.layout.Spacer(Modifier.width(4.dp))

@Composable
fun EmptyState(title: String, body: String) {
    Column(
        Modifier.fillMaxWidth().padding(vertical = 48.dp, horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Text(body, color = Muted, textAlign = TextAlign.Center, fontSize = 14.sp)
    }
}

@Composable
fun Disclaimer() {
    Text(
        "Tips are predictions, not guarantees. 18+ only. Bet only what you can afford to lose.",
        color = Muted, fontSize = 11.sp, textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp, horizontal = 24.dp),
    )
}
