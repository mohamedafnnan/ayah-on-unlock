package com.example.verses

import kotlin.math.max
import kotlin.math.roundToInt

enum class MemorizationState {
    NEW,
    LEARNING,
    REVIEWING,
    MEMORIZED
}

enum class RecallQuality {
    AGAIN,
    HARD,
    GOOD,
    EASY
}

data class MemorizationCard(
    val id: String,
    val surahNumber: Int,
    val startAyah: Int,
    val endAyah: Int,
    val state: MemorizationState = MemorizationState.NEW,
    val easeFactor: Double = 2.5,
    val intervalDays: Int = 0,
    val repetitions: Int = 0,
    val lastReviewMs: Long = 0L,
    val nextReviewMs: Long = 0L,
    val difficulty: Int = 2
)

object SpacedRepetitionEngine {
    const val MIN_EASE_FACTOR = 1.3
    const val MIN_DIFFICULTY = 1
    const val MAX_DIFFICULTY = 5
    const val MILLIS_PER_DAY = 86_400_000L
    const val AGAIN_RETRY_DELAY_MS = 10 * 60_000L
    private const val MEMORIZED_INTERVAL_THRESHOLD_DAYS = 21

    fun review(card: MemorizationCard, quality: RecallQuality, nowMs: Long): MemorizationCard {
        val qScore = when (quality) {
            RecallQuality.AGAIN -> 1
            RecallQuality.HARD -> 3
            RecallQuality.GOOD -> 4
            RecallQuality.EASY -> 5
        }
        val delta = 0.1 - (5 - qScore) * (0.08 + (5 - qScore) * 0.02)
        val newEase = max(MIN_EASE_FACTOR, card.easeFactor + delta)

        return when (quality) {
            RecallQuality.AGAIN -> card.copy(
                state = MemorizationState.LEARNING,
                easeFactor = newEase,
                intervalDays = 0,
                repetitions = 0,
                lastReviewMs = nowMs,
                nextReviewMs = nowMs + AGAIN_RETRY_DELAY_MS,
                difficulty = (card.difficulty + 1).coerceIn(MIN_DIFFICULTY, MAX_DIFFICULTY)
            )

            RecallQuality.HARD -> {
                val nextReps = if (card.repetitions == 0) 1 else card.repetitions + 1
                val nextInterval = when {
                    card.repetitions == 0 -> 1
                    card.intervalDays <= 1 -> 2
                    else -> max(card.intervalDays + 1, (card.intervalDays * 1.2).roundToInt())
                }
                val nextState = when {
                    nextInterval >= MEMORIZED_INTERVAL_THRESHOLD_DAYS -> MemorizationState.MEMORIZED
                    nextReps <= 1 -> MemorizationState.LEARNING
                    else -> MemorizationState.REVIEWING
                }
                card.copy(
                    state = nextState,
                    easeFactor = newEase,
                    intervalDays = nextInterval,
                    repetitions = nextReps,
                    lastReviewMs = nowMs,
                    nextReviewMs = nowMs + nextInterval * MILLIS_PER_DAY,
                    difficulty = card.difficulty.coerceIn(MIN_DIFFICULTY, MAX_DIFFICULTY)
                )
            }

            RecallQuality.GOOD -> {
                val nextReps = card.repetitions + 1
                val nextInterval = when (nextReps) {
                    1 -> 1
                    2 -> 6
                    else -> max(card.intervalDays + 1, (card.intervalDays * newEase).roundToInt())
                }
                val nextState = when {
                    nextInterval >= MEMORIZED_INTERVAL_THRESHOLD_DAYS -> MemorizationState.MEMORIZED
                    nextReps == 1 -> MemorizationState.LEARNING
                    else -> MemorizationState.REVIEWING
                }
                card.copy(
                    state = nextState,
                    easeFactor = newEase,
                    intervalDays = nextInterval,
                    repetitions = nextReps,
                    lastReviewMs = nowMs,
                    nextReviewMs = nowMs + nextInterval * MILLIS_PER_DAY,
                    difficulty = card.difficulty.coerceIn(MIN_DIFFICULTY, MAX_DIFFICULTY)
                )
            }

            RecallQuality.EASY -> {
                val nextReps = card.repetitions + 1
                val nextInterval = when (nextReps) {
                    1 -> 4
                    2 -> 10
                    else -> max(card.intervalDays + 2, (card.intervalDays * newEase * 1.3).roundToInt())
                }
                val nextState = if (nextInterval >= MEMORIZED_INTERVAL_THRESHOLD_DAYS) {
                    MemorizationState.MEMORIZED
                } else {
                    MemorizationState.REVIEWING
                }
                card.copy(
                    state = nextState,
                    easeFactor = newEase,
                    intervalDays = nextInterval,
                    repetitions = nextReps,
                    lastReviewMs = nowMs,
                    nextReviewMs = nowMs + nextInterval * MILLIS_PER_DAY,
                    difficulty = (card.difficulty - 1).coerceIn(MIN_DIFFICULTY, MAX_DIFFICULTY)
                )
            }
        }
    }

    fun isDue(card: MemorizationCard, nowMs: Long): Boolean {
        if (card.state == MemorizationState.NEW) return true
        return nowMs >= card.nextReviewMs
    }
}
