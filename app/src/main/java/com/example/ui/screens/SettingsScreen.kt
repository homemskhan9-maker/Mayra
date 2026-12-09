package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Animation
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AnimationQuality
import com.example.data.AvatarView
import com.example.data.MyraLanguage
import com.example.data.MyraVoice
import com.example.ui.MyraUiState
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.CrimsonGlow
import com.example.ui.theme.EmeraldStatus
import com.example.ui.theme.GlassPanel
import com.example.ui.theme.ImperialGold
import com.example.ui.theme.IvoryWhite
import com.example.ui.theme.MutedSilver
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.SubtleBorderGold
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    state: MyraUiState,
    hasMicPermission: Boolean,
    hasNotificationPermission: Boolean,
    onBack: () -> Unit,
    onWakeWordChanged: (Boolean) -> Unit,
    onAlwaysListeningChanged: (Boolean) -> Unit,
    onVoiceSelected: (MyraVoice) -> Unit,
    onPreviewVoice: () -> Unit,
    onVoiceSpeedChanged: (Float) -> Unit,
    onVoiceVolumeChanged: (Float) -> Unit,
    onLanguageSelected: (MyraLanguage) -> Unit,
    onAvatarViewSelected: (AvatarView) -> Unit,
    onAnimationQualitySelected: (AnimationQuality) -> Unit,
    onShowSubtitlesChanged: (Boolean) -> Unit,
    onRequestMicPermission: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onClearMemory: () -> Unit,
    onOpenSmartLock: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(ObsidianBlack, Color(0xFF100E17), ObsidianBlack)
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 600.dp)
                .padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("settings_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = ChampagneGold
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column {
                Text(
                    text = "MYRA SETTINGS",
                    style = MaterialTheme.typography.headlineSmall,
                    color = ChampagneGold
                )
                Text(
                    text = "Voice Engine • Wake Word • Avatar • Privacy",
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedSilver
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 600.dp)
                .verticalScroll(rememberScrollState())
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Wake Word & Always Listening
            SettingsSectionCard(title = "Hey MYRA Wake Word", icon = Icons.Filled.Mic) {
                SettingSwitchRow(
                    title = "Hey MYRA Wake Phrase",
                    subtitle = "Respond to \"Hey MYRA\" voice triggers",
                    checked = state.settings.wakeWordEnabled,
                    onCheckedChange = onWakeWordChanged,
                    testTag = "wake_word_switch"
                )
                SettingSwitchRow(
                    title = "Always Listening (Foreground Service)",
                    subtitle = "Shows persistent privacy notification & mic badge while active",
                    checked = state.settings.alwaysListeningEnabled,
                    onCheckedChange = onAlwaysListeningChanged,
                    testTag = "always_listening_switch"
                )
            }

            // 2. Neural Female Voice Selection & Tuning
            SettingsSectionCard(title = "Neural Female Voice", icon = Icons.Filled.RecordVoiceOver) {
                Text(
                    text = "Powered by Gemini Neural Speech (gemini-3.8-flash-tts) with natural Hindi, Hinglish, and English intonation.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MutedSilver
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    MyraVoice.entries.forEach { voice ->
                        val selected = state.settings.selectedVoice == voice
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) ImperialGold.copy(alpha = 0.16f) else Color.Black.copy(alpha = 0.28f),
                            border = BorderStroke(
                                1.dp,
                                if (selected) ImperialGold else Color.White.copy(alpha = 0.08f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onVoiceSelected(voice) }
                                .testTag("voice_option_${voice.name.lowercase()}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text(
                                        text = voice.displayName,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = if (selected) ChampagneGold else IvoryWhite
                                    )
                                    Text(
                                        text = voice.characterNote,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MutedSilver
                                    )
                                }
                                if (selected) {
                                    Text(
                                        text = "ACTIVE",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ImperialGold
                                    )
                                }
                            }
                        }
                    }
                }

                Button(
                    onClick = onPreviewVoice,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ImperialGold,
                        contentColor = ObsidianBlack
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("preview_voice_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Hear MYRA Voice Preview", fontWeight = FontWeight.Bold)
                }

                // Speed & Volume Sliders
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Voice Speed", style = MaterialTheme.typography.bodyMedium, color = IvoryWhite)
                        Text(
                            "${String.format("%.2f", state.settings.voiceSpeed)}x",
                            style = MaterialTheme.typography.labelMedium,
                            color = ImperialGold
                        )
                    }
                    Slider(
                        value = state.settings.voiceSpeed,
                        onValueChange = onVoiceSpeedChanged,
                        valueRange = 0.75f..1.35f,
                        colors = SliderDefaults.colors(
                            thumbColor = ImperialGold,
                            activeTrackColor = ImperialGold
                        ),
                        modifier = Modifier.testTag("voice_speed_slider")
                    )
                }

                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Voice Volume", style = MaterialTheme.typography.bodyMedium, color = IvoryWhite)
                        Text(
                            "${(state.settings.voiceVolume * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = ImperialGold
                        )
                    }
                    Slider(
                        value = state.settings.voiceVolume,
                        onValueChange = onVoiceVolumeChanged,
                        valueRange = 0.2f..1.0f,
                        colors = SliderDefaults.colors(
                            thumbColor = ImperialGold,
                            activeTrackColor = ImperialGold
                        ),
                        modifier = Modifier.testTag("voice_volume_slider")
                    )
                }
            }

            // 3. Language Mode (Hindi / Hinglish / English)
            SettingsSectionCard(title = "Language & Subtitles", icon = Icons.Filled.Language) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MyraLanguage.entries.forEach { lang ->
                        val selected = state.settings.languageMode == lang
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) ImperialGold else Color.Black.copy(alpha = 0.3f),
                            border = BorderStroke(1.dp, if (selected) ImperialGold else SubtleBorderGold),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onLanguageSelected(lang) }
                                .testTag("language_${lang.name.lowercase()}")
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = lang.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) ObsidianBlack else ChampagneGold,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
                SettingSwitchRow(
                    title = "Live Subtitles Overlay",
                    subtitle = "Display real-time captions on the main avatar stage",
                    checked = state.settings.showLiveSubtitles,
                    onCheckedChange = onShowSubtitlesChanged,
                    testTag = "subtitles_switch"
                )
            }

            // 4. Avatar & Animation Quality
            SettingsSectionCard(title = "Avatar View & Motion", icon = Icons.Filled.Animation) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AvatarView.entries.forEach { view ->
                        val selected = state.settings.avatarView == view
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) ImperialGold else Color.Black.copy(alpha = 0.3f),
                            border = BorderStroke(1.dp, if (selected) ImperialGold else SubtleBorderGold),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onAvatarViewSelected(view) }
                        ) {
                            androidx.compose.foundation.layout.Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = view.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) ObsidianBlack else ChampagneGold,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AnimationQuality.entries.forEach { quality ->
                        val selected = state.settings.animationQuality == quality
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) ImperialGold.copy(alpha = 0.2f) else Color.Black.copy(alpha = 0.3f),
                            border = BorderStroke(1.dp, if (selected) ImperialGold else SubtleBorderGold),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onAnimationQualitySelected(quality) }
                                .testTag("anim_quality_${quality.name.lowercase()}")
                        ) {
                            Text(
                                text = quality.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) ChampagneGold else MutedSilver,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }
            }

            // 5. Permissions, Privacy & Smart Lock
            SettingsSectionCard(title = "Permissions & Privacy", icon = Icons.Filled.PrivacyTip) {
                PermissionRow(
                    label = "Microphone Access",
                    granted = hasMicPermission,
                    onRequest = onRequestMicPermission,
                    testTag = "grant_mic_button"
                )
                PermissionRow(
                    label = "Notifications (Foreground & Reminders)",
                    granted = hasNotificationPermission,
                    onRequest = onRequestNotificationPermission,
                    testTag = "grant_notif_button"
                )

                OutlinedButton(
                    onClick = onOpenSmartLock,
                    border = BorderStroke(1.dp, ImperialGold.copy(alpha = 0.7f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_open_smart_lock")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = null,
                        tint = ImperialGold,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (state.isDeviceAdminActive) {
                            "Smart Lock Active • Configure"
                        } else {
                            "Set Up Smart Lock & Fingerprint"
                        },
                        color = ChampagneGold
                    )
                }

                OutlinedButton(
                    onClick = onClearMemory,
                    border = BorderStroke(1.dp, SubtleBorderGold),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("clear_context_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = null,
                        tint = MutedSilver,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Clear Conversation Context", color = MutedSilver)
                }
            }
        }
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    icon: ImageVector,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = GlassPanel,
        border = BorderStroke(1.dp, SubtleBorderGold)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(imageVector = icon, contentDescription = null, tint = ImperialGold)
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = ChampagneGold
                )
            }
            content()
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge, color = IvoryWhite)
            Text(text = subtitle, style = MaterialTheme.typography.bodyMedium, color = MutedSilver)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = ObsidianBlack,
                checkedTrackColor = ImperialGold,
                uncheckedThumbColor = MutedSilver,
                uncheckedTrackColor = Color(0xFF242433)
            ),
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
private fun PermissionRow(
    label: String,
    granted: Boolean,
    onRequest: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = label, style = MaterialTheme.typography.bodyMedium, color = IvoryWhite)
            Text(
                text = if (granted) "Granted" else "Not Granted",
                style = MaterialTheme.typography.labelSmall,
                color = if (granted) EmeraldStatus else CrimsonGlow
            )
        }
        if (!granted) {
            OutlinedButton(
                onClick = onRequest,
                border = BorderStroke(1.dp, ImperialGold),
                modifier = Modifier.testTag(testTag)
            ) {
                Text("Grant", color = ChampagneGold)
            }
        }
    }
}
