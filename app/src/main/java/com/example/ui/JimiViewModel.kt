package com.example.ui

import android.app.Application
import android.os.SystemClock
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AiModelConfig
import com.example.data.CloudProgressSnapshot
import com.example.data.CloudLocalStore
import com.example.data.GrammarTopic
import com.example.data.HanziStrokeData
import com.example.data.HanziStrokeRepository
import com.example.data.HskDataRepository
import com.example.data.HskDataset
import com.example.data.HskLesson
import com.example.data.HskWord
import com.example.data.TutorAiRepository
import com.example.data.TutorChatMessage
import com.example.ui.components.JimiTab
import com.example.util.AccountStorage
import com.example.util.QuizScoring
import com.example.util.FeedbackHelper
import com.example.util.GrammarProgressStore
import com.example.util.LessonCompletion
import com.example.util.MAX_HISTORY_ENTRIES
import com.example.util.QuizEngine
import com.example.util.QuizQuestion
import com.example.util.SrsRating
import com.example.util.SrsScheduler
import com.example.util.StorageManager
import com.example.util.StudyBookmarksStore
import com.example.util.StudyHistoryEntry
import com.example.util.StudyReminderScheduler
import com.example.util.ThemeManager
import com.example.util.TonePracticeItem
import com.example.util.TtsManager
import com.example.util.TtsUiState
import com.example.util.UserIdentity
import com.example.util.UserProfileIdentity
import com.example.util.UserProgress
import com.example.util.WritingProgressStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.UUID

private const val TAG = "JimiViewModel"

sealed interface DatasetState {
    data object Loading : DatasetState
    data class Ready(val dataset: HskDataset) : DatasetState
    data class Error(val message: String) : DatasetState
}

enum class QuizSessionMode(val label: String) {
    LESSON("Lesson Quiz"),
    LISTENING("Listening Quiz"),
    HANZI_MEANING("Hanzi ↔ Meaning"),
    SENTENCE("Sentence Practice"),
    MISTAKES("Mistakes Review")
}

data class ActiveQuizSession(
    val mode: QuizSessionMode,
    val title: String,
    val lessonId: String? = null,
    val questions: List<QuizQuestion>,
    val id: String = UUID.randomUUID().toString()
)

sealed interface AppScreen {
    data object Main : AppScreen
    data class Flashcards(val lesson: HskLesson) : AppScreen
    data class Quiz(val session: ActiveQuizSession) : AppScreen
    data class SrsReview(val queue: List<HskWord>) : AppScreen
    data class TonePractice(val items: List<TonePracticeItem>) : AppScreen
    data class TutorChat(val contextWord: HskWord? = null) : AppScreen
    data object VocabularyOverview : AppScreen
    data class GrammarGuide(val initialTopicId: String? = null) : AppScreen
    data class SentenceBuilder(
        val topicId: String? = null,
        val title: String = "Sentence Unscramble"
    ) : AppScreen
    data object PinyinChart : AppScreen
    data object HanziWriting : AppScreen
}

data class TutorChatUiState(
    val messages: List<TutorChatMessage> = emptyList(),
    val isStreaming: Boolean = false,
    val isOnline: Boolean = true,
    val contextWord: HskWord? = null
)

class JimiViewModel(application: Application) : AndroidViewModel(application) {
    private val dataRepo = HskDataRepository(application)
    private val _accountUid = MutableStateFlow(AccountStorage.firebaseUid())
    val accountUid: StateFlow<String?> = _accountUid.asStateFlow()
    private var storage = StorageManager(application, _accountUid.value)
    private var grammarStore = GrammarProgressStore(application, _accountUid.value)
    private var bookmarksStore = StudyBookmarksStore(application, _accountUid.value)
    private var writingStore = WritingProgressStore(application, _accountUid.value)
    private var cloudLocalStore = _accountUid.value?.let { CloudLocalStore(application, it) }
    private val _syncRevision = MutableStateFlow(0L)
    val syncRevision: StateFlow<Long> = _syncRevision.asStateFlow()
    private val strokeRepo = HanziStrokeRepository(application)
    private val ttsManager = TtsManager(application)
    private val tutorRepo = TutorAiRepository(application)

    private val _showSplash = MutableStateFlow(true)
    val showSplash: StateFlow<Boolean> = _showSplash.asStateFlow()

    private val _datasetState = MutableStateFlow<DatasetState>(DatasetState.Loading)
    val datasetState: StateFlow<DatasetState> = _datasetState.asStateFlow()

    private val _progress = MutableStateFlow(storage.load())
    val progress: StateFlow<UserProgress> = _progress.asStateFlow()

    private val _completedGrammarIds = MutableStateFlow(grammarStore.loadCompletedIds())
    val completedGrammarIds: StateFlow<Set<String>> = _completedGrammarIds.asStateFlow()

    private val _bookmarkedWordIds = MutableStateFlow(bookmarksStore.loadBookmarkedIds())
    val bookmarkedWordIds: StateFlow<Set<Int>> = _bookmarkedWordIds.asStateFlow()

    private val _mistakeWordIds = MutableStateFlow(bookmarksStore.loadMistakeIds())
    val mistakeWordIds: StateFlow<Set<Int>> = _mistakeWordIds.asStateFlow()

    private val _masteredWritingWordIds = MutableStateFlow(writingStore.loadMasteredWordIds())
    val masteredWritingWordIds: StateFlow<Set<Int>> = _masteredWritingWordIds.asStateFlow()

    private val _practicedHanziChars = MutableStateFlow(writingStore.loadPracticedChars())
    val practicedHanziChars: StateFlow<Set<String>> = _practicedHanziChars.asStateFlow()

    private val _strokeDataMap = MutableStateFlow<Map<String, HanziStrokeData>>(emptyMap())
    val strokeDataMap: StateFlow<Map<String, HanziStrokeData>> = _strokeDataMap.asStateFlow()

    private val themeManager = ThemeManager(
        context = application,
        initialDarkMode = _progress.value.darkMode
    )
    val isDarkMode: StateFlow<Boolean> = themeManager.isDarkMode

    private val _selectedTab = MutableStateFlow(JimiTab.HOME)
    val selectedTab: StateFlow<JimiTab> = _selectedTab.asStateFlow()

    private val _backStack = MutableStateFlow<List<AppScreen>>(listOf(AppScreen.Main))
    val currentScreen: StateFlow<AppScreen> = MutableStateFlow<AppScreen>(AppScreen.Main).also { flow ->
        viewModelScope.launch {
            _backStack.collect { stack ->
                flow.value = stack.lastOrNull() ?: AppScreen.Main
            }
        }
    }

    val ttsState: StateFlow<TtsUiState> = ttsManager.state

    private val _tutorState = MutableStateFlow(
        TutorChatUiState(
            messages = listOf(
                TutorChatMessage(
                    id = "welcome",
                    isUser = false,
                    text = "Nǐ hǎo (你好)! I'm your HSK 1 Chinese tutor. Ask me about any word, grammar point, or request extra example sentences!"
                )
            ),
            isOnline = tutorRepo.isOnline()
        )
    )
    val tutorState: StateFlow<TutorChatUiState> = _tutorState.asStateFlow()

    private var tutorJob: Job? = null
    private var lastTutorSendMs: Long = 0L

    init {
        AccountStorage.setActiveUid(application, _accountUid.value)
        restoreAccountJournal()
        loadData()
        StudyReminderScheduler.reconcileFromStorage(application)
    }

    fun switchAccount(uid: String?) {
        if (_accountUid.value == uid) return
        val app = getApplication<Application>()
        ttsManager.stop()
        clearTutorChat()
        _tutorState.value = _tutorState.value.copy(contextWord = null)
        _backStack.value = listOf(AppScreen.Main)
        _selectedTab.value = JimiTab.HOME
        storage = StorageManager(app, uid)
        grammarStore = GrammarProgressStore(app, uid)
        bookmarksStore = StudyBookmarksStore(app, uid)
        writingStore = WritingProgressStore(app, uid)
        cloudLocalStore = uid?.let { CloudLocalStore(app, it) }
        val local = storage.load()
        val dataset = (_datasetState.value as? DatasetState.Ready)?.dataset
        _progress.value = if (dataset == null) local else storage.reconcileWithDataset(
            local, dataset.lessonIndexById.keys, dataset.wordById.keys)
        _completedGrammarIds.value = grammarStore.loadCompletedIds()
        _bookmarkedWordIds.value = bookmarksStore.loadBookmarkedIds()
        _mistakeWordIds.value = bookmarksStore.loadMistakeIds()
        _masteredWritingWordIds.value = writingStore.loadMasteredWordIds()
        _practicedHanziChars.value = writingStore.loadPracticedChars()
        _accountUid.value = uid
        restoreAccountJournal()
        AccountStorage.setActiveUid(app, uid)
        StudyReminderScheduler.reconcileFromStorage(app)
        _syncRevision.value++
    }

    private fun restoreAccountJournal() {
        runCatching { cloudLocalStore?.local() }.onSuccess { snapshot ->
            if (snapshot != null) applyCloudSnapshot(snapshot)
        }.onFailure { Log.w(TAG, "Unable to restore account journal; local mirrors retained.") }
    }

    private fun persistLocalChange() {
        _accountUid.value?.let { uid ->
            cloudLocalStore?.saveLocal(buildCloudSnapshot(uid))
        }
        _syncRevision.value++
    }

    /** Import is explicit and only supported into an empty, server-confirmed account. */
    fun canImportGuestProgress(): Boolean {
        val store = cloudLocalStore ?: return false
        val baseline = runCatching { store.baseline() }.getOrNull() ?: return false
        val current = buildCloudSnapshot(baseline.userId)
        fun hasProgress(s: CloudProgressSnapshot) = s.totalXp > 0 || s.completedLessons.isNotEmpty() ||
            s.startedLessonIds.isNotEmpty() || s.studyDates.isNotEmpty() || s.srsMap.isNotEmpty() ||
            s.bookmarkedWordIds.isNotEmpty() || s.completedGrammarIds.isNotEmpty() ||
            s.mistakeWordIds.isNotEmpty() || s.masteredWritingWordIds.isNotEmpty() ||
            s.practicedHanziChars.isNotEmpty()
        return !hasProgress(baseline) && !hasProgress(current) &&
            hasProgress(guestSnapshot(baseline.userId))
    }

    private fun guestSnapshot(uid: String): CloudProgressSnapshot {
        val app = getApplication<Application>()
        return CloudProgressSnapshot.fromLocal(uid, StorageManager(app).load(),
            GrammarProgressStore(app).loadCompletedIds(), StudyBookmarksStore(app).loadBookmarkedIds(),
            StudyBookmarksStore(app).loadMistakeIds(), WritingProgressStore(app).loadMasteredWordIds(),
            WritingProgressStore(app).loadPracticedChars())
    }

    fun importGuestProgress(): Boolean {
        val uid = _accountUid.value ?: return false
        if (!canImportGuestProgress()) return false
        val guest = guestSnapshot(uid)
        val current = buildCloudSnapshot(uid)
        applyCloudSnapshot(
            guest.copy(
                displayName = current.displayName,
                hasCustomName = current.hasCustomName,
                firstName = current.firstName,
                lastName = current.lastName,
                email = current.email,
                photoUrl = current.photoUrl,
                resetId = current.resetId,
                resetClearBookmarks = current.resetClearBookmarks
            )
        )
        persistLocalChange()
        return true
    }

    fun recordStudySeconds(uid: String?, seconds: Long, date: String = StorageManager.todayIso()) {
        if (_accountUid.value != uid || seconds <= 0) return
        updateProgress { current ->
            val duration = (current.studySecondsByDate[date] ?: 0L) + seconds
            val dates = (current.studyDates + date).distinct().sorted()
            current.copy(
                studySecondsByDate = (current.studySecondsByDate + (date to duration.coerceAtMost(86400L)))
                    .toSortedMap().entries.toList().takeLast(400).associate { it.toPair() },
                studyDates = dates,
                streak = StorageManager.computeStreak(dates)
            )
        }
    }

    fun finishSplash() {
        _showSplash.value = false
    }

    fun loadData() {
        viewModelScope.launch {
            _datasetState.value = DatasetState.Loading
            try {
                val dataset = dataRepo.loadDataset()
                val reconciled = storage.reconcileWithDataset(
                    progress = _progress.value,
                    validLessonIds = dataset.lessonIndexById.keys,
                    validWordIds = dataset.wordById.keys
                )
                if (reconciled != _progress.value) {
                    _progress.value = reconciled
                    persistLocalChange()
                }
                _datasetState.value = DatasetState.Ready(dataset)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to load hsk1.json", e)
                _datasetState.value = DatasetState.Error(
                    "Could not load the HSK 1 curriculum. Please restart Jimi."
                )
            }
        }
    }

    fun selectTab(tab: JimiTab) {
        _selectedTab.value = tab
    }

    private fun pushScreen(screen: AppScreen) {
        ttsManager.stop()
        _backStack.value = _backStack.value + screen
    }

    fun navigateBack() {
        ttsManager.stop()
        val stack = _backStack.value
        if (stack.size > 1) {
            _backStack.value = stack.dropLast(1)
        }
    }

    fun navigateToMain() {
        ttsManager.stop()
        _backStack.value = listOf(AppScreen.Main)
    }

    // --- Lesson Unlock & Progress Logic ---

    fun isLessonUnlocked(lessonIndex: Int, dataset: HskDataset, progress: UserProgress): Boolean {
        if (lessonIndex <= 0) return true
        val prevLesson = dataset.lessons.getOrNull(lessonIndex - 1) ?: return false
        return progress.completedLessons.containsKey(prevLesson.id)
    }

    fun studiedWords(dataset: HskDataset, progress: UserProgress): List<HskWord> {
        val currentLessonId = dataset.lessons
            .firstOrNull { !progress.completedLessons.containsKey(it.id) }
            ?.id
        return dataset.lessons
            .filter { progress.completedLessons.containsKey(it.id) || it.id == currentLessonId }
            .flatMap { dataset.wordsForLesson(it) }
            .distinctBy { it.id }
    }

    fun dueSrsWords(dataset: HskDataset, progress: UserProgress): List<HskWord> {
        if (wordsLearnedCount(dataset, progress) < 4) return emptyList()
        val today = SrsScheduler.todayEpochDay()
        return studiedWords(dataset, progress).filter { word ->
            SrsScheduler.isDue(progress.srsMap[word.id], today)
        }
    }

    fun learnedWordIds(dataset: HskDataset, progress: UserProgress): Set<Int> {
        return dataset.lessons
            .filter { progress.completedLessons.containsKey(it.id) }
            .flatMap { it.wordIds }
            .toSet()
    }

    fun wordsLearnedCount(dataset: HskDataset, progress: UserProgress): Int {
        return learnedWordIds(dataset, progress).size
    }

    // --- Lesson & Practice Launchers ---

    fun openVocabularyOverview() {
        pushScreen(AppScreen.VocabularyOverview)
    }

    fun openGrammarGuide(topicId: String? = null) {
        pushScreen(AppScreen.GrammarGuide(topicId))
    }

    fun toggleGrammarTopicCompleted(topicId: String) {
        val current = _completedGrammarIds.value
        val updated = if (topicId in current) current - topicId else current + topicId
        _completedGrammarIds.value = updated
        grammarStore.saveCompletedIds(updated)
        persistLocalChange()
    }

    fun openSentenceBuilder(topicId: String? = null, title: String = "Sentence Unscramble") {
        pushScreen(AppScreen.SentenceBuilder(topicId = topicId, title = title))
    }

    fun openPinyinChart() {
        pushScreen(AppScreen.PinyinChart)
    }

    fun openHanziWriting() {
        if (_strokeDataMap.value.isEmpty()) {
            viewModelScope.launch {
                try {
                    _strokeDataMap.value = strokeRepo.loadAll()
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to load hanzi_strokes.json", e)
                }
            }
        }
        pushScreen(AppScreen.HanziWriting)
    }

    fun markHanziCharPracticed(ch: String) {
        if (ch.isBlank()) return
        val current = _practicedHanziChars.value
        if (ch !in current) {
            val updated = current + ch
            _practicedHanziChars.value = updated
            writingStore.savePracticedChars(updated)
            persistLocalChange()
        }
    }

    fun markWritingWordMastered(word: HskWord) {
        val current = _masteredWritingWordIds.value
        val todayIso = StorageManager.todayIso()
        if (word.id !in current) {
            val updated = current + word.id
            _masteredWritingWordIds.value = updated
            writingStore.saveMasteredWordIds(updated)

            val xpEarned = 5
            updateProgress { progress ->
                val newDates = (progress.studyDates + todayIso).distinct().sorted()
                val entry = StudyHistoryEntry(
                    id = "writing_${word.id}_${progress.resetId}",
                    dateIso = todayIso,
                    title = "Write ${word.hanzi}",
                    mode = "Hanzi Writing",
                    scoreText = "Mastered",
                    xpEarned = xpEarned
                )
                progress.copy(
                    totalXp = progress.totalXp + xpEarned,
                    streak = StorageManager.computeStreak(newDates),
                    studyDates = newDates,
                    history = (listOf(entry) + progress.history).take(MAX_HISTORY_ENTRIES)
                )
            }
        } else {
            updateProgress { progress ->
                val newDates = (progress.studyDates + todayIso).distinct().sorted()
                progress.copy(
                    streak = StorageManager.computeStreak(newDates),
                    studyDates = newDates
                )
            }
        }
    }

    fun toggleBookmark(wordId: Int) {
        val current = _bookmarkedWordIds.value
        val updated = if (wordId in current) current - wordId else current + wordId
        _bookmarkedWordIds.value = updated
        bookmarksStore.saveBookmarkedIds(updated)
        persistLocalChange()
    }

    fun recordMistakeWord(wordId: Int) {
        val current = _mistakeWordIds.value
        if (wordId !in current) {
            val updated = current + wordId
            _mistakeWordIds.value = updated
            bookmarksStore.saveMistakeIds(updated)
            persistLocalChange()
        }
    }

    fun clearMistakeWord(wordId: Int) {
        val current = _mistakeWordIds.value
        if (wordId in current) {
            val updated = current - wordId
            _mistakeWordIds.value = updated
            bookmarksStore.saveMistakeIds(updated)
            persistLocalChange()
        }
    }

    fun startMistakesReview() {
        val dataset = (_datasetState.value as? DatasetState.Ready)?.dataset ?: return
        val mistakeWords = _mistakeWordIds.value.mapNotNull { dataset.wordById[it] }
        if (mistakeWords.isEmpty()) return
        val studiedPool = (mistakeWords + studiedWords(dataset, _progress.value)).distinctBy { it.id }
        val distractorPool = if (studiedPool.size >= 4) {
            studiedPool
        } else {
            (studiedPool + dataset.words.take(6)).distinctBy { it.id }
        }
        val questions = QuizEngine.buildMistakesReview(
            mistakeWords = mistakeWords,
            distractorPool = distractorPool,
            count = 5
        )
        if (questions.isEmpty()) return
        pushScreen(
            AppScreen.Quiz(
                ActiveQuizSession(
                    mode = QuizSessionMode.MISTAKES,
                    title = "Mistakes Review",
                    questions = questions
                )
            )
        )
    }

    fun openLesson(lesson: HskLesson) {
        updateProgress { current ->
            if (lesson.id in current.startedLessonIds) current
            else current.copy(startedLessonIds = current.startedLessonIds + lesson.id)
        }
        pushScreen(AppScreen.Flashcards(lesson))
    }

    fun startLessonQuiz(lesson: HskLesson) {
        val dataset = (_datasetState.value as? DatasetState.Ready)?.dataset ?: return
        val questions = QuizEngine.buildLessonQuiz(dataset, lesson)
        val session = ActiveQuizSession(
            mode = QuizSessionMode.LESSON,
            title = lesson.title,
            lessonId = lesson.id,
            questions = questions
        )
        // Replace Flashcards on top with Quiz so finishing returns smoothly to Home
        ttsManager.stop()
        val stack = _backStack.value
        val base = if (stack.lastOrNull() is AppScreen.Flashcards) stack.dropLast(1) else stack
        _backStack.value = base + AppScreen.Quiz(session)
    }

    fun startSrsReview() {
        val dataset = (_datasetState.value as? DatasetState.Ready)?.dataset ?: return
        if (wordsLearnedCount(dataset, _progress.value) < 4) return
        val due = dueSrsWords(dataset, _progress.value)
        pushScreen(AppScreen.SrsReview(due))
    }

    fun startListeningPractice() {
        val dataset = (_datasetState.value as? DatasetState.Ready)?.dataset ?: return
        if (wordsLearnedCount(dataset, _progress.value) < 4) return
        val pool = studiedWords(dataset, _progress.value)
        val questions = QuizEngine.buildListeningPractice(pool, count = 5)
        pushScreen(
            AppScreen.Quiz(
                ActiveQuizSession(
                    mode = QuizSessionMode.LISTENING,
                    title = "Listening Practice",
                    questions = questions
                )
            )
        )
    }

    fun startHanziMeaningPractice() {
        val dataset = (_datasetState.value as? DatasetState.Ready)?.dataset ?: return
        if (wordsLearnedCount(dataset, _progress.value) < 4) return
        val pool = studiedWords(dataset, _progress.value)
        val questions = QuizEngine.buildHanziMeaningPractice(pool, count = 5)
        pushScreen(
            AppScreen.Quiz(
                ActiveQuizSession(
                    mode = QuizSessionMode.HANZI_MEANING,
                    title = "Hanzi ↔ Meaning",
                    questions = questions
                )
            )
        )
    }

    fun startSentencePractice() {
        val dataset = (_datasetState.value as? DatasetState.Ready)?.dataset ?: return
        if (wordsLearnedCount(dataset, _progress.value) < 4) return
        val pool = studiedWords(dataset, _progress.value)
        val questions = QuizEngine.buildSentencePractice(pool, count = 5)
        pushScreen(
            AppScreen.Quiz(
                ActiveQuizSession(
                    mode = QuizSessionMode.SENTENCE,
                    title = "Sentence Practice",
                    questions = questions
                )
            )
        )
    }

    fun startTonePractice() {
        val dataset = (_datasetState.value as? DatasetState.Ready)?.dataset ?: return
        if (wordsLearnedCount(dataset, _progress.value) < 4) return
        val pool = studiedWords(dataset, _progress.value)
        val items = QuizEngine.buildTonePractice(pool, count = 5)
        pushScreen(AppScreen.TonePractice(items))
    }

    // --- Recording Completion & SRS Reviews ---

    fun recordQuizCompletion(
        session: ActiveQuizSession,
        correctCount: Int,
        totalCount: Int
    ): Int {
        if (totalCount != session.questions.size || totalCount <= 0 || correctCount !in 0..totalCount) return 0
        _progress.value.history.firstOrNull { it.id == session.id }?.let { return it.xpEarned }
        val baseXp = if (session.mode == QuizSessionMode.LESSON) 10 else 5
        val bonusXp = correctCount * 3
        val xpEarned = baseXp + bonusXp
        val stars = when {
            correctCount >= totalCount -> 3
            correctCount >= (totalCount - 1).coerceAtLeast(1) -> 2
            else -> 1
        }
        val todayIso = StorageManager.todayIso()

        updateProgress { current ->
            val newDates = (current.studyDates + todayIso).distinct().sorted()
            val newStreak = StorageManager.computeStreak(newDates)
            val newCompleted = current.completedLessons.toMutableMap()
            val newStarted = current.startedLessonIds.toMutableSet()

            if (session.lessonId != null) newStarted.add(session.lessonId)
            if (session.lessonId != null && QuizScoring.passed(correctCount, totalCount)) {
                val prev = newCompleted[session.lessonId]
                newCompleted[session.lessonId] = LessonCompletion(
                    lessonId = session.lessonId,
                    stars = maxOf(prev?.stars ?: 0, stars),
                    bestScore = maxOf(prev?.bestScore ?: 0, correctCount),
                    completedAtIso = todayIso
                )
            }

            val entry = StudyHistoryEntry(
                id = session.id,
                dateIso = todayIso,
                title = session.title,
                mode = session.mode.label,
                scoreText = "$correctCount/$totalCount",
                xpEarned = xpEarned
            )

            current.copy(
                completedLessons = newCompleted,
                startedLessonIds = newStarted,
                totalXp = current.totalXp + xpEarned,
                streak = newStreak,
                studyDates = newDates,
                history = (listOf(entry) + current.history).take(MAX_HISTORY_ENTRIES)
            )
        }
        return xpEarned
    }

    fun recordTonePracticeCompletion(correctSyllables: Int, totalSyllables: Int): Int {
        val xpEarned = 5 + (correctSyllables * 2).coerceAtMost(20)
        val todayIso = StorageManager.todayIso()
        updateProgress { current ->
            val newDates = (current.studyDates + todayIso).distinct().sorted()
            val entry = StudyHistoryEntry(
                id = UUID.randomUUID().toString(),
                dateIso = todayIso,
                title = "Tone Practice",
                mode = "Tone Practice",
                scoreText = "$correctSyllables/$totalSyllables",
                xpEarned = xpEarned
            )
            current.copy(
                totalXp = current.totalXp + xpEarned,
                streak = StorageManager.computeStreak(newDates),
                studyDates = newDates,
                history = (listOf(entry) + current.history).take(MAX_HISTORY_ENTRIES)
            )
        }
        return xpEarned
    }

    fun recordSentenceUnscrambleCompletion(
        correctCount: Int,
        totalCount: Int,
        bestCombo: Int,
        title: String = "Sentence Unscramble"
    ): Int {
        val xpEarned = 6 + (correctCount * 3) + if (bestCombo >= 3) 4 else 0
        val todayIso = StorageManager.todayIso()
        updateProgress { current ->
            val newDates = (current.studyDates + todayIso).distinct().sorted()
            val entry = StudyHistoryEntry(
                id = UUID.randomUUID().toString(),
                dateIso = todayIso,
                title = title,
                mode = "Sentence Unscramble",
                scoreText = "$correctCount/$totalCount",
                xpEarned = xpEarned
            )
            current.copy(
                totalXp = current.totalXp + xpEarned,
                streak = StorageManager.computeStreak(newDates),
                studyDates = newDates,
                history = (listOf(entry) + current.history).take(MAX_HISTORY_ENTRIES)
            )
        }
        return xpEarned
    }

    fun recordSrsCardReview(wordId: Int, rating: SrsRating) {
        val todayIso = StorageManager.todayIso()
        updateProgress { current ->
            val updatedCard = SrsScheduler.review(current.srsMap[wordId], wordId, rating)
            val newDates = (current.studyDates + todayIso).distinct().sorted()
            current.copy(
                srsMap = current.srsMap + (wordId to updatedCard),
                studyDates = newDates,
                streak = StorageManager.computeStreak(newDates)
            )
        }
    }

    fun recordSrsSessionFinished(reviewedCount: Int): Int {
        if (reviewedCount <= 0) return 0
        val xpEarned = (reviewedCount * 2).coerceAtLeast(5)
        val todayIso = StorageManager.todayIso()
        updateProgress { current ->
            val newDates = (current.studyDates + todayIso).distinct().sorted()
            val entry = StudyHistoryEntry(
                id = UUID.randomUUID().toString(),
                dateIso = todayIso,
                title = "Spaced Repetition",
                mode = "SRS Review",
                scoreText = "$reviewedCount cards",
                xpEarned = xpEarned
            )
            current.copy(
                totalXp = current.totalXp + xpEarned,
                streak = StorageManager.computeStreak(newDates),
                studyDates = newDates,
                history = (listOf(entry) + current.history).take(MAX_HISTORY_ENTRIES)
            )
        }
        return xpEarned
    }

    // --- Profile Settings ---

    fun applyAuthenticatedProfile(uid: String, identity: UserProfileIdentity) {
        if (_accountUid.value != uid || uid.isBlank()) return
        updateProgress { current ->
            UserIdentity.mergeAuthenticatedProfile(current, identity)
        }
    }

    fun updateName(name: String) {
        val trimmed = name.trim().take(UserIdentity.MAX_DISPLAY_NAME_LENGTH)
        updateProgress { current ->
            if (trimmed.isEmpty()) {
                val googleFallback = listOf(current.firstName, current.lastName)
                    .map { it.trim() }
                    .filter { it.isNotBlank() }
                    .joinToString(" ")
                    .take(UserIdentity.MAX_DISPLAY_NAME_LENGTH)
                current.copy(name = googleFallback, hasCustomName = false)
            } else {
                current.copy(name = trimmed, hasCustomName = true)
            }
        }
    }

    fun updateDailyGoal(minutes: Int) {
        if (minutes in listOf(10, 20, 30)) {
            updateProgress { it.copy(dailyGoalMinutes = minutes) }
        }
    }

    fun updateReminderEnabled(enabled: Boolean) {
        updateProgress { it.copy(reminderEnabled = enabled) }
        val app = getApplication<Application>()
        if (enabled) {
            StudyReminderScheduler.scheduleDaily(app)
        } else {
            StudyReminderScheduler.cancel(app)
        }
    }

    fun updateDarkMode(enabled: Boolean) {
        themeManager.setDarkMode(enabled)
    }

    fun resetProgress(clearBookmarks: Boolean = false) {
        _completedGrammarIds.value = emptySet()
        grammarStore.saveCompletedIds(emptySet())

        _mistakeWordIds.value = emptySet()
        bookmarksStore.saveMistakeIds(emptySet())

        if (clearBookmarks) {
            _bookmarkedWordIds.value = emptySet()
            bookmarksStore.saveBookmarkedIds(emptySet())
        }

        _masteredWritingWordIds.value = emptySet()
        writingStore.saveMasteredWordIds(emptySet())

        _practicedHanziChars.value = emptySet()
        writingStore.savePracticedChars(emptySet())

        updateProgress { current ->
            UserProgress(
                name = current.name,
                hasCustomName = current.hasCustomName,
                firstName = current.firstName,
                lastName = current.lastName,
                email = current.email,
                photoUrl = current.photoUrl,
                dailyGoalMinutes = current.dailyGoalMinutes,
                reminderEnabled = current.reminderEnabled,
                darkMode = themeManager.isDarkMode.value,
                resetId = UUID.randomUUID().toString(),
                resetClearBookmarks = clearBookmarks
            )
        }
    }

    fun buildCloudSnapshot(uid: String): CloudProgressSnapshot {
        check(_accountUid.value == uid)
        return CloudProgressSnapshot.fromLocal(
            uid = uid,
            progress = _progress.value.copy(reminderEnabled = false),
            completedGrammarIds = _completedGrammarIds.value,
            bookmarkedWordIds = _bookmarkedWordIds.value,
            mistakeWordIds = _mistakeWordIds.value,
            masteredWritingWordIds = _masteredWritingWordIds.value,
            practicedHanziChars = _practicedHanziChars.value
        )
    }

    /** Only the active account's acknowledged/rebased working copy can be applied. */
    fun applyCloudSnapshot(snapshot: CloudProgressSnapshot) {
        if (snapshot.userId != _accountUid.value) return
        val dataset = (_datasetState.value as? DatasetState.Ready)?.dataset
        val ids = dataset?.wordById?.keys
        fun validWords(values: List<Int>) = values.filter { ids == null || it in ids }.toSet()
        _completedGrammarIds.value = snapshot.completedGrammarIds.toSet()
        grammarStore.saveCompletedIds(_completedGrammarIds.value)
        _bookmarkedWordIds.value = validWords(snapshot.bookmarkedWordIds)
        bookmarksStore.saveBookmarkedIds(_bookmarkedWordIds.value)
        _mistakeWordIds.value = validWords(snapshot.mistakeWordIds)
        bookmarksStore.saveMistakeIds(_mistakeWordIds.value)
        _masteredWritingWordIds.value = validWords(snapshot.masteredWritingWordIds)
        writingStore.saveMasteredWordIds(_masteredWritingWordIds.value)
        _practicedHanziChars.value = snapshot.practicedHanziChars.toSet()
        writingStore.savePracticedChars(_practicedHanziChars.value)

        val current = _progress.value
        val lessonIds = dataset?.lessonIndexById?.keys
        val mergedFirst = snapshot.firstName.trim().ifBlank { current.firstName.trim() }
        val mergedLast = snapshot.lastName.trim().ifBlank { current.lastName.trim() }
        val mergedEmail = snapshot.email.trim().ifBlank { current.email.trim() }
        val mergedPhoto = snapshot.photoUrl.trim().ifBlank { current.photoUrl.trim() }
        val safeSnapName = UserIdentity.sanitizeStoredDisplayName(snapshot.displayName, snapshot.hasCustomName)
        val currentSafeName = UserIdentity.sanitizeStoredDisplayName(current.name, current.hasCustomName)
        val resolvedHasCustom: Boolean
        val resolvedName: String
        when {
            snapshot.hasCustomName && safeSnapName.isNotBlank() -> {
                resolvedHasCustom = true
                resolvedName = safeSnapName
            }
            current.hasCustomName && currentSafeName.isNotBlank() -> {
                resolvedHasCustom = true
                resolvedName = currentSafeName
            }
            safeSnapName.isNotBlank() && !safeSnapName.equals(UserIdentity.NEUTRAL_FALLBACK_NAME, ignoreCase = true) -> {
                resolvedHasCustom = false
                resolvedName = safeSnapName
            }
            currentSafeName.isNotBlank() -> {
                resolvedHasCustom = current.hasCustomName
                resolvedName = currentSafeName
            }
            else -> {
                resolvedHasCustom = false
                resolvedName = safeSnapName
            }
        }

        val updated = current.copy(
            name = resolvedName,
            hasCustomName = resolvedHasCustom,
            firstName = mergedFirst,
            lastName = mergedLast,
            email = mergedEmail,
            photoUrl = mergedPhoto,
            dailyGoalMinutes = snapshot.dailyGoalMinutes,
            // Reminders are device-specific: do not enable a notification without local consent.
            completedLessons = snapshot.completedLessons.filterKeys { lessonIds == null || it in lessonIds },
            startedLessonIds = snapshot.startedLessonIds.filter { lessonIds == null || it in lessonIds }.toSet(),
            totalXp = snapshot.totalXp,
            studyDates = snapshot.studyDates,
            streak = StorageManager.computeStreak(snapshot.studyDates),
            srsMap = snapshot.srsMap.filterKeys { ids == null || it in ids },
            history = snapshot.history.take(MAX_HISTORY_ENTRIES),
            studySecondsByDate = snapshot.studySecondsByDate,
            resetId = snapshot.resetId,
            resetClearBookmarks = snapshot.resetClearBookmarks
        )
        _progress.value = updated
        storage.save(updated)
    }

    // --- TTS ---

    fun speakHanzi(hanzi: String, key: String = hanzi) {
        ttsManager.speakHanzi(hanzi, key)
    }

    fun toggleSlowSpeed() {
        ttsManager.toggleSlowSpeed()
    }

    fun dismissTtsWarning() {
        ttsManager.dismissWarning()
    }

    // --- Ask the Tutor (Firebase AI Logic) ---

    private fun cancelActiveTutorStream() {
        tutorJob?.cancel()
        tutorJob = null
        lastTutorSendMs = 0L
        val current = _tutorState.value
        val cleaned = if (current.isStreaming &&
            current.messages.lastOrNull()?.let { !it.isUser && it.text.isEmpty() } == true
        ) {
            current.messages.dropLast(1)
        } else {
            current.messages
        }
        _tutorState.value = current.copy(messages = cleaned, isStreaming = false)
    }

    fun openTutorChat(word: HskWord? = null) {
        if (word != null) {
            cancelActiveTutorStream()
        }
        val online = tutorRepo.isOnline()
        _tutorState.value = _tutorState.value.copy(
            isOnline = online,
            contextWord = word
        )
        pushScreen(AppScreen.TutorChat(word))
        if (word != null) {
            val prompt = tutorRepo.buildWordExplainPrompt(word)
            sendTutorMessage(
                displayText = "Explain ${word.hanzi} (${word.pinyin}) and give me 3 extra HSK 1 sentences.",
                modelPrompt = prompt
            )
        }
    }

    fun openTutorChatForGrammar(topic: GrammarTopic) {
        cancelActiveTutorStream()
        val online = tutorRepo.isOnline()
        _tutorState.value = _tutorState.value.copy(
            isOnline = online,
            contextWord = null
        )
        pushScreen(AppScreen.TutorChat(null))
        val displayText = "Give me 3 more easy HSK 1 examples for \"${topic.title}\" (${topic.keyWordHanzi})."
        val modelPrompt = "Teach an absolute beginner about HSK 1 grammar \"${topic.title}\" " +
            "(key pattern: ${topic.keyWordHanzi}, ${topic.keyWordPinyin}). " +
            "Give 3 very simple HSK 1 example sentences with hanzi, pinyin with tone marks, " +
            "and short English translations. Keep it short and friendly."
        sendTutorMessage(displayText = displayText, modelPrompt = modelPrompt)
    }

    fun refreshTutorConnectivity() {
        _tutorState.value = _tutorState.value.copy(isOnline = tutorRepo.isOnline())
    }

    fun sendTutorMessage(displayText: String, modelPrompt: String = displayText): Boolean {
        val safeDisplay = TutorAiRepository.sanitizeUserPrompt(displayText)
        val safePrompt = TutorAiRepository.sanitizeUserPrompt(modelPrompt)
        if (safeDisplay.isEmpty() || safePrompt.isEmpty() || _tutorState.value.isStreaming) return false

        val nowMs = SystemClock.elapsedRealtime()
        if (lastTutorSendMs > 0L && (nowMs - lastTutorSendMs) < AiModelConfig.REQUEST_COOLDOWN_MS) {
            return false
        }
        lastTutorSendMs = nowMs

        val online = tutorRepo.isOnline()
        _tutorState.value = _tutorState.value.copy(isOnline = online)

        val userMsg = TutorChatMessage(
            id = UUID.randomUUID().toString(),
            isUser = true,
            text = safeDisplay
        )

        if (!online) {
            val offlineReply = TutorChatMessage(
                id = UUID.randomUUID().toString(),
                isUser = false,
                text = "You're offline right now. Connect to the internet to chat with the AI Tutor — all lessons, flashcards, quizzes, and practice modes still work offline!",
                isError = true
            )
            _tutorState.value = _tutorState.value.copy(
                messages = (_tutorState.value.messages + userMsg + offlineReply).takeLast(100),
                isStreaming = false
            )
            return true
        }

        val priorHistory = _tutorState.value.messages.takeLast(98)
        val assistantMsgId = UUID.randomUUID().toString()
        val placeholderAssistant = TutorChatMessage(
            id = assistantMsgId,
            isUser = false,
            text = ""
        )

        _tutorState.value = _tutorState.value.copy(
            messages = priorHistory + userMsg + placeholderAssistant,
            isStreaming = true
        )

        tutorJob?.cancel()
        tutorJob = viewModelScope.launch {
            try {
                tutorRepo.streamTutorReply(priorHistory, safePrompt).collect { partial ->
                    _tutorState.value = _tutorState.value.copy(
                        messages = _tutorState.value.messages.map { msg ->
                            if (msg.id == assistantMsgId) msg.copy(text = partial) else msg
                        }
                    )
                }
                _tutorState.value = _tutorState.value.copy(isStreaming = false)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Tutor chat error", e)
                val friendlyError = TutorAiRepository.friendlyErrorMessage(e)
                _tutorState.value = _tutorState.value.copy(
                    messages = _tutorState.value.messages.map { msg ->
                        if (msg.id == assistantMsgId) {
                            msg.copy(text = friendlyError, isError = true)
                        } else msg
                    },
                    isStreaming = false,
                    isOnline = tutorRepo.isOnline()
                )
            }
        }
        return true
    }

    fun clearTutorChat() {
        tutorJob?.cancel()
        tutorJob = null
        lastTutorSendMs = 0L
        _tutorState.value = TutorChatUiState(
            messages = listOf(
                TutorChatMessage(
                    id = "welcome_${System.currentTimeMillis()}",
                    isUser = false,
                    text = "Nǐ hǎo (你好)! Ask me about any HSK 1 word, tone, or grammar point."
                )
            ),
            isOnline = tutorRepo.isOnline(),
            contextWord = _tutorState.value.contextWord
        )
    }

    private fun updateProgress(transform: (UserProgress) -> UserProgress) {
        val updated = transform(_progress.value)
        if (updated != _progress.value) {
            _progress.value = updated
            storage.save(updated)
            persistLocalChange()
        }
    }

    override fun onCleared() {
        super.onCleared()
        tutorJob?.cancel()
        ttsManager.shutdown()
        FeedbackHelper.release()
        themeManager.cleanup()
    }
}
