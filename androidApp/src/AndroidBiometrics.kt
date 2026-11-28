package com.tercad.zwyka

import android.app.Activity
import android.content.Context
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import com.tercad.zwyka.core.security.Biometrics
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine

/*
 * The platform BiometricPrompt (Android 10+): fingerprint, face or iris, whatever the device has enrolled.
 */
class AndroidBiometrics(private val activity: Activity) : Biometrics {
    override fun isAvailable(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
        val manager = activity.getSystemService(Context.BIOMETRIC_SERVICE) as? BiometricManager ?: return false
        val result = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            manager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK)
        } else {
            @Suppress("DEPRECATION")
            manager.canAuthenticate()
        }
        return result == BiometricManager.BIOMETRIC_SUCCESS
    }

    override suspend fun authenticate(title: String, cancel: String): Boolean {
        if (!isAvailable()) return false
        return suspendCancellableCoroutine { continuation ->
            val executor = activity.mainExecutor
            val signal = CancellationSignal()
            continuation.invokeOnCancellation { signal.cancel() }
            val builder = BiometricPrompt.Builder(activity)
                .setTitle(title)
                .setNegativeButton(cancel, executor) { _, _ ->
                    if (continuation.isActive) continuation.resume(false)
                }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                builder.setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK)
            }
            builder.build().authenticate(
                signal,
                executor,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                        if (continuation.isActive) continuation.resume(true)
                    }

                    // A single failed attempt keeps the prompt open; an error (cancel, lockout) closes it.
                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                        if (continuation.isActive) continuation.resume(false)
                    }
                },
            )
        }
    }
}
