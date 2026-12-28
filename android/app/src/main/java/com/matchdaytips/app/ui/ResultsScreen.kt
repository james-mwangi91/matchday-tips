package com.matchdaytips.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.matchdaytips.app.data.Day
import com.matchdaytips.app.data.Record

private val SLIPS = listOf("banker" to "Banker", "safe" to "Safe", "double" to "2 Odds", "multi" to "Multi")

fun LazyListScope.resultsContent(record: Record?, recent: List<Day>) {
    item {
        Column(Modifier.padding(top = 4.dp)) {
            Text("Results", style = MaterialTheme.typography.headlineMedium)
            Text("How our picks did over the last ${record?.days ?: 30} days", color = Muted, fontSize = 13.sp)
        }
    }
    item { RecordCard(record) }
    item { SectionLabel("Recent days", Modifier.padding(top = 4.dp)) }
    if (recent.isEmpty()) {
        item { EmptyState("No results yet", "Results appear here the morning after the first slips are played.") }
    } else {
        items(recent) { DayCard(it) }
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
        Row(horizontalArrangement = Arrangement.SpaceEvenly, modifier = Modifier.fillMaxWidth()) {
            SLIPS.forEach { (id, title) ->
                val r = record?.slips?.get(id)
                val played = (r?.won ?: 0) + (r?.lost ?: 0)
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    WinRateRing(if (played == 0) null else r!!.won * 100 / played, slipColor(id))
                    Spacer(Modifier.height(8.dp))
                    Text(title, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Text(if (played == 0) "no slips yet" else "${r!!.won} of $played won", color = Muted, fontSize = 11.sp)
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
    Box(Modifier.size(64.dp), contentAlignment = Alignment.Center) {
        androidx.compose.material3.CircularProgressIndicator(
            progress = { (percent ?: 0) / 100f },
            modifier = Modifier.size(64.dp),
            color = color,
            trackColor = color.copy(alpha = 0.15f),
            strokeWidth = 5.dp,
            strokeCap = androidx.compose.ui.graphics.StrokeCap.Round,
        )
        Text(percent?.let { "$it%" } ?: "–", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
    }
}

@Composable
private fun DayCard(day: Day) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Surface1)
            .border(1.dp, Line, RoundedCornerShape(20.dp))
            .padding(16.dp),
    ) {
        Text(shortDate(day.date), style = MaterialTheme.typography.titleMedium)
        day.slips.filter { it.legs.isNotEmpty() }.forEach { slip ->
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.dp).background(slipColor(slip.id), CircleShape))
                Spacer(Modifier.width(8.dp))
                Text(slip.title, modifier = Modifier.weight(1f), fontSize = 14.sp)
                Text(odds(slip.totalOdds), color = Gold, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Spacer(Modifier.width(10.dp))
                ResultChip(slip.status)
            }
        }
    }
}
