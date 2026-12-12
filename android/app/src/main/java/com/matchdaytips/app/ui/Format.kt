package com.matchdaytips.app.ui

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val time = DateTimeFormatter.ofPattern("HH:mm", Locale.getDefault())
private val dayTime = DateTimeFormatter.ofPattern("EEE HH:mm", Locale.getDefault())

/** "15:00", "Tomorrow 02:00" or "Sat 18:00", in the phone's time zone. */
fun kickoffText(iso: String, zone: ZoneId = ZoneId.systemDefault(), today: LocalDate = LocalDate.now(zone)): String =
    runCatching {
        val t = Instant.parse(iso).atZone(zone)
        when (t.toLocalDate()) {
            today -> t.format(time)
            today.plusDays(1) -> "Tomorrow ${t.format(time)}"
            else -> t.format(dayTime)
        }
    }.getOrDefault(iso)

fun hasStarted(iso: String, now: Instant = Instant.now()): Boolean =
    runCatching { Instant.parse(iso).isBefore(now) }.getOrDefault(false)

fun longDate(date: String): String =
    runCatching { LocalDate.parse(date).format(DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.getDefault())) }
        .getOrDefault(date)

fun shortDate(date: String): String =
    runCatching { LocalDate.parse(date).format(DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault())) }
        .getOrDefault(date)

fun odds(v: Double?): String = v?.let { String.format(Locale.US, "%.2f", it) } ?: "-"
