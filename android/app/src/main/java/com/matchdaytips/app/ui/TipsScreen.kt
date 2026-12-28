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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import java.time.Instant

private val SLIP_ORDER = listOf("safe", "double", "multi")

/** List keys below the slip's header start with this; the slip bar shows while they are at the top. */
const val SLIP_BODY = "slip-body-"

fun LazyListScope.tipsContent(
    tips: Tips,
    selected: String,
    onSelect: (String) -> Unit,
    now: Instant,
    expandAll: Boolean = false,
) {
    item(key = "hero") { Hero(tips) }
    tips.slips.firstOrNull { it.id == "banker" }?.let { banker ->
        item(key = "banker") { BankerCard(banker, selected == "banker") { onSelect("banker") } }
    }
    item(key = "selector") { SlipSelector(tips.slips, selected, onSelect) }
    val slip = tips.slips.firstOrNull { it.id == selected }
    if (slip == null || slip.legs.isEmpty()) {
        item(key = "no-slip") {
            EmptyState("No slip here today", "Not enough games fit this slip's odds safely. Check the other slips.")
        }
        return
    }
    item(key = "slip-header") { SlipHeader(slip) }
    itemsIndexed(slip.legs, key = { i, _ -> "$SLIP_BODY${tips.date}-${slip.id}-$i" }) { _, leg ->
        LegCard(leg, slipColor(slip.id), now, expandAll)
    }
    item(key = "${SLIP_BODY}copy") { CopySlip(slip, tips.date) }
}

@Composable
private fun Hero(tips: Tips) {
    AppCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Pill("TODAY'S AI PICKS", if (pal.dark) Color(0xFFB6C2D4) else Color(0xFF475569), fill = pal.inner)
            Spacer(Modifier.weight(1f))
            if (tips.aiReviewed) {
                Pill("AI Reviewed", pal.cyanText, icon = Icons.Filled.AutoAwesome, border = pal.cyan.copy(alpha = 0.55f))
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(longDate(tips.date).ifBlank { "Today" }, fontSize = 24.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp)
        Spacer(Modifier.height(4.dp))
        Text("${tips.fixturesScanned} fixtures checked for team news, form and odds", color = pal.muted, fontSize = 13.sp, lineHeight = 18.sp)
    }
}

/** The day's single safest pick. Dark in both themes, so its text is always light. */
@Composable
private fun BankerCard(slip: Slip, selected: Boolean, onSelect: () -> Unit) {
    val leg = slip.legs.firstOrNull()
    val ring = Color(0xFF00D2FF)
    AppCard(
        Modifier.fillMaxWidth(),
        background = Brush.linearGradient(
            if (pal.dark) listOf(Color(0xFF1C2A3E), Color(0xFF17213A)) else listOf(Color(0xFF231F4F), Color(0xFF1E3163)),
        ),
        border = ring.copy(alpha = if (selected) 1f else if (pal.dark) 0.45f else 0f),
        borderWidth = if (selected) 1.5.dp else 1.dp,
        glow = if (pal.dark) ring else Color(0xFF1E3163),
        padding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
        onClick = onSelect,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(38.dp).clip(RoundedCornerShape(10.dp)).background(
                    Brush.linearGradient(
                        if (pal.dark) listOf(Color(0xFF3B6FE0), Color(0xFF8B5CF6)) else listOf(Color(0xFFF7B955), Color(0xFFE08A1E)),
                    ),
                ),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Rounded.Star, null, tint = Color.White, modifier = Modifier.size(24.dp)) }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(slip.title, color = Color(0xFFB79CFF), fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
                Text(
                    leg?.label ?: "No banker today", color = Color.White, fontSize = 14.5.sp, lineHeight = 19.sp,
                    fontWeight = FontWeight.SemiBold, maxLines = 3, overflow = TextOverflow.Ellipsis,
                )
                leg?.let {
                    Text("${it.home} vs ${it.away}", color = Color(0xFF9FB0C8), fontSize = 12.sp, lineHeight = 16.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
            leg?.let {
                Spacer(Modifier.width(8.dp))
                Text((if (it.approxOdds) "~" else "") + odds(it.odds), color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.width(10.dp))
                Ring(it.confidence, ring, 54.dp, 5.dp, track = Color(0xFF33476A)) {
                    Text("${it.confidence}%", color = ring, fontSize = 13.sp, lineHeight = 15.sp, fontWeight = FontWeight.SemiBold)
                    Text("chance", color = Color(0xFF9FD8EA), fontSize = 9.sp, lineHeight = 10.sp)
                }
            }
        }
    }
}

@Composable
private fun SlipSelector(slips: List<Slip>, selected: String, onSelect: (String) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        SLIP_ORDER.forEach { id ->
            val slip = slips.firstOrNull { it.id == id }
            val color = slipColor(id)
            val on = id == selected
            val games = slip?.legs?.size ?: 0
            AppCard(
                Modifier.weight(1f),
                radius = 10.dp,
                border = if (on) color else pal.line,
                borderWidth = if (on) 1.5.dp else 1.dp,
                background = if (on) Brush.verticalGradient(listOf(pal.tint(color, 0.1f), pal.tint(color, 0.2f)))
                else Brush.verticalGradient(listOf(pal.cardTop, pal.cardBottom)),
                glow = if (on && pal.dark) color else null,
                padding = PaddingValues(12.dp),
                onClick = { onSelect(id) },
            ) {
                Text(slip?.title ?: defaultTitle(id), fontSize = 12.5.sp, fontWeight = FontWeight.Medium, color = if (on) color else pal.text, maxLines = 1)
                Text(slip?.totalOdds?.let { odds(it) } ?: "-", fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold, color = if (on) color else pal.text)
                Text(if (games == 0) "none today" else "$games game" + if (games == 1) "" else "s", fontSize = 12.sp, color = pal.muted, maxLines = 1)
            }
        }
    }
}

private fun defaultTitle(id: String) = when (id) {
    "safe" -> "Safe Picks"; "double" -> "2 Odds"; else -> "Multibet"
}

@Composable
private fun SlipHeader(slip: Slip) {
    val color = slipColor(slip.id)
    AppCard(
        Modifier.fillMaxWidth(),
        background = if (pal.dark) Brush.linearGradient(listOf(pal.tint(color, 0.2f), pal.cardBottom)) else Brush.verticalGradient(listOf(pal.cardTop, pal.cardBottom)),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(slip.title, style = MaterialTheme.typography.titleLarge)
                Text(slip.subtitle.replace(" · ", " • "), color = pal.muted, fontSize = 12.5.sp, lineHeight = 18.sp)
                Spacer(Modifier.height(10.dp))
                Text("TOTAL ODDS", color = pal.muted, fontSize = 12.sp)
                Text(odds(slip.totalOdds), fontSize = 25.sp, lineHeight = 30.sp, fontWeight = FontWeight.SemiBold, color = color)
            }
            slip.winChance?.let {
                Ring(it, color, 80.dp, 7.dp) {
                    Text("$it%", fontSize = 20.sp, lineHeight = 23.sp, fontWeight = FontWeight.SemiBold, color = color)
                    Text("to win", fontSize = 12.sp, lineHeight = 14.sp)
                }
            }
        }
    }
}

/** Slim bar that stays at the top while the slip's games are being scrolled. */
@Composable
fun SlipBar(slip: Slip) {
    val games = slip.legs.size
    Column(Modifier.fillMaxWidth().background(if (pal.dark) Color(0xFF1B2737) else pal.nav)) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "${slip.title} • $games game" + if (games == 1) "" else "s",
                style = MaterialTheme.typography.titleLarge, fontSize = 17.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Text("Total Odds", color = pal.muted, fontSize = 13.5.sp)
            Spacer(Modifier.width(6.dp))
            Text(odds(slip.totalOdds), color = slipColor(slip.id), fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
        }
        HorizontalDivider(color = pal.line)
    }
}

@Composable
private fun LegCard(leg: Leg, accent: Color, now: Instant, initiallyOpen: Boolean) {
    var open by rememberSaveable { mutableStateOf(initiallyOpen) }
    AppCard(Modifier.fillMaxWidth(), padding = PaddingValues(start = 14.dp, end = 8.dp, top = 12.dp, bottom = 8.dp)) {
        Row(Modifier.padding(end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(leagueName(leg.league), color = pal.muted, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            Spacer(Modifier.width(8.dp))
            if (leg.result != "pending") ResultChip(leg.result)
            else Text(
                when (phase(leg.kickoff, now)) {
                    Phase.UPCOMING -> kickoffText(leg.kickoff, now)
                    Phase.LIVE -> "Started"
                    Phase.FINISHED -> "Finished"
                },
                fontSize = 12.5.sp, fontWeight = FontWeight.Medium,
            )
        }
        Spacer(Modifier.height(10.dp))
        TeamLine(leg.home)
        Spacer(Modifier.height(7.dp))
        TeamLine(leg.away)
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { Pill(leg.label, accent) }
            Spacer(Modifier.width(8.dp))
            Text((if (leg.approxOdds) "~" else "") + odds(leg.odds), fontSize = 17.sp, fontWeight = FontWeight.Medium, color = pal.gold)
            Box(
                Modifier.size(40.dp).clip(CircleShape).clickable { open = !open },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (open) Icons.Rounded.KeyboardArrowUp else Icons.Outlined.Info,
                    contentDescription = if (open) "Hide details" else "Why this pick?",
                    tint = if (open) accent else pal.muted, modifier = Modifier.size(20.dp),
                )
            }
        }
        AnimatedVisibility(visible = open, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
            Column(Modifier.padding(top = 4.dp, end = 6.dp, bottom = 6.dp)) {
                HorizontalDivider(color = pal.line)
                Spacer(Modifier.height(10.dp))
                SectionLabel("Why this pick")
                Spacer(Modifier.height(4.dp))
                Text(leg.reason, fontSize = 13.5.sp, lineHeight = 19.sp)
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Confidence", color = pal.muted, fontSize = 12.sp)
                    Spacer(Modifier.width(10.dp))
                    Bar(leg.confidence / 100f, Brush.horizontalGradient(listOf(accent, accent)), 6.dp, Modifier.weight(1f))
                    Spacer(Modifier.width(10.dp))
                    Text("${leg.confidence}%", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun TeamLine(name: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        TeamBadge(name)
        Spacer(Modifier.width(9.dp))
        Text(name, fontSize = 14.5.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun CopySlip(slip: Slip, date: String) {
    val context = LocalContext.current
    Column {
        if (slip.legs.any { it.approxOdds }) {
            Text("~ estimated from bookmaker odds; prices may differ slightly.", color = pal.muted, fontSize = 12.sp, lineHeight = 16.sp)
            Spacer(Modifier.height(14.dp))
        }
        FilledAction(
            "Copy Slip", Icons.Outlined.ContentCopy,
            Brush.horizontalGradient(if (pal.dark) listOf(Color(0xFF00CAF6), Color(0xFF2563EB)) else listOf(Color(0xFF2353DC), Color(0xFF1D4ED8))),
            Modifier.fillMaxWidth(),
        ) { copySlip(context, slip, date) }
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
