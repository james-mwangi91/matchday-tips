package com.matchdaytips.app.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.matchdaytips.app.data.Leg
import com.matchdaytips.app.data.Slip
import com.matchdaytips.app.data.Tips

private val SLIP_ORDER = listOf("safe", "double", "multi")

fun LazyListScope.tipsContent(
    tips: Tips,
    selected: String,
    onSelect: (String) -> Unit,
    expandAll: Boolean = false,
) {
    item { Hero(tips) }
    tips.slips.firstOrNull { it.id == "banker" }?.let { banker ->
        item { BankerCard(banker, selected == "banker") { onSelect("banker") } }
    }
    item { SlipSelector(tips.slips, selected, onSelect) }
    item {
        val slip = tips.slips.firstOrNull { it.id == selected }
        if (slip == null || slip.legs.isEmpty()) {
            EmptyState(
                "No slip here today",
                "Not enough games fit this slip's odds safely. Check the other slips.",
            )
        } else {
            Ticket(slip, tips.date, expandAll)
        }
    }
}

@Composable
private fun Hero(tips: Tips) {
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF0F3D2A), Color(0xFF0B1F18), Color(0xFF101A2B))))
            .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(24.dp))
            .padding(20.dp),
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SectionLabel("Today's AI picks", Modifier.weight(1f))
                if (tips.aiReviewed) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .background(Brand.copy(alpha = 0.16f), RoundedCornerShape(50))
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Icon(Icons.Filled.AutoAwesome, null, tint = Brand, modifier = Modifier.size(13.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("AI reviewed", color = Brand, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(longDate(tips.date).ifBlank { "Today" }, style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(4.dp))
            Text(
                "${tips.fixturesScanned} fixtures checked for team news, form and odds",
                color = Muted, fontSize = 13.sp,
            )
        }
    }
}

/** The day's single safest pick, above the three slips. Tap to open its ticket. */
@Composable
private fun BankerCard(slip: Slip, selected: Boolean, onSelect: () -> Unit) {
    val color = slipColor("banker")
    val leg = slip.legs.firstOrNull()
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Brush.horizontalGradient(listOf(color.copy(alpha = if (selected) 0.26f else 0.16f), Surface1)))
            .border(if (selected) 1.5.dp else 1.dp, if (selected) color else color.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
            .clickable(onClick = onSelect)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(38.dp).clip(CircleShape).background(color.copy(alpha = 0.2f)),
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Rounded.Star, null, tint = color, modifier = Modifier.size(22.dp)) }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(slip.title, color = color, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Text(
                leg?.label ?: "No banker today",
                fontSize = 16.sp, fontWeight = FontWeight.Bold, lineHeight = 20.sp,
                maxLines = 3, overflow = TextOverflow.Ellipsis,
            )
            leg?.let {
                Text(
                    "${it.home} vs ${it.away}",
                    color = Muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
        }
        leg?.let {
            Spacer(Modifier.width(10.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    (if (it.approxOdds) "~" else "") + odds(it.odds),
                    fontSize = 22.sp, fontWeight = FontWeight.ExtraBold,
                )
                Text("${it.confidence}% chance", color = Muted, fontSize = 11.sp)
            }
        }
    }
}

@Composable
private fun SlipSelector(slips: List<Slip>, selected: String, onSelect: (String) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        SLIP_ORDER.forEach { id ->
            val slip = slips.firstOrNull { it.id == id }
            val color = slipColor(id)
            val isSel = id == selected
            Column(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(18.dp))
                    .background(if (isSel) color.copy(alpha = 0.14f) else Surface1)
                    .border(if (isSel) 1.5.dp else 1.dp, if (isSel) color else Line, RoundedCornerShape(18.dp))
                    .clickable { onSelect(id) }
                    .padding(vertical = 12.dp, horizontal = 10.dp),
            ) {
                Text(
                    slip?.title ?: defaultTitle(id),
                    fontSize = 12.sp, fontWeight = FontWeight.Bold,
                    color = if (isSel) color else Muted, maxLines = 1,
                )
                Text(
                    slip?.totalOdds?.let { odds(it) } ?: "-",
                    fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = TextHi,
                )
                Text(
                    slip?.legs?.size?.let { "$it game" + if (it == 1) "" else "s" } ?: "none today",
                    fontSize = 11.sp, color = Muted,
                )
            }
        }
    }
}

private fun defaultTitle(id: String) = when (id) {
    "safe" -> "Safe Picks"; "double" -> "2 Odds"; else -> "Multibet"
}

@Composable
private fun Ticket(slip: Slip, date: String, expandAll: Boolean) {
    val color = slipColor(slip.id)
    val context = LocalContext.current
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Surface1)
            .border(1.dp, Line, RoundedCornerShape(24.dp)),
    ) {
        // Header
        Row(
            Modifier
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(color.copy(alpha = 0.18f), Color.Transparent)))
                .padding(20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(slip.title, style = MaterialTheme.typography.titleLarge)
                Text(slip.subtitle, color = Muted, fontSize = 13.sp)
                Spacer(Modifier.height(12.dp))
                SectionLabel("Total odds")
                Text(odds(slip.totalOdds), fontSize = 34.sp, fontWeight = FontWeight.ExtraBold, color = color)
            }
            slip.winChance?.let { WinRing(it, color) }
        }
        Perforation()
        // Games
        Column(Modifier.padding(horizontal = 16.dp)) {
            slip.legs.forEachIndexed { i, leg ->
                LegCard(leg, color, initiallyOpen = expandAll)
                if (i < slip.legs.lastIndex) Spacer(Modifier.height(10.dp))
            }
        }
        if (slip.legs.any { it.approxOdds }) {
            Text(
                "~ estimated from this match's bookmaker odds; your bookmaker's price may differ slightly.",
                color = Muted, fontSize = 11.sp, modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp),
            )
        }
        OutlinedButton(
            onClick = { copySlip(context, slip, date) },
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = color),
            border = androidx.compose.foundation.BorderStroke(1.dp, color.copy(alpha = 0.5f)),
        ) {
            Icon(Icons.Outlined.ContentCopy, null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Copy slip", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun LegCard(leg: Leg, accent: Color, initiallyOpen: Boolean) {
    var open by rememberSaveable(leg.home, leg.away, leg.label) { mutableStateOf(initiallyOpen) }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Surface2)
            .padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                leg.league, color = Muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (leg.result != "pending") ResultChip(leg.result, leg.score)
            else Text(
                if (hasStarted(leg.kickoff)) "Started" else kickoffText(leg.kickoff),
                color = TextHi, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
            )
        }
        Spacer(Modifier.height(10.dp))
        TeamLine(leg.home)
        Spacer(Modifier.height(6.dp))
        TeamLine(leg.away)
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Pill(leg.label, accent)
            Spacer(Modifier.weight(1f))
            Text(
                (if (leg.approxOdds) "~" else "") + odds(leg.odds),
                fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = Gold,
            )
            Spacer(Modifier.width(4.dp))
            Box(
                Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(if (open) accent.copy(alpha = 0.18f) else Color.Transparent)
                    .clickable { open = !open },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (open) Icons.Rounded.KeyboardArrowUp else Icons.Outlined.Info,
                    contentDescription = if (open) "Hide details" else "Why this pick?",
                    tint = if (open) accent else Muted,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        AnimatedVisibility(
            visible = open,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            Column(Modifier.padding(top = 12.dp)) {
                SectionLabel("Why this pick")
                Spacer(Modifier.height(4.dp))
                Text(leg.reason, fontSize = 14.sp, color = TextHi.copy(alpha = 0.9f))
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Confidence", color = Muted, fontSize = 12.sp)
                    Spacer(Modifier.width(10.dp))
                    Box(
                        Modifier
                            .weight(1f)
                            .height(6.dp)
                            .clip(CircleShape)
                            .background(accent.copy(alpha = 0.15f)),
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth(leg.confidence.coerceIn(0, 100) / 100f)
                                .height(6.dp)
                                .clip(CircleShape)
                                .background(accent),
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Text("${leg.confidence}%", color = TextHi, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun TeamLine(name: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        TeamBadge(name, 26.dp)
        Spacer(Modifier.width(10.dp))
        Text(name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

private fun copySlip(context: Context, slip: Slip, date: String) {
    val text = buildString {
        appendLine("${slip.title} · $date · total odds ${odds(slip.totalOdds)}")
        slip.legs.forEach { appendLine("• ${it.home} vs ${it.away}: ${it.label} @ ${odds(it.odds)}") }
        append("Matchday Tips")
    }
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText(slip.title, text))
    Toast.makeText(context, "Slip copied", Toast.LENGTH_SHORT).show()
}
