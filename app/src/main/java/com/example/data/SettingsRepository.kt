package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.myraDataStore: DataStore<Preferences> by preferencesDataStore(name = "myra_settings")

class SettingsRepository(private val context: Context) {

    private object Keys {
        val WAKE_WORD_ENABLED = booleanPreferencesKey("wake_word_enabled")
        val ALWAYS_LISTENING = booleanPreferencesKey("always_listening")
        val SELECTED_VOICE = stringPreferencesKey("selected_voice")
        val VOICE_SPEED = floatPreferencesKey("voice_speed")
        val VOICE_VOLUME = floatPreferencesKey("voice_volume")
        val SPEAKER_ENABLED = booleanPreferencesKey("speaker_enabled")
        val LANGUAGE_MODE = stringPreferencesKey("language_mode")
        val AVATAR_VIEW = stringPreferencesKey("avatar_view")
        val ANIMATION_QUALITY = stringPreferencesKey("animation_quality")
        val SHOW_SUBTITLES = booleanPreferencesKey("show_subtitles")
        val SMART_LOCK_BIOMETRIC_GATE = booleanPreferencesKey("smart_lock_biometric_gate")
    }

    val settingsFlow: Flow<MyraSettings> = context.myraDataStore.data.map { prefs ->
        MyraSettings(
            wakeWordEnabled = prefs[Keys.WAKE_WORD_ENABLED] ?: true,
            alwaysListeningEnabled = prefs[Keys.ALWAYS_LISTENING] ?: false,
            selectedVoice = prefs[Keys.SELECTED_VOICE]?.let { name ->
                MyraVoice.entries.firstOrNull { it.name == name }
            } ?: MyraVoice.SULAFAT,
            voiceSpeed = (prefs[Keys.VOICE_SPEED] ?: 1.0f).coerceIn(0.75f, 1.35f),
            voiceVolume = (prefs[Keys.VOICE_VOLUME] ?: 0.92f).coerceIn(0.15f, 1.0f),
            speakerEnabled = prefs[Keys.SPEAKER_ENABLED] ?: true,
            languageMode = prefs[Keys.LANGUAGE_MODE]?.let { name ->
                MyraLanguage.entries.firstOrNull { it.name == name }
            } ?: MyraLanguage.HINGLISH,
            avatarView = prefs[Keys.AVATAR_VIEW]?.let { name ->
                AvatarView.entries.firstOrNull { it.name == name }
            } ?: AvatarView.FRONT,
            animationQuality = prefs[Keys.ANIMATION_QUALITY]?.let { name ->
                AnimationQuality.entries.firstOrNull { it.name == name }
            } ?: AnimationQuality.HIGH,
            showLiveSubtitles = prefs[Keys.SHOW_SUBTITLES] ?: true,
            smartLockBiometricGate = prefs[Keys.SMART_LOCK_BIOMETRIC_GATE] ?: true
        )
    }

    suspend fun setWakeWordEnabled(enabled: Boolean) {
        context.myraDataStore.edit { it[Keys.WAKE_WORD_ENABLED] = enabled }
    }

    suspend fun setAlwaysListeningEnabled(enabled: Boolean) {
        context.myraDataStore.edit { it[Keys.ALWAYS_LISTENING] = enabled }
    }

    suspend fun setSelectedVoice(voice: MyraVoice) {
        context.myraDataStore.edit { it[Keys.SELECTED_VOICE] = voice.name }
    }

    suspend fun setVoiceSpeed(speed: Float) {
        context.myraDataStore.edit { it[Keys.VOICE_SPEED] = speed.coerceIn(0.75f, 1.35f) }
    }

    suspend fun setVoiceVolume(volume: Float) {
        context.myraDataStore.edit { it[Keys.VOICE_VOLUME] = volume.coerceIn(0.15f, 1.0f) }
    }

    suspend fun setSpeakerEnabled(enabled: Boolean) {
        context.myraDataStore.edit { it[Keys.SPEAKER_ENABLED] = enabled }
    }

    suspend fun setLanguageMode(language: MyraLanguage) {
        context.myraDataStore.edit { it[Keys.LANGUAGE_MODE] = language.name }
    }

    suspend fun setAvatarView(view: AvatarView) {
        context.myraDataStore.edit { it[Keys.AVATAR_VIEW] = view.name }
    }

    suspend fun setAnimationQuality(quality: AnimationQuality) {
        context.myraDataStore.edit { it[Keys.ANIMATION_QUALITY] = quality.name }
    }

    suspend fun setShowLiveSubtitles(enabled: Boolean) {
        context.myraDataStore.edit { it[Keys.SHOW_SUBTITLES] = enabled }
    }

    suspend fun setSmartLockBiometricGate(enabled: Boolean) {
        context.myraDataStore.edit { it[Keys.SMART_LOCK_BIOMETRIC_GATE] = enabled }
    }
}
