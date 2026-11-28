// Copyright 2026 The terCAD team. All rights reserved.
// Use of this source code is governed by a CC BY-NC-ND 4.0 license that can be found in the LICENSE file.

package com.tercad.zwyka.core.security

import androidx.compose.runtime.staticCompositionLocalOf

interface Biometrics {
    fun isAvailable(): Boolean

    /** @return true when the user is recognized, false when cancelled or failed */
    suspend fun authenticate(title: String, cancel: String): Boolean
}

object NoBiometrics : Biometrics {
    override fun isAvailable() = false

    override suspend fun authenticate(title: String, cancel: String) = false
}

val LocalBiometrics = staticCompositionLocalOf<Biometrics> { NoBiometrics }
