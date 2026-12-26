package com.example.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.HskDataset
import com.example.data.HskLesson
import com.example.ui.components.JimiCard
import com.example.ui.components.SupportIconButton
import com.example.ui.theme.JimiTokens
import com.example.ui.theme.LocalJimiColors
import com.example.util.StorageManager
import com.example.util.UserProgress

@Composable
fun HomeScreen(
    dataset: HskDataset,
    progress: UserProgress,
    isLessonUnlocked: (Int) -> Boolean,
    onLessonClick: (HskLesson) -> Unit,
    onLockedLessonClick: () -> Unit,
    completedGrammarCount: Int,
    totalGrammarCount: Int,
    onOpenGrammarGuide: () -> Unit,
    masteredWritingCount: Int = 0,
    totalWordsCount: Int = dataset.words.size,
    onOpenHanziWriting: () -> Unit = {},
    onOpenSupport: () -> Unit,
    modifier: Modifier = Modifier
) {
    val completedCount = dataset.lessons.count { progress.completedLessons.containsKey(it.id) }
    val totalLessons = dataset.lessons.size.coerceAtLeast(1)
    val firstIncompleteIdx = dataset.lessons.indexOfFirst { !progress.completedLessons.containsKey(it.id) }
        .let { if (it < 0) dataset.lessons.lastIndex else it }
    val currentStreak = StorageManager.computeStreak(progress.studyDates)
    val studiedToday = StorageManager.isStudiedToday(progress.studyDates)
    val weeklyStatus = StorageManager.currentWeekStudyStatus(progress.studyDates)
    val todayIso = StorageManager.todayIso()
    val todaySessions = progress.history.count { it.dateIso == todayIso }
    val todayMinutes = remember(todaySessions, studiedToday) {
        when {
            todaySessions > 0 -> (todaySessions * 3)
            studiedToday -> 2
            else -> 0
        }
    }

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
                .testTag("home_lesson_list")
        ) {
            item(key = "hero_header") {
                HomeHeroBanner(
                    userName = progress.name,
                    streak = currentStreak,
                    totalXp = progress.totalXp,
                    completedLessons = completedCount,
                    totalLessons = totalLessons,
                    onOpenSupport = onOpenSupport
                )
            }

            item(key = "daily_streak_card") {
                DailyStreakCard(
                    streak = currentStreak,
                    studiedToday = studiedToday,
                    todayMinutes = todayMinutes,
                    dailyGoalMinutes = progress.dailyGoalMinutes,
                    weeklyStatus = weeklyStatus
                )
            }

            item(key = "grammar_quick_card") {
                GrammarQuickCard(
                    completedCount = completedGrammarCount,
                    totalCount = totalGrammarCount,
                    onClick = onOpenGrammarGuide
                )
            }

            item(key = "hanzi_writing_quick_card") {
                HanziWritingQuickCard(
                    masteredCount = masteredWritingCount,
                    totalCount = totalWordsCount,
                    onClick = onOpenHanziWriting
                )
            }

            dataset.unitGroups.forEach { unitGroup ->
                val unitDone = unitGroup.lessons.count { progress.completedLessons.containsKey(it.id) }

                item(key = "unit_${unitGroup.unitIndex}") {
                    Spacer(modifier = Modifier.height(6.dp))
                    UnitHeaderCard(
                        unitGroup = unitGroup,
                        completedCount = unitDone
                    )
                }

                unitGroup.lessons.forEachIndexed { idxInUnit, lesson ->
                    val globalIndex = dataset.lessonIndexById[lesson.id] ?: 0
                    val unlocked = isLessonUnlocked(globalIndex)
                    val completion = progress.completedLessons[lesson.id]
                    val isCurrentActive = globalIndex == firstIncompleteIdx && unlocked && completion == null

                    item(key = "lesson_${lesson.id}") {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (idxInUnit > 0) {
                                TrailConnector(
                                    fromDirection = zigZagDirectionFor(idxInUnit - 1),
                                    toDirection = zigZagDirectionFor(idxInUnit),
                                    unlocked = unlocked
                                )
                            } else {
                                Spacer(modifier = Modifier.height(6.dp))
                            }

                            LessonPathNode(
                                lesson = lesson,
                                indexInUnit = idxInUnit,
                                isUnlocked = unlocked,
                                isCurrentActive = isCurrentActive,
                                completion = completion,
                                onTap = {
                                    if (unlocked) onLessonClick(lesson) else onLockedLessonClick()
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GrammarQuickCard(
    completedCount: Int,
    totalCount: Int,
    onClick: () -> Unit
) {
    JimiCard(
        onClick = onClick,
        contentPadding = 16.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_grammar_card")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.MenuBook,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Beginner Grammar",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Quick rules for absolute beginners",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = MaterialTheme.colorScheme.secondaryContainer
            ) {
                Text(
                    text = "$completedCount/$totalCount",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = "Open Beginner Grammar",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun HanziWritingQuickCard(
    masteredCount: Int,
    totalCount: Int,
    onClick: () -> Unit
) {
    JimiCard(
        onClick = onClick,
        contentPadding = 16.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_writing_card")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.Draw,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Hanzi Writing Pad",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Trace characters on a Tianzige grid",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = MaterialTheme.colorScheme.secondaryContainer
            ) {
                Text(
                    text = "$masteredCount/$totalCount",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = "Open Hanzi Writing Pad",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun HomeHeroBanner(
    userName: String,
    streak: Int,
    totalXp: Int,
    completedLessons: Int,
    totalLessons: Int,
    onOpenSupport: () -> Unit
) {
    val jimiColors = LocalJimiColors.current
    val shape = RoundedCornerShape(JimiTokens.CardRadius)
    val progressFraction = (completedLessons.toFloat() / totalLessons.toFloat()).coerceIn(0f, 1f)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_bamboo_header_1796017817067),
            contentDescription = "Bamboo forest banner",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .matchParentSize()
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.horizontalGradient(
                        colors = if (jimiColors.isDark) {
                            listOf(
                                Color(0xE60F241B),
                                Color(0xCC132B21),
                                Color(0x99132B21)
                            )
                        } else {
                            listOf(
                                Color(0xEBFFFFFF),
                                Color(0xD9F1FAF5),
                                Color(0x99E5F4EC)
                            )
                        }
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Nǐ hǎo, $userName!",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "HSK 1 Learning Path",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                SupportIconButton(onClick = onOpenSupport)
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatChip(
                    icon = Icons.Filled.LocalFireDepartment,
                    tint = jimiColors.flameOrange,
                    value = "$streak"
                )
                StatChip(
                    icon = Icons.Filled.Bolt,
                    tint = jimiColors.starGold,
                    value = "$totalXp"
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "$completedLessons of $totalLessons lessons completed",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "${(progressFraction * 100).toInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { progressFraction },
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(999.dp))
            )
        }
    }
}

@Composable
private fun StatChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    value: String
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
        shadowElevation = 1.dp
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun DailyStreakCard(
    streak: Int,
    studiedToday: Boolean,
    todayMinutes: Int,
    dailyGoalMinutes: Int,
    weeklyStatus: List<Pair<String, Boolean>>,
    modifier: Modifier = Modifier
) {
    val jimiColors = LocalJimiColors.current

    // Gentle flame pulse while streak is active + celebration pop when streak increments
    val flameTransition = rememberInfiniteTransition(label = "home_streak_pulse")
    val pulseScale by flameTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (streak > 0) 1.10f else 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 750),
            repeatMode = RepeatMode.Reverse
        ),
        label = "home_flame_pulse_scale"
    )
    var previousStreak by remember { mutableIntStateOf(streak) }
    val burstScale = remember { Animatable(1f) }
    LaunchedEffect(streak) {
        if (streak > previousStreak) {
            burstScale.animateTo(1.26f, animationSpec = tween(durationMillis = 150))
            burstScale.animateTo(1f, animationSpec = spring(dampingRatio = 0.55f, stiffness = 450f))
        }
        previousStreak = streak
    }

    val streakCountLabel = "$streak ${if (streak == 1) "day" else "days"}"
    val motivationText = when {
        streak == 0 -> "Complete a lesson today to start your daily streak."
        studiedToday && streak == 1 -> "Great start! Come back tomorrow to keep it going."
        studiedToday -> "Consistent practice! You've studied $streak days in a row."
        else -> "Study today to keep your $streak-day streak alive!"
    }

    JimiCard(
        contentPadding = 16.dp,
        modifier = modifier
            .fillMaxWidth()
            .semantics {
                contentDescription = "Daily Streak: $streakCountLabel. $motivationText"
            }
            .testTag("daily_streak_card")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    shape = CircleShape,
                    color = if (streak > 0) {
                        jimiColors.flameOrange.copy(alpha = 0.16f)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                    modifier = Modifier.size(48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.LocalFireDepartment,
                            contentDescription = "Daily streak flame",
                            tint = if (streak > 0) {
                                jimiColors.flameOrange
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                            },
                            modifier = Modifier
                                .size(28.dp)
                                .scale(pulseScale * burstScale.value)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = "Daily Streak",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = streakCountLabel,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.testTag("daily_streak_count")
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            DailyGoalRing(
                minutesDone = todayMinutes,
                goalMinutes = dailyGoalMinutes.coerceAtLeast(1)
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = motivationText,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            weeklyStatus.forEach { (dayLabel, studied) ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(28.dp)
                            .background(
                                color = if (studied) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                },
                                shape = CircleShape
                            )
                    ) {
                        if (studied) {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = "Studied on $dayLabel",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = dayLabel.take(1),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (studied) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        fontWeight = if (studied) FontWeight.Bold else FontWeight.Normal
                    )
                }
            }
        }
    }
}

@Composable
private fun DailyGoalRing(
    minutesDone: Int,
    goalMinutes: Int
) {
    val fraction = (minutesDone.toFloat() / goalMinutes.toFloat()).coerceIn(0f, 1f)
    val goalMet = minutesDone >= goalMinutes
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val progressColor = if (goalMet) LocalJimiColors.current.correct else MaterialTheme.colorScheme.primary

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.testTag("daily_goal_ring")
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(48.dp)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokeWidth = 6.dp.toPx()
                drawArc(
                    color = trackColor,
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
                if (fraction > 0f) {
                    drawArc(
                        color = progressColor,
                        startAngle = -90f,
                        sweepAngle = 360f * fraction,
                        useCenter = false,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                    )
                }
            }
            if (goalMet) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = "Daily goal met",
                    tint = progressColor,
                    modifier = Modifier.size(18.dp)
                )
            } else {
                Text(
                    text = "${minutesDone}m",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
        Column {
            Text(
                text = if (goalMet) "Goal met" else "Daily goal",
                style = MaterialTheme.typography.labelSmall,
                color = if (goalMet) progressColor else MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "${minutesDone.coerceAtMost(goalMinutes)}/$goalMinutes min",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
