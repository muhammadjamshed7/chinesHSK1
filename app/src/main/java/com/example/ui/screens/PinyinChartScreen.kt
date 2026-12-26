package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.components.JimiCard
import com.example.ui.components.SlowSpeedChip
import com.example.ui.components.SpeakerButton
import com.example.ui.components.TtsWarningBanner
import com.example.ui.theme.HanziFontFamily
import com.example.ui.theme.JimiTokens
import com.example.ui.theme.jimiBackgroundBrush
import com.example.util.FeedbackHelper
import com.example.util.TtsUiState

private enum class PinyinTab(val label: String) {
    TONES("4 Tones"),
    INITIALS("Initials"),
    FINALS("Finals")
}

private data class ToneReferenceItem(
    val toneNumber: Int,
    val title: String,
    val syllable: String,
    val sampleHanzi: String,
    val meaning: String,
    val tip: String
)

private data class SoundReferenceItem(
    val symbol: String,
    val sampleHanzi: String,
    val samplePinyin: String,
    val soundHint: String
)

private val toneItems = listOf(
    ToneReferenceItem(1, "1st Tone • High & Flat", "mā", "妈", "mom", "Keep your voice steady and high, like singing a flat note."),
    ToneReferenceItem(2, "2nd Tone • Rising", "má", "麻", "hemp", "Rise upward from middle to high, like asking \"What?\""),
    ToneReferenceItem(3, "3rd Tone • Low Dipping", "mǎ", "马", "horse", "Drop low and stay relaxed; dip up only at the end of a phrase."),
    ToneReferenceItem(4, "4th Tone • Sharp Falling", "mà", "骂", "scold", "Drop sharply from high to low, like a firm \"No!\""),
    ToneReferenceItem(5, "Neutral Tone • Light", "ma", "吗", "?", "Short, soft, and unstressed right after the previous syllable.")
)

private val initialItems = listOf(
    SoundReferenceItem("b", "八", "bā", "soft \"p\" (unasp.)"),
    SoundReferenceItem("p", "怕", "pà", "puff-of-air \"p\""),
    SoundReferenceItem("m", "妈", "mā", "\"m\" as in mom"),
    SoundReferenceItem("f", "发", "fā", "\"f\" as in fan"),
    SoundReferenceItem("d", "大", "dà", "soft \"t\" (unasp.)"),
    SoundReferenceItem("t", "他", "tā", "puff-of-air \"t\""),
    SoundReferenceItem("n", "你", "nǐ", "\"n\" as in no"),
    SoundReferenceItem("l", "来", "lái", "\"l\" as in lamp"),
    SoundReferenceItem("g", "个", "gè", "soft \"k\" (unasp.)"),
    SoundReferenceItem("k", "开", "kāi", "puff-of-air \"k\""),
    SoundReferenceItem("h", "好", "hǎo", "breathy \"h\""),
    SoundReferenceItem("j", "几", "jǐ", "\"j\" smiling lips"),
    SoundReferenceItem("q", "七", "qī", "\"ch\" smiling lips"),
    SoundReferenceItem("x", "西", "xī", "\"sh\" smiling lips"),
    SoundReferenceItem("zh", "这", "zhè", "tongue curled \"j\""),
    SoundReferenceItem("ch", "吃", "chī", "tongue curled \"ch\""),
    SoundReferenceItem("sh", "书", "shū", "tongue curled \"sh\""),
    SoundReferenceItem("r", "人", "rén", "curled soft \"r/zh\""),
    SoundReferenceItem("z", "在", "zài", "like \"ds\" in beds"),
    SoundReferenceItem("c", "菜", "cài", "like \"ts\" in cats"),
    SoundReferenceItem("s", "三", "sān", "\"s\" as in sun"),
    SoundReferenceItem("y", "一", "yī", "\"y\" as in yes"),
    SoundReferenceItem("w", "我", "wǒ", "\"w\" as in way")
)

private val finalItems = listOf(
    SoundReferenceItem("a", "啊", "ā", "\"ah\" in father"),
    SoundReferenceItem("o", "哦", "ó", "\"aw/oh\" rounded"),
    SoundReferenceItem("e", "喝", "hē", "\"uh\" relaxed throat"),
    SoundReferenceItem("i", "一", "yī", "\"ee\" in see"),
    SoundReferenceItem("u", "五", "wǔ", "\"oo\" in moon"),
    SoundReferenceItem("ü", "鱼", "yú", "\"ee\" with rounded lips"),
    SoundReferenceItem("ai", "爱", "ài", "\"eye\""),
    SoundReferenceItem("ei", "杯", "bēi", "\"ay\" in day"),
    SoundReferenceItem("ao", "好", "hǎo", "\"ow\" in cow"),
    SoundReferenceItem("ou", "有", "yǒu", "\"oh\" in go"),
    SoundReferenceItem("an", "三", "sān", "\"ahn\""),
    SoundReferenceItem("en", "人", "rén", "\"uhn\""),
    SoundReferenceItem("ang", "忙", "máng", "\"ahng\""),
    SoundReferenceItem("eng", "冷", "lěng", "\"uhng\""),
    SoundReferenceItem("ong", "中", "zhōng", "\"oong\""),
    SoundReferenceItem("er", "二", "èr", "\"are\" curled tongue")
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PinyinChartScreen(
    ttsState: TtsUiState,
    onSpeakHanzi: (String, String) -> Unit,
    onToggleSlow: () -> Unit,
    onDismissTtsWarning: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val view = LocalView.current
    var selectedTab by remember { mutableStateOf(PinyinTab.TONES) }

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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("pinyin_chart_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back"
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Pinyin & Tones",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Tap any card to hear real Mandarin audio",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                SlowSpeedChip(isSlow = ttsState.isSlowSpeed, onToggle = onToggleSlow)
            }

            if (!ttsState.warningMessage.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                TtsWarningBanner(
                    message = ttsState.warningMessage,
                    onDismiss = onDismissTtsWarning
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                PinyinTab.entries.forEach { tab ->
                    val isSelected = selectedTab == tab
                    Surface(
                        onClick = {
                            FeedbackHelper.playTap(view)
                            selectedTab = tab
                        },
                        shape = RoundedCornerShape(999.dp),
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            1.dp,
                            if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = JimiTokens.MinTouchTarget)
                            .testTag("pinyin_tab_${tab.name.lowercase()}")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            when (selectedTab) {
                PinyinTab.TONES -> {
                    LazyColumn(
                        contentPadding = PaddingValues(bottom = 28.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(toneItems, key = { it.toneNumber }) { item ->
                            val speakKey = "pinyin_tone_${item.toneNumber}"
                            ToneReferenceCard(
                                item = item,
                                isPlaying = ttsState.activeKey == speakKey,
                                onSpeak = {
                                    FeedbackHelper.playTap(view)
                                    onSpeakHanzi(item.sampleHanzi, speakKey)
                                }
                            )
                        }
                        item {
                            JimiCard(contentPadding = 16.dp) {
                                Text(
                                    text = "Quick tone-change rules",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "• Two 3rd tones together: the first glides up like a 2nd tone (你好 sounds like ní hǎo).\n" +
                                        "• 不 (bù) turns into rising bú before a 4th tone (不是 = bú shì).\n" +
                                        "• 一 (yī) shifts to yí before 4th tones and yì before 1st/2nd/3rd tones.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                PinyinTab.INITIALS -> {
                    LazyColumn(
                        contentPadding = PaddingValues(bottom = 28.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        item {
                            Text(
                                text = "Mandarin consonant sounds (initials)",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )
                        }
                        item {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                initialItems.forEach { item ->
                                    val speakKey = "pinyin_init_${item.symbol}"
                                    SoundTileCard(
                                        item = item,
                                        isPlaying = ttsState.activeKey == speakKey,
                                        onClick = {
                                            FeedbackHelper.playTap(view)
                                            onSpeakHanzi(item.sampleHanzi, speakKey)
                                        },
                                        modifier = Modifier.widthIn(min = 104.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                PinyinTab.FINALS -> {
                    LazyColumn(
                        contentPadding = PaddingValues(bottom = 28.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        item {
                            Text(
                                text = "Key HSK 1 vowel sounds (finals)",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )
                        }
                        item {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                finalItems.forEach { item ->
                                    val speakKey = "pinyin_final_${item.symbol}"
                                    SoundTileCard(
                                        item = item,
                                        isPlaying = ttsState.activeKey == speakKey,
                                        onClick = {
                                            FeedbackHelper.playTap(view)
                                            onSpeakHanzi(item.sampleHanzi, speakKey)
                                        },
                                        modifier = Modifier.widthIn(min = 104.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ToneReferenceCard(
    item: ToneReferenceItem,
    isPlaying: Boolean,
    onSpeak: () -> Unit
) {
    val accent = when (item.toneNumber) {
        1 -> MaterialTheme.colorScheme.primary
        2 -> MaterialTheme.colorScheme.secondary
        3 -> MaterialTheme.colorScheme.tertiary
        4 -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    JimiCard(
        onClick = onSpeak,
        contentPadding = 16.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("pinyin_tone_card_${item.toneNumber}")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            ToneContourCanvas(
                toneNumber = item.toneNumber,
                lineColor = accent,
                guideColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                modifier = Modifier.size(width = 68.dp, height = 52.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.labelMedium,
                    color = accent,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = item.sampleHanzi,
                        fontFamily = HanziFontFamily,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${item.syllable} (${item.meaning})",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 2.dp)
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = item.tip,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            SpeakerButton(
                isPlaying = isPlaying,
                onClick = onSpeak,
                contentDesc = "Hear ${item.title}"
            )
        }
    }
}

@Composable
private fun ToneContourCanvas(
    toneNumber: Int,
    lineColor: Color,
    guideColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val pad = 8f
        val left = pad
        val right = w - pad
        val top = pad
        val bottom = h - pad
        val mid = (top + bottom) / 2f

        // subtle horizontal pitch guides
        drawLine(guideColor, Offset(left, top), Offset(right, top), strokeWidth = 2f)
        drawLine(guideColor, Offset(left, mid), Offset(right, mid), strokeWidth = 2f)
        drawLine(guideColor, Offset(left, bottom), Offset(right, bottom), strokeWidth = 2f)

        val stroke = Stroke(width = 7f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        when (toneNumber) {
            1 -> drawLine(lineColor, Offset(left, top + 6f), Offset(right, top + 6f), strokeWidth = 7f, cap = StrokeCap.Round)
            2 -> drawLine(lineColor, Offset(left, mid + 6f), Offset(right, top + 6f), strokeWidth = 7f, cap = StrokeCap.Round)
            3 -> {
                val p = Path().apply {
                    moveTo(left, mid)
                    quadraticTo(w * 0.45f, bottom + 2f, right, mid - 6f)
                }
                drawPath(p, color = lineColor, style = stroke)
            }
            4 -> drawLine(lineColor, Offset(left, top + 4f), Offset(right, bottom - 4f), strokeWidth = 7f, cap = StrokeCap.Round)
            else -> drawCircle(lineColor, radius = 9f, center = Offset(w / 2f, mid + 4f))
        }
    }
}

@Composable
private fun SoundTileCard(
    item: SoundReferenceItem,
    isPlaying: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = if (isPlaying) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surface
        },
        border = BorderStroke(
            1.dp,
            if (isPlaying) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
            }
        ),
        modifier = modifier
            .heightIn(min = 84.dp)
            .testTag("pinyin_sound_${item.symbol}")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = item.symbol,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                    contentDescription = null,
                    tint = if (isPlaying) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
            }
            Text(
                text = "${item.sampleHanzi}  ${item.samplePinyin}",
                fontFamily = HanziFontFamily,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = item.soundHint,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
