package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.HskWord
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.JimiCard
import com.example.ui.components.JimiPrimaryButton
import com.example.ui.components.JimiSecondaryButton
import com.example.ui.components.PandaMascot
import com.example.ui.components.PandaMood
import com.example.ui.components.SlowSpeedChip
import com.example.ui.components.SpeakerButton
import com.example.ui.components.TtsWarningBanner
import com.example.ui.components.WordBeginnerGuideSection
import com.example.ui.theme.JimiHanziStyles
import com.example.ui.theme.JimiTokens
import com.example.ui.theme.LocalJimiColors
import com.example.ui.theme.jimiBackgroundBrush
import com.example.util.SrsCardState
import com.example.util.SrsRating
import com.example.util.SrsScheduler
import com.example.util.TtsUiState

@Composable
fun SrsReviewScreen(
    initialQueue: List<HskWord>,
    hasStudiedAnyLesson: Boolean,
    srsMap: Map<Int, SrsCardState>,
    ttsState: TtsUiState,
    onSpeakHanzi: (String, String) -> Unit,
    onToggleSlow: () -> Unit,
    onDismissTtsWarning: () -> Unit,
    onRateCard: (Int, SrsRating) -> Unit,
    onFinishSession: (Int) -> Int,
    onAskTutor: (HskWord) -> Unit,
    onOpenGrammarTopic: (String) -> Unit,
    onGoToHome: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val queue = remember(initialQueue) { mutableStateListOf(*initialQueue.toTypedArray()) }
    var reviewedCount by remember(initialQueue) { mutableIntStateOf(0) }
    var revealed by remember(initialQueue) { mutableStateOf(false) }
    var sessionXp by remember(initialQueue) { mutableStateOf<Int?>(null) }

    val totalPlanned = (initialQueue.size).coerceAtLeast(1)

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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("srs_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back to practice"
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Spaced Repetition",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "${queue.size} remaining today",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                SlowSpeedChip(
                    isSlow = ttsState.isSlowSpeed,
                    onToggle = onToggleSlow
                )
            }

            if (!ttsState.warningMessage.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                TtsWarningBanner(
                    message = ttsState.warningMessage,
                    onDismiss = onDismissTtsWarning
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Empty / Caught up / Session finished states
            if (initialQueue.isEmpty()) {
                Spacer(modifier = Modifier.height(24.dp))
                EmptyStateCard(
                    title = if (!hasStudiedAnyLesson) "No review cards yet" else "All caught up for today!",
                    subtitle = if (!hasStudiedAnyLesson) {
                        "Open your first lesson on the Home path to add words to your spaced-repetition deck."
                    } else {
                        "Great work! Every word you've studied is scheduled for a future review."
                    },
                    actionLabel = if (!hasStudiedAnyLesson) "Go to Lessons" else "Back to Practice",
                    onAction = if (!hasStudiedAnyLesson) onGoToHome else onBack
                )
                return@Column
            }

            if (queue.isEmpty()) {
                Spacer(modifier = Modifier.height(24.dp))
                JimiCard(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = 24.dp
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        PandaMascot(mood = PandaMood.HAPPY, size = 140.dp)
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Review Complete!",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "You reviewed $reviewedCount cards and earned +${sessionXp ?: 0} XP.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(20.dp))
                        JimiPrimaryButton(
                            text = "Back to Practice",
                            onClick = onBack,
                            testTagName = "srs_done_button",
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                return@Column
            }

            val currentWord = queue.first()
            val progressVal = (reviewedCount.toFloat() / totalPlanned.toFloat()).coerceIn(0f, 1f)
            LinearProgressIndicator(
                progress = { progressVal },
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(999.dp))
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Review card
            JimiCard(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clickable(enabled = !revealed) { revealed = true }
                    .testTag("srs_card"),
                contentPadding = 22.dp
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = if (revealed) Arrangement.Top else Arrangement.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        text = currentWord.hanzi,
                        style = if (currentWord.hanzi.length <= 2) {
                            JimiHanziStyles.flashcardLarge
                        } else {
                            JimiHanziStyles.flashcardMedium
                        },
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    SpeakerButton(
                        isPlaying = ttsState.activeKey == "srs_${currentWord.id}",
                        onClick = { onSpeakHanzi(currentWord.hanzi, "srs_${currentWord.id}") },
                        contentDesc = "Speak ${currentWord.hanzi}",
                        large = !revealed
                    )

                    if (!revealed) {
                        Spacer(modifier = Modifier.height(28.dp))
                        Text(
                            text = "Try to recall the pinyin & meaning, then tap Show Answer.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    } else {
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = currentWord.pinyin,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.primary,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = currentWord.english,
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Text(
                                text = currentWord.partOfSpeech,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        WordBeginnerGuideSection(
                            word = currentWord,
                            onOpenGrammarTopic = onOpenGrammarTopic,
                            compact = true
                        )

                        Spacer(modifier = Modifier.height(16.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                        Spacer(modifier = Modifier.height(12.dp))

                        currentWord.sentences.firstOrNull()?.let { sentence ->
                            val sKey = "srs_sent_${currentWord.id}"
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                modifier = Modifier.fillMaxWidth()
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
                                        Text(
                                            text = sentence.pinyin,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = sentence.english,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    SpeakerButton(
                                        isPlaying = ttsState.activeKey == sKey,
                                        onClick = { onSpeakHanzi(sentence.hanzi, sKey) },
                                        contentDesc = "Speak example sentence"
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        JimiSecondaryButton(
                            text = "Ask Tutor",
                            onClick = { onAskTutor(currentWord) },
                            icon = Icons.Filled.AutoAwesome
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (!revealed) {
                JimiPrimaryButton(
                    text = "Show Answer",
                    onClick = { revealed = true },
                    testTagName = "srs_show_answer_button",
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                )
            } else {
                val jimiColors = LocalJimiColors.current
                val existingState = srsMap[currentWord.id]
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                ) {
                    SrsRating.entries.forEach { rating ->
                        val accent = when (rating) {
                            SrsRating.AGAIN -> jimiColors.wrong
                            SrsRating.HARD -> MaterialTheme.colorScheme.tertiary
                            SrsRating.GOOD -> MaterialTheme.colorScheme.primary
                            SrsRating.EASY -> jimiColors.correct
                        }
                        val nextLabel = SrsScheduler.previewIntervalLabel(existingState, currentWord.id, rating)
                        Surface(
                            onClick = {
                                if (!revealed || queue.isEmpty()) return@Surface
                                onRateCard(currentWord.id, rating)
                                val removed = queue.removeAt(0)
                                if (rating == SrsRating.AGAIN) {
                                    // Re-queue later in this session so learner practices it again
                                    val insertIdx = queue.size.coerceAtMost(2)
                                    queue.add(insertIdx, removed)
                                } else {
                                    reviewedCount++
                                }
                                revealed = false
                                if (queue.isEmpty() && sessionXp == null) {
                                    sessionXp = onFinishSession(reviewedCount)
                                }
                            },
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.5.dp, accent),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 56.dp)
                                .testTag("srs_rate_${rating.name.lowercase()}")
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp)
                            ) {
                                Text(
                                    text = rating.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = accent,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                                Text(
                                    text = nextLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
