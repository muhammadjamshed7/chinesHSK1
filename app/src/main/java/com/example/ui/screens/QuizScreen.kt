package com.example.ui.screens

import androidx.compose.ui.res.stringResource
import com.example.R

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.ui.ActiveQuizSession
import com.example.ui.QuizSessionMode
import com.example.ui.components.JimiCard
import com.example.ui.components.JimiPrimaryButton
import com.example.ui.components.JimiSecondaryButton
import com.example.ui.components.PandaMascot
import com.example.ui.components.PandaMood
import com.example.ui.components.SlowSpeedChip
import com.example.ui.components.SpeakerButton
import com.example.ui.components.TtsWarningBanner
import com.example.ui.theme.JimiHanziStyles
import com.example.ui.theme.JimiTokens
import com.example.ui.theme.LocalJimiColors
import com.example.ui.theme.jimiBackgroundBrush
import com.example.util.FeedbackHelper
import com.example.util.QuizOption
import com.example.util.QuizQuestion
import com.example.util.QuizQuestionKind
import com.example.util.TtsUiState
import kotlin.math.roundToInt

@Composable
fun QuizScreen(
    session: ActiveQuizSession,
    ttsState: TtsUiState,
    onSpeakHanzi: (String, String) -> Unit,
    onToggleSlow: () -> Unit,
    onDismissTtsWarning: () -> Unit,
    onCompleteQuiz: (correctCount: Int, totalCount: Int) -> Int,
    onAnswerResult: (wordId: Int, isCorrect: Boolean) -> Unit = { _, _ -> },
    onRetry: () -> Unit,
    onDone: () -> Unit
) {
    BackHandler(onBack = onDone)

    val view = LocalView.current
    val questions = session.questions
    var currentIndex by rememberSaveable(session.id) { mutableIntStateOf(0) }
    var selectedOptionId by rememberSaveable(session.id, currentIndex) { mutableStateOf<String?>(null) }
    var correctCount by rememberSaveable(session.id) { mutableIntStateOf(0) }
    var finishedXp by rememberSaveable(session.id) { mutableStateOf<Int?>(null) }

    val shakeOffset = remember { Animatable(0f) }

    val currentQuestion = questions.getOrNull(currentIndex)
    val isAnswered = selectedOptionId != null
    val isCorrect = selectedOptionId == currentQuestion?.correctOptionId

    // Auto-speak listening questions when displayed
    LaunchedEffect(currentQuestion?.id, ttsState.isReady) {
        val q = currentQuestion ?: return@LaunchedEffect
        if (q.kind == QuizQuestionKind.LISTENING_WORD || q.kind == QuizQuestionKind.LISTENING_SENTENCE) {
            q.audioHanzi?.let { onSpeakHanzi(it, "quiz_auto_${q.id}") }
        }
    }

    // Soft shake animation on wrong answer
    LaunchedEffect(selectedOptionId) {
        if (selectedOptionId != null && !isCorrect) {
            for (delta in listOf(-14f, 14f, -10f, 10f, -4f, 0f)) {
                shakeOffset.animateTo(delta, animationSpec = tween(durationMillis = 42))
            }
        }
    }

    if (finishedXp != null) {
        QuizResultScreen(
            title = session.title,
            isLesson = session.mode == QuizSessionMode.LESSON,
            correctCount = correctCount,
            totalCount = questions.size,
            xpEarned = finishedXp ?: 0,
            onRetry = onRetry,
            onContinue = onDone
        )
        return
    }

    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = Modifier
            .fillMaxSize()
            .background(jimiBackgroundBrush())
            .safeDrawingPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = JimiTokens.MaxContentWidth)
                .padding(horizontal = JimiTokens.ScreenPadding, vertical = 8.dp)
        ) {
            // Top Bar
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                IconButton(
                    onClick = onDone,
                    modifier = Modifier.testTag("quiz_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Exit quiz"
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = session.title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Question ${currentIndex + 1} of ${questions.size}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                SlowSpeedChip(
                    isSlow = ttsState.isSlowSpeed,
                    onToggle = onToggleSlow
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            LinearProgressIndicator(
                progress = { (currentIndex + 1).toFloat() / questions.size.coerceAtLeast(1).toFloat() },
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(999.dp))
            )

            if (!ttsState.warningMessage.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                TtsWarningBanner(
                    message = ttsState.warningMessage,
                    onDismiss = onDismissTtsWarning
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (currentQuestion != null) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .offset { IntOffset(shakeOffset.value.roundToInt(), 0) }
                ) {
                    QuizPromptCard(
                        question = currentQuestion,
                        ttsState = ttsState,
                        onSpeak = { hanzi -> onSpeakHanzi(hanzi, "quiz_prompt_${currentQuestion.id}") }
                    )

                    currentQuestion.options.forEach { option ->
                        QuizOptionCard(
                            option = option,
                            isSelected = selectedOptionId == option.id,
                            isCorrectOption = option.id == currentQuestion.correctOptionId,
                            showResult = isAnswered,
                            onClick = {
                                if (selectedOptionId == null) {
                                    selectedOptionId = option.id
                                    val answeredCorrectly = option.id == currentQuestion.correctOptionId
                                    if (answeredCorrectly) {
                                        correctCount++
                                        FeedbackHelper.playCorrect(view)
                                    } else {
                                        FeedbackHelper.playWrong(view)
                                    }
                                    onAnswerResult(currentQuestion.targetWord.id, answeredCorrectly)
                                }
                            }
                        )
                    }

                    AnimatedVisibility(
                        visible = isAnswered,
                        enter = fadeIn(tween(180)) + slideInVertically(tween(220)) { it / 3 }
                    ) {
                        QuizFeedbackBanner(
                            isCorrect = isCorrect,
                            explanation = currentQuestion.explanation
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                }

                Spacer(modifier = Modifier.height(10.dp))

                JimiPrimaryButton(
                    text = if (currentIndex < questions.lastIndex) "Next Question" else "See Results",
                    enabled = isAnswered,
                    onClick = {
                        if (currentIndex < questions.lastIndex) {
                            FeedbackHelper.playTap(view)
                            currentIndex++
                            selectedOptionId = null
                        } else if (finishedXp == null) {
                            FeedbackHelper.playComplete(view)
                            finishedXp = onCompleteQuiz(correctCount, questions.size)
                        }
                    },
                    testTagName = "quiz_next_button",
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun QuizPromptCard(
    question: QuizQuestion,
    ttsState: TtsUiState,
    onSpeak: (String) -> Unit
) {
    JimiCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = 20.dp
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = question.promptLabel,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(14.dp))

            when (question.kind) {
                QuizQuestionKind.LISTENING_WORD, QuizQuestionKind.LISTENING_SENTENCE -> {
                    val audio = question.audioHanzi ?: question.targetWord.hanzi
                    SpeakerButton(
                        isPlaying = ttsState.activeKey == "quiz_auto_${question.id}" ||
                            ttsState.activeKey == "quiz_prompt_${question.id}",
                        onClick = { onSpeak(audio) },
                        contentDesc = "Play Mandarin audio",
                        large = true
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    if (!ttsState.isReady || !ttsState.hasChineseVoice ||
                        ttsState.failedKey in setOf("quiz_auto_${question.id}", "quiz_prompt_${question.id}")) {
                        Text(
                            text = audio,
                            style = if (question.kind == QuizQuestionKind.LISTENING_SENTENCE) {
                                JimiHanziStyles.sentence
                            } else {
                                JimiHanziStyles.quizPrompt
                            },
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.testTag("quiz_listening_fallback_hanzi")
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                text = stringResource(R.string.tts_listening_fallback_note),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                    } else {
                        Text(
                            text = question.promptMain,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (!question.promptSub.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = question.promptSub,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                QuizQuestionKind.HANZI_TO_MEANING -> {
                    Text(
                        text = question.promptMain,
                        style = JimiHanziStyles.quizPrompt,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center
                    )
                    if (question.audioHanzi != null) {
                        Spacer(modifier = Modifier.height(10.dp))
                        SpeakerButton(
                            isPlaying = ttsState.activeKey == "quiz_auto_${question.id}" ||
                                ttsState.activeKey == "quiz_prompt_${question.id}",
                            onClick = { onSpeak(question.audioHanzi) },
                            contentDesc = "Speak ${question.promptMain}"
                        )
                    }
                }

                QuizQuestionKind.MEANING_TO_HANZI -> {
                    Text(
                        text = question.promptMain,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center
                    )
                    if (!question.promptSub.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Text(
                                text = question.promptSub,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                QuizQuestionKind.FILL_IN_BLANK -> {
                    Text(
                        text = question.promptMain,
                        style = JimiHanziStyles.sentence,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center
                    )
                    if (!question.promptSub.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = question.promptSub,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                    if (question.audioHanzi != null) {
                        Spacer(modifier = Modifier.height(10.dp))
                        SpeakerButton(
                            isPlaying = ttsState.activeKey == "quiz_auto_${question.id}" ||
                                ttsState.activeKey == "quiz_prompt_${question.id}",
                            onClick = { onSpeak(question.audioHanzi) },
                            contentDesc = "Play full sentence"
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuizOptionCard(
    option: QuizOption,
    isSelected: Boolean,
    isCorrectOption: Boolean,
    showResult: Boolean,
    onClick: () -> Unit
) {
    val jimiColors = LocalJimiColors.current

    val bounceScale by animateFloatAsState(
        targetValue = if (showResult && isSelected && isCorrectOption) 1.02f else 1f,
        animationSpec = spring(dampingRatio = 0.45f, stiffness = 400f),
        label = "option_bounce"
    )

    val containerColor = when {
        showResult && isCorrectOption -> jimiColors.correctBg
        showResult && isSelected && !isCorrectOption -> jimiColors.wrongBg
        else -> MaterialTheme.colorScheme.surface
    }
    val borderColor = when {
        showResult && isCorrectOption -> jimiColors.correct
        showResult && isSelected && !isCorrectOption -> jimiColors.wrong
        else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)
    }

    Surface(
        onClick = onClick,
        enabled = !showResult,
        shape = RoundedCornerShape(18.dp),
        color = containerColor,
        border = BorderStroke(if (showResult && (isSelected || isCorrectOption)) 2.dp else 1.dp, borderColor),
        shadowElevation = if (showResult) 0.dp else 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 58.dp)
            .scale(bounceScale)
            .testTag("quiz_option_${option.id}")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = option.primaryText,
                    style = if (option.isHanzi) JimiHanziStyles.option else MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (!option.secondaryText.isNullOrBlank()) {
                    Text(
                        text = option.secondaryText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (showResult && isCorrectOption) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = "Correct",
                    tint = jimiColors.correct,
                    modifier = Modifier.size(24.dp)
                )
            } else if (showResult && isSelected) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "Incorrect",
                    tint = jimiColors.wrong,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}

@Composable
private fun QuizFeedbackBanner(
    isCorrect: Boolean,
    explanation: String
) {
    val jimiColors = LocalJimiColors.current
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = if (isCorrect) jimiColors.correctBg else jimiColors.wrongBg,
        border = BorderStroke(1.dp, if (isCorrect) jimiColors.correct else jimiColors.wrong),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(14.dp)
        ) {
            PandaMascot(
                mood = if (isCorrect) PandaMood.HAPPY else PandaMood.ENCOURAGING,
                size = 56.dp
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isCorrect) "Nice job! Correct!" else "Not quite — here's the answer:",
                    style = MaterialTheme.typography.titleSmall,
                    color = if (isCorrect) jimiColors.correct else jimiColors.wrong,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = explanation,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
fun QuizResultScreen(
    title: String,
    isLesson: Boolean,
    correctCount: Int,
    totalCount: Int,
    xpEarned: Int,
    onRetry: () -> Unit,
    onContinue: () -> Unit
) {
    val jimiColors = LocalJimiColors.current
    val stars = when {
        isLesson && !com.example.util.QuizScoring.passed(correctCount, totalCount) -> 0
        correctCount >= totalCount -> 3
        correctCount >= (totalCount - 1).coerceAtLeast(1) -> 2
        else -> 1
    }

    var startXpAnim by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { startXpAnim = true }
    val animatedXp by animateIntAsState(
        targetValue = if (startXpAnim) xpEarned else 0,
        animationSpec = tween(durationMillis = 700),
        label = "xp_count_up"
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(jimiBackgroundBrush())
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(JimiTokens.ScreenPadding)
    ) {
        JimiCard(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp)
                .testTag("quiz_result_card"),
            contentPadding = 24.dp
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                PandaMascot(mood = PandaMood.HAPPY, size = 144.dp)

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = if (isLesson && !com.example.util.QuizScoring.passed(correctCount, totalCount)) "Keep Practicing!" else if (isLesson) "Lesson Complete!" else "Practice Complete!",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (isLesson && !com.example.util.QuizScoring.passed(correctCount, totalCount)) "Score at least 60% to unlock the next lesson." else title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                if (isLesson) {
                    Spacer(modifier = Modifier.height(16.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        for (idx in 1..3) {
                            val earned = idx <= stars
                            Icon(
                                imageVector = if (earned) Icons.Filled.Star else Icons.Outlined.StarBorder,
                                contentDescription = null,
                                tint = if (earned) jimiColors.starGold else MaterialTheme.colorScheme.outline,
                                modifier = Modifier.size(38.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(14.dp)
                        ) {
                            Text(
                                text = "SCORE",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "$correctCount / $totalCount",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(14.dp)
                        ) {
                            Text(
                                text = "XP EARNED",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Filled.Bolt,
                                    contentDescription = null,
                                    tint = jimiColors.starGold,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "+$animatedXp XP",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                JimiPrimaryButton(
                    text = if (isLesson) "Continue" else "Back to Practice",
                    onClick = onContinue,
                    testTagName = "quiz_result_continue_button",
                    modifier = Modifier.fillMaxWidth()
                )

                if (correctCount < totalCount) {
                    Spacer(modifier = Modifier.height(10.dp))
                    JimiSecondaryButton(
                        text = "Try Again",
                        onClick = onRetry,
                        icon = Icons.Filled.Refresh,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}
