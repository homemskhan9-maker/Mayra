package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.security.configureAppCheck
import com.example.ui.MyraViewModel
import com.example.ui.screens.MainScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SmartLockScreen
import com.example.ui.theme.MyraAiTheme

const val ROUTE_HOME = "home"
const val ROUTE_SMART_LOCK = "smart_lock"
const val ROUTE_SETTINGS = "settings"

class MainActivity : FragmentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Initialize Firebase App Check with launch intent before any UI or ViewModels
        configureAppCheck(this, intent)

        // STEP 2: Enable edge-to-edge display
        enableEdgeToEdge()

        setContent {
            MyraAiTheme {
                val navController = rememberNavController()
                val viewModel: MyraViewModel = viewModel()
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()

                var hasMicPermission by remember {
                    mutableStateOf(
                        ContextCompat.checkSelfPermission(
                            this,
                            Manifest.permission.RECORD_AUDIO
                        ) == PackageManager.PERMISSION_GRANTED
                    )
                }

                var hasNotificationPermission by remember {
                    mutableStateOf(
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            ContextCompat.checkSelfPermission(
                                this,
                                Manifest.permission.POST_NOTIFICATIONS
                            ) == PackageManager.PERMISSION_GRANTED
                        } else {
                            true
                        }
                    )
                }

                var pendingVoiceAfterPermission by remember { mutableStateOf(false) }
                var pendingAlwaysListeningAfterPermission by remember { mutableStateOf(false) }

                val micPermissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission()
                ) { granted ->
                    hasMicPermission = granted
                    if (granted) {
                        if (pendingVoiceAfterPermission) {
                            pendingVoiceAfterPermission = false
                            viewModel.startVoiceCapture()
                        }
                        if (pendingAlwaysListeningAfterPermission) {
                            pendingAlwaysListeningAfterPermission = false
                            viewModel.setAlwaysListeningEnabled(true)
                        }
                    } else {
                        pendingVoiceAfterPermission = false
                        pendingAlwaysListeningAfterPermission = false
                    }
                }

                val notifPermissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission()
                ) { granted ->
                    hasNotificationPermission = granted
                }

                val deviceAdminLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.StartActivityForResult()
                ) {
                    viewModel.refreshSystemStatuses()
                }

                LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
                    hasMicPermission = ContextCompat.checkSelfPermission(
                        this@MainActivity,
                        Manifest.permission.RECORD_AUDIO
                    ) == PackageManager.PERMISSION_GRANTED
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        hasNotificationPermission = ContextCompat.checkSelfPermission(
                            this@MainActivity,
                            Manifest.permission.POST_NOTIFICATIONS
                        ) == PackageManager.PERMISSION_GRANTED
                    }
                    viewModel.refreshSystemStatuses()
                }

                LaunchedEffect(uiState.navigateToSmartLockPrompt) {
                    if (uiState.navigateToSmartLockPrompt) {
                        viewModel.consumeSmartLockNavigationFlag()
                        navController.navigate(ROUTE_SMART_LOCK) {
                            launchSingleTop = true
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = ROUTE_HOME
                ) {
                    composable(ROUTE_HOME) {
                        MainScreen(
                            state = uiState,
                            hasMicPermission = hasMicPermission,
                            onMicClick = {
                                if (hasMicPermission) {
                                    viewModel.startVoiceCapture()
                                } else {
                                    pendingVoiceAfterPermission = true
                                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            },
                            onStopVoiceClick = { viewModel.stopAllVoiceActivity() },
                            onSendText = { viewModel.sendUserInput(it) },
                            onToggleSpeaker = { viewModel.toggleSpeaker() },
                            onSelectAvatarView = { viewModel.setAvatarView(it) },
                            onOpenSmartLock = {
                                navController.navigate(ROUTE_SMART_LOCK) {
                                    launchSingleTop = true
                                }
                            },
                            onOpenSettings = {
                                navController.navigate(ROUTE_SETTINGS) {
                                    launchSingleTop = true
                                }
                            },
                            onDismissError = { viewModel.dismissError() }
                        )
                    }

                    composable(ROUTE_SMART_LOCK) {
                        SmartLockScreen(
                            state = uiState,
                            onBack = { navController.popBackStack() },
                            onRequestDeviceAdmin = {
                                deviceAdminLauncher.launch(
                                    viewModel.smartLockManager.buildDeviceAdminActivationIntent()
                                )
                            },
                            onRevokeDeviceAdmin = {
                                viewModel.smartLockManager.revokeDeviceAdmin()
                                viewModel.refreshSystemStatuses()
                            },
                            onLockNow = { viewModel.lockPhoneNowFromUi() },
                            onVerifyBiometric = { viewModel.verifyBiometricIdentity(this@MainActivity) },
                            onOpenBatterySettings = {
                                startActivity(viewModel.smartLockManager.buildBatteryOptimizationSettingsIntent())
                            },
                            onOpenAppInfoSettings = {
                                startActivity(viewModel.smartLockManager.buildAppInfoIntent())
                            }
                        )
                    }

                    composable(ROUTE_SETTINGS) {
                        SettingsScreen(
                            state = uiState,
                            hasMicPermission = hasMicPermission,
                            hasNotificationPermission = hasNotificationPermission,
                            onBack = { navController.popBackStack() },
                            onWakeWordChanged = { viewModel.setWakeWordEnabled(it) },
                            onAlwaysListeningChanged = { enabled ->
                                if (enabled && !hasMicPermission) {
                                    pendingAlwaysListeningAfterPermission = true
                                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                } else {
                                    if (enabled && !hasNotificationPermission &&
                                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                                    ) {
                                        notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                    viewModel.setAlwaysListeningEnabled(enabled)
                                }
                            },
                            onVoiceSelected = { viewModel.setSelectedVoice(it) },
                            onPreviewVoice = { viewModel.previewSelectedVoice() },
                            onVoiceSpeedChanged = { viewModel.setVoiceSpeed(it) },
                            onVoiceVolumeChanged = { viewModel.setVoiceVolume(it) },
                            onLanguageSelected = { viewModel.setLanguageMode(it) },
                            onAvatarViewSelected = { viewModel.setAvatarView(it) },
                            onAnimationQualitySelected = { viewModel.setAnimationQuality(it) },
                            onShowSubtitlesChanged = { viewModel.setShowLiveSubtitles(it) },
                            onRequestMicPermission = {
                                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            },
                            onRequestNotificationPermission = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            },
                            onClearMemory = { viewModel.clearConversationHistory() },
                            onOpenSmartLock = {
                                navController.navigate(ROUTE_SMART_LOCK) {
                                    launchSingleTop = true
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}
