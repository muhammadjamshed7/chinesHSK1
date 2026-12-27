package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.GrammarGuide
import com.example.data.HanziStrokeRepository
import com.example.data.HskDataRepository
import com.example.data.PinyinToneParser
import com.example.data.StrokePoint
import com.example.data.TutorAiRepository
import com.example.data.TutorChatMessage
import com.example.ui.screens.filterVocabularyWords
import com.example.util.LessonCompletion
import com.example.util.MilestoneBadges
import com.example.util.QuizEngine
import com.example.util.SentenceBuilderEngine
import com.example.util.SrsRating
import com.example.util.SrsScheduler
import com.example.util.StorageManager
import com.example.util.StudyBookmarksStore
import com.example.util.UserProgress
import com.example.util.WordExplanationHelper
import com.example.util.WritingProgressStore
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class HskDataVerificationTest {

    private fun loadDataset() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        HskDataRepository(context).loadDataset()
    }

    @Test
    fun all300WordsAnd31LessonsLoadInOrderAndBuildDistinct5QuestionQuizzes() {
        val dataset = loadDataset()

        assertEquals(300, dataset.words.size)
        assertEquals(31, dataset.lessons.size)
        assertEquals(14, dataset.unitGroups.size)
        assertEquals(dataset.meta.units, dataset.unitGroups.map { it.unitName })

        // First lesson is L01 starting with 你好
        val firstLesson = dataset.lessons.first()
        assertEquals("L01", firstLesson.id)
        assertEquals(1, firstLesson.order)
        val firstLessonWords = dataset.wordsForLesson(firstLesson)
        assertEquals("你好", firstLessonWords.first().hanzi)

        // Lessons are sorted sequentially 1..31
        assertEquals((1..31).toList(), dataset.lessons.map { it.order })

        // Every lesson resolves words in wordIds order, builds 5 distinct questions,
        // and distractors NEVER come from later lessons
        for (lesson in dataset.lessons) {
            val words = dataset.wordsForLesson(lesson)
            assertEquals(lesson.wordIds, words.map { it.id })
            assertTrue("Lesson ${lesson.id} should have words", words.isNotEmpty())

            val allowedWordIds = dataset.wordsUpToLesson(lesson.id).map { it.id }.toSet()
            val quiz = QuizEngine.buildLessonQuiz(dataset, lesson)
            assertEquals("Lesson ${lesson.id} must have 5 quiz questions", 5, quiz.size)
            assertEquals(
                "Lesson ${lesson.id} must have 5 distinct target words",
                5,
                quiz.map { it.targetWord.id }.distinct().size
            )
            quiz.forEach { q ->
                assertEquals("Question ${q.id} must have 4 options", 4, q.options.size)
                assertTrue(
                    "Question ${q.id} must contain its correct option",
                    q.options.any { it.id == q.correctOptionId }
                )
                q.options.forEach { opt ->
                    val wid = opt.id.toInt()
                    assertTrue(
                        "Distractor $wid in ${lesson.id} must not come from a later lesson",
                        wid in allowedWordIds
                    )
                }
            }
        }
    }

    @Test
    fun practiceQuizzesOnlyUseProvidedLearnedAndCurrentPool() {
        val dataset = loadDataset()
        val l01Words = dataset.wordsForLesson(dataset.lessons[0])
        val l02Words = dataset.wordsForLesson(dataset.lessons[1])
        val pool = l01Words + l02Words
        val allowedIds = pool.map { it.id }.toSet()

        val listening = QuizEngine.buildListeningPractice(pool, count = 5)
        val hanziMeaning = QuizEngine.buildHanziMeaningPractice(pool, count = 5)
        val sentence = QuizEngine.buildSentencePractice(pool, count = 5)
        val tone = QuizEngine.buildTonePractice(pool, count = 5)

        (listening + hanziMeaning + sentence).forEach { q ->
            assertTrue(q.targetWord.id in allowedIds)
            q.options.forEach { opt ->
                assertTrue("Practice option must stay in learned+current pool", opt.id.toInt() in allowedIds)
            }
        }
        tone.forEach { item ->
            assertTrue(item.word.id in allowedIds)
        }
    }

    @Test
    fun legacyLessonIdMigrationPreservesUserStatsAndStartsFromL01() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dataset = loadDataset()
        val storage = StorageManager(context)

        val legacyProgress = UserProgress(
            schemaVersion = 1,
            name = "Alex",
            dailyGoalMinutes = 20,
            darkMode = true,
            completedLessons = mapOf(
                "G1" to LessonCompletion("G1", 3, 5, "2026-01-01"),
                "W1" to LessonCompletion("W1", 2, 4, "2026-01-02")
            ),
            startedLessonIds = setOf("G1", "W1", "F1"),
            totalXp = 180,
            streak = 4,
            studyDates = listOf("2026-01-01", "2026-01-02")
        )
        storage.save(legacyProgress)

        val migrated = storage.reconcileWithDataset(
            progress = storage.load(),
            validLessonIds = dataset.lessonIndexById.keys,
            validWordIds = dataset.wordById.keys
        )

        assertTrue("Legacy lesson IDs must be cleared", migrated.completedLessons.isEmpty())
        assertTrue("Legacy started IDs must be cleared", migrated.startedLessonIds.isEmpty())
        assertEquals("Alex", migrated.name)
        assertEquals(20, migrated.dailyGoalMinutes)
        assertTrue(migrated.darkMode)
        assertEquals(180, migrated.totalXp)
        assertFalse(migrated.completedLessons.containsKey("L01"))
    }

    @Test
    fun erhuaAndAll300PinyinNumericTokensParseSafely() {
        val dataset = loadDataset()

        for (word in dataset.words) {
            val syllables = PinyinToneParser.parseWord(word.pinyinNumeric)
            assertTrue("Word ${word.hanzi} must parse >=1 syllable", syllables.isNotEmpty())
            syllables.forEach { s ->
                assertTrue("Tone must be 1..5 for ${word.pinyinNumeric}", s.tone in 1..5)
                assertTrue("Marked syllable must be non-blank", s.toneMarked.isNotBlank())
            }
        }

        // Verify specific erhua cases explicitly
        val wanr = PinyinToneParser.parseToken("wanr2")
        assertEquals(2, wanr.tone)
        assertEquals("wánr", wanr.toneMarked)
        assertTrue(wanr.isErhua)

        val dianr = PinyinToneParser.parseToken("dianr3")
        assertEquals(3, dianr.tone)
        assertEquals("diǎnr", dianr.toneMarked)
        assertTrue(dianr.isErhua)
    }

    @Test
    fun srsSchedulerUpdatesIntervalsProperly() {
        val today = 20_000L
        val good1 = SrsScheduler.review(null, 1, SrsRating.GOOD, today)
        assertEquals(1, good1.intervalDays)
        assertEquals(today + 1, good1.dueEpochDay)

        val good2 = SrsScheduler.review(good1, 1, SrsRating.GOOD, today + 1)
        assertEquals(6, good2.intervalDays)

        val again = SrsScheduler.review(good2, 1, SrsRating.AGAIN, today + 7)
        assertEquals(0, again.repetitions)
        assertEquals(today + 7, again.dueEpochDay)
    }

    @Test
    fun dailyStreakTracksConsecutiveDaysAndResetsOnMissedDay() {
        val today = java.time.LocalDate.of(2026, 11, 30)

        // No study dates -> 0 streak
        assertEquals(0, StorageManager.computeStreak(emptyList(), today))
        assertFalse(StorageManager.isStudiedToday(emptyList(), today))

        // 3 consecutive days ending today (with duplicate entry for today)
        val threeDayDates = listOf("2026-11-28", "2026-11-29", "2026-11-30", "2026-11-30")
        assertEquals(3, StorageManager.computeStreak(threeDayDates, today))
        assertTrue(StorageManager.isStudiedToday(threeDayDates, today))

        // 2 consecutive days ending yesterday -> streak still alive awaiting today
        val yesterdayDates = listOf("2026-11-28", "2026-11-29")
        assertEquals(2, StorageManager.computeStreak(yesterdayDates, today))
        assertFalse(StorageManager.isStudiedToday(yesterdayDates, today))

        // Missed both yesterday and today -> streak resets to 0
        val brokenDates = listOf("2026-11-26", "2026-11-27", "2026-11-28")
        assertEquals(0, StorageManager.computeStreak(brokenDates, today))
    }

    @Test
    fun milestoneBadgesUnlockAtExpectedThresholds() {
        // Fresh user -> 0 badges unlocked
        val freshBadges = MilestoneBadges.evaluate(
            progress = UserProgress(),
            wordsLearned = 0,
            totalWords = 300,
            lessonsCompleted = 0,
            totalLessons = 31
        )
        assertEquals(6, freshBadges.size)
        assertTrue(freshBadges.none { it.unlocked })

        // User with 7-day historical streak, 100 words learned, 10 lessons, and a 3-star quiz
        val weekDates = listOf(
            "2026-11-01", "2026-11-02", "2026-11-03", "2026-11-04",
            "2026-11-05", "2026-11-06", "2026-11-07"
        )
        assertEquals(7, StorageManager.computeLongestStreak(weekDates))

        val midProgress = UserProgress(
            completedLessons = mapOf("L01" to LessonCompletion("L01", 3, 5, "2026-11-01")),
            studyDates = weekDates,
            streak = 0 // even if current streak reset later, historical 7-day streak keeps badge unlocked
        )
        val midBadges = MilestoneBadges.evaluate(
            progress = midProgress,
            wordsLearned = 100,
            totalWords = 300,
            lessonsCompleted = 10,
            totalLessons = 31
        ).associateBy { it.id }

        assertTrue(midBadges.getValue("first_lesson").unlocked)
        assertTrue(midBadges.getValue("first_week_streak").unlocked)
        assertTrue(midBadges.getValue("fifty_words").unlocked)
        assertTrue(midBadges.getValue("hundred_words").unlocked)
        assertTrue(midBadges.getValue("perfect_quiz").unlocked)
        assertFalse(midBadges.getValue("hsk1_master").unlocked)

        // All 31 lessons completed -> HSK 1 Master unlocks
        val masterBadges = MilestoneBadges.evaluate(
            progress = midProgress,
            wordsLearned = 300,
            totalWords = 300,
            lessonsCompleted = 31,
            totalLessons = 31
        ).associateBy { it.id }
        assertTrue(masterBadges.getValue("hsk1_master").unlocked)
    }

    @Test
    fun vocabularySearchMatchesHanziAndEnglishInOrder() {
        val dataset = loadDataset()

        // Blank query returns all 300 words in learning order (starting with 你好)
        val all = filterVocabularyWords(dataset.words, "   ")
        assertEquals(300, all.size)
        assertEquals("你好", all.first().hanzi)

        // Search by hanzi
        val byHanzi = filterVocabularyWords(dataset.words, "你好")
        assertTrue(byHanzi.any { it.hanzi == "你好" })

        // Search by English (case-insensitive)
        val byEnglish = filterVocabularyWords(dataset.words, "HELLO")
        assertTrue(byEnglish.any { it.hanzi == "你好" })
        assertEquals(byEnglish.map { it.order }.sorted(), byEnglish.map { it.order })

        // No matches returns empty list safely
        val noMatch = filterVocabularyWords(dataset.words, "zzzz-not-in-hsk1")
        assertTrue(noMatch.isEmpty())
    }

    @Test
    fun grammarGuidesAndWordExplanationsAreValidForAll300Words() {
        val dataset = loadDataset()

        // Verify all 12 beginner grammar topics
        assertEquals(12, GrammarGuide.topics.size)
        assertEquals((1..12).toList(), GrammarGuide.topics.map { it.order })
        assertEquals(12, GrammarGuide.topics.map { it.id }.distinct().size)

        GrammarGuide.topics.forEach { topic ->
            assertTrue("Topic ${topic.id} must have formula parts", topic.formulaParts.isNotEmpty())
            assertTrue("Topic ${topic.id} must have examples", topic.examples.isNotEmpty())
            assertTrue("Topic ${topic.id} must have quick rules", topic.quickRules.isNotEmpty())
            assertTrue(
                "Topic ${topic.id} quickCheck correctIndex must be valid",
                topic.quickCheck.correctIndex in topic.quickCheck.options.indices
            )
            assertTrue(
                "Topic ${topic.id} quickCheck explanation must be non-blank",
                topic.quickCheck.explanation.isNotBlank()
            )
        }

        // Verify WordExplanationHelper works safely for every single word in hsk1.json
        dataset.words.forEach { word ->
            val info = WordExplanationHelper.explain(word)
            assertTrue("Word ${word.hanzi} must produce syllable items", info.syllableItems.isNotEmpty())
            assertTrue("Word ${word.hanzi} must have plain POS title", info.posPlainTitle.isNotBlank())
            assertTrue("Word ${word.hanzi} must have usage explanation", info.usageExplanation.isNotBlank())
        }

        // Verify double-3rd-tone sandhi note on 你好 and erhua handling on 一点儿
        val niHao = dataset.words.first { it.hanzi == "你好" }
        val niHaoInfo = WordExplanationHelper.explain(niHao)
        assertTrue(
            "你好 should include 3rd-tone flow pronunciation note",
            niHaoInfo.pronunciationNotes.any { it.contains("3rd tones") }
        )

        val yiDianr = dataset.words.first { it.hanzi == "一点儿" }
        val yiDianrInfo = WordExplanationHelper.explain(yiDianr)
        assertTrue(
            "一点儿 should include erhua note",
            yiDianrInfo.pronunciationNotes.any { it.contains("Erhua") }
        )
        assertEquals("点儿", yiDianrInfo.syllableItems.last().hanziChunk)
    }

    @Test
    fun sentenceBuilderAndBookmarksStoreWorkOffline() {
        assertEquals(30, SentenceBuilderEngine.availableCount())

        val mixed = SentenceBuilderEngine.buildSession(topicId = null, count = 5)
        assertEquals(5, mixed.size)
        mixed.forEach { q ->
            assertTrue("Expected blocks must match target sentence", q.expectedBlocks.joinToString("") == q.targetSentenceHanzi)
            assertEquals("Shuffled count must match expected", q.expectedBlocks.size, q.shuffledBlocks.size)
            assertEquals(q.expectedBlocks.sorted(), q.shuffledBlocks.map { it.text }.sorted())
            assertTrue("Pattern formula must be non-blank", q.patternFormula.isNotBlank())
        }

        // Every grammar stage produces 5 valid drills
        com.example.data.GrammarStage.entries.forEach { stage ->
            val session = SentenceBuilderEngine.buildSession(stage = stage, count = 5)
            assertEquals(5, session.size)
        }

        // Every grammar guide produces drills led by that topic
        GrammarGuide.topics.forEach { topic ->
            val session = SentenceBuilderEngine.buildSession(topicId = topic.id, count = 5)
            assertEquals(5, session.size)
            assertEquals("First drill should match requested grammar topic", topic.id, session.first().topicId)
        }

        // Bookmarks & mistakes store persists IDs safely
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = StudyBookmarksStore(context)
        store.saveBookmarkedIds(setOf(1, 5, 12))
        store.saveMistakeIds(setOf(3, 8))
        assertEquals(setOf(1, 5, 12), store.loadBookmarkedIds())
        assertEquals(setOf(3, 8), store.loadMistakeIds())
    }

    @Test
    fun writingProgressStorePersistsMasteredWordsAndChars() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = WritingProgressStore(context)

        store.saveMasteredWordIds(setOf(1, 4, 15))
        store.savePracticedChars(setOf("你", "好", "我"))

        assertEquals(setOf(1, 4, 15), store.loadMasteredWordIds())
        assertEquals(setOf("你", "好", "我"), store.loadPracticedChars())
    }

    @Test
    fun hanziStrokeDataCoversAllHsk1CharactersAndInterpolatesMedians() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dataset = loadDataset()
        val strokesMap = runBlocking { HanziStrokeRepository(context).loadAll() }

        val uniqueChars = dataset.words
            .flatMap { it.hanzi.toList() }
            .filter { it in '\u4e00'..'\u9fff' }
            .map { it.toString() }
            .toSet()

        assertEquals(248, uniqueChars.size)
        uniqueChars.forEach { ch ->
            val data = strokesMap[ch]
            assertTrue("Missing stroke data for $ch", data != null)
            assertEquals("Stroke paths and medians must match for $ch", data!!.strokePaths.size, data.medians.size)
            assertTrue("Character $ch must have at least 1 stroke", data.strokeCount >= 1)
        }

        // Verify 你 has 7 strokes and radical strokes are valid indices
        val ni = strokesMap.getValue("你")
        assertEquals(7, ni.strokeCount)
        assertTrue(ni.radicalStrokeIndices.all { it in 0 until ni.strokeCount })

        // Verify median slicing interpolation
        val sampleLine = listOf(StrokePoint(0f, 0f), StrokePoint(100f, 0f))
        val half = HanziStrokeRepository.sliceMedian(sampleLine, 0.5f)
        assertEquals(2, half.size)
        assertEquals(50f, half.last().x, 0.01f)
        assertEquals(0f, half.last().y, 0.01f)

        val (cx, cy) = HanziStrokeRepository.toCanvasPoint(StrokePoint(512f, 388f), 100f, paddingFraction = 1f)
        assertEquals(50f, cx, 0.1f)
        assertEquals(50f, cy, 0.1f)
    }

    @Test
    fun bugFixRegressionTestsPassForMistakesDistractorsAndTutorHistory() {
        val dataset = loadDataset()

        // 1. Mistakes review always aligns prompt, options, correctOptionId, and targetWord
        val mistakes = dataset.words.take(3)
        val pool = dataset.words.take(6)
        val review = QuizEngine.buildMistakesReview(mistakes, pool, count = 5)
        assertEquals(3, review.size)
        review.forEach { q ->
            assertEquals(4, q.options.size)
            assertEquals(q.targetWord.id.toString(), q.correctOptionId)
            assertTrue(q.options.any { it.id == q.correctOptionId })
            assertTrue(q.targetWord.id in mistakes.map { it.id })
        }

        // 2. A tiny pool must prefer fewer unambiguous options over duplicate meanings.
        val base = dataset.words.take(4)
        val dupPool = listOf(
            base[0].copy(english = "Same"),
            base[1].copy(english = "Same"),
            base[2].copy(english = "Different"),
            base[3].copy(english = "Other")
        )
        val dupQuestions = QuizEngine.buildHanziMeaningPractice(dupPool, count = 4)
        dupQuestions.forEach { q ->
            assertEquals(3, q.options.size)
            assertEquals(q.options.size, q.options.map { it.primaryText }.distinct().size)
            assertEquals(q.options.size, q.options.map { it.id }.distinct().size)
        }

        // 3. Tutor chat history drops leading model greeting, skips errors/blanks, alternates roles,
        //    and drops trailing user turn before sendMessageStream
        val rawHistory = listOf(
            TutorChatMessage("w", isUser = false, text = "Welcome!"),
            TutorChatMessage("u1", isUser = true, text = "Hi"),
            TutorChatMessage("e1", isUser = false, text = "Error!", isError = true),
            TutorChatMessage("u2", isUser = true, text = "Explain 你好"),
            TutorChatMessage("b1", isUser = false, text = "   "),
            TutorChatMessage("m1", isUser = false, text = "Nǐ hǎo means hello."),
            TutorChatMessage("u3", isUser = true, text = "Thanks!")
        )
        val sanitized = TutorAiRepository.sanitizeChatHistory(rawHistory)
        assertEquals(listOf("u2", "m1"), sanitized.map { it.id })
        assertTrue(sanitized.first().isUser)
        assertFalse(sanitized.last().isUser)
    }

    @Test
    fun productionHardeningTestsForSrsStoragePinyinAndReminder() {
        // 1. SrsScheduler recovers safely from NaN, negative ease, and negative counters
        val corrupted = com.example.util.SrsCardState(
            wordId = 1,
            repetitions = -3,
            intervalDays = -5,
            easeFactor = Double.NaN,
            dueEpochDay = 0L
        )
        val reviewed = SrsScheduler.review(corrupted, wordId = 1, rating = SrsRating.GOOD, today = 20_000L)
        assertTrue("easeFactor must be finite and >= 1.3", reviewed.easeFactor.isFinite() && reviewed.easeFactor >= 1.3)
        assertEquals(1, reviewed.repetitions)
        assertEquals(1, reviewed.intervalDays)

        val hugeInterval = com.example.util.SrsCardState(
            wordId = 2,
            repetitions = 10,
            intervalDays = 10_000,
            easeFactor = 0.5,
            dueEpochDay = 0L
        )
        val capped = SrsScheduler.review(hugeInterval, wordId = 2, rating = SrsRating.EASY, today = 20_000L)
        assertTrue("intervalDays must be capped safely", capped.intervalDays <= 3650)
        assertTrue("easeFactor floor must be enforced", capped.easeFactor >= 1.3)

        // 2. StorageManager sanitizes corrupted persisted values
        val context = ApplicationProvider.getApplicationContext<Context>()
        val storage = StorageManager(context)
        storage.save(
            UserProgress(
                totalXp = -42,
                srsMap = mapOf(
                    1 to com.example.util.SrsCardState(
                        wordId = 1,
                        repetitions = -2,
                        intervalDays = -1,
                        easeFactor = Double.NaN
                    )
                )
            )
        )
        val loaded = storage.load()
        assertEquals(0, loaded.totalXp)
        val loadedCard = loaded.srsMap.getValue(1)
        assertEquals(0, loadedCard.repetitions)
        assertEquals(0, loadedCard.intervalDays)
        assertEquals(2.5, loadedCard.easeFactor, 0.001)

        // 3. PinyinToneParser handles uppercase V / U: safely
        val upperV = PinyinToneParser.parseToken("LV3")
        assertEquals("LǙ", upperV.toneMarked)
        val upperUColon = PinyinToneParser.parseToken("NU:3")
        assertEquals("NǙ", upperUColon.toneMarked)

        // 4. GrammarProgressStore persists IDs via defensive copy
        val grammarStore = com.example.util.GrammarProgressStore(context)
        val mutableIds = mutableSetOf("g1", "g2")
        grammarStore.saveCompletedIds(mutableIds)
        mutableIds.add("g3")
        assertEquals(setOf("g1", "g2"), grammarStore.loadCompletedIds())

        // 5. StudyReminderScheduler cancel/schedule execute cleanly without throwing
        com.example.util.StudyReminderScheduler.ensureChannel(context)
        com.example.util.StudyReminderScheduler.scheduleDaily(context)
        com.example.util.StudyReminderScheduler.cancel(context)
    }
    @Test
    fun listeningDistractorsNeverShareTargetPronunciationOrAppearInSentence() {
        val dataset = loadDataset()
        repeat(30) {
            QuizEngine.buildListeningPractice(dataset.words, count = 30).forEach { q ->
                val distractors = q.options.filter { it.id != q.correctOptionId }.map { dataset.wordById.getValue(it.id.toInt()) }
                if (q.kind == com.example.util.QuizQuestionKind.LISTENING_WORD ||
                    q.kind == com.example.util.QuizQuestionKind.LISTENING_SENTENCE) {
                    assertTrue(distractors.none { it.pinyinNumeric.replace(" ", "") == q.targetWord.pinyinNumeric.replace(" ", "") })
                }
                if (q.kind == com.example.util.QuizQuestionKind.LISTENING_SENTENCE) {
                    assertTrue(distractors.none { q.audioHanzi.orEmpty().contains(it.hanzi) })
                }
                assertEquals(q.options.size, q.options.map { it.primaryText }.distinct().size)
            }
        }
    }

    @Test
    fun pinyinSearchAcceptsToneMarksNumbersAndPlainText() {
        val words = loadDataset().words
        for (query in listOf("ni hao", "nǐ hǎo", "ni3 hao3", "NIHAO")) {
            assertTrue(query, filterVocabularyWords(words, query).any { it.hanzi == "你好" })
        }
    }
}
