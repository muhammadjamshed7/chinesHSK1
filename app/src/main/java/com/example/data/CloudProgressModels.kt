package com.example.data

import androidx.annotation.Keep
import com.example.util.LessonCompletion
import com.example.util.MAX_HISTORY_ENTRIES
import com.example.util.SrsCardState
import com.example.util.StudyHistoryEntry
import com.example.util.UserProgress
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties

@Keep
@IgnoreExtraProperties
data class CloudProgressSnapshot(
    val userId: String = "",
    val schemaVersion: Int = 2,
    val displayName: String = "Jimi",
    val dailyGoalMinutes: Int = 10,
    val reminderEnabled: Boolean = false,
    val totalXp: Int = 0,
    val streak: Int = 0,
    val studyDates: List<String> = emptyList(),
    val completedLessons: Map<String, LessonCompletion> = emptyMap(),
    val startedLessonIds: List<String> = emptyList(),
    val completedGrammarIds: List<String> = emptyList(),
    val bookmarkedWordIds: List<Int> = emptyList(),
    val mistakeWordIds: List<Int> = emptyList(),
    val masteredWritingWordIds: List<Int> = emptyList(),
    val practicedHanziChars: List<String> = emptyList(),
    val srsMap: Map<Int, SrsCardState> = emptyMap(),
    val history: List<StudyHistoryEntry> = emptyList(),
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun toCreateMap(ownerUid: String): Map<String, Any> = buildMutableMap().toMutableMap().apply {
        put("userId", ownerUid)
        put("createdAt", FieldValue.serverTimestamp())
    }

    fun toUpdateMap(): Map<String, Any> = buildMutableMap()

    private fun buildMutableMap(): Map<String, Any> {
        val safeName = displayName.trim().take(24).ifBlank { "Jimi" }
        val safeGoal = if (dailyGoalMinutes in listOf(10, 20, 30)) dailyGoalMinutes else 10
        val safeLessons = completedLessons.entries.take(200).associate { (key, comp) ->
            key to mapOf(
                "stars" to comp.stars.coerceIn(1, 3),
                "bestScore" to comp.bestScore.coerceAtLeast(0),
                "completedAtIso" to comp.completedAtIso.take(32)
            )
        }
        val safeSrs = srsMap.entries.take(500).associate { (wordId, state) ->
            wordId.toString() to mapOf(
                "repetitions" to state.repetitions.coerceAtLeast(0),
                "intervalDays" to state.intervalDays.coerceAtLeast(0),
                "easeFactor" to if (state.easeFactor.isFinite() && state.easeFactor >= 1.3) state.easeFactor else 2.5,
                "dueEpochDay" to state.dueEpochDay,
                "lastReviewedEpochDay" to state.lastReviewedEpochDay
            )
        }
        val safeHistory = history.take(MAX_HISTORY_ENTRIES.coerceAtMost(100)).map { entry ->
            mapOf(
                "id" to entry.id.take(64),
                "dateIso" to entry.dateIso.take(32),
                "title" to entry.title.take(80),
                "mode" to entry.mode.take(40),
                "scoreText" to entry.scoreText.take(32),
                "xpEarned" to entry.xpEarned.coerceAtLeast(0)
            )
        }

        return mapOf(
            "schemaVersion" to schemaVersion.coerceIn(1, 10),
            "displayName" to safeName,
            "dailyGoalMinutes" to safeGoal,
            "reminderEnabled" to reminderEnabled,
            "totalXp" to totalXp.coerceIn(0, 10_000_000),
            "streak" to streak.coerceIn(0, 36_500),
            "studyDates" to studyDates.distinct().sorted().take(3650),
            "completedLessons" to safeLessons,
            "startedLessonIds" to startedLessonIds.distinct().take(200),
            "completedGrammarIds" to completedGrammarIds.distinct().take(100),
            "bookmarkedWordIds" to bookmarkedWordIds.distinct().take(500),
            "mistakeWordIds" to mistakeWordIds.distinct().take(500),
            "masteredWritingWordIds" to masteredWritingWordIds.distinct().take(500),
            "practicedHanziChars" to practicedHanziChars.distinct().take(500),
            "srsMap" to safeSrs,
            "history" to safeHistory,
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }

    companion object {
        fun fromLocal(
            uid: String,
            progress: UserProgress,
            completedGrammarIds: Set<String>,
            bookmarkedWordIds: Set<Int>,
            mistakeWordIds: Set<Int>,
            masteredWritingWordIds: Set<Int>,
            practicedHanziChars: Set<String>
        ): CloudProgressSnapshot = CloudProgressSnapshot(
            userId = uid,
            schemaVersion = progress.schemaVersion.coerceIn(1, 10),
            displayName = progress.name.trim().take(24).ifBlank { "Jimi" },
            dailyGoalMinutes = if (progress.dailyGoalMinutes in listOf(10, 20, 30)) progress.dailyGoalMinutes else 10,
            reminderEnabled = progress.reminderEnabled,
            totalXp = progress.totalXp.coerceIn(0, 10_000_000),
            streak = progress.streak.coerceIn(0, 36_500),
            studyDates = progress.studyDates.distinct().sorted().take(3650),
            completedLessons = progress.completedLessons,
            startedLessonIds = progress.startedLessonIds.toList().sorted().take(200),
            completedGrammarIds = completedGrammarIds.toList().sorted().take(100),
            bookmarkedWordIds = bookmarkedWordIds.toList().sorted().take(500),
            mistakeWordIds = mistakeWordIds.toList().sorted().take(500),
            masteredWritingWordIds = masteredWritingWordIds.toList().sorted().take(500),
            practicedHanziChars = practicedHanziChars.toList().sorted().take(500),
            srsMap = progress.srsMap,
            history = progress.history.take(MAX_HISTORY_ENTRIES)
        )

        @Suppress("UNCHECKED_CAST")
        fun fromDocumentSnapshot(snapshot: DocumentSnapshot): CloudProgressSnapshot? {
            if (!snapshot.exists()) return null
            val data = snapshot.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: return null

            val completedMap = (data["completedLessons"] as? Map<*, *>)?.mapNotNull { (k, v) ->
                val lessonId = k as? String ?: return@mapNotNull null
                val map = v as? Map<*, *> ?: return@mapNotNull null
                lessonId to LessonCompletion(
                    lessonId = lessonId,
                    stars = ((map["stars"] as? Number)?.toInt() ?: 1).coerceIn(1, 3),
                    bestScore = ((map["bestScore"] as? Number)?.toInt() ?: 0).coerceAtLeast(0),
                    completedAtIso = map["completedAtIso"] as? String ?: ""
                )
            }?.toMap() ?: emptyMap()

            val srsMap = (data["srsMap"] as? Map<*, *>)?.mapNotNull { (k, v) ->
                val wordId = (k as? String)?.toIntOrNull() ?: return@mapNotNull null
                val map = v as? Map<*, *> ?: return@mapNotNull null
                val rawEase = (map["easeFactor"] as? Number)?.toDouble() ?: 2.5
                wordId to SrsCardState(
                    wordId = wordId,
                    repetitions = ((map["repetitions"] as? Number)?.toInt() ?: 0).coerceAtLeast(0),
                    intervalDays = ((map["intervalDays"] as? Number)?.toInt() ?: 0).coerceAtLeast(0),
                    easeFactor = if (rawEase.isFinite() && rawEase >= 1.3) rawEase else 2.5,
                    dueEpochDay = (map["dueEpochDay"] as? Number)?.toLong() ?: 0L,
                    lastReviewedEpochDay = (map["lastReviewedEpochDay"] as? Number)?.toLong() ?: 0L
                )
            }?.toMap() ?: emptyMap()

            val historyList = (data["history"] as? List<*>)?.mapNotNull { raw ->
                val map = raw as? Map<*, *> ?: return@mapNotNull null
                StudyHistoryEntry(
                    id = map["id"] as? String ?: "",
                    dateIso = map["dateIso"] as? String ?: "",
                    title = map["title"] as? String ?: "",
                    mode = map["mode"] as? String ?: "",
                    scoreText = map["scoreText"] as? String ?: "",
                    xpEarned = ((map["xpEarned"] as? Number)?.toInt() ?: 0).coerceAtLeast(0)
                )
            } ?: emptyList()

            return CloudProgressSnapshot(
                userId = data["userId"] as? String ?: "",
                schemaVersion = ((data["schemaVersion"] as? Number)?.toInt() ?: 2).coerceIn(1, 10),
                displayName = (data["displayName"] as? String)?.ifBlank { "Jimi" } ?: "Jimi",
                dailyGoalMinutes = ((data["dailyGoalMinutes"] as? Number)?.toInt() ?: 10).let {
                    if (it in listOf(10, 20, 30)) it else 10
                },
                reminderEnabled = data["reminderEnabled"] as? Boolean ?: false,
                totalXp = ((data["totalXp"] as? Number)?.toInt() ?: 0).coerceAtLeast(0),
                streak = ((data["streak"] as? Number)?.toInt() ?: 0).coerceAtLeast(0),
                studyDates = (data["studyDates"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList(),
                completedLessons = completedMap,
                startedLessonIds = (data["startedLessonIds"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList(),
                completedGrammarIds = (data["completedGrammarIds"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList(),
                bookmarkedWordIds = (data["bookmarkedWordIds"] as? List<*>)?.mapNotNull { (it as? Number)?.toInt() } ?: emptyList(),
                mistakeWordIds = (data["mistakeWordIds"] as? List<*>)?.mapNotNull { (it as? Number)?.toInt() } ?: emptyList(),
                masteredWritingWordIds = (data["masteredWritingWordIds"] as? List<*>)?.mapNotNull { (it as? Number)?.toInt() } ?: emptyList(),
                practicedHanziChars = (data["practicedHanziChars"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList(),
                srsMap = srsMap,
                history = historyList.take(MAX_HISTORY_ENTRIES),
                createdAt = snapshot.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
                updatedAt = snapshot.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            )
        }
    }
}
