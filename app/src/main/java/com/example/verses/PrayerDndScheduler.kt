package com.example.verses

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import java.util.Calendar
import java.util.Date
import java.util.TimeZone

internal fun computeNextJummahStartMillis(
    nowMillis: Long,
    jummahTimeMinutes: Int,
    beforeMinutes: Int,
    timeZone: TimeZone = TimeZone.getDefault()
): Long {
    val safeJummahMinutes = jummahTimeMinutes.coerceIn(0, 23 * 60 + 59)
    val safeBeforeMinutes = beforeMinutes.coerceIn(0, 60)
    val calendar = Calendar.getInstance(timeZone).apply {
        timeInMillis = nowMillis
        set(Calendar.DAY_OF_WEEK, Calendar.FRIDAY)
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
        add(Calendar.MINUTE, safeJummahMinutes - safeBeforeMinutes)
        if (timeInMillis <= nowMillis) add(Calendar.DAY_OF_YEAR, 7)
    }
    return calendar.timeInMillis
}

internal fun computeJummahDurationMinutes(beforeMinutes: Int, afterMinutes: Int): Int =
    (beforeMinutes.coerceIn(0, 60) + afterMinutes.coerceIn(5, 120)).coerceIn(5, 180)

internal object PrayerDndScheduler {
    const val ACTION_START = "com.example.verses.action.START_PRAYER_DND"
    const val ACTION_END = "com.example.verses.action.END_PRAYER_DND"
    private const val REQUEST_START = 9840
    private const val REQUEST_END = 9841
    private const val PREFS = "wallpaper_settings"

    fun schedule(context: Context) {
        val app = context.applicationContext
        val alarmManager = app.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val start = pending(app, ACTION_START, REQUEST_START)
        val end = pending(app, ACTION_END, REQUEST_END)
        alarmManager.cancel(start)
        alarmManager.cancel(end)
        if (Build.VERSION.SDK_INT >= 23) {
            val notificationManager = app.getSystemService(NotificationManager::class.java)
            if (!notificationManager.isNotificationPolicyAccessGranted) return
        }
        val prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val now = Date()
        val tomorrow = Calendar.getInstance().apply { time = now; add(Calendar.DAY_OF_YEAR, 1) }.time
        val prayerCandidates = (PrayerSchedule.events(app, now).orEmpty() + PrayerSchedule.events(app, tomorrow).orEmpty())
            .filter { prefs.getBoolean("prayer_dnd_${it.name.lowercase()}", false) }
            .map { it.time.time to false }
        val beforeMinutes = prefs.getInt("jummah_dnd_before_minutes", 15).coerceIn(0, 60)
        val afterMinutes = prefs.getInt("jummah_dnd_after_minutes", 30).coerceIn(5, 120)
        val jummahCandidate = if (prefs.getBoolean("jummah_dnd_enabled", false)) {
            computeNextJummahStartMillis(
                nowMillis = now.time,
                jummahTimeMinutes = prefs.getInt("jummah_time_minutes", 13 * 60),
                beforeMinutes = beforeMinutes
            ) to true
        } else null
        val (trigger, isJummah) = (prayerCandidates + listOfNotNull(jummahCandidate))
            .filter { it.first > System.currentTimeMillis() }
            .minByOrNull { it.first } ?: return
        val durationMinutes = if (isJummah) {
            computeJummahDurationMinutes(beforeMinutes, afterMinutes)
        } else {
            prefs.getInt("prayer_dnd_duration_minutes", 20).coerceIn(5, 120)
        }
        val intent = Intent(app, PrayerDndReceiver::class.java).apply {
            action = ACTION_START
            putExtra("duration_minutes", durationMinutes)
            putExtra("restore_filter", NotificationManager.INTERRUPTION_FILTER_ALL)
        }
        val alarm = PendingIntent.getBroadcast(app, REQUEST_START, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, alarm)
    }

    fun scheduleEnd(context: Context, durationMinutes: Int, previousFilter: Int) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, PrayerDndReceiver::class.java).apply {
            action = ACTION_END
            putExtra("restore_filter", previousFilter)
        }
        val alarm = PendingIntent.getBroadcast(context, REQUEST_END, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + durationMinutes.coerceIn(5, 180) * 60_000L, alarm)
    }

    private fun pending(context: Context, action: String, requestCode: Int): PendingIntent =
        PendingIntent.getBroadcast(context, requestCode, Intent(context, PrayerDndReceiver::class.java).setAction(action), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
}

class PrayerDndReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (Build.VERSION.SDK_INT >= 23 && !manager.isNotificationPolicyAccessGranted) return
        if (intent.action == PrayerDndScheduler.ACTION_START) {
            if (manager.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL) {
                PrayerDndScheduler.schedule(context)
                return
            }
            val previous = manager.currentInterruptionFilter
            manager.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALARMS)
            PrayerDndScheduler.scheduleEnd(context, intent.getIntExtra("duration_minutes", 20), previous)
        } else if (intent.action == PrayerDndScheduler.ACTION_END) {
            if (manager.currentInterruptionFilter == NotificationManager.INTERRUPTION_FILTER_ALARMS) {
                manager.setInterruptionFilter(intent.getIntExtra("restore_filter", NotificationManager.INTERRUPTION_FILTER_ALL))
            }
            PrayerDndScheduler.schedule(context)
        }
    }
}
