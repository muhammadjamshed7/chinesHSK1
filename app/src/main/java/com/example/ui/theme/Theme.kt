package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private val JimiLightColorScheme = lightColorScheme(
    primary = BambooPrimaryLight,
    onPrimary = BambooOnPrimaryLight,
    primaryContainer = BambooPrimaryContainerLight,
    onPrimaryContainer = BambooOnPrimaryContainerLight,
    secondary = JadeSecondaryLight,
    onSecondary = JadeOnSecondaryLight,
    secondaryContainer = JadeSecondaryContainerLight,
    onSecondaryContainer = JadeOnSecondaryContainerLight,
    tertiary = AmberTertiaryLight,
    onTertiary = AmberOnTertiaryLight,
    tertiaryContainer = AmberTertiaryContainerLight,
    onTertiaryContainer = AmberOnTertiaryContainerLight,
    background = BackgroundLight,
    onBackground = OnSurfaceLight,
    surface = SurfaceLight,
    onSurface = OnSurfaceLight,
    surfaceVariant = SurfaceVariantLight,
    onSurfaceVariant = OnSurfaceVariantLight,
    outline = OutlineLight,
    error = WrongRedLight,
    onError = Color.White,
    errorContainer = WrongRedBgLight,
    onErrorContainer = Color(0xFF7F1D1D)
)

private val JimiDarkColorScheme = darkColorScheme(
    primary = BambooPrimaryDark,
    onPrimary = BambooOnPrimaryDark,
    primaryContainer = BambooPrimaryContainerDark,
    onPrimaryContainer = BambooOnPrimaryContainerDark,
    secondary = JadeSecondaryDark,
    onSecondary = JadeOnSecondaryDark,
    secondaryContainer = JadeSecondaryContainerDark,
    onSecondaryContainer = JadeOnSecondaryContainerDark,
    tertiary = AmberTertiaryDark,
    onTertiary = AmberOnTertiaryDark,
    tertiaryContainer = AmberTertiaryContainerDark,
    onTertiaryContainer = AmberOnTertiaryContainerDark,
    background = BackgroundDark,
    onBackground = OnSurfaceDark,
    surface = SurfaceDark,
    onSurface = OnSurfaceDark,
    surfaceVariant = SurfaceVariantDark,
    onSurfaceVariant = OnSurfaceVariantDark,
    outline = OutlineDark,
    error = WrongRedDark,
    onError = Color(0xFF450A0A),
    errorContainer = WrongRedBgDark,
    onErrorContainer = Color(0xFFFECACA)
)

val JimiShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Immutable
data class JimiExtendedColors(
    val isDark: Boolean,
    val backgroundGradient: List<Color>,
    val correct: Color,
    val correctBg: Color,
    val wrong: Color,
    val wrongBg: Color,
    val starGold: Color,
    val flameOrange: Color,
    val lockedNode: Color
)

val LocalJimiColors = staticCompositionLocalOf {
    JimiExtendedColors(
        isDark = false,
        backgroundGradient = listOf(
            BackgroundGradientTopLight,
            BackgroundGradientMidLight,
            BackgroundGradientBottomLight
        ),
        correct = CorrectGreenLight,
        correctBg = CorrectGreenBgLight,
        wrong = WrongRedLight,
        wrongBg = WrongRedBgLight,
        starGold = StarGold,
        flameOrange = FlameOrange,
        lockedNode = LockedGreyLight
    )
}

object JimiTokens {
    val CardRadius: Dp = 24.dp
    val ButtonRadius: Dp = 16.dp
    val ScreenPadding: Dp = 16.dp
    val CardPadding: Dp = 20.dp
    val SectionSpacing: Dp = 16.dp
    val ItemSpacing: Dp = 12.dp
    val MinTouchTarget: Dp = 48.dp
    val MaxContentWidth: Dp = 600.dp
}

@Composable
fun JimiTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) JimiDarkColorScheme else JimiLightColorScheme
    val extendedColors = if (darkTheme) {
        JimiExtendedColors(
            isDark = true,
            backgroundGradient = listOf(
                BackgroundGradientTopDark,
                BackgroundGradientMidDark,
                BackgroundGradientBottomDark
            ),
            correct = CorrectGreenDark,
            correctBg = CorrectGreenBgDark,
            wrong = WrongRedDark,
            wrongBg = WrongRedBgDark,
            starGold = StarGold,
            flameOrange = FlameOrange,
            lockedNode = LockedGreyDark
        )
    } else {
        JimiExtendedColors(
            isDark = false,
            backgroundGradient = listOf(
                BackgroundGradientTopLight,
                BackgroundGradientMidLight,
                BackgroundGradientBottomLight
            ),
            correct = CorrectGreenLight,
            correctBg = CorrectGreenBgLight,
            wrong = WrongRedLight,
            wrongBg = WrongRedBgLight,
            starGold = StarGold,
            flameOrange = FlameOrange,
            lockedNode = LockedGreyLight
        )
    }

    CompositionLocalProvider(LocalJimiColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = JimiTypography,
            shapes = JimiShapes,
            content = content
        )
    }
}

@Composable
fun jimiBackgroundBrush(): Brush {
    val colors = LocalJimiColors.current.backgroundGradient
    return Brush.verticalGradient(colors = colors)
}
