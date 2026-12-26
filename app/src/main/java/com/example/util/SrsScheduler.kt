package com.example.util

import java.time.LocalDate
import kotlin.math.max
import kotlin.math.roundToInt

enum class SrsRating(val label: String, val quality: Int) {
    AGAIN("Again", 1),
    HARD("Hard", 3),
    GOOD("Good", 4),
    EASY("Easy", 5)
}

data class SrsCardState(
    val wordId: Int,
    val repetitions: Int = 0,
    val intervalDays: Int = 0,
    val easeFactor: Double = 2.5,
    val dueEpochDay: Long = 0L,
    val lastReviewedEpochDay: Long = 0L
)

object SrsScheduler {
    fun todayEpochDay(): Long = LocalDate.now().toEpochDay()

    fun isDue(state: SrsCardState?, today: Long = todayEpochDay()): Boolean {
        if (state == null) return true
        return state.dueEpochDay <= today
    }

    /**
     * SM-2 inspired spaced repetition scheduler.
     */
    fun review(
        current: SrsCardState?,
        wordId: Int,
        rating: SrsRating,
        today: Long = todayEpochDay()
    ): SrsCardState {
        val state = current ?: SrsCardState(wordId = wordId, dueEpochDay = today)
        val q = rating.quality

        val baseEase = if (state.easeFactor.isFinite() && state.easeFactor >= 1.3) state.easeFactor else 2.5
        val baseReps = state.repetitions.coerceAtLeast(0)
        val baseInterval = state.intervalDays.coerceAtLeast(0)

        var ease = baseEase + (0.1 - (5 - q) * (0.08 + (5 - q) * 0.02))
        ease = if (ease.isFinite()) max(1.3, ease) else 2.5

        val (newReps, newInterval) = when (rating) {
            SrsRating.AGAIN -> 0 to 0 // Review again today / next session
            SrsRating.HARD -> {
                val next = when {
                    baseReps <= 0 -> 1
                    baseInterval <= 1 -> 2
                    else -> max(2, (baseInterval * 1.2).roundToInt())
                }.coerceAtMost(3650)
                (baseReps + 1) to next
            }
            SrsRating.GOOD -> {
                val next = when (baseReps) {
                    0 -> 1
                    1 -> 6
                    else -> max(baseInterval + 1, (baseInterval * ease).roundToInt())
                }.coerceAtMost(3650)
                (baseReps + 1) to next
            }
            SrsRating.EASY -> {
                val next = when (baseReps) {
                    0 -> 4
                    1 -> 10
                    else -> max(baseInterval + 2, (baseInterval * ease * 1.3).roundToInt())
                }.coerceAtMost(3650)
                (baseReps + 1) to next
            }
        }

        val nextDue = if (rating == SrsRating.AGAIN) today else today + newInterval.toLong()
        return SrsCardState(
            wordId = wordId,
            repetitions = newReps,
            intervalDays = newInterval,
            easeFactor = ease,
            dueEpochDay = nextDue,
            lastReviewedEpochDay = today
        )
    }

    fun previewIntervalLabel(current: SrsCardState?, wordId: Int, rating: SrsRating): String {
        val simulated = review(current, wordId, rating)
        return when {
            rating == SrsRating.AGAIN -> "Now"
            simulated.intervalDays <= 1 -> "1d"
            simulated.intervalDays < 30 -> "${simulated.intervalDays}d"
            else -> "${simulated.intervalDays / 30}mo"
        }
    }
}
