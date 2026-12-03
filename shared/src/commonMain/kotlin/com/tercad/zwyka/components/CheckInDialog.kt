// Copyright 2026 The terCAD team. All rights reserved.
// Use of this source code is governed by a CC BY-NC-ND 4.0 license that can be found in the LICENSE file.

package com.tercad.zwyka.components

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SentimentDissatisfied
import androidx.compose.material.icons.filled.SentimentNeutral
import androidx.compose.material.icons.filled.SentimentSatisfied
import androidx.compose.material.icons.filled.SentimentVeryDissatisfied
import androidx.compose.material.icons.filled.SentimentVerySatisfied
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.stringArrayResource
import org.jetbrains.compose.resources.stringResource

import com.tercad.zwyka.core.model.CheckIn
import com.tercad.zwyka.defines.currentColorScheme
import com.tercad.zwyka.resources.Res
import com.tercad.zwyka.resources.check_in_mood
import com.tercad.zwyka.resources.check_in_skip
import com.tercad.zwyka.resources.check_in_sleep
import com.tercad.zwyka.resources.check_in_stop
import com.tercad.zwyka.resources.moods
import com.tercad.zwyka.widgets.popupShortcuts

/** Faces of the mood scale, from 1 (awful) to 5 (great). */
val moodIcons: List<ImageVector> = listOf(
    Icons.Filled.SentimentVeryDissatisfied,
    Icons.Filled.SentimentDissatisfied,
    Icons.Filled.SentimentNeutral,
    Icons.Filled.SentimentSatisfied,
    Icons.Filled.SentimentVerySatisfied,
)

/** Hours of the sleep scale, from 1 (5 hours or less) to 5 (9 hours or more). */
val sleepLabels: List<String> = listOf("≤ 5", "6", "7", "8", "≥ 9")

/*
 * Daily check-in in two steps: the mood, then the hours of sleep
 */
@Composable
fun CheckInDialog(
    date: String,
    onDone: (CheckIn) -> Unit,
    onStop: () -> Unit,
) {
    var mood by remember { mutableStateOf<Int?>(null) }
    var isSleepStep by remember { mutableStateOf(false) }

    fun next(value: Int?) {
        if (isSleepStep) {
            onDone(CheckIn(date = date, mood = mood, sleep = value))
        } else {
            mood = value
            isSleepStep = true
        }
    }

    fun close() {
        onDone(CheckIn(date = date, mood = mood))
    }

    val moodNames = stringArrayResource(Res.array.moods)

    AlertDialog(
        onDismissRequest = ::close,
        modifier = Modifier.popupShortcuts(onEnter = null),
        title = {
            Text(stringResource(if (isSleepStep) Res.string.check_in_sleep else Res.string.check_in_mood))
        },
        text = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (isSleepStep) {
                    sleepLabels.forEachIndexed { index, label ->
                        ScaleOption(onClick = { next(index + 1) }, modifier = Modifier.weight(1f)) {
                            Text(label, style = MaterialTheme.typography.titleMedium, maxLines = 1, softWrap = false)
                        }
                    }
                } else {
                    moodIcons.forEachIndexed { index, icon ->
                        ScaleOption(
                            onClick = { next(index + 1) },
                            modifier = Modifier
                                .weight(1f)
                                .semantics { contentDescription = moodNames.getOrElse(index) { "${index + 1}" } },
                        ) {
                            Icon(icon, contentDescription = null, modifier = Modifier.size(32.dp))
                        }
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onStop) { Text(stringResource(Res.string.check_in_stop)) }
        },
        confirmButton = {
            TextButton(onClick = { next(null) }) { Text(stringResource(Res.string.check_in_skip)) }
        },
    )
}

/* One point of a check-in scale: an outlined square of at least 48.dp (WCAG 2.5.8) */
@Composable
private fun ScaleOption(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(8.dp)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(shape)
            .border(1.dp, currentColorScheme().outline, shape)
            .clickable(role = Role.Button, onClick = onClick),
    ) {
        content()
    }
}
