package com.example.verses

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.View
import java.util.Date
import kotlin.math.max

/** Compact visual summary of the daylight/prayer progression for the current day. */
internal class PrayerDayDialView(context: Context) : View(context) {
    private val density = resources.displayMetrics.density
    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFD9E0DA.toInt()
        style = Paint.Style.STROKE
        strokeWidth = 14f * density
        strokeCap = Paint.Cap.ROUND
    }
    private val progressPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF2A6B5A.toInt()
        style = Paint.Style.STROKE
        strokeWidth = 14f * density
        strokeCap = Paint.Cap.ROUND
    }
    private val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF7D8B82.toInt()
        strokeWidth = 2f * density
        strokeCap = Paint.Cap.ROUND
    }
    private val markerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFF0B84B.toInt()
        style = Paint.Style.FILL
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF17231F.toInt()
        textAlign = Paint.Align.CENTER
        typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
    }

    private val bounds = RectF()

    var events: List<PrayerEvent> = emptyList()
        set(value) { field = value; invalidate() }
    var nextEvent: PrayerEvent? = null
        set(value) { field = value; invalidate() }
    var now: Date = Date()
        set(value) { field = value; invalidate() }

    fun applyTheme(trackColor: Int, progressColor: Int, tickColor: Int, markerColor: Int, textColor: Int) {
        trackPaint.color = trackColor
        progressPaint.color = progressColor
        tickPaint.color = tickColor
        markerPaint.color = markerColor
        textPaint.color = textColor
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width / 2f
        val cy = height / 2f
        val radius = max(1f, minOf(width, height) * 0.31f)
        bounds.set(cx - radius, cy - radius, cx + radius, cy + radius)
        canvas.drawCircle(cx, cy, radius, trackPaint)

        val first = events.minOfOrNull { it.time.time }
        val last = events.maxOfOrNull { it.time.time }
        if (first != null && last != null && last > first) {
            val progress = ((now.time - first).toFloat() / (last - first).toFloat()).coerceIn(0f, 1f)
            canvas.drawArc(bounds, -90f, progress * 360f, false, progressPaint)
        }

        for (i in 0 until 24) {
            val angle = Math.toRadians((i * 15 - 90).toDouble())
            val outer = radius + 20f * density
            val inner = outer - if (i % 3 == 0) 11f * density else 6f * density
            canvas.drawLine(
                cx + Math.cos(angle).toFloat() * inner,
                cy + Math.sin(angle).toFloat() * inner,
                cx + Math.cos(angle).toFloat() * outer,
                cy + Math.sin(angle).toFloat() * outer,
                tickPaint
            )
        }

        events.forEach { event ->
            val firstTime = first ?: return@forEach
            val lastTime = last ?: return@forEach
            val fraction = ((event.time.time - firstTime).toFloat() / (lastTime - firstTime).toFloat()).coerceIn(0f, 1f)
            val angle = Math.toRadians((fraction * 360f - 90f).toDouble())
            canvas.drawCircle(
                cx + Math.cos(angle).toFloat() * (radius + 20f * density),
                cy + Math.sin(angle).toFloat() * (radius + 20f * density),
                4f * density,
                markerPaint
            )
        }

        textPaint.textSize = 14f * resources.displayMetrics.scaledDensity
        canvas.drawText("TODAY", cx, cy - 6f * density, textPaint)
        textPaint.textSize = 19f * resources.displayMetrics.scaledDensity
        canvas.drawText(nextEvent?.name ?: "Prayer", cx, cy + 19f * density, textPaint)
    }
}
