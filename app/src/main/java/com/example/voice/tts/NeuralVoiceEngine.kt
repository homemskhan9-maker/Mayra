@file:OptIn(PublicPreviewAPI::class)

package com.example.voice.tts

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.PlaybackParams
import android.util.Log
import com.example.data.MyraLanguage
import com.example.data.MyraVoice
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.InlineDataPart
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.SpeechMetadata
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlin.math.sqrt

private const val TAG = "NeuralVoiceEngine"
private const val SAMPLE_RATE_HZ = 24000
private const val PRIMARY_TTS_MODEL = "gemini-3.8-flash-tts"
private const val FALLBACK_TTS_MODEL = "gemini-3.8-flash-lite-tts"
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

class NeuralVoiceEngine {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var activeSpeakJob: Job? = null

    @Volatile
    private var currentAudioTrack: AudioTrack? = null

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _isSynthesizing = MutableStateFlow(false)
    val isSynthesizing: StateFlow<Boolean> = _isSynthesizing.asStateFlow()

    private val _speechAmplitude = MutableStateFlow(0f)
    val speechAmplitude: StateFlow<Float> = _speechAmplitude.asStateFlow()

    private val _voiceError = MutableStateFlow<String?>(null)
    val voiceError: StateFlow<String?> = _voiceError.asStateFlow()

    private fun buildModel(modelName: String, voice: MyraVoice): GenerativeModel {
        val config = generationConfig {
            responseModalities = listOf(ResponseModality.AUDIO)
            speechConfig = SpeechConfig(voice = Voice(voice.apiName))
        }
        return Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = config
        )
    }

    fun clearError() {
        _voiceError.value = null
    }

    fun speak(
        text: String,
        voice: MyraVoice,
        language: MyraLanguage,
        speed: Float,
        volume: Float,
        emotionStyle: String = "warm, sweet, soft human female voice, natural breathing pauses, gentle expressive intonation",
        onComplete: (() -> Unit)? = null
    ) {
        val cleaned = text
            .replace(Regex("\\[ACTION:[^\\]]*\\]"), "")
            .replace("**", "")
            .replace("*", "")
            .trim()
        if (cleaned.isEmpty()) {
            onComplete?.invoke()
            return
        }

        stop()
        _voiceError.value = null

        activeSpeakJob = scope.launch {
            _isSynthesizing.value = true
            var audioTrack: AudioTrack? = null
            try {
                val styleInstruction = buildString {
                    append(emotionStyle)
                    when (language) {
                        MyraLanguage.HINGLISH -> append(", natural conversational Hindi and English Hinglish pronunciation")
                        MyraLanguage.HINDI -> append(", clear natural Hindi pronunciation")
                        MyraLanguage.ENGLISH -> append(", natural warm English pronunciation")
                    }
                }

                val prompt = content {
                    text(
                        text = cleaned,
                        speechMetadata = SpeechMetadata(style = styleInstruction)
                    )
                }

                audioTrack = createStreamingAudioTrack(speed = speed, volume = volume)
                currentAudioTrack = audioTrack

                var hasReceivedAudio = false

                runWithFallback(voice = voice) { model ->
                    model.generateContentStream(prompt).collect { chunk ->
                        currentCoroutineContext().ensureActive()
                        val parts = chunk.candidates.firstOrNull()?.content?.parts.orEmpty()
                        for (part in parts) {
                            if (part is InlineDataPart) {
                                val pcmBytes = part.inlineData
                                if (pcmBytes.isNotEmpty()) {
                                    if (!hasReceivedAudio) {
                                        hasReceivedAudio = true
                                        _isSynthesizing.value = false
                                        _isSpeaking.value = true
                                        audioTrack.play()
                                    }
                                    writePcmWithAmplitudeTracking(audioTrack, pcmBytes)
                                }
                            }
                        }
                    }
                }

                if (!hasReceivedAudio) {
                    _voiceError.value = "Neural voice returned no audio stream."
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Neural TTS timed out", e)
                _voiceError.value = "Neural voice timed out. Check internet connection and try again."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Neural TTS failed", e)
                _voiceError.value = e.localizedMessage ?: "Neural voice synthesis failed."
            } finally {
                _isSynthesizing.value = false
                _isSpeaking.value = false
                _speechAmplitude.value = 0f
                releaseTrack(audioTrack)
                if (currentAudioTrack === audioTrack) {
                    currentAudioTrack = null
                }
                withContext(Dispatchers.Main) {
                    onComplete?.invoke()
                }
            }
        }
    }

    fun stop() {
        activeSpeakJob?.cancel()
        activeSpeakJob = null
        releaseTrack(currentAudioTrack)
        currentAudioTrack = null
        _isSynthesizing.value = false
        _isSpeaking.value = false
        _speechAmplitude.value = 0f
    }

    private suspend fun <T> runWithFallback(
        voice: MyraVoice,
        block: suspend (GenerativeModel) -> T
    ): T {
        val primary = buildModel(PRIMARY_TTS_MODEL, voice)
        val fallback = buildModel(FALLBACK_TTS_MODEL, voice)
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary neural TTS timed out; failing over to lite TTS", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            Log.w(TAG, "Primary neural TTS transient failure; failing over to lite TTS", e)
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

    private fun createStreamingAudioTrack(speed: Float, volume: Float): AudioTrack {
        val minBufSize = AudioTrack.getMinBufferSize(
            SAMPLE_RATE_HZ,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(8192)

        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANT)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(SAMPLE_RATE_HZ)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(minBufSize * 4)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()

        track.setVolume(volume.coerceIn(0f, 1f))
        try {
            track.playbackParams = PlaybackParams().setSpeed(speed.coerceIn(0.75f, 1.35f))
        } catch (e: Exception) {
            Log.w(TAG, "PlaybackParams speed adjustment unsupported on current route", e)
        }
        return track
    }

    private suspend fun writePcmWithAmplitudeTracking(track: AudioTrack, pcmBytes: ByteArray) {
        // Slice into ~40ms windows (24000 Hz * 2 bytes * 0.04s = 1920 bytes) for accurate lip-sync
        val windowSize = 1920
        var offset = 0
        while (offset < pcmBytes.size) {
            currentCoroutineContext().ensureActive()
            val count = minOf(windowSize, pcmBytes.size - offset)
            val amp = computeNormalizedRms(pcmBytes, offset, count)
            _speechAmplitude.value = amp
            val written = track.write(pcmBytes, offset, count, AudioTrack.WRITE_BLOCKING)
            if (written < 0) {
                Log.w(TAG, "AudioTrack write error code: $written")
                break
            }
            offset += count
        }
    }

    private fun computeNormalizedRms(bytes: ByteArray, offset: Int, length: Int): Float {
        if (length < 2) return 0f
        var sumSq = 0.0
        var sampleCount = 0
        var i = offset
        while (i + 1 < offset + length) {
            val lo = bytes[i].toInt() and 0xFF
            val hi = bytes[i + 1].toInt()
            val sample = (hi shl 8) or lo
            sumSq += sample.toDouble() * sample.toDouble()
            sampleCount++
            i += 2
        }
        if (sampleCount == 0) return 0f
        val rms = sqrt(sumSq / sampleCount)
        return (rms / 9000.0).toFloat().coerceIn(0f, 1f)
    }

    private fun releaseTrack(track: AudioTrack?) {
        if (track == null) return
        try {
            if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                track.pause()
                track.flush()
                track.stop()
            }
            track.release()
        } catch (e: Exception) {
            Log.w(TAG, "AudioTrack release warning", e)
        }
    }
}
