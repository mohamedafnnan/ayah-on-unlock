package com.example.verses

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class PrayerDndLogicTest {

    private val utc: TimeZone = TimeZone.getTimeZone("UTC")

    private fun utcMillis(year: Int, monthZeroBased: Int, day: Int, hour: Int, minute: Int): Long =
        Calendar.getInstance(utc).apply {
            clear()
            set(year, monthZeroBased, day, hour, minute, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    @Test
    fun fridayMorningBeforeJummahSchedulesSameFriday() {
        // 2026-12-25 is a Friday.
        val now = utcMillis(2026, Calendar.DECEMBER, 25, 9, 0)
        val actual = computeNextJummahStartMillis(
            nowMillis = now,
            jummahTimeMinutes = 13 * 60,
            beforeMinutes = 15,
            timeZone = utc
        )
        val expected = utcMillis(2026, Calendar.DECEMBER, 25, 12, 45)
        assertEquals(expected, actual)
    }

    @Test
    fun fridayAtOrAfterJummahStartSchedulesNextFriday() {
        val exactStart = utcMillis(2026, Calendar.DECEMBER, 25, 12, 45)
        val afterJummah = utcMillis(2026, Calendar.DECEMBER, 25, 14, 0)
        val expectedNextFriday = utcMillis(2027, Calendar.JANUARY, 1, 12, 45)

        assertEquals(
            expectedNextFriday,
            computeNextJummahStartMillis(exactStart, 13 * 60, 15, utc)
        )
        assertEquals(
            expectedNextFriday,
            computeNextJummahStartMillis(afterJummah, 13 * 60, 15, utc)
        )
    }

    @Test
    fun wednesdaySchedulesUpcomingFriday() {
        // 2026-12-23 is a Wednesday.
        val now = utcMillis(2026, Calendar.DECEMBER, 23, 18, 30)
        val actual = computeNextJummahStartMillis(
            nowMillis = now,
            jummahTimeMinutes = 13 * 60,
            beforeMinutes = 15,
            timeZone = utc
        )
        val expected = utcMillis(2026, Calendar.DECEMBER, 25, 12, 45)
        assertEquals(expected, actual)
    }

    @Test
    fun weekendSchedulesUpcomingFriday() {
        // 2026-12-26 is Saturday; 2026-12-27 is Sunday.
        val saturday = utcMillis(2026, Calendar.DECEMBER, 26, 10, 0)
        val sunday = utcMillis(2026, Calendar.DECEMBER, 27, 10, 0)
        val expected = utcMillis(2027, Calendar.JANUARY, 1, 12, 45)

        assertEquals(expected, computeNextJummahStartMillis(saturday, 13 * 60, 15, utc))
        assertEquals(expected, computeNextJummahStartMillis(sunday, 13 * 60, 15, utc))
    }

    @Test
    fun computeJummahDurationMinutesClampsCorrectly() {
        assertEquals(45, computeJummahDurationMinutes(15, 30))
        assertEquals(5, computeJummahDurationMinutes(-10, 0))
        assertEquals(65, computeJummahDurationMinutes(90, -5))
        assertEquals(180, computeJummahDurationMinutes(60, 120))
        assertEquals(180, computeJummahDurationMinutes(120, 200))
    }
}
