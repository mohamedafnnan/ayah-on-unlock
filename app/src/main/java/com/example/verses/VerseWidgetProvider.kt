package com.example.verses

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.os.Build
import android.util.Log
import android.widget.RemoteViews
import org.json.JSONArray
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
        private val worker = Executors.newSingleThreadExecutor()
        private val cacheLock = Any()
        @Volatile private var cachedCatalog: List<CatalogAyah>? = null
        @Volatile private var cachedMalayalam: Map<String, String>? = null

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
            val catalog = catalog(context)
            val candidates = eligibleVerses(catalog, prefs)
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
            val matching = VerseCatalog.filter(catalog, topic, selectedSurahs).ifEmpty { catalog }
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
            val translation = if (malayalam) {
                malayalamTranslations(context)[verse.key] ?: verse.english
            } else {
                verse.english
            }.replace(Regex("\\s+"), " ").trim()
            val views = RemoteViews(context.packageName, layoutForWidget(manager, widgetId)).apply {
                setTextViewText(R.id.widget_arabic, verse.arabic)
                setTextViewText(R.id.widget_translation, translation)
                setTextViewText(R.id.widget_reference, verse.reference)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    setTextViewTextAppearance(
                        R.id.widget_translation,
                        if (malayalam) R.style.WidgetTranslationMalayalam else R.style.WidgetTranslationEnglish
                    )
                }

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

        private fun layoutForWidget(manager: AppWidgetManager, widgetId: Int): Int {
            val options = manager.getAppWidgetOptions(widgetId)
            val minimumWidth = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0)
            return if (minimumWidth >= 250) R.layout.widget_verse_wide else R.layout.widget_verse
        }

        private fun catalog(context: Context): List<CatalogAyah> = cachedCatalog ?: synchronized(cacheLock) {
            cachedCatalog ?: VerseCatalog.load(context.assets).also { cachedCatalog = it }
        }

        private fun malayalamTranslations(context: Context): Map<String, String> = cachedMalayalam ?: synchronized(cacheLock) {
            cachedMalayalam ?: run {
                val chapters = JSONArray(context.assets.open("malayalam_translation.json").bufferedReader().use { it.readText() })
                val values = buildMap {
                    for (chapterIndex in 0 until chapters.length()) {
                        val chapter = chapters.getJSONObject(chapterIndex)
                        val chapterNumber = chapter.getInt("id")
                        val ayahs = chapter.getJSONArray("verses")
                        for (ayahIndex in 0 until ayahs.length()) {
                            val ayah = ayahs.getJSONObject(ayahIndex)
                            put("$chapterNumber:${ayah.getInt("id")}", ayah.getString("translation"))
                        }
                    }
                }
                values.also { cachedMalayalam = it }
            }
        }

        private fun widgetVerseKey(widgetId: Int): String = "$WIDGET_VERSE_PREFIX$widgetId"
    }
}
