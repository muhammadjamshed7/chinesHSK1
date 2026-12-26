package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.HskLesson
import com.example.data.HskWord
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.JimiCard
import com.example.ui.components.JimiPrimaryButton
import com.example.ui.components.JimiSecondaryButton
import com.example.ui.components.SlowSpeedChip
import com.example.ui.components.SpeakerButton
import com.example.ui.components.TtsWarningBanner
import com.example.ui.components.WordBeginnerGuideSection
import com.example.ui.theme.JimiHanziStyles
import com.example.ui.theme.JimiTokens
import com.example.ui.theme.jimiBackgroundBrush
import com.example.util.FeedbackHelper
import com.example.util.TtsUiState

@Composable
fun FlashcardsScreen(
    lesson: HskLesson,
    words: List<HskWord>,
    ttsState: TtsUiState,
    onSpeakHanzi: (String, String) -> Unit,
    onToggleSlow: () -> Unit,
    onDismissTtsWarning: () -> Unit,
    bookmarkedWordIds: Set<Int> = emptySet(),
    onToggleBookmark: (Int) -> Unit = {},
    onAskTutor: (HskWord) -> Unit,
    onOpenGrammarTopic: (String) -> Unit,
    onStartQuiz: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val view = LocalView.current
    var currentIndex by remember(lesson.id) { mutableIntStateOf(0) }
    var isFlipped by remember(lesson.id, currentIndex) { mutableStateOf(false) }
    var dragAccum by remember { mutableFloatStateOf(0f) }

    val safeIndex = currentIndex.coerceIn(0, (words.size - 1).coerceAtLeast(0))
    val currentWord = words.getOrNull(safeIndex)

    val rotation by animateFloatAsState(
        targetValue = if (isFlipped) 180f else 0f,
        animationSpec = tween(durationMillis = 280),
        label = "flashcard_flip"
    )
    val density = LocalDensity.current.density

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
            // Top Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("flashcards_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back to lessons"
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = lesson.title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (words.isNotEmpty()) {
                        Text(
                            text = "Card ${safeIndex + 1} of ${words.size}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (currentWord != null) {
                    val isBookmarked = currentWord.id in bookmarkedWordIds
                    IconButton(
                        onClick = {
                            FeedbackHelper.playTap(view)
                            onToggleBookmark(currentWord.id)
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("flashcard_bookmark_button")
                    ) {
                        Icon(
                            imageVector = if (isBookmarked) Icons.Filled.Star else Icons.Outlined.StarBorder,
                            contentDescription = if (isBookmarked) "Remove bookmark" else "Bookmark word",
                            tint = if (isBookmarked) {
                                MaterialTheme.colorScheme.tertiary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
                SlowSpeedChip(
                    isSlow = ttsState.isSlowSpeed,
                    onToggle = onToggleSlow
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            if (words.isNotEmpty()) {
                LinearProgressIndicator(
                    progress = { (safeIndex + 1).toFloat() / words.size.toFloat() },
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(999.dp))
                )
            }

            if (!ttsState.warningMessage.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                TtsWarningBanner(
                    message = ttsState.warningMessage,
                    onDismiss = onDismissTtsWarning
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (currentWord == null) {
                EmptyStateCard(
                    title = "No words in this lesson",
                    subtitle = "Head straight to the quiz or go back to the path.",
                    actionLabel = "Start Quiz",
                    onAction = onStartQuiz
                )
                return@Column
            }

            // Flipping & Swipeable Flashcard
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .pointerInput(safeIndex, words.size) {
                        detectHorizontalDragGestures(
                            onDragStart = { dragAccum = 0f },
                            onDragCancel = { dragAccum = 0f },
                            onDragEnd = {
                                if (dragAccum < -90f && safeIndex < words.lastIndex) {
                                    currentIndex = safeIndex + 1
                                    isFlipped = false
                                } else if (dragAccum > 90f && safeIndex > 0) {
                                    currentIndex = safeIndex - 1
                                    isFlipped = false
                                }
                                dragAccum = 0f
                            },
                            onHorizontalDrag = { _, dragAmount ->
                                dragAccum += dragAmount
                            }
                        )
                    }
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            rotationY = rotation
                            cameraDistance = 12f * density
                        }
                        .clip(RoundedCornerShape(JimiTokens.CardRadius))
                        .clickable { isFlipped = !isFlipped }
                        .testTag("flashcard_surface")
                ) {
                    if (rotation <= 90f) {
                        FlashcardFront(
                            word = currentWord,
                            ttsState = ttsState,
                            onSpeak = { onSpeakHanzi(currentWord.hanzi, "word_${currentWord.id}") }
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer { rotationY = 180f }
                        ) {
                            FlashcardBack(
                                word = currentWord,
                                ttsState = ttsState,
                                onSpeakHanzi = onSpeakHanzi,
                                onOpenGrammarTopic = onOpenGrammarTopic,
                                onAskTutor = { onAskTutor(currentWord) }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Ask Tutor quick pill always reachable on every flashcard
            JimiSecondaryButton(
                text = "Ask Tutor about ${currentWord.hanzi}",
                onClick = { onAskTutor(currentWord) },
                icon = Icons.Filled.AutoAwesome,
                testTagName = "flashcard_ask_tutor_button",
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Previous / Next or Start Quiz controls
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
            ) {
                JimiSecondaryButton(
                    text = "Previous",
                    onClick = {
                        if (safeIndex > 0) {
                            currentIndex = safeIndex - 1
                            isFlipped = false
                        }
                    },
                    enabled = safeIndex > 0,
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    testTagName = "flashcard_prev_button",
                    modifier = Modifier.weight(1f)
                )

                if (safeIndex < words.lastIndex) {
                    JimiPrimaryButton(
                        text = "Next",
                        onClick = {
                            currentIndex = safeIndex + 1
                            isFlipped = false
                        },
                        icon = Icons.AutoMirrored.Filled.ArrowForward,
                        testTagName = "flashcard_next_button",
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    JimiPrimaryButton(
                        text = "Start Quiz",
                        onClick = onStartQuiz,
                        icon = Icons.Filled.Quiz,
                        testTagName = "flashcard_start_quiz_button",
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun FlashcardFront(
    word: HskWord,
    ttsState: TtsUiState,
    onSpeak: () -> Unit
) {
    val hanziStyle = if (word.hanzi.length <= 2) {
        JimiHanziStyles.flashcardLarge
    } else {
        JimiHanziStyles.flashcardMedium
    }
    JimiCard(
        modifier = Modifier.fillMaxSize(),
        contentPadding = 24.dp
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxSize()
        ) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Text(
                    text = "HANZI",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = word.hanzi,
                style = hanziStyle,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(24.dp))

            SpeakerButton(
                isPlaying = ttsState.activeKey == "word_${word.id}",
                onClick = onSpeak,
                contentDesc = "Speak ${word.hanzi}",
                large = true
            )

            Spacer(modifier = Modifier.height(32.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.TouchApp,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Tap card to reveal pinyin & sentences • Swipe to switch",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun FlashcardBack(
    word: HskWord,
    ttsState: TtsUiState,
    onSpeakHanzi: (String, String) -> Unit,
    onOpenGrammarTopic: (String) -> Unit,
    onAskTutor: () -> Unit
) {
    JimiCard(
        modifier = Modifier.fillMaxSize(),
        contentPadding = 20.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = word.hanzi,
                        style = MaterialTheme.typography.displayMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = word.pinyin,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                SpeakerButton(
                    isPlaying = ttsState.activeKey == "word_back_${word.id}",
                    onClick = { onSpeakHanzi(word.hanzi, "word_back_${word.id}") },
                    contentDesc = "Speak ${word.hanzi}"
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = word.partOfSpeech,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = word.english,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(modifier = Modifier.height(14.dp))

            WordBeginnerGuideSection(
                word = word,
                onOpenGrammarTopic = onOpenGrammarTopic,
                tipTestTag = "flashcard_tip_box"
            )

            Spacer(modifier = Modifier.height(16.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = "Example Sentences",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )

            Spacer(modifier = Modifier.height(10.dp))

            word.sentences.forEachIndexed { idx, sentence ->
                val speakKey = "sent_${word.id}_$idx"
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(12.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = sentence.hanzi,
                                style = JimiHanziStyles.sentence,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = sentence.pinyin,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = sentence.english,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        SpeakerButton(
                            isPlaying = ttsState.activeKey == speakKey,
                            onClick = { onSpeakHanzi(sentence.hanzi, speakKey) },
                            contentDesc = "Speak sentence ${idx + 1}"
                        )
                    }
                }
            }
        }
    }
}
