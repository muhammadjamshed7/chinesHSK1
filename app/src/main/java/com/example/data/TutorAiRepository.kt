package com.example.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.content
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout

private const val TAG = "TutorAiRepository"

private const val TUTOR_SYSTEM_PROMPT =
    "You are a friendly HSK 1 Chinese tutor. Use simple English, keep answers short, always give pinyin with tone marks next to hanzi, and stay within HSK 1 level vocabulary and grammar."

data class TutorChatMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val isError: Boolean = false
)

class TutorAiRepository(private val context: Context) {

    // Lazily initialized so Firebase.ai is only evaluated on first tutor request after App Check is wired
    private val model by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            systemInstruction = content {
                text(TUTOR_SYSTEM_PROMPT)
            }
        )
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
        val chatHistory: List<Content> = sanitizeChatHistory(history)
            .map { msg ->
                content(role = if (msg.isUser) "user" else "model") {
                    text(msg.text)
                }
            }

        val accumulated = StringBuilder()
        try {
            withTimeout(60_000L) {
                val chat = model.startChat(history = chatHistory)
                chat.sendMessageStream(userPrompt).collect { chunk ->
                    val piece = chunk.text.orEmpty()
                    if (piece.isNotEmpty()) {
                        accumulated.append(piece)
                        emit(accumulated.toString())
                    }
                }
            }
            if (accumulated.isBlank()) {
                throw IllegalStateException("The tutor returned an empty reply. Please try again.")
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Tutor request timed out", e)
            throw IllegalStateException("The tutor took too long to reply. Please try again.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Tutor generation failed", e)
            throw e
        }
    }

    fun buildWordExplainPrompt(word: HskWord): String {
        return "Explain the HSK 1 grammar and usage of ${word.hanzi} (${word.pinyin}, \"${word.english}\", ${word.partOfSpeech}) in simple English. Then give 3 extra HSK 1 example sentences. For each sentence, provide hanzi, pinyin with tone marks, and English translation."
    }

    companion object {
        /**
         * Ensures chat history passed to Gemini startChat starts with a user turn,
         * excludes error/blank messages, keeps at most the last 10 turns, and strictly
         * alternates user/model roles.
         */
        internal fun sanitizeChatHistory(history: List<TutorChatMessage>): List<TutorChatMessage> {
            val cleaned = history
                .filter { !it.isError && it.text.isNotBlank() }
                .takeLast(10)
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
            // Also drop a trailing user turn because the new userPrompt is sent immediately after history
            if (alternating.lastOrNull()?.isUser == true) {
                alternating.removeAt(alternating.lastIndex)
            }
            return alternating
        }
    }
}
