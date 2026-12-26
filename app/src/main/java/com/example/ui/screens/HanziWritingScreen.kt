package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.HanziStrokeData
import com.example.data.HskWord
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.HanziStrokeOrderOverlay
import com.example.ui.components.JimiCard
import com.example.ui.components.JimiPrimaryButton
import com.example.ui.components.JimiSecondaryButton
import com.example.ui.components.SlowSpeedChip
import com.example.ui.components.SpeakerButton
import com.example.ui.components.StrokeOrderControlBar
import com.example.ui.components.StrokeStepStrip
import com.example.ui.components.TtsWarningBanner
import com.example.ui.components.rememberParsedStrokePaths
import com.example.ui.theme.HanziFontFamily
import com.example.ui.theme.JimiTokens
import com.example.ui.theme.LocalJimiColors
import com.example.ui.theme.jimiBackgroundBrush
import com.example.util.FeedbackHelper
import com.example.util.TtsUiState
import kotlinx.coroutines.delay

enum class WritingFilter(val label: String) {
    CURRENT_LESSON("Current Lesson"),
    BOOKMARKED("Bookmarked"),
    ALL_WORDS("All HSK 1")
}

@Composable
fun HanziWritingScreen(
    allWords: List<HskWord>,
    currentLessonTitle: String,
    currentLessonWords: List<HskWord>,
    bookmarkedWordIds: Set<Int>,
    masteredWordIds: Set<Int>,
    practicedChars: Set<String>,
    strokeDataMap: Map<String, HanziStrokeData> = emptyMap(),
    ttsState: TtsUiState,
    onSpeakHanzi: (String, String) -> Unit,
    onToggleSlow: () -> Unit,
    onDismissTtsWarning: () -> Unit,
    onMarkCharPracticed: (String) -> Unit,
    onMarkWordMastered: (HskWord) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val view = LocalView.current
    val jimiColors = LocalJimiColors.current

    var selectedFilter by remember { mutableStateOf(WritingFilter.CURRENT_LESSON) }
    var wordIndex by remember(selectedFilter) { mutableIntStateOf(0) }
    var charIndex by remember(selectedFilter, wordIndex) { mutableIntStateOf(0) }

    var showGhostGuide by remember { mutableStateOf(true) }
    var showPinyin by remember { mutableStateOf(true) }
    var showEnglish by remember { mutableStateOf(true) }

    val filteredWords = remember(selectedFilter, currentLessonWords, allWords, bookmarkedWordIds) {
        when (selectedFilter) {
            WritingFilter.CURRENT_LESSON -> currentLessonWords.ifEmpty { allWords.take(8) }
            WritingFilter.BOOKMARKED -> allWords.filter { it.id in bookmarkedWordIds }
            WritingFilter.ALL_WORDS -> allWords
        }
    }

    val safeWordIndex = wordIndex.coerceIn(0, (filteredWords.size - 1).coerceAtLeast(0))
    val currentWord = filteredWords.getOrNull(safeWordIndex)
    val wordChars = remember(currentWord?.id) {
        currentWord?.hanzi?.filter { ch -> !ch.isWhitespace() && ch != '，' && ch != '。' && ch != '/' && ch != '·' }
            ?.map { it.toString() }
            .orEmpty()
    }
    val safeCharIndex = charIndex.coerceIn(0, (wordChars.size - 1).coerceAtLeast(0))
    val activeChar = wordChars.getOrNull(safeCharIndex).orEmpty()
    val activeStrokeData = remember(activeChar, strokeDataMap) { strokeDataMap[activeChar] }
    val parsedStrokePaths = rememberParsedStrokePaths(activeStrokeData)

    // Stroke-order animation state per active character
    var activeStrokeIndex by remember(currentWord?.id, safeCharIndex) { mutableIntStateOf(0) }
    var isPlayingStrokes by remember(currentWord?.id, safeCharIndex) { mutableStateOf(false) }
    var showAllCompleted by remember(currentWord?.id, safeCharIndex) { mutableStateOf(false) }
    var showStrokeNumbers by remember { mutableStateOf(true) }
    var isSlowAnimation by remember { mutableStateOf(false) }
    var playSessionId by remember(currentWord?.id, safeCharIndex) { mutableIntStateOf(0) }
    var playStartIndex by remember(currentWord?.id, safeCharIndex) { mutableIntStateOf(0) }
    var singleStrokeAnimId by remember(currentWord?.id, safeCharIndex) { mutableIntStateOf(0) }
    val activeStrokeProgress = remember(currentWord?.id, safeCharIndex) { Animatable(0f) }

    // Auto-play the stroke order once whenever a character with stroke data opens
    LaunchedEffect(activeChar, activeStrokeData?.char) {
        if (activeStrokeData != null && activeStrokeData.strokeCount > 0 && showGhostGuide) {
            playStartIndex = 0
            activeStrokeIndex = 0
            showAllCompleted = false
            isPlayingStrokes = true
            playSessionId += 1
        }
    }

    // Sequential full stroke-order playback loop (keyed only by playSessionId, never activeStrokeIndex)
    LaunchedEffect(playSessionId, isPlayingStrokes, activeStrokeData?.char) {
        val data = activeStrokeData ?: return@LaunchedEffect
        if (!isPlayingStrokes) return@LaunchedEffect
        val total = data.strokeCount
        if (total <= 0) {
            isPlayingStrokes = false
            return@LaunchedEffect
        }
        showAllCompleted = false
        val startIdx = playStartIndex.coerceIn(0, total - 1)
        for (idx in startIdx until total) {
            activeStrokeIndex = idx
            activeStrokeProgress.snapTo(0f)
            val durationMs = if (isSlowAnimation) 1150 else 680
            delay(if (idx == startIdx) 160L else 120L)
            activeStrokeProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = durationMs, easing = FastOutSlowInEasing)
            )
            delay(if (isSlowAnimation) 260L else 160L)
        }
        showAllCompleted = true
        isPlayingStrokes = false
    }

    // Single-stroke preview animation when stepping manually or tapping a step thumbnail
    LaunchedEffect(singleStrokeAnimId) {
        if (singleStrokeAnimId == 0) return@LaunchedEffect
        val data = activeStrokeData ?: return@LaunchedEffect
        if (activeStrokeIndex !in 0 until data.strokeCount) return@LaunchedEffect
        showAllCompleted = false
        activeStrokeProgress.snapTo(0f)
        activeStrokeProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = if (isSlowAnimation) 900 else 520,
                easing = FastOutSlowInEasing
            )
        )
    }

    // Drawing strokes for the active character
    val strokes = remember(currentWord?.id, safeCharIndex) { mutableStateListOf<List<Offset>>() }
    var activeStrokePoints by remember(currentWord?.id, safeCharIndex) { mutableStateOf<List<Offset>>(emptyList()) }

    val masteredInFilter = remember(filteredWords, masteredWordIds) {
        filteredWords.count { it.id in masteredWordIds }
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
                        .testTag("writing_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back"
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Hanzi Writing Pad",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "$masteredInFilter / ${filteredWords.size} mastered • ${masteredWordIds.size} total",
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
                Spacer(modifier = Modifier.height(6.dp))
                TtsWarningBanner(
                    message = ttsState.warningMessage,
                    onDismiss = onDismissTtsWarning
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Filter pills
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
            ) {
                WritingFilterChip(
                    label = currentLessonTitle.ifBlank { "Current Lesson" }.let {
                        if (it.length > 18) "Lesson" else it
                    },
                    selected = selectedFilter == WritingFilter.CURRENT_LESSON,
                    onClick = {
                        FeedbackHelper.playTap(view)
                        selectedFilter = WritingFilter.CURRENT_LESSON
                    },
                    testTagName = "writing_filter_lesson"
                )
                WritingFilterChip(
                    label = "Bookmarked (${bookmarkedWordIds.size})",
                    selected = selectedFilter == WritingFilter.BOOKMARKED,
                    onClick = {
                        FeedbackHelper.playTap(view)
                        selectedFilter = WritingFilter.BOOKMARKED
                    },
                    testTagName = "writing_filter_bookmarked"
                )
                WritingFilterChip(
                    label = "All (${allWords.size})",
                    selected = selectedFilter == WritingFilter.ALL_WORDS,
                    onClick = {
                        FeedbackHelper.playTap(view)
                        selectedFilter = WritingFilter.ALL_WORDS
                    },
                    testTagName = "writing_filter_all"
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (currentWord == null) {
                EmptyStateCard(
                    title = "No bookmarked words yet",
                    subtitle = "Tap the star on any flashcard or vocabulary word to practice writing your tricky characters here.",
                    actionLabel = "Practice Current Lesson",
                    onAction = { selectedFilter = WritingFilter.CURRENT_LESSON },
                    modifier = Modifier.testTag("writing_empty_state")
                )
                return@Column
            }

            val isWordMastered = currentWord.id in masteredWordIds

            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
            ) {
                // Word Prompt Card + Hint Toggles
                JimiCard(contentPadding = 14.dp) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = currentWord.hanzi,
                                    fontFamily = HanziFontFamily,
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${safeWordIndex + 1}/${filteredWords.size}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (showPinyin) {
                                Text(
                                    text = currentWord.pinyin,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            if (showEnglish) {
                                Text(
                                    text = currentWord.english,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        SpeakerButton(
                            isPlaying = ttsState.activeKey == "write_${currentWord.id}",
                            onClick = { onSpeakHanzi(currentWord.hanzi, "write_${currentWord.id}") },
                            contentDesc = "Speak ${currentWord.hanzi}"
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Toggle pills for Guide / Pinyin / English
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        HintTogglePill(
                            label = "Guide",
                            active = showGhostGuide,
                            onClick = {
                                FeedbackHelper.playTap(view)
                                showGhostGuide = !showGhostGuide
                                if (!showGhostGuide) {
                                    isPlayingStrokes = false
                                }
                            },
                            testTagName = "writing_toggle_guide",
                            modifier = Modifier.weight(1f)
                        )
                        HintTogglePill(
                            label = "Pinyin",
                            active = showPinyin,
                            onClick = {
                                FeedbackHelper.playTap(view)
                                showPinyin = !showPinyin
                            },
                            testTagName = "writing_toggle_pinyin",
                            modifier = Modifier.weight(1f)
                        )
                        HintTogglePill(
                            label = "English",
                            active = showEnglish,
                            onClick = {
                                FeedbackHelper.playTap(view)
                                showEnglish = !showEnglish
                            },
                            testTagName = "writing_toggle_english",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Multi-character picker when word has 2+ characters
                if (wordChars.size > 1) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                    ) {
                        Text(
                            text = "Character:",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        wordChars.forEachIndexed { idx, ch ->
                            val selected = idx == safeCharIndex
                            val charDone = ch in practicedChars
                            Surface(
                                onClick = {
                                    FeedbackHelper.playTap(view)
                                    charIndex = idx
                                },
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.surface
                                },
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) {
                                        MaterialTheme.colorScheme.primary
                                    } else if (charDone) {
                                        jimiColors.correct.copy(alpha = 0.65f)
                                    } else {
                                        MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
                                    }
                                ),
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("writing_char_chip_$idx")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = ch,
                                        fontFamily = HanziFontFamily,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.onPrimary
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                // Tianzige (田字格) Writing & Tracing Pad
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
                    shadowElevation = 2.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 340.dp)
                        .align(Alignment.CenterHorizontally)
                        .aspectRatio(1f)
                        .testTag("writing_tianzige_canvas")
                ) {
                    BoxWithConstraints(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxSize()
                            .clipToBounds()
                    ) {
                        val ghostFontSize = (maxWidth.value * 0.68f).coerceIn(110f, 220f).sp
                        val gridColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
                        val inkColor = MaterialTheme.colorScheme.onSurface

                        // Tianzige grid background
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val w = size.width
                            val h = size.height
                            val dash = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f)
                            // Center cross
                            drawLine(
                                color = gridColor,
                                start = Offset(w / 2f, 0f),
                                end = Offset(w / 2f, h),
                                strokeWidth = 3f,
                                pathEffect = dash
                            )
                            drawLine(
                                color = gridColor,
                                start = Offset(0f, h / 2f),
                                end = Offset(w, h / 2f),
                                strokeWidth = 3f,
                                pathEffect = dash
                            )
                            // Subtle diagonals
                            drawLine(
                                color = gridColor.copy(alpha = 0.16f),
                                start = Offset(0f, 0f),
                                end = Offset(w, h),
                                strokeWidth = 2f,
                                pathEffect = dash
                            )
                            drawLine(
                                color = gridColor.copy(alpha = 0.16f),
                                start = Offset(w, 0f),
                                end = Offset(0f, h),
                                strokeWidth = 2f,
                                pathEffect = dash
                            )
                        }

                        // Animated stroke-order diagram overlay (or font ghost fallback if unavailable)
                        if (showGhostGuide) {
                            if (activeStrokeData != null && parsedStrokePaths.isNotEmpty()) {
                                HanziStrokeOrderOverlay(
                                    strokeData = activeStrokeData,
                                    parsedPaths = parsedStrokePaths,
                                    showGhostGuide = true,
                                    showStrokeNumbers = showStrokeNumbers,
                                    activeStrokeIndex = activeStrokeIndex,
                                    activeStrokeProgress = activeStrokeProgress.value,
                                    showAllCompleted = showAllCompleted
                                )
                            } else if (activeChar.isNotEmpty()) {
                                Text(
                                    text = activeChar,
                                    fontFamily = HanziFontFamily,
                                    fontSize = ghostFontSize,
                                    fontWeight = FontWeight.Normal,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.16f),
                                    textAlign = TextAlign.Center
                                )
                            }
                        }

                        // Finger-drawn ink canvas
                        Canvas(
                            modifier = Modifier
                                .fillMaxSize()
                                .pointerInput(currentWord.id, safeCharIndex) {
                                    detectDragGestures(
                                        onDragStart = { offset ->
                                            if (isPlayingStrokes) {
                                                isPlayingStrokes = false
                                            }
                                            activeStrokePoints = listOf(offset)
                                        },
                                        onDrag = { change, _ ->
                                            change.consume()
                                            activeStrokePoints = activeStrokePoints + change.position
                                        },
                                        onDragEnd = {
                                            if (activeStrokePoints.size >= 2) {
                                                strokes.add(activeStrokePoints)
                                                if (activeChar.isNotEmpty()) {
                                                    onMarkCharPracticed(activeChar)
                                                }
                                            }
                                            activeStrokePoints = emptyList()
                                        },
                                        onDragCancel = {
                                            activeStrokePoints = emptyList()
                                        }
                                    )
                                }
                        ) {
                            val strokeStyle = Stroke(
                                width = 14.dp.toPx(),
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round
                            )
                            strokes.forEach { pts ->
                                val path = buildSmoothPath(pts)
                                drawPath(path = path, color = inkColor, style = strokeStyle)
                            }
                            if (activeStrokePoints.size >= 2) {
                                val path = buildSmoothPath(activeStrokePoints)
                                drawPath(path = path, color = inkColor, style = strokeStyle)
                            }
                        }

                        // Empty canvas prompt
                        if (strokes.isEmpty() && activeStrokePoints.isEmpty()) {
                            Box(
                                contentAlignment = Alignment.BottomCenter,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(bottom = 12.dp)
                            ) {
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f),
                                    shape = RoundedCornerShape(999.dp)
                                ) {
                                    Text(
                                        text = if (showGhostGuide) "Trace inside the grid" else "Write from memory",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Animated stroke-order playback controls
                if (activeStrokeData != null && parsedStrokePaths.isNotEmpty()) {
                    StrokeOrderControlBar(
                        strokeData = activeStrokeData,
                        activeStrokeIndex = activeStrokeIndex,
                        isPlaying = isPlayingStrokes,
                        isSlowAnimation = isSlowAnimation,
                        showStrokeNumbers = showStrokeNumbers,
                        onTogglePlay = {
                            FeedbackHelper.playTap(view)
                            if (isPlayingStrokes) {
                                isPlayingStrokes = false
                            } else {
                                showGhostGuide = true
                                val startFrom = if (showAllCompleted || activeStrokeIndex >= activeStrokeData.strokeCount - 1) {
                                    0
                                } else {
                                    activeStrokeIndex
                                }
                                playStartIndex = startFrom
                                activeStrokeIndex = startFrom
                                showAllCompleted = false
                                isPlayingStrokes = true
                                playSessionId += 1
                            }
                        },
                        onPrevStroke = {
                            FeedbackHelper.playTap(view)
                            showGhostGuide = true
                            isPlayingStrokes = false
                            showAllCompleted = false
                            activeStrokeIndex = (activeStrokeIndex - 1).coerceAtLeast(0)
                            singleStrokeAnimId += 1
                        },
                        onNextStroke = {
                            FeedbackHelper.playTap(view)
                            showGhostGuide = true
                            isPlayingStrokes = false
                            showAllCompleted = false
                            activeStrokeIndex = (activeStrokeIndex + 1).coerceAtMost(activeStrokeData.strokeCount - 1)
                            singleStrokeAnimId += 1
                        },
                        onReplay = {
                            FeedbackHelper.playTap(view)
                            showGhostGuide = true
                            playStartIndex = 0
                            activeStrokeIndex = 0
                            showAllCompleted = false
                            isPlayingStrokes = true
                            playSessionId += 1
                        },
                        onToggleSlowAnimation = {
                            FeedbackHelper.playTap(view)
                            isSlowAnimation = !isSlowAnimation
                        },
                        onToggleStrokeNumbers = {
                            FeedbackHelper.playTap(view)
                            showStrokeNumbers = !showStrokeNumbers
                        }
                    )
                }

                // Canvas tool bar (Undo / Clear / Stroke Count)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    JimiSecondaryButton(
                        text = "Undo",
                        icon = Icons.AutoMirrored.Filled.Undo,
                        enabled = strokes.isNotEmpty(),
                        onClick = {
                            if (strokes.isNotEmpty()) {
                                FeedbackHelper.playTap(view)
                                strokes.removeAt(strokes.lastIndex)
                            }
                        },
                        testTagName = "writing_undo_button",
                        modifier = Modifier.weight(1f)
                    )
                    JimiSecondaryButton(
                        text = "Clear",
                        icon = Icons.Filled.DeleteOutline,
                        enabled = strokes.isNotEmpty(),
                        onClick = {
                            FeedbackHelper.playTap(view)
                            strokes.clear()
                        },
                        testTagName = "writing_clear_button",
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = "${strokes.size} ${if (strokes.size == 1) "stroke" else "strokes"}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp)
                        )
                    }
                }

                // Step-by-step mini Tianzige stroke diagram strip
                if (activeStrokeData != null && parsedStrokePaths.isNotEmpty()) {
                    StrokeStepStrip(
                        strokeData = activeStrokeData,
                        parsedPaths = parsedStrokePaths,
                        activeStrokeIndex = if (showAllCompleted) activeStrokeData.strokeCount - 1 else activeStrokeIndex,
                        onSelectStroke = { idx ->
                            FeedbackHelper.playTap(view)
                            showGhostGuide = true
                            isPlayingStrokes = false
                            showAllCompleted = false
                            activeStrokeIndex = idx
                            singleStrokeAnimId += 1
                        }
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))
            }

            // Bottom Mastery + Word Navigation Controls
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(top = 8.dp, bottom = 6.dp)
            ) {
                JimiPrimaryButton(
                    text = if (isWordMastered) "Mastered (Keep Practicing)" else "Mark Mastered (+5 XP)",
                    icon = if (isWordMastered) Icons.Filled.CheckCircle else Icons.Outlined.CheckCircle,
                    onClick = {
                        FeedbackHelper.playCorrect(view)
                        if (activeChar.isNotEmpty()) onMarkCharPracticed(activeChar)
                        onMarkWordMastered(currentWord)
                    },
                    testTagName = "writing_mark_mastered_button",
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    JimiSecondaryButton(
                        text = "Previous",
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        enabled = safeWordIndex > 0,
                        onClick = {
                            if (safeWordIndex > 0) {
                                FeedbackHelper.playTap(view)
                                wordIndex = safeWordIndex - 1
                                charIndex = 0
                            }
                        },
                        testTagName = "writing_prev_button",
                        modifier = Modifier.weight(1f)
                    )
                    JimiSecondaryButton(
                        text = "Next Word",
                        icon = Icons.AutoMirrored.Filled.ArrowForward,
                        enabled = safeWordIndex < filteredWords.lastIndex,
                        onClick = {
                            if (safeWordIndex < filteredWords.lastIndex) {
                                FeedbackHelper.playTap(view)
                                wordIndex = safeWordIndex + 1
                                charIndex = 0
                            }
                        },
                        testTagName = "writing_next_button",
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

private fun buildSmoothPath(points: List<Offset>): Path {
    val path = Path()
    if (points.isEmpty()) return path
    path.moveTo(points.first().x, points.first().y)
    for (i in 1 until points.size) {
        val prev = points[i - 1]
        val curr = points[i]
        val midX = (prev.x + curr.x) / 2f
        val midY = (prev.y + curr.y) / 2f
        path.quadraticTo(prev.x, prev.y, midX, midY)
    }
    path.lineTo(points.last().x, points.last().y)
    return path
}

@Composable
private fun WritingFilterChip(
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
                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun HintTogglePill(
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    testTagName: String,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (active) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        },
        border = BorderStroke(
            1.dp,
            if (active) MaterialTheme.colorScheme.primary.copy(alpha = 0.6f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
        ),
        modifier = modifier
            .heightIn(min = JimiTokens.MinTouchTarget)
            .testTag(testTagName)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
        ) {
            Icon(
                imageVector = if (active) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                contentDescription = null,
                tint = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1
            )
        }
    }
}
