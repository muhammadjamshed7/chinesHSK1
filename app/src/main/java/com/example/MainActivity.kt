package com.example

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.FirestoreProgressRepository
import com.example.data.GrammarGuide
import com.example.ui.AppScreen
import com.example.ui.CloudSyncUiState
import com.example.ui.CloudSyncViewModel
import com.example.ui.DatasetState
import com.example.ui.JimiViewModel
import com.example.ui.QuizSessionMode
import com.example.ui.SyncStatus
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.JimiTab
import com.example.ui.components.JimiTabBar
import com.example.ui.components.SupportBottomSheet
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.FlashcardsScreen
import com.example.ui.screens.GrammarGuideScreen
import com.example.ui.screens.HanziWritingScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.PinyinChartScreen
import com.example.ui.screens.PracticeScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.ProgressScreen
import com.example.ui.screens.QuizScreen
import com.example.ui.screens.SentenceBuilderScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.SrsReviewScreen
import com.example.ui.screens.TonePracticeScreen
import com.example.ui.screens.TutorChatScreen
import com.example.ui.screens.VocabularyOverviewScreen
import com.example.ui.theme.JimiTheme
import com.example.ui.theme.jimiBackgroundBrush
import com.example.util.configureAppCheck
import com.example.util.signOutFromFirebase
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent before UI, ViewModels, or Firebase ops
        configureAppCheck(this, intent)

        // STEP 2: Enable Edge-to-Edge display
        enableEdgeToEdge()

        // STEP 3: Render Jimi Compose UI
        setContent {
            val viewModel: JimiViewModel = viewModel()
            val isDarkMode by viewModel.isDarkMode.collectAsStateWithLifecycle()

            LaunchedEffect(isDarkMode) {
                val barStyle = if (isDarkMode) {
                    SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                } else {
                    SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = barStyle, navigationBarStyle = barStyle)
            }

            JimiTheme(darkTheme = isDarkMode) {
                JimiAppRoot(viewModel = viewModel)
            }
        }
    }
}

@Composable
private fun JimiAppRoot(viewModel: JimiViewModel) {
    val showSplash by viewModel.showSplash.collectAsStateWithLifecycle()
    val datasetState by viewModel.datasetState.collectAsStateWithLifecycle()
    val progress by viewModel.progress.collectAsStateWithLifecycle()
    val completedGrammarIds by viewModel.completedGrammarIds.collectAsStateWithLifecycle()
    val bookmarkedWordIds by viewModel.bookmarkedWordIds.collectAsStateWithLifecycle()
    val mistakeWordIds by viewModel.mistakeWordIds.collectAsStateWithLifecycle()
    val masteredWritingWordIds by viewModel.masteredWritingWordIds.collectAsStateWithLifecycle()
    val practicedHanziChars by viewModel.practicedHanziChars.collectAsStateWithLifecycle()
    val strokeDataMap by viewModel.strokeDataMap.collectAsStateWithLifecycle()
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val currentScreen by viewModel.currentScreen.collectAsStateWithLifecycle()
    val ttsState by viewModel.ttsState.collectAsStateWithLifecycle()
    val tutorState by viewModel.tutorState.collectAsStateWithLifecycle()
    val isDarkMode by viewModel.isDarkMode.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    var savedTabName by rememberSaveable { mutableStateOf(selectedTab.name) }
    LaunchedEffect(Unit) {
        val restored = JimiTab.entries.firstOrNull { it.name == savedTabName }
        if (restored != null && restored != selectedTab) {
            viewModel.selectTab(restored)
        }
    }
    LaunchedEffect(selectedTab) {
        savedTabName = selectedTab.name
    }

    if (showSplash) {
        SplashScreen(onSplashFinished = viewModel::finishSplash)
        return
    }

    var currentUser by remember {
        mutableStateOf<FirebaseUser?>(
            runCatching { Firebase.auth.currentUser }.getOrNull()
        )
    }
    DisposableEffect(Unit) {
        val auth = runCatching { Firebase.auth }.getOrNull()
        if (auth == null) {
            onDispose {}
        } else {
            val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
                currentUser = firebaseAuth.currentUser
            }
            auth.addAuthStateListener(listener)
            onDispose { auth.removeAuthStateListener(listener) }
        }
    }

    val signedInUser = currentUser
    if (signedInUser == null) {
        AuthScreen(
            onAuthSuccess = {
                currentUser = runCatching { Firebase.auth.currentUser }.getOrNull()
            }
        )
        return
    }

    val uid = signedInUser.uid
    val appContext = LocalContext.current.applicationContext
    val credentialManager = remember(appContext) { CredentialManager.create(appContext) }

    key(uid) {
        val syncViewModel: CloudSyncViewModel = viewModel(
            key = uid,
            factory = viewModelFactory {
                initializer {
                    CloudSyncViewModel(
                        userId = uid,
                        repository = FirestoreProgressRepository(appContext)
                    )
                }
            }
        )
        val cloudState by syncViewModel.cloudState.collectAsStateWithLifecycle()
        val syncStatus by syncViewModel.syncStatus.collectAsStateWithLifecycle()
        val syncMessage by syncViewModel.syncMessage.collectAsStateWithLifecycle()

        LaunchedEffect(cloudState) {
            when (val state = cloudState) {
                is CloudSyncUiState.Success -> {
                    val snapshot = state.snapshot
                    if (snapshot == null) {
                        syncViewModel.uploadProgress(viewModel.buildCloudSnapshot(uid), silent = true)
                    } else if (syncViewModel.shouldApplyCloudSnapshot(snapshot)) {
                        viewModel.applyCloudSnapshot(snapshot)
                    }
                }
                else -> Unit
            }
        }

        when (val ds = datasetState) {
        is DatasetState.Loading -> {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .background(jimiBackgroundBrush())
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Loading HSK 1 lessons...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        is DatasetState.Error -> {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .background(jimiBackgroundBrush())
                    .padding(24.dp)
            ) {
                EmptyStateCard(
                    title = "Couldn't load lessons",
                    subtitle = ds.message,
                    actionLabel = "Retry",
                    onAction = viewModel::loadData
                )
            }
        }

        is DatasetState.Ready -> {
            val dataset = ds.dataset

            when (val screen = currentScreen) {
                is AppScreen.Flashcards -> {
                    FlashcardsScreen(
                        lesson = screen.lesson,
                        words = dataset.wordsForLesson(screen.lesson),
                        ttsState = ttsState,
                        onSpeakHanzi = viewModel::speakHanzi,
                        onToggleSlow = viewModel::toggleSlowSpeed,
                        onDismissTtsWarning = viewModel::dismissTtsWarning,
                        bookmarkedWordIds = bookmarkedWordIds,
                        onToggleBookmark = viewModel::toggleBookmark,
                        onAskTutor = { word -> viewModel.openTutorChat(word) },
                        onOpenGrammarTopic = { topicId -> viewModel.openGrammarGuide(topicId) },
                        onStartQuiz = { viewModel.startLessonQuiz(screen.lesson) },
                        onBack = viewModel::navigateBack
                    )
                }

                is AppScreen.Quiz -> {
                    QuizScreen(
                        session = screen.session,
                        ttsState = ttsState,
                        onSpeakHanzi = viewModel::speakHanzi,
                        onToggleSlow = viewModel::toggleSlowSpeed,
                        onDismissTtsWarning = viewModel::dismissTtsWarning,
                        onCompleteQuiz = { correct, total ->
                            viewModel.recordQuizCompletion(screen.session, correct, total)
                        },
                        onAnswerResult = { wordId, isCorrect ->
                            if (isCorrect) {
                                viewModel.clearMistakeWord(wordId)
                            } else {
                                viewModel.recordMistakeWord(wordId)
                            }
                        },
                        onRetry = {
                            when (screen.session.mode) {
                                QuizSessionMode.LESSON -> {
                                    val lesson = dataset.lessons.firstOrNull { it.id == screen.session.lessonId }
                                    if (lesson != null) {
                                        viewModel.navigateBack()
                                        viewModel.startLessonQuiz(lesson)
                                    }
                                }
                                QuizSessionMode.LISTENING -> {
                                    viewModel.navigateBack()
                                    viewModel.startListeningPractice()
                                }
                                QuizSessionMode.HANZI_MEANING -> {
                                    viewModel.navigateBack()
                                    viewModel.startHanziMeaningPractice()
                                }
                                QuizSessionMode.SENTENCE -> {
                                    viewModel.navigateBack()
                                    viewModel.startSentencePractice()
                                }
                                QuizSessionMode.MISTAKES -> {
                                    viewModel.navigateBack()
                                    viewModel.startMistakesReview()
                                }
                            }
                        },
                        onDone = viewModel::navigateBack
                    )
                }

                is AppScreen.SrsReview -> {
                    val studiedWords = viewModel.studiedWords(dataset, progress)
                    SrsReviewScreen(
                        initialQueue = screen.queue,
                        hasStudiedAnyLesson = studiedWords.isNotEmpty(),
                        srsMap = progress.srsMap,
                        ttsState = ttsState,
                        onSpeakHanzi = viewModel::speakHanzi,
                        onToggleSlow = viewModel::toggleSlowSpeed,
                        onDismissTtsWarning = viewModel::dismissTtsWarning,
                        onRateCard = viewModel::recordSrsCardReview,
                        onFinishSession = viewModel::recordSrsSessionFinished,
                        onAskTutor = { word -> viewModel.openTutorChat(word) },
                        onOpenGrammarTopic = { topicId -> viewModel.openGrammarGuide(topicId) },
                        onGoToHome = {
                            viewModel.navigateToMain()
                            viewModel.selectTab(JimiTab.HOME)
                        },
                        onBack = viewModel::navigateBack
                    )
                }

                is AppScreen.TonePractice -> {
                    TonePracticeScreen(
                        items = screen.items,
                        ttsState = ttsState,
                        onSpeakHanzi = viewModel::speakHanzi,
                        onToggleSlow = viewModel::toggleSlowSpeed,
                        onDismissTtsWarning = viewModel::dismissTtsWarning,
                        onComplete = viewModel::recordTonePracticeCompletion,
                        onRetry = {
                            viewModel.navigateBack()
                            viewModel.startTonePractice()
                        },
                        onDone = viewModel::navigateBack
                    )
                }

                is AppScreen.TutorChat -> {
                    TutorChatScreen(
                        state = tutorState,
                        onSendMessage = { text -> viewModel.sendTutorMessage(text) },
                        onRefreshConnectivity = viewModel::refreshTutorConnectivity,
                        onClearChat = viewModel::clearTutorChat,
                        onBack = viewModel::navigateBack
                    )
                }

                is AppScreen.VocabularyOverview -> {
                    val learnedIds = remember(dataset, progress.completedLessons) {
                        viewModel.learnedWordIds(dataset, progress)
                    }
                    VocabularyOverviewScreen(
                        words = dataset.words,
                        learnedWordIds = learnedIds,
                        bookmarkedWordIds = bookmarkedWordIds,
                        onToggleBookmark = viewModel::toggleBookmark,
                        ttsState = ttsState,
                        onSpeakHanzi = viewModel::speakHanzi,
                        onToggleSlow = viewModel::toggleSlowSpeed,
                        onDismissTtsWarning = viewModel::dismissTtsWarning,
                        onAskTutor = { word -> viewModel.openTutorChat(word) },
                        onOpenGrammarTopic = { topicId -> viewModel.openGrammarGuide(topicId) },
                        onBack = viewModel::navigateBack
                    )
                }

                is AppScreen.GrammarGuide -> {
                    GrammarGuideScreen(
                        initialTopicId = screen.initialTopicId,
                        completedTopicIds = completedGrammarIds,
                        ttsState = ttsState,
                        onBack = viewModel::navigateBack,
                        onSpeakHanzi = viewModel::speakHanzi,
                        onToggleSlowSpeed = viewModel::toggleSlowSpeed,
                        onDismissTtsWarning = viewModel::dismissTtsWarning,
                        onToggleTopicCompleted = viewModel::toggleGrammarTopicCompleted,
                        onPracticeSentenceOrder = { topic ->
                            viewModel.openSentenceBuilder(topic.id, "${topic.title} Drill")
                        },
                        onAskTutorForGrammar = viewModel::openTutorChatForGrammar
                    )
                }

                is AppScreen.SentenceBuilder -> {
                    SentenceBuilderScreen(
                        topicId = screen.topicId,
                        title = screen.title,
                        ttsState = ttsState,
                        onSpeakHanzi = viewModel::speakHanzi,
                        onToggleSlow = viewModel::toggleSlowSpeed,
                        onDismissTtsWarning = viewModel::dismissTtsWarning,
                        onCompleteRound = { correct, total, bestCombo ->
                            viewModel.recordSentenceUnscrambleCompletion(
                                correctCount = correct,
                                totalCount = total,
                                bestCombo = bestCombo,
                                title = screen.title
                            )
                        },
                        onBack = viewModel::navigateBack
                    )
                }

                is AppScreen.PinyinChart -> {
                    PinyinChartScreen(
                        ttsState = ttsState,
                        onSpeakHanzi = viewModel::speakHanzi,
                        onToggleSlow = viewModel::toggleSlowSpeed,
                        onDismissTtsWarning = viewModel::dismissTtsWarning,
                        onBack = viewModel::navigateBack
                    )
                }

                is AppScreen.HanziWriting -> {
                    val currentLesson = remember(dataset, progress.completedLessons) {
                        dataset.lessons.firstOrNull { !progress.completedLessons.containsKey(it.id) }
                            ?: dataset.lessons.last()
                    }
                    HanziWritingScreen(
                        allWords = dataset.words,
                        currentLessonTitle = currentLesson.title,
                        currentLessonWords = dataset.wordsForLesson(currentLesson),
                        bookmarkedWordIds = bookmarkedWordIds,
                        masteredWordIds = masteredWritingWordIds,
                        practicedChars = practicedHanziChars,
                        strokeDataMap = strokeDataMap,
                        ttsState = ttsState,
                        onSpeakHanzi = viewModel::speakHanzi,
                        onToggleSlow = viewModel::toggleSlowSpeed,
                        onDismissTtsWarning = viewModel::dismissTtsWarning,
                        onMarkCharPracticed = viewModel::markHanziCharPracticed,
                        onMarkWordMastered = viewModel::markWritingWordMastered,
                        onBack = viewModel::navigateBack
                    )
                }

                is AppScreen.Main -> {
                    var showSupportSheet by remember { mutableStateOf(false) }

                    val studiedWords = remember(dataset, progress.startedLessonIds, progress.completedLessons) {
                        viewModel.studiedWords(dataset, progress)
                    }
                    val dueSrsCount = remember(dataset, progress.startedLessonIds, progress.completedLessons, progress.srsMap) {
                        viewModel.dueSrsWords(dataset, progress).size
                    }
                    val wordsLearned = remember(dataset, progress.completedLessons) {
                        viewModel.wordsLearnedCount(dataset, progress)
                    }

                    if (showSupportSheet) {
                        SupportBottomSheet(onDismiss = { showSupportSheet = false })
                    }

                    Scaffold(
                        containerColor = androidx.compose.ui.graphics.Color.Transparent,
                        contentWindowInsets = WindowInsets.safeDrawing,
                        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                        bottomBar = {
                            JimiTabBar(
                                selectedTab = selectedTab,
                                onSelectTab = viewModel::selectTab
                            )
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .background(jimiBackgroundBrush())
                    ) { innerPadding ->
                        AnimatedContent(
                            targetState = selectedTab,
                            transitionSpec = {
                                fadeIn(tween(180)) togetherWith fadeOut(tween(140))
                            },
                            label = "tab_content",
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) { tab ->
                            when (tab) {
                                JimiTab.HOME -> HomeScreen(
                                    dataset = dataset,
                                    progress = progress,
                                    isLessonUnlocked = { idx ->
                                        viewModel.isLessonUnlocked(idx, dataset, progress)
                                    },
                                    onLessonClick = viewModel::openLesson,
                                    onLockedLessonClick = {
                                        coroutineScope.launch {
                                            snackbarHostState.currentSnackbarData?.dismiss()
                                            snackbarHostState.showSnackbar(
                                                "Complete the previous lesson to unlock this one!"
                                            )
                                        }
                                    },
                                    completedGrammarCount = completedGrammarIds.count { id ->
                                        GrammarGuide.topics.any { it.id == id }
                                    },
                                    totalGrammarCount = GrammarGuide.topics.size,
                                    onOpenGrammarGuide = { viewModel.openGrammarGuide(null) },
                                    masteredWritingCount = masteredWritingWordIds.count { dataset.wordById.containsKey(it) },
                                    totalWordsCount = dataset.words.size,
                                    onOpenHanziWriting = viewModel::openHanziWriting,
                                    onOpenSupport = { showSupportSheet = true }
                                )

                                JimiTab.PRACTICE -> PracticeScreen(
                                    dueSrsCount = dueSrsCount,
                                    studiedWordsCount = studiedWords.size,
                                    wordsLearnedCount = wordsLearned,
                                    totalWordsCount = dataset.words.size,
                                    completedGrammarCount = completedGrammarIds.count { id ->
                                        GrammarGuide.topics.any { it.id == id }
                                    },
                                    totalGrammarCount = GrammarGuide.topics.size,
                                    mistakeCount = mistakeWordIds.count { dataset.wordById.containsKey(it) },
                                    ttsState = ttsState,
                                    onToggleSlow = viewModel::toggleSlowSpeed,
                                    onDismissTtsWarning = viewModel::dismissTtsWarning,
                                    onStartSrs = viewModel::startSrsReview,
                                    onStartListening = viewModel::startListeningPractice,
                                    onStartHanziMeaning = viewModel::startHanziMeaningPractice,
                                    onStartTonePractice = viewModel::startTonePractice,
                                    onStartSentencePractice = viewModel::startSentencePractice,
                                    onStartMistakesReview = viewModel::startMistakesReview,
                                    onOpenSentenceBuilder = { viewModel.openSentenceBuilder() },
                                    onOpenPinyinChart = viewModel::openPinyinChart,
                                    onOpenGrammarGuide = { viewModel.openGrammarGuide(null) },
                                    onOpenVocabularyOverview = viewModel::openVocabularyOverview,
                                    onOpenTutor = { viewModel.openTutorChat(null) },
                                    onOpenSupport = { showSupportSheet = true }
                                )

                                JimiTab.PROGRESS -> ProgressScreen(
                                    progress = progress,
                                    wordsLearned = wordsLearned,
                                    totalWords = dataset.words.size,
                                    totalLessons = dataset.lessons.size,
                                    onOpenVocabularyOverview = viewModel::openVocabularyOverview,
                                    onOpenSupport = { showSupportSheet = true }
                                )

                                JimiTab.PROFILE -> ProfileScreen(
                                    progress = progress.copy(darkMode = isDarkMode),
                                    onUpdateName = viewModel::updateName,
                                    onUpdateDailyGoal = viewModel::updateDailyGoal,
                                    onUpdateReminder = viewModel::updateReminderEnabled,
                                    onUpdateDarkMode = viewModel::updateDarkMode,
                                    onResetProgress = { clearBookmarks ->
                                        viewModel.resetProgress(clearBookmarks)
                                        syncViewModel.deleteCloudProgress()
                                    },
                                    onOpenSupport = { showSupportSheet = true },
                                    accountEmail = signedInUser.email ?: signedInUser.displayName,
                                    syncStatusText = when (val cs = cloudState) {
                                        is CloudSyncUiState.Error -> cs.message
                                        else -> syncMessage
                                    },
                                    isSyncing = syncStatus == SyncStatus.SYNCING,
                                    onSyncNow = {
                                        syncViewModel.uploadProgress(viewModel.buildCloudSnapshot(uid))
                                    },
                                    onSignOut = {
                                        signOutFromFirebase(
                                            credentialManager = credentialManager,
                                            scope = coroutineScope,
                                            onBeforeSignOut = { syncViewModel.prepareForSignOut() }
                                        )
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
}
