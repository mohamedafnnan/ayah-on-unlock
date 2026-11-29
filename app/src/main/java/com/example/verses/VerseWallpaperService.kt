package com.example.verses

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.service.wallpaper.WallpaperService
import android.text.Layout
import android.text.StaticLayout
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
            val sideMargin = max(64f * scale, width * 0.18f)
            val contentWidth = width - (sideMargin * 2f)
            val center = width / 2f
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
            canvas.save()
            canvas.clipRect(sideMargin, 0f, width - sideMargin, height)

            val arabicPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = primaryText
                textSize = max(34f, min(72f * scale, contentWidth / 7.8f))
                typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
                textAlign = Paint.Align.CENTER
            }
            val englishPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = secondaryText
                textSize = max(19f, min(29f * scale, contentWidth / 17f))
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                textAlign = Paint.Align.CENTER
            }
            val referencePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = secondaryText
                textSize = max(16f, 22f * scale)
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            val contextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = secondaryText
                textSize = max(15f, 19f * scale)
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                isSubpixelText = true
            }
            val guidePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = guideText
                textSize = max(15f, 20f * scale)
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }

            val english = verse.english.replace(Regex("\\[\\d+\\]"), "").replace(Regex("\\s+"), " ").trim()
            val arabicLayout = if (showArabic) buildCenteredLayout(verse.arabic, contentWidth, arabicPaint, 2) else null
            val englishLayout = if (showTranslation) buildCenteredLayout(english, contentWidth, englishPaint, 4) else null
            val contextText = historicalContext(verse)
            val contextLayout = if (showContext) buildCenteredLayout(contextText, contentWidth, contextPaint, 7) else null
            val wordLayout = if (showWords) fitWordCards(verse.words, contentWidth, height, scale) else null
            val referenceText = "Surah ${verse.surah} · Ayah ${verse.ayah} · ${verse.surahMeaning}"
            val referenceLayout = if (showReference) buildCenteredLayout(referenceText, contentWidth, referencePaint, 3) else null
            val referenceHeight = referenceLayout?.height?.toFloat() ?: 0f
            val guideHeight = guidePaint.fontMetrics.bottom - guidePaint.fontMetrics.top
            val gap = 18f * scale
            var totalHeight = 0f
            if (showArabic) totalHeight += arabicLayout!!.height
            if (showTranslation) totalHeight += gap + englishLayout!!.height
            if (showReference) totalHeight += gap + referenceHeight
            if (showWords) totalHeight += 28f * scale + guideHeight + 14f * scale + wordLayout!!.height
            if (showContext) totalHeight += 28f * scale + contextLayout!!.height
            var y = max(24f, (height - totalHeight) / 2f)

            if (showArabic) {
                canvas.save()
                canvas.translate(sideMargin, y)
                arabicLayout!!.draw(canvas)
                canvas.restore()
                y += arabicLayout.height
            }

            if (showTranslation) {
                y += gap
                canvas.save()
                canvas.translate(sideMargin, y)
                englishLayout!!.draw(canvas)
                canvas.restore()
                y += englishLayout.height
            }

            if (showReference) {
                y += gap
                canvas.save()
                canvas.translate(sideMargin, y)
                referenceLayout!!.draw(canvas)
                canvas.restore()
                y += referenceHeight
            }

            if (showWords) {
                y += 28f * scale
                canvas.drawText("WORD BY WORD", center, y - guidePaint.fontMetrics.top, guidePaint)
                y += guideHeight + 14f * scale
                canvas.save()
                canvas.translate(sideMargin, y)
                wordLayout!!.draw(canvas)
                canvas.restore()
                y += wordLayout.height
            }

            if (showContext) {
                y += 28f * scale
                canvas.drawText("CONTEXT", center, y - guidePaint.fontMetrics.top, guidePaint)
                y += guideHeight + 10f * scale
                canvas.save()
                canvas.translate(sideMargin, y)
                contextLayout!!.draw(canvas)
                canvas.restore()
            }
            canvas.restore()
        }

        private fun fitWordCards(words: List<Word>, width: Float, height: Float, scale: Float): WordCardLayout {
            var size = max(13f, min(20f * scale, width / 22f))
            var layout = buildWordCards(words, width, size, scale)
            val maxHeight = height * 0.46f
            while (layout.height > maxHeight && size > 10f) {
                size -= 0.75f
                layout = buildWordCards(words, width, size, scale)
            }
            return layout
        }

        private fun buildWordCards(words: List<Word>, width: Float, size: Float, scale: Float): WordCardLayout {
            val arabicPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(16, 55, 43)
                textSize = size * 1.20f
                typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
                textAlign = Paint.Align.CENTER
            }
            val englishPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(22, 62, 50)
                textSize = size * 0.72f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                textAlign = Paint.Align.CENTER
            }
            val gap = max(7f, 10f * scale)
            val cardHeight = max(58f, size * 3.25f)
            val rows = mutableListOf<MutableList<WordCard>>()
            var row = mutableListOf<WordCard>()
            var rowWidth = 0f
            words.forEach { word ->
                val cardWidth = min(width, max(78f * scale, max(arabicPaint.measureText(word.arabic), englishPaint.measureText(word.english)) + 28f * scale))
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

        private fun buildCenteredLayout(text: String, width: Float, paint: Paint, maxLines: Int): StaticLayout {
            return StaticLayout.Builder.obtain(text, 0, text.length, TextPaint(paint), width.toInt())
                .setAlignment(Layout.Alignment.ALIGN_CENTER).setIncludePad(true).setMaxLines(maxLines).build()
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
