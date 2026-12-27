package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.CloudLocalStore
import com.example.data.CloudProgressMerge
import com.example.data.CloudProgressSnapshot
import com.example.util.AccountStorage
import com.example.util.QuizScoring
import com.example.util.StorageManager
import com.example.util.StudyBookmarksStore
import com.example.util.UserProgress
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CloudSyncRegressionTest {
    @Test fun localProfilesDoNotShareProgressOrBookmarks() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val alice = StorageManager(context, "alice")
        alice.save(UserProgress(totalXp = 120))
        StudyBookmarksStore(context, "alice").saveBookmarkedIds(setOf(1, 2))
        assertEquals(120, alice.load().totalXp)
        assertEquals(0, StorageManager(context, "bob").load().totalXp)
        assertTrue(StudyBookmarksStore(context, "bob").loadBookmarkedIds().isEmpty())
        assertNotEquals(AccountStorage.scopedName("progress", "alice"), AccountStorage.scopedName("progress", "bob"))
    }

    @Test fun concurrentXpAndMeasuredTimeAreAddedWithoutLosingRemoteChanges() {
        val base = CloudProgressSnapshot(userId = "alice", totalXp = 10, bookmarkedWordIds = listOf(1),
            studySecondsByDate = mapOf("2026-12-27" to 60L))
        val local = base.copy(totalXp = 110, bookmarkedWordIds = emptyList(),
            studySecondsByDate = mapOf("2026-12-27" to 90L))
        val remote = base.copy(totalXp = 60, bookmarkedWordIds = listOf(1, 2),
            studySecondsByDate = mapOf("2026-12-27" to 100L))
        val merged = CloudProgressMerge.combine(base, local, remote)
        assertEquals(160, merged.totalXp)
        assertEquals(listOf(2), merged.bookmarkedWordIds)
        assertEquals(130L, merged.studySecondsByDate["2026-12-27"])
    }

    @Test fun aRemoteResetCannotBeUndoneByAnOlderDevice() {
        val base = CloudProgressSnapshot(userId = "alice", totalXp = 100, bookmarkedWordIds = listOf(2))
        val stale = base.copy(totalXp = 140, bookmarkedWordIds = listOf(2, 3))
        val reset = base.copy(totalXp = 0, bookmarkedWordIds = emptyList(), resetId = "reset", resetClearBookmarks = true)
        assertEquals(reset, CloudProgressMerge.combine(base, stale, reset))
    }

    @Test fun explicitResetDoesNotReintroduceBookmarksWhenClearingAll() {
        val base = CloudProgressSnapshot(userId = "alice", totalXp = 100, bookmarkedWordIds = listOf(2))
        val reset = base.copy(totalXp = 0, bookmarkedWordIds = emptyList(), resetId = "reset", resetClearBookmarks = true)
        val remote = base.copy(totalXp = 120, bookmarkedWordIds = listOf(2, 3))
        val merged = CloudProgressMerge.combine(base, reset, remote)
        assertEquals(0, merged.totalXp)
        assertTrue(merged.bookmarkedWordIds.isEmpty())
    }

    @Test fun journalPersistsPendingOperationsAcrossRecreation() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val journal = CloudLocalStore(context, "alice")
        val copy = CloudProgressSnapshot(userId = "alice", totalXp = 50)
        journal.saveLocal(copy)
        val pending = journal.begin(copy)
        val device = journal.deviceId
        val reopened = CloudLocalStore(context, "alice")
        assertEquals(pending.id, reopened.pending()?.id)
        assertEquals(device, reopened.deviceId)
        assertEquals(50, reopened.pending()?.target?.totalXp)
        reopened.acknowledge(copy, copy)
        assertNull(journal.pending())
        assertEquals(copy.totalXp, journal.baseline()?.totalXp)
    }

    @Test fun lessonPassThresholdIsSixtyPercentAndInvalidScoresAreRejected() {
        assertFalse(QuizScoring.passed(0, 5))
        assertFalse(QuizScoring.passed(2, 5))
        assertTrue(QuizScoring.passed(3, 5))
        assertTrue(QuizScoring.passed(5, 5))
        assertFalse(QuizScoring.passed(6, 5))
        assertFalse(QuizScoring.passed(0, 0))
    }
}
