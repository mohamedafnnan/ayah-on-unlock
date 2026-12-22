package com.example.verses

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SpacedRepetitionEngineTest {

    private fun newCard(id: String = "1:1-7") = MemorizationCard(
        id = id,
        surahNumber = 1,
        startAyah = 1,
        endAyah = 7
    )

    @Test
    fun newCardIsImmediatelyDue() {
        val card = newCard()
        assertTrue(SpacedRepetitionEngine.isDue(card, nowMs = 1_000L))
    }

    @Test
    fun againResetsRepetitionsIncreasesDifficultyAndSchedulesShortRetry() {
        val reviewed = SpacedRepetitionEngine.review(
            newCard().copy(
                state = MemorizationState.REVIEWING,
                repetitions = 4,
                intervalDays = 14,
                easeFactor = 2.5,
                difficulty = 2
            ),
            RecallQuality.AGAIN,
            nowMs = 10_000L
        )
        assertEquals(MemorizationState.LEARNING, reviewed.state)
        assertEquals(0, reviewed.repetitions)
        assertEquals(0, reviewed.intervalDays)
        assertEquals(3, reviewed.difficulty)
        assertEquals(10_000L, reviewed.lastReviewMs)
        assertEquals(10_000L + SpacedRepetitionEngine.AGAIN_RETRY_DELAY_MS, reviewed.nextReviewMs)
        assertFalse(SpacedRepetitionEngine.isDue(reviewed, nowMs = 10_000L + 60_000L))
        assertTrue(SpacedRepetitionEngine.isDue(reviewed, nowMs = reviewed.nextReviewMs))
    }

    @Test
    fun easeFactorNeverDropsBelowMinimum() {
        var card = newCard().copy(easeFactor = 1.4)
        repeat(5) {
            card = SpacedRepetitionEngine.review(card, RecallQuality.AGAIN, nowMs = 1_000L + it)
        }
        assertEquals(SpacedRepetitionEngine.MIN_EASE_FACTOR, card.easeFactor, 1e-9)
    }

    @Test
    fun goodProgressionFollowsSm2IntervalsAndReachesMemorized() {
        val day = SpacedRepetitionEngine.MILLIS_PER_DAY
        var now = 1_000_000L
        var card = newCard()

        card = SpacedRepetitionEngine.review(card, RecallQuality.GOOD, now)
        assertEquals(1, card.repetitions)
        assertEquals(1, card.intervalDays)
        assertEquals(MemorizationState.LEARNING, card.state)
        assertEquals(now + 1 * day, card.nextReviewMs)

        now = card.nextReviewMs
        card = SpacedRepetitionEngine.review(card, RecallQuality.GOOD, now)
        assertEquals(2, card.repetitions)
        assertEquals(6, card.intervalDays)
        assertEquals(MemorizationState.REVIEWING, card.state)

        now = card.nextReviewMs
        card = SpacedRepetitionEngine.review(card, RecallQuality.GOOD, now)
        assertEquals(3, card.repetitions)
        assertEquals(15, card.intervalDays)
        assertEquals(MemorizationState.REVIEWING, card.state)

        now = card.nextReviewMs
        card = SpacedRepetitionEngine.review(card, RecallQuality.GOOD, now)
        assertEquals(4, card.repetitions)
        assertTrue(card.intervalDays >= 21)
        assertEquals(MemorizationState.MEMORIZED, card.state)
    }

    @Test
    fun easyBoostsIntervalAndEaseAndClampsDifficulty() {
        val card = newCard().copy(difficulty = 1, easeFactor = 2.5)
        val reviewed = SpacedRepetitionEngine.review(card, RecallQuality.EASY, nowMs = 5_000L)
        assertEquals(1, reviewed.difficulty)
        assertEquals(4, reviewed.intervalDays)
        assertEquals(2.6, reviewed.easeFactor, 1e-9)
        assertEquals(MemorizationState.REVIEWING, reviewed.state)
    }

    @Test
    fun hardProducesShorterIntervalAndReducesEaseFactor() {
        val card = newCard().copy(
            state = MemorizationState.REVIEWING,
            repetitions = 2,
            intervalDays = 10,
            easeFactor = 2.5
        )
        val hard = SpacedRepetitionEngine.review(card, RecallQuality.HARD, nowMs = 0L)
        val good = SpacedRepetitionEngine.review(card, RecallQuality.GOOD, nowMs = 0L)
        assertTrue(hard.intervalDays < good.intervalDays)
        assertTrue(hard.easeFactor < good.easeFactor)
    }
}
