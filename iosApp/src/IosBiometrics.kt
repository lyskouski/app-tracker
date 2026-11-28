package com.tercad.zwyka

import com.tercad.zwyka.core.security.Biometrics
import kotlin.coroutines.resume
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.suspendCancellableCoroutine
import platform.LocalAuthentication.LAContext
import platform.LocalAuthentication.LAPolicyDeviceOwnerAuthenticationWithBiometrics

/*
 * Face ID / Touch ID through LocalAuthentication (NSFaceIDUsageDescription in Info.plist).
 */
@OptIn(ExperimentalForeignApi::class)
class IosBiometrics : Biometrics {
    override fun isAvailable(): Boolean =
        LAContext().canEvaluatePolicy(LAPolicyDeviceOwnerAuthenticationWithBiometrics, error = null)

    override suspend fun authenticate(title: String, cancel: String): Boolean {
        val context = LAContext()
        if (!context.canEvaluatePolicy(LAPolicyDeviceOwnerAuthenticationWithBiometrics, error = null)) return false
        context.localizedCancelTitle = cancel
        // Not the PIN of the device: the app has its own PIN code as the fallback.
        context.localizedFallbackTitle = ""
        return suspendCancellableCoroutine { continuation ->
            continuation.invokeOnCancellation { context.invalidate() }
            context.evaluatePolicy(LAPolicyDeviceOwnerAuthenticationWithBiometrics, localizedReason = title) { success, _ ->
                if (continuation.isActive) continuation.resume(success)
            }
        }
    }
}
