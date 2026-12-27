package com.example.util

import android.content.Context
import android.util.Log
import androidx.core.content.edit

private const val TAG = "GrammarProgressStore"
private const val PREFS_NAME = "jimi_grammar_progress"
private const val KEY_COMPLETED_IDS = "completed_topic_ids"

/**
 * Lightweight offline store for completed beginner grammar guide IDs.
 * Kept separate from StorageManager so existing user progress storage schema stays untouched.
 */
class GrammarProgressStore(context: Context, uid: String? = null) {
    private val prefs = try {
        context.applicationContext.getSharedPreferences(AccountStorage.scopedName(PREFS_NAME, uid), Context.MODE_PRIVATE)
    } catch (e: Exception) {
        Log.e(TAG, "Failed to open grammar SharedPreferences", e)
        null
    }

    fun loadCompletedIds(): Set<String> {
        return try {
            prefs?.getStringSet(KEY_COMPLETED_IDS, emptySet())?.toSet() ?: emptySet()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to load completed grammar IDs", e)
            emptySet()
        }
    }

    fun saveCompletedIds(ids: Set<String>) {
        try {
            prefs?.edit { putStringSet(KEY_COMPLETED_IDS, ids.toSet()) }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to save completed grammar IDs", e)
        }
    }
}
