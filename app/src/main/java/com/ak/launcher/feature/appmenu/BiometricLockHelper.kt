package com.ak.launcher.feature.appmenu

import android.os.Build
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
    private fun primaryAuthenticators(): Int {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.BIOMETRIC_WEAK or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL
        } else {
            // Combining BIOMETRIC_STRONG and DEVICE_CREDENTIAL throws on API 28-29; use WEAK + CREDENTIAL.
            BiometricManager.Authenticators.BIOMETRIC_WEAK or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL
        }
    }

    fun checkAvailability(activity: FragmentActivity): BiometricCheckOutcome {
        val manager = BiometricManager.from(activity)
        val primary = manager.canAuthenticate(primaryAuthenticators())
        if (primary == BiometricManager.BIOMETRIC_SUCCESS) return BiometricCheckOutcome.Ready

        val bioOnly = manager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK)
        return when {
            bioOnly == BiometricManager.BIOMETRIC_SUCCESS -> BiometricCheckOutcome.Ready
            primary == BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED ||
                bioOnly == BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> BiometricCheckOutcome.NotEnrolled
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

        val authenticators = primaryAuthenticators()
        val promptInfo = runCatching {
            BiometricPrompt.PromptInfo.Builder()
                .setTitle("ak luncher // Hidden Apps")
                .setSubtitle("Verify fingerprint or device credential")
                .setAllowedAuthenticators(authenticators)
                .build()
        }.getOrElse {
            runCatching {
                BiometricPrompt.PromptInfo.Builder()
                    .setTitle("ak luncher // Hidden Apps")
                    .setSubtitle("Verify fingerprint")
                    .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK)
                    .setNegativeButtonText("Cancel")
                    .build()
            }.getOrNull()
        }

        if (promptInfo == null) {
            onFailureOrCancel("Biometric prompt unavailable on this system")
            return
        }

        runCatching {
            prompt.authenticate(promptInfo)
        }.onFailure { err ->
            onFailureOrCancel(err.message ?: "Biometric authentication unavailable")
        }
    }
}
