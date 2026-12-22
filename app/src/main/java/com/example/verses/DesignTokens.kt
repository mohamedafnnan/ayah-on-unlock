package com.example.verses

import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * Pure Kotlin design system tokens and contrast/script utilities for Ayah on Unlock.
 *
 * Intentionally avoids `android.*` imports so JVM unit tests run directly without Robolectric.
 */
object DesignTokens {
    const val PREF_THEME_MODE = "theme_mode"
    const val PREF_THEME_PALETTE = "app_theme_palette"
    const val PREF_LEGACY_DARK_THEME = "app_dark_theme"

    enum class AppThemePalette(val key: String, val label: String, val darkOnly: Boolean = false) {
        CONTEMPORARY("contemporary", "Contemporary"),
        EDITORIAL("editorial", "Editorial"),
        MIDNIGHT("midnight", "Midnight", darkOnly = true),
        CALM("calm", "Calm");

        companion object {
            fun fromKey(key: String?): AppThemePalette =
                values().firstOrNull { it.key.equals(key?.trim(), ignoreCase = true) } ?: CONTEMPORARY
        }
    }

    enum class AppThemeMode(val key: String, val label: String) {
        SYSTEM("system", "System"),
        LIGHT("light", "Light"),
        DARK("dark", "Dark");

        companion object {
            fun fromKey(key: String?): AppThemeMode? =
                values().firstOrNull { it.key.equals(key?.trim(), ignoreCase = true) }
        }
    }

    data class ThemeColors(
        val name: String,
        val isDark: Boolean,
        val bgCanvas: Int,
        val surfaceCard: Int,
        val surfaceElevated: Int,
        val surfaceSelected: Int,
        val borderSubtle: Int,
        val primary: Int,
        val onPrimary: Int,
        val accent: Int,
        val accentWarm: Int,
        val textPrimary: Int,
        val textSecondary: Int,
        val textMuted: Int,
        val statusSuccess: Int,
        val statusDanger: Int,
        val statusDangerBg: Int
    )

    data class ResolvedTheme(
        val palette: AppThemePalette,
        val mode: AppThemeMode,
        val isDark: Boolean,
        val colors: ThemeColors
    )

    val contemporaryLight = ThemeColors(
        name = "Contemporary Light",
        isDark = false,
        bgCanvas = 0xFFF4F6F1.toInt(),
        surfaceCard = 0xFFFFFFFF.toInt(),
        surfaceElevated = 0xFFEAF0EA.toInt(),
        surfaceSelected = 0xFFE0EFE7.toInt(),
        borderSubtle = 0xFFCED8D0.toInt(),
        primary = 0xFF123D35.toInt(),
        onPrimary = 0xFFFFFFFF.toInt(),
        accent = 0xFF2A6B5A.toInt(),
        accentWarm = 0xFF8A5A2B.toInt(),
        textPrimary = 0xFF17231F.toInt(),
        textSecondary = 0xFF4A5750.toInt(),
        textMuted = 0xFF5B685F.toInt(),
        statusSuccess = 0xFF1F6D4A.toInt(),
        statusDanger = 0xFFB42318.toInt(),
        statusDangerBg = 0xFFFDECEC.toInt()
    )

    val contemporaryDark = ThemeColors(
        name = "Contemporary Dark",
        isDark = true,
        bgCanvas = 0xFF101715.toInt(),
        surfaceCard = 0xFF18211E.toInt(),
        surfaceElevated = 0xFF202B27.toInt(),
        surfaceSelected = 0xFF243A32.toInt(),
        borderSubtle = 0xFF35433D.toInt(),
        primary = 0xFF286C50.toInt(),
        onPrimary = 0xFFFFFFFF.toInt(),
        accent = 0xFF89D5B5.toInt(),
        accentWarm = 0xFFE2B26B.toInt(),
        textPrimary = 0xFFEAF0EC.toInt(),
        textSecondary = 0xFFB6C2BB.toInt(),
        textMuted = 0xFF93A29A.toInt(),
        statusSuccess = 0xFF7AD0A6.toInt(),
        statusDanger = 0xFFF59B94.toInt(),
        statusDangerBg = 0xFF381C1B.toInt()
    )

    val editorialLight = ThemeColors(
        name = "Editorial Light",
        isDark = false,
        bgCanvas = 0xFFF7F1E3.toInt(),
        surfaceCard = 0xFFFFFBF2.toInt(),
        surfaceElevated = 0xFFEDE3CE.toInt(),
        surfaceSelected = 0xFFE6ECDF.toInt(),
        borderSubtle = 0xFFD6C8AE.toInt(),
        primary = 0xFF1B4338.toInt(),
        onPrimary = 0xFFFFFBF2.toInt(),
        accent = 0xFF2A6B5A.toInt(),
        accentWarm = 0xFF7E4F22.toInt(),
        textPrimary = 0xFF231D15.toInt(),
        textSecondary = 0xFF594E40.toInt(),
        textMuted = 0xFF665A4B.toInt(),
        statusSuccess = 0xFF216645.toInt(),
        statusDanger = 0xFF9E2A2B.toInt(),
        statusDangerBg = 0xFFFBE9E7.toInt()
    )

    val editorialDark = ThemeColors(
        name = "Editorial Dark",
        isDark = true,
        bgCanvas = 0xFF191612.toInt(),
        surfaceCard = 0xFF221E18.toInt(),
        surfaceElevated = 0xFF2C271F.toInt(),
        surfaceSelected = 0xFF2A332B.toInt(),
        borderSubtle = 0xFF423A2F.toInt(),
        primary = 0xFF2A6B5A.toInt(),
        onPrimary = 0xFFFFFBF2.toInt(),
        accent = 0xFFE5BE75.toInt(),
        accentWarm = 0xFFD9A86C.toInt(),
        textPrimary = 0xFFF3ECE0.toInt(),
        textSecondary = 0xFFC7BAA4.toInt(),
        textMuted = 0xFFA69984.toInt(),
        statusSuccess = 0xFF84CFA6.toInt(),
        statusDanger = 0xFFF29E96.toInt(),
        statusDangerBg = 0xFF3B1E1B.toInt()
    )

    val midnightDark = ThemeColors(
        name = "Midnight Dark",
        isDark = true,
        bgCanvas = 0xFF0A1714.toInt(),
        surfaceCard = 0xFF102420.toInt(),
        surfaceElevated = 0xFF16312B.toInt(),
        surfaceSelected = 0xFF1D4239.toInt(),
        borderSubtle = 0xFF284A42.toInt(),
        primary = 0xFF246352.toInt(),
        onPrimary = 0xFFFFFFFF.toInt(),
        accent = 0xFFF6CD72.toInt(),
        accentWarm = 0xFFE8B968.toInt(),
        textPrimary = 0xFFEDF4F0.toInt(),
        textSecondary = 0xFFB5C9C1.toInt(),
        textMuted = 0xFF8FA89E.toInt(),
        statusSuccess = 0xFF7ED8B2.toInt(),
        statusDanger = 0xFFF7A199.toInt(),
        statusDangerBg = 0xFF381A1A.toInt()
    )

    val calmLight = ThemeColors(
        name = "Calm Light",
        isDark = false,
        bgCanvas = 0xFFF3F4F2.toInt(),
        surfaceCard = 0xFFFAFBFA.toInt(),
        surfaceElevated = 0xFFE8ECE9.toInt(),
        surfaceSelected = 0xFFDFE8E4.toInt(),
        borderSubtle = 0xFFD5DCD7.toInt(),
        primary = 0xFF234840.toInt(),
        onPrimary = 0xFFFFFFFF.toInt(),
        accent = 0xFF346256.toInt(),
        accentWarm = 0xFF7C5630.toInt(),
        textPrimary = 0xFF1E2523.toInt(),
        textSecondary = 0xFF525C58.toInt(),
        textMuted = 0xFF606A66.toInt(),
        statusSuccess = 0xFF2B6A4F.toInt(),
        statusDanger = 0xFFA63232.toInt(),
        statusDangerBg = 0xFFF9ECEC.toInt()
    )

    val calmDark = ThemeColors(
        name = "Calm Dark",
        isDark = true,
        bgCanvas = 0xFF151817.toInt(),
        surfaceCard = 0xFF1E2221.toInt(),
        surfaceElevated = 0xFF272C2A.toInt(),
        surfaceSelected = 0xFF263530.toInt(),
        borderSubtle = 0xFF363E3B.toInt(),
        primary = 0xFF2F6254.toInt(),
        onPrimary = 0xFFFFFFFF.toInt(),
        accent = 0xFF98CEB8.toInt(),
        accentWarm = 0xFFCFA66E.toInt(),
        textPrimary = 0xFFE6EAE8.toInt(),
        textSecondary = 0xFFB2BBB7.toInt(),
        textMuted = 0xFF909B96.toInt(),
        statusSuccess = 0xFF87C9AB.toInt(),
        statusDanger = 0xFFEFA29C.toInt(),
        statusDangerBg = 0xFF331E1D.toInt()
    )

    val allVariants: List<ThemeColors> = listOf(
        contemporaryLight,
        contemporaryDark,
        editorialLight,
        editorialDark,
        midnightDark,
        calmLight,
        calmDark
    )

    fun resolve(
        paletteKey: String?,
        modeKey: String?,
        systemNight: Boolean,
        legacyDarkPref: Boolean? = null
    ): ResolvedTheme {
        val palette = AppThemePalette.fromKey(paletteKey)
        val explicitMode = AppThemeMode.fromKey(modeKey)
        val mode = explicitMode ?: when (legacyDarkPref) {
            true -> AppThemeMode.DARK
            false -> AppThemeMode.LIGHT
            null -> AppThemeMode.SYSTEM
        }
        val isDark = when (mode) {
            AppThemeMode.SYSTEM -> systemNight
            AppThemeMode.LIGHT -> false
            AppThemeMode.DARK -> true
        }
        val colors = when (palette) {
            AppThemePalette.CONTEMPORARY -> if (isDark) contemporaryDark else contemporaryLight
            AppThemePalette.EDITORIAL -> if (isDark) editorialDark else editorialLight
            AppThemePalette.MIDNIGHT -> if (isDark) midnightDark else contemporaryLight
            AppThemePalette.CALM -> if (isDark) calmDark else calmLight
        }
        return ResolvedTheme(
            palette = palette,
            mode = mode,
            isDark = colors.isDark,
            colors = colors
        )
    }

    /**
     * Exact WCAG 2.1 contrast ratio between two opaque ARGB colors.
     */
    fun contrastRatio(fg: Int, bg: Int): Double {
        val l1 = relativeLuminance(fg)
        val l2 = relativeLuminance(bg)
        val lighter = max(l1, l2)
        val darker = min(l1, l2)
        return (lighter + 0.05) / (darker + 0.05)
    }

    private fun relativeLuminance(argb: Int): Double {
        val r = linearizeChannel((argb shr 16) and 0xFF)
        val g = linearizeChannel((argb shr 8) and 0xFF)
        val b = linearizeChannel(argb and 0xFF)
        return 0.2126 * r + 0.7152 * g + 0.0722 * b
    }

    private fun linearizeChannel(channel: Int): Double {
        val srgb = channel / 255.0
        return if (srgb <= 0.04045) srgb / 12.92 else ((srgb + 0.055) / 1.055).pow(2.4)
    }

    fun containsArabic(text: CharSequence?): Boolean {
        if (text.isNullOrEmpty()) return false
        var i = 0
        while (i < text.length) {
            val cp = Character.codePointAt(text, i)
            if (cp in 0x0600..0x06FF || cp in 0x0750..0x077F || cp in 0x08A0..0x08FF ||
                cp in 0xFB50..0xFDFF || cp in 0xFE70..0xFEFF
            ) return true
            i += Character.charCount(cp)
        }
        return false
    }

    fun containsMalayalam(text: CharSequence?): Boolean {
        if (text.isNullOrEmpty()) return false
        var i = 0
        while (i < text.length) {
            val cp = Character.codePointAt(text, i)
            if (cp in 0x0D00..0x0D7F) return true
            i += Character.charCount(cp)
        }
        return false
    }
}

object DesignSpace {
    const val XS = 4
    const val SM = 8
    const val MD = 12
    const val LG = 16
    const val XL = 20
    const val XXL = 24
    const val XXXL = 32
}

object DesignRadius {
    const val XS = 6
    const val SM = 10
    const val MD = 14
    const val LG = 18
    const val XL = 24
    const val FULL = 999
}
