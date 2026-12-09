package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.smartlock.BiometricStatus
import com.example.ui.MyraUiState
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.CrimsonGlow
import com.example.ui.theme.CrimsonRuby
import com.example.ui.theme.EmeraldStatus
import com.example.ui.theme.GlassCardElevated
import com.example.ui.theme.GlassPanel
import com.example.ui.theme.ImperialGold
import com.example.ui.theme.IvoryWhite
import com.example.ui.theme.MutedSilver
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.SubtleBorderGold

@Composable
fun SmartLockScreen(
    state: MyraUiState,
    onBack: () -> Unit,
    onRequestDeviceAdmin: () -> Unit,
    onRevokeDeviceAdmin: () -> Unit,
    onLockNow: () -> Unit,
    onVerifyBiometric: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onOpenAppInfoSettings: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(ObsidianBlack, Color(0xFF130E18), ObsidianBlack)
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
                modifier = Modifier.testTag("smart_lock_back_button")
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
                    text = "MYRA SMART LOCK",
                    style = MaterialTheme.typography.headlineSmall,
                    color = ChampagneGold
                )
                Text(
                    text = "POCO F7 Authorized Lock & Biometric Vault",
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
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Security Guarantee Card
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = GlassCardElevated,
                border = BorderStroke(1.dp, ImperialGold.copy(alpha = 0.6f))
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Security,
                            contentDescription = null,
                            tint = ImperialGold
                        )
                        Text(
                            text = "How MYRA Smart Lock Works",
                            style = MaterialTheme.typography.titleMedium,
                            color = ChampagneGold
                        )
                    }
                    Text(
                        text = "• Voice Locking: Say \"Hey MYRA, lock my phone\" or \"MYRA, lock screen\" to trigger Android's official DevicePolicyManager.lockNow().\n" +
                            "• Secure Unlock: Android strictly requires your POCO F7 Fingerprint, PIN, Pattern, or Password to unlock. Voice alone never bypasses OS lock-screen security.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = IvoryWhite
                    )
                }
            }

            // Device Admin Permission Card (Explanation before Request)
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = GlassPanel,
                border = BorderStroke(
                    1.dp,
                    if (state.isDeviceAdminActive) EmeraldStatus.copy(alpha = 0.55f) else CrimsonRuby.copy(alpha = 0.6f)
                )
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (state.isDeviceAdminActive) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                                contentDescription = null,
                                tint = if (state.isDeviceAdminActive) EmeraldStatus else CrimsonGlow
                            )
                            Text(
                                text = "Screen Lock Permission",
                                style = MaterialTheme.typography.titleMedium,
                                color = IvoryWhite
                            )
                        }
                        Text(
                            text = if (state.isDeviceAdminActive) "ACTIVE" else "REQUIRED",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (state.isDeviceAdminActive) EmeraldStatus else CrimsonGlow
                        )
                    }

                    Text(
                        text = "Permission scope: <force-lock /> only. MYRA uses this solely to turn off and lock the screen on your command—it cannot erase data, track passwords, or disable your PIN.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MutedSilver
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (!state.isDeviceAdminActive) {
                            Button(
                                onClick = onRequestDeviceAdmin,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ImperialGold,
                                    contentColor = ObsidianBlack
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("enable_device_admin_button")
                            ) {
                                Text("Authorize Smart Lock", fontWeight = FontWeight.Bold)
                            }
                        } else {
                            Button(
                                onClick = onLockNow,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = CrimsonRuby,
                                    contentColor = IvoryWhite
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("lock_screen_now_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Lock,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Lock Phone Now")
                            }

                            OutlinedButton(
                                onClick = onRevokeDeviceAdmin,
                                border = BorderStroke(1.dp, SubtleBorderGold),
                                modifier = Modifier.testTag("revoke_device_admin_button")
                            ) {
                                Text("Revoke", color = MutedSilver)
                            }
                        }
                    }
                }
            }

            // BiometricPrompt Fingerprint / PIN Card
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = GlassPanel,
                border = BorderStroke(1.dp, SubtleBorderGold)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Fingerprint,
                            contentDescription = null,
                            tint = ImperialGold
                        )
                        Text(
                            text = "Fingerprint & PIN Verification",
                            style = MaterialTheme.typography.titleMedium,
                            color = IvoryWhite
                        )
                    }

                    Text(
                        text = when (state.biometricStatus) {
                            BiometricStatus.AVAILABLE -> "POCO F7 Fingerprint / Screen Credential is enrolled and ready via Android BiometricPrompt."
                            BiometricStatus.NOT_ENROLLED -> "No Fingerprint or PIN enrolled yet. Set up screen lock in Android Settings."
                            BiometricStatus.UNAVAILABLE -> "Biometric hardware unavailable on this device."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MutedSilver
                    )

                    if (!state.smartLockVerifyStatus.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = ImperialGold.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = state.smartLockVerifyStatus,
                                style = MaterialTheme.typography.labelMedium,
                                color = ChampagneGold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }

                    Button(
                        onClick = onVerifyBiometric,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ImperialGold,
                            contentColor = ObsidianBlack
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("test_biometric_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Fingerprint,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Test Fingerprint / PIN Unlock Flow", fontWeight = FontWeight.Bold)
                    }
                }
            }

            // POCO F7 HyperOS Optimization Guide
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = GlassPanel,
                border = BorderStroke(1.dp, SubtleBorderGold)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.BatteryChargingFull,
                            contentDescription = null,
                            tint = ImperialGold
                        )
                        Text(
                            text = "POCO F7 HyperOS Setup",
                            style = MaterialTheme.typography.titleMedium,
                            color = ChampagneGold
                        )
                    }
                    Text(
                        text = "Battery status: ${if (state.isIgnoringBatteryOptimizations) "Unrestricted (Optimal)" else "Optimized (May pause background Hey MYRA)"}\n\n" +
                            "For reliable background \"Hey MYRA\" on POCO HyperOS:\n" +
                            "1. Set Battery Saver to \"No Restrictions\".\n" +
                            "2. Enable \"Background Autostart\" in App Info.\n" +
                            "3. Lock MYRA AI in the Recents tray.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MutedSilver
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onOpenBatterySettings,
                            border = BorderStroke(1.dp, ImperialGold.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("battery_optimization_button")
                        ) {
                            Text("Battery Settings", color = ChampagneGold)
                        }
                        OutlinedButton(
                            onClick = onOpenAppInfoSettings,
                            border = BorderStroke(1.dp, SubtleBorderGold),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("app_info_settings_button")
                        ) {
                            Text("HyperOS App Info", color = IvoryWhite)
                        }
                    }
                }
            }
        }
    }
}
