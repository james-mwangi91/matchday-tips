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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
        LegCard(leg, now, expandAll)
    }
    item(key = "${SLIP_BODY}copy") { CopySlip(slip, tips.date) }
}

@Composable
private fun Hero(tips: Tips) {
    AppCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SectionLabel("Today's AI picks", Modifier.weight(1f))
            if (tips.aiReviewed) Pill("AI Reviewed", Icons.Filled.AutoAwesome, iconTint = pal.muted)
        }
        Spacer(Modifier.height(8.dp))
        Text(longDate(tips.date).ifBlank { "Today" }, fontSize = 24.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp)
        Spacer(Modifier.height(3.dp))
        Text("${tips.fixturesScanned} fixtures checked for team news, form and odds", color = pal.muted, fontSize = 13.sp, lineHeight = 18.sp)
    }
}

/** The day's single safest pick. Dark in both themes, so it always reads from the dark palette. */
@Composable
private fun BankerCard(slip: Slip, selected: Boolean, onSelect: () -> Unit) {
    val leg = slip.legs.firstOrNull()
    val background = if (pal.dark) DarkPalette.raised else DarkPalette.card
    AppCard(
        Modifier.fillMaxWidth(),
        background = background,
        border = if (selected) DarkPalette.accent else if (pal.dark) DarkPalette.track else background,
        borderWidth = if (selected) 1.5.dp else 1.dp,
        padding = PaddingValues(horizontal = 16.dp, vertical = 15.dp),
        onClick = onSelect,
    ) {
        CompositionLocalProvider(LocalPalette provides DarkPalette, LocalContentColor provides DarkPalette.text) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Star, null, tint = pal.accent, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(slip.title, color = pal.muted, fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium)
                    }
                    Spacer(Modifier.height(5.dp))
                    Text(
                        leg?.label ?: "No banker today", fontSize = 17.sp, lineHeight = 22.sp, letterSpacing = (-0.2).sp,
                        fontWeight = FontWeight.Bold, maxLines = 3, overflow = TextOverflow.Ellipsis,
                    )
                    leg?.let {
                        Spacer(Modifier.height(2.dp))
                        Text("${it.home} vs ${it.away}", color = pal.muted, fontSize = 12.5.sp, lineHeight = 17.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
                leg?.let {
                    Spacer(Modifier.width(8.dp))
                    Figure((if (it.approxOdds) "~" else "") + odds(it.odds), 20)
                    Spacer(Modifier.width(10.dp))
                    Ring(it.confidence, 56.dp, 5.dp) {
                        Figure("${it.confidence}%", 13)
                        Text("chance", color = pal.muted, fontSize = 9.5.sp, lineHeight = 11.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun SlipSelector(slips: List<Slip>, selected: String, onSelect: (String) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        SLIP_ORDER.forEach { id ->
            val slip = slips.firstOrNull { it.id == id }
            val on = id == selected
            val games = slip?.legs?.size ?: 0
            AppCard(
                Modifier.weight(1f),
                radius = 14.dp,
                border = if (on) pal.accent else pal.line,
                borderWidth = if (on) 1.5.dp else 1.dp,
                background = if (on) pal.accentSoft else pal.card,
                padding = PaddingValues(12.dp),
                onClick = { onSelect(id) },
            ) {
                Text(
                    slip?.title ?: defaultTitle(id), fontSize = 12.5.sp, lineHeight = 16.sp, maxLines = 1,
                    fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium, color = if (on) pal.accent else pal.muted,
                )
                Figure(slip?.totalOdds?.let { odds(it) } ?: "-", 20)
                Text(
                    if (games == 0) "none today" else "$games game" + if (games == 1) "" else "s",
                    fontSize = 12.sp, lineHeight = 16.sp, color = if (on) pal.text else pal.muted, maxLines = 1,
                )
            }
        }
    }
}

private fun defaultTitle(id: String) = when (id) {
    "safe" -> "Safe Picks"; "double" -> "2 Odds"; else -> "Multibet"
}

@Composable
private fun SlipHeader(slip: Slip) {
    AppCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(slip.title, style = MaterialTheme.typography.titleLarge)
                Text(slip.subtitle.replace(" · ", " • "), color = pal.muted, fontSize = 12.5.sp, lineHeight = 18.sp)
                Spacer(Modifier.height(12.dp))
                SectionLabel("Total odds")
                Figure(odds(slip.totalOdds), 32)
            }
            slip.winChance?.let {
                Ring(it, 80.dp, 7.dp) {
                    Figure("$it%", 20)
                    Text("to win", color = pal.muted, fontSize = 12.sp, lineHeight = 14.sp)
                }
            }
        }
    }
}

/** Slim bar that stays at the top while the slip's games are being scrolled. */
@Composable
fun SlipBar(slip: Slip) {
    val games = slip.legs.size
    Column(Modifier.fillMaxWidth().background(pal.card)) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "${slip.title} • $games game" + if (games == 1) "" else "s",
                style = MaterialTheme.typography.titleLarge, fontSize = 17.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Text("Total Odds", color = pal.muted, fontSize = 13.5.sp)
            Spacer(Modifier.width(6.dp))
            Figure(odds(slip.totalOdds), 20)
        }
        HorizontalDivider(color = pal.line)
    }
}

/** One game of a slip: the match on top, the pick and its price in a strip below. */
@Composable
private fun LegCard(leg: Leg, now: Instant, initiallyOpen: Boolean) {
    var open by rememberSaveable { mutableStateOf(initiallyOpen) }
    AppCard(Modifier.fillMaxWidth(), padding = PaddingValues(0.dp)) {
        Column(Modifier.padding(start = 14.dp, end = 14.dp, top = 13.dp, bottom = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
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
            Spacer(Modifier.height(11.dp))
            TeamLine(leg.home)
            Spacer(Modifier.height(8.dp))
            TeamLine(leg.away)
        }
        HorizontalDivider(color = pal.line)
        Row(Modifier.padding(start = 14.dp, end = 4.dp, top = 3.dp, bottom = 3.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(leg.label, fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Spacer(Modifier.width(8.dp))
            Figure((if (leg.approxOdds) "~" else "") + odds(leg.odds), 18)
            Box(
                Modifier.size(40.dp).clip(CircleShape).clickable { open = !open },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (open) Icons.Rounded.KeyboardArrowUp else Icons.Outlined.Info,
                    contentDescription = if (open) "Hide details" else "Why this pick?",
                    tint = if (open) pal.accent else pal.muted, modifier = Modifier.size(20.dp),
                )
            }
        }
        AnimatedVisibility(visible = open, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
            Column(Modifier.fillMaxWidth().background(pal.raised).padding(horizontal = 14.dp, vertical = 13.dp)) {
                SectionLabel("Why this pick")
                Spacer(Modifier.height(4.dp))
                Text(leg.reason, fontSize = 13.5.sp, lineHeight = 19.sp)
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Confidence", color = pal.muted, fontSize = 12.sp)
                    Spacer(Modifier.width(10.dp))
                    Bar(leg.confidence / 100f, 6.dp, Modifier.weight(1f))
                    Spacer(Modifier.width(10.dp))
                    Text("${leg.confidence}%", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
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
        FilledAction("Copy Slip", Icons.Outlined.ContentCopy, Modifier.fillMaxWidth()) { copySlip(context, slip, date) }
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
