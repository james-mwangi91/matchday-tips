package com.matchdaytips.app.ui

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val time = DateTimeFormatter.ofPattern("HH:mm", Locale.getDefault())
private val dayTime = DateTimeFormatter.ofPattern("EEE d MMM HH:mm", Locale.getDefault())
private val fullDay = DateTimeFormatter.ofPattern("EEEE, d MMM", Locale.getDefault())

/** How long after kick-off a game still counts as being played. */
private val GAME_LENGTH: Duration = Duration.ofMinutes(125)

enum class Phase { UPCOMING, LIVE, FINISHED }

private fun instant(iso: String): Instant? = runCatching { Instant.parse(iso) }.getOrNull()

/** Where a game is, judged by the clock: the app has no live score feed. */
fun phase(kickoff: String, now: Instant): Phase {
    val t = instant(kickoff) ?: return Phase.LIVE // a featured link without a time is on now
    return when {
        now.isBefore(t) -> Phase.UPCOMING
        now.isBefore(t.plus(GAME_LENGTH)) -> Phase.LIVE
        else -> Phase.FINISHED
    }
}

/** "15:00", "Tomorrow 02:00" or "Sat 2 Jan 18:00", in the phone's time zone. */
fun kickoffText(iso: String, now: Instant = Instant.now(), zone: ZoneId = ZoneId.systemDefault()): String {
    val t = instant(iso)?.atZone(zone) ?: return iso
    val today = now.atZone(zone).toLocalDate()
    return when (t.toLocalDate()) {
        today -> t.format(time)
        today.plusDays(1) -> "Tomorrow ${t.format(time)}"
        else -> t.format(dayTime)
    }
}

fun kickoffDate(iso: String, zone: ZoneId = ZoneId.systemDefault()): LocalDate? = instant(iso)?.atZone(zone)?.toLocalDate()

/** "Tomorrow" or "Saturday, 2 Jan". */
fun dayName(date: LocalDate, now: Instant, zone: ZoneId = ZoneId.systemDefault()): String =
    when (date) {
        now.atZone(zone).toLocalDate() -> "Today"
        now.atZone(zone).toLocalDate().plusDays(1) -> "Tomorrow"
        else -> date.format(fullDay)
    }

fun longDate(date: String): String =
    runCatching { LocalDate.parse(date).format(DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.getDefault())) }
        .getOrDefault(date)

fun shortDate(date: String): String =
    runCatching { LocalDate.parse(date).format(DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault())) }
        .getOrDefault(date)

fun odds(v: Double?): String = v?.let { String.format(Locale.US, "%.2f", it) } ?: "-"

/** League names as fans know them: "EPL" -> "Premier League", "Primeira Liga - Portugal" -> "Primeira Liga • Portugal". */
fun leagueName(name: String): String = when (name) {
    "EPL" -> "Premier League"
    "UEFA Champions League" -> "Champions League"
    else -> name.replace(" - ", " • ")
}
