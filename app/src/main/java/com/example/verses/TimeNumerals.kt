package com.example.verses

import android.content.Context
import android.text.format.DateFormat
import java.util.Date

/** Formats local times using the device preference selected in the app settings. */
internal object TimeNumerals {
    const val PREFERENCE_KEY = "time_numerals"
    const val SYSTEM_DEFAULT = "system_default"
    const val ARABIC_INDIC = "arabic_indic"

    fun format(context: Context, date: Date): String {
        val formatted = DateFormat.getTimeFormat(context).format(date)
        val preference = context.getSharedPreferences("wallpaper_settings", Context.MODE_PRIVATE)
            .getString(PREFERENCE_KEY, SYSTEM_DEFAULT)
        if (preference != ARABIC_INDIC) return formatted
        return formatted.map { character ->
            when (character) {
                in '0'..'9' -> ('٠'.code + (character - '0')).toChar()
                else -> character
            }
        }.joinToString("")
    }
}
