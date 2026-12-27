package com.example.util

/** A lesson requires at least 60% correct; practice still rewards effort. */
object QuizScoring {
    fun passed(correct: Int, total: Int): Boolean =
        total > 0 && correct in 0..total && correct.toLong() * 5 >= total.toLong() * 3
}
