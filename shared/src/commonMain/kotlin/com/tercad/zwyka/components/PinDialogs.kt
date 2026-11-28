// Copyright 2026 The terCAD team. All rights reserved.
// Use of this source code is governed by a CC BY-NC-ND 4.0 license that can be found in the LICENSE file.

package com.tercad.zwyka.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.stringResource

import com.tercad.zwyka.core.security.isValidPin
import com.tercad.zwyka.core.security.sanitizePin
import com.tercad.zwyka.resources.Res
import com.tercad.zwyka.resources.cancel
import com.tercad.zwyka.resources.pin_code
import com.tercad.zwyka.resources.pin_confirm
import com.tercad.zwyka.resources.pin_hint
import com.tercad.zwyka.resources.pin_mismatch
import com.tercad.zwyka.resources.pin_set
import com.tercad.zwyka.resources.pin_wrong
import com.tercad.zwyka.resources.save
import com.tercad.zwyka.widgets.ErrorMessage
import com.tercad.zwyka.widgets.TextInput
import com.tercad.zwyka.widgets.popupShortcuts

@Composable
fun PinField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    isError: Boolean = false,
    enabled: Boolean = true,
    imeAction: ImeAction = ImeAction.Done,
    onDone: () -> Unit = {},
) {
    TextInput(
        value = value,
        onValueChange = { onValueChange(sanitizePin(it)) },
        label = { Text(label) },
        modifier = modifier,
        enabled = enabled,
        isError = isError,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = imeAction),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        visualTransformation = PasswordVisualTransformation(),
    )
}

@Composable
fun PinSetupDialog(
    onDismiss: () -> Unit,
    onSave: (pin: String) -> Unit,
) {
    var pin by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf("") }
    val isMismatch = confirmation.length >= pin.length && confirmation.isNotEmpty() && confirmation != pin
    val canSave = isValidPin(pin) && pin == confirmation

    fun save() {
        if (canSave) onSave(pin)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.popupShortcuts(onEnter = ::save.takeIf { canSave }),
        title = { Text(stringResource(Res.string.pin_set)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PinField(
                    value = pin,
                    onValueChange = { pin = it },
                    label = stringResource(Res.string.pin_code),
                    imeAction = ImeAction.Next,
                    modifier = Modifier.fillMaxWidth(),
                )
                PinField(
                    value = confirmation,
                    onValueChange = { confirmation = it },
                    label = stringResource(Res.string.pin_confirm),
                    isError = isMismatch,
                    onDone = ::save,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (isMismatch) {
                    ErrorMessage(stringResource(Res.string.pin_mismatch))
                } else {
                    Text(stringResource(Res.string.pin_hint))
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(Res.string.cancel)) }
        },
        confirmButton = {
            TextButton(onClick = ::save, enabled = canSave) { Text(stringResource(Res.string.save)) }
        },
    )
}

@Composable
fun PinConfirmDialog(
    title: String,
    confirmText: String,
    verify: (pin: String) -> Boolean,
    onDismiss: () -> Unit,
    onConfirmed: () -> Unit,
) {
    var pin by remember { mutableStateOf("") }
    var isWrong by remember { mutableStateOf(false) }
    val canConfirm = isValidPin(pin)

    fun confirm() {
        if (!canConfirm) return
        if (verify(pin)) {
            onConfirmed()
        } else {
            isWrong = true
            pin = ""
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.popupShortcuts(onEnter = ::confirm.takeIf { canConfirm }),
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PinField(
                    value = pin,
                    onValueChange = {
                        pin = it
                        isWrong = false
                    },
                    label = stringResource(Res.string.pin_code),
                    isError = isWrong,
                    onDone = ::confirm,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (isWrong) ErrorMessage(stringResource(Res.string.pin_wrong))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(Res.string.cancel)) }
        },
        confirmButton = {
            TextButton(onClick = ::confirm, enabled = canConfirm) { Text(confirmText) }
        },
    )
}
