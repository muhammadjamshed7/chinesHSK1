package com.example.ui.components

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.HanziStrokeData
import com.example.data.HanziStrokeRepository
import com.example.ui.theme.JimiTokens
import com.example.ui.theme.LocalJimiColors

private const val HANZI_COORD_SIDE = 1024f
private const val HANZI_BASELINE_SHIFT = 900f
private const val HANZI_PADDING_FACTOR = 0.88f

/**
 * Parses SVG stroke strings once per character so Canvas drawing allocates nothing per frame.
 */
@Composable
fun rememberParsedStrokePaths(strokeData: HanziStrokeData?): List<Path> {
    return remember(strokeData?.char, strokeData?.strokePaths) {
        strokeData?.strokePaths?.map { svg ->
            runCatching { PathParser().parsePathString(svg).toPath() }.getOrElse { Path() }
        }.orEmpty()
    }
}

/**
 * Renders the calligraphic ghost strokes, animated active brush reveal,
 * moving brush-tip indicator, and optional numbered start badges inside the Tianzige grid.
 */
@Composable
fun HanziStrokeOrderOverlay(
    strokeData: HanziStrokeData,
    parsedPaths: List<Path>,
    showGhostGuide: Boolean,
    showStrokeNumbers: Boolean,
    activeStrokeIndex: Int,
    activeStrokeProgress: Float,
    showAllCompleted: Boolean,
    modifier: Modifier = Modifier
) {
    val jimiColors = LocalJimiColors.current
    val ghostColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.13f)
    val completedStrokeColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.34f)
    val completedRadicalColor = jimiColors.starGold.copy(alpha = 0.42f)
    val activeStrokeColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.86f)
    val activeRadicalColor = jimiColors.flameOrange.copy(alpha = 0.88f)
    val tipDotColor = MaterialTheme.colorScheme.onPrimary
    val badgeBgColor = MaterialTheme.colorScheme.surface
    val badgeActiveBg = MaterialTheme.colorScheme.primary
    val badgeRadicalBg = jimiColors.flameOrange
    val badgeTextColor = MaterialTheme.colorScheme.onSurfaceVariant
    val badgeActiveTextColor = MaterialTheme.colorScheme.onPrimary
    val badgeBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)

    val labelPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val side = size.minDimension
        val count = strokeData.strokeCount.coerceAtMost(parsedPaths.size)
        if (side <= 0f || count <= 0) return@Canvas

        val scaledSide = side * HANZI_PADDING_FACTOR
        val margin = (side - scaledSide) * 0.5f
        val scale = scaledSide / HANZI_COORD_SIDE

        // 1. Draw authentic stroke silhouettes + progressive reveal inside Make Me A Hanzi space
        withTransform({
            translate(left = margin, top = margin)
            scale(scaleX = scale, scaleY = -scale, pivot = Offset.Zero)
            translate(left = 0f, top = -HANZI_BASELINE_SHIFT)
        }) {
            // Ghost outlines for all strokes
            if (showGhostGuide) {
                for (i in 0 until count) {
                    drawPath(path = parsedPaths[i], color = ghostColor)
                }
            }

            // Completed strokes
            val completedLimit = if (showAllCompleted) count else activeStrokeIndex.coerceIn(0, count)
            for (i in 0 until completedLimit) {
                val fill = if (strokeData.isRadicalStroke(i)) completedRadicalColor else completedStrokeColor
                drawPath(path = parsedPaths[i], color = fill)
            }

            // Animated active stroke clipped cleanly to its exact calligraphic outline
            if (!showAllCompleted && activeStrokeIndex in 0 until count) {
                val isRadical = strokeData.isRadicalStroke(activeStrokeIndex)
                val activeFill = if (isRadical) activeRadicalColor else activeStrokeColor
                val medianPts = strokeData.medians[activeStrokeIndex]
                val revealedPts = HanziStrokeRepository.sliceMedian(medianPts, activeStrokeProgress)

                if (activeStrokeProgress >= 0.99f) {
                    drawPath(path = parsedPaths[activeStrokeIndex], color = activeFill)
                } else if (revealedPts.size >= 2) {
                    val medianPath = Path().apply {
                        moveTo(revealedPts.first().x, revealedPts.first().y)
                        for (k in 1 until revealedPts.size) {
                            lineTo(revealedPts[k].x, revealedPts[k].y)
                        }
                    }
                    clipPath(parsedPaths[activeStrokeIndex]) {
                        drawPath(
                            path = medianPath,
                            color = activeFill,
                            style = Stroke(
                                width = 180f,
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round
                            )
                        )
                    }
                }
            }
        }

        // 2. Draw moving brush-tip & direction indicator in screen coordinates
        if (!showAllCompleted && activeStrokeIndex in 0 until count) {
            val medianPts = strokeData.medians[activeStrokeIndex]
            val revealedPts = HanziStrokeRepository.sliceMedian(medianPts, activeStrokeProgress)
            if (revealedPts.isNotEmpty()) {
                val tipSource = revealedPts.last()
                val (tx, ty) = HanziStrokeRepository.toCanvasPoint(tipSource, side, HANZI_PADDING_FACTOR)
                val tipOuterColor = if (strokeData.isRadicalStroke(activeStrokeIndex)) {
                    activeRadicalColor
                } else {
                    activeStrokeColor
                }
                val pulseRadius = if (activeStrokeProgress < 0.06f) 11.dp.toPx() else 8.dp.toPx()
                drawCircle(
                    color = tipOuterColor.copy(alpha = 0.28f),
                    radius = pulseRadius + 5.dp.toPx(),
                    center = Offset(tx, ty)
                )
                drawCircle(
                    color = tipOuterColor,
                    radius = pulseRadius,
                    center = Offset(tx, ty)
                )
                drawCircle(
                    color = tipDotColor,
                    radius = 3.dp.toPx(),
                    center = Offset(tx, ty)
                )
            }
        }

        // 3. Draw optional numbered stroke-order start badges
        if (showStrokeNumbers) {
            val baseRadius = (side * 0.036f).coerceIn(8.dp.toPx(), 13.dp.toPx())
            for (i in 0 until count) {
                val startPt = strokeData.medians[i].firstOrNull() ?: continue
                val (cx, cy) = HanziStrokeRepository.toCanvasPoint(startPt, side, HANZI_PADDING_FACTOR)
                val isCurrent = !showAllCompleted && i == activeStrokeIndex
                val isRadical = strokeData.isRadicalStroke(i)
                val r = if (isCurrent) baseRadius * 1.25f else baseRadius

                val bg = when {
                    isCurrent && isRadical -> badgeRadicalBg
                    isCurrent -> badgeActiveBg
                    else -> badgeBgColor.copy(alpha = 0.92f)
                }
                val textCol = if (isCurrent) badgeActiveTextColor else badgeTextColor

                drawCircle(color = bg, radius = r, center = Offset(cx, cy))
                if (!isCurrent) {
                    drawCircle(
                        color = badgeBorderColor,
                        radius = r,
                        center = Offset(cx, cy),
                        style = Stroke(width = 1.dp.toPx())
                    )
                }

                labelPaint.color = textCol.toArgb()
                labelPaint.textSize = r * 1.18f
                val baseline = cy - (labelPaint.descent() + labelPaint.ascent()) / 2f
                drawContext.canvas.nativeCanvas.drawText("${i + 1}", cx, baseline, labelPaint)
            }
        }
    }
}

/**
 * Compact playback & step-by-step control card directly beneath the Tianzige pad.
 */
@Composable
fun StrokeOrderControlBar(
    strokeData: HanziStrokeData,
    activeStrokeIndex: Int,
    isPlaying: Boolean,
    isSlowAnimation: Boolean,
    showStrokeNumbers: Boolean,
    onTogglePlay: () -> Unit,
    onPrevStroke: () -> Unit,
    onNextStroke: () -> Unit,
    onReplay: () -> Unit,
    onToggleSlowAnimation: () -> Unit,
    onToggleStrokeNumbers: () -> Unit,
    modifier: Modifier = Modifier
) {
    val jimiColors = LocalJimiColors.current
    val total = strokeData.strokeCount
    val safeIndex = activeStrokeIndex.coerceIn(0, (total - 1).coerceAtLeast(0))
    val isRadical = strokeData.isRadicalStroke(safeIndex)

    JimiCard(
        contentPadding = 12.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("stroke_order_control_bar")
    ) {
        // Header status row: stroke index, radical indicator, speed chip
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Stroke ${safeIndex + 1} / $total",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (isRadical) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = jimiColors.flameOrange.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = "Radical",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = jimiColors.flameOrange,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            Surface(
                onClick = onToggleSlowAnimation,
                shape = RoundedCornerShape(999.dp),
                color = if (isSlowAnimation) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .heightIn(min = 36.dp)
                    .testTag("stroke_speed_toggle")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Speed,
                        contentDescription = null,
                        tint = if (isSlowAnimation) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (isSlowAnimation) "0.6× Slow" else "1× Speed",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isSlowAnimation) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Main transport controls (all >= 48dp touch targets)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Surface(
                onClick = onTogglePlay,
                shape = RoundedCornerShape(14.dp),
                color = if (isPlaying) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.primary
                },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = JimiTokens.MinTouchTarget)
                    .testTag("stroke_play_button")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = null,
                        tint = if (isPlaying) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onPrimary
                        },
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isPlaying) "Pause" else "Animate",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = if (isPlaying) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onPrimary
                        },
                        maxLines = 1
                    )
                }
            }

            IconButton(
                onClick = onPrevStroke,
                enabled = safeIndex > 0,
                modifier = Modifier
                    .size(JimiTokens.MinTouchTarget)
                    .testTag("stroke_prev_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                    contentDescription = "Previous stroke",
                    modifier = Modifier.size(24.dp)
                )
            }

            IconButton(
                onClick = onNextStroke,
                enabled = safeIndex < total - 1,
                modifier = Modifier
                    .size(JimiTokens.MinTouchTarget)
                    .testTag("stroke_next_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = "Next stroke",
                    modifier = Modifier.size(24.dp)
                )
            }

            IconButton(
                onClick = onReplay,
                modifier = Modifier
                    .size(JimiTokens.MinTouchTarget)
                    .testTag("stroke_replay_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Replay,
                    contentDescription = "Replay stroke order",
                    modifier = Modifier.size(22.dp)
                )
            }

            Surface(
                onClick = onToggleStrokeNumbers,
                shape = RoundedCornerShape(12.dp),
                color = if (showStrokeNumbers) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    Color.Transparent
                },
                border = BorderStroke(
                    1.dp,
                    if (showStrokeNumbers) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                    } else {
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                    }
                ),
                modifier = Modifier
                    .size(JimiTokens.MinTouchTarget)
                    .testTag("stroke_numbers_toggle")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.FormatListNumbered,
                        contentDescription = if (showStrokeNumbers) "Hide stroke numbers" else "Show stroke numbers",
                        tint = if (showStrokeNumbers) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

/**
 * Horizontal step-by-step diagram strip showing one mini Tianzige thumbnail per stroke.
 * Tapping any step jumps to and animates that exact stroke on the main pad.
 */
@Composable
fun StrokeStepStrip(
    strokeData: HanziStrokeData,
    parsedPaths: List<Path>,
    activeStrokeIndex: Int,
    onSelectStroke: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val jimiColors = LocalJimiColors.current
    val count = strokeData.strokeCount.coerceAtMost(parsedPaths.size)
    if (count <= 0) return

    val ghostColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)
    val priorColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.58f)
    val newStrokeColor = MaterialTheme.colorScheme.primary
    val newRadicalColor = jimiColors.flameOrange

    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Text(
            text = "Step-by-step ($count ${if (count == 1) "stroke" else "strokes"})",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .testTag("stroke_step_strip")
        ) {
            for (step in 0 until count) {
                val isSelected = step == activeStrokeIndex
                val isRadical = strokeData.isRadicalStroke(step)
                val highlight = if (isRadical) newRadicalColor else newStrokeColor

                Surface(
                    onClick = { onSelectStroke(step) },
                    shape = RoundedCornerShape(12.dp),
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                    } else {
                        MaterialTheme.colorScheme.surface
                    },
                    border = BorderStroke(
                        width = if (isSelected) 2.dp else 1.dp,
                        color = if (isSelected) {
                            highlight
                        } else {
                            MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                        }
                    ),
                    modifier = Modifier
                        .size(56.dp)
                        .testTag("stroke_step_thumb_$step")
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        Canvas(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(4.dp)
                        ) {
                            drawMiniStep(
                                parsedPaths = parsedPaths,
                                count = count,
                                stepIndex = step,
                                ghostColor = ghostColor,
                                priorColor = priorColor,
                                highlightColor = highlight
                            )
                        }
                        Text(
                            text = "${step + 1}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isSelected) highlight else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(start = 5.dp, top = 2.dp)
                        )
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawMiniStep(
    parsedPaths: List<Path>,
    count: Int,
    stepIndex: Int,
    ghostColor: Color,
    priorColor: Color,
    highlightColor: Color
) {
    val side = size.minDimension
    if (side <= 0f) return
    val scaledSide = side * 0.90f
    val margin = (side - scaledSide) * 0.5f
    val scale = scaledSide / HANZI_COORD_SIDE

    withTransform({
        translate(left = margin, top = margin)
        scale(scaleX = scale, scaleY = -scale, pivot = Offset.Zero)
        translate(left = 0f, top = -HANZI_BASELINE_SHIFT)
    }) {
        for (i in 0 until count) {
            val col = when {
                i < stepIndex -> priorColor
                i == stepIndex -> highlightColor
                else -> ghostColor
            }
            drawPath(path = parsedPaths[i], color = col)
        }
    }
}
