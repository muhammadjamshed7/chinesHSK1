package com.example.data

data class HskMeta(
    val standard: String,
    val wordCount: Int,
    val sentencesPerWord: Int,
    val lessonCount: Int,
    val unitCount: Int,
    val units: List<String>,
    val note: String = "",
    val order: String = "",
    val fields: String
)

data class HskSentence(
    val hanzi: String,
    val pinyin: String,
    val english: String
)

data class HskWord(
    val id: Int,
    val order: Int,
    val hanzi: String,
    val pinyin: String,
    val pinyinNumeric: String,
    val pinyinPlain: String,
    val partOfSpeech: String,
    val english: String,
    val unit: String,
    val lesson: String,
    val sentences: List<HskSentence>,
    val tip: String? = null
)

data class HskLesson(
    val id: String,
    val order: Int,
    val unit: String,
    val title: String,
    val goal: String,
    val wordIds: List<Int>
)

data class HskUnitGroup(
    val unitIndex: Int,
    val unitName: String,
    val lessons: List<HskLesson>
)

data class HskDataset(
    val meta: HskMeta,
    val lessons: List<HskLesson>,
    val words: List<HskWord>,
    val wordById: Map<Int, HskWord>,
    val unitGroups: List<HskUnitGroup>,
    val lessonIndexById: Map<String, Int>
) {
    fun wordsForLesson(lesson: HskLesson): List<HskWord> =
        lesson.wordIds.mapNotNull { wordById[it] }

    fun wordsInUnit(unitName: String): List<HskWord> =
        lessons.filter { it.unit == unitName }
            .flatMap { wordsForLesson(it) }
            .distinctBy { it.id }

    fun wordsInUnitUpToLesson(lesson: HskLesson): List<HskWord> =
        lessons.filter { it.unit == lesson.unit && it.order <= lesson.order }
            .flatMap { wordsForLesson(it) }
            .distinctBy { it.id }

    fun wordsUpToLesson(lessonId: String): List<HskWord> {
        val idx = lessonIndexById[lessonId] ?: 0
        return lessons.take(idx + 1)
            .flatMap { wordsForLesson(it) }
            .distinctBy { it.id }
    }
}

data class PinyinSyllable(
    val rawNumeric: String,
    val baseNoTone: String,
    val tone: Int, // 1, 2, 3, 4, or 5 (neutral)
    val toneMarked: String,
    val isErhua: Boolean
)

/**
 * Safely parses pinyinNumeric tokens (including erhua such as "wanr2", "dianr3", "tiaor2", "nar3", "zher4")
 * into structured syllables with accurate tone marks and tone numbers. Never crashes on malformed tokens.
 */
object PinyinToneParser {
    private val toneMap = mapOf(
        'a' to charArrayOf('a', 'ā', 'á', 'ǎ', 'à', 'a'),
        'e' to charArrayOf('e', 'ē', 'é', 'ě', 'è', 'e'),
        'i' to charArrayOf('i', 'ī', 'í', 'ǐ', 'ì', 'i'),
        'o' to charArrayOf('o', 'ō', 'ó', 'ǒ', 'ò', 'o'),
        'u' to charArrayOf('u', 'ū', 'ú', 'ǔ', 'ù', 'u'),
        'ü' to charArrayOf('ü', 'ǖ', 'ǘ', 'ǚ', 'ǜ', 'ü')
    )

    fun parseWord(pinyinNumeric: String): List<PinyinSyllable> {
        val tokens = pinyinNumeric.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        if (tokens.isEmpty()) return emptyList()
        return tokens.map { parseToken(it) }
    }

    fun parseToken(token: String): PinyinSyllable {
        val cleaned = token.trim()
        val lastChar = cleaned.lastOrNull()
        val tone = if (lastChar != null && lastChar in '1'..'5') {
            lastChar.digitToInt()
        } else {
            5
        }
        val rawBase = if (lastChar != null && lastChar in '1'..'5') {
            cleaned.dropLast(1)
        } else {
            cleaned
        }.replace("u:", "ü")
            .replace("U:", "Ü")
            .replace("v", "ü")
            .replace("V", "Ü")

        val isErhua = rawBase.length > 2 && rawBase.endsWith("r", ignoreCase = true) &&
            !rawBase.equals("er", ignoreCase = true)

        val marked = applyToneMark(rawBase, tone)
        return PinyinSyllable(
            rawNumeric = cleaned,
            baseNoTone = rawBase,
            tone = tone,
            toneMarked = marked,
            isErhua = isErhua
        )
    }

    private fun applyToneMark(syllable: String, tone: Int): String {
        if (syllable.isEmpty() || tone !in 1..4) return syllable
        val lower = syllable.lowercase()

        // Strip trailing erhua 'r' only when locating vowel, preserve it at the end
        val coreLength = if (lower.length > 2 && lower.endsWith("r") && lower != "er") {
            lower.length - 1
        } else {
            lower.length
        }
        val core = lower.substring(0, coreLength)

        // Standard Hanyu Pinyin tone placement rules:
        // 1. 'a' or 'e' always takes the tone mark.
        // 2. In "ou", 'o' takes the mark.
        // 3. Otherwise, the last vowel (i, u, ü, o) takes the mark.
        val targetIdx = when {
            core.indexOf('a') >= 0 -> core.indexOf('a')
            core.indexOf('e') >= 0 -> core.indexOf('e')
            core.contains("ou") -> core.indexOf('o')
            else -> {
                var lastVowel = -1
                for (i in core.indices) {
                    if (core[i] in toneMap.keys) {
                        lastVowel = i
                    }
                }
                lastVowel
            }
        }

        if (targetIdx < 0 || targetIdx >= syllable.length) return syllable
        val vowel = syllable[targetIdx].lowercaseChar()
        val replacement = toneMap[vowel]?.getOrNull(tone) ?: return syllable
        val finalChar = if (syllable[targetIdx].isUpperCase()) replacement.uppercaseChar() else replacement
        return buildString(syllable.length) {
            append(syllable, 0, targetIdx)
            append(finalChar)
            append(syllable, targetIdx + 1, syllable.length)
        }
    }

    fun toneLabel(tone: Int): String = when (tone) {
        1 -> "1st (flat ¯)"
        2 -> "2nd (rising ˊ)"
        3 -> "3rd (dipping ˇ)"
        4 -> "4th (falling ˋ)"
        else -> "Neutral (·)"
    }

    fun toneShortLabel(tone: Int): String = when (tone) {
        1 -> "1 ¯"
        2 -> "2 ˊ"
        3 -> "3 ˇ"
        4 -> "4 ˋ"
        else -> "5 ·"
    }
}
