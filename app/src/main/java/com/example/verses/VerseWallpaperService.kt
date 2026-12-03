package com.example.verses

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.util.Log
import android.os.Handler
import android.os.Looper
import android.service.wallpaper.WallpaperService
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristic
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import android.view.SurfaceHolder
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

private const val TAG = "VerseWallpaperService"
private const val CAROUSEL_PAGE_INTERVAL_MS = 8_000L
private const val CAROUSEL_LINES_PER_PAGE = 4

class VerseWallpaperService : WallpaperService() {
    override fun onCreateEngine(): Engine = VerseEngine()

    private inner class VerseEngine : Engine() {
        private var visible = false
        private var currentVerse: Verse? = null
        private var verses: List<Verse> = emptyList()
        private var malayalamTranslations: Map<Pair<Int, Int>, String> = emptyMap()
        private val malayalamTypeface by lazy { resources.getFont(R.font.noto_sans_malayalam) }
        private val random = Random(System.currentTimeMillis())
        private val handler = Handler(Looper.getMainLooper())
        private val wallpaperPreferences by lazy { getSharedPreferences("wallpaper_settings", MODE_PRIVATE) }
        private var translationPageIndex = 0
        private var translationPageCount = 1
        private val settingsChangedRunnable = object : Runnable {
            override fun run() {
                if (!visible) return
                refreshVerseIfDue()
                drawFrame()
                scheduleRefresh()
            }
        }
        private val settingsListener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { prefs, key ->
            if (key == "last_ayah_key" || key == "last_ayah_refresh_ms") return@OnSharedPreferenceChangeListener
            if (key == "force_refresh" && !prefs.getBoolean("force_refresh", false)) return@OnSharedPreferenceChangeListener
            if (!visible) return@OnSharedPreferenceChangeListener
            handler.removeCallbacks(settingsChangedRunnable)
            handler.postDelayed(settingsChangedRunnable, 60L)
        }
        private var settingsListenerRegistered = false
        private val refreshRunnable = object : Runnable {
            override fun run() {
                if (!visible) return
                refreshVerseIfDue(force = true)
                drawFrame()
                scheduleRefresh()
            }
        }
        private val carouselRunnable = object : Runnable {
            override fun run() {
                if (!visible) return
                if (translationPageCount > 1 && getSharedPreferences("wallpaper_settings", MODE_PRIVATE)
                        .getBoolean("ayah_carousel", true)
                ) {
                    translationPageIndex = (translationPageIndex + 1) % translationPageCount
                    drawFrame()
                } else {
                    scheduleCarouselAdvance()
                }
            }
        }

        override fun onVisibilityChanged(visible: Boolean) {
            val enteringVisibility = visible && !this.visible
            this.visible = visible
            if (visible) {
                if (enteringVisibility) refreshVerseIfDue(visibilityEntry = true)
                drawFrame()
                scheduleRefresh()
            } else {
                cancelScheduledWork()
            }
        }

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            super.onSurfaceChanged(holder, format, width, height)
            if (visible) drawFrame()
        }

        override fun onSurfaceCreated(holder: SurfaceHolder) {
            super.onSurfaceCreated(holder)
            if (!settingsListenerRegistered) {
                wallpaperPreferences.registerOnSharedPreferenceChangeListener(settingsListener)
                settingsListenerRegistered = true
            }
            loadVerses()
            restoreCurrentVerse()
            refreshVerseIfDue()
            drawFrame()
            if (visible) scheduleRefresh()
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            visible = false
            cancelScheduledWork()
            super.onSurfaceDestroyed(holder)
        }

        override fun onDestroy() {
            cancelScheduledWork()
            handler.removeCallbacks(settingsChangedRunnable)
            if (settingsListenerRegistered) {
                wallpaperPreferences.unregisterOnSharedPreferenceChangeListener(settingsListener)
                settingsListenerRegistered = false
            }
            super.onDestroy()
        }

        private fun loadVerses() {
            if (verses.isEmpty()) {
                val text = assets.open("verses.json").bufferedReader().use { it.readText() }
                val explanations = runCatching {
                    assets.open("ayah_explanations.json").bufferedReader().use { JSONObject(it.readText()) }
                }.getOrElse { JSONObject() }
                val topicIndex = runCatching {
                    JSONObject(assets.open("ayah_topics.json").bufferedReader().use { it.readText() })
                }.getOrElse {
                    Log.w(TAG, "Ayah topic data is unavailable; topic-filtered selection may be empty", it)
                    JSONObject()
                }
                val array = JSONArray(text)
                verses = (0 until array.length()).map { index ->
                    val item = array.getJSONObject(index)
                    val location = item.optString("ref").substringAfterLast(' ').split(':')
                    val chapterNumber = location.getOrNull(0)?.toIntOrNull()
                        ?: error("Invalid chapter coordinate in verse reference: ${item.optString("ref")}")
                    val referenceAyah = location.getOrNull(1)?.toIntOrNull()
                        ?: error("Invalid ayah coordinate in verse reference: ${item.optString("ref")}")
                    val ayahNumber = item.optInt("ayah")
                    check(referenceAyah == ayahNumber) { "Verse reference and ayah field disagree" }
                    val wordsJson = item.optJSONArray("words") ?: JSONArray()
                    val words = (0 until wordsJson.length()).map { wordIndex ->
                        val word = wordsJson.getJSONObject(wordIndex)
                        Word(word.optString("ar"), word.optString("en"), word.optString("tr"))
                    }
                    val topicJson = topicIndex.optJSONArray("$chapterNumber:$ayahNumber") ?: JSONArray()
                    val topics = (0 until topicJson.length()).map { topicJson.optString(it) }.toSet()
                    Verse(
                        arabic = item.optString("ar"),
                        english = item.optString("en"),
                        surah = item.optString("surah"),
                        chapterNumber = chapterNumber,
                        surahMeaning = item.optString("surahMeaning"),
                        ayah = ayahNumber,
                        context = item.optString("context"),
                        explanation = explanations.optString("${item.optString("surah")}|$ayahNumber", ""),
                        words = words,
                        topics = topics
                    )
                }
            }
            if (malayalamTranslations.isEmpty()) {
                malayalamTranslations = runCatching { loadMalayalamTranslations() }
                    .onFailure { Log.w(TAG, "Malayalam translation data is unavailable or invalid; using English when Malayalam is selected", it) }
                    .getOrDefault(emptyMap())
            }
        }

        private fun loadMalayalamTranslations(): Map<Pair<Int, Int>, String> {
            val array = JSONArray(assets.open("malayalam_translation.json").bufferedReader().use { it.readText() })
            check(array.length() == 114) { "Expected 114 Malayalam translation chapters" }
            val translations = HashMap<Pair<Int, Int>, String>(6236)
            for (chapterIndex in 0 until array.length()) {
                val chapterNumber = chapterIndex + 1
                val chapter = array.getJSONObject(chapterIndex)
                check(chapter.getInt("id") == chapterNumber) { "Malayalam chapter IDs are not sequential" }
                val ayahs = chapter.getJSONArray("verses")
                for (ayahIndex in 0 until ayahs.length()) {
                    val ayahNumber = ayahIndex + 1
                    val ayah = ayahs.getJSONObject(ayahIndex)
                    check(ayah.getInt("id") == ayahNumber) { "Malayalam ayah IDs are not sequential" }
                    val translation = ayah.getString("translation")
                    check(translation.isNotBlank()) { "Malayalam translation is blank at $chapterNumber:$ayahNumber" }
                    check(translations.put(chapterNumber to ayahNumber, translation) == null) {
                        "Duplicate Malayalam translation coordinate $chapterNumber:$ayahNumber"
                    }
                }
            }
            check(translations.size == 6236 && verses.size == 6236) { "Malayalam translation has an unexpected ayah count" }
            check(verses.all { translations.containsKey(it.chapterNumber to it.ayah) }) {
                "Malayalam translations do not align with the bundled Quran verses"
            }
            return translations
        }

        private fun restoreCurrentVerse() {
            val key = getSharedPreferences("wallpaper_settings", MODE_PRIVATE).getString("last_ayah_key", null)
            currentVerse = verses.firstOrNull { it.key == key }
        }

        private fun refreshVerseIfDue(force: Boolean = false, visibilityEntry: Boolean = false) {
            if (verses.isEmpty()) return
            val preferences = getSharedPreferences("wallpaper_settings", MODE_PRIVATE)
            val now = System.currentTimeMillis()
            val queuedReference = preferences.getString("next_ayah", null)
            if (visible && !queuedReference.isNullOrBlank()) {
                val queuedVerse = verses.firstOrNull { it.key == queuedReference }
                preferences.edit().remove("next_ayah").putBoolean("force_refresh", false).apply()
                if (queuedVerse != null) {
                    currentVerse = queuedVerse
                    translationPageIndex = 0
                    persistCurrentVerse(preferences, queuedVerse, now)
                    return
                }
                Log.w(TAG, "Queued verse reference is not present in bundled data: $queuedReference")
            }

            val topicId = preferences.getString("topic_filter", "all") ?: "all"
            val category = VerseTopicFilters.category(topicId)
            val surahSelection = preferences.getString("selected_surahs", "all") ?: "all"
            val parsedSurahs = surahSelection.split(',').mapNotNull { it.toIntOrNull() }.toSet()
            val selectedSurahs = if (surahSelection == "all" || parsedSurahs.isEmpty()) null else parsedSurahs
            val candidates = verses.filter { verse ->
                (selectedSurahs == null || verse.chapterNumber in selectedSurahs) &&
                    (category == null || verse.topics.any { it in category.tags })
            }

            val favorites = preferences.getStringSet("favorite_ayahs", emptySet())?.toSet() ?: emptySet()
            val favoritesOnly = preferences.getBoolean("favorites_only", false)
            var eligible = if (favoritesOnly) candidates.filter { it.key in favorites } else candidates
            if (eligible.isEmpty() && favoritesOnly) {
                Log.w(TAG, "No saved ayahs match the active filters; disabling favorites-only rotation")
                preferences.edit().putBoolean("favorites_only", false).apply()
                eligible = candidates
            }
            if (eligible.isEmpty()) {
                Log.w(TAG, "No ayahs match the stored filters; falling back to the complete bundled catalog")
                eligible = verses
            }

            val intervalMinutes = preferences.getInt("refresh_interval_minutes", 0).coerceIn(0, 1440)
            val lastRefresh = preferences.getLong("last_ayah_refresh_ms", 0L)
            val requestedRefresh = preferences.getBoolean("force_refresh", false)
            val intervalDue = intervalMinutes > 0 && (lastRefresh <= 0L || now - lastRefresh >= intervalMinutes * 60_000L)
            val shouldRefresh = currentVerse == null || force || requestedRefresh || intervalDue ||
                (intervalMinutes == 0 && visibilityEntry)
            if (!shouldRefresh) return

            val pool = eligible.filter { it.key != currentVerse?.key }.ifEmpty { eligible }
            val chosen = pool[random.nextInt(pool.size)]
            currentVerse = chosen
            translationPageIndex = 0
            persistCurrentVerse(preferences, chosen, now)
        }

        private fun persistCurrentVerse(
            preferences: android.content.SharedPreferences,
            verse: Verse,
            timestamp: Long
        ) {
            preferences.edit()
                .putString("last_ayah_key", verse.key)
                .putLong("last_ayah_refresh_ms", timestamp)
                .putBoolean("force_refresh", false)
                .apply()
        }

        private fun scheduleRefresh() {
            handler.removeCallbacks(refreshRunnable)
            if (!visible) return
            val preferences = wallpaperPreferences
            val minutes = preferences
                .getInt("refresh_interval_minutes", 0).coerceIn(0, 1440)
            if (minutes > 0) {
                val intervalMs = minutes.toLong() * 60_000L
                val lastRefresh = preferences.getLong("last_ayah_refresh_ms", 0L)
                val remainingMs = if (lastRefresh <= 0L) intervalMs else (intervalMs - (System.currentTimeMillis() - lastRefresh)).coerceAtLeast(1L)
                handler.postDelayed(refreshRunnable, remainingMs)
            }
        }

        private fun scheduleCarouselAdvance() {
            handler.removeCallbacks(carouselRunnable)
            if (visible && translationPageCount > 1 && getSharedPreferences("wallpaper_settings", MODE_PRIVATE)
                    .getBoolean("ayah_carousel", true)
            ) {
                handler.postDelayed(carouselRunnable, CAROUSEL_PAGE_INTERVAL_MS)
            }
        }

        private fun cancelScheduledWork() {
            handler.removeCallbacks(refreshRunnable)
            handler.removeCallbacks(carouselRunnable)
            handler.removeCallbacks(settingsChangedRunnable)
        }

        private fun drawFrame() {
            val canvas = try { surfaceHolder.lockCanvas() } catch (_: Exception) { null } ?: return
            try { drawWallpaper(canvas, currentVerse) } finally { surfaceHolder.unlockCanvasAndPost(canvas) }
            scheduleCarouselAdvance()
        }

        private fun drawWallpaper(canvas: Canvas, verse: Verse?) {
            val width = canvas.width.toFloat()
            val height = canvas.height.toFloat()
            val scale = min(width, height) / 1080f
            val horizontalInset = min(width * 0.14f, max(width * 0.11f, 48f * scale)).toInt()
            val safeLeft = horizontalInset.toFloat()
            val safeRight = width - safeLeft
            val safeWidth = safeRight - safeLeft
            val safeTop = max(32f * scale, height * 0.04f)
            val safeBottom = height - max(48f * scale, height * 0.06f)
            val safeHeight = max(1f, safeBottom - safeTop)
            val center = (safeLeft + safeRight) / 2f
            val preferences = getSharedPreferences("wallpaper_settings", MODE_PRIVATE)
            val background = AppearanceColors.wallpaperBackground(preferences)
            val showArabic = preferences.getBoolean("show_arabic", true)
            val showTranslation = preferences.getBoolean("show_translation", true)
            val translationLanguage = preferences.getString("translation_language", "english")
            val showReference = preferences.getBoolean("show_reference", true)
            val minimalLayout = preferences.getBoolean("minimal_layout", false)
            val showWords = preferences.getBoolean("show_words", true) && !minimalLayout
            val showContext = preferences.getBoolean("show_context", true) && !minimalLayout
            val primaryText = AppearanceColors.primaryText(background)
            val secondaryText = AppearanceColors.secondaryText(background)
            val guideText = AppearanceColors.accent(background)

            canvas.drawColor(background)
            translationPageCount = 1
            if (verse == null) return
            val requestedMalayalam = translationLanguage == "malayalam"
            val malayalamText = if (requestedMalayalam) {
                malayalamTranslations[verse.chapterNumber to verse.ayah]
            } else null
            // If the bundled translation is malformed or missing, keep the wallpaper usable in English.
            val useMalayalam = requestedMalayalam && malayalamText != null
            val fullTranslationText = if (useMalayalam) {
                malayalamText!!.replace(Regex("\\s+"), " ").trim()
            } else {
                verse.english.replace(Regex("\\[\\d+\\]"), "").replace(Regex("\\s+"), " ").trim()
            }
            val canvasSave = canvas.save()
            try {
                // Measurement and placement use this same safe rectangle; clipping is only a final guard.
                canvas.clipRect(safeLeft, safeTop, safeRight, safeBottom)

                val arabicPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = primaryText
                    textSize = min(68f * scale, safeWidth / 8.8f)
                    typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
                    // StaticLayout applies its own alignment; CENTER here offsets every line a second time.
                    textAlign = Paint.Align.LEFT
                }
                val translationPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = secondaryText
                    textSize = min(if (useMalayalam) 26f * scale else 29f * scale, safeWidth / 19f)
                    typeface = if (useMalayalam) malayalamTypeface else Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                    textAlign = Paint.Align.LEFT
                }
                val translationPages = if (showTranslation && preferences.getBoolean("ayah_carousel", true)) {
                    paginateText(fullTranslationText, safeWidth, translationPaint, CAROUSEL_LINES_PER_PAGE)
                } else listOf(fullTranslationText)
                translationPageCount = translationPages.size
                if (translationPageIndex >= translationPageCount) translationPageIndex = 0
                val translationText = translationPages[translationPageIndex]
                val referencePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = secondaryText
                    textSize = max(15f * scale, 21f * scale)
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    textAlign = Paint.Align.LEFT
                }
                val explanationPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = secondaryText
                    textSize = min(22f * scale, safeWidth / 28f)
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                    textAlign = Paint.Align.LEFT
                    isSubpixelText = true
                }
                val themePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = secondaryText
                    textSize = 19f * scale
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                    textAlign = Paint.Align.LEFT
                    isSubpixelText = true
                }
                val themeLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = guideText
                    textSize = 13f * scale
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    textAlign = Paint.Align.LEFT
                }
                val pageIndicatorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = guideText
                    textSize = max(12f * scale, 14f * scale)
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                }
                val guidePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = guideText
                    textSize = max(15f * scale, 20f * scale)
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                }

                var arabicLayout = if (showArabic) {
                    buildAdaptiveCenteredLayout(
                        verse.arabic, safeWidth, arabicPaint, 2, 24f * scale, TextDirectionHeuristics.RTL
                    )
                } else null
                var translationLayout = if (showTranslation) {
                    buildAdaptiveCenteredLayout(
                        translationText,
                        safeWidth,
                        translationPaint,
                        if (translationPages.size > 1) CAROUSEL_LINES_PER_PAGE else if (useMalayalam) Int.MAX_VALUE else 5,
                        if (useMalayalam) 17f * scale else 15f * scale,
                        TextDirectionHeuristics.LTR
                    )
                } else null
                val explanation = verse.explanation.trim()
                val contextPadding = 14f * scale
                val explanationWidth = max(1f, safeWidth - contextPadding * 2f)
                val explanationLayout = if (showContext && explanation.isNotBlank()) {
                    buildCenteredLayout(explanation, explanationWidth, explanationPaint, TextDirectionHeuristics.LTR)
                } else null
                val themeText = verse.context.trim()
                    .replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
                    .let { if (it.endsWith(".")) it else "$it." }
                val themeLayout = if (showContext) {
                    buildCenteredLayout(themeText, explanationWidth, themePaint, TextDirectionHeuristics.LTR)
                } else null
                val wordLayout = if (showWords) fitWordCards(verse.words, safeWidth, safeHeight, scale, primaryText, secondaryText) else null
                val referenceText = "Surah ${verse.surah} · Ayah ${verse.ayah} · ${verse.surahMeaning}"
                val referenceLayout = if (showReference) {
                    buildCenteredLayout(referenceText, safeWidth, referencePaint, TextDirectionHeuristics.LTR)
                } else null
                val guideHeight = guidePaint.fontMetrics.bottom - guidePaint.fontMetrics.top
                val translationIndicatorHeight = if (translationPages.size > 1) {
                    pageIndicatorPaint.fontMetrics.bottom - pageIndicatorPaint.fontMetrics.top + 4f * scale
                } else 0f
                val themeLabelHeight = themeLabelPaint.fontMetrics.bottom - themeLabelPaint.fontMetrics.top
                val contextPanelGap = 10f * scale
                val themeTextGap = 5f * scale
                val contextPanelHeight = if (showContext) {
                    contextPadding * 2f + (explanationLayout?.let { themeLabelHeight + themeTextGap + it.height + contextPanelGap } ?: 0f) +
                        themeLabelHeight + themeTextGap + themeLayout!!.height
                } else 0f
                val gap = 18f * scale
                val titleGap = 8f * scale
                val contextHeadingGap = 8f * scale
                val cardGap = 12f * scale

                fun coreHeight(): Float = (arabicLayout?.height ?: 0).toFloat() +
                    (if (showArabic && showTranslation) gap else 0f) + (translationLayout?.height ?: 0).toFloat() +
                    translationIndicatorHeight

                // The complete Arabic and selected translation blocks outrank all optional sections.
                val minimumArabicSize = 18f * scale
                val minimumTranslationSize = if (useMalayalam) 17f * scale else 11f * scale
                while (coreHeight() > safeHeight &&
                    ((arabicLayout != null && arabicPaint.textSize > minimumArabicSize) ||
                        (translationLayout != null && translationPaint.textSize > minimumTranslationSize))
                ) {
                    if (arabicLayout != null && arabicPaint.textSize > minimumArabicSize) {
                        arabicPaint.textSize = max(minimumArabicSize, arabicPaint.textSize - 1.5f * scale)
                        arabicLayout = buildCenteredLayout(verse.arabic, safeWidth, arabicPaint, TextDirectionHeuristics.RTL)
                    }
                    if (translationLayout != null && translationPaint.textSize > minimumTranslationSize) {
                        translationPaint.textSize = max(minimumTranslationSize, translationPaint.textSize - 1f * scale)
                        translationLayout = buildCenteredLayout(
                            translationText, safeWidth, translationPaint, TextDirectionHeuristics.LTR
                        )
                    }
                }
                // Only for an extreme viewport: preserve every character rather than letting the safe-area clip hide text.
                while (coreHeight() > safeHeight) {
                    var reduced = false
                    if (arabicLayout != null && arabicPaint.textSize > 1f) {
                        arabicPaint.textSize = max(1f, arabicPaint.textSize * 0.9f)
                        arabicLayout = buildCenteredLayout(verse.arabic, safeWidth, arabicPaint, TextDirectionHeuristics.RTL)
                        reduced = true
                    }
                    if (translationLayout != null && translationPaint.textSize > 1f) {
                        translationPaint.textSize = max(1f, translationPaint.textSize * 0.9f)
                        translationLayout = buildCenteredLayout(
                            translationText, safeWidth, translationPaint, TextDirectionHeuristics.LTR
                        )
                        reduced = true
                    }
                    if (!reduced) break
                }

                var includeReference = showReference
                var includeWords = showWords
                var includeContext = showContext

                fun totalHeight(): Float {
                    var total = 0f
                    var hasSection = false
                    fun addSection(sectionHeight: Float) {
                        if (hasSection) total += gap
                        total += sectionHeight
                        hasSection = true
                    }
                    arabicLayout?.let { addSection(it.height.toFloat()) }
                    translationLayout?.let { addSection(it.height.toFloat() + translationIndicatorHeight) }
                    if (includeReference) addSection(referenceLayout!!.height.toFloat())
                    if (includeWords) addSection(titleGap + guideHeight + cardGap + wordLayout!!.height)
                    if (includeContext) addSection(titleGap + guideHeight + contextHeadingGap + contextPanelHeight)
                    return total
                }

                // Drop lower-priority optional content before reducing or losing either primary text block.
                if (totalHeight() > safeHeight) includeContext = false
                if (totalHeight() > safeHeight) includeWords = false
                if (totalHeight() > safeHeight) includeReference = false

                var y = safeTop + max(0f, (safeHeight - totalHeight()) / 2f)
                var hasSection = false
                fun beginSection() {
                    if (hasSection) y += gap
                    hasSection = true
                }
                fun drawLayoutAt(layout: StaticLayout, left: Float) {
                    val layoutSave = canvas.save()
                    try {
                        canvas.translate(left, y)
                        layout.draw(canvas)
                    } finally {
                        canvas.restoreToCount(layoutSave)
                    }
                }

                arabicLayout?.let {
                    beginSection()
                    drawLayoutAt(it, safeLeft)
                    y += it.height
                }
                translationLayout?.let {
                    beginSection()
                    drawLayoutAt(it, safeLeft)
                    y += it.height
                    if (translationPages.size > 1) {
                        y += 3f * scale
                        canvas.drawText("TRANSLATION  ${translationPageIndex + 1} / ${translationPages.size}", center,
                            y - pageIndicatorPaint.fontMetrics.top, pageIndicatorPaint)
                        y += translationIndicatorHeight - 3f * scale
                    }
                }
                if (includeReference) {
                    beginSection()
                    drawLayoutAt(referenceLayout!!, safeLeft)
                    y += referenceLayout.height
                }
                if (includeWords) {
                    beginSection()
                    y += titleGap
                    canvas.drawText("WORD BY WORD", center, y - guidePaint.fontMetrics.top, guidePaint)
                    y += guideHeight + cardGap
                    val wordSave = canvas.save()
                    try {
                        canvas.translate(safeLeft, y)
                        wordLayout!!.draw(canvas)
                    } finally {
                        canvas.restoreToCount(wordSave)
                    }
                    y += wordLayout!!.height
                }
                if (includeContext) {
                    beginSection()
                    y += titleGap
                    canvas.drawText("CONTEXT", center, y - guidePaint.fontMetrics.top, guidePaint)
                    y += guideHeight + contextHeadingGap
                    val panelTop = y
                    val panelRect = android.graphics.RectF(safeLeft, panelTop, safeRight, panelTop + contextPanelHeight)
                    val panelFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = AppearanceColors.contextPanel(background)
                    }
                    val panelOutline = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = guideText
                        style = Paint.Style.STROKE
                        strokeWidth = max(1f, scale)
                    }
                    canvas.drawRoundRect(panelRect, 14f * scale, 14f * scale, panelFill)
                    canvas.drawRoundRect(panelRect, 14f * scale, 14f * scale, panelOutline)
                    y += contextPadding
                    explanationLayout?.let {
                        canvas.drawText("AYAH EXPLANATION", safeLeft + contextPadding, y - themeLabelPaint.fontMetrics.top, themeLabelPaint)
                        y += themeLabelHeight + themeTextGap
                        drawLayoutAt(it, safeLeft + contextPadding)
                        y += it.height + contextPanelGap
                    }
                    canvas.drawText("SURAH-WIDE THEME", safeLeft + contextPadding, y - themeLabelPaint.fontMetrics.top, themeLabelPaint)
                    y += themeLabelHeight + themeTextGap
                    drawLayoutAt(themeLayout!!, safeLeft + contextPadding)
                    y = panelTop + contextPanelHeight
                }
            } finally {
                canvas.restoreToCount(canvasSave)
            }
        }

        private fun fitWordCards(words: List<Word>, width: Float, height: Float, scale: Float, primaryText: Int, secondaryText: Int): WordCardLayout {
            var size = min(23f * scale, width / 20f)
            val minimumSize = 10f * scale
            var layout = buildWordCards(words, width, size, scale, primaryText, secondaryText)
            val maxHeight = height * 0.34f
            while (layout.height > maxHeight && size > minimumSize) {
                size = max(minimumSize, size - 0.75f * scale)
                layout = buildWordCards(words, width, size, scale, primaryText, secondaryText)
            }
            return layout
        }

        private fun paginateText(text: String, width: Float, paint: TextPaint, maxLines: Int): List<String> {
            if (text.isBlank()) return listOf(text)
            val layout = buildCenteredLayout(text, width, paint, TextDirectionHeuristics.LTR)
            if (layout.lineCount <= maxLines) return listOf(text)
            val pages = mutableListOf<String>()
            var firstLine = 0
            while (firstLine < layout.lineCount) {
                val lastLine = min(layout.lineCount - 1, firstLine + maxLines - 1)
                val start = layout.getLineStart(firstLine).coerceIn(0, text.length)
                val end = layout.getLineEnd(lastLine).coerceIn(start, text.length)
                val page = text.substring(start, end).trim()
                if (page.isNotEmpty()) pages.add(page)
                firstLine = lastLine + 1
            }
            return pages.ifEmpty { listOf(text) }
        }

        private fun buildWordCards(words: List<Word>, width: Float, size: Float, scale: Float, primaryText: Int, secondaryText: Int): WordCardLayout {
            val arabicPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = primaryText
                textSize = size * 1.22f
                typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
                textAlign = Paint.Align.CENTER
            }
            val englishPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = secondaryText
                textSize = size * 0.82f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                textAlign = Paint.Align.CENTER
            }
            val gap = 12f * scale
            val cellHeight = max(64f * scale, size * 3.5f)
            val textWidth = max(1f, width - 32f * scale)
            val widestArabic = words.maxOfOrNull { arabicPaint.measureText(it.arabic) } ?: 0f
            val widestEnglish = words.maxOfOrNull { englishPaint.measureText(it.english) } ?: 0f
            if (widestArabic > textWidth) arabicPaint.textSize *= textWidth / widestArabic
            if (widestEnglish > textWidth) englishPaint.textSize *= textWidth / widestEnglish
            val rows = mutableListOf<MutableList<WordCard>>()
            var row = mutableListOf<WordCard>()
            var rowWidth = 0f
            words.forEach { word ->
                val cellWidth = min(
                    width,
                    max(76f * scale, max(arabicPaint.measureText(word.arabic), englishPaint.measureText(word.english)) + 32f * scale)
                )
                if (row.isNotEmpty() && rowWidth + gap + cellWidth > width) {
                    rows.add(row)
                    row = mutableListOf()
                    rowWidth = 0f
                }
                row.add(WordCard(word, cellWidth))
                rowWidth += if (row.size == 1) cellWidth else gap + cellWidth
            }
            if (row.isNotEmpty()) rows.add(row)
            return WordCardLayout(rows, cellHeight, gap, width, scale, arabicPaint, englishPaint, secondaryText)
        }

        private fun buildAdaptiveCenteredLayout(
            text: String,
            width: Float,
            paint: TextPaint,
            targetLines: Int,
            minimumTextSize: Float,
            textDirection: TextDirectionHeuristic
        ): StaticLayout {
            val preferredSize = paint.textSize
            val minimum = min(preferredSize, minimumTextSize)
            var layout = buildCenteredLayout(text, width, paint, textDirection)
            while (layout.lineCount > targetLines && paint.textSize > minimum) {
                paint.textSize = max(minimum, paint.textSize - max(1f, preferredSize * 0.06f))
                layout = buildCenteredLayout(text, width, paint, textDirection)
            }
            return layout
        }

        private fun buildCenteredLayout(
            text: String,
            width: Float,
            paint: TextPaint,
            textDirection: TextDirectionHeuristic
        ): StaticLayout {
            return StaticLayout.Builder.obtain(text, 0, text.length, paint, max(1, width.toInt()))
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setTextDirection(textDirection)
                .setIncludePad(true)
                .setBreakStrategy(Layout.BREAK_STRATEGY_HIGH_QUALITY)
                .setHyphenationFrequency(Layout.HYPHENATION_FREQUENCY_NONE)
                .build()
        }

    }

    private data class WordCard(val word: Word, val width: Float)

    private class WordCardLayout(
        private val rows: List<List<WordCard>>,
        private val cellHeight: Float,
        private val gap: Float,
        private val totalWidth: Float,
        private val scale: Float,
        private val arabicPaint: Paint,
        private val englishPaint: Paint,
        private val dividerColor: Int
    ) {
            val height: Float
            get() = rows.size * cellHeight + max(0, rows.size - 1).toFloat() * gap

        fun draw(canvas: Canvas) {
            rows.forEachIndexed { rowIndex, row ->
                val rowWidth = row.sumOf { it.width.toDouble() }.toFloat() + gap * max(0, row.size - 1)
                var x = (totalWidth - rowWidth) / 2f
                val top = rowIndex * (cellHeight + gap)
                row.forEach { card ->
                    val centerX = x + card.width / 2f
                    canvas.drawText(card.word.arabic, centerX, top + cellHeight * 0.38f - (arabicPaint.ascent() + arabicPaint.descent()) / 2f, arabicPaint)
                    canvas.drawText(card.word.english, centerX, top + cellHeight * 0.70f - (englishPaint.ascent() + englishPaint.descent()) / 2f, englishPaint)
                    val divider = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.argb(72, Color.red(dividerColor), Color.green(dividerColor), Color.blue(dividerColor))
                        strokeWidth = max(1f, scale)
                    }
                    val dividerInset = min(14f * scale, card.width * 0.12f)
                    canvas.drawLine(x + dividerInset, top + cellHeight - 2f * scale, x + card.width - dividerInset, top + cellHeight - 2f * scale, divider)
                    x += card.width + gap
                }
            }
        }
    }

    private data class Verse(
        val arabic: String,
        val english: String,
        val surah: String,
        val chapterNumber: Int,
        val surahMeaning: String,
        val ayah: Int,
        val context: String,
        val explanation: String,
        val words: List<Word>,
        val topics: Set<String>
    ) {
        val key: String get() = "$chapterNumber:$ayah"
    }

    private data class Word(val arabic: String, val english: String, val transliteration: String)
}
