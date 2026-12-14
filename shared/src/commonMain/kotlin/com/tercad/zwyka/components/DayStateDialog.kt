// Copyright 2026 The terCAD team. All rights reserved.
// Use of this source code is governed by a CC BY-NC-ND 4.0 license that can be found in the LICENSE file.

package com.tercad.zwyka.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.stringResource

import com.tercad.zwyka.core.model.DONE_MARK
import com.tercad.zwyka.core.model.DayState
import com.tercad.zwyka.core.model.Habit
import com.tercad.zwyka.core.model.INACTIVE_MARK
import com.tercad.zwyka.core.model.formatNumericValue
import com.tercad.zwyka.core.model.hasNumericTarget
import com.tercad.zwyka.core.model.parseNumericValue
import com.tercad.zwyka.defines.CompletenessType
import com.tercad.zwyka.defines.DateFormat
import com.tercad.zwyka.defines.applicationColor
import com.tercad.zwyka.defines.applicationIcon
import com.tercad.zwyka.defines.statusOptions
import com.tercad.zwyka.resources.Res
import com.tercad.zwyka.resources.cancel
import com.tercad.zwyka.resources.date
import com.tercad.zwyka.resources.day_state_save_failed
import com.tercad.zwyka.resources.edit_day_state
import com.tercad.zwyka.resources.habit_name
import com.tercad.zwyka.resources.months_short
import com.tercad.zwyka.resources.save
import com.tercad.zwyka.resources.skip
import com.tercad.zwyka.resources.status
import com.tercad.zwyka.resources.target_value
import com.tercad.zwyka.widgets.ChoiceButton
import com.tercad.zwyka.widgets.ErrorMessage
import com.tercad.zwyka.widgets.TextInput
import com.tercad.zwyka.widgets.crossedOut
import com.tercad.zwyka.widgets.popupShortcuts
import org.jetbrains.compose.resources.stringArrayResource

@Composable
fun DayStateDialog(
    dayState: DayState,
    habit: Habit,
    dateFormat: DateFormat,
    completenessType: CompletenessType,
    saveError: String?,
    isSaving: Boolean,
    onStatusChange: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val monthNames = stringArrayResource(Res.array.months_short)
    val habitColor = applicationColor(habit.color)
        ?.takeIf { completenessType == CompletenessType.COLORS }
    // A stored value is selected, so typing replaces it.
    var value by remember(dayState) {
        val text = parseNumericValue(dayState.mark)?.let(::formatNumericValue).orEmpty()
        mutableStateOf(TextFieldValue(text, selection = TextRange(0, text.length)))
    }
    val parsedValue = parseNumericValue(value.text)?.takeIf { it >= 0 }
    // Enter completes the day: the typed value, or the target (100%) when none is typed.
    val enteredMark = if (habit.hasNumericTarget) {
        (if (value.text.isBlank()) habit.targetValue else parsedValue)?.let(::formatNumericValue)
    } else {
        DONE_MARK
    }

    val onEnter = enteredMark?.takeIf { !isSaving }?.let { mark -> { onStatusChange(mark) } }

    AlertDialog(
        onDismissRequest = {
            if (!isSaving) onDismiss()
        },
        modifier = Modifier.popupShortcuts(
            onEnter = onEnter,
            onDelete = { onStatusChange(INACTIVE_MARK) }.takeIf { !isSaving },
        ),
        title = { Text(stringResource(Res.string.edit_day_state)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                TextInput(
                    value = habit.title,
                    onValueChange = {},
                    readOnly = true,
                    singleLine = true,
                    label = { Text(stringResource(Res.string.habit_name)) },
                    leadingIcon = {
                        val icon = applicationIcon(habit.icon)
                        if (icon == null) {
                            Text("?", modifier = Modifier.crossedOut(habit.isNegative))
                        } else {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                modifier = Modifier.crossedOut(habit.isNegative),
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                TextInput(
                    value = dateFormat.format(dayState.date, monthNames),
                    onValueChange = {},
                    readOnly = true,
                    singleLine = true,
                    label = { Text(stringResource(Res.string.date)) },
                    modifier = Modifier.fillMaxWidth(),
                )
                if (habit.hasNumericTarget) {
                    // The value is what is changed here: typed right away.
                    val focusRequester = remember { FocusRequester() }
                    LaunchedEffect(focusRequester) { focusRequester.requestFocus() }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        TextInput(
                            value = value,
                            onValueChange = { value = it },
                            label = { Text(stringResource(Res.string.target_value)) },
                            singleLine = true,
                            isError = value.text.isNotBlank() && parsedValue == null,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Decimal,
                                imeAction = ImeAction.Done,
                            ),
                            keyboardActions = KeyboardActions(onDone = { onEnter?.invoke() }),
                            enabled = !isSaving,
                            modifier = Modifier
                                .weight(1f)
                                .focusRequester(focusRequester),
                        )
                        habit.targetType?.let { Text(it) }
                    }
                } else {
                    Text(stringResource(Res.string.status))
                    statusOptions.chunked(3).forEach { rowOptions ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            rowOptions.forEach { option ->
                                ChoiceButton(
                                    selected = dayState.mark == option.mark,
                                    onClick = { onStatusChange(option.mark) },
                                    modifier = Modifier.weight(1f),
                                    enabled = !isSaving,
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        StatusMark(
                                            mark = option.mark,
                                            color = habitColor ?: LocalContentColor.current,
                                            type = completenessType,
                                            // Named by the label below.
                                            description = null,
                                        )
                                        Text(stringResource(option.label))
                                    }
                                }
                            }
                        }
                    }
                }
                saveError?.let { error ->
                    ErrorMessage(stringResource(Res.string.day_state_save_failed, error))
                }
            }
        },
        confirmButton = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row {
                    TextButton(
                        onClick = { onStatusChange(INACTIVE_MARK) },
                        enabled = !isSaving,
                    ) {
                        Text(stringResource(Res.string.skip))
                    }
                    if (habit.hasNumericTarget) {
                        TextButton(
                            onClick = onDismiss,
                            enabled = !isSaving,
                        ) {
                            Text(stringResource(Res.string.cancel))
                        }
                    }
                }
                if (habit.hasNumericTarget) {
                    TextButton(
                        onClick = { parsedValue?.let { onStatusChange(formatNumericValue(it)) } },
                        enabled = !isSaving && parsedValue != null,
                    ) {
                        Text(stringResource(Res.string.save))
                    }
                } else {
                    TextButton(
                        onClick = onDismiss,
                        enabled = !isSaving,
                    ) {
                        Text(stringResource(Res.string.cancel))
                    }
                }
            }
        },
    )
}
