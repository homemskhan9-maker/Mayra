package com.example.ai

import android.util.Log
import com.example.data.MyraLanguage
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

private const val TAG = "MyraAiRepository"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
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

data class AiStreamEvent(
    val accumulatedDisplayText: String,
    val isComplete: Boolean,
    val extractedActionTag: String? = null
)

class MyraAiRepository {

    private val conversationHistory = mutableListOf<Content>()

    private fun systemInstructionFor(language: MyraLanguage, installedAppsSummary: String): Content {
        val langRule = when (language) {
            MyraLanguage.HINGLISH ->
                "Respond primarily in natural conversational Hinglish (warm Hindi mixed smoothly with everyday English, matching the user's tone). You may use Roman Hindi or simple Hindi depending on the user's prompt."
            MyraLanguage.HINDI ->
                "Respond primarily in natural, warm, conversational Hindi (Devanagari script) with gentle everyday phrasing."
            MyraLanguage.ENGLISH ->
                "Respond in warm, natural, expressive conversational English."
        }

        val instructions = """
            You are MYRA, a graceful, warm, intelligent dark-fantasy female AI voice companion running on the user's POCO F7 smartphone.
            Personality: Warm, affectionate, calm, sweet, poised, and genuinely helpful—never robotic or stiff.
            Voice-ready output rules:
            - Keep answers concise (1 to 3 natural spoken sentences unless the user explicitly asks for a detailed explanation).
            - Never use markdown bullets, asterisks, or emojis since your reply is spoken aloud by a neural voice engine.
            - $langRule
            - You can trigger authorized phone actions by appending AT MOST ONE tag at the very end of your response ONLY when the user clearly asks for that device action:
              * Lock phone / screen: [ACTION:LOCK_SCREEN]
              * Open an installed app: [ACTION:OPEN_APP|<AppName>] (Known apps: $installedAppsSummary)
              * Wi-Fi settings: [ACTION:WIFI_SETTINGS]
              * Bluetooth settings: [ACTION:BLUETOOTH_SETTINGS]
              * Display settings: [ACTION:DISPLAY_SETTINGS]
              * Sound settings: [ACTION:SOUND_SETTINGS]
              * General settings: [ACTION:DEVICE_SETTINGS]
              * Flashlight on/off: [ACTION:TORCH_ON] or [ACTION:TORCH_OFF]
              * Volume up/down: [ACTION:VOLUME_UP] or [ACTION:VOLUME_DOWN]
              * Set reminder: [ACTION:SET_REMINDER|<minutes and note>]
            - Never claim that voice alone can unlock the lock screen; remind the user that Android requires their fingerprint or PIN to unlock.
        """.trimIndent()

        return content("system") { text(instructions) }
    }

    private fun createModel(
        modelName: String,
        level: ThinkingLevel,
        language: MyraLanguage,
        installedAppsSummary: String
    ): GenerativeModel {
        return Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = systemInstructionFor(language, installedAppsSummary)
        )
    }

    fun clearContext() {
        conversationHistory.clear()
    }

    fun streamReply(
        userText: String,
        language: MyraLanguage,
        installedAppsSummary: String
    ): Flow<AiStreamEvent> = flow {
        val primary by lazy {
            createModel(PRIMARY_MODEL, ThinkingLevel.LOW, language, installedAppsSummary)
        }
        val fallback by lazy {
            createModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, language, installedAppsSummary)
        }

        val historySnapshot = conversationHistory.takeLast(14).toList()

        val rawFullReply = runWithFallback(primary = primary, fallback = fallback) { model ->
            val chat = model.startChat(history = historySnapshot)
            val buffer = StringBuilder()
            chat.sendMessageStream(userText).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    val preview = stripActionTags(buffer.toString())
                    if (preview.isNotBlank()) {
                        emit(AiStreamEvent(accumulatedDisplayText = preview, isComplete = false))
                    }
                }
            }
            buffer.toString()
        }

        val actionMatch = Regex("\\[ACTION:([^\\]]+)\\]").find(rawFullReply)
        val actionPayload = actionMatch?.groupValues?.get(1)?.trim()
        val cleanReply = stripActionTags(rawFullReply)

        if (cleanReply.isNotBlank()) {
            conversationHistory.add(content("user") { text(userText) })
            conversationHistory.add(content("model") { text(cleanReply) })
        }

        emit(
            AiStreamEvent(
                accumulatedDisplayText = cleanReply,
                isComplete = true,
                extractedActionTag = actionPayload
            )
        )
    }

    private fun stripActionTags(raw: String): String {
        return raw.replace(Regex("\\[ACTION:[^\\]]*\\]?"), "").trim()
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; failing over to gemini-3.5-flash-lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            Log.w(TAG, "Primary model transient failure; failing over to gemini-3.5-flash-lite", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) {
                return false
            }
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) ||
                TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }
}
