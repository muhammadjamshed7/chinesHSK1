package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material.icons.outlined.ViewModule
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.GrammarExample
import com.example.data.GrammarGuide
import com.example.data.GrammarStage
import com.example.data.GrammarTopic
import com.example.ui.components.JimiCard
import com.example.ui.components.JimiPrimaryButton
import com.example.ui.components.JimiSecondaryButton
import com.example.ui.components.SlowSpeedChip
import com.example.ui.components.SpeakerButton
import com.example.ui.components.TtsWarningBanner
import com.example.ui.theme.HanziFontFamily
import com.example.ui.theme.JimiHanziStyles
import com.example.ui.theme.JimiTokens
import com.example.ui.theme.LocalJimiColors
import com.example.ui.theme.jimiBackgroundBrush
import com.example.util.FeedbackHelper
import com.example.util.TtsUiState

@Composable
fun GrammarGuideScreen(
    initialTopicId: String?,
    completedTopicIds: Set<String>,
    ttsState: TtsUiState,
    onBack: () -> Unit,
    onSpeakHanzi: (String, String) -> Unit,
    onToggleSlowSpeed: () -> Unit,
    onDismissTtsWarning: () -> Unit,
    onToggleTopicCompleted: (String) -> Unit,
    onPracticeSentenceOrder: (GrammarTopic) -> Unit = {},
    onAskTutorForGrammar: (GrammarTopic) -> Unit
) {
    var selectedTopicId by remember(initialTopicId) { mutableStateOf(initialTopicId) }
    var selectedStage by remember { mutableStateOf<GrammarStage?>(null) }

    val selectedTopic = remember(selectedTopicId) {
        selectedTopicId?.let { GrammarGuide.byId(it) }
    }

    val handleBack: () -> Unit = {
        if (selectedTopic != null && initialTopicId == null) {
            selectedTopicId = null
        } else {
            onBack()
        }
    }

    BackHandler(onBack = handleBack)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(jimiBackgroundBrush())
            .safeDrawingPadding()
    ) {
        if (selectedTopic == null) {
            GrammarTopicListContent(
                selectedStage = selectedStage,
                completedTopicIds = completedTopicIds,
                ttsState = ttsState,
                onSelectStage = { selectedStage = it },
                onSelectTopic = { selectedTopicId = it.id },
                onBack = onBack,
                onToggleSlowSpeed = onToggleSlowSpeed,
                onDismissTtsWarning = onDismissTtsWarning
            )
        } else {
            val nextTopic = remember(selectedTopic.order) {
                GrammarGuide.topics.firstOrNull { it.order == selectedTopic.order + 1 }
            }
            GrammarTopicDetailContent(
                topic = selectedTopic,
                isCompleted = selectedTopic.id in completedTopicIds,
                nextTopic = nextTopic,
                ttsState = ttsState,
                onBack = {
                    if (initialTopicId == null) {
                        selectedTopicId = null
                    } else {
                        onBack()
                    }
                },
                onSpeakHanzi = onSpeakHanzi,
                onToggleSlowSpeed = onToggleSlowSpeed,
                onDismissTtsWarning = onDismissTtsWarning,
                onToggleCompleted = { onToggleTopicCompleted(selectedTopic.id) },
                onPracticeSentenceOrder = { onPracticeSentenceOrder(selectedTopic) },
                onOpenNextTopic = { next -> selectedTopicId = next.id },
                onAskTutor = { onAskTutorForGrammar(selectedTopic) }
            )
        }
    }
}

@Composable
private fun GrammarTopicListContent(
    selectedStage: GrammarStage?,
    completedTopicIds: Set<String>,
    ttsState: TtsUiState,
    onSelectStage: (GrammarStage?) -> Unit,
    onSelectTopic: (GrammarTopic) -> Unit,
    onBack: () -> Unit,
    onToggleSlowSpeed: () -> Unit,
    onDismissTtsWarning: () -> Unit
) {
    val allTopics = GrammarGuide.topics
    val filteredTopics = remember(selectedStage) {
        if (selectedStage == null) allTopics else allTopics.filter { it.stage == selectedStage }
    }
    val completedCount = completedTopicIds.count { id -> allTopics.any { it.id == id } }
    val progress = if (allTopics.isEmpty()) 0f else completedCount.toFloat() / allTopics.size.toFloat()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = JimiTokens.MaxContentWidth)
            .padding(horizontal = JimiTokens.ScreenPadding)
    ) {
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("grammar_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Go back",
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }
            Spacer(modifier = Modifier.width(4.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Beginner Grammar",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Simple HSK 1 patterns for fast learning",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            SlowSpeedChip(isSlow = ttsState.isSlowSpeed, onToggle = onToggleSlowSpeed)
        }

        Spacer(modifier = Modifier.height(10.dp))
        TtsWarningBanner(
            message = ttsState.warningMessage,
            onDismiss = onDismissTtsWarning
        )
        if (!ttsState.warningMessage.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(10.dp))
        }

        // Progress Card
        JimiCard(contentPadding = 16.dp) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.MenuBook,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Grammar progress",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "$completedCount / ${allTopics.size} mastered",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(999.dp)),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Stage Filter Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            GrammarFilterChip(
                label = "All (${allTopics.size})",
                selected = selectedStage == null,
                onClick = { onSelectStage(null) },
                testTagName = "grammar_filter_all"
            )
            GrammarStage.entries.forEach { stage ->
                val count = allTopics.count { it.stage == stage }
                GrammarFilterChip(
                    label = "${stage.shortLabel} ($count)",
                    selected = selectedStage == stage,
                    onClick = { onSelectStage(stage) },
                    testTagName = "grammar_filter_${stage.name.lowercase()}"
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(filteredTopics, key = { it.id }) { topic ->
                GrammarTopicCard(
                    topic = topic,
                    isCompleted = topic.id in completedTopicIds,
                    onClick = { onSelectTopic(topic) }
                )
            }
        }
    }
}

@Composable
private fun GrammarFilterChip(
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
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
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
private fun GrammarTopicCard(
    topic: GrammarTopic,
    isCompleted: Boolean,
    onClick: () -> Unit
) {
    val jimiColors = LocalJimiColors.current
    JimiCard(
        onClick = onClick,
        borderColor = if (isCompleted) {
            jimiColors.correct.copy(alpha = 0.55f)
        } else {
            MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
        },
        contentPadding = 16.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("grammar_topic_card_${topic.id}")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (isCompleted) jimiColors.correctBg else MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (isCompleted) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = "Completed",
                            tint = jimiColors.correct,
                            modifier = Modifier.size(22.dp)
                        )
                    } else {
                        Text(
                            text = "${topic.order}",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = topic.stage.label.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = topic.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = topic.summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = topic.keyWordHanzi,
                            fontFamily = HanziFontFamily,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = topic.keyWordPinyin,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = "Open ${topic.title}",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GrammarTopicDetailContent(
    topic: GrammarTopic,
    isCompleted: Boolean,
    nextTopic: GrammarTopic?,
    ttsState: TtsUiState,
    onBack: () -> Unit,
    onSpeakHanzi: (String, String) -> Unit,
    onToggleSlowSpeed: () -> Unit,
    onDismissTtsWarning: () -> Unit,
    onToggleCompleted: () -> Unit,
    onPracticeSentenceOrder: () -> Unit,
    onOpenNextTopic: (GrammarTopic) -> Unit,
    onAskTutor: () -> Unit
) {
    val view = LocalView.current
    val jimiColors = LocalJimiColors.current
    var selectedAnswerIndex by remember(topic.id) { mutableIntStateOf(-1) }
    val hasAnswered = selectedAnswerIndex >= 0
    val isAnswerCorrect = selectedAnswerIndex == topic.quickCheck.correctIndex

    Column(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = JimiTokens.MaxContentWidth)
            .padding(horizontal = JimiTokens.ScreenPadding)
    ) {
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("grammar_detail_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back to grammar list",
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }
            Spacer(modifier = Modifier.width(4.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Guide ${topic.order} of ${GrammarGuide.topics.size} • ${topic.stage.shortLabel}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = topic.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            SlowSpeedChip(isSlow = ttsState.isSlowSpeed, onToggle = onToggleSlowSpeed)
        }

        Spacer(modifier = Modifier.height(8.dp))
        TtsWarningBanner(
            message = ttsState.warningMessage,
            onDismiss = onDismissTtsWarning
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 8.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Key Pattern Header & Formula
            item {
                JimiCard(contentPadding = 18.dp) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = topic.keyWordHanzi,
                                style = JimiHanziStyles.option,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = topic.keyWordPinyin,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (isCompleted) {
                            Surface(
                                color = jimiColors.correctBg,
                                shape = RoundedCornerShape(999.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = null,
                                        tint = jimiColors.correct,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Mastered",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = jimiColors.correct
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "EASY FORMULA",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        topic.formulaParts.forEachIndexed { idx, part ->
                            Surface(
                                color = if (idx % 2 == 1) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                },
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text(
                                    text = part,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (idx % 2 == 1) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                            if (idx < topic.formulaParts.lastIndex) {
                                Text(
                                    text = "+",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .align(Alignment.CenterVertically)
                                        .padding(horizontal = 2.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Explanation & Quick Rules
            item {
                JimiCard(contentPadding = 18.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "How it works",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = topic.explanation,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        topic.quickRules.forEach { rule ->
                            Row(
                                verticalAlignment = Alignment.Top,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.CheckCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .padding(top = 2.dp)
                                        .size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = rule,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }

            // Examples Section
            item {
                Text(
                    text = "Real Examples (tap speaker to listen)",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
            items(topic.examples.size) { index ->
                val example = topic.examples[index]
                val audioKey = "grammar_${topic.id}_ex_$index"
                GrammarExampleCard(
                    example = example,
                    isPlaying = ttsState.activeKey == audioKey,
                    onSpeak = { onSpeakHanzi(example.hanzi, audioKey) }
                )
            }

            // Common Mistake Card
            item {
                JimiCard(
                    containerColor = MaterialTheme.colorScheme.surface,
                    borderColor = jimiColors.wrong.copy(alpha = 0.35f),
                    contentPadding = 16.dp
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.WarningAmber,
                            contentDescription = null,
                            tint = jimiColors.wrong,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Common beginner mistake",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            color = jimiColors.wrongBg,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Outlined.Cancel,
                                        contentDescription = null,
                                        tint = jimiColors.wrong,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Avoid",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = jimiColors.wrong,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = topic.avoidExample,
                                    fontFamily = HanziFontFamily,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                        Surface(
                            color = jimiColors.correctBg,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Outlined.CheckCircle,
                                        contentDescription = null,
                                        tint = jimiColors.correct,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Say instead",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = jimiColors.correct,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = topic.betterExample,
                                    fontFamily = HanziFontFamily,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = topic.mistakeNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Interactive Quick Check Quiz
            item {
                JimiCard(contentPadding = 18.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.Quiz,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Quick check",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = topic.quickCheck.prompt,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        topic.quickCheck.options.forEachIndexed { idx, optionText ->
                            val isSelected = selectedAnswerIndex == idx
                            val isCorrectOption = idx == topic.quickCheck.correctIndex
                            val scale by animateFloatAsState(
                                targetValue = if (isSelected && isCorrectOption) 1.02f else 1f,
                                animationSpec = spring(stiffness = 500f),
                                label = "grammar_check_scale"
                            )
                            val bgColor = when {
                                !hasAnswered -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                isCorrectOption -> jimiColors.correctBg
                                isSelected -> jimiColors.wrongBg
                                else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                            }
                            val borderColor = when {
                                !hasAnswered -> MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                                isCorrectOption -> jimiColors.correct
                                isSelected -> jimiColors.wrong
                                else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                            }
                            Surface(
                                onClick = {
                                    selectedAnswerIndex = idx
                                    if (idx == topic.quickCheck.correctIndex) {
                                        FeedbackHelper.playCorrect(view)
                                    } else {
                                        FeedbackHelper.playWrong(view)
                                    }
                                },
                                shape = RoundedCornerShape(14.dp),
                                color = bgColor,
                                border = BorderStroke(1.5.dp, borderColor),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = JimiTokens.MinTouchTarget)
                                    .scale(scale)
                                    .testTag("grammar_check_option_$idx")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp)
                                ) {
                                    Text(
                                        text = optionText,
                                        fontFamily = HanziFontFamily,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (hasAnswered && isCorrectOption) {
                                        Icon(
                                            imageVector = Icons.Filled.CheckCircle,
                                            contentDescription = "Correct answer",
                                            tint = jimiColors.correct,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    } else if (hasAnswered && isSelected) {
                                        Icon(
                                            imageVector = Icons.Outlined.Cancel,
                                            contentDescription = "Incorrect answer",
                                            tint = jimiColors.wrong,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    AnimatedVisibility(
                        visible = hasAnswered,
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        Surface(
                            color = if (isAnswerCorrect) jimiColors.correctBg else jimiColors.wrongBg,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 12.dp)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = if (isAnswerCorrect) "Nice work!" else "Almost — check this rule:",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (isAnswerCorrect) jimiColors.correct else jimiColors.wrong
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = topic.quickCheck.explanation,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            // Actions: Mark Complete, Next Guide, Ask Tutor
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    JimiPrimaryButton(
                        text = if (isCompleted) "Marked as Mastered (tap to undo)" else "Mark Guide Complete",
                        icon = if (isCompleted) Icons.Filled.CheckCircle else Icons.Outlined.CheckCircle,
                        onClick = {
                            FeedbackHelper.playTap(view)
                            onToggleCompleted()
                        },
                        testTagName = "grammar_mark_complete_button",
                        modifier = Modifier.fillMaxWidth()
                    )
                    JimiSecondaryButton(
                        text = "Practice Sentence Order",
                        icon = Icons.Outlined.ViewModule,
                        onClick = onPracticeSentenceOrder,
                        testTagName = "grammar_sentence_builder_button",
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (nextTopic != null) {
                        JimiSecondaryButton(
                            text = "Next: ${nextTopic.title}",
                            icon = Icons.AutoMirrored.Filled.ArrowForward,
                            onClick = { onOpenNextTopic(nextTopic) },
                            testTagName = "grammar_next_button",
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    JimiSecondaryButton(
                        text = "Ask Tutor for More Examples",
                        icon = Icons.Outlined.ChatBubbleOutline,
                        onClick = onAskTutor,
                        testTagName = "grammar_ask_tutor_button",
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun GrammarExampleCard(
    example: GrammarExample,
    isPlaying: Boolean,
    onSpeak: () -> Unit
) {
    JimiCard(contentPadding = 16.dp) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = example.hanzi,
                    style = JimiHanziStyles.sentence,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = example.pinyin,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = example.english,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Medium
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = example.breakdown,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            SpeakerButton(
                isPlaying = isPlaying,
                onClick = onSpeak,
                contentDesc = "Play example ${example.hanzi}"
            )
        }
    }
}
