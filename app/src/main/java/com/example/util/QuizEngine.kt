package com.example.util

import com.example.data.HskDataset
import com.example.data.HskLesson
import com.example.data.HskWord
import com.example.data.PinyinSyllable
import com.example.data.PinyinToneParser

enum class QuizQuestionKind {
    HANZI_TO_MEANING,
    MEANING_TO_HANZI,
    LISTENING_WORD,
    LISTENING_SENTENCE,
    FILL_IN_BLANK
}

data class QuizOption(
    val id: String,
    val primaryText: String,
    val secondaryText: String? = null,
    val isHanzi: Boolean = false
)

data class QuizQuestion(
    val id: String,
    val kind: QuizQuestionKind,
    val targetWord: HskWord,
    val promptLabel: String,
    val promptMain: String,
    val promptSub: String? = null,
    val audioHanzi: String? = null,
    val options: List<QuizOption>,
    val correctOptionId: String,
    val explanation: String
)

data class TonePracticeItem(
    val word: HskWord,
    val syllables: List<PinyinSyllable>
)

object QuizEngine {

    /**
     * Builds a 5-question mixed lesson quiz with 5 distinct target words.
     * Distractors come only from the same unit or earlier lessons — never from later lessons.
     */
    fun buildLessonQuiz(dataset: HskDataset, lesson: HskLesson): List<QuizQuestion> {
        val lessonWords = dataset.wordsForLesson(lesson).distinctBy { it.id }
        val sameUnitUpToLesson = dataset.wordsInUnitUpToLesson(lesson)
        val earlierPool = dataset.wordsUpToLesson(lesson.id)

        // Primary distractors: same unit up to this lesson; fallback: earlier lessons only
        val targetWords = mutableListOf<HskWord>()
        targetWords.addAll(lessonWords.shuffled().take(5))

        // Pad up to 5 distinct questions only if a lesson has fewer than 5 words
        if (targetWords.size < 5) {
            val extrasFromUnit = sameUnitUpToLesson
                .filter { w -> targetWords.none { it.id == w.id } }
                .shuffled()
            for (w in extrasFromUnit) {
                if (targetWords.size >= 5) break
                targetWords.add(w)
            }
        }
        if (targetWords.size < 5) {
            val extrasEarlier = earlierPool
                .filter { w -> targetWords.none { it.id == w.id } }
                .shuffled()
            for (w in extrasEarlier) {
                if (targetWords.size >= 5) break
                targetWords.add(w)
            }
        }
        if (targetWords.size < 5 && lessonWords.isNotEmpty()) {
            var idx = 0
            while (targetWords.size < 5) {
                targetWords.add(lessonWords[idx % lessonWords.size])
                idx++
            }
        }

        val kinds = listOf(
            QuizQuestionKind.HANZI_TO_MEANING,
            QuizQuestionKind.MEANING_TO_HANZI,
            QuizQuestionKind.LISTENING_WORD,
            QuizQuestionKind.FILL_IN_BLANK,
            QuizQuestionKind.HANZI_TO_MEANING
        ).shuffled()

        return targetWords.mapIndexed { index, word ->
            buildQuestion(
                id = "lesson_${lesson.id}_q$index",
                kind = kinds[index % kinds.size],
                word = word,
                primaryDistractorPool = sameUnitUpToLesson,
                fallbackDistractorPool = earlierPool
            )
        }
    }

    fun buildListeningPractice(pool: List<HskWord>, count: Int = 5): List<QuizQuestion> {
        val uniquePool = pool.distinctBy { it.id }
        val source = pickTargets(uniquePool, count)
        return source.mapIndexed { idx, word ->
            val kind = if (idx % 2 == 0) QuizQuestionKind.LISTENING_WORD else QuizQuestionKind.LISTENING_SENTENCE
            buildQuestion("listen_$idx", kind, word, uniquePool, emptyList())
        }
    }

    fun buildHanziMeaningPractice(pool: List<HskWord>, count: Int = 5): List<QuizQuestion> {
        val uniquePool = pool.distinctBy { it.id }
        val source = pickTargets(uniquePool, count)
        return source.mapIndexed { idx, word ->
            val kind = if (idx % 2 == 0) QuizQuestionKind.HANZI_TO_MEANING else QuizQuestionKind.MEANING_TO_HANZI
            buildQuestion("hm_$idx", kind, word, uniquePool, emptyList())
        }
    }

    fun buildSentencePractice(pool: List<HskWord>, count: Int = 5): List<QuizQuestion> {
        val uniquePool = pool.distinctBy { it.id }
        val source = pickTargets(uniquePool, count)
        return source.mapIndexed { idx, word ->
            buildQuestion("sent_$idx", QuizQuestionKind.FILL_IN_BLANK, word, uniquePool, emptyList())
        }
    }

    fun buildTonePractice(pool: List<HskWord>, count: Int = 5): List<TonePracticeItem> {
        val uniquePool = pool.distinctBy { it.id }
        val source = pickTargets(uniquePool, count)
        return source.map { word ->
            TonePracticeItem(
                word = word,
                syllables = PinyinToneParser.parseWord(word.pinyinNumeric)
            )
        }.filter { it.syllables.isNotEmpty() }
    }

    /**
     * Builds a mistakes review session where each question explicitly targets the given
     * mistake word so prompt, options, correctOptionId, and targetWord always match.
     */
    fun buildMistakesReview(
        mistakeWords: List<HskWord>,
        distractorPool: List<HskWord>,
        count: Int = 5
    ): List<QuizQuestion> {
        val uniqueMistakes = mistakeWords.distinctBy { it.id }
        if (uniqueMistakes.isEmpty()) return emptyList()
        val fullPool = (uniqueMistakes + distractorPool).distinctBy { it.id }
        val targets = uniqueMistakes.shuffled().take(count.coerceAtLeast(1))
        return targets.mapIndexed { idx, word ->
            val kind = if (idx % 2 == 0) QuizQuestionKind.HANZI_TO_MEANING else QuizQuestionKind.MEANING_TO_HANZI
            buildQuestion(
                id = "mistake_${word.id}_$idx",
                kind = kind,
                word = word,
                primaryDistractorPool = fullPool,
                fallbackDistractorPool = emptyList()
            )
        }
    }

    private fun pickTargets(pool: List<HskWord>, count: Int): List<HskWord> {
        if (pool.isEmpty()) return emptyList()
        val picked = pool.shuffled().take(count).toMutableList()
        if (picked.size < count) {
            val repeatSource = pool.shuffled()
            var idx = 0
            while (picked.size < count) {
                picked.add(repeatSource[idx % repeatSource.size])
                idx++
            }
        }
        return picked
    }

    private fun pickDistractors(
        target: HskWord,
        primaryPool: List<HskWord>,
        fallbackPool: List<HskWord>,
        count: Int = 3
    ): List<HskWord> {
        val selected = mutableListOf<HskWord>()
        val usedIds = mutableSetOf(target.id)
        val usedHanzi = mutableSetOf(target.hanzi)
        val usedEnglish = mutableSetOf(target.english.trim().lowercase())

        fun collectFrom(source: List<HskWord>, enforceUniqueEnglish: Boolean) {
            for (candidate in source.shuffled()) {
                if (selected.size >= count) break
                val normEng = candidate.english.trim().lowercase()
                val englishOk = !enforceUniqueEnglish || normEng !in usedEnglish
                if (candidate.id !in usedIds &&
                    candidate.hanzi !in usedHanzi &&
                    englishOk
                ) {
                    selected.add(candidate)
                    usedIds.add(candidate.id)
                    usedHanzi.add(candidate.hanzi)
                    usedEnglish.add(normEng)
                }
            }
        }

        collectFrom(primaryPool, enforceUniqueEnglish = true)
        if (selected.size < count) {
            collectFrom(fallbackPool, enforceUniqueEnglish = true)
        }
        // Relax duplicate-English restriction if a small pool cannot otherwise reach 4 distinct options
        if (selected.size < count) {
            collectFrom(primaryPool, enforceUniqueEnglish = false)
        }
        if (selected.size < count) {
            collectFrom(fallbackPool, enforceUniqueEnglish = false)
        }
        return selected
    }

    private fun buildQuestion(
        id: String,
        kind: QuizQuestionKind,
        word: HskWord,
        primaryDistractorPool: List<HskWord>,
        fallbackDistractorPool: List<HskWord>
    ): QuizQuestion {
        val distractors = pickDistractors(word, primaryDistractorPool, fallbackDistractorPool, 3)
        val allChoices = (listOf(word) + distractors).shuffled()
        val explanation = "${word.hanzi} (${word.pinyin}) — ${word.english}"

        return when (kind) {
            QuizQuestionKind.HANZI_TO_MEANING -> QuizQuestion(
                id = id,
                kind = kind,
                targetWord = word,
                promptLabel = "Choose the English meaning",
                promptMain = word.hanzi,
                promptSub = null,
                audioHanzi = word.hanzi,
                options = allChoices.map { w ->
                    QuizOption(id = w.id.toString(), primaryText = w.english, isHanzi = false)
                },
                correctOptionId = word.id.toString(),
                explanation = explanation
            )

            QuizQuestionKind.MEANING_TO_HANZI -> QuizQuestion(
                id = id,
                kind = kind,
                targetWord = word,
                promptLabel = "Choose the Chinese word",
                promptMain = word.english,
                promptSub = word.partOfSpeech,
                audioHanzi = null,
                options = allChoices.map { w ->
                    QuizOption(
                        id = w.id.toString(),
                        primaryText = w.hanzi,
                        secondaryText = null,
                        isHanzi = true
                    )
                },
                correctOptionId = word.id.toString(),
                explanation = explanation
            )

            QuizQuestionKind.LISTENING_WORD -> {
                val askMeaning = (word.id % 2 == 0)
                QuizQuestion(
                    id = id,
                    kind = kind,
                    targetWord = word,
                    promptLabel = if (askMeaning) "Listen and pick the meaning" else "Listen and pick the word",
                    promptMain = "Tap to listen",
                    promptSub = null,
                    audioHanzi = word.hanzi,
                    options = allChoices.map { w ->
                        if (askMeaning) {
                            QuizOption(id = w.id.toString(), primaryText = w.english, isHanzi = false)
                        } else {
                            QuizOption(id = w.id.toString(), primaryText = w.hanzi, isHanzi = true)
                        }
                    },
                    correctOptionId = word.id.toString(),
                    explanation = explanation
                )
            }

            QuizQuestionKind.LISTENING_SENTENCE -> {
                val sentence = word.sentences.randomOrNull()
                if (sentence == null) {
                    buildQuestion(id, QuizQuestionKind.LISTENING_WORD, word, primaryDistractorPool, fallbackDistractorPool)
                } else {
                    QuizQuestion(
                        id = id,
                        kind = kind,
                        targetWord = word,
                        promptLabel = "Listen to the sentence — which word did you hear?",
                        promptMain = "Tap to play sentence",
                        promptSub = sentence.english,
                        audioHanzi = sentence.hanzi,
                        options = allChoices.map { w ->
                            QuizOption(
                                id = w.id.toString(),
                                primaryText = w.hanzi,
                                secondaryText = w.english,
                                isHanzi = true
                            )
                        },
                        correctOptionId = word.id.toString(),
                        explanation = "${sentence.hanzi} (${sentence.pinyin}) — ${word.hanzi}: ${word.english}"
                    )
                }
            }

            QuizQuestionKind.FILL_IN_BLANK -> {
                val sentence = word.sentences.firstOrNull { it.hanzi.contains(word.hanzi) }
                    ?: word.sentences.firstOrNull()
                if (sentence == null || !sentence.hanzi.contains(word.hanzi)) {
                    buildQuestion(id, QuizQuestionKind.HANZI_TO_MEANING, word, primaryDistractorPool, fallbackDistractorPool)
                } else {
                    val blanked = sentence.hanzi.replaceFirst(word.hanzi, "____")
                    QuizQuestion(
                        id = id,
                        kind = kind,
                        targetWord = word,
                        promptLabel = "Fill in the missing word",
                        promptMain = blanked,
                        promptSub = sentence.english,
                        audioHanzi = sentence.hanzi,
                        options = allChoices.map { w ->
                            QuizOption(
                                id = w.id.toString(),
                                primaryText = w.hanzi,
                                secondaryText = w.pinyin,
                                isHanzi = true
                            )
                        },
                        correctOptionId = word.id.toString(),
                        explanation = "${sentence.hanzi} — ${word.hanzi} (${word.pinyin}): ${word.english}"
                    )
                }
            }
        }
    }
}
