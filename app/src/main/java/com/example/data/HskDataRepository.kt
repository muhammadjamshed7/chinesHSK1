package com.example.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

class HskDataRepository(private val context: Context) {

    @Volatile
    private var cachedDataset: HskDataset? = null

    suspend fun loadDataset(): HskDataset = withContext(Dispatchers.IO) {
        cachedDataset?.let { return@withContext it }

        val rawJson = context.assets.open("hsk1.json").bufferedReader(Charsets.UTF_8).use {
            it.readText()
        }
        parseDatasetJson(rawJson).also { cachedDataset = it }
    }

    companion object {
        fun parseDatasetJson(rawJson: String): HskDataset {
            val root = JSONObject(rawJson)

            val metaObj = root.getJSONObject("meta")
            val metaUnitsJson = metaObj.optJSONArray("units")
            val metaUnits = buildList {
                if (metaUnitsJson != null) {
                    for (i in 0 until metaUnitsJson.length()) {
                        val unitName = metaUnitsJson.optString(i)
                        if (unitName.isNotBlank()) add(unitName)
                    }
                }
            }

            val lessonsArray = root.getJSONArray("lessons")
            val parsedLessons = buildList(lessonsArray.length()) {
                for (i in 0 until lessonsArray.length()) {
                    val obj = lessonsArray.getJSONObject(i)
                    val wordIdsJson = obj.getJSONArray("wordIds")
                    val wordIds = buildList(wordIdsJson.length()) {
                        for (j in 0 until wordIdsJson.length()) {
                            add(wordIdsJson.getInt(j))
                        }
                    }
                    add(
                        HskLesson(
                            id = obj.getString("id"),
                            order = obj.optInt("order", i + 1),
                            unit = obj.getString("unit"),
                            title = obj.getString("title"),
                            goal = obj.optString("goal", ""),
                            wordIds = wordIds
                        )
                    )
                }
            }
            val lessons = parsedLessons.sortedBy { it.order }

            val wordsArray = root.getJSONArray("words")
            val parsedWords = buildList(wordsArray.length()) {
                for (i in 0 until wordsArray.length()) {
                    val obj = wordsArray.getJSONObject(i)
                    val sentencesJson = obj.getJSONArray("sentences")
                    val sentences = buildList(sentencesJson.length()) {
                        for (j in 0 until sentencesJson.length()) {
                            val sObj = sentencesJson.getJSONObject(j)
                            add(
                                HskSentence(
                                    hanzi = sObj.getString("hanzi"),
                                    pinyin = sObj.getString("pinyin"),
                                    english = sObj.getString("english")
                                )
                            )
                        }
                    }
                    val tipValue = if (obj.has("tip") && !obj.isNull("tip")) {
                        obj.optString("tip", "").takeIf { it.isNotBlank() }
                    } else {
                        null
                    }
                    add(
                        HskWord(
                            id = obj.getInt("id"),
                            order = obj.optInt("order", i + 1),
                            hanzi = obj.getString("hanzi"),
                            pinyin = obj.getString("pinyin"),
                            pinyinNumeric = obj.getString("pinyinNumeric"),
                            pinyinPlain = obj.getString("pinyinPlain"),
                            partOfSpeech = obj.getString("partOfSpeech"),
                            english = obj.getString("english"),
                            unit = obj.getString("unit"),
                            lesson = obj.getString("lesson"),
                            sentences = sentences,
                            tip = tipValue
                        )
                    )
                }
            }
            val words = parsedWords.sortedBy { it.order }

            val wordById = words.associateBy { it.id }

            // Group lessons by meta.units order (keeping lesson.order within each unit)
            val lessonsByUnit = LinkedHashMap<String, MutableList<HskLesson>>()
            for (unitName in metaUnits) {
                lessonsByUnit[unitName] = mutableListOf()
            }
            for (lesson in lessons) {
                lessonsByUnit.getOrPut(lesson.unit) { mutableListOf() }.add(lesson)
            }
            val unitGroups = lessonsByUnit.entries
                .filter { it.value.isNotEmpty() }
                .mapIndexed { idx, (unitName, unitLessons) ->
                    HskUnitGroup(
                        unitIndex = idx + 1,
                        unitName = unitName,
                        lessons = unitLessons
                    )
                }

            val meta = HskMeta(
                standard = metaObj.optString("standard", "HSK 1"),
                wordCount = metaObj.optInt("wordCount", words.size),
                sentencesPerWord = metaObj.optInt("sentencesPerWord", 2),
                lessonCount = metaObj.optInt("lessonCount", lessons.size),
                unitCount = metaObj.optInt("unitCount", unitGroups.size),
                units = metaUnits.ifEmpty { unitGroups.map { it.unitName } },
                note = metaObj.optString("note", ""),
                order = metaObj.optString("order", ""),
                fields = metaObj.optString("fields", "")
            )

            val lessonIndexById = lessons.mapIndexed { index, lesson -> lesson.id to index }.toMap()

            return HskDataset(
                meta = meta,
                lessons = lessons,
                words = words,
                wordById = wordById,
                unitGroups = unitGroups,
                lessonIndexById = lessonIndexById
            )
        }
    }
}
