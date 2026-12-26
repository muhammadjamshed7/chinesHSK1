package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Lightbulb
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
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.data.GrammarStage
import com.example.ui.components.JimiCard
import com.example.ui.components.JimiPrimaryButton
import com.example.ui.components.JimiSecondaryButton
import com.example.ui.components.PandaMascot
import com.example.ui.components.PandaMood
import com.example.ui.components.SlowSpeedChip
import com.example.ui.components.SpeakerButton
import com.example.ui.components.TtsWarningBanner
import com.example.ui.theme.HanziFontFamily
import com.example.ui.theme.JimiHanziStyles
import com.example.ui.theme.JimiTokens
import com.example.ui.theme.LocalJimiColors
import com.example.ui.theme.jimiBackgroundBrush
import com.example.util.FeedbackHelper
import com.example.util.SentenceBlock
import com.example.util.SentenceBuilderEngine
import com.example.util.SentenceBuilderQuestion
import com.example.util.TtsUiState
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SentenceBuilderScreen(
    topicId: String?,
    title: String,
    ttsState: TtsUiState,
    onSpeakHanzi: (String, String) -> Unit,
    onToggleSlow: () -> Unit,
    onDismissTtsWarning: () -> Unit,
    onCompleteRound: (correctCount: Int, totalCount: Int, bestCombo: Int) -> Int = { c, _, combo ->
        6 + c * 3 + if (combo >= 3) 4 else 0
    },
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val view = LocalView.current
    val jimiColors = LocalJimiColors.current

    var sessionSeed by remember { mutableIntStateOf(0) }
    var selectedStage by remember { mutableStateOf<GrammarStage?>(null) }

    val questions = remember(topicId, selectedStage, sessionSeed) {
        SentenceBuilderEngine.buildSession(
            topicId = topicId,
            stage = if (topicId == null) selectedStage else null,
            count = 5
        )
    }

    var currentIndex by remember(topicId, selectedStage, sessionSeed) { mutableIntStateOf(0) }
    var checked by remember(topicId, selectedStage, sessionSeed, currentIndex) { mutableStateOf(false) }
    var showHint by remember(topicId, selectedStage, sessionSeed, currentIndex) { mutableStateOf(false) }
    var isCorrect by remember(topicId, selectedStage, sessionSeed, currentIndex) { mutableStateOf(false) }
    var correctCount by remember(topicId, selectedStage, sessionSeed) { mutableIntStateOf(0) }
    var currentCombo by remember(topicId, selectedStage, sessionSeed) { mutableIntStateOf(0) }
    var bestCombo by remember(topicId, selectedStage, sessionSeed) { mutableIntStateOf(0) }
    var finishedXp by remember(topicId, selectedStage, sessionSeed) { mutableStateOf<Int?>(null) }

    val placedBlocks = remember(topicId, selectedStage, sessionSeed, currentIndex) {
        mutableStateListOf<SentenceBlock>()
    }
    val shakeOffset = remember { Animatable(0f) }

    val question: SentenceBuilderQuestion? = questions.getOrNull(currentIndex)
    val availableBlocks = question?.shuffledBlocks?.filter { block ->
        placedBlocks.none { it.id == block.id }
    }.orEmpty()

    LaunchedEffect(checked, isCorrect) {
        if (checked && !isCorrect) {
            for (delta in listOf(-12f, 12f, -8f, 8f, -4f, 0f)) {
                shakeOffset.animateTo(delta, animationSpec = tween(durationMillis = 40))
            }
        }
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
            // Top bar
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("sentence_builder_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back"
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (finishedXp == null && questions.isNotEmpty()) {
                        Text(
                            text = "Question ${currentIndex + 1} of ${questions.size}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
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

            Spacer(modifier = Modifier.height(8.dp))

            // Completion screen with stars, XP count-up, best combo
            if (finishedXp != null || question == null) {
                val earnedXp = finishedXp ?: 0
                val stars = when {
                    correctCount >= questions.size -> 3
                    correctCount >= (questions.size - 1).coerceAtLeast(1) -> 2
                    else -> 1
                }
                val animatedXp by animateIntAsState(
                    targetValue = earnedXp,
                    animationSpec = tween(durationMillis = 550),
                    label = "unscramble_xp_countup"
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                ) {
                Spacer(modifier = Modifier.height(18.dp))
                JimiCard(
                    contentPadding = 24.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sentence_builder_result_card")
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        PandaMascot(
                            mood = if (stars >= 2) PandaMood.HAPPY else PandaMood.IDLE,
                            size = 128.dp
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            repeat(3) { idx ->
                                Icon(
                                    imageVector = if (idx < stars) Icons.Filled.Star else Icons.Outlined.StarBorder,
                                    contentDescription = if (idx < stars) "Earned star" else "Empty star",
                                    tint = if (idx < stars) jimiColors.starGold else MaterialTheme.colorScheme.outline,
                                    modifier = Modifier.size(36.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = if (stars == 3) "Syntax Master!" else "Round Complete!",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "You unscrambled $correctCount of ${questions.size} HSK 1 sentences correctly.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(999.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Bolt,
                                        contentDescription = null,
                                        tint = jimiColors.starGold,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "+$animatedXp XP",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = RoundedCornerShape(999.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.LocalFireDepartment,
                                        contentDescription = null,
                                        tint = jimiColors.flameOrange,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Best x$bestCombo",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(20.dp))
                        JimiPrimaryButton(
                            text = "Play Another Round",
                            icon = Icons.Filled.Refresh,
                            onClick = { sessionSeed++ },
                            testTagName = "sentence_builder_retry_button",
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        JimiSecondaryButton(
                            text = "Done",
                            onClick = onBack,
                            testTagName = "sentence_builder_done_button",
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                }
                return@Column
            }

            // Stage filter chips when playing from Practice tab
            if (topicId == null) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(bottom = 8.dp)
                ) {
                    SyntaxStageChip(
                        label = "All HSK 1",
                        selected = selectedStage == null,
                        onClick = {
                            FeedbackHelper.playTap(view)
                            selectedStage = null
                        },
                        testTagName = "unscramble_stage_all"
                    )
                    GrammarStage.entries.forEach { stage ->
                        SyntaxStageChip(
                            label = stage.shortLabel,
                            selected = selectedStage == stage,
                            onClick = {
                                FeedbackHelper.playTap(view)
                                selectedStage = stage
                            },
                            testTagName = "unscramble_stage_${stage.name.lowercase()}"
                        )
                    }
                }
            }

            // Progress bar + live score / combo strip
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = "Score: $correctCount/${questions.size}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                            .testTag("unscramble_score_badge")
                    )
                }
                if (currentCombo > 0) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = jimiColors.flameOrange.copy(alpha = 0.16f)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.LocalFireDepartment,
                                contentDescription = null,
                                tint = jimiColors.flameOrange,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Combo x$currentCombo",
                                style = MaterialTheme.typography.labelMedium,
                                color = jimiColors.flameOrange,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            LinearProgressIndicator(
                progress = { (currentIndex + 1).toFloat() / questions.size.coerceAtLeast(1).toFloat() },
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(999.dp))
            )

            Spacer(modifier = Modifier.height(14.dp))

            Column(
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .offset { IntOffset(shakeOffset.value.roundToInt(), 0) }
            ) {
                // Prompt Card
                JimiCard(contentPadding = 18.dp) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                text = question.topicTitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        SpeakerButton(
                            isPlaying = ttsState.activeKey == "sb_${question.id}",
                            onClick = { onSpeakHanzi(question.targetSentenceHanzi, "sb_${question.id}") },
                            contentDesc = "Hear sentence"
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Unscramble the HSK 1 syntax to say:",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = question.englishPrompt,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold
                    )
                    if (showHint) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.Top,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Lightbulb,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier
                                        .padding(top = 2.dp)
                                        .size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = "Pattern: ${question.patternFormula}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer
                                    )
                                    Text(
                                        text = question.hint,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer
                                    )
                                }
                            }
                        }
                    } else if (!checked) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Surface(
                            onClick = {
                                FeedbackHelper.playTap(view)
                                showHint = true
                            },
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .heightIn(min = JimiTokens.MinTouchTarget)
                                .testTag("sentence_builder_hint_button")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Lightbulb,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Show syntax hint",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Answer Tray
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = when {
                        !checked -> MaterialTheme.colorScheme.surface
                        isCorrect -> jimiColors.correctBg
                        else -> jimiColors.wrongBg
                    },
                    border = BorderStroke(
                        width = 1.5.dp,
                        color = when {
                            !checked -> MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                            isCorrect -> jimiColors.correct
                            else -> jimiColors.wrong
                        }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 96.dp)
                        .testTag("sentence_builder_answer_tray")
                ) {
                    if (placedBlocks.isEmpty()) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp)
                        ) {
                            Text(
                                text = "Tap word blocks below to build the sentence",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    } else {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp)
                        ) {
                            placedBlocks.forEach { block ->
                                WordBlockChip(
                                    text = block.text,
                                    selected = true,
                                    enabled = !checked,
                                    onClick = {
                                        FeedbackHelper.playTap(view)
                                        placedBlocks.remove(block)
                                    },
                                    testTagName = "sb_placed_${block.id}"
                                )
                            }
                        }
                    }
                }

                // Word Bank
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "WORD BLOCKS",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        availableBlocks.forEach { block ->
                            WordBlockChip(
                                text = block.text,
                                selected = false,
                                enabled = !checked,
                                onClick = {
                                    FeedbackHelper.playTap(view)
                                    placedBlocks.add(block)
                                },
                                testTagName = "sb_bank_${block.id}"
                            )
                        }
                    }
                }

                // Feedback Banner with syntax formula
                AnimatedVisibility(
                    visible = checked,
                    enter = fadeIn(tween(180)) + slideInVertically(tween(220)) { it / 3 }
                ) {
                    Surface(
                        color = if (isCorrect) jimiColors.correctBg else jimiColors.wrongBg,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sentence_builder_feedback")
                    ) {
                        Row(
                            verticalAlignment = Alignment.Top,
                            modifier = Modifier.padding(14.dp)
                        ) {
                            Icon(
                                imageVector = if (isCorrect) Icons.Filled.CheckCircle else Icons.Filled.Close,
                                contentDescription = null,
                                tint = if (isCorrect) jimiColors.correct else jimiColors.wrong,
                                modifier = Modifier
                                    .padding(top = 2.dp)
                                    .size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isCorrect) "Correct word order!" else "Correct order: ${question.targetSentenceHanzi}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (isCorrect) jimiColors.correct else jimiColors.wrong,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = question.targetPinyin,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Syntax: ${question.patternFormula}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = question.explanation,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (!checked) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                ) {
                    JimiSecondaryButton(
                        text = "Clear",
                        enabled = placedBlocks.isNotEmpty(),
                        onClick = {
                            FeedbackHelper.playTap(view)
                            placedBlocks.clear()
                        },
                        testTagName = "sentence_builder_clear_button",
                        modifier = Modifier.weight(0.38f)
                    )
                    JimiPrimaryButton(
                        text = "Check Answer",
                        enabled = placedBlocks.size == question.expectedBlocks.size,
                        onClick = {
                            if (checked) return@JimiPrimaryButton
                            val correct = placedBlocks.map { it.text } == question.expectedBlocks
                            isCorrect = correct
                            checked = true
                            if (correct) {
                                correctCount++
                                currentCombo++
                                if (currentCombo > bestCombo) bestCombo = currentCombo
                                FeedbackHelper.playCorrect(view)
                            } else {
                                currentCombo = 0
                                FeedbackHelper.playWrong(view)
                            }
                            onSpeakHanzi(question.targetSentenceHanzi, "sb_check_${question.id}")
                        },
                        testTagName = "sentence_builder_check_button",
                        modifier = Modifier.weight(0.62f)
                    )
                }
            } else {
                JimiPrimaryButton(
                    text = if (currentIndex < questions.lastIndex) "Next Sentence" else "See Results",
                    onClick = {
                        if (currentIndex < questions.lastIndex) {
                            FeedbackHelper.playTap(view)
                            currentIndex++
                        } else if (finishedXp == null) {
                            FeedbackHelper.playComplete(view)
                            finishedXp = onCompleteRound(correctCount, questions.size, bestCombo)
                        }
                    },
                    testTagName = "sentence_builder_next_button",
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun SyntaxStageChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTagName: String
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(999.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
        ),
        modifier = Modifier
            .heightIn(min = JimiTokens.MinTouchTarget)
            .testTag(testTagName)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun WordBlockChip(
    text: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    testTagName: String
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(14.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surface
        },
        border = BorderStroke(
            width = 1.5.dp,
            color = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)
            }
        ),
        modifier = Modifier
            .heightIn(min = JimiTokens.MinTouchTarget)
            .testTag(testTagName)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Text(
                text = text,
                fontFamily = HanziFontFamily,
                style = JimiHanziStyles.option,
                color = if (selected) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurface
                }
            )
        }
    }
}
