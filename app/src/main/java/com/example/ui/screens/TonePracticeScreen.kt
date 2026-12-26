package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.data.PinyinToneParser
import com.example.ui.components.JimiCard
import com.example.ui.components.JimiPrimaryButton
import com.example.ui.components.PandaMascot
import com.example.ui.components.PandaMood
import com.example.ui.components.SlowSpeedChip
import com.example.ui.components.SpeakerButton
import com.example.ui.components.TtsWarningBanner
import com.example.ui.theme.JimiHanziStyles
import com.example.ui.theme.JimiTokens
import com.example.ui.theme.LocalJimiColors
import com.example.ui.theme.jimiBackgroundBrush
import com.example.util.TonePracticeItem
import com.example.util.TtsUiState
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TonePracticeScreen(
    items: List<TonePracticeItem>,
    ttsState: TtsUiState,
    onSpeakHanzi: (String, String) -> Unit,
    onToggleSlow: () -> Unit,
    onDismissTtsWarning: () -> Unit,
    onComplete: (correctSyllables: Int, totalSyllables: Int) -> Int,
    onRetry: () -> Unit,
    onDone: () -> Unit
) {
    BackHandler(onBack = onDone)

    var itemIndex by remember(items) { mutableIntStateOf(0) }
    var activeSylIndex by remember(items, itemIndex) { mutableIntStateOf(0) }
    val selectedTones = remember(items, itemIndex) { mutableStateMapOf<Int, Int>() }
    var totalCorrectSyllables by remember(items) { mutableIntStateOf(0) }
    var totalSyllables by remember(items) { mutableIntStateOf(0) }
    var lastAnswerCorrect by remember(items, itemIndex) { mutableStateOf<Boolean?>(null) }
    var finishedXp by remember(items) { mutableStateOf<Int?>(null) }

    val shakeOffset = remember { Animatable(0f) }
    val currentItem = items.getOrNull(itemIndex)

    LaunchedEffect(itemIndex, currentItem?.word?.id) {
        currentItem?.word?.let { w ->
            onSpeakHanzi(w.hanzi, "tone_auto_${w.id}")
        }
    }

    LaunchedEffect(lastAnswerCorrect, selectedTones.size) {
        if (lastAnswerCorrect == false) {
            for (delta in listOf(-12f, 12f, -8f, 8f, 0f)) {
                shakeOffset.animateTo(delta, animationSpec = tween(40))
            }
        }
    }

    if (finishedXp != null) {
        QuizResultScreen(
            title = "Tone Practice",
            isLesson = false,
            correctCount = totalCorrectSyllables,
            totalCount = totalSyllables.coerceAtLeast(1),
            xpEarned = finishedXp ?: 0,
            onRetry = onRetry,
            onContinue = onDone
        )
        return
    }

    val jimiColors = LocalJimiColors.current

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
                    onClick = onDone,
                    modifier = Modifier.testTag("tone_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Exit tone practice"
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Tone Practice",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "Word ${itemIndex + 1} of ${items.size}",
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
                progress = { (itemIndex + 1).toFloat() / items.size.coerceAtLeast(1).toFloat() },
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

            if (currentItem != null) {
                val syllables = currentItem.syllables
                val allSyllablesAnswered = selectedTones.size >= syllables.size

                Column(
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .offset { IntOffset(shakeOffset.value.roundToInt(), 0) }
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
                                text = "Listen and pick the tone for each syllable",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = currentItem.word.hanzi,
                                style = JimiHanziStyles.quizPrompt,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = currentItem.word.english,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            SpeakerButton(
                                isPlaying = ttsState.activeKey == "tone_${currentItem.word.id}" ||
                                    ttsState.activeKey == "tone_auto_${currentItem.word.id}",
                                onClick = { onSpeakHanzi(currentItem.word.hanzi, "tone_${currentItem.word.id}") },
                                contentDesc = "Play ${currentItem.word.hanzi}",
                                large = true
                            )
                            Spacer(modifier = Modifier.height(18.dp))

                            // Syllable chips row
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                syllables.forEachIndexed { idx, syl ->
                                    val chosen = selectedTones[idx]
                                    val isCurrent = !allSyllablesAnswered && idx == activeSylIndex
                                    val isDone = chosen != null
                                    val correct = chosen == syl.tone

                                    val bg = when {
                                        isDone && correct -> jimiColors.correctBg
                                        isDone && !correct -> jimiColors.wrongBg
                                        isCurrent -> MaterialTheme.colorScheme.primaryContainer
                                        else -> MaterialTheme.colorScheme.surfaceVariant
                                    }
                                    val border = when {
                                        isDone && correct -> jimiColors.correct
                                        isDone && !correct -> jimiColors.wrong
                                        isCurrent -> MaterialTheme.colorScheme.primary
                                        else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                                    }

                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = bg,
                                        border = BorderStroke(if (isCurrent || isDone) 2.dp else 1.dp, border)
                                    ) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                                        ) {
                                            Text(
                                                text = if (isDone) syl.toneMarked else syl.baseNoTone,
                                                style = MaterialTheme.typography.titleLarge,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = if (isDone) {
                                                    "Tone ${syl.tone}"
                                                } else if (isCurrent) {
                                                    "Pick tone"
                                                } else {
                                                    "?"
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (isDone) {
                                                    if (correct) jimiColors.correct else jimiColors.wrong
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Tone selector buttons (1, 2, 3, 4, Neutral/5)
                    if (!allSyllablesAnswered) {
                        val targetSyl = syllables[activeSylIndex]
                        Text(
                            text = "Select tone for \"${targetSyl.baseNoTone}\":",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        val toneOptions = listOf(1, 2, 3, 4, 5)
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                toneOptions.take(3).forEach { tone ->
                                    ToneChoiceButton(
                                        tone = tone,
                                        onClick = {
                                            selectedTones[activeSylIndex] = tone
                                            totalSyllables++
                                            val right = tone == targetSyl.tone
                                            lastAnswerCorrect = right
                                            if (right) totalCorrectSyllables++
                                            if (activeSylIndex < syllables.lastIndex) {
                                                activeSylIndex++
                                            }
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                toneOptions.drop(3).forEach { tone ->
                                    ToneChoiceButton(
                                        tone = tone,
                                        onClick = {
                                            selectedTones[activeSylIndex] = tone
                                            totalSyllables++
                                            val right = tone == targetSyl.tone
                                            lastAnswerCorrect = right
                                            if (right) totalCorrectSyllables++
                                            if (activeSylIndex < syllables.lastIndex) {
                                                activeSylIndex++
                                            }
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    } else {
                        val allRight = syllables.indices.all { selectedTones[it] == syllables[it].tone }
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = if (allRight) jimiColors.correctBg else jimiColors.wrongBg,
                            border = BorderStroke(1.dp, if (allRight) jimiColors.correct else jimiColors.wrong),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(14.dp)
                            ) {
                                PandaMascot(
                                    mood = if (allRight) PandaMood.HAPPY else PandaMood.ENCOURAGING,
                                    size = 56.dp
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (allRight) "Spot-on tones!" else "Check the tone marks:",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (allRight) jimiColors.correct else jimiColors.wrong,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${currentItem.word.pinyin}  (${currentItem.word.pinyinNumeric})",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                JimiPrimaryButton(
                    text = if (itemIndex < items.lastIndex) "Next Word" else "See Results",
                    enabled = allSyllablesAnswered,
                    onClick = {
                        if (itemIndex < items.lastIndex) {
                            itemIndex++
                        } else if (finishedXp == null) {
                            finishedXp = onComplete(totalCorrectSyllables, totalSyllables.coerceAtLeast(1))
                        }
                    },
                    testTagName = "tone_next_button",
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun ToneChoiceButton(
    tone: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        shadowElevation = 1.dp,
        modifier = modifier
            .heightIn(min = 56.dp)
            .testTag("tone_choice_$tone")
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp)
        ) {
            Text(
                text = PinyinToneParser.toneShortLabel(tone),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = when (tone) {
                    1 -> "Flat"
                    2 -> "Rising"
                    3 -> "Dipping"
                    4 -> "Falling"
                    else -> "Neutral"
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
