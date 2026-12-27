package com.example.util

import android.content.Context
import android.os.Bundle
import android.os.SystemClock
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.Locale
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicLong

private const val TAG = "TtsManager"
private const val SAME_KEY_DEBOUNCE_MS = 280L
private const val ANY_KEY_DEBOUNCE_MS = 120L

data class TtsUiState(
    val isReady: Boolean = false,
    val hasChineseVoice: Boolean = false,
    val isSlowSpeed: Boolean = false,
    val activeKey: String? = null,
    val warningMessage: String? = null,
    val failedKey: String? = null
)

class TtsManager(
    context: Context,
    private val clockMs: () -> Long = { SystemClock.elapsedRealtime() }
) {
    private val _state = MutableStateFlow(TtsUiState())
    val state: StateFlow<TtsUiState> = _state.asStateFlow()

    private val ttsLock = Any()
    private val requestLock = Any()
    private val activeLock = Any()

    private val executor: ExecutorService = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "jimi-tts-worker").apply { isDaemon = true }
    }

    private val latestRequestSeq = AtomicLong(0L)

    @Volatile
    private var isShutDown: Boolean = false

    private var tts: TextToSpeech? = null
    private var lastAppliedRate: Float = -1f
    private var lastRequestKey: String? = null
    private var lastRequestTimeMs: Long = 0L

    private var activeUtteranceId: String? = null
    private var activeUtteranceKey: String? = null

    init {
        try {
            synchronized(ttsLock) {
                tts = TextToSpeech(context.applicationContext) { status ->
                    if (isShutDown) return@TextToSpeech
                    if (status == TextToSpeech.SUCCESS) {
                        submitTask { configureChineseVoice() }
                    } else {
                        Log.w(TAG, "TTS initialization failed with status=$status")
                        _state.update {
                            it.copy(
                                isReady = false,
                                hasChineseVoice = false,
                                activeKey = null,
                                warningMessage = "Mandarin speech isn't available on this device right now. You can still read all pinyin and hanzi."
                            )
                        }
                    }
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "TTS creation error", e)
            _state.update {
                it.copy(
                    isReady = false,
                    hasChineseVoice = false,
                    activeKey = null,
                    warningMessage = "Text-to-speech could not be started on this device."
                )
            }
        }
    }

    private fun submitTask(block: () -> Unit) {
        if (isShutDown || executor.isShutdown) return
        try {
            executor.execute {
                if (!isShutDown) {
                    block()
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Skipping TTS task after shutdown", e)
        }
    }

    private fun configureChineseVoice() {
        val engine = synchronized(ttsLock) {
            if (isShutDown) null else tts
        } ?: return

        try {
            synchronized(ttsLock) {
                if (isShutDown) return

                engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        val key = matchingActiveKey(utteranceId) ?: return
                        _state.update { it.copy(activeKey = key) }
                    }

                    override fun onDone(utteranceId: String?) {
                        clearIfActiveUtterance(utteranceId)
                    }

                    @Deprecated("Deprecated in Android API")
                    override fun onError(utteranceId: String?) {
                        failUtterance(utteranceId)
                    }

                    override fun onError(utteranceId: String?, errorCode: Int) {
                        failUtterance(utteranceId)
                    }

                    override fun onStop(utteranceId: String?, interrupted: Boolean) {
                        clearIfActiveUtterance(utteranceId)
                    }
                })

                val zhCn = Locale.SIMPLIFIED_CHINESE
                val result = engine.setLanguage(zhCn)

                // Prefer an installed offline zh-CN / zh voice explicitly when available
                val voices = runCatching { engine.voices }.getOrNull().orEmpty()
                val preferredVoice = voices.firstOrNull { v ->
                    v.locale.language.equals("zh", ignoreCase = true) &&
                        v.locale.country.equals("CN", ignoreCase = true) &&
                        !v.isNetworkConnectionRequired
                } ?: voices.firstOrNull { v ->
                    v.locale.language.equals("zh", ignoreCase = true) &&
                        v.locale.country.equals("CN", ignoreCase = true)
                } ?: voices.firstOrNull { v ->
                    v.locale.language.equals("zh", ignoreCase = true)
                }

                if (preferredVoice != null) {
                    runCatching { engine.voice = preferredVoice }
                }

                val available = result != TextToSpeech.LANG_MISSING_DATA &&
                    result != TextToSpeech.LANG_NOT_SUPPORTED
                val hasChinese = available || preferredVoice != null

                _state.update {
                    it.copy(
                        isReady = true,
                        hasChineseVoice = hasChinese,
                        warningMessage = if (hasChinese) {
                            null
                        } else {
                            "No Mandarin (zh-CN) voice was found on this device. Install Chinese speech data in Android Text-to-Speech settings to hear audio."
                        }
                    )
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error configuring Chinese TTS", e)
            _state.update {
                it.copy(
                    isReady = false,
                    hasChineseVoice = false,
                    activeKey = null,
                    warningMessage = "No Mandarin (zh-CN) voice was found on this device."
                )
            }
        }
    }

    private fun setActiveUtterance(utteranceId: String, key: String) {
        synchronized(activeLock) {
            activeUtteranceId = utteranceId
            activeUtteranceKey = key
        }
        _state.update { it.copy(activeKey = key, failedKey = null) }
    }

    private fun matchingActiveKey(utteranceId: String?): String? {
        if (utteranceId == null) return null
        return synchronized(activeLock) {
            if (activeUtteranceId == utteranceId) activeUtteranceKey else null
        }
    }

    private fun failUtterance(utteranceId: String?) {
        val key = matchingActiveKey(utteranceId) ?: return
        clearIfActiveUtterance(utteranceId)
        _state.update { it.copy(failedKey = key, warningMessage = "Unable to play Mandarin audio right now.") }
    }

    private fun clearIfActiveUtterance(utteranceId: String?) {
        if (utteranceId == null) return
        val shouldClear = synchronized(activeLock) {
            if (activeUtteranceId == utteranceId) {
                activeUtteranceId = null
                activeUtteranceKey = null
                true
            } else {
                false
            }
        }
        if (shouldClear) {
            _state.update { it.copy(activeKey = null) }
        }
    }

    private fun clearActiveUtterance() {
        synchronized(activeLock) {
            activeUtteranceId = null
            activeUtteranceKey = null
        }
        _state.update { it.copy(activeKey = null) }
    }

    fun toggleSlowSpeed() {
        _state.update { it.copy(isSlowSpeed = !it.isSlowSpeed) }
    }

    fun dismissWarning() {
        _state.update { it.copy(warningMessage = null) }
    }

    /**
     * Speaks the hanzi string (never pinyin) in zh-CN at normal (1.0x) or slow (0.6x) speed.
     * Debounces rapid repeated taps and serializes synthesis calls off the main thread.
     */
    fun speakHanzi(hanzi: String, key: String = hanzi) {
        if (isShutDown) return

        val trimmed = hanzi.trim()
        if (trimmed.isEmpty()) return

        val current = _state.value
        if (!current.isReady) {
            _state.update {
                it.copy(failedKey = key, warningMessage = "Mandarin audio is getting ready or unavailable on this device.")
            }
            return
        }
        if (!current.hasChineseVoice) {
            _state.update {
                it.copy(warningMessage = "No Mandarin (zh-CN) voice found on this device. Install Chinese speech data in Android settings.")
            }
            return
        }

        val reqSeq = synchronized(requestLock) {
            val now = clockMs()
            val elapsed = now - lastRequestTimeMs
            val isSameKey = key == lastRequestKey
            if (lastRequestTimeMs > 0L) {
                if (isSameKey && elapsed in 0 until SAME_KEY_DEBOUNCE_MS) return
                if (!isSameKey && elapsed in 0 until ANY_KEY_DEBOUNCE_MS) return
            }
            lastRequestKey = key
            lastRequestTimeMs = now
            latestRequestSeq.incrementAndGet()
        }

        val maxLen = runCatching { TextToSpeech.getMaxSpeechInputLength() }.getOrDefault(4000)
        val safeText = if (trimmed.length > maxLen) trimmed.take(maxLen) else trimmed
        val desiredRate = if (current.isSlowSpeed) 0.6f else 1.0f
        val utteranceId = "${key}#${reqSeq}"

        submitTask {
            // Coalesce: if another tap arrived while queued, skip this stale request.
            if (isShutDown || reqSeq != latestRequestSeq.get()) return@submitTask

            try {
                val status = synchronized(ttsLock) {
                    val engine = tts
                    if (isShutDown || engine == null || reqSeq != latestRequestSeq.get()) {
                        return@submitTask
                    }
                    if (lastAppliedRate != desiredRate) {
                        engine.setSpeechRate(desiredRate)
                        lastAppliedRate = desiredRate
                    }
                    setActiveUtterance(utteranceId, key)
                    engine.speak(safeText, TextToSpeech.QUEUE_FLUSH, Bundle(), utteranceId)
                }
                if (status == TextToSpeech.ERROR) {
                    failUtterance(utteranceId)
                }
            } catch (e: Exception) {
                Log.e(TAG, "TTS speak failed", e)
                failUtterance(utteranceId)
            }
        }
    }

    fun stop() {
        latestRequestSeq.incrementAndGet()
        clearActiveUtterance()
        submitTask {
            synchronized(ttsLock) {
                if (!isShutDown) {
                    runCatching { tts?.stop() }
                }
            }
        }
    }

    fun shutdown() {
        isShutDown = true
        latestRequestSeq.incrementAndGet()
        clearActiveUtterance()
        try {
            synchronized(ttsLock) {
                runCatching { tts?.stop() }
                runCatching { tts?.shutdown() }
                tts = null
            }
        } finally {
            runCatching { executor.shutdownNow() }
        }
    }
}

