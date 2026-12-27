package com.example.util

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.core.content.edit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map

private const val TAG = "ThemeManager"
private const val THEME_PREFS_NAME = "jimi_theme_prefs"
private const val KEY_DARK_MODE = "is_dark_mode"

enum class ThemeMode {
    LIGHT,
    DARK
}

/**
 * Manages the app's light/dark theme preference in SharedPreferences and exposes
 * reactive Flows for real-time UI updates across the app.
 */
class ThemeManager(
    context: Context,
    initialDarkMode: Boolean = false
) {
    private val prefs: SharedPreferences? = try {
        context.applicationContext.getSharedPreferences(THEME_PREFS_NAME, Context.MODE_PRIVATE)
    } catch (e: Exception) {
        Log.e(TAG, "Failed to open theme SharedPreferences", e)
        null
    }

    private val _isDarkMode = MutableStateFlow(readDarkMode(defaultValue = initialDarkMode))
    val isDarkMode: StateFlow<Boolean> = _isDarkMode.asStateFlow()

    val themeMode: Flow<ThemeMode> = _isDarkMode.map { dark ->
        if (dark) ThemeMode.DARK else ThemeMode.LIGHT
    }

    private val preferenceListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == KEY_DARK_MODE) {
            _isDarkMode.value = readDarkMode(defaultValue = false)
        }
    }

    init {
        try {
            prefs?.let { sharedPrefs ->
                // Migrate initial preference if key has not been written yet
                if (!sharedPrefs.contains(KEY_DARK_MODE) && initialDarkMode) {
                    sharedPrefs.edit { putBoolean(KEY_DARK_MODE, true) }
                }
                sharedPrefs.registerOnSharedPreferenceChangeListener(preferenceListener)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to register theme preference listener", e)
        }
    }

    fun hasStoredPreference(): Boolean {
        return try {
            prefs?.contains(KEY_DARK_MODE) == true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to check stored theme preference", e)
            false
        }
    }

    fun setDarkMode(enabled: Boolean) {
        _isDarkMode.value = enabled
        try {
            prefs?.edit { putBoolean(KEY_DARK_MODE, enabled) }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to save dark mode preference", e)
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        setDarkMode(mode == ThemeMode.DARK)
    }

    fun toggleDarkMode() {
        setDarkMode(!_isDarkMode.value)
    }

    fun cleanup() {
        try {
            prefs?.unregisterOnSharedPreferenceChangeListener(preferenceListener)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to unregister theme preference listener", e)
        }
    }

    private fun readDarkMode(defaultValue: Boolean): Boolean {
        return try {
            val sharedPrefs = prefs ?: return defaultValue
            if (sharedPrefs.contains(KEY_DARK_MODE)) {
                sharedPrefs.getBoolean(KEY_DARK_MODE, defaultValue)
            } else {
                defaultValue
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to read dark mode preference", e)
            defaultValue
        }
    }
}
