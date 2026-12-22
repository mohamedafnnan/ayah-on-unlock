package com.example.verses

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.util.TypedValue
import android.widget.RemoteViews
import java.util.Date
import java.util.Locale

class PrayerWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        appWidgetIds.forEach { update(context, manager, it) }
    }

    companion object {
        fun refreshAll(context: Context) {
            val app = context.applicationContext
            val manager = AppWidgetManager.getInstance(app)
            val ids = manager.getAppWidgetIds(ComponentName(app, PrayerWidgetProvider::class.java))
            ids.forEach { update(app, manager, it) }
        }

        private fun update(context: Context, manager: AppWidgetManager, widgetId: Int) {
            val prefs = context.getSharedPreferences("wallpaper_settings", Context.MODE_PRIVATE)
            val views = RemoteViews(context.packageName, R.layout.widget_prayer_next)
            val light = prefs.getString("prayer_widget_style", "dark") == "light"
            val expanded = prefs.getString("prayer_widget_size", "compact") == "expanded"
            val variant = prefs.getString("prayer_widget_variant", "countdown") ?: "countdown"
            views.setInt(R.id.prayer_widget_root, "setBackgroundResource",
                if (light) R.drawable.widget_prayer_light_background else R.drawable.widget_verse_background)
            views.setTextColor(R.id.prayer_widget_heading, if (light) 0xFF5B685F.toInt() else 0xFFC8D9D0.toInt())
            views.setTextColor(R.id.prayer_widget_name, if (light) 0xFF1D493D.toInt() else Color.WHITE)
            views.setTextColor(R.id.prayer_widget_time, if (light) 0xFF202923.toInt() else 0xFFF4F6F1.toInt())
            views.setTextColor(R.id.prayer_widget_countdown, if (light) 0xFF5B685F.toInt() else 0xFFC8D9D0.toInt())
            views.setTextViewTextSize(R.id.prayer_widget_name, TypedValue.COMPLEX_UNIT_SP, if (expanded) 26f else 22f)
            val open = PendingIntent.getActivity(context, 9820 + widgetId, Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra("open_prayer_times", true)
            }, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            views.setOnClickPendingIntent(R.id.prayer_widget_root, open)
            val next = runCatching { PrayerSchedule.next(context) }.getOrNull()
            if (next == null) {
                views.setTextViewText(R.id.prayer_widget_name, "Set your location")
                views.setTextViewText(R.id.prayer_widget_time, "Open Prayer Times to begin")
                views.setViewVisibility(R.id.prayer_widget_countdown, android.view.View.GONE)
                views.setContentDescription(R.id.prayer_widget_root, "Open Prayer Times to set a location")
            } else {
                val formatted = TimeNumerals.format(context, next.time)
                views.setTextViewText(R.id.prayer_widget_name, "${prayerGlyph(next.name)}  ${next.name}")
                views.setTextViewText(R.id.prayer_widget_time, formatted)
                val showCountdown = variant == "countdown" && prefs.getBoolean("prayer_widget_countdown", true)
                views.setTextViewTextSize(R.id.prayer_widget_countdown, TypedValue.COMPLEX_UNIT_SP, if (expanded) 13f else 12f)
                if (showCountdown) {
                    val remainingMinutes = ((next.time.time - System.currentTimeMillis()).coerceAtLeast(0L) + 59_999L) / 60_000L
                    val countdown = if (remainingMinutes < 60) "About $remainingMinutes min" else "About ${remainingMinutes / 60}h ${remainingMinutes % 60}m"
                    views.setTextViewText(R.id.prayer_widget_countdown, countdown)
                    views.setViewVisibility(R.id.prayer_widget_countdown, android.view.View.VISIBLE)
                    views.setContentDescription(R.id.prayer_widget_root, "Next prayer ${next.name} at $formatted, $countdown")
                } else {
                    val schedule = if (variant == "schedule") {
                        PrayerSchedule.events(context).orEmpty()
                            .joinToString(" · ") { "${it.name} ${TimeNumerals.format(context, it.time)}" }
                    } else ""
                    views.setTextViewText(R.id.prayer_widget_countdown, if (variant == "schedule") schedule else "Time only")
                    views.setViewVisibility(R.id.prayer_widget_countdown, android.view.View.VISIBLE)
                }
                if (!showCountdown) views.setContentDescription(R.id.prayer_widget_root, "Next prayer ${next.name} at $formatted")
            }
            views.setTextViewText(R.id.prayer_widget_heading, when (variant) {
                "schedule" -> "PRAYER TIMES"
                "time" -> "PRAYER TIME"
                else -> "NEXT PRAYER"
            })
            manager.updateAppWidget(widgetId, views)
        }

        private fun prayerGlyph(name: String): String = when (name.lowercase(Locale.ROOT)) {
            "fajr" -> "☾"
            "dhuhr" -> "☀"
            "asr" -> "◷"
            "maghrib" -> "↘"
            "isha" -> "★"
            else -> "○"
        }
    }
}
