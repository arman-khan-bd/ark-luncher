package com.ak.launcher.feature.appmenu

import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

sealed interface BiometricCheckOutcome {
    data object Ready : BiometricCheckOutcome
    data object NotEnrolled : BiometricCheckOutcome
    data object Unavailable : BiometricCheckOutcome
}

object BiometricLockHelper {
    private const val ALLOWED_AUTHENTICATORS =
        BiometricManager.Authenticators.BIOMETRIC_STRONG or
            BiometricManager.Authenticators.BIOMETRIC_WEAK or
            BiometricManager.Authenticators.DEVICE_CREDENTIAL

    fun checkAvailability(activity: FragmentActivity): BiometricCheckOutcome {
        val manager = BiometricManager.from(activity)
        return when (manager.canAuthenticate(ALLOWED_AUTHENTICATORS)) {
            BiometricManager.BIOMETRIC_SUCCESS -> BiometricCheckOutcome.Ready
            BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> BiometricCheckOutcome.NotEnrolled
            else -> BiometricCheckOutcome.Unavailable
        }
    }

    fun authenticateForHiddenApps(
        activity: FragmentActivity,
        onSuccess: () -> Unit,
        onFailureOrCancel: (String) -> Unit,
    ) {
        when (checkAvailability(activity)) {
            BiometricCheckOutcome.NotEnrolled -> {
                onFailureOrCancel("No fingerprint or device lock enrolled in Android Settings")
                return
            }
            BiometricCheckOutcome.Unavailable -> {
                onFailureOrCancel("Biometric hardware unavailable on this device")
                return
            }
            BiometricCheckOutcome.Ready -> Unit
        }

        val executor = ContextCompat.getMainExecutor(activity)
        val prompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    onSuccess()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    onFailureOrCancel(errString.toString())
                }
            },
        )

        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle("ak luncher // Hidden Apps")
            .setSubtitle("Verify fingerprint or device credential")
            .setAllowedAuthenticators(ALLOWED_AUTHENTICATORS)
            .build()

        prompt.authenticate(promptInfo)
    }
}
