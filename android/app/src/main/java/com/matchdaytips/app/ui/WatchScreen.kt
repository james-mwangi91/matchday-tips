package com.matchdaytips.app.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.PlayCircle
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.matchdaytips.app.R
import com.matchdaytips.app.data.AppConfig
import com.matchdaytips.app.data.LiveMatch
import com.matchdaytips.app.data.Tips
import com.matchdaytips.app.data.TopGame
import com.matchdaytips.app.notify.Reminder
import java.time.Instant

/** A game on the Watch tab, with its watch link when there is one. */
data class WatchGame(val game: TopGame, val link: LiveMatch?) {
    val reminder get() = Reminder(game.home, game.away, game.kickoff)
}

enum class WatchFilter { ALL, LIVE, UPCOMING }

data class WatchData(val today: List<WatchGame>, val later: List<WatchGame>, val now: Instant) {
    val live = today.filter { phase(it.game.kickoff, now) == Phase.LIVE }
    val upcoming = today.filter { phase(it.game.kickoff, now) == Phase.UPCOMING } + later
    val finished = today.filter { phase(it.game.kickoff, now) == Phase.FINISHED }

    /** Games on the next day that has any. */
    val nextDay: List<WatchGame>
        get() = later.firstOrNull()?.let { first -> later.filter { kickoffDate(it.game.kickoff) == kickoffDate(first.game.kickoff) } }.orEmpty()
}

fun watchData(tips: Tips, config: AppConfig?, now: Instant): WatchData {
    val streams = config?.live.orEmpty()
    val games = tips.topGames.map { g -> WatchGame(g, streams.firstOrNull { names(it, g) } ?: config?.watchAll) }
    // Featured links for a game that isn't in today's list.
    val extra = streams.filter { s -> tips.topGames.none { names(s, it) } }.map { s ->
        val teams = s.title.split(Regex("\\s+(?:vs?\\.?)\\s+", RegexOption.IGNORE_CASE), limit = 2)
        WatchGame(TopGame(s.competition, teams[0], teams.getOrElse(1) { "" }, s.kickoff, null, null, null), s)
    }
    val known = tips.topGames.map { it.home to it.away }.toSet()
    val later = tips.upcoming
        .filter { (it.home to it.away) !in known && phase(it.kickoff, now) == Phase.UPCOMING }
        .sortedBy { it.kickoff }
        .map { WatchGame(it, null) }
    return WatchData(extra + games, later, now)
}

/** A link belongs to a game when its title names both teams (or their first word). */
private fun names(stream: LiveMatch, game: TopGame): Boolean {
    val t = stream.title.lowercase()
    fun named(team: String) = team.lowercase() in t || team.lowercase().substringBefore(" ") in t
    return named(game.home) && named(game.away)
}

fun LazyListScope.watchContent(
    data: WatchData,
    filter: WatchFilter,
    onFilter: (WatchFilter) -> Unit,
    showSchedule: Boolean,
    onShowSchedule: (Boolean) -> Unit,
    reminders: Set<Reminder>,
    onRemind: (List<Reminder>) -> Unit,
    dark: Boolean,
    onDark: (Boolean) -> Unit,
) {
    item(key = "header") { PageHeader("Watch", "Champions League & Premier League", dark, onDark) }

    if (data.today.isEmpty()) {
        item(key = "big-games") { SectionLabel("Today's big games", Modifier.padding(top = 4.dp), dot = true) }
        item(key = "off-day") {
            OffDay(data.nextDay.map { it.reminder }, reminders, onRemind, data.later.isNotEmpty(), showSchedule, onShowSchedule)
        }
        if (data.nextDay.isNotEmpty() && !showSchedule) {
            item(key = "next-day") { NextMatchday(data.nextDay, data.now) { onShowSchedule(true) } }
        }
        if (showSchedule) upcoming(data.later, data.now, reminders, onRemind)
        return
    }

    item(key = "filters") { Filters(data, filter, onFilter) }
    if (filter != WatchFilter.UPCOMING) {
        items(data.live, key = { "live-${it.game.home}-${it.game.away}" }) { LiveCard(it, data.now) }
        if (filter == WatchFilter.LIVE && data.live.isEmpty()) {
            item(key = "no-live") { EmptyState("Nothing live right now", "Games show here from kick-off.") }
        }
    }
    if (filter != WatchFilter.LIVE) {
        val list = if (filter == WatchFilter.ALL) data.upcoming.take(8) else data.upcoming
        if (list.isNotEmpty()) upcoming(list, data.now, reminders, onRemind)
        else if (filter == WatchFilter.UPCOMING) item(key = "no-upcoming") { EmptyState("No upcoming games listed", "New fixtures are added every morning.") }
    }
    if (filter == WatchFilter.ALL && data.finished.isNotEmpty()) {
        item(key = "finished") { SectionLabel("Finished today", Modifier.padding(top = 4.dp)) }
        items(data.finished, key = { "done-${it.game.home}-${it.game.away}" }) { FixtureCard(it, data.now, null, {}) }
    }
}

private fun LazyListScope.upcoming(games: List<WatchGame>, now: Instant, reminders: Set<Reminder>, onRemind: (List<Reminder>) -> Unit) {
    item(key = "upcoming") { SectionLabel("Upcoming fixtures", Modifier.padding(top = 4.dp), dot = true) }
    items(games, key = { "up-${it.game.kickoff}-${it.game.home}" }) { g ->
        FixtureCard(g, now, g.reminder in reminders) { onRemind(listOf(g.reminder)) }
    }
}

@Composable
private fun Filters(data: WatchData, filter: WatchFilter, onFilter: (WatchFilter) -> Unit) {
    Row(Modifier.padding(top = 2.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        WatchFilter.entries.forEach { f ->
            val on = f == filter
            Row(
                Modifier
                    .clip(CircleShape)
                    .background(if (on) pal.cyan.copy(alpha = 0.2f) else pal.inner.copy(alpha = 0.6f))
                    .border(1.dp, if (on) pal.cyan.copy(alpha = 0.8f) else pal.line, CircleShape)
                    .clickable { onFilter(f) }
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (f == WatchFilter.LIVE) {
                    Box(Modifier.size(7.dp).background(if (data.live.isEmpty()) pal.muted else pal.loss, CircleShape))
                    Spacer(Modifier.width(6.dp))
                }
                Text(
                    when (f) {
                        WatchFilter.ALL -> "All"
                        WatchFilter.LIVE -> "Live • ${data.live.size}"
                        WatchFilter.UPCOMING -> "Upcoming"
                    },
                    color = if (on) (if (pal.dark) Color(0xFFD9F7FF) else pal.cyanText) else pal.muted, fontSize = 13.sp, fontWeight = FontWeight.Medium,
                )
            }
        }
    }
}

@Composable
private fun LiveCard(item: WatchGame, now: Instant) {
    val g = item.game
    val context = LocalContext.current
    AppCard(Modifier.fillMaxWidth(), padding = PaddingValues(0.dp)) {
        Box(Modifier.fillMaxWidth().height(3.dp).background(Brush.horizontalGradient(listOf(pal.loss, Color(0xFFFB7185), pal.loss))))
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(leagueName(g.league).uppercase(), color = pal.muted, fontSize = 12.5.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                Row(
                    Modifier.background(pal.loss, CircleShape).padding(horizontal = 9.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(5.dp).background(Color.White, CircleShape))
                    Spacer(Modifier.width(5.dp))
                    Text("LIVE", color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            Spacer(Modifier.height(14.dp))
            if (g.away.isBlank()) {
                Text(g.home, style = MaterialTheme.typography.titleLarge)
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Side(g.home, Modifier.weight(1f))
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("vs", fontSize = 26.sp, fontWeight = FontWeight.Bold)
                        if (g.kickoff.isNotBlank()) Text("Kicked off ${kickoffText(g.kickoff, now)}", color = pal.muted, fontSize = 11.5.sp)
                    }
                    Side(g.away, Modifier.weight(1f))
                }
            }
            ChanceBar(g)
            Spacer(Modifier.height(16.dp))
            if (item.link != null) {
                FilledAction(
                    item.link.buttonText, Icons.Filled.PlayCircle,
                    Brush.horizontalGradient(listOf(Color(0xFF4960DC), Color(0xFF2AB0CA))), Modifier.fillMaxWidth(),
                ) { openLink(context, item.link.url) }
            } else {
                Text("No watch link for this game yet", color = pal.muted, fontSize = 12.5.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

/** Each side's chance before kick-off, from the bookmakers' odds. */
@Composable
private fun ChanceBar(g: TopGame) {
    if (g.homeOdds == null || g.drawOdds == null || g.awayOdds == null) return
    val all = 1 / g.homeOdds + 1 / g.drawOdds + 1 / g.awayOdds
    val home = (1 / g.homeOdds / all).toFloat()
    val away = (1 / g.awayOdds / all).toFloat()
    Spacer(Modifier.height(18.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("${(home * 100).toInt()}%", fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp)
        Text("Win chance before kick-off", color = pal.muted, fontSize = 12.5.sp, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
        Text("${(away * 100).toInt()}%", fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp)
    }
    Spacer(Modifier.height(8.dp))
    Row(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        Box(Modifier.weight(home).fillMaxHeight().background(Brush.horizontalGradient(listOf(Color(0xFF4F5FE0), Color(0xFF1FB5CC)))))
        Box(Modifier.weight((1 - home - away).coerceAtLeast(0.01f)).fillMaxHeight().background(pal.inner))
        Box(Modifier.weight(away).fillMaxHeight().background(Brush.horizontalGradient(listOf(Color(0xFFF87171), Color(0xFFDC3B45)))))
    }
}

@Composable
private fun Side(team: String, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(48.dp).background(pal.inner, CircleShape).border(1.dp, pal.line, CircleShape),
            contentAlignment = Alignment.Center,
        ) { Text(shortCode(team), fontWeight = FontWeight.SemiBold, fontSize = 14.sp) }
        Spacer(Modifier.height(6.dp))
        Text(team, color = pal.muted, fontSize = 12.5.sp, lineHeight = 16.sp, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

/** An upcoming or finished game. [reminded] is null when no reminder can be set. */
@Composable
private fun FixtureCard(item: WatchGame, now: Instant, reminded: Boolean?, onRemind: () -> Unit) {
    val g = item.game
    val context = LocalContext.current
    AppCard(Modifier.fillMaxWidth(), padding = PaddingValues(14.dp)) {
        Text(
            listOf(leagueName(g.league).uppercase(), kickoffText(g.kickoff, now)).filter { it.isNotBlank() }.joinToString(" • "),
            color = pal.muted, fontSize = 12.5.sp, lineHeight = 16.sp,
        )
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                listOf(g.home, g.away).filter { it.isNotBlank() }.forEach { team ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TeamBadge(team, 22.dp)
                        Spacer(Modifier.width(8.dp))
                        Text(team, fontSize = 14.5.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            if (reminded != null) {
                Spacer(Modifier.width(10.dp))
                Column(Modifier.width(IntrinsicSize.Max), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    NotifyButton(reminded, "Notify", "Reminder on", Modifier.fillMaxWidth(), compact = true, onRemind)
                    item.link?.let { link ->
                        OutlineAction("Watch", Icons.Outlined.PlayCircle, Modifier.fillMaxWidth(), accent = pal.cyanText, compact = true) { openLink(context, link.url) }
                    }
                }
            }
        }
    }
}

@Composable
private fun NotifyButton(on: Boolean, off: String, onText: String, modifier: Modifier, compact: Boolean, onClick: () -> Unit) =
    OutlineAction(
        if (on) onText else off,
        if (on) Icons.Filled.NotificationsActive else Icons.Outlined.Notifications,
        modifier, accent = if (on) pal.cyanText else null, compact = compact, onClick = onClick,
    )

@Composable
private fun OffDay(
    next: List<Reminder>,
    reminders: Set<Reminder>,
    onRemind: (List<Reminder>) -> Unit,
    hasSchedule: Boolean,
    showSchedule: Boolean,
    onShowSchedule: (Boolean) -> Unit,
) {
    AppCard(Modifier.fillMaxWidth()) {
        Image(
            painterResource(R.drawable.stadium), contentDescription = null,
            modifier = Modifier.align(Alignment.CenterHorizontally).fillMaxWidth(0.82f).height(196.dp),
        )
        Spacer(Modifier.height(12.dp))
        Text("No big games today", style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        Text(
            "Champions League and Premier League games show here on match days, with a watch link once they begin.",
            color = pal.muted, fontSize = 13.sp, lineHeight = 19.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
        )
        if (hasSchedule) {
            Spacer(Modifier.height(16.dp))
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlineAction(
                    if (showSchedule) "Hide Schedule" else "View Full Schedule", Icons.Outlined.CalendarMonth,
                    Modifier.weight(1f), accent = pal.cyanText,
                ) { onShowSchedule(!showSchedule) }
                NotifyButton(next.isNotEmpty() && reminders.containsAll(next), "Notify Me When Live", "Reminders on", Modifier.weight(1f), compact = false) { onRemind(next) }
            }
        }
    }
}

@Composable
private fun NextMatchday(games: List<WatchGame>, now: Instant, onClick: () -> Unit) {
    AppCard(Modifier.fillMaxWidth(), padding = PaddingValues(horizontal = 14.dp, vertical = 12.dp), onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                SectionLabel("Next featured matchday", dot = true)
                Spacer(Modifier.height(3.dp))
                Text(
                    "${games.size} game${if (games.size == 1) "" else "s"} • ${kickoffDate(games[0].game.kickoff)?.let { dayName(it, now) }.orEmpty()}",
                    fontSize = 13.5.sp, fontWeight = FontWeight.Medium,
                )
            }
            Spacer(Modifier.width(8.dp))
            Row(
                Modifier.clip(RoundedCornerShape(8.dp)).background(pal.inner).border(1.dp, pal.line, RoundedCornerShape(8.dp)).padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TeamBadge(games[0].game.home, 22.dp)
                Text("vs", fontSize = 11.sp, color = pal.muted, modifier = Modifier.padding(horizontal = 6.dp))
                TeamBadge(games[0].game.away, 22.dp)
            }
        }
    }
}

private fun openLink(context: Context, url: String) {
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
        .onFailure { Toast.makeText(context, "Couldn't open the link", Toast.LENGTH_SHORT).show() }
}
