package com.matchdaytips.app

import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import com.matchdaytips.app.notify.BootReceiver
import com.matchdaytips.app.notify.Reminder
import com.matchdaytips.app.notify.ReminderReceiver
import com.matchdaytips.app.notify.Reminders
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.temporal.ChronoUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RemindersTest {
    private val context: Context get() = RuntimeEnvironment.getApplication()
    private val alarms get() = shadowOf(context.getSystemService(Context.ALARM_SERVICE) as AlarmManager)
    private val kickoff = Instant.now().plus(5, ChronoUnit.HOURS).truncatedTo(ChronoUnit.SECONDS)
    private val a = Reminder("Arsenal", "Liverpool", kickoff.toString())
    private val b = Reminder("Hull City", "Leeds United", kickoff.toString())

    @Test fun oneAlarmPerGameFifteenMinutesBefore() {
        val r = Reminders(context)
        assertEquals(setOf(a, b), r.toggle(listOf(a, b)))
        assertEquals(2, alarms.scheduledAlarms.size)
        assertEquals(kickoff.minusSeconds(900).toEpochMilli(), alarms.scheduledAlarms[0].triggerAtMs)
        assertEquals(setOf(b), r.toggle(listOf(a)))
        assertEquals(1, alarms.scheduledAlarms.size)
    }

    @Test fun alarmsComeBackAfterRestart() {
        Reminders(context).toggle(listOf(a))
        val manager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        manager.cancel(alarms.scheduledAlarms[0].operation!!)
        assertEquals(0, alarms.scheduledAlarms.size)
        BootReceiver().onReceive(context, Intent(Intent.ACTION_BOOT_COMPLETED))
        assertEquals(1, alarms.scheduledAlarms.size)
    }

    @Test fun showsANotification() {
        Reminders(context).toggle(listOf(a))
        val intent = shadowOf(alarms.scheduledAlarms[0].operation!!).savedIntent
        ReminderReceiver().onReceive(context, intent)
        val shown = shadowOf(context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).allNotifications
        assertEquals("Arsenal vs Liverpool", shown.single().extras.getString("android.title"))
        assertTrue(shown.single().extras.getString("android.text")!!.startsWith("Kick-off at"))
    }
}
