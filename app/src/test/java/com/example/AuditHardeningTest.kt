package com.example

import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.example.data.AiModelConfig
import com.example.data.GrammarGuide
import com.example.data.HskDataRepository
import com.example.data.TutorAiRepository
import com.example.data.TutorChatMessage
import com.example.ui.JimiViewModel
import com.example.util.GrammarProgressStore
import com.example.util.MAX_HISTORY_ENTRIES
import com.example.util.StorageManager
import com.example.util.StudyBookmarksStore
import com.example.util.StudyHistoryEntry
import com.example.util.StudyReminderBootReceiver
import com.example.util.StudyReminderReceiver
import com.example.util.StudyReminderScheduler
import com.example.util.ThemeManager
import com.example.util.TtsManager
import com.example.util.UserProgress
import com.example.util.WordExplanationHelper
import com.example.util.WritingProgressStore
import com.google.firebase.ai.type.ThinkingLevel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AuditHardeningTest {

    @Test
    fun aiModelConfigKeepsExpectedModelsAndThinkingLevels() {
        assertEquals("gemini-3.8-flash", AiModelConfig.PRIMARY_MODEL_NAME)
        assertTrue(AiModelConfig.PRIMARY_THINKING_LEVEL != ThinkingLevel.MINIMAL)
        assertEquals("gemini-3.5-flash-lite", AiModelConfig.FALLBACK_MODEL_NAME)
        assertEquals(ThinkingLevel.MINIMAL, AiModelConfig.FALLBACK_THINKING_LEVEL)
        assertTrue(AiModelConfig.PRIMARY_TIMEOUT_MS in 10_000L..60_000L)
        assertTrue(AiModelConfig.FALLBACK_TIMEOUT_MS in 10_000L..60_000L)
        assertEquals(500, AiModelConfig.MAX_PROMPT_LENGTH)
        assertEquals(10, AiModelConfig.MAX_HISTORY_TURNS)
        assertTrue(AiModelConfig.REQUEST_COOLDOWN_MS >= 1_000L)
    }

    @Test
    fun tutorPromptSanitizationAndErrorClassificationWorkCorrectly() {
        val raw = "   " + "a".repeat(AiModelConfig.MAX_PROMPT_LENGTH + 120) + "   "
        val sanitized = TutorAiRepository.sanitizeUserPrompt(raw)
        assertEquals(AiModelConfig.MAX_PROMPT_LENGTH, sanitized.length)
        assertEquals("", TutorAiRepository.sanitizeUserPrompt("   \n\t  "))

        // Transient server messages allowed to fail over
        assertTrue(TutorAiRepository.isTransientServerMessage("HTTP 429 too many requests"))
        assertTrue(TutorAiRepository.isTransientServerMessage("HTTP 503 service unavailable"))
        assertTrue(TutorAiRepository.isTransientServerMessage("HTTP 504 deadline exceeded"))
        assertTrue(TutorAiRepository.isTransientServerMessage("RESOURCE_EXHAUSTED quota exceeded"))
        assertTrue(TutorAiRepository.isTransientServerMessage("Model overloaded / high demand"))

        // Non-transient failures must NOT fail over silently
        assertFalse(TutorAiRepository.isTransientServerMessage("HTTP 400 invalid argument"))
        assertFalse(TutorAiRepository.isTransientServerMessage("HTTP 401 unauthorized"))
        assertFalse(TutorAiRepository.isTransientServerMessage("HTTP 403 permission denied"))
        assertFalse(TutorAiRepository.isTransientServerMessage("App Check token invalid (503)"))
        assertFalse(TutorAiRepository.isTransientAiFailure(IllegalArgumentException("bad input")))
        assertFalse(TutorAiRepository.isTransientAiFailure(RuntimeException("unknown error")))

        // Friendly error mapping
        assertTrue(
            TutorAiRepository.friendlyErrorMessage(RuntimeException("HTTP 403 App Check")).contains("verified", ignoreCase = true)
        )
        assertTrue(
            TutorAiRepository.friendlyErrorMessage(RuntimeException("429 quota exceeded")).contains("rate limit", ignoreCase = true)
        )
        assertTrue(
            TutorAiRepository.friendlyErrorMessage(RuntimeException("model not found 404")).contains("temporarily unavailable", ignoreCase = true)
        )
        assertTrue(
            TutorAiRepository.friendlyErrorMessage(RuntimeException("deadline exceeded")).contains("too long", ignoreCase = true)
        )
        assertTrue(
            TutorAiRepository.friendlyErrorMessage(RuntimeException("Unable to resolve host")).contains("internet", ignoreCase = true)
        )
        assertTrue(
            TutorAiRepository.friendlyErrorMessage(RuntimeException("503 unavailable")).contains("overloaded", ignoreCase = true)
        )
        assertTrue(
            TutorAiRepository.friendlyErrorMessage(IllegalArgumentException("Enter a question.")).contains("Enter a question.")
        )
        assertTrue(
            TutorAiRepository.friendlyErrorMessage(RuntimeException("unexpected glitch")).contains("offline lessons", ignoreCase = true)
        )

        // Chat history limit respected
        val manyTurns = (1..20).map { i ->
            TutorChatMessage("m$i", isUser = i % 2 == 1, text = "msg $i")
        }
        val capped = TutorAiRepository.sanitizeChatHistory(manyTurns)
        assertTrue(capped.size <= AiModelConfig.MAX_HISTORY_TURNS)
        assertTrue(capped.first().isUser)
        assertFalse(capped.last().isUser)
    }

    @Test
    fun reminderNextTriggerSchedulesSameDayBefore19AndNextDayAfter19() {
        val before = Calendar.getInstance().apply {
            set(2026, Calendar.MAY, 10, 10, 30, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val triggerBefore = Calendar.getInstance().apply {
            timeInMillis = StudyReminderScheduler.nextTriggerTimeMillis(
                hourOfDay = 19,
                minute = 0,
                nowMillis = before.timeInMillis
            )
        }
        assertEquals(2026, triggerBefore.get(Calendar.YEAR))
        assertEquals(Calendar.MAY, triggerBefore.get(Calendar.MONTH))
        assertEquals(10, triggerBefore.get(Calendar.DAY_OF_MONTH))
        assertEquals(19, triggerBefore.get(Calendar.HOUR_OF_DAY))
        assertEquals(0, triggerBefore.get(Calendar.MINUTE))

        val after = Calendar.getInstance().apply {
            set(2026, Calendar.MAY, 10, 20, 15, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val triggerAfter = Calendar.getInstance().apply {
            timeInMillis = StudyReminderScheduler.nextTriggerTimeMillis(
                hourOfDay = 19,
                minute = 0,
                nowMillis = after.timeInMillis
            )
        }
        assertEquals(2026, triggerAfter.get(Calendar.YEAR))
        assertEquals(Calendar.MAY, triggerAfter.get(Calendar.MONTH))
        assertEquals(11, triggerAfter.get(Calendar.DAY_OF_MONTH))
        assertEquals(19, triggerAfter.get(Calendar.HOUR_OF_DAY))
        assertEquals(0, triggerAfter.get(Calendar.MINUTE))

        // Boot receiver handles supported and unexpected actions safely without crashing
        val context = ApplicationProvider.getApplicationContext<Context>()
        val receiver = StudyReminderBootReceiver()
        receiver.onReceive(context, Intent(Intent.ACTION_BOOT_COMPLETED))
        receiver.onReceive(context, Intent(Intent.ACTION_TIMEZONE_CHANGED))
        receiver.onReceive(context, Intent(Intent.ACTION_TIME_CHANGED))
        receiver.onReceive(context, Intent("com.example.UNRELATED"))
        receiver.onReceive(context, null)
    }

    @Test
    fun themeManagerTracksStoredPreferenceAsSingleSourceOfTruth() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.getSharedPreferences("jimi_theme_prefs", Context.MODE_PRIVATE).edit().clear().commit()

        val themeManager = ThemeManager(context, initialDarkMode = false)
        assertFalse(themeManager.hasStoredPreference())
        assertFalse(themeManager.isDarkMode.value)

        themeManager.setDarkMode(true)
        assertTrue(themeManager.hasStoredPreference())
        assertTrue(themeManager.isDarkMode.value)
        themeManager.cleanup()

        val reloaded = ThemeManager(context, initialDarkMode = false)
        assertTrue(reloaded.hasStoredPreference())
        assertTrue(reloaded.isDarkMode.value)
        reloaded.cleanup()
    }

    @Test
    fun viewModelResetProgressClearsAllStoresAndOptionallyKeepsBookmarks() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val grammarStore = GrammarProgressStore(app)
        val bookmarksStore = StudyBookmarksStore(app)
        val writingStore = WritingProgressStore(app)
        val storage = StorageManager(app)

        grammarStore.saveCompletedIds(setOf("g_intro"))
        bookmarksStore.saveBookmarkedIds(setOf(1, 2))
        bookmarksStore.saveMistakeIds(setOf(3, 4))
        writingStore.saveMasteredWordIds(setOf(5))
        writingStore.savePracticedChars(setOf("你"))
        storage.save(
            UserProgress(
                name = "Mei",
                dailyGoalMinutes = 20,
                reminderEnabled = false,
                totalXp = 250,
                streak = 5,
                studyDates = listOf("2026-12-25")
            )
        )

        val vm = JimiViewModel(app)
        vm.updateDarkMode(true)
        vm.resetProgress(clearBookmarks = false)

        assertEquals("Mei", vm.progress.value.name)
        assertEquals(20, vm.progress.value.dailyGoalMinutes)
        assertEquals(0, vm.progress.value.totalXp)
        assertEquals(0, vm.progress.value.streak)
        assertTrue(vm.progress.value.history.isEmpty())
        assertTrue(vm.isDarkMode.value)
        assertTrue(vm.completedGrammarIds.value.isEmpty())
        assertTrue(grammarStore.loadCompletedIds().isEmpty())
        assertTrue(vm.mistakeWordIds.value.isEmpty())
        assertTrue(bookmarksStore.loadMistakeIds().isEmpty())
        assertTrue(vm.masteredWritingWordIds.value.isEmpty())
        assertTrue(writingStore.loadMasteredWordIds().isEmpty())
        assertTrue(vm.practicedHanziChars.value.isEmpty())
        assertTrue(writingStore.loadPracticedChars().isEmpty())
        // Bookmarks preserved when clearBookmarks = false
        assertEquals(setOf(1, 2), vm.bookmarkedWordIds.value)
        assertEquals(setOf(1, 2), bookmarksStore.loadBookmarkedIds())

        // Now clear bookmarks too
        vm.resetProgress(clearBookmarks = true)
        assertTrue(vm.bookmarkedWordIds.value.isEmpty())
        assertTrue(bookmarksStore.loadBookmarkedIds().isEmpty())
    }

    @Test
    fun storageHistoryIsBoundedToMaxHistoryEntries() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val storage = StorageManager(context)
        val entries = (1..150).map { i ->
            StudyHistoryEntry(
                id = "h$i",
                dateIso = "2026-12-25",
                title = "Lesson $i",
                mode = "Lesson Quiz",
                scoreText = "5/5",
                xpEarned = 25
            )
        }
        storage.save(UserProgress(history = entries))
        val loaded = storage.load()
        assertEquals(MAX_HISTORY_ENTRIES, loaded.history.size)
        assertEquals("h1", loaded.history.first().id)
        assertEquals("h$MAX_HISTORY_ENTRIES", loaded.history.last().id)
    }

    @Test
    fun hsk1DatasetHasCompleteFields600SentencesAndZeroMissingReferences() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dataset = runBlocking { HskDataRepository(context).loadDataset() }

        assertEquals(300, dataset.words.size)
        assertEquals(300, dataset.words.map { it.id }.distinct().size)
        assertEquals(300, dataset.words.map { it.hanzi }.distinct().size)
        assertEquals(31, dataset.lessons.size)
        assertEquals(14, dataset.unitGroups.size)

        val wordIds = dataset.words.map { it.id }.toSet()
        val referencedIds = mutableSetOf<Int>()
        dataset.lessons.forEach { lesson ->
            assertTrue(lesson.title.isNotBlank())
            assertTrue(lesson.unit.isNotBlank())
            assertTrue(lesson.wordIds.isNotEmpty())
            lesson.wordIds.forEach { id ->
                assertTrue("Missing word id $id in lesson ${lesson.id}", id in wordIds)
                referencedIds.add(id)
            }
        }
        assertEquals(wordIds, referencedIds)

        var sentenceCount = 0
        dataset.words.forEach { w ->
            assertTrue(w.hanzi.isNotBlank())
            assertTrue(w.pinyin.isNotBlank())
            assertTrue(w.pinyinNumeric.isNotBlank())
            assertTrue(w.english.isNotBlank())
            assertEquals("Word ${w.hanzi} must have 2 sentences", 2, w.sentences.size)
            w.sentences.forEach { s ->
                sentenceCount++
                assertTrue(s.hanzi.isNotBlank())
                assertTrue(s.pinyin.isNotBlank())
                assertTrue(s.english.isNotBlank())
                assertTrue("Sentence '${s.hanzi}' must contain '${w.hanzi}'", w.hanzi in s.hanzi)
            }
        }
        assertEquals(600, sentenceCount)
    }

    @Test
    fun ttsManagerHandlesBlankTextAndShutdownSafely() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        var now = 1000L
        val tts = TtsManager(context, clockMs = { now })
        tts.speakHanzi("   ")
        tts.toggleSlowSpeed()
        assertTrue(tts.state.value.isSlowSpeed)
        tts.speakHanzi("你好", key = "test_key")
        now += 500L
        tts.dismissWarning()
        assertEquals(null, tts.state.value.warningMessage)
        tts.stop()
        tts.shutdown()
        // Calling speakHanzi after shutdown must be a safe no-op
        tts.speakHanzi("谢谢")
    }

    @Test
    fun streamWithFailoverPreventsDuplicateCallsAfterPartialOutputAndPropagatesCancellation() = runBlocking {
        // 1. Primary succeeds -> fallback not invoked
        var fallbackCalls = 0
        val emitted1 = mutableListOf<String>()
        val result1 = TutorAiRepository.streamWithFailover(
            primaryStream = { onChunk ->
                onChunk("Nǐ hǎo!")
                "Nǐ hǎo!"
            },
            fallbackStream = { _ ->
                fallbackCalls++
                "fallback"
            },
            onEmit = { emitted1.add(it) }
        )
        assertEquals("Nǐ hǎo!", result1)
        assertEquals(0, fallbackCalls)
        assertEquals(listOf("Nǐ hǎo!"), emitted1)

        // 2. Transient failure BEFORE any chunk -> fallback invoked exactly once
        fallbackCalls = 0
        val emitted2 = mutableListOf<String>()
        val result2 = TutorAiRepository.streamWithFailover(
            primaryStream = { _ -> throw RuntimeException("HTTP 503 unavailable") },
            fallbackStream = { onChunk ->
                fallbackCalls++
                onChunk("Fallback answer")
                "Fallback answer"
            },
            onEmit = { emitted2.add(it) },
            isTransient = { true }
        )
        assertEquals("Fallback answer", result2)
        assertEquals(1, fallbackCalls)
        assertEquals(listOf("Fallback answer"), emitted2)

        // 3. Partial output followed by transient error -> NO fallback call, partial reply preserved
        fallbackCalls = 0
        val emitted3 = mutableListOf<String>()
        val result3 = TutorAiRepository.streamWithFailover(
            primaryStream = { onChunk ->
                onChunk("你好 means hello")
                throw RuntimeException("HTTP 503 connection reset")
            },
            fallbackStream = { _ ->
                fallbackCalls++
                "duplicate fallback reply"
            },
            onEmit = { emitted3.add(it) },
            isTransient = { true }
        )
        assertEquals(0, fallbackCalls)
        assertTrue(result3.startsWith("你好 means hello"))
        assertTrue(result3.contains("Reply ended early"))
        assertEquals(result3, emitted3.last())

        // 4. Partial output followed by timeout -> NO fallback call, partial reply preserved
        fallbackCalls = 0
        val emitted4 = mutableListOf<String>()
        val result4 = TutorAiRepository.streamWithFailover(
            primaryStream = { onChunk ->
                onChunk("Partial line")
                delay(200L)
                "Never reached"
            },
            fallbackStream = { _ ->
                fallbackCalls++
                "duplicate timeout fallback"
            },
            onEmit = { emitted4.add(it) },
            primaryTimeoutMs = 40L
        )
        assertEquals(0, fallbackCalls)
        assertTrue(result4.startsWith("Partial line"))
        assertTrue(result4.contains("Reply ended early"))

        // 5. Non-transient failure before output -> NO fallback call, throws friendly error
        fallbackCalls = 0
        var caughtNonTransient: Throwable? = null
        try {
            TutorAiRepository.streamWithFailover(
                primaryStream = { _ -> throw RuntimeException("HTTP 403 App Check") },
                fallbackStream = { _ ->
                    fallbackCalls++
                    "should not run"
                },
                onEmit = {},
                isTransient = { false }
            )
        } catch (t: Throwable) {
            caughtNonTransient = t
        }
        assertEquals(0, fallbackCalls)
        assertTrue(caughtNonTransient is IllegalStateException)
        assertTrue(caughtNonTransient!!.message!!.contains("verified", ignoreCase = true))

        // 6. CancellationException propagates immediately without calling fallback
        fallbackCalls = 0
        var caughtCancel = false
        try {
            TutorAiRepository.streamWithFailover(
                primaryStream = { _ -> throw CancellationException("user cleared chat") },
                fallbackStream = { _ ->
                    fallbackCalls++
                    "should not run"
                },
                onEmit = {}
            )
        } catch (_: CancellationException) {
            caughtCancel = true
        }
        assertTrue(caughtCancel)
        assertEquals(0, fallbackCalls)
    }

    @Test
    fun linguisticAuditRegressionsAndReminderReceiverSafetyPass() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dataset = runBlocking { HskDataRepository(context).loadDataset() }

        // 女儿 is a full two-syllable word (nǚ'ér), NOT erhua
        val nuEr = dataset.words.first { it.hanzi == "女儿" }
        val nuErInfo = WordExplanationHelper.explain(nuEr)
        assertEquals(2, nuErInfo.syllableItems.size)
        assertEquals(listOf("女", "儿"), nuErInfo.syllableItems.map { it.hanziChunk })
        assertTrue(nuErInfo.syllableItems.none { it.isErhua })

        // GrammarGuide le_past_change quick check must not contain ambiguous "我不买书了。"
        val leTopic = GrammarGuide.byId("le_past_change")!!
        assertFalse(leTopic.quickCheck.options.contains("我不买书了。"))
        assertEquals("我没买书。", leTopic.quickCheck.options[leTopic.quickCheck.correctIndex])

        // StudyReminderReceiver safely skips when disabled or already studied today
        val storage = StorageManager(context)
        val receiver = StudyReminderReceiver()
        storage.save(UserProgress(reminderEnabled = false))
        receiver.onReceive(context, Intent())
        storage.save(UserProgress(reminderEnabled = true, studyDates = listOf(StorageManager.todayIso())))
        receiver.onReceive(context, Intent())
    }
}
