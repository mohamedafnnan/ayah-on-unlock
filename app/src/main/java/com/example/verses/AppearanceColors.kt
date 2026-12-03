package com.example.verses

import android.content.SharedPreferences
import android.graphics.Color
import kotlin.math.roundToInt

/** Shared wallpaper color state and contrast decisions for settings and the live wallpaper. */
object AppearanceColors {
    const val PREFERENCE_KEY = "wallpaper_background_color"
    const val PRESET_KEY = "wallpaper_preset"
    const val NO_CUSTOM_COLOR = Int.MIN_VALUE

    data class StandardColor(val key: String, val label: String, val color: Int)

    val standardColors = listOf(
        StandardColor("black", "Black", Color.BLACK),
        StandardColor("white", "White", Color.WHITE),
        StandardColor("forest", "Forest", Color.rgb(18, 61, 53)),
        StandardColor("navy", "Navy", Color.rgb(23, 50, 77)),
        StandardColor("plum", "Plum", Color.rgb(74, 37, 69)),
        StandardColor("sand", "Sand", Color.rgb(220, 201, 161)),
        StandardColor("slate", "Slate", Color.rgb(70, 81, 92))
    )

    fun wallpaperBackground(preferences: SharedPreferences): Int {
        val preset = preferences.getString(PRESET_KEY, null)
        standardColors.firstOrNull { it.key == preset }?.let { return it.color }
        val custom = preferences.getInt(PREFERENCE_KEY, NO_CUSTOM_COLOR)
        return if (isOpaque(custom)) custom else if (preferences.getString("theme", "black") == "white") Color.WHITE else Color.BLACK
    }

    fun isOpaque(color: Int): Boolean = Color.alpha(color) == 255

    fun isLight(color: Int): Boolean = luminance(color) > 0.52

    fun luminance(color: Int): Double {
        fun channel(value: Int): Double {
            val normalized = value / 255.0
            return if (normalized <= 0.03928) normalized / 12.92 else Math.pow((normalized + 0.055) / 1.055, 2.4)
        }
        return 0.2126 * channel(Color.red(color)) + 0.7152 * channel(Color.green(color)) + 0.0722 * channel(Color.blue(color))
    }

    fun primaryText(background: Int): Int = if (isLight(background)) Color.rgb(18, 24, 21) else Color.WHITE

    fun secondaryText(background: Int): Int = if (isLight(background)) Color.rgb(48, 58, 52) else Color.rgb(239, 246, 242)

    /** Bright turquoise accent sampled from the supplied wallpaper palette. */
    fun accent(background: Int): Int = if (isLight(background)) Color.rgb(18, 61, 53) else Color.rgb(59, 215, 197)

    fun contextPanel(background: Int): Int {
        val target = if (isLight(background)) Color.WHITE else Color.BLACK
        return blend(background, target, if (isLight(background)) 0.72f else 0.62f)
    }

    fun wordCardFill(background: Int): Int = if (isLight(background)) blend(background, Color.WHITE, 0.72f) else Color.rgb(242, 248, 244)

    fun toHex(color: Int): String = String.format("#%02X%02X%02X", Color.red(color), Color.green(color), Color.blue(color))

    fun parseHex(value: String): Int? {
        val normalized = value.trim().removePrefix("#")
        if (!Regex("^[0-9A-Fa-f]{6}$").matches(normalized)) return null
        return runCatching { Color.rgb(normalized.substring(0, 2).toInt(16), normalized.substring(2, 4).toInt(16), normalized.substring(4, 6).toInt(16)) }.getOrNull()
    }

    private fun blend(first: Int, second: Int, amount: Float): Int {
        val t = amount.coerceIn(0f, 1f)
        return Color.rgb(
            (Color.red(first) + (Color.red(second) - Color.red(first)) * t).roundToInt(),
            (Color.green(first) + (Color.green(second) - Color.green(first)) * t).roundToInt(),
            (Color.blue(first) + (Color.blue(second) - Color.blue(first)) * t).roundToInt()
        )
    }
}
