package com.example.verses

import android.annotation.SuppressLint
import android.content.SharedPreferences
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.service.wallpaper.WallpaperService
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristic
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import android.util.Log
import android.view.SurfaceHolder
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

private const val TAG = "VerseWallpaperService"
private const val CAROUSEL_PAGE_INTERVAL_MS = 8_000L
private const val CAROUSEL_LINES_PER_PAGE = 4
private val PUNISHMENT_ONLY_TOPIC = setOf("Divine Punishment")

class VerseWallpaperService : WallpaperService() {
    override fun onCreateEngine(): Engine = VerseEngine()

    private inner class VerseEngine : Engine() {
        private var visible = false
        private var destroyed = false
        private var datasetLoaded = false
        private var datasetLoading = false
        private var currentVerse: Verse? = null
        private var verses: List<Verse> = emptyList()
        private var malayalamTranslations: Map<String, String> = emptyMap()
        private val malayalamTypeface by lazy { resources.getFont(R.font.noto_sans_malayalam) }
        private val random = Random(System.currentTimeMillis())
        private val handler = Handler(Looper.getMainLooper())
        private val wallpaperPreferences by lazy { getSharedPreferences("wallpaper_settings", MODE_PRIVATE) }
        private var translationPageIndex = 0
        private var translationPageCount = 1
        private var tafsirPageIndex = 0
        private var tafsirPageCount = 1

        private val settingsChangedRunnable = Runnable {
            if (!visible || destroyed) return@Runnable
            refreshVerseIfDue()
            drawFrame()
            scheduleRefresh()
            scheduleClockTick()
        }

        private val settingsListener = SharedPreferences.OnSharedPreferenceChangeListener { prefs, key ->
            if (key == "last_ayah_key" || key == "last_ayah_refresh_ms") return@OnSharedPreferenceChangeListener
            if (key == "force_refresh" && !prefs.getBoolean("force_refresh", false)) return@OnSharedPreferenceChangeListener
            if (!visible || destroyed) return@OnSharedPreferenceChangeListener
            handler.removeCallbacks(settingsChangedRunnable)
            handler.postDelayed(settingsChangedRunnable, 60L)
        }
        private var settingsListenerRegistered = false

        private val refreshRunnable = Runnable {
            if (!visible || destroyed) return@Runnable
            refreshVerseIfDue(force = true)
            drawFrame()
            scheduleRefresh()
        }

        private val clockRunnable = Runnable {
            if (!visible || destroyed) return@Runnable
            if (wallpaperPreferences.getBoolean("show_wallpaper_clock", false)) {
                drawFrame()
                scheduleClockTick()
            }
        }

        private val carouselRunnable = Runnable {
            if (!visible || destroyed) return@Runnable
            val prefs = wallpaperPreferences
            val reducedMotion = prefs.getBoolean("wallpaper_reduced_motion", false)
            if (!reducedMotion && (translationPageCount > 1 || tafsirPageCount > 1) &&
                prefs.getBoolean("ayah_carousel", true)
            ) {
                if (translationPageCount > 1) {
                    translationPageIndex = (translationPageIndex + 1) % translationPageCount
                }
                if (tafsirPageCount > 1) {
                    tafsirPageIndex = (tafsirPageIndex + 1) % tafsirPageCount
                }
                drawFrame()
            } else {
                scheduleCarouselAdvance()
            }
        }

        override fun onVisibilityChanged(visible: Boolean) {
            val enteringVisibility = visible && !this.visible
            this.visible = visible
            if (visible) {
                ensureDatasetLoaded()
                if (enteringVisibility && datasetLoaded) refreshVerseIfDue(visibilityEntry = true)
                drawFrame()
                scheduleRefresh()
                scheduleClockTick()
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
            destroyed = false
            if (!settingsListenerRegistered) {
                wallpaperPreferences.registerOnSharedPreferenceChangeListener(settingsListener)
                settingsListenerRegistered = true
            }
            ensureDatasetLoaded()
            drawFrame()
            if (visible) {
                scheduleRefresh()
                scheduleClockTick()
            }
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            visible = false
            cancelScheduledWork()
            super.onSurfaceDestroyed(holder)
        }

        override fun onDestroy() {
            destroyed = true
            cancelScheduledWork()
            handler.removeCallbacks(settingsChangedRunnable)
            if (settingsListenerRegistered) {
                wallpaperPreferences.unregisterOnSharedPreferenceChangeListener(settingsListener)
                settingsListenerRegistered = false
            }
            super.onDestroy()
        }

        private fun ensureDatasetLoaded() {
            if (datasetLoaded || datasetLoading) return
            datasetLoading = true
            QuranDataRepository.loadAsync(this@VerseWallpaperService) { dataset ->
                datasetLoading = false
                if (destroyed) return@loadAsync
                verses = dataset.verses.map { ayah ->
                    Verse(
                        arabic = ayah.arabic,
                        english = ayah.english,
                        surah = ayah.surahName,
                        chapterNumber = ayah.chapterNumber,
                        ayah = ayah.ayahNumber,
                        context = dataset.surahContexts[ayah.chapterNumber].orEmpty(),
                        tafsir = dataset.tafsirEn[ayah.key].orEmpty(),
                        words = ayah.words.map { word ->
                            Word(word.arabic, word.gloss, word.transliteration)
                        },
                        topics = ayah.topics
                    )
                }
                malayalamTranslations = QuranDataRepository.malayalamTranslationsMap(dataset)
                datasetLoaded = true
                restoreCurrentVerse()
                refreshVerseIfDue()
                if (surfaceHolder.surface?.isValid == true) {
                    drawFrame()
                }
                if (visible) {
                    scheduleRefresh()
                    scheduleClockTick()
                }
            }
        }

        private fun setCurrentVerse(verse: Verse?) {
            if (currentVerse?.key != verse?.key) {
                translationPageIndex = 0
                tafsirPageIndex = 0
            }
            currentVerse = verse
        }

        private fun restoreCurrentVerse() {
            val key = wallpaperPreferences.getString("last_ayah_key", null)
            setCurrentVerse(verses.firstOrNull { it.key == key })
        }

        private fun refreshVerseIfDue(force: Boolean = false, visibilityEntry: Boolean = false) {
            if (verses.isEmpty()) return
            val preferences = wallpaperPreferences
            val now = System.currentTimeMillis()
            val queuedReference = preferences.getString("next_ayah", null)
            if (!isPreview && visible && !queuedReference.isNullOrBlank()) {
                val queuedVerse = verses.firstOrNull { it.key == queuedReference }
                preferences.edit().remove("next_ayah").putBoolean("force_refresh", false).apply()
                if (queuedVerse != null) {
                    setCurrentVerse(queuedVerse)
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
            val baseCandidates = verses.filter { verse ->
                (selectedSurahs == null || verse.chapterNumber in selectedSurahs) &&
                    (category == null || verse.topics.any { it in category.tags })
            }
            val excludePunishmentOnly = preferences.getBoolean("exclude_punishment_only_wallpaper", false)
            val candidates = if (excludePunishmentOnly) {
                baseCandidates.filterNot { it.topics == PUNISHMENT_ONLY_TOPIC }.ifEmpty { baseCandidates }
            } else baseCandidates

            val favorites = preferences.getStringSet("favorite_ayahs", emptySet())?.toSet() ?: emptySet()
            val favoritesOnly = preferences.getBoolean("favorites_only", false)
            var eligible = if (favoritesOnly) candidates.filter { it.key in favorites } else candidates
            if (eligible.isEmpty() && favoritesOnly) {
                Log.w(TAG, "No saved ayahs match the active filters; disabling favorites-only rotation")
                if (!isPreview) {
                    preferences.edit().putBoolean("favorites_only", false).apply()
                }
                eligible = candidates
            }
            if (eligible.isEmpty()) {
                Log.w(TAG, "No ayahs match the stored filters; falling back to the complete bundled catalog")
                eligible = if (excludePunishmentOnly) {
                    verses.filterNot { it.topics == PUNISHMENT_ONLY_TOPIC }.ifEmpty { verses }
                } else verses
            }

            val intervalMinutes = preferences.getInt("refresh_interval_minutes", 0).coerceIn(0, 10080)
            val lastRefresh = preferences.getLong("last_ayah_refresh_ms", 0L)
            val requestedRefresh = !isPreview && preferences.getBoolean("force_refresh", false)
            val intervalDue = intervalMinutes > 0 && (lastRefresh <= 0L || now - lastRefresh >= intervalMinutes * 60_000L)
            val shouldRefresh = currentVerse == null || force || requestedRefresh || intervalDue ||
                (intervalMinutes == 0 && visibilityEntry)
            if (!shouldRefresh) return

            val pool = eligible.filter { it.key != currentVerse?.key }.ifEmpty { eligible }
            val chosen = pool[random.nextInt(pool.size)]
            setCurrentVerse(chosen)
            persistCurrentVerse(preferences, chosen, now)
        }

        private fun persistCurrentVerse(
            preferences: SharedPreferences,
            verse: Verse,
            timestamp: Long
        ) {
            if (isPreview) return
            preferences.edit()
                .putString("last_ayah_key", verse.key)
                .putLong("last_ayah_refresh_ms", timestamp)
                .putBoolean("force_refresh", false)
                .apply()
        }

        private fun scheduleRefresh() {
            handler.removeCallbacks(refreshRunnable)
            if (!visible || destroyed) return
            val preferences = wallpaperPreferences
            val minutes = preferences.getInt("refresh_interval_minutes", 0).coerceIn(0, 10080)
            if (minutes > 0) {
                val intervalMs = minutes.toLong() * 60_000L
                val lastRefresh = preferences.getLong("last_ayah_refresh_ms", 0L)
                val remainingMs = if (lastRefresh <= 0L) intervalMs else (intervalMs - (System.currentTimeMillis() - lastRefresh)).coerceAtLeast(1L)
                handler.postDelayed(refreshRunnable, remainingMs)
            }
        }

        private fun scheduleClockTick() {
            handler.removeCallbacks(clockRunnable)
            if (!visible || destroyed) return
            if (!wallpaperPreferences.getBoolean("show_wallpaper_clock", false)) return
            val now = System.currentTimeMillis()
            val delayToNextMinute = (60_000L - (now % 60_000L)).coerceAtLeast(250L)
            handler.postDelayed(clockRunnable, delayToNextMinute)
        }

        private fun scheduleCarouselAdvance() {
            handler.removeCallbacks(carouselRunnable)
            if (!visible || destroyed) return
            val prefs = wallpaperPreferences
            val reducedMotion = prefs.getBoolean("wallpaper_reduced_motion", false)
            if (!reducedMotion && (translationPageCount > 1 || tafsirPageCount > 1) &&
                prefs.getBoolean("ayah_carousel", true)
            ) {
                handler.postDelayed(carouselRunnable, CAROUSEL_PAGE_INTERVAL_MS)
            }
        }

        private fun cancelScheduledWork() {
            handler.removeCallbacks(refreshRunnable)
            handler.removeCallbacks(clockRunnable)
            handler.removeCallbacks(carouselRunnable)
            handler.removeCallbacks(settingsChangedRunnable)
        }

        private fun drawFrame() {
            val canvas = try { surfaceHolder.lockCanvas() } catch (_: Exception) { null } ?: return
            try { drawWallpaper(canvas, currentVerse) } finally { surfaceHolder.unlockCanvasAndPost(canvas) }
            scheduleCarouselAdvance()
        }

        private fun readWallpaperTextScale(preferences: SharedPreferences): Float {
            val raw = preferences.all["wallpaper_text_scale"]
            val parsed = when (raw) {
                is Float -> raw
                is Double -> raw.toFloat()
                is Int -> raw.toFloat()
                is String -> when (raw.trim().lowercase(Locale.ROOT)) {
                    "small", "compact" -> 0.88f
                    "normal", "standard" -> 1.0f
                    "large", "larger" -> 1.16f
                    "largest" -> 1.3f
                    else -> raw.toFloatOrNull() ?: 1.0f
                }
                else -> 1.0f
            }
            return parsed.coerceIn(0.7f, 1.5f)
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
            val center = (safeLeft + safeRight) / 2f

            val preferences = wallpaperPreferences
            val background = AppearanceColors.wallpaperBackground(preferences)
            val isLightBg = AppearanceColors.isLight(background)
            val highContrast = preferences.getBoolean("wallpaper_high_contrast", false)
            val reducedMotion = preferences.getBoolean("wallpaper_reduced_motion", false)
            val showClock = preferences.getBoolean("show_wallpaper_clock", false)
            val textScale = readWallpaperTextScale(preferences)
            val showArabic = preferences.getBoolean("show_arabic", true)
            val showTranslation = preferences.getBoolean("show_translation", true)
            val translationLanguage = preferences.getString("translation_language", "english")
            val showReference = preferences.getBoolean("show_reference", true)
            val minimalLayout = preferences.getBoolean("minimal_layout", false)
            val showWords = preferences.getBoolean("show_words", true) && !minimalLayout
            val showContext = preferences.getBoolean("show_context", true) && !minimalLayout
            val carouselEnabled = preferences.getBoolean("ayah_carousel", true) && !reducedMotion

            val primaryText = if (highContrast) {
                if (isLightBg) Color.BLACK else Color.WHITE
            } else {
                AppearanceColors.primaryText(background)
            }
            val secondaryText = if (highContrast) {
                if (isLightBg) Color.rgb(16, 20, 18) else Color.WHITE
            } else {
                AppearanceColors.secondaryText(background)
            }
            val guideText = if (highContrast) {
                if (isLightBg) Color.rgb(10, 46, 38) else Color.rgb(122, 245, 228)
            } else {
                AppearanceColors.accent(background)
            }

            canvas.drawColor(background)
            translationPageCount = 1
            tafsirPageCount = 1

            var contentTop = safeTop
            if (showClock) {
                val clockText = TimeNumerals.format(this@VerseWallpaperService, Date())
                val clockPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = primaryText
                    textSize = min(44f * scale * textScale, safeWidth / 12f)
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    textAlign = Paint.Align.CENTER
                }
                val fm = clockPaint.fontMetrics
                val clockBaseline = safeTop - fm.top
                canvas.drawText(clockText, center, clockBaseline, clockPaint)
                contentTop = clockBaseline + fm.bottom + 16f * scale
            }

            val safeHeight = max(1f, safeBottom - contentTop)
            if (verse == null) return

            val requestedMalayalam = translationLanguage == "malayalam"
            val malayalamText = if (requestedMalayalam) malayalamTranslations[verse.key] else null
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
                canvas.clipRect(safeLeft, contentTop, safeRight, safeBottom)

                val arabicPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = primaryText
                    textSize = min(68f * scale * textScale, safeWidth / 8.0f)
                    typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
                    // StaticLayout applies its own alignment; CENTER here offsets every line a second time.
                    textAlign = Paint.Align.LEFT
                }
                val translationPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = secondaryText
                    textSize = min((if (useMalayalam) 26f else 29f) * scale * textScale, safeWidth / 16f)
                    typeface = if (useMalayalam) malayalamTypeface else Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                    textAlign = Paint.Align.LEFT
                }
                val translationPages = if (showTranslation && carouselEnabled) {
                    paginateText(fullTranslationText, safeWidth, translationPaint, CAROUSEL_LINES_PER_PAGE)
                } else listOf(fullTranslationText)
                translationPageCount = translationPages.size
                if (translationPageIndex >= translationPageCount) translationPageIndex = 0
                val translationText = translationPages[translationPageIndex]

                val referencePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = secondaryText
                    textSize = max(15f * scale, 21f * scale * textScale)
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    textAlign = Paint.Align.LEFT
                }
                val explanationPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = secondaryText
                    textSize = min(22f * scale * textScale, safeWidth / 24f)
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                    textAlign = Paint.Align.LEFT
                    isSubpixelText = true
                }
                val themeLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = guideText
                    textSize = 13f * scale * textScale
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    textAlign = Paint.Align.LEFT
                }
                val pageIndicatorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = guideText
                    textSize = max(12f * scale, 14f * scale * textScale)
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

                val explanation = verse.tafsir.trim()
                val contextPadding = 14f * scale
                val explanationWidth = max(1f, safeWidth - contextPadding * 2f)
                val tafsirPages = if (showContext && explanation.isNotBlank() && carouselEnabled) {
                    paginateText(explanation, explanationWidth, explanationPaint, CAROUSEL_LINES_PER_PAGE)
                } else listOf(explanation)
                tafsirPageCount = tafsirPages.size
                if (tafsirPageIndex >= tafsirPageCount) tafsirPageIndex = 0
                val tafsirText = tafsirPages[tafsirPageIndex]
                val explanationLayout = if (showContext && explanation.isNotBlank()) {
                    buildCenteredLayout(tafsirText, explanationWidth, explanationPaint, TextDirectionHeuristics.LTR)
                } else null
                val wordLayout = if (showWords) fitWordCards(verse.words, safeWidth, safeHeight, scale, textScale, primaryText, secondaryText) else null
                val referenceText = "Surah ${verse.surah} · Ayah ${verse.ayah}"
                val referenceLayout = if (showReference) {
                    buildCenteredLayout(referenceText, safeWidth, referencePaint, TextDirectionHeuristics.LTR)
                } else null

                val translationIndicatorHeight = if (translationPages.size > 1) {
                    pageIndicatorPaint.fontMetrics.bottom - pageIndicatorPaint.fontMetrics.top + 4f * scale
                } else 0f
                val tafsirIndicatorHeight = if (showContext && explanationLayout != null && tafsirPages.size > 1) {
                    pageIndicatorPaint.fontMetrics.bottom - pageIndicatorPaint.fontMetrics.top + 4f * scale
                } else 0f
                val themeLabelHeight = themeLabelPaint.fontMetrics.bottom - themeLabelPaint.fontMetrics.top
                val themeTextGap = 5f * scale
                val contextPanelHeight = if (showContext && explanationLayout != null) {
                    contextPadding * 2f + themeLabelHeight + themeTextGap + explanationLayout.height + tafsirIndicatorHeight
                } else 0f
                val gap = 18f * scale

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

                var includeReference = showReference && referenceLayout != null
                var includeWords = showWords && wordLayout != null
                var includeContext = showContext && explanationLayout != null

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
                    if (includeWords) addSection(wordLayout!!.height)
                    if (includeContext) addSection(contextPanelHeight)
                    return total
                }

                // Drop lower-priority optional content first: Tafsir -> Word cards -> Reference.
                if (totalHeight() > safeHeight) includeContext = false
                if (totalHeight() > safeHeight) includeWords = false
                if (totalHeight() > safeHeight) includeReference = false

                var y = contentTop + max(0f, (safeHeight - totalHeight()) / 2f)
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
                        canvas.drawText(
                            "TRANSLATION  ${translationPageIndex + 1} / ${translationPages.size}",
                            center,
                            y - pageIndicatorPaint.fontMetrics.top,
                            pageIndicatorPaint
                        )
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
                    val panelTop = y
                    if (highContrast) {
                        val panelRect = RectF(safeLeft, panelTop, safeRight, panelTop + contextPanelHeight)
                        val panelRadius = 14f * scale
                        val panelFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = if (isLightBg) Color.argb(242, 255, 255, 255) else Color.argb(235, 10, 16, 14)
                            style = Paint.Style.FILL
                        }
                        val panelBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = guideText
                            style = Paint.Style.STROKE
                            strokeWidth = max(1f, 1.5f * scale)
                        }
                        canvas.drawRoundRect(panelRect, panelRadius, panelRadius, panelFill)
                        canvas.drawRoundRect(panelRect, panelRadius, panelRadius, panelBorder)
                    }
                    y += contextPadding
                    explanationLayout?.let {
                        canvas.drawText(
                            "AYAH TAFSIR",
                            safeLeft + contextPadding,
                            y - themeLabelPaint.fontMetrics.top,
                            themeLabelPaint
                        )
                        y += themeLabelHeight + themeTextGap
                        drawLayoutAt(it, safeLeft + contextPadding)
                        y += it.height
                        if (tafsirPages.size > 1) {
                            y += 3f * scale
                            canvas.drawText(
                                "TAFSIR  ${tafsirPageIndex + 1} / ${tafsirPages.size}",
                                center,
                                y - pageIndicatorPaint.fontMetrics.top,
                                pageIndicatorPaint
                            )
                            y += tafsirIndicatorHeight - 3f * scale
                        }
                    }
                    y = panelTop + contextPanelHeight
                }
            } finally {
                canvas.restoreToCount(canvasSave)
            }
        }

        private fun fitWordCards(
            words: List<Word>,
            width: Float,
            height: Float,
            scale: Float,
            textScale: Float,
            primaryText: Int,
            secondaryText: Int
        ): WordCardLayout {
            var size = min(23f * scale * textScale, width / 18f)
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

        private fun buildWordCards(
            words: List<Word>,
            width: Float,
            size: Float,
            scale: Float,
            primaryText: Int,
            secondaryText: Int
        ): WordCardLayout {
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

        // Layout.BREAK_STRATEGY_HIGH_QUALITY and LineBreaker.BREAK_STRATEGY_HIGH_QUALITY both equal 1 across API 26-34.
        @SuppressLint("WrongConstant")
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
        dividerColor: Int
    ) {
        private val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(72, Color.red(dividerColor), Color.green(dividerColor), Color.blue(dividerColor))
            strokeWidth = max(1f, scale)
        }

        val height: Float
            get() = rows.size * cellHeight + max(0, rows.size - 1).toFloat() * gap

        fun draw(canvas: Canvas) {
            rows.forEachIndexed { rowIndex, row ->
                val rowWidth = row.sumOf { it.width.toDouble() }.toFloat() + gap * max(0, row.size - 1)
                var x = (totalWidth - rowWidth) / 2f
                val top = rowIndex * (cellHeight + gap)
                row.forEach { card ->
                    val centerX = x + card.width / 2f
                    canvas.drawText(
                        card.word.arabic,
                        centerX,
                        top + cellHeight * 0.38f - (arabicPaint.ascent() + arabicPaint.descent()) / 2f,
                        arabicPaint
                    )
                    canvas.drawText(
                        card.word.english,
                        centerX,
                        top + cellHeight * 0.70f - (englishPaint.ascent() + englishPaint.descent()) / 2f,
                        englishPaint
                    )
                    val dividerInset = min(14f * scale, card.width * 0.12f)
                    canvas.drawLine(
                        x + dividerInset,
                        top + cellHeight - 2f * scale,
                        x + card.width - dividerInset,
                        top + cellHeight - 2f * scale,
                        dividerPaint
                    )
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
        val ayah: Int,
        val context: String,
        val tafsir: String,
        val words: List<Word>,
        val topics: Set<String>
    ) {
        val key: String get() = "$chapterNumber:$ayah"
    }

    private data class Word(val arabic: String, val english: String, val transliteration: String)
}
