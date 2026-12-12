package com.matchdaytips.app.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.RemoveCircleOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.matchdaytips.app.data.Day
import com.matchdaytips.app.data.Leg
import com.matchdaytips.app.data.LiveMatch
import com.matchdaytips.app.data.Record
import com.matchdaytips.app.data.Slip
import com.matchdaytips.app.data.Tips
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val TABS = listOf("safe" to "Safe", "double" to "2 Odds", "multi" to "Multi", "results" to "Results")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MatchdayApp(vm: MainViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val tips = state.tips
    val config = state.config

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Header(tips)
        TabRow(
            selectedTabIndex = tab,
            containerColor = MaterialTheme.colorScheme.background,
            contentColor = MaterialTheme.colorScheme.primary,
            indicator = { pos ->
                TabRowDefaults.SecondaryIndicator(Modifier.tabIndicatorOffset(pos[tab]), color = Brand)
            },
            divider = { HorizontalDivider(color = MaterialTheme.colorScheme.outline) },
        ) {
            TABS.forEachIndexed { i, (_, label) ->
                Tab(
                    selected = tab == i,
                    onClick = { tab = i },
                    text = { Text(label, fontWeight = if (tab == i) FontWeight.Bold else FontWeight.Normal) },
                    unselectedContentColor = Muted,
                )
            }
        }

        PullToRefreshBox(
            isRefreshing = state.refreshing,
            onRefresh = vm::refresh,
            modifier = Modifier.weight(1f),
        ) {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                config?.live?.takeIf { it.enabled && it.url.isNotBlank() }?.let { live ->
                    item { LiveCard(live) }
                }
                config?.notice?.takeIf { it.isNotBlank() }?.let { notice ->
                    item { InfoBanner(notice) }
                }
                state.error?.let { item { InfoBanner(it, isError = true) } }

                when {
                    tips == null && state.refreshing -> item { CenterText("Loading today's tips…") }
                    tips == null -> item { CenterText("No tips yet. Pull down to try again.") }
                    TABS[tab].first == "results" -> {
                        item { RecordCard(tips.record) }
                        items(tips.recent) { day -> DayResults(day) }
                        if (tips.recent.isEmpty()) item { CenterText("Results show here once the first slips have been played.") }
                    }
                    else -> {
                        val slip = tips.slips.firstOrNull { it.id == TABS[tab].first }
                        item { SlipCard(slip, tips) }
                    }
                }
                item { Disclaimer() }
            }
        }

        config?.ads?.takeIf { it.enabled && it.bannerUnitId.isNotBlank() }?.let { ads ->
            AdBanner(ads.bannerUnitId)
        }
    }
}

@Composable
private fun Header(tips: Tips?) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("Matchday Tips", fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
            val date = tips?.date?.let {
                runCatching { LocalDate.parse(it).format(DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.getDefault())) }
                    .getOrDefault(it)
            }
            Text(
                listOfNotNull(date, tips?.let { "${it.fixturesScanned} fixtures scanned" }).joinToString(" · "),
                color = Muted, fontSize = 13.sp,
            )
        }
        if (tips?.aiReviewed == true) {
            Text(
                "AI PICKS",
                color = Brand, fontSize = 11.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .border(1.dp, Brand, RoundedCornerShape(50))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            )
        }
    }
}

@Composable
private fun SlipCard(slip: Slip?, tips: Tips) {
    val context = LocalContext.current
    if (slip == null || slip.legs.isEmpty()) {
        CenterText("No slip in this section today: not enough games fit the odds safely. Check the other sections.")
        return
    }
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(slip.title, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text(slip.subtitle, color = Muted, fontSize = 13.sp)
                }
                IconButton(onClick = { copySlip(context, slip, tips.date) }) {
                    Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy slip", tint = Muted)
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Stat("Total odds", slip.totalOdds?.let { "%.2f".format(it) } ?: "-", Gold, Modifier.weight(1f))
                Stat("Games", slip.legs.size.toString(), MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
                Stat("Win chance", slip.winChance?.let { "$it%" } ?: "-", Brand, Modifier.weight(1f))
            }
            Spacer(Modifier.height(8.dp))
            slip.legs.forEachIndexed { i, leg ->
                if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                LegRow(leg)
            }
            if (slip.legs.any { it.approxOdds }) {
                Text(
                    "~ Double-chance odds are estimated from the match-winner market; your bookmaker's price may differ slightly.",
                    color = Muted, fontSize = 11.sp, modifier = Modifier.padding(top = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun Stat(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Column(
        modifier
            .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp))
            .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(value, color = color, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
        Text(label, color = Muted, fontSize = 11.sp)
    }
}

@Composable
private fun LegRow(leg: Leg) {
    Column(Modifier.padding(vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "${leg.league} · ${kickoffText(leg.kickoff)}",
                color = Muted, fontSize = 12.sp, modifier = Modifier.weight(1f),
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            ResultBadge(leg.result, leg.score)
        }
        Text("${leg.home} vs ${leg.away}", fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
            Text(leg.label, color = Brand, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text(
                (if (leg.approxOdds) "~" else "") + "%.2f".format(leg.odds),
                color = Gold, fontWeight = FontWeight.Bold,
            )
        }
        if (leg.reason.isNotBlank()) {
            Text(leg.reason, color = Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
        }
        ConfidenceBar(leg.confidence)
    }
}

@Composable
private fun ConfidenceBar(confidence: Int) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
        Box(
            Modifier
                .weight(1f)
                .height(4.dp)
                .background(MaterialTheme.colorScheme.surfaceVariant, CircleShape)
        ) {
            Box(
                Modifier
                    .fillMaxWidth(confidence.coerceIn(0, 100) / 100f)
                    .height(4.dp)
                    .background(Brand, CircleShape)
            )
        }
        Spacer(Modifier.width(8.dp))
        Text("$confidence%", color = Muted, fontSize = 11.sp)
    }
}

@Composable
private fun ResultBadge(result: String, score: String?) {
    val (icon, color, text) = when (result) {
        "won" -> Triple(Icons.Filled.CheckCircle, Win, "Won")
        "lost" -> Triple(Icons.Filled.Cancel, Loss, "Lost")
        "void" -> Triple(Icons.Outlined.RemoveCircleOutline, Muted, "Void")
        else -> return
    }
    StatusChip(icon, color, listOfNotNull(score, text).joinToString(" · "))
}

@Composable
private fun StatusChip(icon: ImageVector, color: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(4.dp))
        Text(text, color = color, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun LiveCard(live: LiveMatch) {
    val context = LocalContext.current
    Card(
        colors = CardDefaults.cardColors(containerColor = Color(0xFF2A1215)),
        shape = RoundedCornerShape(16.dp),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.dp).background(Loss, CircleShape))
                Spacer(Modifier.width(6.dp))
                Text(
                    listOf("TOP GAME", live.competition.uppercase()).filter { it.isNotBlank() }.joinToString(" · "),
                    color = Loss, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                )
            }
            Text(live.title, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp))
            if (live.kickoff.isNotBlank()) {
                Text(kickoffText(live.kickoff), color = Muted, fontSize = 13.sp)
            }
            Button(
                onClick = {
                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(live.url))) }
                        .onFailure { Toast.makeText(context, "Couldn't open the link", Toast.LENGTH_SHORT).show() }
                },
                colors = ButtonDefaults.buttonColors(containerColor = Loss, contentColor = Color.White),
                modifier = Modifier.padding(top = 12.dp).fillMaxWidth(),
            ) {
                Icon(Icons.Filled.PlayCircle, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(live.buttonText, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun RecordCard(record: Record?) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp),
    ) {
        Column(Modifier.padding(16.dp)) {
            Text("Track record", fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text("Last ${record?.days ?: 30} days, settled slips only", color = Muted, fontSize = 13.sp)
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                for ((id, title) in TABS.take(3)) {
                    val r = record?.slips?.get(id)
                    val played = (r?.won ?: 0) + (r?.lost ?: 0)
                    Stat(title, if (played == 0) "-" else "${r!!.won}/$played", Brand, Modifier.weight(1f))
                }
            }
            val legs = (record?.legsWon ?: 0) + (record?.legsLost ?: 0)
            if (legs > 0) {
                Text(
                    "Individual picks: ${record!!.legsWon} of $legs won (${record.legsWon * 100 / legs}%)",
                    color = Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 10.dp),
                )
            }
        }
    }
}

@Composable
private fun DayResults(day: Day) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp),
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(
                runCatching { LocalDate.parse(day.date).format(DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault())) }
                    .getOrDefault(day.date),
                fontWeight = FontWeight.Bold,
            )
            day.slips.filter { it.legs.isNotEmpty() }.forEach { slip ->
                Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(slip.title, modifier = Modifier.weight(1f))
                    Text(slip.totalOdds?.let { "%.2f".format(it) } ?: "", color = Gold, fontSize = 13.sp)
                    Spacer(Modifier.width(10.dp))
                    when (slip.status) {
                        "won" -> StatusChip(Icons.Filled.CheckCircle, Win, "Won")
                        "lost" -> StatusChip(Icons.Filled.Cancel, Loss, "Lost")
                        "void" -> StatusChip(Icons.Outlined.RemoveCircleOutline, Muted, "Void")
                        else -> StatusChip(Icons.Filled.Schedule, Muted, "Pending")
                    }
                }
            }
        }
    }
}

@Composable
private fun InfoBanner(text: String, isError: Boolean = false) {
    Text(
        text,
        color = if (isError) Loss else MaterialTheme.colorScheme.onSurface,
        fontSize = 13.sp,
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp))
            .padding(12.dp),
    )
}

@Composable
private fun CenterText(text: String) {
    Text(
        text, color = Muted,
        modifier = Modifier.fillMaxWidth().padding(vertical = 40.dp, horizontal = 8.dp),
        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
    )
}

@Composable
private fun Disclaimer() {
    Text(
        "Tips are predictions, not guarantees. 18+ only. Bet only what you can afford to lose.",
        color = Muted, fontSize = 11.sp,
        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
    )
}

private val kickoffFormat = DateTimeFormatter.ofPattern("EEE HH:mm", Locale.getDefault())

private fun kickoffText(iso: String): String =
    runCatching { Instant.parse(iso).atZone(ZoneId.systemDefault()).format(kickoffFormat) }.getOrDefault(iso)

private fun copySlip(context: Context, slip: Slip, date: String) {
    val text = buildString {
        appendLine("${slip.title} – $date (total odds ${slip.totalOdds?.let { "%.2f".format(it) }})")
        slip.legs.forEach { appendLine("• ${it.home} vs ${it.away}: ${it.label} @ ${"%.2f".format(it.odds)}") }
    }
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText(slip.title, text))
    Toast.makeText(context, "Slip copied", Toast.LENGTH_SHORT).show()
}
