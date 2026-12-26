package com.example.util

import com.example.data.GrammarGuide
import com.example.data.GrammarTopic
import com.example.data.HskWord
import com.example.data.PinyinToneParser

data class SyllableGuideItem(
    val hanziChunk: String,
    val pinyinMarked: String,
    val tone: Int,
    val toneHint: String,
    val isErhua: Boolean
)

data class WordBeginnerExplanation(
    val syllableItems: List<SyllableGuideItem>,
    val posPlainTitle: String,
    val usageExplanation: String,
    val pronunciationNotes: List<String>,
    val relatedGrammar: GrammarTopic?
)

/**
 * Generates accurate, deterministic beginner-friendly explanations for any HSK 1 word
 * directly from its existing fields — without modifying hsk1.json or calling any network API.
 */
object WordExplanationHelper {

    fun explain(word: HskWord): WordBeginnerExplanation {
        val syllables = PinyinToneParser.parseWord(word.pinyinNumeric)
        val hanziChunks = alignHanziToSyllables(word.hanzi, syllables.size)

        val syllableItems = syllables.mapIndexed { idx, syl ->
            val chunk = hanziChunks.getOrElse(idx) { "" }
            val toneHint = when (syl.tone) {
                1 -> "1st • Flat"
                2 -> "2nd • Rising"
                3 -> "3rd • Dipping"
                4 -> "4th • Falling"
                else -> "Neutral • Light"
            }
            SyllableGuideItem(
                hanziChunk = chunk,
                pinyinMarked = syl.toneMarked,
                tone = syl.tone,
                toneHint = toneHint,
                isErhua = syl.isErhua
            )
        }

        val (posTitle, usageText) = explainPartOfSpeech(word)
        val pronunciationNotes = buildPronunciationNotes(word, syllables)
        val relatedGrammar = GrammarGuide.relatedTopicForWord(
            hanzi = word.hanzi,
            partOfSpeech = word.partOfSpeech,
            unit = word.unit
        )

        return WordBeginnerExplanation(
            syllableItems = syllableItems,
            posPlainTitle = posTitle,
            usageExplanation = usageText,
            pronunciationNotes = pronunciationNotes,
            relatedGrammar = relatedGrammar
        )
    }

    /**
     * Aligns Hanzi characters to parsed pinyin syllables while keeping erhua 儿 fused
     * with its preceding character (e.g., 一点儿 -> ["一", "点儿"]).
     */
    private fun alignHanziToSyllables(hanzi: String, syllableCount: Int): List<String> {
        val clean = hanzi.trim()
        if (syllableCount <= 0 || clean.isEmpty()) return emptyList()

        val rawChunks = mutableListOf<String>()
        var i = 0
        while (i < clean.length) {
            val ch = clean[i]
            if (ch == '儿' && rawChunks.isNotEmpty() && clean.length - 1 >= syllableCount) {
                val prev = rawChunks.removeAt(rawChunks.lastIndex)
                rawChunks.add("$prev$ch")
            } else if (!ch.isWhitespace() && ch != '，' && ch != '。' && ch != '·' && ch != '/') {
                rawChunks.add(ch.toString())
            }
            i++
        }

        return if (rawChunks.size == syllableCount) {
            rawChunks
        } else {
            List(syllableCount) { idx ->
                if (idx < rawChunks.size) rawChunks[idx] else ""
            }
        }
    }

    private fun explainPartOfSpeech(word: HskWord): Pair<String, String> {
        val pos = word.partOfSpeech.lowercase()
        val unit = word.unit.lowercase()

        return when {
            pos.contains("phrase") ->
                "Ready-to-Use Phrase" to
                    "Use this whole phrase as-is in everyday conversation. No grammar changes needed."

            pos.contains("interjection") ->
                "Expression" to
                    "Used on its own as a quick spoken reaction or response."

            pos.contains("number-classifier") ->
                "Number + Counting Word" to
                    "Combines a quantity and a counting word, so you can place it right before a noun."

            pos.contains("classifier") && pos.contains("noun") ->
                "Noun / Measure Word" to
                    "Works both as a standalone thing and as a counting word between a number and a noun."

            pos.contains("classifier") ->
                "Measure Word (Counting Word)" to
                    "Goes between a number (or 这/那) and a noun: Number + ${word.hanzi} + Noun."

            pos.contains("number") ->
                "Number" to
                    "When counting objects, pair it with a measure word like 个: ${word.hanzi} + 个 + Noun."

            pos.contains("pronoun") ->
                "Pronoun" to
                    "Replaces a person, thing, or place. It stays the exact same form as subject or object."

            pos.contains("adjective") && pos.contains("verb") ->
                "Adjective / Verb" to
                    "As a description, place 很 before it (Subject + 很 + ${word.hanzi}). Never put 是 directly in front."

            pos.contains("adjective") ->
                "Adjective (Describing Word)" to
                    "Link it with 很 instead of 是: Subject + 很 + ${word.hanzi}. Negate with 不 + ${word.hanzi}."

            pos.contains("verb") && pos.contains("preposition") ->
                "Verb / Preposition" to
                    "Can act as the main verb or introduce a place/direction before another action verb."

            pos.contains("verb") ->
                "Action Word (Verb)" to
                    "No conjugation needed! Drop it right after the subject: Subject + ${word.hanzi} (+ Object)."

            pos.contains("adverb") ->
                "Adverb" to
                    "Modifies a verb or adjective, and sits right BEFORE the word it modifies."

            pos.contains("auxiliary") ->
                "Helper Word (Particle)" to
                    "Adds grammar meaning (like a question, past action, or possession) and is usually spoken softly."

            pos.contains("prefix") ->
                "Prefix" to
                    "Attaches to the front of a number or word to form a new word."

            pos.contains("suffix") ->
                "Suffix" to
                    "Attaches to the end of a word or pronoun to adjust its meaning (for example, making it plural)."

            unit.contains("time") ->
                "Time Word (Noun)" to
                    "Place time words BEFORE the verb in Chinese: Subject + ${word.hanzi} + Verb."

            unit.contains("place") ->
                "Place Word (Noun)" to
                    "Pair with 在 to say where you are or where an action happens: 在 + ${word.hanzi} (+ Verb)."

            else ->
                "Noun (Thing / Person / Concept)" to
                    "Stays the same for singular and plural. Use it with 是 (is), 有 (have), or a measure word + noun."
        }
    }

    private fun buildPronunciationNotes(
        word: HskWord,
        syllables: List<com.example.data.PinyinSyllable>
    ): List<String> {
        val notes = mutableListOf<String>()

        // Detect two consecutive 3rd tones (third-tone sandhi)
        val hasDoubleThird = syllables.zipWithNext().any { (a, b) -> a.tone == 3 && b.tone == 3 }
        if (hasDoubleThird) {
            notes.add(
                "Tone flow: When two 3rd tones sit side by side, the first glides up like a rising 2nd tone when spoken naturally."
            )
        }

        // Detect 一 tone sandhi (only if not already covered by word.tip)
        if (word.hanzi.contains("一") && syllables.size > 1 && word.tip.isNullOrBlank()) {
            notes.add(
                "Tone change on 一: It shifts to yí (2nd) before a 4th tone, and yì (4th) before 1st, 2nd, or 3rd tones."
            )
        }

        // Detect 不 tone sandhi (only if not already covered by word.tip)
        if (word.hanzi.contains("不") && syllables.size > 1 && word.tip.isNullOrBlank()) {
            val buSyllable = syllables.firstOrNull { it.baseNoTone.equals("bu", ignoreCase = true) }
            if (buSyllable?.tone == 2) {
                notes.add(
                    "Tone change on 不: Spoken as rising bú (2nd) because the syllable after it is a 4th tone."
                )
            } else if (buSyllable?.tone == 5) {
                notes.add(
                    "In this phrase, 不 is spoken lightly with a neutral tone."
                )
            }
        }

        // Detect erhua 'r'
        if (syllables.any { it.isErhua }) {
            notes.add(
                "Erhua (儿): Gently curl the tip of your tongue back at the end of the syllable — common in Beijing Mandarin."
            )
        }

        // Detect neutral tone
        if (syllables.any { it.tone == 5 }) {
            notes.add(
                "Neutral tone (·): Say the unstressed syllable short, light, and relaxed right after the previous tone."
            )
        }

        // Detect ü vowel sound
        if (word.pinyin.contains("ü") || word.pinyinNumeric.contains("ü") || word.pinyinNumeric.contains("v")) {
            notes.add(
                "Sound tip for ü: Say \"ee\" with your tongue while rounding your lips tightly like \"oo\"."
            )
        }

        return notes.distinct().take(3)
    }
}
