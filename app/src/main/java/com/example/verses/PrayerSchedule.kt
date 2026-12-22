package com.example.verses

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioManager
import android.os.Build
import android.provider.Settings
import com.batoulapps.adhan.CalculationMethod
import com.batoulapps.adhan.HighLatitudeRule
import java.util.Calendar
import java.util.Date

internal data class PrayerEvent(val name: String, val time: Date)

/** Centralized offset-aware schedule used by app, reminders, and the prayer widget. */
internal object PrayerSchedule {
    private val prayerNames = listOf("Fajr", "Dhuhr", "Asr", "Maghrib", "Isha")
    fun offsetKey(name: String) = "prayer_offset_${name.lowercase()}_minutes"

    fun events(context: Context, date: Date = Date()): List<PrayerEvent>? {
        val prefs = context.getSharedPreferences("wallpaper_settings", Context.MODE_PRIVATE)
        val latitude = prefs.getString("prayer_latitude", null)?.toDoubleOrNull() ?: return null
        val longitude = prefs.getString("prayer_longitude", null)?.toDoubleOrNull() ?: return null
        if (latitude !in -90.0..90.0 || longitude !in -180.0..180.0) return null
        val method = runCatching { CalculationMethod.valueOf(prefs.getString("prayer_calculation_method", "MUSLIM_WORLD_LEAGUE") ?: "MUSLIM_WORLD_LEAGUE") }
            .getOrDefault(CalculationMethod.MUSLIM_WORLD_LEAGUE)
        val rule = runCatching { HighLatitudeRule.valueOf(prefs.getString("prayer_high_latitude_rule", "MIDDLE_OF_THE_NIGHT") ?: "MIDDLE_OF_THE_NIGHT") }
            .getOrDefault(HighLatitudeRule.MIDDLE_OF_THE_NIGHT)
        val times = PrayerTimesCalculator.calculate(latitude, longitude, date, method,
            prefs.getBoolean("prayer_hanafi_asr", false), rule)
        val raw = listOf(times.fajr, times.dhuhr, times.asr, times.maghrib, times.isha)
        return prayerNames.zip(raw).map { (name, time) ->
            val offset = prefs.getInt(offsetKey(name), 0).coerceIn(-30, 30)
            PrayerEvent(name, Date(time.time + offset * 60_000L))
        }
    }

    fun next(context: Context, now: Date = Date()): PrayerEvent? {
        events(context, now)?.filter { it.time.after(now) }?.minByOrNull { it.time.time }?.let { return it }
        val tomorrow = Calendar.getInstance().apply { time = now; add(Calendar.DAY_OF_YEAR, 1) }.time
        return events(context, tomorrow)?.minByOrNull { it.time.time }
    }

    /** Returns a prayer only while its valid time window is open; Fajr ends at sunrise. */
    fun currentName(context: Context, now: Date = Date()): String? {
        val prefs = context.getSharedPreferences("wallpaper_settings", Context.MODE_PRIVATE)
        val latitude = prefs.getString("prayer_latitude", null)?.toDoubleOrNull() ?: return null
        val longitude = prefs.getString("prayer_longitude", null)?.toDoubleOrNull() ?: return null
        if (latitude !in -90.0..90.0 || longitude !in -180.0..180.0) return null
        val method = runCatching {
            CalculationMethod.valueOf(prefs.getString("prayer_calculation_method", "MUSLIM_WORLD_LEAGUE") ?: "MUSLIM_WORLD_LEAGUE")
        }.getOrDefault(CalculationMethod.MUSLIM_WORLD_LEAGUE)
        val rule = runCatching {
            HighLatitudeRule.valueOf(prefs.getString("prayer_high_latitude_rule", "MIDDLE_OF_THE_NIGHT") ?: "MIDDLE_OF_THE_NIGHT")
        }.getOrDefault(HighLatitudeRule.MIDDLE_OF_THE_NIGHT)
        val today = Calendar.getInstance().apply { time = now }
        for (dayOffset in -1..0) {
            val day = (today.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, dayOffset) }.time
            val tomorrow = Calendar.getInstance().apply { time = day; add(Calendar.DAY_OF_YEAR, 1) }.time
            val dayEvents = events(context, day) ?: continue
            val nextFajr = events(context, tomorrow)?.firstOrNull { it.name == "Fajr" }?.time ?: continue
            val times = runCatching {
                PrayerTimesCalculator.calculate(latitude, longitude, day, method, prefs.getBoolean("prayer_hanafi_asr", false), rule)
            }.getOrNull() ?: continue
            val byName = dayEvents.associate { it.name to it.time }
            val windows = listOf(
                Triple("Fajr", byName["Fajr"], times.sunrise),
                Triple("Dhuhr", byName["Dhuhr"], byName["Asr"]),
                Triple("Asr", byName["Asr"], byName["Maghrib"]),
                Triple("Maghrib", byName["Maghrib"], byName["Isha"]),
                Triple("Isha", byName["Isha"], nextFajr)
            )
            windows.firstOrNull { (_, start, end) ->
                start != null && end != null && now.time >= start.time && now.time < end.time
            }?.let { return it.first }
        }
        return null
    }
}

internal object PrayerReminderScheduler {
    const val ACTION_REMINDER = "com.example.verses.action.PRAYER_REMINDER"
    const val ACTION_RESTORE_VOLUME = "com.example.verses.action.RESTORE_ALARM_VOLUME"
    private const val REQUEST_CODE = 9817
    private const val RESTORE_REQUEST_CODE = 9821
    private const val SILENT_CHANNEL = "prayer_reminders_silent"
    private const val PREFS = "wallpaper_settings"

    fun schedule(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pending = pendingIntent(context)
        alarmManager.cancel(pending)
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (!prefs.getBoolean("prayer_reminders_enabled", false)) return
        val now = Date()
        val tomorrow = Calendar.getInstance().apply { time = now; add(Calendar.DAY_OF_YEAR, 1) }.time
        val next = (PrayerSchedule.events(context, now).orEmpty() + PrayerSchedule.events(context, tomorrow).orEmpty())
            .map { event ->
                val lead = prefs.getInt(leadKey(event.name), 0).coerceIn(0, 60)
                Triple(event, lead, event.time.time - lead * 60_000L)
            }
            .filter { (event, _, trigger) -> trigger > now.time && prefs.getBoolean("prayer_reminder_${event.name.lowercase()}", true) }
            .minByOrNull { it.third } ?: return
        val intent = Intent(context, PrayerReminderReceiver::class.java).apply {
            action = ACTION_REMINDER
            putExtra("prayer_name", next.first.name)
            putExtra("prayer_time", next.first.time.time)
            putExtra("trigger_time", next.third)
            putExtra("lead_minutes", next.second)
        }
        val alarm = PendingIntent.getBroadcast(context, REQUEST_CODE, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.third, alarm)
    }

    fun leadKey(name: String) = "prayer_reminder_lead_${name.lowercase()}"

    fun cancel(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarmManager.cancel(pendingIntent(context))
    }

    private fun pendingIntent(context: Context) = PendingIntent.getBroadcast(context, REQUEST_CODE,
        Intent(context, PrayerReminderReceiver::class.java).setAction(ACTION_REMINDER),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    fun postNotification(context: Context, name: String, leadMinutes: Int) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val soundEnabled = prefs.getBoolean("prayer_reminder_sound", true)
        val savedTone = prefs.getString("prayer_tone_${name.lowercase()}", "DEFAULT") ?: "DEFAULT"
        val vibrateOnly = savedTone == "VIBRATE"
        val tone = when {
            savedTone == "SILENT" || vibrateOnly -> null
            savedTone == "DEFAULT" || savedTone.isBlank() -> Settings.System.DEFAULT_NOTIFICATION_URI
            else -> runCatching { android.net.Uri.parse(savedTone) }.getOrNull() ?: Settings.System.DEFAULT_NOTIFICATION_URI
        }
        val audible = soundEnabled && tone != null && !vibrateOnly
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = when {
            vibrateOnly -> soundChannelId(name, "vibrate")
            !audible -> SILENT_CHANNEL
            else -> soundChannelId(name, tone?.toString() ?: "silent")
        }
        if (Build.VERSION.SDK_INT >= 26) {
            val channelPrefix = "prayer_${name.lowercase()}_"
            manager.notificationChannels
                .filter { it.id.startsWith(channelPrefix) && it.id != channel }
                .forEach { manager.deleteNotificationChannel(it.id) }
            manager.createNotificationChannel(NotificationChannel(SILENT_CHANNEL, "Prayer reminders · silent", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Silent prayer reminders"
                setSound(null, null)
            })
            if (audible || vibrateOnly) manager.createNotificationChannel(NotificationChannel(channel, "$name prayer reminders", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Prayer reminder tone; Android notification settings remain in control"
                setSound(if (audible) tone else null, AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build())
                enableVibration(vibrateOnly)
                if (vibrateOnly) vibrationPattern = longArrayOf(0L, 260L, 180L, 260L)
            })
        }
        val canPost = Build.VERSION.SDK_INT < 33 || context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) == android.content.pm.PackageManager.PERMISSION_GRANTED
        val channelCanSound = if (Build.VERSION.SDK_INT >= 26) manager.getNotificationChannel(channel)?.let { it.importance >= NotificationManager.IMPORTANCE_DEFAULT && it.sound != null } == true else audible
        if (canPost && manager.areNotificationsEnabled() && audible && channelCanSound && prefs.getBoolean("prayer_alarm_volume_override", false)) {
            boostAlarmVolumeTemporarily(context, prefs)
        }
        val openApp = PendingIntent.getActivity(context, 9818, Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val text = if (leadMinutes > 0) "$name begins in $leadMinutes minute${if (leadMinutes == 1) "" else "s"}." else "It’s time for $name, based on your saved location and settings."
        val builder = if (Build.VERSION.SDK_INT >= 26) android.app.Notification.Builder(context, channel)
            else android.app.Notification.Builder(context)
        if (Build.VERSION.SDK_INT < 26) {
            builder.setSound(if (audible) tone else null)
            builder.setVibrate(if (vibrateOnly) longArrayOf(0L, 260L, 180L, 260L) else null)
        }
        val notification = builder.setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(if (leadMinutes > 0) "$name reminder" else "$name time")
            .setContentText(text).setContentIntent(openApp).setAutoCancel(true).build()
        if (canPost && manager.areNotificationsEnabled()) manager.notify(9819, notification)
    }

    private fun soundChannelId(name: String, tone: String) =
        "prayer_${name.lowercase()}_${tone.hashCode().toUInt().toString(16)}"

    private fun boostAlarmVolumeTemporarily(context: Context, prefs: android.content.SharedPreferences) {
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        restoreVolumeIfNeeded(context)
        val previous = audio.getStreamVolume(AudioManager.STREAM_ALARM)
        val maximum = audio.getStreamMaxVolume(AudioManager.STREAM_ALARM).coerceAtLeast(1)
        val percent = prefs.getInt("prayer_alarm_volume_percent", 50).coerceIn(1, 100)
        val target = ((maximum * percent + 50) / 100).coerceIn(1, maximum)
        prefs.edit().putInt("prayer_alarm_previous_volume", previous).putInt("prayer_alarm_target_volume", target)
            .putBoolean("prayer_alarm_volume_pending_restore", true).apply()
        val changed = runCatching { audio.setStreamVolume(AudioManager.STREAM_ALARM, target, 0) }.isSuccess
        if (!changed) {
            prefs.edit().remove("prayer_alarm_previous_volume").remove("prayer_alarm_target_volume")
                .putBoolean("prayer_alarm_volume_pending_restore", false).apply()
            return
        }
        val restore = PendingIntent.getBroadcast(context, RESTORE_REQUEST_CODE,
            Intent(context, PrayerReminderReceiver::class.java).setAction(ACTION_RESTORE_VOLUME),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        (context.getSystemService(Context.ALARM_SERVICE) as AlarmManager).setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + 15_000L, restore)
    }

    fun restoreVolumeIfNeeded(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (!prefs.getBoolean("prayer_alarm_volume_pending_restore", false)) return
        val previous = prefs.getInt("prayer_alarm_previous_volume", -1)
        if (previous >= 0) {
            val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            val current = audio.getStreamVolume(AudioManager.STREAM_ALARM)
            val target = prefs.getInt("prayer_alarm_target_volume", -1)
            if (target < 0 || current == target) {
                val restored = runCatching { audio.setStreamVolume(AudioManager.STREAM_ALARM, previous.coerceIn(0, audio.getStreamMaxVolume(AudioManager.STREAM_ALARM)), 0) }.isSuccess
                if (!restored) return
            }
        }
        prefs.edit().remove("prayer_alarm_previous_volume").remove("prayer_alarm_target_volume")
            .putBoolean("prayer_alarm_volume_pending_restore", false).apply()
        val restore = PendingIntent.getBroadcast(context, RESTORE_REQUEST_CODE,
            Intent(context, PrayerReminderReceiver::class.java).setAction(ACTION_RESTORE_VOLUME),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        (context.getSystemService(Context.ALARM_SERVICE) as AlarmManager).cancel(restore)
    }
}

class PrayerReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == PrayerReminderScheduler.ACTION_RESTORE_VOLUME) {
            PrayerReminderScheduler.restoreVolumeIfNeeded(context)
            return
        }
        if (intent.action != PrayerReminderScheduler.ACTION_REMINDER) return
        val triggerTime = intent.getLongExtra("trigger_time", 0L)
        val name = intent.getStringExtra("prayer_name").orEmpty()
        if (name.isNotBlank() && triggerTime <= System.currentTimeMillis() + 60_000L && triggerTime >= System.currentTimeMillis() - 2 * 60 * 60_000L) {
            PrayerReminderScheduler.postNotification(context, name, intent.getIntExtra("lead_minutes", 0))
        }
        PrayerWidgetProvider.refreshAll(context)
        PrayerReminderScheduler.schedule(context)
    }
}

class PrayerScheduleChangeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED || intent.action == Intent.ACTION_TIME_CHANGED || intent.action == Intent.ACTION_TIMEZONE_CHANGED) {
            PrayerReminderScheduler.restoreVolumeIfNeeded(context)
            PrayerReminderScheduler.schedule(context)
            PrayerDndScheduler.schedule(context)
            PrayerWidgetProvider.refreshAll(context)
        }
    }
}
