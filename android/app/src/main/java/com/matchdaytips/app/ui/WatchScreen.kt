package com.matchdaytips.app.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.matchdaytips.app.data.LiveMatch
import com.matchdaytips.app.data.TopGame

fun LazyListScope.watchContent(streams: List<LiveMatch>, games: List<TopGame>, watchAll: LiveMatch? = null) {
    item {
        Column(Modifier.padding(top = 4.dp)) {
            Text("Watch", style = MaterialTheme.typography.headlineMedium)
            Text("Champions League & Premier League", color = Muted, fontSize = 13.sp)
        }
    }
    if (streams.isNotEmpty()) {
        item { SectionLabel("Live now & featured") }
        items(streams) { StreamCard(it) }
    }
    item { SectionLabel("Today's big games", Modifier.padding(top = 4.dp)) }
    if (games.isEmpty()) {
        item {
            EmptyState(
                "No big games today",
                "Champions League and Premier League games show here on match days.",
            )
        }
    } else {
        items(games) { game ->
            GameCard(game, streams.firstOrNull { matches(it, game) } ?: watchAll)
        }
    }
}

/** A stream belongs to a game when its title names both teams (or their first word). */
private fun matches(stream: LiveMatch, game: TopGame): Boolean {
    val t = stream.title.lowercase()
    fun named(team: String) = team.lowercase() in t || team.lowercase().substringBefore(" ") in t
    return named(game.home) && named(game.away)
}

@Composable
private fun StreamCard(stream: LiveMatch) {
    val context = LocalContext.current
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF3A0F17), Color(0xFF1A0D12), Color(0xFF12121F))))
            .border(1.dp, LiveColor.copy(alpha = 0.35f), RoundedCornerShape(24.dp))
            .padding(20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(8.dp).background(LiveColor, CircleShape))
            Spacer(Modifier.width(6.dp))
            Text(
                listOf("LIVE", stream.competition.uppercase()).filter { it.isNotBlank() }.joinToString(" · "),
                color = LiveColor, style = MaterialTheme.typography.labelSmall,
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(stream.title, style = MaterialTheme.typography.titleLarge)
        if (stream.kickoff.isNotBlank()) {
            Text("Kick-off ${kickoffText(stream.kickoff)}", color = Muted, fontSize = 13.sp)
        }
        Spacer(Modifier.height(14.dp))
        WatchButton(stream, context, Modifier.fillMaxWidth())
    }
}

@Composable
private fun GameCard(game: TopGame, stream: LiveMatch?) {
    val context = LocalContext.current
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Surface1)
            .border(1.dp, Line, RoundedCornerShape(20.dp))
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Pill(game.league, if ("Champions" in game.league) DoubleColor else Brand)
            Spacer(Modifier.weight(1f))
            Text(
                if (hasStarted(game.kickoff)) "Started" else kickoffText(game.kickoff),
                fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
            )
        }
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Side(game.home, Modifier.weight(1f))
            Text("vs", color = Muted, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 8.dp))
            Side(game.away, Modifier.weight(1f))
        }
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OddsBox("1", game.homeOdds, Modifier.weight(1f))
            OddsBox("X", game.drawOdds, Modifier.weight(1f))
            OddsBox("2", game.awayOdds, Modifier.weight(1f))
        }
        Spacer(Modifier.height(12.dp))
        if (stream != null) {
            WatchButton(stream, context, Modifier.fillMaxWidth())
        } else {
            Text(
                "Stream link not available yet",
                color = Muted, fontSize = 12.sp, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
            )
        }
    }
}

@Composable
private fun Side(team: String, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        TeamBadge(team, 44.dp)
        Spacer(Modifier.height(6.dp))
        Text(
            team, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, textAlign = TextAlign.Center,
            maxLines = 2, overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun OddsBox(label: String, value: Double?, modifier: Modifier) {
    Row(
        modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Surface2)
            .padding(vertical = 8.dp, horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = Muted, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.weight(1f))
        Text(odds(value), color = Gold, fontSize = 14.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun WatchButton(stream: LiveMatch, context: Context, modifier: Modifier) {
    Button(
        onClick = { openLink(context, stream.url) },
        colors = ButtonDefaults.buttonColors(containerColor = LiveColor, contentColor = Color.White),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier.height(48.dp),
    ) {
        Icon(Icons.Filled.PlayArrow, null)
        Spacer(Modifier.width(6.dp))
        Text(stream.buttonText, fontWeight = FontWeight.Bold)
    }
}

private fun openLink(context: Context, url: String) {
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
        .onFailure { Toast.makeText(context, "Couldn't open the link", Toast.LENGTH_SHORT).show() }
}
