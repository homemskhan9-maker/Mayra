package com.example.ui

import android.app.Application
import android.util.Log
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.CommandOutcome
import com.example.ai.DeviceCommandExecutor
import com.example.ai.MyraAiRepository
import com.example.avatar.AvatarPresenceState
import com.example.data.AnimationQuality
import com.example.data.AvatarView
import com.example.data.MyraLanguage
import com.example.data.MyraSettings
import com.example.data.MyraVoice
import com.example.data.SettingsRepository
import com.example.smartlock.BiometricStatus
import com.example.smartlock.LockExecutionResult
import com.example.smartlock.SmartLockManager
import com.example.voice.stt.VoiceRecognizerManager
import com.example.voice.tts.NeuralVoiceEngine
import com.example.wakeword.MyraWakeWordService
import com.example.wakeword.WakeWordBus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val TAG = "MyraViewModel"

data class ChatMessage(
    val id: Long,
    val isFromUser: Boolean,
    val text: String,
    val actionBadge: String? = null
)

data class MyraUiState(
    val settings: MyraSettings = MyraSettings(),
    val presenceState: AvatarPresenceState = AvatarPresenceState.IDLE,
    val speechAmplitude: Float = 0f,
    val micAmplitude: Float = 0f,
    val messages: List<ChatMessage> = emptyList(),
    val liveSubtitle: String = "Namaste! Main MYRA hoon. Tap the mic or say \"Hey MYRA\" anytime.",
    val partialTranscript: String = "",
    val activeActionBadge: String? = null,
    val errorBanner: String? = null,
    val isWakeServiceRunning: Boolean = false,
    val isDeviceAdminActive: Boolean = false,
    val biometricStatus: BiometricStatus = BiometricStatus.UNAVAILABLE,
    val isIgnoringBatteryOptimizations: Boolean = false,
    val navigateToSmartLockPrompt: Boolean = false,
    val smartLockVerifyStatus: String? = null
)

class MyraViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val settingsRepository = SettingsRepository(appContext)
    private val aiRepository = MyraAiRepository()
    private val neuralVoice = NeuralVoiceEngine()
    private val voiceRecognizer = VoiceRecognizerManager(appContext)
    val smartLockManager = SmartLockManager(appContext)
    private val commandExecutor = DeviceCommandExecutor(appContext, smartLockManager)

    private var activeAiJob: Job? = null

    private val _messages = MutableStateFlow<List<ChatMessage>>(emptyList())
    private val _liveSubtitle = MutableStateFlow(
        "Namaste! Main MYRA hoon. Tap the mic or say \"Hey MYRA\" anytime."
    )
    private val _isThinking = MutableStateFlow(false)
    private val _activeActionBadge = MutableStateFlow<String?>(null)
    private val _errorBanner = MutableStateFlow<String?>(null)
    private val _navigateToSmartLockPrompt = MutableStateFlow(false)
    private val _smartLockVerifyStatus = MutableStateFlow<String?>(null)
    private val _systemStatusTick = MutableStateFlow(0)

    private val settingsState: StateFlow<MyraSettings> = settingsRepository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, MyraSettings())

    val uiState: StateFlow<MyraUiState> = combine(
        settingsState,
        combine(
            neuralVoice.isSpeaking,
            neuralVoice.isSynthesizing,
            neuralVoice.speechAmplitude,
            voiceRecognizer.isListening,
            voiceRecognizer.micAmplitude
        ) { speaking, synthesizing, speechAmp, listening, micAmp ->
            VoiceTelemetry(speaking, synthesizing, speechAmp, listening, micAmp)
        },
        combine(
            _messages,
            _liveSubtitle,
            voiceRecognizer.partialText,
            _isThinking,
            _activeActionBadge
        ) { msgs, subtitle, partial, thinking, badge ->
            ConversationTelemetry(msgs, subtitle, partial, thinking, badge)
        },
        combine(
            _errorBanner,
            neuralVoice.voiceError,
            voiceRecognizer.errorMessage,
            WakeWordBus.isServiceRunning,
            _systemStatusTick
        ) { aiErr, ttsErr, sttErr, wakeRunning, _ ->
            SystemTelemetry(
                error = aiErr ?: ttsErr ?: sttErr,
                wakeRunning = wakeRunning
            )
        },
        combine(_navigateToSmartLockPrompt, _smartLockVerifyStatus) { navLock, verifyMsg ->
            navLock to verifyMsg
        }
    ) { settings, voice, convo, sys, lockPair ->
        val presence = when {
            voice.listening -> AvatarPresenceState.LISTENING
            convo.thinking || voice.synthesizing -> AvatarPresenceState.THINKING
            voice.speaking -> AvatarPresenceState.SPEAKING
            else -> AvatarPresenceState.IDLE
        }

        // Pause background wake service while active mic or speaking is running
        WakeWordBus.setPausedForActiveMic(
            voice.listening || voice.speaking || voice.synthesizing || convo.thinking
        )

        MyraUiState(
            settings = settings,
            presenceState = presence,
            speechAmplitude = voice.speechAmp,
            micAmplitude = voice.micAmp,
            messages = convo.messages,
            liveSubtitle = convo.subtitle,
            partialTranscript = convo.partial,
            activeActionBadge = convo.badge,
            errorBanner = sys.error,
            isWakeServiceRunning = sys.wakeRunning,
            isDeviceAdminActive = smartLockManager.isDeviceAdminActive(),
            biometricStatus = smartLockManager.getBiometricStatus(),
            isIgnoringBatteryOptimizations = smartLockManager.isIgnoringBatteryOptimizations(),
            navigateToSmartLockPrompt = lockPair.first,
            smartLockVerifyStatus = lockPair.second
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, MyraUiState())

    init {
        viewModelScope.launch {
            WakeWordBus.events.collect { detection ->
                if (!settingsState.value.wakeWordEnabled) return@collect
                if (detection.trailingCommand.isNotBlank()) {
                    sendUserInput(detection.trailingCommand)
                } else {
                    val greeting = when (settingsState.value.languageMode) {
                        MyraLanguage.HINDI -> "जी, बताइए? मैं सुन रही हूँ।"
                        MyraLanguage.HINGLISH -> "Haan ji, boliye? Main sun rahi hoon."
                        MyraLanguage.ENGLISH -> "Yes? I'm listening."
                    }
                    _liveSubtitle.value = greeting
                    if (settingsState.value.speakerEnabled) {
                        speakWithNeuralVoice(greeting) {
                            startVoiceCapture()
                        }
                    } else {
                        startVoiceCapture()
                    }
                }
            }
        }
    }

    fun refreshSystemStatuses() {
        _systemStatusTick.update { it + 1 }
    }

    fun consumeSmartLockNavigationFlag() {
        _navigateToSmartLockPrompt.value = false
    }

    fun dismissError() {
        _errorBanner.value = null
        neuralVoice.clearError()
        voiceRecognizer.clearError()
    }

    fun startVoiceCapture() {
        dismissError()
        neuralVoice.stop()
        if (voiceRecognizer.isListening.value) {
            voiceRecognizer.stopListening()
            return
        }
        WakeWordBus.setPausedForActiveMic(true)
        voiceRecognizer.startListening(
            language = settingsState.value.languageMode,
            onFinalResult = { recognizedText ->
                sendUserInput(recognizedText)
            },
            onEnded = {
                WakeWordBus.setPausedForActiveMic(false)
            }
        )
    }

    fun stopAllVoiceActivity() {
        voiceRecognizer.stopListening()
        neuralVoice.stop()
        activeAiJob?.cancel()
        _isThinking.value = false
    }

    fun sendUserInput(rawText: String) {
        val text = rawText.trim()
        if (text.isEmpty()) return

        dismissError()
        neuralVoice.stop()
        _activeActionBadge.value = null

        val userMsg = ChatMessage(
            id = System.currentTimeMillis(),
            isFromUser = true,
            text = text
        )
        _messages.update { it + userMsg }

        val currentSettings = settingsState.value

        // Fast-path local device commands (Smart Lock, Time/Date, Open Apps, Torch, Volume, Reminders)
        when (val localOutcome = commandExecutor.tryExecuteUserUtterance(text, currentSettings.languageMode)) {
            is CommandOutcome.Handled -> {
                _activeActionBadge.value = localOutcome.actionBadge
                _liveSubtitle.value = localOutcome.spokenMessage
                _messages.update {
                    it + ChatMessage(
                        id = System.currentTimeMillis() + 1,
                        isFromUser = false,
                        text = localOutcome.spokenMessage,
                        actionBadge = localOutcome.actionBadge
                    )
                }
                if (localOutcome.requiresDeviceAdminPrompt) {
                    _navigateToSmartLockPrompt.value = true
                }
                if (currentSettings.speakerEnabled) {
                    speakWithNeuralVoice(localOutcome.spokenMessage)
                }
                return
            }
            CommandOutcome.NotLocalCommand -> Unit
        }

        // Stream conversational reply from Firebase AI Logic (gemini-4-hydrogen -> gemini-3.5-flash-lite failover)
        activeAiJob?.cancel()
        activeAiJob = viewModelScope.launch {
            _isThinking.value = true
            _liveSubtitle.value = "MYRA is thinking..."
            try {
                val installedSummary = commandExecutor.getInstalledAppNamesSummary()
                var finalText = ""
                var actionTag: String? = null

                aiRepository.streamReply(
                    userText = text,
                    language = currentSettings.languageMode,
                    installedAppsSummary = installedSummary
                ).collect { event ->
                    if (event.accumulatedDisplayText.isNotBlank()) {
                        _isThinking.value = false
                        _liveSubtitle.value = event.accumulatedDisplayText
                        finalText = event.accumulatedDisplayText
                    }
                    if (event.isComplete) {
                        actionTag = event.extractedActionTag
                    }
                }

                var badge: String? = null
                if (!actionTag.isNullOrBlank()) {
                    val outcome = commandExecutor.executeStructuredTag(actionTag!!, currentSettings.languageMode)
                    if (outcome is CommandOutcome.Handled) {
                        badge = outcome.actionBadge
                        _activeActionBadge.value = badge
                        if (outcome.requiresDeviceAdminPrompt) {
                            _navigateToSmartLockPrompt.value = true
                        }
                        if (finalText.isBlank()) {
                            finalText = outcome.spokenMessage
                        }
                    }
                }

                if (finalText.isNotBlank()) {
                    _liveSubtitle.value = finalText
                    _messages.update {
                        it + ChatMessage(
                            id = System.currentTimeMillis() + 2,
                            isFromUser = false,
                            text = finalText,
                            actionBadge = badge
                        )
                    }
                    if (currentSettings.speakerEnabled) {
                        speakWithNeuralVoice(finalText)
                    }
                } else {
                    _errorBanner.value = "MYRA received an empty response. Please try again."
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI conversation timed out", e)
                _errorBanner.value = "MYRA took too long to respond. Please check your connection."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI conversation failed", e)
                _errorBanner.value = e.localizedMessage ?: "Could not reach MYRA AI."
            } finally {
                _isThinking.value = false
            }
        }
    }

    fun previewSelectedVoice() {
        val s = settingsState.value
        val sample = when (s.languageMode) {
            MyraLanguage.HINDI -> "नमस्ते, मैं मायरा हूँ। आज मैं आपकी किस तरह सहायता कर सकती हूँ?"
            MyraLanguage.HINGLISH -> "Namaste! Main MYRA hoon, aapki voice companion. Boliye, aaj kya help karoon?"
            MyraLanguage.ENGLISH -> "Hello, I am MYRA, your personal companion. How can I help you today?"
        }
        _liveSubtitle.value = sample
        speakWithNeuralVoice(sample)
    }

    private fun speakWithNeuralVoice(text: String, onComplete: (() -> Unit)? = null) {
        val s = settingsState.value
        neuralVoice.speak(
            text = text,
            voice = s.selectedVoice,
            language = s.languageMode,
            speed = s.voiceSpeed,
            volume = s.voiceVolume,
            onComplete = onComplete
        )
    }

    fun setAvatarView(view: AvatarView) {
        viewModelScope.launch { settingsRepository.setAvatarView(view) }
    }

    fun toggleSpeaker() {
        viewModelScope.launch {
            val next = !settingsState.value.speakerEnabled
            settingsRepository.setSpeakerEnabled(next)
            if (!next) neuralVoice.stop()
        }
    }

    fun setWakeWordEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setWakeWordEnabled(enabled)
            if (!enabled && settingsState.value.alwaysListeningEnabled) {
                settingsRepository.setAlwaysListeningEnabled(false)
                MyraWakeWordService.stop(appContext)
            }
        }
    }

    fun setAlwaysListeningEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setAlwaysListeningEnabled(enabled)
            if (enabled) {
                settingsRepository.setWakeWordEnabled(true)
                MyraWakeWordService.start(appContext, settingsState.value.languageMode.speechLocaleTag)
            } else {
                MyraWakeWordService.stop(appContext)
            }
        }
    }

    fun setSelectedVoice(voice: MyraVoice) {
        viewModelScope.launch { settingsRepository.setSelectedVoice(voice) }
    }

    fun setVoiceSpeed(speed: Float) {
        viewModelScope.launch { settingsRepository.setVoiceSpeed(speed) }
    }

    fun setVoiceVolume(volume: Float) {
        viewModelScope.launch { settingsRepository.setVoiceVolume(volume) }
    }

    fun setLanguageMode(language: MyraLanguage) {
        viewModelScope.launch {
            settingsRepository.setLanguageMode(language)
            if (settingsState.value.alwaysListeningEnabled) {
                MyraWakeWordService.start(appContext, language.speechLocaleTag)
            }
        }
    }

    fun setAnimationQuality(quality: AnimationQuality) {
        viewModelScope.launch { settingsRepository.setAnimationQuality(quality) }
    }

    fun setShowLiveSubtitles(show: Boolean) {
        viewModelScope.launch { settingsRepository.setShowLiveSubtitles(show) }
    }

    fun setSmartLockBiometricGate(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setSmartLockBiometricGate(enabled) }
    }

    fun clearConversationHistory() {
        aiRepository.clearContext()
        _messages.value = emptyList()
        _activeActionBadge.value = null
        _liveSubtitle.value = "Conversation memory cleared. Ready when you are."
    }

    fun lockPhoneNowFromUi() {
        when (val result = smartLockManager.lockScreenNow()) {
            is LockExecutionResult.Locked -> {
                _smartLockVerifyStatus.value = "Screen locked via Device Admin."
            }
            is LockExecutionResult.AdminPermissionRequired -> {
                _navigateToSmartLockPrompt.value = true
                _smartLockVerifyStatus.value = "Device Admin permission is required before locking."
            }
            is LockExecutionResult.Failed -> {
                _smartLockVerifyStatus.value = result.reason
            }
        }
        refreshSystemStatuses()
    }

    fun verifyBiometricIdentity(activity: FragmentActivity) {
        smartLockManager.authenticateUser(
            activity = activity,
            title = "Unlock MYRA Security Check",
            subtitle = "Verify using POCO F7 Fingerprint or Screen PIN/Pattern",
            onSuccess = {
                _smartLockVerifyStatus.value = "Verified via Fingerprint / Device Credential."
            },
            onError = { msg ->
                _smartLockVerifyStatus.value = msg
            }
        )
    }

    override fun onCleared() {
        neuralVoice.stop()
        voiceRecognizer.stopListening()
        super.onCleared()
    }

    private data class VoiceTelemetry(
        val speaking: Boolean,
        val synthesizing: Boolean,
        val speechAmp: Float,
        val listening: Boolean,
        val micAmp: Float
    )

    private data class ConversationTelemetry(
        val messages: List<ChatMessage>,
        val subtitle: String,
        val partial: String,
        val thinking: Boolean,
        val badge: String?
    )

    private data class SystemTelemetry(
        val error: String?,
        val wakeRunning: Boolean
    )
}
