package com.example.util

import android.content.Context
import android.util.Log
import androidx.core.content.edit

private const val TAG = "WritingProgressStore"
private const val PREFS_NAME = "jimi_hanzi_writing_progress"
private const val KEY_MASTERED_WORD_IDS = "mastered_writing_word_ids"
private const val KEY_PRACTICED_CHARS = "practiced_hanzi_chars"

/**
 * Separate offline SharedPreferences store for Hanzi writing & tracing progress.
 * Leaves StorageManager's existing user progress schema untouched.
 */
class WritingProgressStore(context: Context, uid: String? = null) {
    private val prefs = try {
        context.applicationContext.getSharedPreferences(AccountStorage.scopedName(PREFS_NAME, uid), Context.MODE_PRIVATE)
    } catch (e: Exception) {
        Log.e(TAG, "Failed to open writing SharedPreferences", e)
        null
    }

    fun loadMasteredWordIds(): Set<Int> {
        return try {
            prefs?.getStringSet(KEY_MASTERED_WORD_IDS, emptySet())
                ?.mapNotNull { it.toIntOrNull() }
                ?.toSet()
                ?: emptySet()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to load mastered writing word IDs", e)
            emptySet()
        }
    }

    fun saveMasteredWordIds(ids: Set<Int>) {
        try {
            val encoded = ids.map { it.toString() }.toSet()
            prefs?.edit { putStringSet(KEY_MASTERED_WORD_IDS, encoded) }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to save mastered writing word IDs", e)
        }
    }

    fun loadPracticedChars(): Set<String> {
        return try {
            prefs?.getStringSet(KEY_PRACTICED_CHARS, emptySet())?.toSet() ?: emptySet()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to load practiced hanzi chars", e)
            emptySet()
        }
    }

    fun savePracticedChars(chars: Set<String>) {
        try {
            prefs?.edit { putStringSet(KEY_PRACTICED_CHARS, chars.toSet()) }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to save practiced hanzi chars", e)
        }
    }
}
