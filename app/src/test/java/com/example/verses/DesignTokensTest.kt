package com.example.verses

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DesignTokensTest {
    @Test
    fun allSevenVariantsMeetWcagAaForSemanticPairs() {
        assertEquals(7, DesignTokens.allVariants.size)
        val minimumContrast = 4.5

        for (variant in DesignTokens.allVariants) {
            val checks = listOf(
                "textPrimary/bgCanvas" to (variant.textPrimary to variant.bgCanvas),
                "textPrimary/surfaceCard" to (variant.textPrimary to variant.surfaceCard),
                "textSecondary/surfaceCard" to (variant.textSecondary to variant.surfaceCard),
                "textMuted/surfaceCard" to (variant.textMuted to variant.surfaceCard),
                "onPrimary/primary" to (variant.onPrimary to variant.primary),
                "accent/surfaceCard" to (variant.accent to variant.surfaceCard),
                "accentWarm/surfaceCard" to (variant.accentWarm to variant.surfaceCard),
                "statusSuccess/surfaceCard" to (variant.statusSuccess to variant.surfaceCard),
                "statusDanger/surfaceCard" to (variant.statusDanger to variant.surfaceCard)
            )
            for ((pairName, colors) in checks) {
                val ratio = DesignTokens.contrastRatio(colors.first, colors.second)
                assertTrue(
                    "${variant.name} $pairName contrast $ratio is below $minimumContrast:1",
                    ratio >= minimumContrast
                )
            }
        }
    }

    @Test
    fun contrastRatioMatchesKnownReferenceValues() {
        assertEquals(21.0, DesignTokens.contrastRatio(0xFFFFFFFF.toInt(), 0xFF000000.toInt()), 0.01)
        assertEquals(1.0, DesignTokens.contrastRatio(0xFF123D35.toInt(), 0xFF123D35.toInt()), 0.001)
        assertTrue(DesignTokens.contrastRatio(0xFFFFFFFF.toInt(), 0xFF123D35.toInt()) > 12.0)
    }

    @Test
    fun resolveHandlesExplicitModeSystemAndLegacyDarkPref() {
        val legacyDark = DesignTokens.resolve(
            paletteKey = null,
            modeKey = null,
            systemNight = false,
            legacyDarkPref = true
        )
        assertEquals(DesignTokens.AppThemePalette.CONTEMPORARY, legacyDark.palette)
        assertEquals(DesignTokens.AppThemeMode.DARK, legacyDark.mode)
        assertTrue(legacyDark.isDark)
        assertEquals(DesignTokens.contemporaryDark, legacyDark.colors)

        val legacyLight = DesignTokens.resolve(
            paletteKey = null,
            modeKey = null,
            systemNight = true,
            legacyDarkPref = false
        )
        assertEquals(DesignTokens.AppThemeMode.LIGHT, legacyLight.mode)
        assertFalse(legacyLight.isDark)
        assertEquals(DesignTokens.contemporaryLight, legacyLight.colors)

        val systemDark = DesignTokens.resolve(
            paletteKey = "editorial",
            modeKey = "system",
            systemNight = true,
            legacyDarkPref = false
        )
        assertEquals(DesignTokens.AppThemePalette.EDITORIAL, systemDark.palette)
        assertEquals(DesignTokens.AppThemeMode.SYSTEM, systemDark.mode)
        assertTrue(systemDark.isDark)
        assertEquals(DesignTokens.editorialDark, systemDark.colors)

        val systemLight = DesignTokens.resolve(
            paletteKey = "calm",
            modeKey = "system",
            systemNight = false,
            legacyDarkPref = true
        )
        assertEquals(DesignTokens.calmLight, systemLight.colors)
        assertFalse(systemLight.isDark)

        val midnightLightFallback = DesignTokens.resolve(
            paletteKey = "midnight",
            modeKey = "system",
            systemNight = false,
            legacyDarkPref = null
        )
        assertEquals(DesignTokens.AppThemePalette.MIDNIGHT, midnightLightFallback.palette)
        assertFalse(midnightLightFallback.isDark)
        assertEquals(DesignTokens.contemporaryLight, midnightLightFallback.colors)

        val midnightDark = DesignTokens.resolve(
            paletteKey = "midnight",
            modeKey = "dark",
            systemNight = false,
            legacyDarkPref = false
        )
        assertTrue(midnightDark.isDark)
        assertEquals(DesignTokens.midnightDark, midnightDark.colors)
    }

    @Test
    fun scriptDetectionFindsArabicAndMalayalamAccurately() {
        assertTrue(DesignTokens.containsArabic("السلام عليكم"))
        assertTrue(DesignTokens.containsArabic("Ayah: بِسْمِ اللَّهِ"))
        assertFalse(DesignTokens.containsArabic("Peace be upon you"))
        assertFalse(DesignTokens.containsArabic("മലയാളം"))
        assertFalse(DesignTokens.containsArabic(null))

        assertTrue(DesignTokens.containsMalayalam("ഖുർആൻ"))
        assertTrue(DesignTokens.containsMalayalam("Home · ഹോം"))
        assertFalse(DesignTokens.containsMalayalam("Home"))
        assertFalse(DesignTokens.containsMalayalam("السلام عليكم"))
        assertFalse(DesignTokens.containsMalayalam(""))
    }
}
