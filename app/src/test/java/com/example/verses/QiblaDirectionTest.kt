package com.example.verses

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class QiblaDirectionTest {

    private fun angularDistance(a: Double, b: Double): Double {
        val diff = abs(a - b) % 360.0
        return if (diff > 180.0) 360.0 - diff else diff
    }

    @Test
    fun knownCityBearingsMatchReferenceValues() {
        val cases = listOf(
            Triple("London", Pair(51.5074, -0.1278), 118.99),
            Triple("New York", Pair(40.7128, -74.0060), 58.48),
            Triple("Kochi", Pair(9.9312, 76.2673), 292.9),
            Triple("Tokyo", Pair(35.6762, 139.6503), 293.0),
            Triple("Sydney", Pair(-33.8688, 151.2093), 277.5)
        )
        for ((city, coords, expected) in cases) {
            val actual = QiblaDirection.bearingDegrees(coords.first, coords.second)
            assertTrue("$city bearing out of [0, 360): $actual", actual in 0.0..<360.0)
            assertTrue(
                "$city expected ~$expected deg, got $actual deg",
                angularDistance(actual, expected) <= 1.0
            )
        }
    }

    @Test
    fun cardinalPointsAlongKaabaMeridian() {
        val southOfKaaba = QiblaDirection.bearingDegrees(10.0, 39.8262)
        val northOfKaaba = QiblaDirection.bearingDegrees(40.0, 39.8262)
        assertTrue("South of Kaaba should point North (~0 deg), got $southOfKaaba", angularDistance(southOfKaaba, 0.0) < 0.01)
        assertEquals(180.0, northOfKaaba, 0.01)
    }
}
