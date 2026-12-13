// Copyright 2026 The terCAD team. All rights reserved.
// Use of this source code is governed by a CC BY-NC-ND 4.0 license that can be found in the LICENSE file.

package com.tercad.zwyka.components

import androidx.compose.foundation.Canvas
import org.jetbrains.compose.resources.stringResource
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp

import com.tercad.zwyka.defines.CompletenessType
import com.tercad.zwyka.core.model.INACTIVE_MARK
import com.tercad.zwyka.defines.statusOptions
import com.tercad.zwyka.resources.Res
import com.tercad.zwyka.resources.skip

private const val OVER_100_MARK = "▣"

/* Filled share of the colored circle per status, from "0% start" to "100%" */
private val statusFractions = listOf(0.1f, 0.25f, 0.5f, 0.75f, 1f)

/* Opacity of the circle drawn under the filled share */
private const val TRACK_ALPHA = 0.2f

/** Spoken name of [mark] ("100%", "Skip"), or null when the mark reads well as is, e.g. a number. */
@Composable
fun statusMarkDescription(mark: String): String? =
    if (mark == INACTIVE_MARK) {
        stringResource(Res.string.skip)
    } else {
        statusOptions.firstOrNull { it.mark == mark }?.let { stringResource(it.label) }
    }

/**
 * Renders a status mark; "▣" is drawn because the web build has no font glyph for it.
 *
 * [CompletenessType.COLORS] draws status marks as circles with a pie share filled with [color].
 * Screen readers announce the [description] instead of the symbol or the shape.
 */
@Composable
fun StatusMark(
    mark: String,
    modifier: Modifier = Modifier,
    color: Color = LocalContentColor.current,
    style: TextStyle = MaterialTheme.typography.bodyMedium,
    type: CompletenessType = CompletenessType.SYMBOLS,
    description: String? = statusMarkDescription(mark),
) {
    @Suppress("NAME_SHADOWING")
    val modifier = if (description == null) modifier else modifier.semantics { contentDescription = description }
    val colored = type == CompletenessType.COLORS
    val fraction = statusFractions.getOrNull(statusOptions.indexOfFirst { it.mark == mark })
    if (colored && fraction != null) {
        Canvas(modifier.size(18.dp)) {
            drawCircle(color = color.copy(alpha = TRACK_ALPHA))
            drawArc(color = color, startAngle = -90f, sweepAngle = 360f * fraction, useCenter = true)
        }
        return
    }
    if (mark != OVER_100_MARK) {
        Text(text = mark, modifier = modifier, color = color, style = style)
        return
    }
    Canvas(modifier.size(if (colored) 18.dp else 14.dp)) {
        val stroke = 1.5.dp.toPx()
        drawRect(
            color = color,
            topLeft = Offset(stroke / 2, stroke / 2),
            size = Size(size.width - stroke, size.height - stroke),
            style = Stroke(width = stroke),
        )
        val inset = size.width * 0.3f
        drawRect(
            color = color,
            topLeft = Offset(inset, inset),
            size = Size(size.width - 2 * inset, size.height - 2 * inset),
        )
    }
}
