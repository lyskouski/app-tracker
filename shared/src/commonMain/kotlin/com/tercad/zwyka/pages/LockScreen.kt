// Copyright 2026 The terCAD team. All rights reserved.
// Use of this source code is governed by a CC BY-NC-ND 4.0 license that can be found in the LICENSE file.

package com.tercad.zwyka.pages

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

import com.tercad.zwyka.components.PinField
import com.tercad.zwyka.core.security.LocalBiometrics
import com.tercad.zwyka.core.security.isValidPin
import com.tercad.zwyka.core.security.verifyPin
import com.tercad.zwyka.defines.currentColorScheme
import com.tercad.zwyka.resources.Res
import com.tercad.zwyka.resources.biometrics_prompt
import com.tercad.zwyka.resources.biometrics_unlock
import com.tercad.zwyka.resources.cancel
import com.tercad.zwyka.resources.pin_code
import com.tercad.zwyka.resources.pin_enter
import com.tercad.zwyka.resources.pin_wrong
import com.tercad.zwyka.resources.unlock
import com.tercad.zwyka.state.AppSettingsStore
import com.tercad.zwyka.widgets.ErrorMessage
import com.tercad.zwyka.widgets.Heading
import com.tercad.zwyka.widgets.screenTitle

@Composable
fun LockScreen(settingsStore: AppSettingsStore) {
    val settings = settingsStore.current
    val pinHash = settings.pinHash ?: return
    val biometrics = LocalBiometrics.current
    val canUseBiometrics = remember(biometrics, settings.isBiometricsEnabled) {
        settings.isBiometricsEnabled && biometrics.isAvailable()
    }
    val scope = rememberCoroutineScope()
    val focusRequester = remember { FocusRequester() }
    var pin by remember { mutableStateOf("") }
    var isWrong by remember { mutableStateOf(false) }
    val title = stringResource(Res.string.pin_enter)
    val promptTitle = stringResource(Res.string.biometrics_prompt)
    val cancel = stringResource(Res.string.cancel)

    fun unlock() {
        if (!isValidPin(pin)) return
        if (verifyPin(pin, pinHash)) {
            settingsStore.isUnlocked = true
        } else {
            isWrong = true
            pin = ""
        }
    }

    fun authenticate() {
        scope.launch {
            try {
                if (biometrics.authenticate(promptTitle, cancel)) settingsStore.isUnlocked = true
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                // The PIN code stays available
            }
        }
    }

    LaunchedEffect(Unit) {
        if (canUseBiometrics) authenticate() else focusRequester.requestFocus()
    }

    Surface(
        modifier = Modifier.fillMaxSize().screenTitle(title),
        color = currentColorScheme().surface,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .imePadding()
                .verticalScroll(rememberScrollState()),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier.widthIn(max = 360.dp).fillMaxWidth().padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Icon(
                    Icons.Filled.Lock,
                    contentDescription = null,
                    tint = currentColorScheme().primary,
                    modifier = Modifier.size(48.dp),
                )
                Heading(title)
                PinField(
                    value = pin,
                    onValueChange = {
                        pin = it
                        isWrong = false
                    },
                    label = stringResource(Res.string.pin_code),
                    isError = isWrong,
                    onDone = ::unlock,
                    modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
                )
                if (isWrong) ErrorMessage(stringResource(Res.string.pin_wrong))
                Button(
                    onClick = ::unlock,
                    enabled = isValidPin(pin),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(Res.string.unlock))
                }
                if (canUseBiometrics) {
                    OutlinedButton(onClick = ::authenticate, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Filled.Fingerprint, contentDescription = null)
                        Text(stringResource(Res.string.biometrics_unlock), modifier = Modifier.padding(start = 8.dp))
                    }
                }
            }
        }
    }
}
