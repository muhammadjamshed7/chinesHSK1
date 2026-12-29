package com.example.data

import com.example.util.MAX_HISTORY_ENTRIES
import com.example.util.StorageManager

/**
 * Applies only changes made since the client's acknowledged baseline, never a blind overwrite.
 * A remote reset supersedes stale learning data. Explicit local resets are new generations.
 * The repository applies each durable operation at most once inside a Firestore transaction.
 */
object CloudProgressMerge {
    fun combine(
        baseline: CloudProgressSnapshot?,
        local: CloudProgressSnapshot,
        remote: CloudProgressSnapshot?
    ): CloudProgressSnapshot {
        val base = baseline ?: CloudProgressSnapshot(userId = local.userId)
        val server = remote ?: CloudProgressSnapshot(userId = local.userId)
        val locallyReset = local.resetId != base.resetId
        if (locallyReset) {
            val bookmarks = if (local.resetClearBookmarks) local.bookmarkedWordIds
                else changedSet(base.bookmarkedWordIds, local.bookmarkedWordIds, server.bookmarkedWordIds)
            return local.copy(bookmarkedWordIds = bookmarks, appliedOperations = server.appliedOperations)
        }
        if (baseline != null && remote != null && server.resetId != base.resetId) {
            return server // explicit reset wins over changes made against an earlier generation
        }

        val lessons = server.completedLessons.toMutableMap()
        local.completedLessons.forEach { (id, incoming) ->
            if (incoming != base.completedLessons[id]) {
                val existing = lessons[id]
                lessons[id] = if (existing == null) incoming else incoming.copy(
                    stars = maxOf(existing.stars, incoming.stars),
                    bestScore = maxOf(existing.bestScore, incoming.bestScore),
                    completedAtIso = maxOf(existing.completedAtIso, incoming.completedAtIso)
                )
            }
        }
        val srs = server.srsMap.toMutableMap()
        local.srsMap.forEach { (id, card) ->
            if (card != base.srsMap[id] && (srs[id]?.lastReviewedEpochDay ?: Long.MIN_VALUE) <= card.lastReviewedEpochDay) {
                srs[id] = card
            }
        }
        val newHistory = local.history.filter { entry -> base.history.none { it.id == entry.id } }
        val duplicateXp = newHistory.filter { entry -> server.history.any { it.id == entry.id } }.sumOf { it.xpEarned.toLong() }
        val dates = (server.studyDates + (local.studyDates - base.studyDates.toSet())).distinct().sorted().takeLast(3650)
        val seconds = server.studySecondsByDate.toMutableMap()
        local.studySecondsByDate.forEach { (day, duration) ->
            val delta = (duration - (base.studySecondsByDate[day] ?: 0L)).coerceAtLeast(0L)
            seconds[day] = ((seconds[day] ?: 0L) + delta).coerceAtMost(86400L)
        }
        val customNameChangedLocally = local.hasCustomName != base.hasCustomName ||
            (local.hasCustomName && local.displayName != base.displayName)
        val mergedHasCustomName: Boolean
        val mergedDisplayName: String
        when {
            customNameChangedLocally -> {
                mergedHasCustomName = local.hasCustomName && local.displayName.isNotBlank()
                mergedDisplayName = if (mergedHasCustomName) {
                    local.displayName
                } else {
                    server.displayName.ifBlank { local.displayName }
                }
            }
            server.hasCustomName && server.displayName.isNotBlank() -> {
                mergedHasCustomName = true
                mergedDisplayName = server.displayName
            }
            local.displayName != base.displayName && local.displayName.isNotBlank() -> {
                mergedHasCustomName = local.hasCustomName
                mergedDisplayName = local.displayName
            }
            else -> {
                mergedHasCustomName = server.hasCustomName
                mergedDisplayName = server.displayName.ifBlank { local.displayName }
            }
        }
        val mergedFirstName = if (local.firstName != base.firstName && local.firstName.isNotBlank()) {
            local.firstName
        } else {
            server.firstName.ifBlank { local.firstName }
        }
        val mergedLastName = if (local.lastName != base.lastName && local.lastName.isNotBlank()) {
            local.lastName
        } else {
            server.lastName.ifBlank { local.lastName }
        }
        val mergedEmail = if (local.email != base.email && local.email.isNotBlank()) {
            local.email
        } else {
            server.email.ifBlank { local.email }
        }
        val mergedPhotoUrl = if (local.photoUrl != base.photoUrl && local.photoUrl.isNotBlank()) {
            local.photoUrl
        } else {
            server.photoUrl.ifBlank { local.photoUrl }
        }

        return server.copy(
            userId = local.userId,
            schemaVersion = maxOf(server.schemaVersion, local.schemaVersion),
            displayName = mergedDisplayName,
            hasCustomName = mergedHasCustomName,
            firstName = mergedFirstName,
            lastName = mergedLastName,
            email = mergedEmail,
            photoUrl = mergedPhotoUrl,
            dailyGoalMinutes = if (local.dailyGoalMinutes != base.dailyGoalMinutes) local.dailyGoalMinutes else server.dailyGoalMinutes,
            reminderEnabled = if (local.reminderEnabled != base.reminderEnabled) local.reminderEnabled else server.reminderEnabled,
            totalXp = (server.totalXp.toLong() + (local.totalXp.toLong() - base.totalXp - duplicateXp).coerceAtLeast(0L))
                .coerceIn(0L, 10_000_000L).toInt(),
            streak = StorageManager.computeStreak(dates),
            studyDates = dates,
            completedLessons = lessons,
            startedLessonIds = changedSet(base.startedLessonIds, local.startedLessonIds, server.startedLessonIds),
            completedGrammarIds = changedSet(base.completedGrammarIds, local.completedGrammarIds, server.completedGrammarIds),
            bookmarkedWordIds = changedSet(base.bookmarkedWordIds, local.bookmarkedWordIds, server.bookmarkedWordIds),
            mistakeWordIds = changedSet(base.mistakeWordIds, local.mistakeWordIds, server.mistakeWordIds),
            masteredWritingWordIds = changedSet(base.masteredWritingWordIds, local.masteredWritingWordIds, server.masteredWritingWordIds),
            practicedHanziChars = changedSet(base.practicedHanziChars, local.practicedHanziChars, server.practicedHanziChars),
            srsMap = srs,
            history = (newHistory + server.history).distinctBy { it.id }.sortedByDescending { it.dateIso }.take(MAX_HISTORY_ENTRIES),
            studySecondsByDate = seconds.toSortedMap().entries.toList().takeLast(400).associate { it.toPair() }
        )
    }

    private fun <T : Comparable<T>> changedSet(base: List<T>, local: List<T>, remote: List<T>): List<T> {
        val removed = base.toSet() - local.toSet()
        val added = local.toSet() - base.toSet()
        return ((remote.toSet() - removed) + added).sorted()
    }
}
