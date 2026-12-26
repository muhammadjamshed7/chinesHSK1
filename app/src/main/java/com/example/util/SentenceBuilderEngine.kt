package com.example.util

import com.example.data.GrammarGuide
import com.example.data.GrammarStage

data class SentenceBlock(
    val id: Int,
    val text: String
)

data class SentenceBuilderQuestion(
    val id: String,
    val topicId: String,
    val topicTitle: String,
    val patternFormula: String,
    val englishPrompt: String,
    val targetSentenceHanzi: String,
    val targetPinyin: String,
    val hint: String,
    val expectedBlocks: List<String>,
    val shuffledBlocks: List<SentenceBlock>,
    val explanation: String
)

/**
 * Generates instant offline sentence-unscramble game drills aligned with HSK 1 syntax and word order.
 * Uses clean, beginner-friendly word chunks so students practice natural Chinese sentence structure.
 */
object SentenceBuilderEngine {

    private data class SeedDrill(
        val id: String,
        val topicId: String,
        val english: String,
        val pinyin: String,
        val blocks: List<String>,
        val hint: String,
        val explanation: String
    )

    private val allSeeds: List<SeedDrill> = listOf(
        // basic_svo
        SeedDrill(
            id = "svo_1",
            topicId = "basic_svo",
            english = "I eat rice.",
            pinyin = "Wǒ chī mǐfàn.",
            blocks = listOf("我", "吃", "米饭"),
            hint = "Subject + Verb + Object",
            explanation = "Keep the English order: 我 (I) + 吃 (eat) + 米饭 (rice)."
        ),
        SeedDrill(
            id = "svo_2",
            topicId = "basic_svo",
            english = "He drinks tea.",
            pinyin = "Tā hē chá.",
            blocks = listOf("他", "喝", "茶"),
            hint = "Who + Action + What",
            explanation = "Chinese verbs don't add '-s': 他 (he) + 喝 (drink) + 茶 (tea)."
        ),
        SeedDrill(
            id = "svo_3",
            topicId = "basic_svo",
            english = "I know you.",
            pinyin = "Wǒ rènshi nǐ.",
            blocks = listOf("我", "认识", "你"),
            hint = "Subject + Verb + Object",
            explanation = "我 (I) + 认识 (know) + 你 (you) follows standard SVO order."
        ),
        // shi_identity
        SeedDrill(
            id = "shi_1",
            topicId = "shi_identity",
            english = "I am a student.",
            pinyin = "Wǒ shì xuéshēng.",
            blocks = listOf("我", "是", "学生"),
            hint = "Use 是 to connect two nouns.",
            explanation = "我 (I) + 是 (am) + 学生 (student)."
        ),
        SeedDrill(
            id = "shi_2",
            topicId = "shi_identity",
            english = "He is not a doctor.",
            pinyin = "Tā bú shì yīshēng.",
            blocks = listOf("他", "不是", "医生"),
            hint = "Negate 是 with 不.",
            explanation = "他 (he) + 不是 (is not, bú shì) + 医生 (doctor)."
        ),
        SeedDrill(
            id = "shi_3",
            topicId = "shi_identity",
            english = "She is a teacher.",
            pinyin = "Tā shì lǎoshī.",
            blocks = listOf("她", "是", "老师"),
            hint = "A + 是 + Noun",
            explanation = "是 never changes for I, he, or she: 她是老师。"
        ),
        // hen_adjectives
        SeedDrill(
            id = "hen_1",
            topicId = "hen_adjectives",
            english = "I am happy.",
            pinyin = "Wǒ hěn gāoxìng.",
            blocks = listOf("我", "很", "高兴"),
            hint = "Link adjectives with 很, not 是.",
            explanation = "Put 很 before 高兴: 我很高兴。"
        ),
        SeedDrill(
            id = "hen_2",
            topicId = "hen_adjectives",
            english = "Today is cold.",
            pinyin = "Jīntiān hěn lěng.",
            blocks = listOf("今天", "很", "冷"),
            hint = "Subject + 很 + Adjective",
            explanation = "Today (今天) + 很 (linker) + cold (冷)."
        ),
        // ma_questions
        SeedDrill(
            id = "ma_1",
            topicId = "ma_questions",
            english = "Are you a teacher?",
            pinyin = "Nǐ shì lǎoshī ma?",
            blocks = listOf("你", "是", "老师", "吗"),
            hint = "Keep statement order and add 吗 at the end.",
            explanation = "Statement 你是老师 + 吗 turns it into a yes/no question."
        ),
        SeedDrill(
            id = "ma_2",
            topicId = "ma_questions",
            english = "Do you like eating apples?",
            pinyin = "Nǐ xǐhuan chī píngguǒ ma?",
            blocks = listOf("你", "喜欢", "吃", "苹果", "吗"),
            hint = "Put 吗 at the very end.",
            explanation = "你 + 喜欢 + 吃 + 苹果 + 吗？"
        ),
        // negation_bu_mei
        SeedDrill(
            id = "neg_1",
            topicId = "negation_bu_mei",
            english = "I don't drink tea.",
            pinyin = "Wǒ bù hē chá.",
            blocks = listOf("我", "不", "喝", "茶"),
            hint = "Use 不 for habits and refusals.",
            explanation = "我 + 不 (not) + 喝 (drink) + 茶 (tea)."
        ),
        SeedDrill(
            id = "neg_2",
            topicId = "negation_bu_mei",
            english = "I don't have money.",
            pinyin = "Wǒ méiyǒu qián.",
            blocks = listOf("我", "没有", "钱"),
            hint = "Always negate 有 with 没.",
            explanation = "Say 没有 (never 不有): 我没有钱。"
        ),
        SeedDrill(
            id = "neg_3",
            topicId = "negation_bu_mei",
            english = "I am not busy.",
            pinyin = "Wǒ bù máng.",
            blocks = listOf("我", "不", "忙"),
            hint = "Negate adjectives with 不.",
            explanation = "Replace 很 with 不 before an adjective: 我不忙。"
        ),
        // question_words
        SeedDrill(
            id = "qw_1",
            topicId = "question_words",
            english = "What is your name?",
            pinyin = "Nǐ jiào shénme míngzi?",
            blocks = listOf("你", "叫", "什么", "名字"),
            hint = "Question word stays where the answer goes.",
            explanation = "你 + 叫 + 什么 + 名字？ (No 吗 needed.)"
        ),
        SeedDrill(
            id = "qw_2",
            topicId = "question_words",
            english = "How much is this?",
            pinyin = "Zhège duōshao qián?",
            blocks = listOf("这个", "多少", "钱"),
            hint = "Put 多少 right before 钱.",
            explanation = "这个 (this) + 多少 (how much) + 钱 (money)."
        ),
        SeedDrill(
            id = "qw_3",
            topicId = "question_words",
            english = "Where are you going?",
            pinyin = "Nǐ qù nǎr?",
            blocks = listOf("你", "去", "哪儿"),
            hint = "Keep statement order: Answer is 我去学校.",
            explanation = "Swap the place name for 哪儿: 你去哪儿？"
        ),
        // de_possession
        SeedDrill(
            id = "de_1",
            topicId = "de_possession",
            english = "This is my book.",
            pinyin = "Zhè shì wǒ de shū.",
            blocks = listOf("这", "是", "我", "的", "书"),
            hint = "Owner + 的 + Item",
            explanation = "这 (this) + 是 (is) + 我的 (my) + 书 (book)."
        ),
        SeedDrill(
            id = "de_2",
            topicId = "de_possession",
            english = "the teacher's apple",
            pinyin = "lǎoshī de píngguǒ",
            blocks = listOf("老师", "的", "苹果"),
            hint = "Put the owner before 的.",
            explanation = "老师 (teacher) + 的 ('s) + 苹果 (apple)."
        ),
        // you_have
        SeedDrill(
            id = "you_1",
            topicId = "you_have",
            english = "I have a cat.",
            pinyin = "Wǒ yǒu māo.",
            blocks = listOf("我", "有", "猫"),
            hint = "Person + 有 + Thing",
            explanation = "我 (I) + 有 (have) + 猫 (cat)."
        ),
        SeedDrill(
            id = "you_2",
            topicId = "you_have",
            english = "How many people are in your family?",
            pinyin = "Nǐ jiā yǒu jǐ gè rén?",
            blocks = listOf("你家", "有", "几个", "人"),
            hint = "Place + 有 + Amount + Noun",
            explanation = "你家 (your home) + 有 (has) + 几个 (how many) + 人 (people)."
        ),
        // measure_words
        SeedDrill(
            id = "mw_1",
            topicId = "measure_words",
            english = "three apples",
            pinyin = "sān gè píngguǒ",
            blocks = listOf("三", "个", "苹果"),
            hint = "Number + Measure Word + Noun",
            explanation = "三 (three) + 个 (general MW) + 苹果 (apple)."
        ),
        SeedDrill(
            id = "mw_2",
            topicId = "measure_words",
            english = "two books",
            pinyin = "liǎng běn shū",
            blocks = listOf("两", "本", "书"),
            hint = "Use 两 before a measure word, and 本 for books.",
            explanation = "两 (two) + 本 (book MW) + 书 (book)."
        ),
        SeedDrill(
            id = "mw_3",
            topicId = "measure_words",
            english = "a cup of tea",
            pinyin = "yì bēi chá",
            blocks = listOf("一", "杯", "茶"),
            hint = "Number + Cup Measure Word + Drink",
            explanation = "一 (one) + 杯 (cup) + 茶 (tea)."
        ),
        // time_first
        SeedDrill(
            id = "time_1",
            topicId = "time_first",
            english = "I go to school today.",
            pinyin = "Wǒ jīntiān qù xuéxiào.",
            blocks = listOf("我", "今天", "去", "学校"),
            hint = "Put the time word BEFORE the verb.",
            explanation = "Subject (我) + Time (今天) + Verb (去) + Place (学校)."
        ),
        SeedDrill(
            id = "time_2",
            topicId = "time_first",
            english = "I read books in the evening.",
            pinyin = "Wǒ wǎnshang kàn shū.",
            blocks = listOf("我", "晚上", "看书"),
            hint = "Subject + Time + Action",
            explanation = "晚上 (evening) goes before 看书 (read books)."
        ),
        // zai_location
        SeedDrill(
            id = "zai_1",
            topicId = "zai_location",
            english = "I work at home.",
            pinyin = "Wǒ zài jiā gōngzuò.",
            blocks = listOf("我", "在家", "工作"),
            hint = "Put 在 + Place BEFORE the action verb.",
            explanation = "我 (I) + 在家 (at home) + 工作 (work)."
        ),
        SeedDrill(
            id = "zai_2",
            topicId = "zai_location",
            english = "He eats at a restaurant.",
            pinyin = "Tā zài fànguǎn chīfàn.",
            blocks = listOf("他", "在", "饭馆", "吃饭"),
            hint = "Subject + 在 + Place + Verb",
            explanation = "Location 在饭馆 comes right before the action 吃饭."
        ),
        SeedDrill(
            id = "zai_3",
            topicId = "zai_location",
            english = "I read books at school.",
            pinyin = "Wǒ zài xuéxiào kàn shū.",
            blocks = listOf("我", "在", "学校", "看书"),
            hint = "Location phrase goes BEFORE the action.",
            explanation = "在学校 (at school) sits before 看书 (read books)."
        ),
        // le_past_change
        SeedDrill(
            id = "le_1",
            topicId = "le_past_change",
            english = "I ate bread.",
            pinyin = "Wǒ chī le miànbāo.",
            blocks = listOf("我", "吃", "了", "面包"),
            hint = "Put 了 right after the action verb.",
            explanation = "吃 + 了 marks a completed action: 我吃了面包。"
        ),
        SeedDrill(
            id = "le_2",
            topicId = "le_past_change",
            english = "I didn't buy a book.",
            pinyin = "Wǒ méi mǎi shū.",
            blocks = listOf("我", "没", "买", "书"),
            hint = "Drop 了 when using 没 for past actions.",
            explanation = "Use 没 directly before 买: 我没买书。"
        )
    )

    /**
     * Returns shuffled sentence-unscramble questions. Supports filtering by a specific grammar topic
     * or by a broader GrammarStage.
     */
    fun buildSession(
        topicId: String? = null,
        stage: GrammarStage? = null,
        count: Int = 5
    ): List<SentenceBuilderQuestion> {
        val chosenSeeds = when {
            topicId != null -> {
                val matching = allSeeds.filter { it.topicId == topicId }
                val others = allSeeds.filter { it.topicId != topicId }.shuffled()
                if (matching.size >= count) matching.shuffled().take(count)
                else matching + others.take((count - matching.size).coerceAtLeast(0))
            }
            stage != null -> {
                val stageTopicIds = GrammarGuide.topics.filter { it.stage == stage }.map { it.id }.toSet()
                val matching = allSeeds.filter { it.topicId in stageTopicIds }
                val others = allSeeds.filter { it.topicId !in stageTopicIds }.shuffled()
                if (matching.size >= count) matching.shuffled().take(count)
                else matching.shuffled() + others.take((count - matching.size).coerceAtLeast(0))
            }
            else -> allSeeds.shuffled().take(count)
        }

        return chosenSeeds.map { seed ->
            val topic = GrammarGuide.byId(seed.topicId)
            val topicTitle = topic?.title ?: "HSK 1 Syntax"
            val formula = topic?.formulaParts?.joinToString(" + ") ?: seed.hint
            val targetText = seed.blocks.joinToString("")
            val rawBlocks = seed.blocks.mapIndexed { idx, txt -> SentenceBlock(id = idx, text = txt) }
            val shuffled = ensureDifferentOrder(rawBlocks)

            SentenceBuilderQuestion(
                id = seed.id,
                topicId = seed.topicId,
                topicTitle = topicTitle,
                patternFormula = formula,
                englishPrompt = seed.english,
                targetSentenceHanzi = targetText,
                targetPinyin = seed.pinyin,
                hint = seed.hint,
                expectedBlocks = seed.blocks,
                shuffledBlocks = shuffled,
                explanation = seed.explanation
            )
        }
    }

    fun availableCount(): Int = allSeeds.size

    private fun ensureDifferentOrder(blocks: List<SentenceBlock>): List<SentenceBlock> {
        if (blocks.size <= 1) return blocks
        var candidate = blocks.shuffled()
        var attempts = 0
        while (candidate.map { it.text } == blocks.map { it.text } && attempts < 6) {
            candidate = blocks.shuffled()
            attempts++
        }
        if (candidate.map { it.text } == blocks.map { it.text }) {
            candidate = blocks.reversed()
        }
        return candidate
    }
}

