package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.HskWord
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.JimiCard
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

/**
 * Filters vocabulary words by Hanzi, English meaning, or pinyin while preserving learning order.
 */
fun filterVocabularyWords(words: List<HskWord>, query: String): List<HskWord> {
    val trimmed = query.trim()
    if (trimmed.isEmpty()) return words
    val pinyinQuery = normalizePinyinSearch(trimmed)
    return words.filter { word ->
        word.hanzi.contains(trimmed, ignoreCase = true) ||
            word.english.contains(trimmed, ignoreCase = true) ||
            word.pinyin.contains(trimmed, ignoreCase = true) ||
            (pinyinQuery.isNotEmpty() && (normalizePinyinSearch(word.pinyinNumeric).contains(pinyinQuery) ||
                normalizePinyinSearch(word.pinyin).contains(pinyinQuery)))
    }
}

private fun normalizePinyinSearch(text: String): String =
    java.text.Normalizer.normalize(text.lowercase().replace("u:", "ü"), java.text.Normalizer.Form.NFD)
        .replace("u\u0308", "v").replace(Regex("\\p{M}+"), "").replace(Regex("[^a-z0-9]"), "")

@Composable
fun VocabularyOverviewScreen(
    words: List<HskWord>,
    learnedWordIds: Set<Int>,
    bookmarkedWordIds: Set<Int> = emptySet(),
    onToggleBookmark: (Int) -> Unit = {},
    ttsState: TtsUiState,
    onSpeakHanzi: (String, String) -> Unit,
    onToggleSlow: () -> Unit,
    onDismissTtsWarning: () -> Unit,
    onAskTutor: (HskWord) -> Unit,
    onOpenGrammarTopic: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val view = LocalView.current
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var favoritesOnly by rememberSaveable { mutableStateOf(false) }
    var expandedWordId by rememberSaveable { mutableStateOf<Int?>(null) }

    val filteredWords = remember(words, searchQuery, favoritesOnly, bookmarkedWordIds) {
        val base = if (favoritesOnly) words.filter { it.id in bookmarkedWordIds } else words
        filterVocabularyWords(base, searchQuery)
    }

    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = Modifier
            .fillMaxSize()
            .background(jimiBackgroundBrush())
            .safeDrawingPadding()
            .imePadding()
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
                    modifier = Modifier.testTag("vocab_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back"
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Vocabulary Overview",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${words.size} HSK 1 words in learning order",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                SlowSpeedChip(
                    isSlow = ttsState.isSlowSpeed,
                    onToggle = onToggleSlow
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Search bar (hanzi or English)
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                singleLine = true,
                placeholder = {
                    Text(
                        text = "Search by hanzi or English...",
                        style = MaterialTheme.typography.bodyMedium
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = "Search vocabulary",
                        tint = MaterialTheme.colorScheme.primary
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(
                            onClick = { searchQuery = "" },
                            modifier = Modifier.testTag("vocab_search_clear")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Clear search"
                            )
                        }
                    }
                },
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("vocab_search_input")
            )

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    onClick = {
                        FeedbackHelper.playTap(view)
                        favoritesOnly = false
                    },
                    shape = RoundedCornerShape(999.dp),
                    color = if (!favoritesOnly) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .heightIn(min = JimiTokens.MinTouchTarget)
                        .testTag("vocab_filter_all")
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = "All (${words.size})",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (!favoritesOnly) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Surface(
                    onClick = {
                        FeedbackHelper.playTap(view)
                        favoritesOnly = true
                    },
                    shape = RoundedCornerShape(999.dp),
                    color = if (favoritesOnly) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .heightIn(min = JimiTokens.MinTouchTarget)
                        .testTag("vocab_filter_favorites")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Star,
                            contentDescription = null,
                            tint = if (favoritesOnly) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Favorites (${bookmarkedWordIds.size})",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (favoritesOnly) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp)
            ) {
                val countLabel = if (searchQuery.isBlank() && !favoritesOnly) {
                    "Showing all ${filteredWords.size} words"
                } else {
                    "${filteredWords.size} ${if (filteredWords.size == 1) "match" else "matches"}"
                }
                Text(
                    text = countLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("vocab_result_count")
                )
                Text(
                    text = "Tap any word to review",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (!ttsState.warningMessage.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                TtsWarningBanner(
                    message = ttsState.warningMessage,
                    onDismiss = onDismissTtsWarning
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (filteredWords.isEmpty()) {
                EmptyStateCard(
                    title = if (favoritesOnly && searchQuery.isBlank()) "No favorites yet" else "No matching words",
                    subtitle = if (favoritesOnly && searchQuery.isBlank()) {
                        "Tap the star icon on any flashcard or vocabulary word to save tricky words here."
                    } else {
                        "No HSK 1 word matched \"${searchQuery.trim()}\". Try another Chinese character or English meaning."
                    },
                    actionLabel = if (favoritesOnly && searchQuery.isBlank()) "Show All Words" else "Clear Search",
                    onAction = {
                        if (favoritesOnly && searchQuery.isBlank()) favoritesOnly = false
                        else searchQuery = ""
                    },
                    modifier = Modifier.testTag("vocab_empty_state")
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("vocab_word_list")
                ) {
                    items(
                        items = filteredWords,
                        key = { it.id }
                    ) { word ->
                        val isExpanded = expandedWordId == word.id
                        val isLearned = word.id in learnedWordIds
                        val isBookmarked = word.id in bookmarkedWordIds
                        VocabularyWordCard(
                            word = word,
                            isLearned = isLearned,
                            isBookmarked = isBookmarked,
                            isExpanded = isExpanded,
                            ttsState = ttsState,
                            onToggleExpand = {
                                expandedWordId = if (isExpanded) null else word.id
                            },
                            onToggleBookmark = {
                                FeedbackHelper.playTap(view)
                                onToggleBookmark(word.id)
                            },
                            onSpeakHanzi = onSpeakHanzi,
                            onOpenGrammarTopic = onOpenGrammarTopic,
                            onAskTutor = { onAskTutor(word) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VocabularyWordCard(
    word: HskWord,
    isLearned: Boolean,
    isBookmarked: Boolean,
    isExpanded: Boolean,
    ttsState: TtsUiState,
    onToggleExpand: () -> Unit,
    onToggleBookmark: () -> Unit,
    onSpeakHanzi: (String, String) -> Unit,
    onOpenGrammarTopic: (String) -> Unit,
    onAskTutor: () -> Unit
) {
    val wordSpeakKey = "vocab_word_${word.id}"

    JimiCard(
        onClick = onToggleExpand,
        contentPadding = 16.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("vocab_word_${word.id}")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.weight(1f)) {
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = word.hanzi,
                        style = JimiHanziStyles.option,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.align(Alignment.CenterVertically)
                    )
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.align(Alignment.CenterVertically)
                    ) {
                        Text(
                            text = word.lesson,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                    if (isLearned) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.align(Alignment.CenterVertically)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = "Learned",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = "Learned",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = word.pinyin,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = word.english,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            IconButton(
                onClick = onToggleBookmark,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("vocab_bookmark_${word.id}")
            ) {
                Icon(
                    imageVector = if (isBookmarked) Icons.Filled.Star else Icons.Outlined.StarBorder,
                    contentDescription = if (isBookmarked) "Remove bookmark" else "Bookmark ${word.hanzi}",
                    tint = if (isBookmarked) {
                        MaterialTheme.colorScheme.tertiary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }

            SpeakerButton(
                isPlaying = ttsState.activeKey == wordSpeakKey,
                onClick = { onSpeakHanzi(word.hanzi, wordSpeakKey) },
                contentDesc = "Speak ${word.hanzi}"
            )

            Icon(
                imageVector = if (isExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                contentDescription = if (isExpanded) "Collapse details" else "Expand details",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp)
            )
        }

        AnimatedVisibility(visible = isExpanded) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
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
                    Text(
                        text = word.unit,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                WordBeginnerGuideSection(
                    word = word,
                    onOpenGrammarTopic = onOpenGrammarTopic,
                    compact = true
                )

                Spacer(modifier = Modifier.height(10.dp))

                word.sentences.forEachIndexed { idx, sentence ->
                    val sentKey = "vocab_sent_${word.id}_$idx"
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(10.dp)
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
                                isPlaying = ttsState.activeKey == sentKey,
                                onClick = { onSpeakHanzi(sentence.hanzi, sentKey) },
                                contentDesc = "Speak sentence ${idx + 1}"
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                JimiSecondaryButton(
                    text = "Ask Tutor about ${word.hanzi}",
                    onClick = onAskTutor,
                    icon = Icons.Filled.AutoAwesome,
                    testTagName = "vocab_ask_tutor_${word.id}",
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
