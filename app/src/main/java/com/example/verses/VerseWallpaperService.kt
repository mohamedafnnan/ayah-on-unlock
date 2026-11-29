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
                    Word(
                        arabic = word.optString("ar"),
                        english = word.optString("en"),
                        transliteration = word.optString("tr")
                    )
                }
                Verse(
                    arabic = item.optString("ar"),
                    english = item.optString("en"),
                    reference = item.optString("ref"),
                    words = words
                )
            }
        }

        private fun chooseVerse() {
            if (verses.isNotEmpty()) {
                currentVerse = verses[random.nextInt(verses.size)]
            }
        }

        private fun drawFrame() {
            val holder = surfaceHolder
            val canvas = try {
                holder.lockCanvas()
            } catch (_: Exception) {
                null
            } ?: return

            try {
                drawWallpaper(canvas, currentVerse)
            } finally {
                holder.unlockCanvasAndPost(canvas)
            }
        }

        private fun drawWallpaper(canvas: Canvas, verse: Verse?) {
            val width = canvas.width.toFloat()
            val height = canvas.height.toFloat()
            val scale = min(width, height) / 1080f
            val margin = 72f * scale

            canvas.drawRect(
                0f, 0f, width, height,
                Paint().apply {
                    shader = LinearGradient(
                        0f, 0f, width, height,
                        Color.rgb(7, 25, 24),
                        Color.rgb(24, 65, 54),
                        Shader.TileMode.CLAMP
                    )
                }
            )

            if (verse == null) return

            val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(168, 211, 190)
                textSize = 24f * scale
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                letterSpacing = 0.12f
            }
            canvas.drawText("VERSE ON UNLOCK", margin, margin, labelPaint)

            val arabicPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 54f * scale
                typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
                textAlign = Paint.Align.CENTER
            }
            val arabicY = margin + 118f * scale
            canvas.drawText(verse.arabic, width / 2f, arabicY, arabicPaint)

            val englishPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(224, 239, 231)
                textSize = 22f * scale
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                textAlign = Paint.Align.CENTER
            }
            val english = verse.english.replace(Regex("\\[\\d+\\]"), "")
            drawWrappedText(canvas, english, width / 2f, arabicY + 64f * scale, width - 2f * margin, englishPaint, 2)

            val referencePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(158, 201, 179)
                textSize = 18f * scale
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.ITALIC)
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText(verse.reference, width / 2f, arabicY + 150f * scale, referencePaint)

            val guideTop = arabicY + 205f * scale
            val guideLabel = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(245, 199, 105)
                textSize = 17f * scale
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            canvas.drawText("WORD BY WORD", margin, guideTop, guideLabel)

            val pairs = verse.words.joinToString("   ·   ") { word ->
                "${word.arabic} — ${word.english}"
            }
            val availableHeight = height - guideTop - margin
            var wordSize = 17f * scale
            var layout = buildLayout(pairs, width - 2f * margin, wordSize)
            while (layout.height > availableHeight && wordSize > 9f * scale) {
                wordSize -= 1f * scale
                layout = buildLayout(pairs, width - 2f * margin, wordSize)
            }
            canvas.save()
            canvas.translate(margin, guideTop + 28f * scale)
            layout.draw(canvas)
            canvas.restore()
        }

        private fun drawWrappedText(canvas: Canvas, text: String, centerX: Float, top: Float, maxWidth: Float, paint: Paint, maxLines: Int) {
            val layout = StaticLayout.Builder.obtain(
                text, 0, text.length,
                TextPaint(paint), maxWidth.toInt()
            ).setAlignment(Layout.Alignment.ALIGN_CENTER).setMaxLines(maxLines).build()
            canvas.save()
            canvas.translate(centerX - maxWidth / 2f, top)
            layout.draw(canvas)
            canvas.restore()
        }

        private fun buildLayout(text: String, width: Float, size: Float): StaticLayout {
            val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(232, 244, 237)
                textSize = size
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                isSubpixelText = true
            }
            return StaticLayout.Builder.obtain(text, 0, text.length, paint, width.toInt())
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setIncludePad(true)
                .build()
        }
    }

    private data class Verse(
        val arabic: String,
        val english: String,
        val reference: String,
        val words: List<Word>
    )

    private data class Word(
        val arabic: String,
        val english: String,
        val transliteration: String
    )
}
