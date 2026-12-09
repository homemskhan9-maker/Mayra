package com.example.smartlock

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.util.Log
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

private const val TAG = "SmartLockManager"

sealed interface LockExecutionResult {
    data object Locked : LockExecutionResult
    data object AdminPermissionRequired : LockExecutionResult
    data class Failed(val reason: String) : LockExecutionResult
}

enum class BiometricStatus {
    AVAILABLE,
    NOT_ENROLLED,
    UNAVAILABLE
}

class SmartLockManager(private val context: Context) {

    private val devicePolicyManager: DevicePolicyManager? =
        context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager

    val adminComponentName: ComponentName =
        ComponentName(context, MyraDeviceAdminReceiver::class.java)

    fun isDeviceAdminActive(): Boolean {
        return devicePolicyManager?.isAdminActive(adminComponentName) == true
    }

    fun buildDeviceAdminActivationIntent(): Intent {
        return Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
            putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, adminComponentName)
            putExtra(
                DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                "MYRA AI uses Device Administrator solely to execute lockNow() when you command \"Hey MYRA, lock my phone\". MYRA cannot read passwords or unlock your screen."
            )
        }
    }

    fun lockScreenNow(): LockExecutionResult {
        val dpm = devicePolicyManager
            ?: return LockExecutionResult.Failed("DevicePolicyManager is unavailable.")
        if (!dpm.isAdminActive(adminComponentName)) {
            return LockExecutionResult.AdminPermissionRequired
        }
        return try {
            dpm.lockNow()
            LockExecutionResult.Locked
        } catch (e: SecurityException) {
            Log.e(TAG, "SecurityException locking screen", e)
            LockExecutionResult.AdminPermissionRequired
        } catch (e: Exception) {
            Log.e(TAG, "Failed to lock screen", e)
            LockExecutionResult.Failed(e.localizedMessage ?: "Screen lock failed.")
        }
    }

    fun revokeDeviceAdmin() {
        try {
            if (isDeviceAdminActive()) {
                devicePolicyManager?.removeActiveAdmin(adminComponentName)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to remove device admin", e)
        }
    }

    fun getBiometricStatus(): BiometricStatus {
        val manager = BiometricManager.from(context)
        val authenticators =
            BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL
        return when (manager.canAuthenticate(authenticators)) {
            BiometricManager.BIOMETRIC_SUCCESS -> BiometricStatus.AVAILABLE
            BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> BiometricStatus.NOT_ENROLLED
            else -> BiometricStatus.UNAVAILABLE
        }
    }

    fun authenticateUser(
        activity: FragmentActivity,
        title: String = "MYRA Security Verification",
        subtitle: String = "Confirm with Fingerprint, PIN, Pattern, or Password",
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val status = getBiometricStatus()
        if (status == BiometricStatus.UNAVAILABLE) {
            onError("Biometric or device credential authentication is unavailable on this device.")
            return
        }
        if (status == BiometricStatus.NOT_ENROLLED) {
            onError("Please enroll a Fingerprint or Screen Lock PIN in POCO F7 Settings first.")
            return
        }

        val executor = ContextCompat.getMainExecutor(activity)
        val prompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    super.onAuthenticationSucceeded(result)
                    onSuccess()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    super.onAuthenticationError(errorCode, errString)
                    if (errorCode != BiometricPrompt.ERROR_USER_CANCELED &&
                        errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON &&
                        errorCode != BiometricPrompt.ERROR_CANCELED
                    ) {
                        onError(errString.toString())
                    } else {
                        onError("Verification cancelled.")
                    }
                }

                override fun onAuthenticationFailed() {
                    super.onAuthenticationFailed()
                    // User can retry fingerprint inside the prompt
                }
            }
        )

        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setAllowedAuthenticators(
                BiometricManager.Authenticators.BIOMETRIC_STRONG or
                    BiometricManager.Authenticators.DEVICE_CREDENTIAL
            )
            .build()

        prompt.authenticate(promptInfo)
    }

    fun isIgnoringBatteryOptimizations(): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return false
        return pm.isIgnoringBatteryOptimizations(context.packageName)
    }

    fun buildAppInfoIntent(): Intent {
        return Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun buildBatteryOptimizationSettingsIntent(): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } else {
            buildAppInfoIntent()
        }
    }
}
