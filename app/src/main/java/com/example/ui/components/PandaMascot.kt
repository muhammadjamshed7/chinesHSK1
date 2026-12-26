package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class PandaMood {
    WAVING,
    HAPPY,
    ENCOURAGING,
    IDLE
}

/**
 * Original animated Panda mascot drawn in Compose Canvas.
 * Features gentle breathing, blinking eyes, waving paw (Splash/WAVING),
 * joyful bounce & happy eyes (HAPPY), and gentle encouragement tilt (ENCOURAGING).
 */
@Composable
fun PandaMascot(
    mood: PandaMood = PandaMood.IDLE,
    size: Dp = 120.dp,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "panda_anim")

    val waveAngle by transition.animateFloat(
        initialValue = -14f,
        targetValue = 18f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 650, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "paw_wave"
    )

    val bounceOffset by transition.animateFloat(
        initialValue = 0f,
        targetValue = if (mood == PandaMood.HAPPY) -10f else -3f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (mood == PandaMood.HAPPY) 450 else 1400,
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "body_bounce"
    )

    // Blink cycle: stays open most of the time, briefly closes around 0.92..1.0
    val blinkPhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3200),
            repeatMode = RepeatMode.Restart
        ),
        label = "eye_blink"
    )
    val isBlinking = blinkPhase > 0.93f

    val furDark = Color(0xFF1F2A24)
    val furCream = Color(0xFFFFFDF8)
    val furShadow = Color(0xFFEDE8DC)
    val blushPink = Color(0xFFFF9AA2)
    val bambooGreen = Color(0xFF2EA06C)
    val bambooLight = Color(0xFF66D19E)
    val starGold = Color(0xFFF59E0B)

    val desc = when (mood) {
        PandaMood.WAVING -> "Jimi panda mascot waving hello"
        PandaMood.HAPPY -> "Jimi panda mascot celebrating happily"
        PandaMood.ENCOURAGING -> "Jimi panda mascot encouraging you to keep going"
        PandaMood.IDLE -> "Jimi panda mascot"
    }

    Canvas(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = desc }
    ) {
        val w = this.size.width
        val h = this.size.height
        val cx = w * 0.5f
        val cy = h * 0.54f + (bounceOffset / 120f) * h
        val r = w * 0.34f

        // Soft ground shadow
        drawOval(
            color = Color.Black.copy(alpha = 0.08f),
            topLeft = Offset(cx - r * 0.85f, h * 0.88f),
            size = Size(r * 1.7f, h * 0.08f)
        )

        // Small rounded body
        drawOval(
            color = furDark,
            topLeft = Offset(cx - r * 0.72f, cy + r * 0.42f),
            size = Size(r * 1.44f, r * 0.92f)
        )
        drawOval(
            color = furCream,
            topLeft = Offset(cx - r * 0.52f, cy + r * 0.54f),
            size = Size(r * 1.04f, r * 0.68f)
        )

        // Left resting paw
        drawOval(
            color = furDark,
            topLeft = Offset(cx - r * 0.96f, cy + r * 0.52f),
            size = Size(r * 0.44f, r * 0.32f)
        )

        // Right paw — waves in WAVING / HAPPY mode
        val pawPivot = Offset(cx + r * 0.62f, cy + r * 0.60f)
        val angle = when (mood) {
            PandaMood.WAVING -> -42f + waveAngle
            PandaMood.HAPPY -> -52f + waveAngle * 0.8f
            else -> 12f
        }
        rotate(degrees = angle, pivot = pawPivot) {
            drawRoundRect(
                color = furDark,
                topLeft = Offset(pawPivot.x - r * 0.1f, pawPivot.y - r * 0.16f),
                size = Size(r * 0.54f, r * 0.32f),
                cornerRadius = CornerRadius(r * 0.18f, r * 0.18f)
            )
            // Cute pink paw pad when raised
            if (mood == PandaMood.WAVING || mood == PandaMood.HAPPY) {
                drawCircle(
                    color = blushPink.copy(alpha = 0.75f),
                    radius = r * 0.07f,
                    center = Offset(pawPivot.x + r * 0.28f, pawPivot.y)
                )
            }
        }

        // Head tilt for encouraging mood
        val headTilt = if (mood == PandaMood.ENCOURAGING) -6f else 0f
        rotate(degrees = headTilt, pivot = Offset(cx, cy)) {
            // Ears
            drawCircle(
                color = furDark,
                radius = r * 0.34f,
                center = Offset(cx - r * 0.74f, cy - r * 0.70f)
            )
            drawCircle(
                color = furDark,
                radius = r * 0.34f,
                center = Offset(cx + r * 0.74f, cy - r * 0.70f)
            )
            // Inner ear subtle cream dot
            drawCircle(
                color = furShadow.copy(alpha = 0.25f),
                radius = r * 0.14f,
                center = Offset(cx - r * 0.74f, cy - r * 0.70f)
            )
            drawCircle(
                color = furShadow.copy(alpha = 0.25f),
                radius = r * 0.14f,
                center = Offset(cx + r * 0.74f, cy - r * 0.70f)
            )

            // Cute bamboo leaf tucked by right ear
            val leafPath = Path().apply {
                moveTo(cx + r * 0.45f, cy - r * 0.82f)
                quadraticTo(
                    cx + r * 0.85f, cy - r * 1.28f,
                    cx + r * 1.15f, cy - r * 0.96f
                )
                quadraticTo(
                    cx + r * 0.82f, cy - r * 0.65f,
                    cx + r * 0.45f, cy - r * 0.82f
                )
                close()
            }
            drawPath(path = leafPath, color = bambooGreen)
            drawLine(
                color = bambooLight,
                start = Offset(cx + r * 0.54f, cy - r * 0.84f),
                end = Offset(cx + r * 0.98f, cy - r * 0.96f),
                strokeWidth = w * 0.018f,
                cap = StrokeCap.Round
            )

            // Main head shape (slightly wide rounded oval)
            drawOval(
                color = furShadow,
                topLeft = Offset(cx - r * 1.03f, cy - r * 0.90f),
                size = Size(r * 2.06f, r * 1.84f)
            )
            drawOval(
                color = furCream,
                topLeft = Offset(cx - r, cy - r * 0.92f),
                size = Size(r * 2f, r * 1.78f)
            )

            // Eye patches
            rotate(degrees = -14f, pivot = Offset(cx - r * 0.40f, cy - r * 0.04f)) {
                drawOval(
                    color = furDark,
                    topLeft = Offset(cx - r * 0.66f, cy - r * 0.30f),
                    size = Size(r * 0.52f, r * 0.60f)
                )
            }
            rotate(degrees = 14f, pivot = Offset(cx + r * 0.40f, cy - r * 0.04f)) {
                drawOval(
                    color = furDark,
                    topLeft = Offset(cx + r * 0.14f, cy - r * 0.30f),
                    size = Size(r * 0.52f, r * 0.60f)
                )
            }

            // Eyes
            val leftEyeCenter = Offset(cx - r * 0.38f, cy - r * 0.04f)
            val rightEyeCenter = Offset(cx + r * 0.38f, cy - r * 0.04f)

            if (mood == PandaMood.HAPPY || isBlinking) {
                // Happy smiling arcs (or soft blink)
                val arcStroke = Stroke(width = w * 0.032f, cap = StrokeCap.Round)
                val leftArc = Path().apply {
                    moveTo(leftEyeCenter.x - r * 0.13f, leftEyeCenter.y + r * 0.02f)
                    quadraticTo(
                        leftEyeCenter.x,
                        leftEyeCenter.y - if (mood == PandaMood.HAPPY) r * 0.14f else -r * 0.04f,
                        leftEyeCenter.x + r * 0.13f,
                        leftEyeCenter.y + r * 0.02f
                    )
                }
                val rightArc = Path().apply {
                    moveTo(rightEyeCenter.x - r * 0.13f, rightEyeCenter.y + r * 0.02f)
                    quadraticTo(
                        rightEyeCenter.x,
                        rightEyeCenter.y - if (mood == PandaMood.HAPPY) r * 0.14f else -r * 0.04f,
                        rightEyeCenter.x + r * 0.13f,
                        rightEyeCenter.y + r * 0.02f
                    )
                }
                drawPath(leftArc, color = Color.White, style = arcStroke)
                drawPath(rightArc, color = Color.White, style = arcStroke)
            } else {
                // Bright expressive eyes with sparkle highlight
                drawCircle(color = Color.White, radius = r * 0.13f, center = leftEyeCenter)
                drawCircle(color = Color.White, radius = r * 0.13f, center = rightEyeCenter)
                drawCircle(
                    color = furDark,
                    radius = r * 0.075f,
                    center = Offset(leftEyeCenter.x + r * 0.02f, leftEyeCenter.y)
                )
                drawCircle(
                    color = furDark,
                    radius = r * 0.075f,
                    center = Offset(rightEyeCenter.x - r * 0.02f, rightEyeCenter.y)
                )
                drawCircle(
                    color = Color.White,
                    radius = r * 0.036f,
                    center = Offset(leftEyeCenter.x + r * 0.05f, leftEyeCenter.y - r * 0.04f)
                )
                drawCircle(
                    color = Color.White,
                    radius = r * 0.036f,
                    center = Offset(rightEyeCenter.x + r * 0.02f, rightEyeCenter.y - r * 0.04f)
                )
            }

            // Rosy cheeks
            drawOval(
                color = blushPink.copy(alpha = 0.65f),
                topLeft = Offset(cx - r * 0.78f, cy + r * 0.24f),
                size = Size(r * 0.30f, r * 0.17f)
            )
            drawOval(
                color = blushPink.copy(alpha = 0.65f),
                topLeft = Offset(cx + r * 0.48f, cy + r * 0.24f),
                size = Size(r * 0.30f, r * 0.17f)
            )

            // Cute button nose
            drawOval(
                color = furDark,
                topLeft = Offset(cx - r * 0.15f, cy + r * 0.14f),
                size = Size(r * 0.30f, r * 0.19f)
            )

            // Mouth
            val mouthStroke = Stroke(width = w * 0.028f, cap = StrokeCap.Round)
            val mouthPath = Path().apply {
                if (mood == PandaMood.ENCOURAGING) {
                    moveTo(cx - r * 0.14f, cy + r * 0.44f)
                    quadraticTo(cx, cy + r * 0.38f, cx + r * 0.14f, cy + r * 0.44f)
                } else {
                    moveTo(cx - r * 0.18f, cy + r * 0.38f)
                    quadraticTo(cx - r * 0.08f, cy + r * 0.52f, cx, cy + r * 0.36f)
                    quadraticTo(cx + r * 0.08f, cy + r * 0.52f, cx + r * 0.18f, cy + r * 0.38f)
                }
            }
            drawPath(mouthPath, color = furDark, style = mouthStroke)
        }

        // Celebration sparkles in HAPPY mode
        if (mood == PandaMood.HAPPY) {
            drawCircle(
                color = starGold,
                radius = w * 0.032f,
                center = Offset(cx - r * 1.15f, cy - r * 0.75f)
            )
            drawCircle(
                color = bambooGreen,
                radius = w * 0.025f,
                center = Offset(cx + r * 1.18f, cy - r * 0.35f)
            )
            drawCircle(
                color = starGold.copy(alpha = 0.8f),
                radius = w * 0.022f,
                center = Offset(cx - r * 1.05f, cy + r * 0.15f)
            )
        }
    }
}
