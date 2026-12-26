package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.FamilyRestroom
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Numbers
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.QuestionAnswer
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.WavingHand
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.HskLesson
import com.example.data.HskUnitGroup
import com.example.ui.components.JimiCard
import com.example.ui.theme.LocalJimiColors
import com.example.util.LessonCompletion

fun iconForUnit(unitName: String): ImageVector = when {
    unitName.contains("Greeting", ignoreCase = true) -> Icons.Filled.WavingHand
    unitName.contains("Introduction", ignoreCase = true) || unitName.contains("Question", ignoreCase = true) || unitName.contains("Pronoun", ignoreCase = true) -> Icons.Filled.QuestionAnswer
    unitName.contains("Family", ignoreCase = true) || unitName.contains("People", ignoreCase = true) -> Icons.Filled.FamilyRestroom
    unitName.contains("Number", ignoreCase = true) -> Icons.Filled.Numbers
    unitName.contains("Time", ignoreCase = true) || unitName.contains("Weather", ignoreCase = true) -> Icons.Filled.WbSunny
    unitName.contains("Food", ignoreCase = true) -> Icons.Filled.Restaurant
    unitName.contains("School", ignoreCase = true) || unitName.contains("Work", ignoreCase = true) -> Icons.Filled.School
    unitName.contains("Place", ignoreCase = true) -> Icons.Filled.Place
    unitName.contains("Action", ignoreCase = true) -> Icons.Filled.DirectionsRun
    unitName.contains("Describing", ignoreCase = true) -> Icons.Filled.Palette
    unitName.contains("Grammar", ignoreCase = true) -> Icons.AutoMirrored.Filled.MenuBook
    else -> Icons.Filled.AutoAwesome
}

@Composable
fun UnitHeaderCard(
    unitGroup: HskUnitGroup,
    completedCount: Int,
    modifier: Modifier = Modifier
) {
    val total = unitGroup.lessons.size
    val allDone = completedCount >= total && total > 0

    JimiCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("unit_header_${unitGroup.unitIndex}"),
        containerColor = if (allDone) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        contentPadding = 16.dp
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = iconForUnit(unitGroup.unitName),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "UNIT ${unitGroup.unitIndex}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = unitGroup.unitName,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Text(
                    text = "$completedCount/$total",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }
    }
}

/**
 * Returns horizontal zig-zag alignment fraction (-1f = left, 0f = center, +1f = right)
 * for winding trail aesthetics without ever overflowing at 360dp width.
 */
fun zigZagDirectionFor(indexInUnit: Int): Float = when (indexInUnit % 4) {
    0 -> 0f
    1 -> 0.55f
    2 -> 0f
    else -> -0.55f
}

@Composable
fun TrailConnector(
    fromDirection: Float,
    toDirection: Float,
    unlocked: Boolean,
    modifier: Modifier = Modifier
) {
    val strokeColor = if (unlocked) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
    } else {
        LocalJimiColors.current.lockedNode.copy(alpha = 0.7f)
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(28.dp)
    ) {
        val maxShift = (size.width * 0.22f).coerceAtMost(72.dp.toPx())
        val startX = size.width / 2f + fromDirection * maxShift
        val endX = size.width / 2f + toDirection * maxShift
        val path = Path().apply {
            moveTo(startX, 0f)
            cubicTo(
                startX, size.height * 0.5f,
                endX, size.height * 0.5f,
                endX, size.height
            )
        }
        drawPath(
            path = path,
            color = strokeColor,
            style = Stroke(
                width = 3.dp.toPx(),
                cap = StrokeCap.Round,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f)
            )
        )
    }
}

@Composable
fun LessonPathNode(
    lesson: HskLesson,
    indexInUnit: Int,
    isUnlocked: Boolean,
    isCurrentActive: Boolean,
    completion: LessonCompletion?,
    onTap: () -> Unit,
    modifier: Modifier = Modifier
) {
    val jimiColors = LocalJimiColors.current
    val isCompleted = completion != null
    val direction = zigZagDirectionFor(indexInUnit)

    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = spring(stiffness = 700f),
        label = "node_scale"
    )

    BoxWithConstraints(
        contentAlignment = Alignment.Center,
        modifier = modifier.fillMaxWidth()
    ) {
        val maxShift: Dp = (maxWidth * 0.22f).coerceAtMost(72.dp)
        val xOffset: Dp = maxShift * direction

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .offset(x = xOffset)
                .widthIn(max = 176.dp)
        ) {
            // Active badge on the next unlocked lesson
            if (isCurrentActive) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.primary,
                    shadowElevation = 2.dp
                ) {
                    Text(
                        text = "START",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimary,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
            }

            Box(contentAlignment = Alignment.Center) {
                // Soft outer halo on current active lesson
                if (isCurrentActive) {
                    Box(
                        modifier = Modifier
                            .size(90.dp)
                            .background(
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                                shape = CircleShape
                            )
                    )
                }

                val nodeBg = when {
                    isCompleted -> MaterialTheme.colorScheme.primary
                    isUnlocked -> MaterialTheme.colorScheme.surface
                    else -> jimiColors.lockedNode
                }
                val nodeBorder = when {
                    isCompleted -> BorderStroke(3.dp, MaterialTheme.colorScheme.primaryContainer)
                    isUnlocked -> BorderStroke(3.dp, MaterialTheme.colorScheme.primary)
                    else -> BorderStroke(2.dp, Color.Transparent)
                }
                val iconTint = when {
                    isCompleted -> MaterialTheme.colorScheme.onPrimary
                    isUnlocked -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                }

                val statusDesc = when {
                    isCompleted -> "${lesson.title}, completed with ${completion.stars} stars"
                    isUnlocked -> "${lesson.title}, unlocked, ${lesson.wordIds.size} words"
                    else -> "${lesson.title}, locked"
                }

                Surface(
                    onClick = onTap,
                    shape = CircleShape,
                    color = nodeBg,
                    border = nodeBorder,
                    shadowElevation = if (isUnlocked) 5.dp else 1.dp,
                    interactionSource = interactionSource,
                    modifier = Modifier
                        .size(76.dp)
                        .scale(scale)
                        .semantics { contentDescription = statusDesc }
                        .testTag("lesson_node_${lesson.id}")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = when {
                                !isUnlocked -> Icons.Filled.Lock
                                else -> iconForUnit(lesson.unit)
                            },
                            contentDescription = null,
                            tint = iconTint,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }

                // Checkmark badge on completed node
                if (isCompleted) {
                    Surface(
                        shape = CircleShape,
                        color = jimiColors.correct,
                        border = BorderStroke(2.dp, MaterialTheme.colorScheme.surface),
                        modifier = Modifier
                            .size(26.dp)
                            .align(Alignment.BottomEnd)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = "Completed",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            // Stars row for completed lessons
            if (isCompleted && completion != null) {
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    for (starIdx in 1..3) {
                        val filled = starIdx <= completion.stars
                        Icon(
                            imageVector = if (filled) Icons.Filled.Star else Icons.Outlined.StarBorder,
                            contentDescription = null,
                            tint = if (filled) jimiColors.starGold else MaterialTheme.colorScheme.outline,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = lesson.title,
                style = MaterialTheme.typography.labelLarge,
                color = if (isUnlocked) {
                    MaterialTheme.colorScheme.onBackground
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
                },
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (lesson.goal.isNotBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = lesson.goal,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = "${lesson.wordIds.size} ${if (lesson.wordIds.size == 1) "word" else "words"}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
