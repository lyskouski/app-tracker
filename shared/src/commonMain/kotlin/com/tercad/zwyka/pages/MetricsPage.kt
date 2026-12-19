// Copyright 2026 The terCAD team. All rights reserved.
// Use of this source code is governed by a CC BY-NC-ND 4.0 license that can be found in the LICENSE file.

package com.tercad.zwyka.pages

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import org.jetbrains.compose.resources.stringArrayResource
import org.jetbrains.compose.resources.stringResource

import com.tercad.zwyka.components.ProgressCalendar
import com.tercad.zwyka.core.model.CHECK_IN_SCALE
import com.tercad.zwyka.core.model.CheckIn
import com.tercad.zwyka.core.model.DayState
import com.tercad.zwyka.core.model.Habit
import com.tercad.zwyka.core.progress.calculateProgressHistory
import com.tercad.zwyka.core.progress.toMarks
import com.tercad.zwyka.defines.DateFormat
import com.tercad.zwyka.defines.WeekStart
import com.tercad.zwyka.defines.currentColorScheme
import com.tercad.zwyka.resources.Res
import com.tercad.zwyka.resources.metrics
import com.tercad.zwyka.resources.metrics_completion
import com.tercad.zwyka.resources.metrics_days
import com.tercad.zwyka.resources.metrics_mood
import com.tercad.zwyka.resources.metrics_sleep
import com.tercad.zwyka.resources.months_short
import com.tercad.zwyka.widgets.BottomBar
import com.tercad.zwyka.widgets.BottomBarBackButton
import com.tercad.zwyka.widgets.Heading
import com.tercad.zwyka.widgets.screenTitle

/** Number of days (including today) on the progress graph. */
private const val METRICS_DAYS = 66

/** Number of days that fill the width of the progress graph; the earlier ones are scrolled to. */
private const val METRICS_VISIBLE_DAYS = 30

class MetricsPage(
    private val habits: List<Habit>,
    private val dayStates: List<DayState>,
    private val checkIns: List<CheckIn>,
    private val today: LocalDate,
    private val weekStart: WeekStart,
) : Screen {
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow

        Scaffold(
            modifier = Modifier.screenTitle(stringResource(Res.string.metrics)),
            containerColor = currentColorScheme().surface,
            bottomBar = {
                BottomBar {
                    BottomBarBackButton(
                        onClick = { navigator.pop() },
                        modifier = Modifier.align(Alignment.CenterStart),
                    )
                }
            },
        ) { contentPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(contentPadding)
                    .statusBarsPadding()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Heading(stringResource(Res.string.metrics))

                val dates = remember(today) {
                    (METRICS_DAYS - 1 downTo 0).map { offset ->
                        today.minus(offset, DateTimeUnit.DAY).toString()
                    }
                }
                val marks = remember(dayStates) { dayStates.toMarks() }
                val progress = remember(habits, marks, dates) {
                    calculateProgressHistory(habits, marks, dates)
                }

                val checkInsByDate = remember(checkIns) { checkIns.associateBy { it.date } }

                ProgressGraph(
                    dates = dates,
                    progress = progress,
                    moods = dates.map { checkInsByDate[it]?.mood },
                    sleeps = dates.map { checkInsByDate[it]?.sleep },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                )

                ProgressCalendar(
                    habits = habits,
                    marks = marks,
                    today = today,
                    weekStart = weekStart,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                )
            }
        }
    }
}

/*
 * Line graph of the daily progress, with the answers of the daily check-in (when there are any)
 * on the right axis: its 5 points are on the 0, 25, 50, 75 and 100% grid lines.
 *
 *     ^ Completion, %     Mood  Sleep ^
 *     |      •                        | 5
 *     |   •     •                     | 3
 *     +-------------------------------+ 1
 *                                  Days
 */
@Composable
private fun ProgressGraph(
    dates: List<String>,
    progress: List<Float?>,
    moods: List<Int?>,
    sleeps: List<Int?>,
    modifier: Modifier = Modifier,
) {
    val colorScheme = currentColorScheme()
    val axisColor = colorScheme.onSurface
    val gridColor = colorScheme.outlineVariant
    val labelColor = colorScheme.onSurfaceVariant
    val lineColor = colorScheme.primary
    // Contrast of at least 3:1 to the surface (WCAG 1.4.11)
    val isDark = colorScheme.surface.luminance() < 0.5f
    val moodColor = if (isDark) Color(0xFFFFA726) else Color(0xFFEF6C00)
    val sleepColor = if (isDark) Color(0xFF26A69A) else Color(0xFF00695C)
    val hasCheckIns = moods.any { it != null } || sleeps.any { it != null }
    val labelStyle = MaterialTheme.typography.labelSmall.copy(color = labelColor)
    val titleStyle = MaterialTheme.typography.labelMedium.copy(color = axisColor)
    val textMeasurer = rememberTextMeasurer()
    val monthNames = stringArrayResource(Res.array.months_short)
    val daysTitle = stringResource(Res.string.metrics_days)
    val completionTitle = stringResource(Res.string.metrics_completion)
    val moodTitle = stringResource(Res.string.metrics_mood)
    val sleepTitle = stringResource(Res.string.metrics_sleep)
    val dayLabels = remember(dates, monthNames) {
        dates.map { DateFormat.DD_MMM.format(it, monthNames) }
    }
    val description = dates.indices.joinToString { index ->
        buildString {
            append("${dates[index]}: ${progress[index]?.let { "${(it * 100).roundToInt()}%" } ?: "-"}")
            moods[index]?.let { append(", $moodTitle $it/$CHECK_IN_SCALE") }
            sleeps[index]?.let { append(", $sleepTitle $it/$CHECK_IN_SCALE") }
        }
    }
    val scrollState = rememberScrollState()
    // The latest days are the most relevant.
    LaunchedEffect(scrollState.maxValue) {
        scrollState.scrollTo(scrollState.maxValue)
    }

    BoxWithConstraints(
        modifier = modifier.semantics { contentDescription = description },
    ) {
        val density = LocalDensity.current
        val width = constraints.maxWidth.toFloat()
        val height = constraints.maxHeight.toFloat()
        val arrowSize = with(density) { 6.dp.toPx() }
        val tickSize = with(density) { 4.dp.toPx() }
        val gap = with(density) { 4.dp.toPx() }
        val percentLabelWidth = textMeasurer.measure("100%", labelStyle).size.width
        val dayLabelHeight = textMeasurer.measure(dayLabels.first(), labelStyle).size.height
        val titleHeight = textMeasurer.measure(completionTitle, titleStyle).size.height
        val scaleLabelWidth = if (hasCheckIns) textMeasurer.measure("$CHECK_IN_SCALE", labelStyle).size.width else 0

        // Axes origin and the arrow tips; the right axis (if any) ends the days axis
        val originX = percentLabelWidth + gap * 2
        val originY = height - dayLabelHeight - tickSize - gap * 2 - titleHeight
        val topY = titleHeight + gap
        val rightX = if (hasCheckIns) width - scaleLabelWidth - gap * 2 else width

        // Plot area keeps a margin from the arrow tips
        val plotLeft = originX + gap * 2
        val plotRight = rightX - arrowSize * 3
        val plotTop = topY + arrowSize * 3
        val plotHeight = originY - plotTop
        if (plotHeight <= 0f || plotRight <= plotLeft) return@BoxWithConstraints

        // Days scroll between the axes: the last [METRICS_VISIBLE_DAYS] fill the plot area.
        val viewportLeft = originX
        val viewportRight = rightX - arrowSize * 1.5f
        val visibleDays = dates.size.coerceAtMost(METRICS_VISIBLE_DAYS)
        val daySpacing = if (visibleDays > 1) (plotRight - plotLeft) / (visibleDays - 1) else 0f
        val contentLeft = plotLeft - viewportLeft
        val contentWidth = contentLeft + daySpacing * (dates.size - 1).coerceAtLeast(0) + (viewportRight - plotRight)

        fun yOf(value: Float): Float = originY - plotHeight * value.coerceIn(0f, 1f)

        // Fixed part: grid, axes, scales and titles
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Horizontal grid with percentage labels.
            for (percent in 0..100 step 25) {
                val y = yOf(percent / 100f)
                if (percent > 0) {
                    drawLine(gridColor, Offset(originX, y), Offset(viewportRight, y), 1.dp.toPx())
                }
                val label = textMeasurer.measure("$percent%", labelStyle)
                drawText(
                    label,
                    topLeft = Offset(
                        originX - gap * 2 - label.size.width,
                        y - label.size.height / 2,
                    ),
                )
            }

            // Axes with arrows
            if (hasCheckIns) {
                drawLine(axisColor, Offset(originX, originY), Offset(rightX, originY), 1.5.dp.toPx())
                drawArrow(axisColor, Offset(rightX, originY), Offset(rightX, topY), arrowSize)
                // Check-in scale: 1 .. 5 on the grid lines
                for (point in 1..CHECK_IN_SCALE) {
                    val label = textMeasurer.measure("$point", labelStyle)
                    drawText(
                        label,
                        topLeft = Offset(rightX + gap * 2, yOf(scaleValue(point)) - label.size.height / 2),
                    )
                }
            } else {
                drawArrow(axisColor, Offset(originX, originY), Offset(rightX, originY), arrowSize)
            }
            drawArrow(axisColor, Offset(originX, originY), Offset(originX, topY), arrowSize)

            // Axis titles next to the arrow tips
            val daysLabel = textMeasurer.measure(daysTitle, titleStyle)
            drawText(
                daysLabel,
                topLeft = Offset(
                    rightX - daysLabel.size.width,
                    size.height - daysLabel.size.height,
                ),
            )
            drawText(
                textMeasurer.measure(completionTitle, titleStyle.copy(color = lineColor)),
                topLeft = Offset(originX + gap * 2, 0f),
            )
            // Legend of the check-in lines next to the right arrow tip, in the colors of the lines
            if (hasCheckIns) {
                val sleepLabel = textMeasurer.measure(sleepTitle, titleStyle.copy(color = sleepColor))
                val moodLabel = textMeasurer.measure(moodTitle, titleStyle.copy(color = moodColor))
                val sleepLeft = rightX - gap * 2 - sleepLabel.size.width
                drawText(sleepLabel, topLeft = Offset(sleepLeft, 0f))
                drawText(moodLabel, topLeft = Offset(sleepLeft - gap * 3 - moodLabel.size.width, 0f))
            }
        }

        // Scrolled part: day ticks, labels and lines.
        // Time goes left to right in every language.
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Box(
                modifier = Modifier
                    .offset { IntOffset(viewportLeft.roundToInt(), 0) }
                    .width(with(density) { (viewportRight - viewportLeft).toDp() })
                    .fillMaxHeight()
                    .horizontalScroll(scrollState),
            ) {
                Canvas(
                    modifier = Modifier
                        .width(with(density) { contentWidth.toDp() })
                        .fillMaxHeight(),
                ) {
                    fun xOf(index: Int): Float = contentLeft + daySpacing * index

                    // Day ticks with labels, counting back from the last day: every N-th day,
                    // where N is the fewest days whose spacing fits the widest label.
                    val measuredDays = dayLabels.map { textMeasurer.measure(it, labelStyle) }
                    val labelSlot = measuredDays.maxOf { it.size.width } + gap * 2
                    val labelStep = if (daySpacing > 0f) ceil(labelSlot / daySpacing).toInt().coerceAtLeast(1) else 1
                    var freeRight = size.width
                    for (index in dates.indices.reversed() step labelStep) {
                        val x = xOf(index)
                        drawLine(axisColor, Offset(x, originY), Offset(x, originY + tickSize), 1.dp.toPx())
                        val label = measuredDays[index]
                        val left = (x - label.size.width / 2).coerceIn(0f, size.width - label.size.width)
                        // Edge labels are shifted inwards: skip one that would still overlap its neighbour.
                        if (left + label.size.width > freeRight) continue
                        drawText(label, topLeft = Offset(left, originY + tickSize + gap))
                        freeRight = left - gap
                    }

                    // Lines are smooth curves through the points of the days: days without a value
                    // (no applicable habits, no check-in answers) are bridged to the next point.
                    // The check-in lines are shifted up and down, not to hide each other
                    // (and the progress line) on the same values.
                    val stroke = 2.dp.toPx()
                    val shift = 2.dp.toPx()
                    fun drawSeries(values: List<Float?>, color: Color, offsetY: Float = 0f) {
                        val points = values.mapIndexedNotNull { index, value ->
                            value?.let { Offset(xOf(index), yOf(it) + offsetY) }
                        }
                        if (points.size > 1) {
                            drawPath(smoothPath(points), color, style = Stroke(stroke, cap = StrokeCap.Round))
                        }
                        points.forEach { drawCircle(color, radius = stroke * 1.25f, center = it) }
                    }

                    drawSeries(progress, lineColor)
                    if (hasCheckIns) {
                        drawSeries(moods.map { it?.let(::scaleValue) }, moodColor, -shift)
                        drawSeries(sleeps.map { it?.let(::scaleValue) }, sleepColor, shift)
                    }
                }
            }
        }
    }
}

/*
 * Smooth curve through the [points] (ordered by x), as a monotone cubic spline (Fritsch–Butland):
 * it does not overshoot the points, so it stays within the 0 .. 100% of the graph
 * and is flat on its peaks.
 */
private fun smoothPath(points: List<Offset>): Path {
    val slopes = points.zipWithNext { a, b -> (b.y - a.y) / (b.x - a.x) }
    val tangents = points.indices.map { index ->
        when (index) {
            0 -> slopes.first()
            points.lastIndex -> slopes.last()
            else -> {
                val before = slopes[index - 1]
                val after = slopes[index]
                if (before * after <= 0f) 0f else 2 * before * after / (before + after)
            }
        }
    }
    return Path().apply {
        moveTo(points.first().x, points.first().y)
        for (index in 0 until points.lastIndex) {
            val from = points[index]
            val to = points[index + 1]
            val third = (to.x - from.x) / 3
            cubicTo(
                from.x + third, from.y + tangents[index] * third,
                to.x - third, to.y - tangents[index + 1] * third,
                to.x, to.y,
            )
        }
    }
}

/** Share of the height of a check-in [point] (1 .. 5): 0, 0.25, ... 1. */
private fun scaleValue(point: Int): Float = (point - 1f) / (CHECK_IN_SCALE - 1)

private fun DrawScope.drawArrow(
    color: Color,
    from: Offset,
    to: Offset,
    arrowSize: Float,
) {
    val stroke = 1.5.dp.toPx()
    drawLine(color, from, to, stroke)
    val direction = (to - from).let { it / it.getDistance() }
    val normal = Offset(-direction.y, direction.x)
    val base = to - direction * arrowSize * 1.5f
    drawPath(
        Path().apply {
            moveTo(to.x, to.y)
            lineTo(base.x + normal.x * arrowSize, base.y + normal.y * arrowSize)
            lineTo(base.x - normal.x * arrowSize, base.y - normal.y * arrowSize)
            close()
        },
        color,
    )
}
