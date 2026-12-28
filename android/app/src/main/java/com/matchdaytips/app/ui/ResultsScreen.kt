package com.matchdaytips.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.outlined.RemoveCircleOutline
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.matchdaytips.app.data.Day
import com.matchdaytips.app.data.Leg
import com.matchdaytips.app.data.Record
import com.matchdaytips.app.data.Slip

private val SLIPS = listOf("banker" to "Banker", "safe" to "Safe", "double" to "2 Odds", "multi" to "Multi")

fun LazyListScope.resultsContent(
    record: Record?,
    recent: List<Day>,
    dark: Boolean,
    onDark: (Boolean) -> Unit,
    expandAll: Boolean = false,
) {
    item(key = "header") {
        PageHeader("Results", "How our picks did over the last ${record?.days ?: 30} days", dark, onDark)
    }
    item(key = "record") { RecordCard(record) }
    item(key = "recent") {
        Column(Modifier.padding(top = 8.dp)) {
            SectionLabel("Recent days", dot = true)
            if (recent.isNotEmpty()) {
                Spacer(Modifier.height(2.dp))
                Text("Tap a slip to see how its games ended", color = pal.muted, fontSize = 12.5.sp)
            }
        }
    }
    if (recent.isEmpty()) {
        item { EmptyState("No results yet", "Results appear here the morning after the first slips are played.") }
    } else {
        items(recent, key = { it.date }) { DayCard(it, expandAll) }
    }
}

@Composable
private fun RecordCard(record: Record?) {
    AppCard(Modifier.fillMaxWidth(), padding = PaddingValues(horizontal = 14.dp, vertical = 16.dp)) {
        SectionLabel("Overview • last ${record?.days ?: 30} days")
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth()) {
            SLIPS.forEach { (id, title) ->
                val r = record?.slips?.get(id)
                val played = (r?.won ?: 0) + (r?.lost ?: 0)
                val percent = if (played == 0) null else r!!.won * 100 / played
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Ring(percent, slipColor(id), 58.dp, 5.dp) {
                        Text(percent?.let { "$it%" } ?: "–", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(title, fontWeight = FontWeight.Medium, fontSize = 13.5.sp)
                    Text(if (played == 0) "none yet" else "${r!!.won}/$played won", color = pal.muted, fontSize = 12.sp)
                }
            }
        }
        val legs = (record?.legsWon ?: 0) + (record?.legsLost ?: 0)
        if (legs > 0) {
            Spacer(Modifier.height(16.dp))
            HorizontalDivider(color = pal.line)
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Single picks won", color = pal.muted, fontSize = 13.sp, modifier = Modifier.weight(1f))
                Text("${record!!.legsWon}/$legs • ${record.legsWon * 100 / legs}%", fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp)
            }
            Spacer(Modifier.height(8.dp))
            Bar(record!!.legsWon / legs.toFloat(), Brush.horizontalGradient(listOf(Color(0xFF3B82F6), Color(0xFF10B981))))
        }
    }
}

@Composable
private fun DayCard(day: Day, expandAll: Boolean) {
    val slips = day.slips.filter { it.legs.isNotEmpty() }
    AppCard(Modifier.fillMaxWidth(), padding = PaddingValues(top = 14.dp, bottom = 8.dp)) {
        Text(shortDate(day.date), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(horizontal = 16.dp))
        if (slips.isEmpty()) {
            Text("No slips this day", color = pal.muted, fontSize = 13.sp, modifier = Modifier.padding(start = 16.dp, top = 4.dp, bottom = 6.dp))
        }
        slips.forEachIndexed { i, slip ->
            if (i > 0) HorizontalDivider(color = pal.line, modifier = Modifier.padding(horizontal = 16.dp))
            SlipResult(day.date, slip, expandAll)
        }
    }
}

/** One slip of a past day. Tap to see how each of its games ended. */
@Composable
private fun SlipResult(date: String, slip: Slip, initiallyOpen: Boolean) {
    var open by rememberSaveable(date, slip.id) { mutableStateOf(initiallyOpen) }
    val won = slip.legs.count { it.result == "won" }
    Column {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(onClickLabel = if (open) "Hide games" else "Show games") { open = !open }
                .padding(horizontal = 16.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(10.dp).background(slipColor(slip.id), CircleShape))
            Spacer(Modifier.width(9.dp))
            Column(Modifier.weight(1f)) {
                Text(slip.title, fontSize = 14.5.sp, lineHeight = 19.sp, fontWeight = FontWeight.Medium)
                Text("$won of ${slip.legs.size} won • odds ${odds(slip.totalOdds)}", color = pal.muted, fontSize = 12.5.sp, lineHeight = 17.sp)
            }
            Spacer(Modifier.width(8.dp))
            ResultChip(slip.status)
            Icon(
                if (open) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                contentDescription = null, tint = pal.muted, modifier = Modifier.padding(start = 6.dp).size(22.dp),
            )
        }
        AnimatedVisibility(visible = open, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
            Column(Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp)) {
                slip.legs.forEachIndexed { i, leg ->
                    if (i > 0) Spacer(Modifier.height(8.dp))
                    GameResult(leg)
                }
            }
        }
    }
}

@Composable
private fun GameResult(leg: Leg) {
    val (icon, color, outcome) = when (leg.result) {
        "won" -> Triple(Icons.Filled.CheckCircle, pal.win, "Won")
        "lost" -> Triple(Icons.Filled.Cancel, pal.loss, "Lost")
        "void" -> Triple(Icons.Outlined.RemoveCircleOutline, pal.muted, "Void")
        else -> Triple(Icons.Filled.Schedule, pal.muted, "Pending")
    }
    val decided = leg.result == "won" || leg.result == "lost"
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(if (decided) pal.tint(color, if (pal.dark) 0.2f else 0.11f) else pal.inner)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = outcome, tint = color, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(9.dp))
        Column(Modifier.weight(1f)) {
            Text("${leg.home} vs ${leg.away}", fontSize = 13.5.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium)
            Text(
                "${leg.label} • ${if (leg.approxOdds) "~" else ""}${odds(leg.odds)}",
                color = if (pal.dark) Color(0xFFB6C2D4) else Color(0xFF475569), fontSize = 12.sp, lineHeight = 17.sp,
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(horizontalAlignment = Alignment.End) {
            leg.score?.let { Text(it.replace("-", "–"), fontSize = 14.5.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold) }
            Text(
                outcome, fontSize = 12.sp, lineHeight = 17.sp,
                color = if (!decided) pal.muted else if (pal.dark) (if (leg.result == "won") Color(0xFF34D399) else Color(0xFFF87171)) else color,
            )
        }
    }
}
