package com.example.verses

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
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
                    reference = item.optString("ref"),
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
            val horizontalMargin = max(32f * scale, min(width * 0.09f, 88f * scale))
            val colors = themeColors()

            canvas.drawRect(0f, 0f, width, height, Paint().apply {
                shader = LinearGradient(0f, 0f, width, height, colors.first, colors.second, Shader.TileMode.CLAMP)
            })
            if (verse == null) return

            val contentWidth = width - (horizontalMargin * 2f)
            val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(215, 255, 255, 255)
                textSize = max(13f, 23f * scale)
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                letterSpacing = 0.12f
            }
            val arabicPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = max(25f, min(56f * scale, contentWidth / 10f))
                typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
                textAlign = Paint.Align.CENTER
            }
            val englishPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(238, 255, 255, 255)
                textSize = max(15f, min(23f * scale, contentWidth / 22f))
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                textAlign = Paint.Align.CENTER
            }
            val referencePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(215, 255, 255, 255)
                textSize = max(13f, 18f * scale)
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.ITALIC)
                textAlign = Paint.Align.CENTER
            }
            val contextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(220, 255, 255, 255)
                textSize = max(12f, 15f * scale)
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                isSubpixelText = true
            }
            val labelHeight = labelPaint.fontMetrics.bottom - labelPaint.fontMetrics.top
            val arabicHeight = arabicPaint.fontMetrics.bottom - arabicPaint.fontMetrics.top
            val referenceHeight = referencePaint.fontMetrics.bottom - referencePaint.fontMetrics.top
            val english = verse.english.replace(Regex("\\[\\d+\\]"), "").replace(Regex("\\s+"), " ").trim()
            val englishLayout = buildCenteredLayout(english, contentWidth, englishPaint)
            val contextText = "Context: ${verse.context}"
            val contextLayout = buildCenteredTextLayout(contextText, contentWidth, contextPaint)
            val pairs = verse.words.joinToString("   ·   ") { word -> "${word.arabic} — ${word.english}" }
            val guideSize = max(9f, min(17f * scale, contentWidth / 28f))
            val guidePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(245, 199, 105)
                textSize = guideSize
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val guideHeight = guidePaint.fontMetrics.bottom - guidePaint.fontMetrics.top

            val maxWordHeight = height * 0.42f
            var wordSize = max(8f, min(17f * scale, contentWidth / 28f))
            var wordLayout = buildWordLayout(pairs, contentWidth, wordSize)
            while (wordLayout.height > maxWordHeight && wordSize > 8f) {
                wordSize -= 0.75f
                wordLayout = buildWordLayout(pairs, contentWidth, wordSize)
            }

            val totalHeight = labelHeight + (18f * scale) + arabicHeight + (16f * scale) + englishLayout.height + (14f * scale) + referenceHeight + (8f * scale) + contextLayout.height + (28f * scale) + guideHeight + (12f * scale) + wordLayout.height
            var y = max(28f, (height - totalHeight) / 2f)
            val center = width / 2f

            canvas.drawText("VERSE ON UNLOCK", horizontalMargin, y - labelPaint.fontMetrics.top, labelPaint)
            y += labelHeight + (18f * scale)
            canvas.drawText(verse.arabic, center, y - arabicPaint.fontMetrics.top, arabicPaint)
            y += arabicHeight + (16f * scale)
            canvas.save()
            canvas.translate(center - contentWidth / 2f, y)
            englishLayout.draw(canvas)
            canvas.restore()
            y += englishLayout.height + (14f * scale)
            canvas.drawText("Surah ${verse.surah} · Ayah ${verse.ayah} · ${verse.surahMeaning}", center, y - referencePaint.fontMetrics.top, referencePaint)
            y += referenceHeight + (8f * scale)
            canvas.save()
            canvas.translate(center - contentWidth / 2f, y)
            contextLayout.draw(canvas)
            canvas.restore()
            y += contextLayout.height + (28f * scale)
            canvas.drawText("WORD BY WORD", horizontalMargin, y - guidePaint.fontMetrics.top, guidePaint)
            y += guideHeight + (12f * scale)
            canvas.save()
            canvas.translate(horizontalMargin, y)
            wordLayout.draw(canvas)
            canvas.restore()
        }

        private fun themeColors(): Pair<Int, Int> {
            return when (getSharedPreferences("wallpaper_settings", MODE_PRIVATE).getString("theme", "forest")) {
                "midnight" -> Color.rgb(8, 17, 42) to Color.rgb(32, 52, 100)
                "sand" -> Color.rgb(52, 35, 24) to Color.rgb(126, 83, 47)
                "rose" -> Color.rgb(51, 24, 38) to Color.rgb(112, 52, 72)
                else -> Color.rgb(7, 25, 24) to Color.rgb(24, 65, 54)
            }
        }

        private fun buildCenteredLayout(text: String, width: Float, paint: Paint): StaticLayout {
            return StaticLayout.Builder.obtain(text, 0, text.length, TextPaint(paint), width.toInt())
                .setAlignment(Layout.Alignment.ALIGN_CENTER).setIncludePad(true).setMaxLines(4).build()
        }

        private fun buildCenteredTextLayout(text: String, width: Float, paint: TextPaint): StaticLayout {
            return StaticLayout.Builder.obtain(text, 0, text.length, paint, width.toInt())
                .setAlignment(Layout.Alignment.ALIGN_CENTER).setIncludePad(true).setMaxLines(3).build()
        }

        private fun buildWordLayout(text: String, width: Float, size: Float): StaticLayout {
            val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(242, 255, 255, 255)
                textSize = size
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                isSubpixelText = true
            }
            return StaticLayout.Builder.obtain(text, 0, text.length, paint, width.toInt())
                .setAlignment(Layout.Alignment.ALIGN_NORMAL).setIncludePad(true).build()
        }
    }

    private data class Verse(
        val arabic: String,
        val english: String,
        val reference: String,
        val surah: String,
        val surahMeaning: String,
        val ayah: Int,
        val context: String,
        val words: List<Word>
    )
    private data class Word(val arabic: String, val english: String, val transliteration: String)
}
