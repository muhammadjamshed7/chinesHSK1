package com.example.util

import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.util.Log
import android.view.HapticFeedbackConstants
import android.view.View
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

private const val TAG = "FeedbackHelper"

/**
 * Lightweight subtle haptics and short soft sound cues for quiz/drill interactions.
 * Fails silently on devices/emulators that don't support vibration or ToneGenerator.
 */
object FeedbackHelper {
    private val soundExecutor: ExecutorService = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "jimi-cue-worker").apply { isDaemon = true }
    }

    private val toneLock = Any()

    @Volatile
    private var toneGenerator: ToneGenerator? = null

    private fun getGeneratorLocked(): ToneGenerator? {
        toneGenerator?.let { return it }
        return try {
            ToneGenerator(AudioManager.STREAM_NOTIFICATION, 28).also {
                toneGenerator = it
            }
        } catch (e: Exception) {
            Log.w(TAG, "ToneGenerator unavailable", e)
            null
        }
    }

    fun playTap(view: View?) {
        runCatching {
            view?.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        }
    }

    fun playCorrect(view: View?) {
        val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.CONFIRM
        } else {
            HapticFeedbackConstants.VIRTUAL_KEY
        }
        runCatching {
            view?.performHapticFeedback(constant)
        }
        playTone(ToneGenerator.TONE_PROP_ACK, 90)
    }

    fun playWrong(view: View?) {
        val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.REJECT
        } else {
            HapticFeedbackConstants.LONG_PRESS
        }
        runCatching {
            view?.performHapticFeedback(constant)
        }
        playTone(ToneGenerator.TONE_PROP_NACK, 130)
    }

    fun playComplete(view: View?) {
        val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.CONFIRM
        } else {
            HapticFeedbackConstants.VIRTUAL_KEY
        }
        runCatching {
            view?.performHapticFeedback(constant)
        }
        playTone(ToneGenerator.TONE_PROP_BEEP2, 180)
    }

    private fun playTone(toneType: Int, durationMs: Int) {
        if (soundExecutor.isShutdown) return
        try {
            soundExecutor.execute {
                try {
                    synchronized(toneLock) {
                        getGeneratorLocked()?.startTone(toneType, durationMs)
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "Failed to play cue tone", e)
                }
            }
        } catch (_: Exception) {
            // Ignore rejected task
        }
    }

    fun release() {
        runCatching {
            synchronized(toneLock) {
                toneGenerator?.release()
                toneGenerator = null
            }
        }
    }
}
