package com.example.util

import android.content.Context
import android.util.Log
import androidx.core.content.edit
import org.json.JSONArray
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters

private const val TAG = "StorageManager"
private const val PREFS_NAME = "jimi_hsk1_storage"
private const val STORAGE_KEY_V1 = "jimi_hsk1_progress_v1"
private const val CURRENT_SCHEMA_VERSION = 2
const val MAX_HISTORY_ENTRIES = 100

data class LessonCompletion(
    val lessonId: String,
    val stars: Int, // 1..3
    val bestScore: Int, // out of 5
    val completedAtIso: String
)

data class StudyHistoryEntry(
    val id: String,
    val dateIso: String,
    val title: String,
    val mode: String,
    val scoreText: String,
    val xpEarned: Int
)

data class UserProgress(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val name: String = "",
    val hasCustomName: Boolean = false,
    val firstName: String = "",
    val lastName: String = "",
    val email: String = "",
    val photoUrl: String = "",
    val dailyGoalMinutes: Int = 10,
    val reminderEnabled: Boolean = false,
    val darkMode: Boolean = false,
    val completedLessons: Map<String, LessonCompletion> = emptyMap(),
    val startedLessonIds: Set<String> = emptySet(),
    val totalXp: Int = 0,
    val streak: Int = 0,
    val studyDates: List<String> = emptyList(), // ISO yyyy-MM-dd
    val srsMap: Map<Int, SrsCardState> = emptyMap(),
    val history: List<StudyHistoryEntry> = emptyList(),
    val studySecondsByDate: Map<String, Long> = emptyMap(),
    val resetId: String = "",
    val resetClearBookmarks: Boolean = false
)

class StorageManager(context: Context, uid: String? = null) {
    private val prefs = try {
        context.applicationContext.getSharedPreferences(AccountStorage.scopedName(PREFS_NAME, uid), Context.MODE_PRIVATE)
    } catch (e: Exception) {
        Log.e(TAG, "Failed to open SharedPreferences", e)
        null
    }

    fun load(): UserProgress {
        return try {
            val raw = prefs?.getString(STORAGE_KEY_V1, null) ?: return UserProgress()
            val json = JSONObject(raw)
            migrateIfNeeded(json)
            parseProgress(json)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to load user progress, using defaults", e)
            UserProgress()
        }
    }

    fun save(progress: UserProgress, durable: Boolean = false): Boolean {
        return try {
            val json = serializeProgress(progress)
            val preferences = prefs ?: return false
            if (durable) preferences.edit().putString(STORAGE_KEY_V1, json.toString()).commit()
            else { preferences.edit { putString(STORAGE_KEY_V1, json.toString()) }; true }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to save user progress", e)
            false
        }
    }

    private fun migrateIfNeeded(json: JSONObject) {
        val version = json.optInt("schemaVersion", 1)
        if (version < CURRENT_SCHEMA_VERSION) {
            json.put("schemaVersion", CURRENT_SCHEMA_VERSION)
        }
    }

    /**
     * Migrates saved progress against the current curriculum dataset:
     * drops any legacy completed/started lesson IDs (e.g., G1, W1) that no longer exist
     * so lessons restart cleanly from L01 without losing name, goal, theme, streak, or XP.
     */
    fun reconcileWithDataset(
        progress: UserProgress,
        validLessonIds: Set<String>,
        validWordIds: Set<Int>
    ): UserProgress {
        val filteredCompleted = progress.completedLessons.filterKeys { it in validLessonIds }
        val filteredStarted = progress.startedLessonIds.filter { it in validLessonIds }.toSet()
        val filteredSrs = progress.srsMap.filterKeys { it in validWordIds }

        val changed = filteredCompleted.size != progress.completedLessons.size ||
            filteredStarted.size != progress.startedLessonIds.size ||
            filteredSrs.size != progress.srsMap.size ||
            progress.schemaVersion < CURRENT_SCHEMA_VERSION

        if (!changed) return progress

        val migrated = progress.copy(
            schemaVersion = CURRENT_SCHEMA_VERSION,
            completedLessons = filteredCompleted,
            startedLessonIds = filteredStarted,
            srsMap = filteredSrs
        )
        save(migrated)
        return migrated
    }

    private fun parseProgress(json: JSONObject): UserProgress {
        val completed = mutableMapOf<String, LessonCompletion>()
        val compObj = json.optJSONObject("completedLessons")
        if (compObj != null) {
            val keys = compObj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val item = compObj.optJSONObject(key) ?: continue
                completed[key] = LessonCompletion(
                    lessonId = key,
                    stars = item.optInt("stars", 1).coerceIn(1, 3),
                    bestScore = item.optInt("bestScore", 0),
                    completedAtIso = item.optString("completedAtIso", "")
                )
            }
        }

        val started = mutableSetOf<String>()
        val startedArr = json.optJSONArray("startedLessonIds")
        if (startedArr != null) {
            for (i in 0 until startedArr.length()) {
                val id = startedArr.optString(i)
                if (id.isNotBlank()) started.add(id)
            }
        }

        val dates = mutableListOf<String>()
        val datesArr = json.optJSONArray("studyDates")
        if (datesArr != null) {
            for (i in 0 until datesArr.length()) {
                val d = datesArr.optString(i)
                if (d.isNotBlank()) dates.add(d)
            }
        }

        val srs = mutableMapOf<Int, SrsCardState>()
        val srsObj = json.optJSONObject("srsMap")
        if (srsObj != null) {
            val keys = srsObj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val wid = key.toIntOrNull() ?: continue
                val item = srsObj.optJSONObject(key) ?: continue
                val rawEase = item.optDouble("easeFactor", 2.5)
                srs[wid] = SrsCardState(
                    wordId = wid,
                    repetitions = item.optInt("repetitions", 0).coerceAtLeast(0),
                    intervalDays = item.optInt("intervalDays", 0).coerceAtLeast(0),
                    easeFactor = if (rawEase.isFinite() && rawEase >= 1.3) rawEase else 2.5,
                    dueEpochDay = item.optLong("dueEpochDay", 0L),
                    lastReviewedEpochDay = item.optLong("lastReviewedEpochDay", 0L)
                )
            }
        }

        val history = mutableListOf<StudyHistoryEntry>()
        val histArr = json.optJSONArray("history")
        if (histArr != null) {
            for (i in 0 until histArr.length()) {
                val item = histArr.optJSONObject(i) ?: continue
                history.add(
                    StudyHistoryEntry(
                        id = item.optString("id", "$i"),
                        dateIso = item.optString("dateIso", ""),
                        title = item.optString("title", ""),
                        mode = item.optString("mode", ""),
                        scoreText = item.optString("scoreText", ""),
                        xpEarned = item.optInt("xpEarned", 0).coerceAtLeast(0)
                    )
                )
            }
        }

        val secondsObj = json.optJSONObject("studySecondsByDate")
        val seconds = if (secondsObj == null) emptyMap() else secondsObj.keys().asSequence()
            .filter { runCatching { LocalDate.parse(it) }.isSuccess }
            .associateWith { secondsObj.optLong(it).coerceIn(0L, 86400L) }
            .toSortedMap().entries.toList().takeLast(400).associate { it.toPair() }
        val computedStreak = computeStreak(dates)
        val rawName = json.optString("name", "").trim()
        val hasCustomName = if (json.has("hasCustomName")) {
            json.optBoolean("hasCustomName", false)
        } else {
            UserIdentity.inferLegacyCustomName(rawName)
        }
        val savedName = UserIdentity.sanitizeStoredDisplayName(rawName, hasCustomName)
        val savedFirstName = json.optString("firstName", "").trim().take(UserIdentity.MAX_NAME_PART_LENGTH)
        val savedLastName = json.optString("lastName", "").trim().take(UserIdentity.MAX_NAME_PART_LENGTH)
        val savedEmail = json.optString("email", "").trim().take(UserIdentity.MAX_EMAIL_LENGTH)
        val savedPhotoUrl = json.optString("photoUrl", "").trim().take(UserIdentity.MAX_PHOTO_URL_LENGTH)
        val savedGoal = json.optInt("dailyGoalMinutes", 10).let {
            if (it in listOf(10, 20, 30)) it else 10
        }

        return UserProgress(
            schemaVersion = json.optInt("schemaVersion", CURRENT_SCHEMA_VERSION),
            name = savedName,
            hasCustomName = hasCustomName && savedName.isNotBlank(),
            firstName = savedFirstName,
            lastName = savedLastName,
            email = savedEmail,
            photoUrl = savedPhotoUrl,
            dailyGoalMinutes = savedGoal,
            reminderEnabled = json.optBoolean("reminderEnabled", false),
            darkMode = json.optBoolean("darkMode", false),
            completedLessons = completed,
            startedLessonIds = started,
            totalXp = json.optInt("totalXp", 0).coerceAtLeast(0),
            streak = computedStreak,
            studyDates = dates.distinct().sorted(),
            srsMap = srs,
            history = history.take(MAX_HISTORY_ENTRIES),
            studySecondsByDate = seconds,
            resetId = json.optString("resetId", "").take(64),
            resetClearBookmarks = json.optBoolean("resetClearBookmarks", false)
        )
    }

    private fun serializeProgress(p: UserProgress): JSONObject {
        val root = JSONObject()
        root.put("schemaVersion", p.schemaVersion)
        root.put("name", p.name)
        root.put("hasCustomName", p.hasCustomName)
        root.put("firstName", p.firstName)
        root.put("lastName", p.lastName)
        root.put("email", p.email)
        root.put("photoUrl", p.photoUrl)
        root.put("dailyGoalMinutes", p.dailyGoalMinutes)
        root.put("reminderEnabled", p.reminderEnabled)
        root.put("darkMode", p.darkMode)
        root.put("totalXp", p.totalXp)
        root.put("streak", p.streak)
        root.put("studySecondsByDate", JSONObject(p.studySecondsByDate))
        root.put("resetId", p.resetId)
        root.put("resetClearBookmarks", p.resetClearBookmarks)

        val compObj = JSONObject()
        p.completedLessons.forEach { (id, comp) ->
            val o = JSONObject()
            o.put("stars", comp.stars)
            o.put("bestScore", comp.bestScore)
            o.put("completedAtIso", comp.completedAtIso)
            compObj.put(id, o)
        }
        root.put("completedLessons", compObj)

        val startedArr = JSONArray()
        p.startedLessonIds.forEach { startedArr.put(it) }
        root.put("startedLessonIds", startedArr)

        val datesArr = JSONArray()
        p.studyDates.distinct().sorted().forEach { datesArr.put(it) }
        root.put("studyDates", datesArr)

        val srsObj = JSONObject()
        p.srsMap.forEach { (wid, state) ->
            val o = JSONObject()
            o.put("repetitions", state.repetitions.coerceAtLeast(0))
            o.put("intervalDays", state.intervalDays.coerceAtLeast(0))
            o.put("easeFactor", if (state.easeFactor.isFinite() && state.easeFactor >= 1.3) state.easeFactor else 2.5)
            o.put("dueEpochDay", state.dueEpochDay)
            o.put("lastReviewedEpochDay", state.lastReviewedEpochDay)
            srsObj.put(wid.toString(), o)
        }
        root.put("srsMap", srsObj)

        val histArr = JSONArray()
        p.history.take(MAX_HISTORY_ENTRIES).forEach { entry ->
            val o = JSONObject()
            o.put("id", entry.id)
            o.put("dateIso", entry.dateIso)
            o.put("title", entry.title)
            o.put("mode", entry.mode)
            o.put("scoreText", entry.scoreText)
            o.put("xpEarned", entry.xpEarned)
            histArr.put(o)
        }
        root.put("history", histArr)

        return root
    }

    companion object {
        private val isoFormatter = DateTimeFormatter.ISO_LOCAL_DATE

        fun todayIso(): String = LocalDate.now().format(isoFormatter)

        fun isStudiedToday(studyDates: List<String>, today: LocalDate = LocalDate.now()): Boolean {
            val todayStr = today.format(isoFormatter)
            return studyDates.any { it == todayStr }
        }

        fun computeStreak(studyDates: List<String>, today: LocalDate = LocalDate.now()): Int {
            val parsed = studyDates.mapNotNull {
                runCatching { LocalDate.parse(it, isoFormatter) }.getOrNull()
            }.toSet()
            if (parsed.isEmpty()) return 0

            var cursor = when {
                today in parsed -> today
                today.minusDays(1) in parsed -> today.minusDays(1)
                else -> return 0
            }
            var count = 0
            while (cursor in parsed) {
                count++
                cursor = cursor.minusDays(1)
            }
            return count
        }

        fun computeLongestStreak(studyDates: List<String>): Int {
            val sortedDays = studyDates.mapNotNull {
                runCatching { LocalDate.parse(it, isoFormatter) }.getOrNull()
            }.distinct().sorted()
            if (sortedDays.isEmpty()) return 0

            var longest = 1
            var current = 1
            for (i in 1 until sortedDays.size) {
                if (sortedDays[i] == sortedDays[i - 1].plusDays(1)) {
                    current++
                    if (current > longest) longest = current
                } else {
                    current = 1
                }
            }
            return longest
        }

        /**
         * Returns Mon..Sun status for the current week (index 0 = Mon, index 6 = Sun).
         */
        fun currentWeekStudyStatus(
            studyDates: List<String>,
            today: LocalDate = LocalDate.now()
        ): List<Pair<String, Boolean>> {
            val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            val labels = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
            val dateSet = studyDates.toSet()
            return labels.mapIndexed { idx, label ->
                val dayIso = monday.plusDays(idx.toLong()).format(isoFormatter)
                label to (dayIso in dateSet)
            }
        }
    }
}
