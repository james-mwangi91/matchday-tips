package com.matchdaytips.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.matchdaytips.app.data.Day
import com.matchdaytips.app.data.Leg
import com.matchdaytips.app.data.Record
import com.matchdaytips.app.data.Slip

private val SLIPS = listOf("banker" to "Banker", "safe" to "Safe", "double" to "2 Odds", "multi" to "Multi")

fun LazyListScope.resultsContent(record: Record?, recent: List<Day>, expandAll: Boolean = false) {
    item {
        Column(Modifier.padding(top = 4.dp)) {
            Text("Results", style = MaterialTheme.typography.headlineMedium)
            Text("How our picks did over the last ${record?.days ?: 30} days", color = Muted, fontSize = 13.sp)
        }
    }
    item { RecordCard(record) }
    item {
        Column(Modifier.padding(top = 4.dp)) {
            SectionLabel("Recent days")
            if (recent.isNotEmpty()) Text("Tap a slip to see how its games ended", color = Muted, fontSize = 12.sp)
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
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Surface1)
            .border(1.dp, Line, RoundedCornerShape(24.dp))
            .padding(20.dp),
    ) {
        Row(Modifier.fillMaxWidth()) {
            SLIPS.forEach { (id, title) ->
                val r = record?.slips?.get(id)
                val played = (r?.won ?: 0) + (r?.lost ?: 0)
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    WinRateRing(if (played == 0) null else r!!.won * 100 / played, slipColor(id))
                    Spacer(Modifier.height(8.dp))
                    Text(title, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Text(if (played == 0) "none yet" else "${r!!.won}/$played won", color = Muted, fontSize = 11.sp)
                }
            }
        }
        val legs = (record?.legsWon ?: 0) + (record?.legsLost ?: 0)
        if (legs > 0) {
            Spacer(Modifier.height(16.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(Line))
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Single picks won", color = Muted, fontSize = 13.sp, modifier = Modifier.weight(1f))
                Text(
                    "${record!!.legsWon}/$legs · ${record.legsWon * 100 / legs}%",
                    fontWeight = FontWeight.Bold, fontSize = 14.sp,
                )
            }
        }
    }
}

@Composable
private fun WinRateRing(percent: Int?, color: androidx.compose.ui.graphics.Color) {
    Box(Modifier.size(54.dp), contentAlignment = Alignment.Center) {
        androidx.compose.material3.CircularProgressIndicator(
            progress = { (percent ?: 0) / 100f },
            modifier = Modifier.size(54.dp),
            color = color,
            trackColor = color.copy(alpha = 0.15f),
            strokeWidth = 5.dp,
            strokeCap = androidx.compose.ui.graphics.StrokeCap.Round,
        )
        Text(percent?.let { "$it%" } ?: "–", fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
    }
}

@Composable
private fun DayCard(day: Day, expandAll: Boolean) {
    val slips = day.slips.filter { it.legs.isNotEmpty() }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Surface1)
            .border(1.dp, Line, RoundedCornerShape(20.dp))
            .padding(horizontal = 8.dp, vertical = 14.dp),
    ) {
        Text(
            shortDate(day.date), style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(horizontal = 8.dp),
        )
        if (slips.isEmpty()) {
            Text("No slips this day", color = Muted, fontSize = 13.sp, modifier = Modifier.padding(start = 8.dp, top = 4.dp))
        }
        slips.forEach { SlipResult(day.date, it, expandAll) }
    }
}

/** One slip of a past day. Tap to see how each of its games ended. */
@Composable
private fun SlipResult(date: String, slip: Slip, initiallyOpen: Boolean) {
    var open by rememberSaveable(date, slip.id) { mutableStateOf(initiallyOpen) }
    val won = slip.legs.count { it.result == "won" }
    Column(Modifier.padding(top = 4.dp)) {
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClickLabel = if (open) "Hide games" else "Show games") { open = !open }
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(8.dp).background(slipColor(slip.id), CircleShape))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(slip.title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Text("$won of ${slip.legs.size} won · odds ${odds(slip.totalOdds)}", color = Muted, fontSize = 12.sp)
            }
            Spacer(Modifier.width(8.dp))
            ResultChip(slip.status)
            Icon(
                if (open) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                contentDescription = null, tint = Muted, modifier = Modifier.padding(start = 4.dp).size(22.dp),
            )
        }
        AnimatedVisibility(
            visible = open,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            Column(Modifier.padding(start = 8.dp, end = 8.dp, bottom = 6.dp)) {
                slip.legs.forEach { GameResult(it) }
            }
        }
    }
}

@Composable
private fun GameResult(leg: Leg) {
    val (icon, color) = when (leg.result) {
        "won" -> Icons.Filled.CheckCircle to Win
        "lost" -> Icons.Filled.Cancel to Loss
        "void" -> Icons.Outlined.RemoveCircleOutline to Muted
        else -> Icons.Filled.Schedule to Muted
    }
    val outcome = when (leg.result) {
        "won" -> "Won"
        "lost" -> "Lost"
        "void" -> "Void"
        else -> "Pending"
    }
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = 6.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (leg.result == "lost") Loss.copy(alpha = 0.12f) else Surface2)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = outcome, tint = color, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text("${leg.home} vs ${leg.away}", fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(2.dp))
            Text(
                "${leg.label} · ${if (leg.approxOdds) "~" else ""}${odds(leg.odds)}",
                color = Muted, fontSize = 12.sp, lineHeight = 16.sp,
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(horizontalAlignment = Alignment.End) {
            leg.score?.let { Text(it, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold) }
            Text(outcome, color = color, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
    }
}
