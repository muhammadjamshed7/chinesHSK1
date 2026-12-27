package com.example.util

import android.content.Context
import android.util.Log
import androidx.core.content.edit

private const val TAG = "StudyBookmarksStore"
private const val PREFS_NAME = "jimi_bookmarks_and_mistakes"
private const val KEY_BOOKMARKED_IDS = "bookmarked_word_ids"
private const val KEY_MISTAKE_IDS = "mistake_word_ids"

/**
 * Separate offline SharedPreferences store for starred/bookmarked HSK 1 words
 * and auto-saved quiz mistakes. Leaves StorageManager's schema untouched.
 */
class StudyBookmarksStore(context: Context, uid: String? = null) {
    private val prefs = try {
        context.applicationContext.getSharedPreferences(AccountStorage.scopedName(PREFS_NAME, uid), Context.MODE_PRIVATE)
    } catch (e: Exception) {
        Log.e(TAG, "Failed to open bookmarks SharedPreferences", e)
        null
    }

    fun loadBookmarkedIds(): Set<Int> = loadIntSet(KEY_BOOKMARKED_IDS)

    fun saveBookmarkedIds(ids: Set<Int>) = saveIntSet(KEY_BOOKMARKED_IDS, ids)

    fun loadMistakeIds(): Set<Int> = loadIntSet(KEY_MISTAKE_IDS)

    fun saveMistakeIds(ids: Set<Int>) = saveIntSet(KEY_MISTAKE_IDS, ids)

    private fun loadIntSet(key: String): Set<Int> {
        return try {
            prefs?.getStringSet(key, emptySet())
                ?.mapNotNull { it.toIntOrNull() }
                ?.toSet()
                ?: emptySet()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to load $key", e)
            emptySet()
        }
    }

    private fun saveIntSet(key: String, ids: Set<Int>) {
        try {
            val encoded = ids.map { it.toString() }.toSet()
            prefs?.edit { putStringSet(key, encoded) }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to save $key", e)
        }
    }
}
