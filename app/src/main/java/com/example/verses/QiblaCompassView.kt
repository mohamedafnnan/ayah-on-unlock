package com.example.verses

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.view.View
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

internal object QiblaDirection {
    private const val KAABA_LATITUDE = 21.4225
    private const val KAABA_LONGITUDE = 39.8262

    fun bearingDegrees(latitude: Double, longitude: Double): Double {
        val phi1 = Math.toRadians(latitude)
        val phi2 = Math.toRadians(KAABA_LATITUDE)
        val deltaLambda = Math.toRadians(KAABA_LONGITUDE - longitude)
        val y = sin(deltaLambda)
        val x = cos(phi1) * tan(phi2) - sin(phi1) * cos(deltaLambda)
        return (Math.toDegrees(atan2(y, x)) + 360.0) % 360.0
    }
}

internal class QiblaCompassView(context: Context) : View(context) {
    private val dialPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFDCE4DC.toInt()
        style = Paint.Style.STROKE
        strokeWidth = resources.displayMetrics.density * 2f
    }
    private val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF5B685F.toInt()
        strokeWidth = resources.displayMetrics.density * 1.5f
    }
    private val arrowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF1D493D.toInt()
        style = Paint.Style.FILL
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF202923.toInt()
        textAlign = Paint.Align.CENTER
        textSize = resources.displayMetrics.scaledDensity * 17f
        typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
    }
    private val arrowPath = Path()
    var relativeBearing: Float = 0f
        set(value) { field = value; invalidate() }

    fun applyTheme(dialColor: Int, tickColor: Int, arrowColor: Int, textColor: Int) {
        dialPaint.color = dialColor
        tickPaint.color = tickColor
        arrowPaint.color = arrowColor
        textPaint.color = textColor
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width / 2f
        val cy = height / 2f
        val radius = (minOf(width, height) * 0.39f)
        canvas.drawCircle(cx, cy, radius, dialPaint)
        for (degree in 0 until 360 step 15) {
            val radians = Math.toRadians(degree.toDouble())
            val inner = radius - if (degree % 45 == 0) 13f else 7f
            canvas.drawLine(
                cx + sin(radians).toFloat() * inner,
                cy - cos(radians).toFloat() * inner,
                cx + sin(radians).toFloat() * radius,
                cy - cos(radians).toFloat() * radius,
                tickPaint
            )
        }
        textPaint.textSize = resources.displayMetrics.scaledDensity * 17f
        canvas.drawText("N", cx, cy - radius - 18f, textPaint)
        canvas.save()
        canvas.rotate(relativeBearing, cx, cy)
        arrowPath.reset()
        arrowPath.moveTo(cx, cy - radius * 0.72f)
        arrowPath.lineTo(cx - radius * 0.12f, cy + radius * 0.13f)
        arrowPath.lineTo(cx, cy + radius * 0.04f)
        arrowPath.lineTo(cx + radius * 0.12f, cy + radius * 0.13f)
        arrowPath.close()
        canvas.drawPath(arrowPath, arrowPaint)
        canvas.drawCircle(cx, cy, radius * 0.07f, arrowPaint)
        canvas.restore()
        textPaint.textSize = resources.displayMetrics.scaledDensity * 13f
        canvas.drawText("QIBLA", cx, cy + radius + 30f, textPaint)
    }
}
