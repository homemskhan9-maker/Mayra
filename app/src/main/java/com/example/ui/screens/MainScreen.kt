package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.avatar.AvatarPresenceState
import com.example.avatar.MyraAvatarStage
import com.example.data.AvatarView
import com.example.ui.ChatMessage
import com.example.ui.MyraUiState
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.CrimsonGlow
import com.example.ui.theme.CrimsonRuby
import com.example.ui.theme.EmeraldStatus
import com.example.ui.theme.GlassCardElevated
import com.example.ui.theme.GlassPanel
import com.example.ui.theme.ImperialGold
import com.example.ui.theme.IvoryWhite
import com.example.ui.theme.MidnightSurface
import com.example.ui.theme.MutedSilver
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.SubtleBorderGold

@Composable
fun MainScreen(
    state: MyraUiState,
    hasMicPermission: Boolean,
    onMicClick: () -> Unit,
    onStopVoiceClick: () -> Unit,
    onSendText: (String) -> Unit,
    onToggleSpeaker: () -> Unit,
    onSelectAvatarView: (AvatarView) -> Unit,
    onOpenSmartLock: () -> Unit,
    onOpenSettings: () -> Unit,
    onDismissError: () -> Unit
) {
    var inputText by rememberSaveable { mutableStateOf("") }
    var showTranscriptDrawer by rememberSaveable { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        ObsidianBlack,
                        Color(0xFF100D16),
                        ObsidianBlack
                    )
                )
            )
    ) {
        // Full-Stage Interactive MYRA Avatar
        MyraAvatarStage(
            avatarView = state.settings.avatarView,
            presenceState = state.presenceState,
            speechAmplitude = state.speechAmplitude,
            micAmplitude = state.micAmplitude,
            animationQuality = state.settings.animationQuality,
            onCycleAvatarView = onSelectAvatarView,
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 68.dp, bottom = 190.dp)
        )

        // Foreground HUD Overlay (Top Bar + Bottom Glass Controls)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // 1. Top Bar: Brand, Privacy Mic Status, View Switcher, Smart Lock & Settings
            TopAssistantBar(
                state = state,
                hasMicPermission = hasMicPermission,
                onSelectAvatarView = onSelectAvatarView,
                onOpenSmartLock = onOpenSmartLock,
                onOpenSettings = onOpenSettings
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Optional Error Banner
            AnimatedVisibility(
                visible = state.errorBanner != null,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Surface(
                    color = Color(0xE63D1219),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, CrimsonRuby.copy(alpha = 0.7f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 560.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = state.errorBanner.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = IvoryWhite,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = onDismissError,
                            modifier = Modifier.testTag("dismiss_error_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Dismiss error",
                                tint = ChampagneGold
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            // 2. Expandable Conversation History Drawer
            AnimatedVisibility(visible = showTranscriptDrawer && state.messages.isNotEmpty()) {
                ConversationHistoryCard(
                    messages = state.messages,
                    onClose = { showTranscriptDrawer = false },
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 560.dp)
                        .padding(bottom = 10.dp)
                )
            }

            // 3. Live Subtitle Glass Panel
            if (state.settings.showLiveSubtitles) {
                SubtitleGlassCard(
                    presenceState = state.presenceState,
                    subtitleText = if (state.partialTranscript.isNotBlank()) {
                        "\"${state.partialTranscript}\""
                    } else {
                        state.liveSubtitle
                    },
                    actionBadge = state.activeActionBadge,
                    messageCount = state.messages.size,
                    onToggleHistory = { showTranscriptDrawer = !showTranscriptDrawer },
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 560.dp)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // 4. Quick Voice Command Chips
            QuickPromptRow(
                onQuickPrompt = onSendText,
                onOpenSmartLock = onOpenSmartLock,
                isAdminActive = state.isDeviceAdminActive,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp)
            )

            Spacer(modifier = Modifier.height(10.dp))

            // 5. Bottom Control Dock: Speaker, Central Pulsing Mic Orb, Text Input
            BottomControlDock(
                state = state,
                inputText = inputText,
                onInputChange = { inputText = it },
                onSend = {
                    val toSend = inputText.trim()
                    if (toSend.isNotEmpty()) {
                        inputText = ""
                        onSendText(toSend)
                    }
                },
                onMicClick = onMicClick,
                onStopVoiceClick = onStopVoiceClick,
                onToggleSpeaker = onToggleSpeaker,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp)
            )
        }
    }
}

@Composable
private fun TopAssistantBar(
    state: MyraUiState,
    hasMicPermission: Boolean,
    onSelectAvatarView: (AvatarView) -> Unit,
    onOpenSmartLock: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 560.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "MYRA AI",
                    style = MaterialTheme.typography.headlineSmall,
                    color = ChampagneGold
                )
                PrivacyMicBadge(
                    presenceState = state.presenceState,
                    isWakeRunning = state.isWakeServiceRunning,
                    hasMicPermission = hasMicPermission
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = GlassPanel,
                    border = BorderStroke(
                        1.dp,
                        if (state.isDeviceAdminActive) ImperialGold.copy(alpha = 0.7f) else SubtleBorderGold
                    )
                ) {
                    IconButton(
                        onClick = onOpenSmartLock,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("smart_lock_nav_button")
                    ) {
                        Icon(
                            imageVector = if (state.isDeviceAdminActive) Icons.Filled.Lock else Icons.Outlined.Shield,
                            contentDescription = "Open MYRA Smart Lock",
                            tint = if (state.isDeviceAdminActive) ImperialGold else MutedSilver
                        )
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = GlassPanel,
                    border = BorderStroke(1.dp, SubtleBorderGold)
                ) {
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("settings_nav_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Settings,
                            contentDescription = "Open MYRA Settings",
                            tint = ChampagneGold
                        )
                    }
                }
            }
        }

        // Front / Side / Back 3D View Switcher Pill
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = GlassPanel,
                border = BorderStroke(1.dp, SubtleBorderGold)
            ) {
                Row(
                    modifier = Modifier.padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    AvatarView.entries.forEach { view ->
                        val selected = state.settings.avatarView == view
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(
                                    if (selected) ImperialGold else Color.Transparent
                                )
                                .clickable { onSelectAvatarView(view) }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                                .testTag("avatar_view_${view.name.lowercase()}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = view.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) ObsidianBlack else ChampagneGold,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(50),
                color = GlassPanel,
                border = BorderStroke(1.dp, SubtleBorderGold)
            ) {
                Text(
                    text = state.settings.languageMode.label.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = ChampagneGold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun PrivacyMicBadge(
    presenceState: AvatarPresenceState,
    isWakeRunning: Boolean,
    hasMicPermission: Boolean
) {
    val dotColor = when {
        !hasMicPermission -> CrimsonGlow
        presenceState == AvatarPresenceState.LISTENING -> CrimsonGlow
        isWakeRunning -> EmeraldStatus
        else -> ImperialGold
    }
    val labelText = when {
        !hasMicPermission -> "MIC PERMISSION NEEDED"
        presenceState == AvatarPresenceState.LISTENING -> "MIC ACTIVE • LISTENING"
        presenceState == AvatarPresenceState.SPEAKING -> "NEURAL VOICE SPEAKING"
        presenceState == AvatarPresenceState.THINKING -> "MYRA THINKING..."
        isWakeRunning -> "HEY MYRA • GUARD ACTIVE"
        else -> "MIC STANDBY • PRIVATE"
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Text(
            text = labelText,
            style = MaterialTheme.typography.labelSmall,
            color = MutedSilver
        )
    }
}

@Composable
private fun SubtitleGlassCard(
    presenceState: AvatarPresenceState,
    subtitleText: String,
    actionBadge: String?,
    messageCount: Int,
    onToggleHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(22.dp),
        color = GlassPanel,
        border = BorderStroke(
            1.dp,
            when (presenceState) {
                AvatarPresenceState.LISTENING -> CrimsonRuby.copy(alpha = 0.7f)
                AvatarPresenceState.SPEAKING -> ImperialGold.copy(alpha = 0.85f)
                else -> SubtleBorderGold
            }
        )
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.GraphicEq,
                        contentDescription = null,
                        tint = if (presenceState == AvatarPresenceState.LISTENING) CrimsonGlow else ImperialGold,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = when (presenceState) {
                            AvatarPresenceState.LISTENING -> "LISTENING"
                            AvatarPresenceState.THINKING -> "PROCESSING"
                            AvatarPresenceState.SPEAKING -> "MYRA"
                            AvatarPresenceState.IDLE -> "SUBTITLE"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = ImperialGold
                    )
                    if (!actionBadge.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = ImperialGold.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, ImperialGold.copy(alpha = 0.5f))
                        ) {
                            Text(
                                text = actionBadge,
                                style = MaterialTheme.typography.labelSmall,
                                color = ChampagneGold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                if (messageCount > 0) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable(onClick = onToggleHistory)
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                            .testTag("toggle_history_button"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ChatBubbleOutline,
                            contentDescription = "Conversation log",
                            tint = MutedSilver,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "LOG ($messageCount)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedSilver
                        )
                    }
                }
            }

            Text(
                text = subtitleText,
                style = MaterialTheme.typography.bodyLarge,
                color = IvoryWhite,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ConversationHistoryCard(
    messages: List<ChatMessage>,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    Surface(
        modifier = modifier.heightIn(max = 210.dp),
        shape = RoundedCornerShape(20.dp),
        color = GlassCardElevated,
        border = BorderStroke(1.dp, SubtleBorderGold)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "CONVERSATION CONTEXT",
                    style = MaterialTheme.typography.labelSmall,
                    color = ImperialGold
                )
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "Close history",
                    tint = MutedSilver,
                    modifier = Modifier
                        .size(20.dp)
                        .clickable(onClick = onClose)
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            LazyColumn(
                state = listState,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 4.dp)
            ) {
                items(messages, key = { it.id }) { msg ->
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = if (msg.isFromUser) Alignment.End else Alignment.Start
                    ) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (msg.isFromUser) {
                                ImperialGold.copy(alpha = 0.16f)
                            } else {
                                MidnightSurface
                            },
                            border = BorderStroke(
                                1.dp,
                                if (msg.isFromUser) ImperialGold.copy(alpha = 0.4f) else Color.White.copy(alpha = 0.08f)
                            )
                        ) {
                            Text(
                                text = msg.text,
                                style = MaterialTheme.typography.bodyMedium,
                                color = IvoryWhite,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickPromptRow(
    onQuickPrompt: (String) -> Unit,
    onOpenSmartLock: () -> Unit,
    isAdminActive: Boolean,
    modifier: Modifier = Modifier
) {
    val chips = listOf(
        "Lock my phone" to {
            if (isAdminActive) onQuickPrompt("Hey MYRA, lock my phone") else onOpenSmartLock()
        },
        "Time & Date" to { onQuickPrompt("Abhi time aur date kya hai?") },
        "Flashlight On" to { onQuickPrompt("Turn on flashlight") },
        "Open YouTube" to { onQuickPrompt("Open YouTube") }
    )

    Row(
        modifier = modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        chips.forEach { (label, action) ->
            Surface(
                shape = RoundedCornerShape(50),
                color = GlassPanel,
                border = BorderStroke(1.dp, SubtleBorderGold),
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .clickable(onClick = action)
                    .testTag("quick_chip_${label.lowercase().replace(" ", "_")}")
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = ChampagneGold,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                )
            }
        }
    }
}

@Composable
private fun BottomControlDock(
    state: MyraUiState,
    inputText: String,
    onInputChange: (String) -> Unit,
    onSend: () -> Unit,
    onMicClick: () -> Unit,
    onStopVoiceClick: () -> Unit,
    onToggleSpeaker: () -> Unit,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "mic_pulse")
    val pulse by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.14f,
        animationSpec = infiniteRepeatable(
            animation = tween(750),
            repeatMode = RepeatMode.Reverse
        ),
        label = "mic_scale"
    )
    val micScale by animateFloatAsState(
        targetValue = if (state.presenceState == AvatarPresenceState.LISTENING) {
            pulse + state.micAmplitude * 0.14f
        } else {
            1f
        },
        label = "mic_animated_scale"
    )

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Row with Speaker Toggle + Central Microphone Orb + Stop Action
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = CircleShape,
                color = GlassPanel,
                border = BorderStroke(1.dp, SubtleBorderGold)
            ) {
                IconButton(
                    onClick = onToggleSpeaker,
                    modifier = Modifier
                        .size(50.dp)
                        .testTag("speaker_toggle_button")
                ) {
                    Icon(
                        imageVector = if (state.settings.speakerEnabled) {
                            Icons.AutoMirrored.Filled.VolumeUp
                        } else {
                            Icons.AutoMirrored.Filled.VolumeOff
                        },
                        contentDescription = if (state.settings.speakerEnabled) "Mute MYRA voice" else "Unmute MYRA voice",
                        tint = if (state.settings.speakerEnabled) ImperialGold else MutedSilver
                    )
                }
            }

            // Central Glowing Microphone Button
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .scale(micScale)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = if (state.presenceState == AvatarPresenceState.LISTENING) {
                                listOf(CrimsonGlow, CrimsonRuby)
                            } else {
                                listOf(ChampagneGold, ImperialGold)
                            }
                        )
                    )
                    .border(
                        width = 2.dp,
                        color = IvoryWhite.copy(alpha = 0.55f),
                        shape = CircleShape
                    )
                    .clickable(onClick = onMicClick)
                    .testTag("mic_primary_button"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Mic,
                    contentDescription = "Speak to MYRA",
                    tint = if (state.presenceState == AvatarPresenceState.LISTENING) IvoryWhite else ObsidianBlack,
                    modifier = Modifier.size(32.dp)
                )
            }

            Surface(
                shape = CircleShape,
                color = GlassPanel,
                border = BorderStroke(
                    1.dp,
                    if (state.presenceState == AvatarPresenceState.SPEAKING ||
                        state.presenceState == AvatarPresenceState.THINKING
                    ) {
                        CrimsonRuby
                    } else {
                        SubtleBorderGold
                    }
                )
            ) {
                IconButton(
                    onClick = onStopVoiceClick,
                    modifier = Modifier
                        .size(50.dp)
                        .testTag("stop_voice_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Stop,
                        contentDescription = "Stop speaking or listening",
                        tint = if (state.presenceState != AvatarPresenceState.IDLE) CrimsonGlow else MutedSilver
                    )
                }
            }
        }

        // Glass Text Input Field
        OutlinedTextField(
            value = inputText,
            onValueChange = onInputChange,
            placeholder = {
                Text(
                    text = "Ask MYRA in Hindi, Hinglish, or English...",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MutedSilver
                )
            },
            singleLine = true,
            shape = RoundedCornerShape(28.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = GlassPanel,
                unfocusedContainerColor = GlassPanel,
                focusedBorderColor = ImperialGold,
                unfocusedBorderColor = SubtleBorderGold,
                focusedTextColor = IvoryWhite,
                unfocusedTextColor = IvoryWhite,
                cursorColor = ImperialGold
            ),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { onSend() }),
            trailingIcon = {
                IconButton(
                    onClick = onSend,
                    enabled = inputText.isNotBlank(),
                    modifier = Modifier.testTag("send_text_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Send message",
                        tint = if (inputText.isNotBlank()) ImperialGold else MutedSilver
                    )
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("chat_text_input")
        )
    }
}
