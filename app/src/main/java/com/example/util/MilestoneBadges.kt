package com.example.util

enum class MilestoneBadgeKind {
    FIRST_LESSON,
    FIRST_WEEK_STREAK,
    FIFTY_WORDS,
    HUNDRED_WORDS,
    PERFECT_QUIZ,
    HSK1_MASTER
}

data class MilestoneBadge(
    val id: String,
    val kind: MilestoneBadgeKind,
    val title: String,
    val description: String,
    val unlocked: Boolean,
    val progressFraction: Float,
    val progressLabel: String
)

object MilestoneBadges {

    fun evaluate(
        progress: UserProgress,
        wordsLearned: Int,
        totalWords: Int,
        lessonsCompleted: Int,
        totalLessons: Int
    ): List<MilestoneBadge> {
        val longestStreak = maxOf(
            StorageManager.computeLongestStreak(progress.studyDates),
            progress.streak
        )
        val hasPerfectQuiz = progress.completedLessons.values.any { it.stars >= 3 }
        val safeTotalLessons = totalLessons.coerceAtLeast(1)
        val safeTotalWords = totalWords.coerceAtLeast(1)

        return listOf(
            MilestoneBadge(
                id = "first_lesson",
                kind = MilestoneBadgeKind.FIRST_LESSON,
                title = "First Lesson",
                description = "Complete your first lesson",
                unlocked = lessonsCompleted >= 1,
                progressFraction = (lessonsCompleted.toFloat() / 1f).coerceIn(0f, 1f),
                progressLabel = "${lessonsCompleted.coerceAtMost(1)}/1 lesson"
            ),
            MilestoneBadge(
                id = "first_week_streak",
                kind = MilestoneBadgeKind.FIRST_WEEK_STREAK,
                title = "First Week Streak",
                description = "Study 7 days in a row",
                unlocked = longestStreak >= 7,
                progressFraction = (longestStreak.toFloat() / 7f).coerceIn(0f, 1f),
                progressLabel = "${longestStreak.coerceAtMost(7)}/7 days"
            ),
            MilestoneBadge(
                id = "fifty_words",
                kind = MilestoneBadgeKind.FIFTY_WORDS,
                title = "50 Words Learned",
                description = "Learn 50 HSK 1 words",
                unlocked = wordsLearned >= 50,
                progressFraction = (wordsLearned.toFloat() / 50f).coerceIn(0f, 1f),
                progressLabel = "${wordsLearned.coerceAtMost(50)}/50 words"
            ),
            MilestoneBadge(
                id = "hundred_words",
                kind = MilestoneBadgeKind.HUNDRED_WORDS,
                title = "100 Words Learned",
                description = "Learn 100 HSK 1 words",
                unlocked = wordsLearned >= 100,
                progressFraction = (wordsLearned.toFloat() / 100f).coerceIn(0f, 1f),
                progressLabel = "${wordsLearned.coerceAtMost(100)}/100 words"
            ),
            MilestoneBadge(
                id = "perfect_quiz",
                kind = MilestoneBadgeKind.PERFECT_QUIZ,
                title = "Perfect Quiz",
                description = "Earn 3 stars on a lesson",
                unlocked = hasPerfectQuiz,
                progressFraction = if (hasPerfectQuiz) 1f else 0f,
                progressLabel = if (hasPerfectQuiz) "3/3 stars" else "0/3 stars"
            ),
            MilestoneBadge(
                id = "hsk1_master",
                kind = MilestoneBadgeKind.HSK1_MASTER,
                title = "HSK 1 Master",
                description = "Finish all $safeTotalLessons lessons",
                unlocked = lessonsCompleted >= safeTotalLessons || wordsLearned >= safeTotalWords,
                progressFraction = (lessonsCompleted.toFloat() / safeTotalLessons.toFloat()).coerceIn(0f, 1f),
                progressLabel = "${lessonsCompleted.coerceAtMost(safeTotalLessons)}/$safeTotalLessons lessons"
            )
        )
    }
}
