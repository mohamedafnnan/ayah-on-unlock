package com.example.verses

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.service.wallpaper.WallpaperService
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristic
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import android.view.SurfaceHolder
import org.json.JSONArray
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

class VerseWallpaperService : WallpaperService() {
    override fun onCreateEngine(): Engine = VerseEngine()

    private inner class VerseEngine : Engine() {
        private var visible = false
        private var currentVerse: Verse? = null
        private var verses: List<Verse> = emptyList()
        private val random = Random(System.currentTimeMillis())

        override fun onVisibilityChanged(visible: Boolean) {
            this.visible = visible
            if (visible) {
                chooseVerse()
                drawFrame()
            }
        }

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            super.onSurfaceChanged(holder, format, width, height)
            if (visible) drawFrame()
        }

        override fun onSurfaceCreated(holder: SurfaceHolder) {
            super.onSurfaceCreated(holder)
            loadVerses()
            chooseVerse()
            drawFrame()
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            visible = false
            super.onSurfaceDestroyed(holder)
        }

        private fun loadVerses() {
            if (verses.isNotEmpty()) return
            val text = assets.open("verses.json").bufferedReader().use { it.readText() }
            val array = JSONArray(text)
            verses = (0 until array.length()).map { index ->
                val item = array.getJSONObject(index)
                val wordsJson = item.optJSONArray("words") ?: JSONArray()
                val words = (0 until wordsJson.length()).map { wordIndex ->
                    val word = wordsJson.getJSONObject(wordIndex)
                    Word(word.optString("ar"), word.optString("en"), word.optString("tr"))
                }
                Verse(
                    arabic = item.optString("ar"),
                    english = item.optString("en"),
                    surah = item.optString("surah"),
                    surahMeaning = item.optString("surahMeaning"),
                    ayah = item.optInt("ayah"),
                    context = item.optString("context"),
                    words = words
                )
            }
        }

        private fun chooseVerse() {
            if (verses.isNotEmpty()) currentVerse = verses[random.nextInt(verses.size)]
        }

        private fun drawFrame() {
            val canvas = try { surfaceHolder.lockCanvas() } catch (_: Exception) { null } ?: return
            try { drawWallpaper(canvas, currentVerse) } finally { surfaceHolder.unlockCanvasAndPost(canvas) }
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
            val colors = themeColors()
            val preferences = getSharedPreferences("wallpaper_settings", MODE_PRIVATE)
            val showArabic = preferences.getBoolean("show_arabic", true)
            val showTranslation = preferences.getBoolean("show_translation", true)
            val showReference = preferences.getBoolean("show_reference", true)
            val showWords = preferences.getBoolean("show_words", true)
            val showContext = preferences.getBoolean("show_context", true)
            val lightBackground = preferences.getString("theme", "black") == "white"
            val primaryText = if (lightBackground) Color.rgb(24, 24, 24) else Color.WHITE
            val secondaryText = if (lightBackground) Color.rgb(55, 55, 55) else Color.argb(245, 255, 255, 255)
            val guideText = if (lightBackground) Color.rgb(16, 78, 58) else Color.rgb(255, 211, 116)

            canvas.drawColor(colors.first)
            if (verse == null) return
            val canvasSave = canvas.save()
            try {
                // Measurement and placement use this same safe rectangle; clipping is only a final guard.
                canvas.clipRect(safeLeft, safeTop, safeRight, safeBottom)

                val arabicPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = primaryText
                    textSize = min(68f * scale, safeWidth / 8.8f)
                    typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
                    textAlign = Paint.Align.CENTER
                }
                val englishPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = secondaryText
                    textSize = min(29f * scale, safeWidth / 19f)
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                    textAlign = Paint.Align.CENTER
                }
                val referencePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = secondaryText
                    textSize = max(15f * scale, 21f * scale)
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                }
                val contextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = secondaryText
                    textSize = max(14f * scale, 18f * scale)
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                    isSubpixelText = true
                }
                val guidePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = guideText
                    textSize = max(15f * scale, 20f * scale)
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                }

                val english = verse.english.replace(Regex("\\[\\d+\\]"), "").replace(Regex("\\s+"), " ").trim()
                var arabicLayout = if (showArabic) {
                    buildAdaptiveCenteredLayout(
                        verse.arabic, safeWidth, arabicPaint, 2, 24f * scale, TextDirectionHeuristics.RTL
                    )
                } else null
                var englishLayout = if (showTranslation) {
                    buildAdaptiveCenteredLayout(
                        english, safeWidth, englishPaint, 5, 15f * scale, TextDirectionHeuristics.LTR
                    )
                } else null
                val contextText = historicalContext(verse)
                val contextLayout = if (showContext) {
                    buildCenteredLayout(contextText, safeWidth, contextPaint, TextDirectionHeuristics.LTR)
                } else null
                val wordLayout = if (showWords) fitWordCards(verse.words, safeWidth, safeHeight, scale) else null
                val referenceText = "Surah ${verse.surah} · Ayah ${verse.ayah} · ${verse.surahMeaning}"
                val referenceLayout = if (showReference) {
                    buildCenteredLayout(referenceText, safeWidth, referencePaint, TextDirectionHeuristics.LTR)
                } else null
                val guideHeight = guidePaint.fontMetrics.bottom - guidePaint.fontMetrics.top
                val gap = 18f * scale
                val titleGap = 8f * scale
                val cardGap = 12f * scale
                val contextGap = 10f * scale

                fun coreHeight(): Float = (arabicLayout?.height ?: 0).toFloat() +
                    (if (showArabic && showTranslation) gap else 0f) + (englishLayout?.height ?: 0).toFloat()

                // The complete Arabic and English blocks outrank all optional sections on short screens.
                val minimumArabicSize = 18f * scale
                val minimumEnglishSize = 11f * scale
                while (coreHeight() > safeHeight &&
                    ((arabicLayout != null && arabicPaint.textSize > minimumArabicSize) ||
                        (englishLayout != null && englishPaint.textSize > minimumEnglishSize))
                ) {
                    if (arabicLayout != null && arabicPaint.textSize > minimumArabicSize) {
                        arabicPaint.textSize = max(minimumArabicSize, arabicPaint.textSize - 1.5f * scale)
                        arabicLayout = buildCenteredLayout(verse.arabic, safeWidth, arabicPaint, TextDirectionHeuristics.RTL)
                    }
                    if (englishLayout != null && englishPaint.textSize > minimumEnglishSize) {
                        englishPaint.textSize = max(minimumEnglishSize, englishPaint.textSize - 1f * scale)
                        englishLayout = buildCenteredLayout(english, safeWidth, englishPaint, TextDirectionHeuristics.LTR)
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
                    if (englishLayout != null && englishPaint.textSize > 1f) {
                        englishPaint.textSize = max(1f, englishPaint.textSize * 0.9f)
                        englishLayout = buildCenteredLayout(english, safeWidth, englishPaint, TextDirectionHeuristics.LTR)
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
                    englishLayout?.let { addSection(it.height.toFloat()) }
                    if (includeReference) addSection(referenceLayout!!.height.toFloat())
                    if (includeWords) addSection(titleGap + guideHeight + cardGap + wordLayout!!.height)
                    if (includeContext) addSection(titleGap + guideHeight + contextGap + contextLayout!!.height)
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
                fun drawLayoutAtSafeLeft(layout: StaticLayout) {
                    val layoutSave = canvas.save()
                    try {
                        canvas.translate(safeLeft, y)
                        layout.draw(canvas)
                    } finally {
                        canvas.restoreToCount(layoutSave)
                    }
                }

                arabicLayout?.let {
                    beginSection()
                    drawLayoutAtSafeLeft(it)
                    y += it.height
                }
                englishLayout?.let {
                    beginSection()
                    drawLayoutAtSafeLeft(it)
                    y += it.height
                }
                if (includeReference) {
                    beginSection()
                    drawLayoutAtSafeLeft(referenceLayout!!)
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
                    y += guideHeight + contextGap
                    drawLayoutAtSafeLeft(contextLayout!!)
                    y += contextLayout.height
                }
            } finally {
                canvas.restoreToCount(canvasSave)
            }
        }

        private fun fitWordCards(words: List<Word>, width: Float, height: Float, scale: Float): WordCardLayout {
            var size = min(20f * scale, width / 22f)
            val minimumSize = 9f * scale
            var layout = buildWordCards(words, width, size, scale)
            val maxHeight = height * 0.32f
            while (layout.height > maxHeight && size > minimumSize) {
                size = max(minimumSize, size - 0.75f * scale)
                layout = buildWordCards(words, width, size, scale)
            }
            return layout
        }

        private fun buildWordCards(words: List<Word>, width: Float, size: Float, scale: Float): WordCardLayout {
            val arabicPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(16, 55, 43)
                textSize = size * 1.20f
                typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
                textAlign = Paint.Align.CENTER
            }
            val englishPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(22, 62, 50)
                textSize = size * 0.72f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                textAlign = Paint.Align.CENTER
            }
            val gap = max(7f, 10f * scale)
            val cardHeight = max(58f, size * 3.25f)
            val textWidth = max(1f, width - 24f * scale)
            val widestArabic = words.maxOfOrNull { arabicPaint.measureText(it.arabic) } ?: 0f
            val widestEnglish = words.maxOfOrNull { englishPaint.measureText(it.english) } ?: 0f
            if (widestArabic > textWidth) arabicPaint.textSize *= textWidth / widestArabic
            if (widestEnglish > textWidth) englishPaint.textSize *= textWidth / widestEnglish
            val rows = mutableListOf<MutableList<WordCard>>()
            var row = mutableListOf<WordCard>()
            var rowWidth = 0f
            words.forEach { word ->
                val cardWidth = min(width, max(64f * scale, max(arabicPaint.measureText(word.arabic), englishPaint.measureText(word.english)) + 24f * scale))
                if (row.isNotEmpty() && rowWidth + gap + cardWidth > width) {
                    rows.add(row)
                    row = mutableListOf()
                    rowWidth = 0f
                }
                row.add(WordCard(word, cardWidth))
                rowWidth += if (row.size == 1) cardWidth else gap + cardWidth
            }
            if (row.isNotEmpty()) rows.add(row)
            return WordCardLayout(rows, cardHeight, gap, width, arabicPaint, englishPaint)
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

        private fun historicalContext(verse: Verse): String {
            val medinan = setOf(
                "Al-Baqarah", "Ali 'Imran", "An-Nisa", "Al-Ma'idah", "Al-Anfal", "At-Tawbah",
                "An-Nur", "Al-Ahzab", "Muhammad", "Al-Fath", "Al-Hujurat", "Al-Hadid",
                "Al-Mujadila", "Al-Hashr", "Al-Mumtahanah", "As-Saf", "Al-Jumu'ah",
                "Al-Munafiqun", "At-Taghabun", "At-Talaq", "At-Tahrim", "An-Nasr"
            ).contains(verse.surah)
            val period = if (medinan) {
                "the Madinan period after the Hijrah, when the Muslim community was becoming an organised society"
            } else {
                "the Makkan period before the Hijrah, when the first believers faced pressure and opposition"
            }
            val purpose = if (medinan) {
                "It helped shape communal worship, justice, family life, ethics, and responsibility"
            } else {
                "It strengthened belief in one God, accountability, patience, and moral courage"
            }
            return "Historical setting: ${verse.surah} (\"${verse.surahMeaning}\") is traditionally classified as ${if (medinan) "Madinan" else "Makkan"}, from $period. Theme: ${verse.context}. Its broader purpose was to guide people through that setting—$purpose—while this ayah invites reflection on why this guidance still matters today."
        }

        private fun themeColors(): Pair<Int, Int> {
            return if (getSharedPreferences("wallpaper_settings", MODE_PRIVATE).getString("theme", "black") == "white") {
                Color.WHITE to Color.WHITE
            } else {
                Color.BLACK to Color.BLACK
            }
        }
    }

    private data class WordCard(val word: Word, val width: Float)

    private class WordCardLayout(
        private val rows: List<List<WordCard>>,
        private val cardHeight: Float,
        private val gap: Float,
        private val totalWidth: Float,
        private val arabicPaint: Paint,
        private val englishPaint: Paint
    ) {
        val height: Float
            get() = rows.size * cardHeight + max(0, rows.size - 1).toFloat() * gap

        fun draw(canvas: Canvas) {
            rows.forEachIndexed { rowIndex, row ->
                val rowWidth = row.sumOf { it.width.toDouble() }.toFloat() + gap * max(0, row.size - 1)
                var x = (totalWidth - rowWidth) / 2f
                val top = rowIndex * (cardHeight + gap)
                row.forEach { card ->
                    val rect = android.graphics.RectF(x, top, x + card.width, top + cardHeight)
                    val background = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(224, 242, 248, 244) }
                    canvas.drawRoundRect(rect, 14f, 14f, background)
                    canvas.drawText(card.word.arabic, rect.centerX(), top + cardHeight * 0.43f - (arabicPaint.ascent() + arabicPaint.descent()) / 2f, arabicPaint)
                    canvas.drawText(card.word.english, rect.centerX(), top + cardHeight * 0.76f - (englishPaint.ascent() + englishPaint.descent()) / 2f, englishPaint)
                    x += card.width + gap
                }
            }
        }
    }

    private data class Verse(
        val arabic: String,
        val english: String,
        val surah: String,
        val surahMeaning: String,
        val ayah: Int,
        val context: String,
        val words: List<Word>
    )

    private data class Word(val arabic: String, val english: String, val transliteration: String)
}
