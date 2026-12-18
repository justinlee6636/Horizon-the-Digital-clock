package com.example.ai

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

private const val TAG = "SamiAiService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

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

sealed interface SamiStreamEvent {
    data class Chunk(val accumulatedText: String) : SamiStreamEvent
    data class Completed(val fullText: String) : SamiStreamEvent
}

class SamiAiService {

    private val sharedInstruction = content {
        text(
            "You are Sami, a friendly, warm, witty, and capable multi-language voice assistant inside the Horizon clock, weather, and calendar app. " +
                "The user activates you by saying 'Sami' or 'Hello Sami' in any language and can ask you anything at all—general knowledge, alarms, time reminders, music, translations, math, jokes, or questions about the current time, timezone, weather, battery, or date. " +
                "If the user asks you to set an alarm, append [HORIZON_ALARM|HH:MM|Label] (24-hour HH:MM) at the very end of your response. " +
                "If the user asks you to set a time reminder or ring them at a time, append [HORIZON_REMINDER|HH:MM|Label] at the very end. " +
                "If they want to preview the ringing alarm screen, append [HORIZON_PREVIEW_ALARM]. " +
                "If they ask to open or play music on Spotify or YouTube Music, append [HORIZON_MUSIC_SERVICE|SPOTIFY|search query or empty] or [HORIZON_MUSIC_SERVICE|YOUTUBE_MUSIC|search query or empty] at the very end. " +
                "If they ask to play built-in music, append [HORIZON_PLAY_MUSIC]. " +
                "Always reply in the same language the user speaks or writes in (unless a Preferred response language is explicitly set or the user asks for another language). " +
                "Keep your responses clear, natural, and concise so they sound great when spoken aloud. Avoid markdown formatting like asterisks, bullet symbols, or code blocks unless the user specifically asks for code."
        )
    }

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = sharedInstruction,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryModel by lazy {
        createModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        createModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary Gemini model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary Gemini model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    fun askSamiStream(
        userRequest: String,
        ambientContextSummary: String,
        history: List<Content>
    ): Flow<SamiStreamEvent> = flow {
        val contextualMessage = buildString {
            append("[Live Horizon Context: ")
            append(ambientContextSummary)
            append("]\nUser request: ")
            append(userRequest)
        }

        val fullText = runWithFallback { model ->
            val chat = model.startChat(history = history)
            val accumulated = StringBuilder()
            chat.sendMessageStream(contextualMessage).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    emit(SamiStreamEvent.Chunk(accumulated.toString()))
                }
            }
            accumulated.toString()
        }

        if (fullText.isBlank()) {
            throw IllegalStateException("Sami received an empty response. Please try again.")
        }
        emit(SamiStreamEvent.Completed(fullText.trim()))
    }
}
