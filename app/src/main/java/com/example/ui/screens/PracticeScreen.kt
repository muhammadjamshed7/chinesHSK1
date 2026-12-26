package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShortText
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.ViewModule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.JimiCard
import com.example.ui.components.SlowSpeedChip
import com.example.ui.components.SupportIconButton
import com.example.ui.components.TtsWarningBanner
import com.example.ui.theme.JimiTokens
import com.example.util.TtsUiState

@Composable
fun PracticeScreen(
    dueSrsCount: Int,
    studiedWordsCount: Int,
    wordsLearnedCount: Int,
    totalWordsCount: Int,
    completedGrammarCount: Int,
    totalGrammarCount: Int,
    mistakeCount: Int = 0,
    ttsState: TtsUiState,
    onToggleSlow: () -> Unit,
    onDismissTtsWarning: () -> Unit,
    onStartSrs: () -> Unit,
    onStartListening: () -> Unit,
    onStartHanziMeaning: () -> Unit,
    onStartTonePractice: () -> Unit,
    onStartSentencePractice: () -> Unit,
    onStartMistakesReview: () -> Unit = {},
    onOpenSentenceBuilder: () -> Unit = {},
    onOpenPinyinChart: () -> Unit = {},
    onOpenGrammarGuide: () -> Unit,
    onOpenVocabularyOverview: () -> Unit,
    onOpenTutor: () -> Unit,
    onOpenSupport: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = modifier.fillMaxSize()
    ) {
        LazyColumn(
            contentPadding = PaddingValues(
                start = JimiTokens.ScreenPadding,
                end = JimiTokens.ScreenPadding,
                top = 12.dp,
                bottom = 28.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = JimiTokens.MaxContentWidth)
                .testTag("practice_screen_list")
        ) {
            item(key = "practice_header") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Practice",
                            style = MaterialTheme.typography.displayMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Strengthen memory, tones & listening",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SlowSpeedChip(
                            isSlow = ttsState.isSlowSpeed,
                            onToggle = onToggleSlow
                        )
                        SupportIconButton(onClick = onOpenSupport)
                    }
                }
            }

            if (!ttsState.warningMessage.isNullOrBlank()) {
                item(key = "tts_warning") {
                    TtsWarningBanner(
                        message = ttsState.warningMessage,
                        onDismiss = onDismissTtsWarning
                    )
                }
            }

            if (wordsLearnedCount < 4) {
                item(key = "practice_locked_notice") {
                    EmptyStateCard(
                        title = "Finish Lesson 1 to unlock Practice.",
                        subtitle = "Complete your first lesson to unlock spaced repetition, listening, tone, and sentence practice.",
                        modifier = Modifier.testTag("practice_locked_card")
                    )
                }
            } else {
                item(key = "mode_srs") {
                    val badge = when {
                        studiedWordsCount == 0 -> "Start a lesson first"
                        dueSrsCount == 0 -> "All caught up"
                        else -> "$dueSrsCount due today"
                    }
                    PracticeModeCard(
                        title = "Spaced Repetition",
                        subtitle = "Smart SM-2 review for words from lessons you have started or completed.",
                        badgeText = badge,
                        badgeHighlighted = dueSrsCount > 0,
                        icon = Icons.Filled.Psychology,
                        onClick = onStartSrs,
                        testTagName = "practice_srs_card"
                    )
                }

                item(key = "mode_listening") {
                    PracticeModeCard(
                        title = "Listening Quiz",
                        subtitle = "Hear Mandarin words and example sentences, then pick the matching meaning or hanzi.",
                        badgeText = if (ttsState.isSlowSpeed) "Slow 0.6x" else "zh-CN Audio",
                        badgeHighlighted = false,
                        icon = Icons.Filled.Headphones,
                        onClick = onStartListening,
                        testTagName = "practice_listening_card"
                    )
                }

                item(key = "mode_hanzi_meaning") {
                    PracticeModeCard(
                        title = "Hanzi ↔ Meaning",
                        subtitle = "Quick recognition drills in both directions between Chinese characters and English.",
                        badgeText = "Both Ways",
                        badgeHighlighted = false,
                        icon = Icons.Filled.Translate,
                        onClick = onStartHanziMeaning,
                        testTagName = "practice_hanzi_meaning_card"
                    )
                }

                item(key = "mode_tone") {
                    PracticeModeCard(
                        title = "Tone Practice",
                        subtitle = "Listen carefully and identify the tone of every syllable, including neutral and erhua tones.",
                        badgeText = "Tones 1–5",
                        badgeHighlighted = false,
                        icon = Icons.Filled.GraphicEq,
                        onClick = onStartTonePractice,
                        testTagName = "practice_tone_card"
                    )
                }

                item(key = "mode_sentence") {
                    PracticeModeCard(
                        title = "Sentence Practice",
                        subtitle = "Complete real HSK 1 example sentences by choosing the missing word from 4 options.",
                        badgeText = "Fill in Blank",
                        badgeHighlighted = false,
                        icon = Icons.Filled.ShortText,
                        onClick = onStartSentencePractice,
                        testTagName = "practice_sentence_card"
                    )
                }
            }

            if (mistakeCount > 0) {
                item(key = "mode_mistakes_review") {
                    PracticeModeCard(
                        title = "Mistakes Review",
                        subtitle = "Re-practice words you missed in quizzes until you get them right.",
                        badgeText = "$mistakeCount to fix",
                        badgeHighlighted = true,
                        icon = Icons.Filled.ErrorOutline,
                        onClick = onStartMistakesReview,
                        testTagName = "practice_mistakes_card"
                    )
                }
            }

            item(key = "mode_sentence_builder") {
                PracticeModeCard(
                    title = "Sentence Unscramble",
                    subtitle = "Unscramble HSK 1 word blocks to master Chinese syntax, build combos, and earn XP.",
                    badgeText = "Syntax Game",
                    badgeHighlighted = true,
                    icon = Icons.Filled.ViewModule,
                    onClick = onOpenSentenceBuilder,
                    testTagName = "practice_sentence_builder_card"
                )
            }

            item(key = "mode_grammar_guide") {
                PracticeModeCard(
                    title = "Beginner Grammar",
                    subtitle = "Fast, visual HSK 1 patterns with formulas, audio examples, common mistakes, and quick checks.",
                    badgeText = "$completedGrammarCount/$totalGrammarCount guides",
                    badgeHighlighted = completedGrammarCount < totalGrammarCount,
                    icon = Icons.AutoMirrored.Filled.MenuBook,
                    onClick = onOpenGrammarGuide,
                    testTagName = "practice_grammar_card"
                )
            }

            item(key = "mode_pinyin_chart") {
                PracticeModeCard(
                    title = "Pinyin & Tones Chart",
                    subtitle = "Hear all 4 tones, neutral tone, initials, and finals with visual pitch contours.",
                    badgeText = "Audio Guide",
                    badgeHighlighted = false,
                    icon = Icons.Filled.RecordVoiceOver,
                    onClick = onOpenPinyinChart,
                    testTagName = "practice_pinyin_chart_card"
                )
            }

            item(key = "mode_vocab_overview") {
                PracticeModeCard(
                    title = "Vocabulary Overview",
                    subtitle = "Search and review all HSK 1 words by hanzi or English meaning with audio and example sentences.",
                    badgeText = "$totalWordsCount words",
                    badgeHighlighted = false,
                    icon = Icons.Filled.Search,
                    onClick = onOpenVocabularyOverview,
                    testTagName = "practice_vocab_overview_card"
                )
            }

            item(key = "mode_tutor") {
                PracticeModeCard(
                    title = "Ask the Tutor",
                    subtitle = "Chat with your friendly HSK 1 Chinese tutor for simple grammar tips and extra sentences.",
                    badgeText = "Online AI",
                    badgeHighlighted = true,
                    icon = Icons.Filled.AutoAwesome,
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    onClick = onOpenTutor,
                    testTagName = "practice_tutor_card"
                )
            }
        }
    }
}

@Composable
private fun PracticeModeCard(
    title: String,
    subtitle: String,
    badgeText: String,
    badgeHighlighted: Boolean,
    icon: ImageVector,
    onClick: () -> Unit,
    testTagName: String,
    containerColor: Color = MaterialTheme.colorScheme.surface
) {
    JimiCard(
        onClick = onClick,
        containerColor = containerColor,
        contentPadding = 18.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTagName)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(52.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (badgeHighlighted) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    }
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (badgeHighlighted) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = "Open $title",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
