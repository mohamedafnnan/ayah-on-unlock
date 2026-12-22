package com.example.verses

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.util.Log
import android.widget.RemoteViews
import java.util.concurrent.Executors
import kotlin.random.Random

class VerseWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        val pendingResult = goAsync()
        worker.execute {
            try {
                appWidgetIds.forEach { widgetId ->
                    val verse = chooseVerse(context, widgetId, rotate = true)
                    render(context, manager, widgetId, verse)
                }
            } catch (error: Exception) {
                Log.e(TAG, "Unable to update verse widget", error)
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        manager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: android.os.Bundle
    ) {
        super.onAppWidgetOptionsChanged(context, manager, appWidgetId, newOptions)
        val pendingResult = goAsync()
        worker.execute {
            try {
                render(context, manager, appWidgetId, chooseVerse(context, appWidgetId, rotate = false))
            } catch (error: Exception) {
                Log.e(TAG, "Unable to resize verse widget", error)
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        val editor = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
        appWidgetIds.forEach { editor.remove(widgetVerseKey(it)) }
        editor.apply()
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_NEW_AYAH) {
            super.onReceive(context, intent)
            return
        }
        val widgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return
        val pendingResult = goAsync()
        worker.execute {
            try {
                val manager = AppWidgetManager.getInstance(context)
                render(context, manager, widgetId, chooseVerse(context, widgetId, rotate = true))
            } catch (error: Exception) {
                Log.e(TAG, "Unable to refresh verse widget", error)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private const val TAG = "VerseWidgetProvider"
        private const val PREFS_NAME = "wallpaper_settings"
        private const val ACTION_NEW_AYAH = "com.example.verses.action.NEW_WIDGET_AYAH"
        private const val WIDGET_VERSE_PREFIX = "widget_verse_current_"
        private val PUNISHMENT_ONLY_TOPIC = setOf("Divine Punishment")
        private val worker = Executors.newSingleThreadExecutor()

        /** Refresh widget content after app preference changes without rotating a valid current widget verse. */
        fun refreshAll(context: Context) {
            val appContext = context.applicationContext
            val manager = AppWidgetManager.getInstance(appContext)
            val ids = manager.getAppWidgetIds(ComponentName(appContext, VerseWidgetProvider::class.java))
            if (ids.isEmpty()) return
            worker.execute {
                ids.forEach { widgetId ->
                    runCatching {
                        render(appContext, manager, widgetId, chooseVerse(appContext, widgetId, rotate = false))
                    }.onFailure { Log.e(TAG, "Unable to refresh widget after preference change", it) }
                }
            }
        }

        private fun chooseVerse(context: Context, widgetId: Int, rotate: Boolean): CatalogAyah {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val dataset = QuranDataRepository.loadBlocking(context)
            val candidates = eligibleVerses(dataset.verses, prefs)
            val key = widgetVerseKey(widgetId)
            val currentKey = prefs.getString(key, null)
            val current = candidates.firstOrNull { it.key == currentKey }
            val selected = if (!rotate && current != null) {
                current
            } else {
                val pool = candidates.filter { it.key != currentKey }.ifEmpty { candidates }
                pool[Random.nextInt(pool.size)]
            }
            if (selected.key != currentKey) prefs.edit().putString(key, selected.key).apply()
            return selected
        }

        private fun eligibleVerses(catalog: List<CatalogAyah>, prefs: SharedPreferences): List<CatalogAyah> {
            val topic = prefs.getString("topic_filter", "all") ?: "all"
            val rawSurahs = prefs.getString("selected_surahs", "all") ?: "all"
            val parsedSurahs = rawSurahs.split(',').mapNotNull { it.toIntOrNull() }.toSet()
            val selectedSurahs = if (rawSurahs == "all" || parsedSurahs.isEmpty()) null else parsedSurahs
            val baseMatching = VerseCatalog.filter(catalog, topic, selectedSurahs).ifEmpty { catalog }
            val excludePunishmentOnly = prefs.getBoolean("exclude_punishment_only_wallpaper", false)
            val matching = if (excludePunishmentOnly) {
                baseMatching.filterNot { it.topics == PUNISHMENT_ONLY_TOPIC }.ifEmpty { baseMatching }
            } else baseMatching
            if (!prefs.getBoolean("favorites_only", false)) return matching
            val favorites = prefs.getStringSet("favorite_ayahs", emptySet())?.toSet() ?: emptySet()
            val favoriteMatches = matching.filter { it.key in favorites }
            if (favoriteMatches.isNotEmpty()) return favoriteMatches
            prefs.edit().putBoolean("favorites_only", false).apply()
            return matching
        }

        private fun render(context: Context, manager: AppWidgetManager, widgetId: Int, verse: CatalogAyah) {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val malayalam = prefs.getString("translation_language", "english") == "malayalam"
            val light = prefs.getString("verse_widget_style", "dark") == "light"
            val dataset = QuranDataRepository.loadBlocking(context)
            val translation = if (malayalam) {
                dataset.malayalam[verse.key]?.translation?.takeIf { it.isNotBlank() } ?: verse.english
            } else {
                verse.english
            }.replace(Regex("\\s+"), " ").trim()
            val views = RemoteViews(context.packageName, layoutForWidget(manager, widgetId, malayalam)).apply {
                setInt(
                    R.id.widget_root,
                    "setBackgroundResource",
                    if (light) R.drawable.widget_prayer_light_background else R.drawable.widget_verse_background
                )
                setTextColor(R.id.widget_heading, if (light) 0xFF5B685F.toInt() else 0xFFC8D9D0.toInt())
                setTextColor(R.id.widget_arabic, if (light) 0xFF17231F.toInt() else 0xFFFFFFFF.toInt())
                setTextColor(R.id.widget_translation, if (light) 0xFF4A5750.toInt() else 0xFFEAF0EC.toInt())
                setTextColor(R.id.widget_reference, if (light) 0xFF123D35.toInt() else 0xFF89D5B5.toInt())

                setTextViewText(R.id.widget_arabic, verse.arabic)
                setTextViewText(R.id.widget_translation, translation)
                setTextViewText(R.id.widget_reference, verse.reference)

                val refreshIntent = Intent(context, VerseWidgetProvider::class.java).apply {
                    action = ACTION_NEW_AYAH
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                }
                val refreshPendingIntent = PendingIntent.getBroadcast(
                    context,
                    widgetId,
                    refreshIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                setOnClickPendingIntent(R.id.widget_new_ayah, refreshPendingIntent)

                val openAppIntent = Intent(context, MainActivity::class.java)
                val openAppPendingIntent = PendingIntent.getActivity(
                    context,
                    widgetId,
                    openAppIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                setOnClickPendingIntent(R.id.widget_root, openAppPendingIntent)
            }
            manager.updateAppWidget(widgetId, views)
        }

        private fun layoutForWidget(manager: AppWidgetManager, widgetId: Int, malayalam: Boolean): Int {
            val options = manager.getAppWidgetOptions(widgetId)
            val minimumWidth = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0)
            val wide = minimumWidth >= 250
            return when {
                wide && malayalam -> R.layout.widget_verse_wide_malayalam
                wide -> R.layout.widget_verse_wide
                malayalam -> R.layout.widget_verse_malayalam
                else -> R.layout.widget_verse
            }
        }

        private fun widgetVerseKey(widgetId: Int): String = "$WIDGET_VERSE_PREFIX$widgetId"
    }
}
