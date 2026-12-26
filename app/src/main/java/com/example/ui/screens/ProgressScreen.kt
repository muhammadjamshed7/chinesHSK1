package com.example.ui.screens

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material.icons.outlined.History
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.JimiCard
import com.example.ui.components.JimiSecondaryButton
import com.example.ui.components.SupportIconButton
import com.example.ui.theme.JimiTokens
import com.example.ui.theme.LocalJimiColors
import com.example.util.MilestoneBadge
import com.example.util.MilestoneBadgeKind
import com.example.util.MilestoneBadges
import com.example.util.StorageManager
import com.example.util.StudyHistoryEntry
import com.example.util.UserProgress

@Composable
fun ProgressScreen(
    progress: UserProgress,
    wordsLearned: Int,
    totalWords: Int,
    totalLessons: Int,
    onOpenVocabularyOverview: () -> Unit,
    onOpenSupport: () -> Unit,
    modifier: Modifier = Modifier
) {
    val jimiColors = LocalJimiColors.current
    val weeklyStatus = StorageManager.currentWeekStudyStatus(progress.studyDates)
    val lessonsCompleted = progress.completedLessons.size
    val badges = remember(progress, wordsLearned, totalWords, lessonsCompleted, totalLessons) {
        MilestoneBadges.evaluate(
            progress = progress,
            wordsLearned = wordsLearned,
            totalWords = totalWords,
            lessonsCompleted = lessonsCompleted,
            totalLessons = totalLessons
        )
    }

    val flameTransition = rememberInfiniteTransition(label = "flame_pulse")
    val flameScale by flameTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (progress.streak > 0) 1.12f else 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 750),
            repeatMode = RepeatMode.Reverse
        ),
        label = "flame_scale"
    )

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
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = JimiTokens.MaxContentWidth)
                .testTag("progress_screen_list")
        ) {
            item(key = "progress_title") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Progress",
                            style = MaterialTheme.typography.displayMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Track your HSK 1 study streak & milestones",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    SupportIconButton(onClick = onOpenSupport)
                }
            }

            // Streak + Weekly Dots Card
            item(key = "streak_card") {
                JimiCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                shape = CircleShape,
                                color = jimiColors.flameOrange.copy(alpha = 0.16f),
                                modifier = Modifier.size(56.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.LocalFireDepartment,
                                        contentDescription = "Study streak",
                                        tint = jimiColors.flameOrange,
                                        modifier = Modifier
                                            .size(32.dp)
                                            .scale(flameScale)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            Column {
                                Text(
                                    text = "${progress.streak} ${if (progress.streak == 1) "day" else "days"}",
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (progress.streak > 0) "Current study streak" else "Complete a lesson to start a streak",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Bolt,
                                    contentDescription = null,
                                    tint = jimiColors.starGold,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "${progress.totalXp} XP",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    Text(
                        text = "This Week",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        weeklyStatus.forEach { (dayLabel, studied) ->
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(34.dp)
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
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = dayLabel,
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

            // Words Learned & Lessons Completed Card
            item(key = "milestones_card") {
                JimiCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "HSK 1 Mastery",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(14.dp))

                    MilestoneProgressRow(
                        label = "Words Learned",
                        valueText = "$wordsLearned / $totalWords",
                        fraction = wordsLearned.toFloat() / totalWords.coerceAtLeast(1).toFloat()
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    MilestoneProgressRow(
                        label = "Lessons Completed",
                        valueText = "$lessonsCompleted / $totalLessons",
                        fraction = lessonsCompleted.toFloat() / totalLessons.coerceAtLeast(1).toFloat()
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    JimiSecondaryButton(
                        text = "Search Vocabulary",
                        onClick = onOpenVocabularyOverview,
                        icon = Icons.Filled.Search,
                        testTagName = "progress_open_vocab_button",
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Milestone Badges Card
            item(key = "badges_card") {
                MilestoneBadgesCard(badges = badges)
            }

            // History Header
            item(key = "history_header") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.History,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Study History",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
            }

            if (progress.history.isEmpty()) {
                item(key = "history_empty") {
                    EmptyStateCard(
                        title = "No sessions recorded yet",
                        subtitle = "Complete your first lesson or practice drill to see your scores and XP history here."
                    )
                }
            } else {
                items(
                    items = progress.history,
                    key = { it.id }
                ) { entry ->
                    HistoryItemCard(entry = entry)
                }
            }
        }
    }
}

@Composable
private fun MilestoneProgressRow(
    label: String,
    valueText: String,
    fraction: Float
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = { fraction.coerceIn(0f, 1f) },
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(999.dp))
        )
    }
}

@Composable
private fun HistoryItemCard(entry: StudyHistoryEntry) {
    val jimiColors = LocalJimiColors.current
    JimiCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = 16.dp
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${entry.dateIso} • ${entry.mode}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = entry.scoreText,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.Bolt,
                        contentDescription = null,
                        tint = jimiColors.starGold,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "+${entry.xpEarned} XP",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun MilestoneBadgesCard(
    badges: List<MilestoneBadge>,
    modifier: Modifier = Modifier
) {
    val unlockedCount = badges.count { it.unlocked }

    JimiCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("progress_badges_card")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Badges",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Unlock milestones as you learn",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = if (unlockedCount > 0) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceVariant
                }
            ) {
                Text(
                    text = "$unlockedCount / ${badges.size}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (unlockedCount > 0) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            badges.chunked(2).forEach { rowItems ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    rowItems.forEach { badge ->
                        MilestoneBadgeTile(
                            badge = badge,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (rowItems.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun MilestoneBadgeTile(
    badge: MilestoneBadge,
    modifier: Modifier = Modifier
) {
    val jimiColors = LocalJimiColors.current
    val badgeIcon = when (badge.kind) {
        MilestoneBadgeKind.FIRST_LESSON -> Icons.Filled.CheckCircle
        MilestoneBadgeKind.FIRST_WEEK_STREAK -> Icons.Filled.LocalFireDepartment
        MilestoneBadgeKind.FIFTY_WORDS -> Icons.Filled.AutoStories
        MilestoneBadgeKind.HUNDRED_WORDS -> Icons.Filled.EmojiEvents
        MilestoneBadgeKind.PERFECT_QUIZ -> Icons.Filled.Star
        MilestoneBadgeKind.HSK1_MASTER -> Icons.Filled.WorkspacePremium
    }
    val unlockedAccent = when (badge.kind) {
        MilestoneBadgeKind.FIRST_WEEK_STREAK -> jimiColors.flameOrange
        MilestoneBadgeKind.PERFECT_QUIZ, MilestoneBadgeKind.HUNDRED_WORDS -> jimiColors.starGold
        else -> MaterialTheme.colorScheme.primary
    }

    val tileBg = if (badge.unlocked) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
    } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    }

    val statusText = if (badge.unlocked) "Unlocked" else badge.progressLabel

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = tileBg,
        modifier = modifier
            .semantics {
                contentDescription = "${badge.title}: ${badge.description}. $statusText"
            }
            .testTag("badge_${badge.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    shape = CircleShape,
                    color = if (badge.unlocked) {
                        unlockedAccent.copy(alpha = 0.18f)
                    } else {
                        MaterialTheme.colorScheme.surface.copy(alpha = 0.7f)
                    },
                    modifier = Modifier.size(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (badge.unlocked) badgeIcon else Icons.Filled.Lock,
                            contentDescription = null,
                            tint = if (badge.unlocked) {
                                unlockedAccent
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                            },
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                if (badge.unlocked) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = "Unlocked",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = badge.title,
                style = MaterialTheme.typography.titleSmall,
                color = if (badge.unlocked) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(2.dp))

            Text(
                text = badge.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(8.dp))

            if (badge.unlocked) {
                Text(
                    text = "Unlocked",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            } else {
                Text(
                    text = badge.progressLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(4.dp))
                LinearProgressIndicator(
                    progress = { badge.progressFraction },
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                    trackColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.8f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(999.dp))
                )
            }
        }
    }
}
