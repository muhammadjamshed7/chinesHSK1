package com.example.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout

private const val TAG = "TutorAiRepository"

/**
 * Centralized AI model and request limits configuration for Jimi's HSK 1 Tutor.
 * Keeps model names, thinking levels, timeouts, and safety caps in one maintainable place.
 */
object AiModelConfig {
    // gemini-3.8-flash requires ThinkingLevel.LOW or higher (MINIMAL throws HTTP 400).
    const val PRIMARY_MODEL_NAME = "gemini-3.8-flash"
    val PRIMARY_THINKING_LEVEL = ThinkingLevel.LOW

    // Ultra-fast automatic fallback for transient 429/503/504/timeout failures.
    const val FALLBACK_MODEL_NAME = "gemini-3.5-flash-lite"
    val FALLBACK_THINKING_LEVEL = ThinkingLevel.MINIMAL

    const val PRIMARY_TIMEOUT_MS = 25_000L
    const val FALLBACK_TIMEOUT_MS = 35_000L
    const val MAX_PROMPT_LENGTH = 500
    const val MAX_HISTORY_TURNS = 10
    const val REQUEST_COOLDOWN_MS = 1_200L

    const val TUTOR_SYSTEM_PROMPT =
        "You are a friendly HSK 1 Chinese tutor. Use simple English, keep answers short, always give pinyin with tone marks next to hanzi, and stay within HSK 1 level vocabulary and grammar."
}

data class TutorChatMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val isError: Boolean = false
)

class TutorAiRepository(private val context: Context) {

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                maxOutputTokens = 1024
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = content {
                text(AiModelConfig.TUTOR_SYSTEM_PROMPT)
            }
        )

    // Lazily initialized so Firebase.ai is only evaluated on first tutor request after App Check is wired.
    private val primaryModel by lazy {
        createModel(AiModelConfig.PRIMARY_MODEL_NAME, AiModelConfig.PRIMARY_THINKING_LEVEL)
    }

    private val fallbackModel by lazy {
        createModel(AiModelConfig.FALLBACK_MODEL_NAME, AiModelConfig.FALLBACK_THINKING_LEVEL)
    }

    fun isOnline(): Boolean {
        return try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return false
            val network = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(network) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        } catch (e: Exception) {
            Log.w(TAG, "Connectivity check failed", e)
            true
        }
    }

    fun streamTutorReply(
        history: List<TutorChatMessage>,
        userPrompt: String
    ): Flow<String> = flow {
        val safePrompt = sanitizeUserPrompt(userPrompt)
        if (safePrompt.isEmpty()) {
            throw IllegalArgumentException("Please enter a question for the tutor.")
        }

        val chatHistory: List<Content> = sanitizeChatHistory(history)
            .map { msg ->
                content(role = if (msg.isUser) "user" else "model") {
                    text(msg.text)
                }
            }

        val finalText = streamWithFailover(
            primaryStream = { onChunk ->
                streamFromModel(primaryModel, chatHistory, safePrompt, onChunk)
            },
            fallbackStream = { onChunk ->
                streamFromModel(fallbackModel, chatHistory, safePrompt, onChunk)
            },
            onEmit = ::emit
        )

        if (finalText.isBlank()) {
            throw IllegalStateException("The tutor returned an empty reply. Please try again.")
        }
    }

    private suspend fun streamFromModel(
        model: GenerativeModel,
        chatHistory: List<Content>,
        safePrompt: String,
        onChunk: suspend (String) -> Unit
    ): String {
        val accumulated = StringBuilder()
        val chat = model.startChat(history = chatHistory)
        chat.sendMessageStream(safePrompt).collect { chunk ->
            val piece = chunk.text.orEmpty()
            if (piece.isNotEmpty()) {
                accumulated.append(piece)
                onChunk(accumulated.toString())
            }
        }
        return accumulated.toString()
    }

    fun buildWordExplainPrompt(word: HskWord): String {
        return sanitizeUserPrompt(
            "Explain the HSK 1 grammar and usage of ${word.hanzi} (${word.pinyin}, \"${word.english}\", ${word.partOfSpeech}) in simple English. Then give 3 extra HSK 1 example sentences. For each sentence, provide hanzi, pinyin with tone marks, and English translation."
        )
    }

    companion object {
        internal const val PARTIAL_INTERRUPTION_NOTE =
            "\n\n(Reply ended early due to a temporary connection issue. Tap Retry or ask again if you need more.)"

        internal suspend fun streamWithFailover(
            primaryStream: suspend (onChunk: suspend (String) -> Unit) -> String,
            fallbackStream: suspend (onChunk: suspend (String) -> Unit) -> String,
            onEmit: suspend (String) -> Unit,
            primaryTimeoutMs: Long = AiModelConfig.PRIMARY_TIMEOUT_MS,
            fallbackTimeoutMs: Long = AiModelConfig.FALLBACK_TIMEOUT_MS,
            isTransient: (Throwable) -> Boolean = ::isTransientAiFailure
        ): String {
            var lastEmitted = ""
            val wrappedEmit: suspend (String) -> Unit = { partial ->
                if (partial.isNotEmpty()) {
                    lastEmitted = partial
                    onEmit(partial)
                }
            }

            return try {
                withTimeout(primaryTimeoutMs) {
                    primaryStream(wrappedEmit)
                }
            } catch (e: TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
                if (lastEmitted.isNotEmpty()) {
                    Log.w(TAG, "Primary stream timed out after partial output; keeping partial reply without fallback", e)
                    val finalized = lastEmitted.trimEnd() + PARTIAL_INTERRUPTION_NOTE
                    onEmit(finalized)
                    return finalized
                }
                Log.w(TAG, "Primary model timed out before any output; falling back to ${AiModelConfig.FALLBACK_MODEL_NAME}", e)
                runFallback(fallbackStream, fallbackTimeoutMs, onEmit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (lastEmitted.isNotEmpty()) {
                    if (isTransient(e)) {
                        Log.w(TAG, "Primary stream failed transiently after partial output; keeping partial reply without fallback", e)
                        val finalized = lastEmitted.trimEnd() + PARTIAL_INTERRUPTION_NOTE
                        onEmit(finalized)
                        return finalized
                    }
                    Log.e(TAG, "Primary stream failed non-transiently after partial output", e)
                    throw IllegalStateException(friendlyErrorMessage(e), e)
                }
                if (!isTransient(e)) {
                    Log.e(TAG, "Primary tutor request failed (non-transient)", e)
                    throw IllegalStateException(friendlyErrorMessage(e), e)
                }
                Log.w(TAG, "Primary model hit transient error before output; falling back to ${AiModelConfig.FALLBACK_MODEL_NAME}", e)
                runFallback(fallbackStream, fallbackTimeoutMs, onEmit)
            }
        }

        private suspend fun runFallback(
            fallbackStream: suspend (onChunk: suspend (String) -> Unit) -> String,
            fallbackTimeoutMs: Long,
            onEmit: suspend (String) -> Unit
        ): String {
            var lastEmitted = ""
            val wrappedEmit: suspend (String) -> Unit = { partial ->
                if (partial.isNotEmpty()) {
                    lastEmitted = partial
                    onEmit(partial)
                }
            }
            return try {
                withTimeout(fallbackTimeoutMs) {
                    fallbackStream(wrappedEmit)
                }
            } catch (e: TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
                if (lastEmitted.isNotEmpty()) {
                    val finalized = lastEmitted.trimEnd() + PARTIAL_INTERRUPTION_NOTE
                    onEmit(finalized)
                    return finalized
                }
                Log.e(TAG, "Fallback tutor request timed out", e)
                throw IllegalStateException("The tutor took too long to reply. Please try again.", e)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (lastEmitted.isNotEmpty() && isTransientAiFailure(e)) {
                    val finalized = lastEmitted.trimEnd() + PARTIAL_INTERRUPTION_NOTE
                    onEmit(finalized)
                    return finalized
                }
                Log.e(TAG, "Fallback tutor request failed", e)
                throw IllegalStateException(friendlyErrorMessage(e), e)
            }
        }

        private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
        private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
        private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
            "unavailable",
            "overloaded",
            "high demand",
            "resource exhausted",
            "resource_exhausted",
            "quota",
            "rate limit",
            "too many requests",
            "deadline exceeded"
        )

        fun sanitizeUserPrompt(raw: String): String {
            return raw.trim().take(AiModelConfig.MAX_PROMPT_LENGTH)
        }

        internal fun isTransientServerMessage(message: String?): Boolean {
            val normalized = message.orEmpty().lowercase()
            if ("app check" in normalized || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(normalized)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(normalized) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in normalized }
        }

        internal fun isTransientAiFailure(e: Throwable): Boolean {
            if (e is RequestTimeoutException || e is QuotaExceededException) {
                return true
            }
            if (e is ServerException) {
                return isTransientServerMessage(e.message)
            }
            return false
        }

        internal fun friendlyErrorMessage(e: Throwable): String {
            val raw = e.message.orEmpty().lowercase()
            return when {
                e is TimeoutCancellationException || e is RequestTimeoutException || "deadline exceeded" in raw ->
                    "The tutor took too long to reply. Please try again."
                "app check" in raw || "403" in raw || "permission denied" in raw || "unauthorized" in raw ->
                    "AI Tutor access couldn't be verified right now. Please try again later; all offline lessons still work."
                e is QuotaExceededException || "429" in raw || "quota" in raw || "rate limit" in raw || "resource_exhausted" in raw ->
                    "The AI Tutor is busy right now (rate limit reached). Please wait a moment and try again."
                "not found" in raw || "model" in raw && "404" in raw ->
                    "The AI Tutor model is temporarily unavailable. Please try again later."
                "unknownhost" in raw || "unable to resolve host" in raw || "network" in raw || "connect" in raw ->
                    "Couldn't reach the AI Tutor. Check your internet connection and try again."
                "503" in raw || "unavailable" in raw || "overloaded" in raw ->
                    "The AI Tutor service is temporarily overloaded. Please try again shortly."
                e is IllegalArgumentException ->
                    e.message ?: "Please enter a valid question."
                else ->
                    "Couldn't reach the HSK 1 Tutor right now. All offline lessons, flashcards, and quizzes still work."
            }
        }

        /**
         * Ensures chat history passed to Gemini startChat starts with a user turn,
         * excludes error/blank messages, keeps at most the last 10 turns, and strictly
         * alternates user/model roles.
         */
        internal fun sanitizeChatHistory(history: List<TutorChatMessage>): List<TutorChatMessage> {
            val cleaned = history
                .filter { !it.isError && it.text.isNotBlank() }
                .takeLast(AiModelConfig.MAX_HISTORY_TURNS)
                .dropWhile { !it.isUser }

            val alternating = mutableListOf<TutorChatMessage>()
            for (msg in cleaned) {
                val last = alternating.lastOrNull()
                if (last != null && last.isUser == msg.isUser) {
                    alternating[alternating.lastIndex] = msg
                } else {
                    alternating.add(msg)
                }
            }
            // Drop trailing user turn because the new userPrompt is sent immediately after history.
            if (alternating.lastOrNull()?.isUser == true) {
                alternating.removeAt(alternating.lastIndex)
            }
            return alternating
        }
    }
}
