package com.matchdaytips.app.notify

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.app.NotificationCompat
import com.matchdaytips.app.MainActivity
import com.matchdaytips.app.R
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

data class Reminder(val home: String, val away: String, val kickoff: String) {
    val id get() = "$kickoff|$home|$away"
    val time: Instant? get() = runCatching { Instant.parse(kickoff) }.getOrNull()

    companion object {
        fun of(id: String): Reminder? = id.split("|").takeIf { it.size == 3 }?.let { Reminder(it[1], it[2], it[0]) }
    }
}

/**
 * Kick-off reminders the user asked for. They are kept on the phone and set as
 * alarms for 15 minutes before kick-off. Android may deliver them a little late
 * to save battery.
 */
class Reminders(private val context: Context) {
    private val prefs = context.getSharedPreferences("reminders", Context.MODE_PRIVATE)
    private val alarms = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    fun all(now: Instant = Instant.now()): Set<Reminder> =
        prefs.getStringSet("ids", emptySet()).orEmpty().mapNotNull(Reminder::of)
            .filter { it.time?.isAfter(now) == true }.toSet()

    /** Turns reminders on for these games, or off when all of them are already on. */
    fun toggle(games: List<Reminder>): Set<Reminder> {
        val current = all()
        val next = if (current.containsAll(games)) current - games.toSet() else current + games
        (current - next).forEach { alarms.cancel(intent(it)) }
        (next - current).forEach(::schedule)
        save(next)
        return all()
    }

    /** Alarms are lost when the phone restarts; put them back. */
    fun reschedule() = all().forEach(::schedule)

    private fun save(set: Set<Reminder>) = prefs.edit().putStringSet("ids", set.map { it.id }.toSet()).apply()

    private fun schedule(r: Reminder) {
        val at = r.time ?: return
        alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at.minusSeconds(15 * 60).toEpochMilli(), intent(r))
    }

    private fun intent(r: Reminder): PendingIntent = PendingIntent.getBroadcast(
        context, 0,
        // The data makes each game's alarm distinct.
        Intent(context, ReminderReceiver::class.java).setData(Uri.fromParts("game", r.id, null)),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val r = intent.data?.schemeSpecificPart?.let(Reminder::of) ?: return
        val time = r.time?.atZone(ZoneId.systemDefault())?.format(DateTimeFormatter.ofPattern("HH:mm")) ?: return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannel(NotificationChannel(CHANNEL, "Kick-off reminders", NotificationManager.IMPORTANCE_HIGH))
        val open = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java).putExtra(MainActivity.OPEN_WATCH, true)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        manager.notify(
            r.id.hashCode(),
            NotificationCompat.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_notify)
                .setContentTitle("${r.home} vs ${r.away}")
                .setContentText("Kick-off at $time")
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setContentIntent(open)
                .setAutoCancel(true)
                .build(),
        )
    }

    companion object {
        const val CHANNEL = "kickoffs"
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) Reminders(context).reschedule()
    }
}
