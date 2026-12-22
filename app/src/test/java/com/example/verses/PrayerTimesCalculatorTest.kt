package com.example.verses

import com.batoulapps.adhan.CalculationMethod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.abs

class PrayerTimesCalculatorTest {

    private fun utcDate(year: Int, monthOneBased: Int, day: Int): java.util.Date {
        return Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(year, monthOneBased - 1, day, 12, 0, 0)
        }.time
    }

    private fun assertChronologicalOrder(times: CalculatedPrayerTimes, label: String) {
        assertTrue("$label: fajr < sunrise", times.fajr.before(times.sunrise))
        assertTrue("$label: sunrise < dhuhr", times.sunrise.before(times.dhuhr))
        assertTrue("$label: dhuhr < asr", times.dhuhr.before(times.asr))
        assertTrue("$label: asr < maghrib", times.asr.before(times.maghrib))
        assertTrue("$label: maghrib < isha", times.maghrib.before(times.isha))
    }

    @Test
    fun makkahProducesValidOrderedTimesNearSolarNoon() {
        val date = utcDate(2026, 3, 20)
        val times = PrayerTimesCalculator.calculate(
            latitude = 21.4225,
            longitude = 39.8262,
            date = date,
            method = CalculationMethod.UMM_AL_QURA
        )
        assertChronologicalOrder(times, "Makkah")

        // Solar noon in Makkah (lon 39.8262E) on equinox is ~09:28 UTC.
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { time = times.dhuhr }
        val minutesOfDayUtc = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        val expectedUtcMinutes = 9 * 60 + 28
        assertTrue(
            "Expected Makkah Dhuhr near $expectedUtcMinutes UTC minutes, got $minutesOfDayUtc",
            abs(minutesOfDayUtc - expectedUtcMinutes) <= 25
        )
    }

    @Test
    fun londonAndKochiProduceValidOrderedTimes() {
        val date = utcDate(2026, 6, 21)
        val london = PrayerTimesCalculator.calculate(
            latitude = 51.5074,
            longitude = -0.1278,
            date = date,
            method = CalculationMethod.MUSLIM_WORLD_LEAGUE
        )
        val kochi = PrayerTimesCalculator.calculate(
            latitude = 9.9312,
            longitude = 76.2673,
            date = date,
            method = CalculationMethod.KARACHI
        )
        assertChronologicalOrder(london, "London")
        assertChronologicalOrder(kochi, "Kochi")
    }

    @Test
    fun hanafiAsrIsStrictlyLaterThanShafiAsr() {
        val date = utcDate(2026, 9, 22)
        val shafi = PrayerTimesCalculator.calculate(
            latitude = 21.4225,
            longitude = 39.8262,
            date = date,
            method = CalculationMethod.MUSLIM_WORLD_LEAGUE,
            hanafiAsr = false
        )
        val hanafi = PrayerTimesCalculator.calculate(
            latitude = 21.4225,
            longitude = 39.8262,
            date = date,
            method = CalculationMethod.MUSLIM_WORLD_LEAGUE,
            hanafiAsr = true
        )
        assertTrue("Hanafi Asr must be strictly later than Shafi'i Asr", hanafi.asr.after(shafi.asr))
        assertEquals(shafi.dhuhr.time.toDouble(), hanafi.dhuhr.time.toDouble(), 1000.0)
        assertEquals(shafi.maghrib.time.toDouble(), hanafi.maghrib.time.toDouble(), 1000.0)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsLatitudeOutOfRange() {
        PrayerTimesCalculator.calculate(latitude = 91.0, longitude = 0.0, date = utcDate(2026, 1, 1))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsLongitudeOutOfRange() {
        PrayerTimesCalculator.calculate(latitude = 0.0, longitude = 181.0, date = utcDate(2026, 1, 1))
    }
}
