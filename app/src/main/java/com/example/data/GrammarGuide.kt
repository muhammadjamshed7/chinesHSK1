package com.example.data

enum class GrammarStage(val label: String, val shortLabel: String) {
    FIRST_SENTENCES("First Sentences", "Sentences"),
    QUESTIONS_NEGATIVES("Questions & Negatives", "Questions"),
    BUILDING_BLOCKS("Everyday Building Blocks", "Basics"),
    TIME_PLACE("Time, Place & Actions", "Time & Place")
}

data class GrammarExample(
    val hanzi: String,
    val pinyin: String,
    val english: String,
    val breakdown: String
)

data class GrammarQuickCheck(
    val prompt: String,
    val options: List<String>,
    val correctIndex: Int,
    val explanation: String
)

data class GrammarTopic(
    val id: String,
    val order: Int,
    val stage: GrammarStage,
    val title: String,
    val keyWordHanzi: String,
    val keyWordPinyin: String,
    val summary: String,
    val formulaParts: List<String>,
    val explanation: String,
    val quickRules: List<String>,
    val examples: List<GrammarExample>,
    val avoidExample: String,
    val betterExample: String,
    val mistakeNote: String,
    val quickCheck: GrammarQuickCheck
)

/**
 * Curated offline beginner grammar guide tailored for absolute beginners learning HSK 1 Mandarin.
 * Separate from hsk1.json so the vocabulary dataset stays untouched.
 */
object GrammarGuide {

    val topics: List<GrammarTopic> = listOf(
        GrammarTopic(
            id = "basic_svo",
            order = 1,
            stage = GrammarStage.FIRST_SENTENCES,
            title = "Basic Sentence Order",
            keyWordHanzi = "我吃米饭",
            keyWordPinyin = "wǒ chī mǐfàn",
            summary = "Build simple sentences just like English: Subject + Verb + Object.",
            formulaParts = listOf("Subject", "Verb", "Object"),
            explanation = "Good news for beginners: Chinese has no verb endings, no 'am/is/are' changes, and no plural '-s'. You simply line up Who + Action + What.",
            quickRules = listOf(
                "One verb form works for everyone: 我吃 (I eat), 他吃 (he eats), 我们吃 (we eat).",
                "Nouns stay the same whether singular or plural.",
                "Context or time words show when something happens."
            ),
            examples = listOf(
                GrammarExample(
                    hanzi = "我吃米饭。",
                    pinyin = "Wǒ chī mǐfàn.",
                    english = "I eat rice.",
                    breakdown = "我 (I) + 吃 (eat) + 米饭 (rice)"
                ),
                GrammarExample(
                    hanzi = "他喝茶。",
                    pinyin = "Tā hē chá.",
                    english = "He drinks tea.",
                    breakdown = "他 (he) + 喝 (drink) + 茶 (tea)"
                ),
                GrammarExample(
                    hanzi = "我认识你。",
                    pinyin = "Wǒ rènshi nǐ.",
                    english = "I know you.",
                    breakdown = "我 (I) + 认识 (know) + 你 (you)"
                )
            ),
            avoidExample = "我米饭吃",
            betterExample = "我吃米饭",
            mistakeNote = "Keep the verb before the object, just like in English.",
            quickCheck = GrammarQuickCheck(
                prompt = "How do you say \"She drinks water\"?",
                options = listOf("她水喝", "她喝水", "喝她水"),
                correctIndex = 1,
                explanation = "Follow Subject (她) + Verb (喝) + Object (水): 她喝水。"
            )
        ),
        GrammarTopic(
            id = "shi_identity",
            order = 2,
            stage = GrammarStage.FIRST_SENTENCES,
            title = "Using 是 (to be)",
            keyWordHanzi = "是",
            keyWordPinyin = "shì",
            summary = "Link two nouns to say what someone or something is.",
            formulaParts = listOf("A", "是", "Noun"),
            explanation = "是 works like 'am / is / are' only when connecting two nouns (or a pronoun and a noun). It never changes form for I, you, or they.",
            quickRules = listOf(
                "Use 是 for identity, jobs, and naming things: 我是学生。",
                "Negate 是 with 不 (pronounced bú before 4th-tone shì): 不是。",
                "Do not put 是 before adjectives like 好 or 忙 — use 很 instead."
            ),
            examples = listOf(
                GrammarExample(
                    hanzi = "我是学生。",
                    pinyin = "Wǒ shì xuéshēng.",
                    english = "I am a student.",
                    breakdown = "我 (I) + 是 (am) + 学生 (student)"
                ),
                GrammarExample(
                    hanzi = "她是老师。",
                    pinyin = "Tā shì lǎoshī.",
                    english = "She is a teacher.",
                    breakdown = "她 (she) + 是 (is) + 老师 (teacher)"
                ),
                GrammarExample(
                    hanzi = "他不是医生。",
                    pinyin = "Tā bú shì yīshēng.",
                    english = "He is not a doctor.",
                    breakdown = "他 (he) + 不是 (is not) + 医生 (doctor)"
                )
            ),
            avoidExample = "我是忙。",
            betterExample = "我很忙。",
            mistakeNote = "Never use 是 before an adjective like 忙 (busy) or 好 (good).",
            quickCheck = GrammarQuickCheck(
                prompt = "Pick the correct sentence for \"This is a book\":",
                options = listOf("这是书。", "这很书。", "这有书。"),
                correctIndex = 0,
                explanation = "书 (book) is a noun, so use 是 to link 这 (this) and 书 (book)."
            )
        ),
        GrammarTopic(
            id = "hen_adjectives",
            order = 3,
            stage = GrammarStage.FIRST_SENTENCES,
            title = "Describing with 很",
            keyWordHanzi = "很",
            keyWordPinyin = "hěn",
            summary = "Link a subject and an adjective naturally without using 是.",
            formulaParts = listOf("Subject", "很", "Adjective"),
            explanation = "Chinese adjectives act almost like verbs. When you make a simple neutral description, put 很 before the adjective. It often does NOT mean strongly 'very' — it just makes the sentence sound natural.",
            quickRules = listOf(
                "Say 我很高兴 (I am happy), not 我是高兴.",
                "To make it negative, replace 很 with 不: 不忙 (not busy).",
                "Other degree words like 太 (too) or 真 (really) can take the same spot."
            ),
            examples = listOf(
                GrammarExample(
                    hanzi = "我很高兴。",
                    pinyin = "Wǒ hěn gāoxìng.",
                    english = "I am happy.",
                    breakdown = "我 (I) + 很 (linker) + 高兴 (happy)"
                ),
                GrammarExample(
                    hanzi = "今天很冷。",
                    pinyin = "Jīntiān hěn lěng.",
                    english = "Today is cold.",
                    breakdown = "今天 (today) + 很 (linker) + 冷 (cold)"
                ),
                GrammarExample(
                    hanzi = "我不忙。",
                    pinyin = "Wǒ bù máng.",
                    english = "I am not busy.",
                    breakdown = "我 (I) + 不 (not) + 忙 (busy)"
                )
            ),
            avoidExample = "今天是冷。",
            betterExample = "今天很冷。",
            mistakeNote = "Replace 是 with 很 whenever the word after it describes a feeling, size, or weather.",
            quickCheck = GrammarQuickCheck(
                prompt = "How do you say \"He is tall\" (高 = tall)?",
                options = listOf("他是高。", "他很高。", "他高吗。"),
                correctIndex = 1,
                explanation = "高 is an adjective, so link it with 很: 他很高。"
            )
        ),
        GrammarTopic(
            id = "ma_questions",
            order = 4,
            stage = GrammarStage.QUESTIONS_NEGATIVES,
            title = "Yes/No Questions with 吗",
            keyWordHanzi = "吗",
            keyWordPinyin = "ma",
            summary = "Turn any statement into a question by adding 吗 at the end.",
            formulaParts = listOf("Statement", "吗", "?"),
            explanation = "This is the easiest rule in Chinese! Do not swap word order or add 'do/does'. Keep the exact same statement and place the neutral-tone particle 吗 at the end.",
            quickRules = listOf(
                "Say 吗 softly and quickly (neutral tone).",
                "Answer by repeating the verb: 是 / 不是, or 忙 / 不忙.",
                "Never use 吗 together with question words like 什么 or 谁."
            ),
            examples = listOf(
                GrammarExample(
                    hanzi = "你好吗？",
                    pinyin = "Nǐ hǎo ma?",
                    english = "How are you?",
                    breakdown = "你好 (you good) + 吗 (question particle)"
                ),
                GrammarExample(
                    hanzi = "你是老师吗？",
                    pinyin = "Nǐ shì lǎoshī ma?",
                    english = "Are you a teacher?",
                    breakdown = "你是老师 (you are teacher) + 吗 (?)"
                ),
                GrammarExample(
                    hanzi = "你喜欢吃苹果吗？",
                    pinyin = "Nǐ xǐhuan chī píngguǒ ma?",
                    english = "Do you like eating apples?",
                    breakdown = "你喜欢吃苹果 + 吗 (?)"
                )
            ),
            avoidExample = "你叫什么名字吗？",
            betterExample = "你叫什么名字？",
            mistakeNote = "Do not add 吗 if the sentence already has a question word like 什么 (what) or 哪儿 (where).",
            quickCheck = GrammarQuickCheck(
                prompt = "Turn \"你忙\" (You are busy) into a yes/no question:",
                options = listOf("忙你？", "你忙吗？", "吗你忙？"),
                correctIndex = 1,
                explanation = "Keep the sentence order unchanged and add 吗 at the end: 你忙吗？"
            )
        ),
        GrammarTopic(
            id = "negation_bu_mei",
            order = 5,
            stage = GrammarStage.QUESTIONS_NEGATIVES,
            title = "Saying \"No\": 不 vs 没",
            keyWordHanzi = "不 / 没",
            keyWordPinyin = "bù / méi",
            summary = "Know instantly when to use 不 and when to use 没.",
            formulaParts = listOf("不 + Present/Habit", "没 + Past / 有"),
            explanation = "Chinese has two main words for 'not'. Use 不 for present facts, habits, adjectives, and future plans. Use 没 (or 没有) for 'do not have' and actions that did not happen in the past.",
            quickRules = listOf(
                "Always negate 有 (have) with 没 -> 没有. Never say 不有.",
                "Tone rule: 不 (bù) changes to rising bú before a 4th-tone word like 是 (bú shì).",
                "For adjectives (忙, 冷, 好) and 是, always use 不."
            ),
            examples = listOf(
                GrammarExample(
                    hanzi = "我不喝茶。",
                    pinyin = "Wǒ bù hē chá.",
                    english = "I don't drink tea.",
                    breakdown = "不 for a general habit or refusal"
                ),
                GrammarExample(
                    hanzi = "我没有钱。",
                    pinyin = "Wǒ méiyǒu qián.",
                    english = "I don't have money.",
                    breakdown = "Always 没 + 有 for 'don't have'"
                ),
                GrammarExample(
                    hanzi = "昨天我没去。",
                    pinyin = "Zuótiān wǒ méi qù.",
                    english = "I didn't go yesterday.",
                    breakdown = "没 for a past action that didn't happen"
                )
            ),
            avoidExample = "我不有时间。",
            betterExample = "我没有时间。",
            mistakeNote = "Never put 不 directly in front of 有.",
            quickCheck = GrammarQuickCheck(
                prompt = "Choose the right word: \"I don't have a book\" — 我___有书。",
                options = listOf("不", "没", "吗"),
                correctIndex = 1,
                explanation = "Always negate 有 with 没: 我没有书。"
            )
        ),
        GrammarTopic(
            id = "question_words",
            order = 6,
            stage = GrammarStage.QUESTIONS_NEGATIVES,
            title = "Question Words Stay in Place",
            keyWordHanzi = "什么 / 谁",
            keyWordPinyin = "shénme / shéi",
            summary = "Put the question word right where the answer goes.",
            formulaParts = listOf("Keep Statement Order", "Swap Answer → Question Word"),
            explanation = "Unlike English, you do NOT move 'what', 'who', or 'where' to the front of the sentence. Just replace the missing piece of information in the answer sentence.",
            quickRules = listOf(
                "什么 (what) • 谁 (who) • 哪儿 (where) • 几 (how many, small) • 多少 (how many/much).",
                "Answer pattern: 他是[老师] → Question: 他是[谁]?",
                "No 吗 is needed at the end of these questions."
            ),
            examples = listOf(
                GrammarExample(
                    hanzi = "你叫什么名字？",
                    pinyin = "Nǐ jiào shénme míngzi?",
                    english = "What is your name?",
                    breakdown = "Answer: 我叫[小王]。"
                ),
                GrammarExample(
                    hanzi = "他是谁？",
                    pinyin = "Tā shì shéi?",
                    english = "Who is he?",
                    breakdown = "Answer: 他是[老师]。"
                ),
                GrammarExample(
                    hanzi = "你去哪儿？",
                    pinyin = "Nǐ qù nǎr?",
                    english = "Where are you going?",
                    breakdown = "Answer: 我去[学校]。"
                ),
                GrammarExample(
                    hanzi = "这个多少钱？",
                    pinyin = "Zhège duōshao qián?",
                    english = "How much is this?",
                    breakdown = "这个 (this) + 多少 (how much) + 钱 (money)"
                )
            ),
            avoidExample = "什么你吃？",
            betterExample = "你吃什么？",
            mistakeNote = "Place 什么 after the verb 吃, right where the food name goes.",
            quickCheck = GrammarQuickCheck(
                prompt = "How do you ask \"What do you want to buy?\"",
                options = listOf("什么你想买？", "你想买什么？", "你想买什么吗？"),
                correctIndex = 1,
                explanation = "Keep 什么 in the object slot after 买, and do not add 吗."
            )
        ),
        GrammarTopic(
            id = "de_possession",
            order = 7,
            stage = GrammarStage.BUILDING_BLOCKS,
            title = "Ownership with 的",
            keyWordHanzi = "的",
            keyWordPinyin = "de",
            summary = "Connect owners or descriptions to a noun — like English 's.",
            formulaParts = listOf("Owner / Description", "的", "Noun"),
            explanation = "Put 的 right after the owner to show possession. It turns 我 (I) into 我的 (my), 你 (you) into 你的 (your), and 老师 (teacher) into 老师的 (teacher's).",
            quickRules = listOf(
                "Pronouns become possessive: 我的, 你的, 他的, 我们的.",
                "With close family or home, 的 is often dropped: 我妈妈 (my mom), 我家 (my home).",
                "的 is light and neutral-toned."
            ),
            examples = listOf(
                GrammarExample(
                    hanzi = "这是我的书。",
                    pinyin = "Zhè shì wǒ de shū.",
                    english = "This is my book.",
                    breakdown = "我 (I) + 的 ('s) + 书 (book)"
                ),
                GrammarExample(
                    hanzi = "老师的苹果",
                    pinyin = "lǎoshī de píngguǒ",
                    english = "the teacher's apple",
                    breakdown = "老师 (teacher) + 的 ('s) + 苹果 (apple)"
                ),
                GrammarExample(
                    hanzi = "他是我朋友。",
                    pinyin = "Tā shì wǒ péngyou.",
                    english = "He is my friend.",
                    breakdown = "的 can be dropped for close relationships"
                )
            ),
            avoidExample = "书的我",
            betterExample = "我的书",
            mistakeNote = "Always put the owner BEFORE 的 and the owned item AFTER 的.",
            quickCheck = GrammarQuickCheck(
                prompt = "How do you say \"teacher's name\"?",
                options = listOf("名字的老师", "老师的名字", "老师是名字"),
                correctIndex = 1,
                explanation = "Owner (老师) + 的 + Thing (名字): 老师的名字。"
            )
        ),
        GrammarTopic(
            id = "you_have",
            order = 8,
            stage = GrammarStage.BUILDING_BLOCKS,
            title = "Have & Exist with 有",
            keyWordHanzi = "有",
            keyWordPinyin = "yǒu",
            summary = "Talk about what you own or what is in a place.",
            formulaParts = listOf("Person / Place", "有", "Thing"),
            explanation = "有 means 'to have' after a person, and 'there is / there are' after a place. Remember its partner: to say 'don't have', ALWAYS say 没有.",
            quickRules = listOf(
                "Person + 有: 我有书 (I have a book).",
                "Place + 有: 这儿有人 (There is someone here).",
                "Negative: 没有 (never 不有)."
            ),
            examples = listOf(
                GrammarExample(
                    hanzi = "我有猫。",
                    pinyin = "Wǒ yǒu māo.",
                    english = "I have a cat.",
                    breakdown = "我 (I) + 有 (have) + 猫 (cat)"
                ),
                GrammarExample(
                    hanzi = "我没有钱。",
                    pinyin = "Wǒ méiyǒu qián.",
                    english = "I don't have money.",
                    breakdown = "我 (I) + 没有 (don't have) + 钱 (money)"
                ),
                GrammarExample(
                    hanzi = "你家有几个人？",
                    pinyin = "Nǐ jiā yǒu jǐ ge rén?",
                    english = "How many people are in your family?",
                    breakdown = "Place (你家) + 有 (there are) + 几个人"
                )
            ),
            avoidExample = "我不有水。",
            betterExample = "我没有水。",
            mistakeNote = "有 is the one HSK 1 verb that always uses 没 instead of 不.",
            quickCheck = GrammarQuickCheck(
                prompt = "Pick the correct sentence for \"There is no one here\":",
                options = listOf("这儿不有人。", "这儿没有人。", "这儿不是人。"),
                correctIndex = 1,
                explanation = "Always negate 有 with 没: 这儿没有人。"
            )
        ),
        GrammarTopic(
            id = "measure_words",
            order = 9,
            stage = GrammarStage.BUILDING_BLOCKS,
            title = "Numbers + Measure Words",
            keyWordHanzi = "个 / 本 / 块",
            keyWordPinyin = "ge / běn / kuài",
            summary = "Insert a counting word between a number (or 这/那) and a noun.",
            formulaParts = listOf("Number / 这 / 那", "Measure Word", "Noun"),
            explanation = "Like English 'two cups of tea', Chinese uses a small counting word every time you count a noun. 个 is the all-purpose starter word when you aren't sure.",
            quickRules = listOf(
                "个 (gè, usually unstressed as ge): general default for people, apples, and everyday items.",
                "本 (běn): books & notebooks • 杯 (bēi): cups & drinks • 块 (kuài): money.",
                "Before a measure word, say 两 (liǎng) for 'two', not 二 (èr)."
            ),
            examples = listOf(
                GrammarExample(
                    hanzi = "三个苹果",
                    pinyin = "sān ge píngguǒ",
                    english = "three apples",
                    breakdown = "三 (3) + 个 (general MW) + 苹果 (apple)"
                ),
                GrammarExample(
                    hanzi = "两本书",
                    pinyin = "liǎng běn shū",
                    english = "two books",
                    breakdown = "两 (2) + 本 (book MW) + 书 (book)"
                ),
                GrammarExample(
                    hanzi = "一杯茶",
                    pinyin = "yì bēi chá",
                    english = "a cup of tea",
                    breakdown = "一 (1) + 杯 (cup MW) + 茶 (tea)"
                ),
                GrammarExample(
                    hanzi = "十块钱",
                    pinyin = "shí kuài qián",
                    english = "10 kuai (RMB)",
                    breakdown = "十 (10) + 块 (money MW) + 钱 (money)"
                )
            ),
            avoidExample = "二本书",
            betterExample = "两本书",
            mistakeNote = "Always use 两 (liǎng) for 'two' right before a measure word.",
            quickCheck = GrammarQuickCheck(
                prompt = "How do you say \"two books\"?",
                options = listOf("二书", "二本书", "两本书"),
                correctIndex = 2,
                explanation = "Use 两 before a measure word, and 本 for books: 两本书。"
            )
        ),
        GrammarTopic(
            id = "time_first",
            order = 10,
            stage = GrammarStage.TIME_PLACE,
            title = "Put Time Before the Action",
            keyWordHanzi = "今天 / 明天",
            keyWordPinyin = "jīntiān / míngtiān",
            summary = "Time words always sit before the verb — never at the end.",
            formulaParts = listOf("Subject", "Time", "Verb + Object"),
            explanation = "In English we often say 'I go tomorrow'. In Chinese, time comes BEFORE the action: either right after the subject or at the very start of the sentence.",
            quickRules = listOf(
                "Order from BIG to SMALL: Year → Month → Day → Morning/Night → Hour.",
                "Subject + Time + Verb: 我明天去学校。",
                "Time + Subject + Verb also works: 明天我去学校。"
            ),
            examples = listOf(
                GrammarExample(
                    hanzi = "我今天去学校。",
                    pinyin = "Wǒ jīntiān qù xuéxiào.",
                    english = "I go to school today.",
                    breakdown = "我 (I) + 今天 (today) + 去学校 (go to school)"
                ),
                GrammarExample(
                    hanzi = "明天我吃面条儿。",
                    pinyin = "Míngtiān wǒ chī miàntiáor.",
                    english = "Tomorrow I will eat noodles.",
                    breakdown = "Time word first for emphasis"
                ),
                GrammarExample(
                    hanzi = "我晚上看书。",
                    pinyin = "Wǒ wǎnshang kàn shū.",
                    english = "I read books in the evening.",
                    breakdown = "我 (I) + 晚上 (evening) + 看书 (read)"
                )
            ),
            avoidExample = "我去学校今天。",
            betterExample = "我今天去学校。",
            mistakeNote = "Move time words like 今天, 明天, or 晚上 in front of the verb.",
            quickCheck = GrammarQuickCheck(
                prompt = "Pick the natural word order for \"I work tomorrow\":",
                options = listOf("我工作明天。", "我明天工作。", "工作我明天。"),
                correctIndex = 1,
                explanation = "Time words go before the verb in Chinese: 我明天工作。"
            )
        ),
        GrammarTopic(
            id = "zai_location",
            order = 11,
            stage = GrammarStage.TIME_PLACE,
            title = "Location with 在",
            keyWordHanzi = "在",
            keyWordPinyin = "zài",
            summary = "Say where someone is, or where an action happens.",
            formulaParts = listOf("Subject", "在 + Place", "Verb"),
            explanation = "Just like time words, location phrases go BEFORE the action verb. Use 在 + Place by itself to mean 'to be at/in a place'.",
            quickRules = listOf(
                "Standalone: Subject + 在 + Place (我在家 = I am at home).",
                "With action: Subject + 在 + Place + Action (我在家看书).",
                "Place goes after Time if both appear: 我今天在家工作。"
            ),
            examples = listOf(
                GrammarExample(
                    hanzi = "我在家。",
                    pinyin = "Wǒ zài jiā.",
                    english = "I am at home.",
                    breakdown = "我 (I) + 在 (at) + 家 (home)"
                ),
                GrammarExample(
                    hanzi = "我在家工作。",
                    pinyin = "Wǒ zài jiā gōngzuò.",
                    english = "I work at home.",
                    breakdown = "Subject + 在 + Place + Verb"
                ),
                GrammarExample(
                    hanzi = "他在饭馆吃饭。",
                    pinyin = "Tā zài fànguǎn chīfàn.",
                    english = "He eats at a restaurant.",
                    breakdown = "他 + 在饭馆 (at restaurant) + 吃饭 (eat)"
                )
            ),
            avoidExample = "我工作在家。",
            betterExample = "我在家工作。",
            mistakeNote = "Put 在 + Place BEFORE the action verb, not at the end.",
            quickCheck = GrammarQuickCheck(
                prompt = "How do you say \"I read books at school\"?",
                options = listOf("我看书在学校。", "我在学校看书。", "在看书我学校。"),
                correctIndex = 1,
                explanation = "Place phrase 在学校 goes before the action 看书: 我在学校看书。"
            )
        ),
        GrammarTopic(
            id = "le_past_change",
            order = 12,
            stage = GrammarStage.TIME_PLACE,
            title = "Completed Actions with 了",
            keyWordHanzi = "了",
            keyWordPinyin = "le",
            summary = "Show that an action is done or a situation has changed.",
            formulaParts = listOf("Verb + 了 + Object", "OR Sentence + 了"),
            explanation = "Chinese doesn't change verbs to past tense. Instead, place the light particle 了 right after the verb for a completed action, or at the end of a sentence to show a new situation ('now!').",
            quickRules = listOf(
                "Completed action: 我买了书 (I bought a book).",
                "To negate a past action, drop 了 and use 没: 我没买书。",
                "Tip: Modal verbs like 想 (want to), 能 (can), and 会 (know how to) also sit right before verbs — skip 了 for plans or abilities."
            ),
            examples = listOf(
                GrammarExample(
                    hanzi = "我吃了面包。",
                    pinyin = "Wǒ chī le miànbāo.",
                    english = "I ate bread.",
                    breakdown = "吃 + 了 marks a completed action"
                ),
                GrammarExample(
                    hanzi = "他买了书。",
                    pinyin = "Tā mǎi le shū.",
                    english = "He bought a book.",
                    breakdown = "买 + 了 (bought) + 书 (book)"
                ),
                GrammarExample(
                    hanzi = "他去了。",
                    pinyin = "Tā qù le.",
                    english = "He went / He's gone now.",
                    breakdown = "去 + 了 shows the action happened"
                )
            ),
            avoidExample = "我没买了书。",
            betterExample = "我没买书。",
            mistakeNote = "Never use 没 and 了 together for the same action — drop 了 when using 没.",
            quickCheck = GrammarQuickCheck(
                prompt = "Pick the right way to say \"I didn't buy a book\":",
                options = listOf("我没买了书。", "我没买书。", "我买没书。"),
                correctIndex = 1,
                explanation = "Drop 了 and keep 没 right before the verb 买: 我没买书。"
            )
        )
    )

    fun byId(id: String): GrammarTopic? = topics.firstOrNull { it.id == id }

    /**
     * Finds the single most helpful beginner grammar lesson for a given HSK 1 word.
     */
    fun relatedTopicForWord(hanzi: String, partOfSpeech: String, unit: String): GrammarTopic? {
        val pos = partOfSpeech.lowercase()
        val u = unit.lowercase()
        return when {
            hanzi == "是" || hanzi == "不是" -> byId("shi_identity")
            hanzi == "很" || hanzi == "太" || hanzi == "真" -> byId("hen_adjectives")
            hanzi == "吗" -> byId("ma_questions")
            hanzi == "不" || hanzi == "没" || hanzi == "没有" -> byId("negation_bu_mei")
            hanzi in setOf("什么", "谁", "哪儿", "哪里", "哪", "几", "多少", "怎么", "为什么") -> byId("question_words")
            hanzi == "的" -> byId("de_possession")
            hanzi == "有" -> byId("you_have")
            hanzi == "在" -> byId("zai_location")
            hanzi == "了" || hanzi == "想" || hanzi == "能" || hanzi == "会" -> byId("le_past_change")
            pos.contains("classifier") || pos.contains("number") -> byId("measure_words")
            u.contains("time") -> byId("time_first")
            pos.contains("adjective") -> byId("hen_adjectives")
            pos.contains("verb") -> byId("basic_svo")
            u.contains("question") -> byId("question_words")
            else -> null
        }
    }
}
