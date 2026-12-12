package com.boardpm.app.ui.notebook

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.boardpm.app.tnb.model.TnbBlock
import com.boardpm.app.tnb.tab.TabBeat
import com.boardpm.app.ui.theme.BoardPmColors
import kotlin.math.roundToInt

private const val TAB_MEASURE_PAD_DP = 18f
private const val TAB_LEFT_HEADER_DP = 42f
private const val TAB_RIGHT_EDGE_DP = 8f

@Composable
internal fun TabsBlockView(block: TnbBlock.TabsBlock) {
    val textMeasurer = rememberTextMeasurer()
    val strings = block.stringLabels
    val stringSpacing = 24.dp
    val topPad = 24.dp
    val bottomPad = 20.dp
    val rowHeight = topPad + stringSpacing * (strings.size - 1) + bottomPad

    val slotWidthsDp = remember(block) {
        block.measures.map { measure -> measure.beats.map(::beatSlotWidthDpFloat) }
    }
    val measureWidthsDp = remember(slotWidthsDp) {
        slotWidthsDp.map { slots -> slots.sum() + TAB_MEASURE_PAD_DP }
    }
    val incomingSustains = remember(block) {
        TnbMeasureRowLayout.computeIncomingSustains(block.measures)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(BoardPmColors.Panel)
            .border(1.dp, BoardPmColors.Border)
            .padding(12.dp)
    ) {
        NotebookBlockHeader(
            title = "\$${block.variableName}",
            meta = "${block.instrument.displayName} ${strings.size}c · ${block.rhythm}"
        )

        Spacer(modifier = Modifier.height(8.dp))

        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val usableWidthDp = (maxWidth.value - TAB_LEFT_HEADER_DP - TAB_RIGHT_EDGE_DP).coerceAtLeast(140f)
            val rows = remember(measureWidthsDp, usableWidthDp) {
                TnbMeasureRowLayout.packMeasuresIntoRows(measureWidthsDp, usableWidthDp)
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                rows.forEach { row ->
                    TabRowCanvas(
                        block = block,
                        row = row,
                        slotWidthsDp = slotWidthsDp,
                        initialSustainedFrets = incomingSustains[row.measureIndices.first()],
                        textMeasurer = textMeasurer,
                        topPad = topPad,
                        stringSpacing = stringSpacing,
                        rowHeight = rowHeight
                    )
                }
            }
        }
    }
}

@Composable
private fun TabRowCanvas(
    block: TnbBlock.TabsBlock,
    row: WrappedMeasureRow,
    slotWidthsDp: List<List<Float>>,
    initialSustainedFrets: Map<String, String>,
    textMeasurer: TextMeasurer,
    topPad: Dp,
    stringSpacing: Dp,
    rowHeight: Dp
) {
    val strings = block.stringLabels

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(rowHeight)
    ) {
        val leftPx = TAB_LEFT_HEADER_DP.dp.toPx()
        val padMeasurePx = (TAB_MEASURE_PAD_DP * row.widthScale).dp.toPx()
        val topPx = topPad.toPx()
        val spacingPx = stringSpacing.toPx()
        val bottomLineY = topPx + spacingPx * (strings.size - 1)

        strings.forEachIndexed { rowIdx, label ->
            val y = topPx + rowIdx * spacingPx
            drawLine(
                color = BoardPmColors.StaffLine,
                start = Offset(leftPx - 8.dp.toPx(), y),
                end = Offset(size.width - 4.dp.toPx(), y),
                strokeWidth = 1.2.dp.toPx()
            )
            val measured = textMeasurer.measure(
                text = label,
                style = TextStyle(
                    color = BoardPmColors.AccentOrange,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            )
            drawText(measured, topLeft = Offset(2.dp.toPx(), y - measured.size.height / 2f))
        }

        drawLine(
            color = BoardPmColors.TextPrimary,
            start = Offset(leftPx - 8.dp.toPx(), topPx),
            end = Offset(leftPx - 8.dp.toPx(), bottomLineY),
            strokeWidth = 2.dp.toPx()
        )

        var cursorX = leftPx + 4.dp.toPx()
        val sustainedFrets = initialSustainedFrets.toMutableMap()
        val sustainedStartX = mutableMapOf<String, Float>()
        sustainedFrets.keys.forEach { key -> sustainedStartX[key] = cursorX }

        row.measureIndices.forEach { mIdx ->
            val measure = block.measures[mIdx]
            val measureWidths = slotWidthsDp[mIdx]

            measure.beats.forEachIndexed { bIdx, beat ->
                val slotPx = (measureWidths[bIdx] * row.widthScale).dp.toPx()
                val slotEndX = cursorX + slotPx
                val centerX = cursorX + slotPx / 2f

                when (beat) {
                    is TabBeat.Rest -> {
                        sustainedFrets.clear()
                        sustainedStartX.clear()
                        val midY = (topPx + bottomLineY) / 2f
                        drawLine(
                            color = BoardPmColors.TextSecondary,
                            start = Offset(centerX - 5.dp.toPx(), midY),
                            end = Offset(centerX + 5.dp.toPx(), midY),
                            strokeWidth = 2.dp.toPx()
                        )
                    }

                    is TabBeat.Sustain -> drawSustainSegment(
                        strings = strings,
                        sustainedFrets = sustainedFrets,
                        sustainedStartX = sustainedStartX,
                        textMeasurer = textMeasurer,
                        topPx = topPx,
                        spacingPx = spacingPx,
                        cursorX = cursorX,
                        slotEndX = slotEndX,
                        showReminder = (bIdx == 0)
                    )

                    is TabBeat.Notes -> {
                        sustainedFrets.clear()
                        sustainedStartX.clear()
                        beat.chord.plucks.forEach { pluck ->
                            val stringIdx = strings.indexOf(pluck.stringLabel)
                            if (stringIdx >= 0) {
                                val y = topPx + stringIdx * spacingPx
                                val endOfPluckX = drawTabPluck(
                                    pluck = pluck,
                                    textMeasurer = textMeasurer,
                                    slotStartX = cursorX,
                                    slotWidthPx = slotPx,
                                    y = y
                                )
                                sustainedFrets[pluck.stringLabel] = pluck.firstFretDisplay
                                sustainedStartX[pluck.stringLabel] = endOfPluckX
                            }
                        }
                    }
                }
                cursorX += slotPx
            }

            val barX = cursorX + padMeasurePx * 0.4f
            drawLine(
                color = BoardPmColors.StaffLine,
                start = Offset(barX, topPx),
                end = Offset(barX, bottomLineY),
                strokeWidth = 1.6.dp.toPx()
            )
            sustainedStartX.keys.forEach { key -> sustainedStartX[key] = barX + 2.dp.toPx() }
            cursorX += padMeasurePx
        }
    }
}

private fun DrawScope.drawSustainSegment(
    strings: List<String>,
    sustainedFrets: Map<String, String>,
    sustainedStartX: MutableMap<String, Float>,
    textMeasurer: TextMeasurer,
    topPx: Float,
    spacingPx: Float,
    cursorX: Float,
    slotEndX: Float,
    showReminder: Boolean
) {
    val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 5f), 0f)
    sustainedFrets.forEach { (sLabel, fretText) ->
        val sIdx = strings.indexOf(sLabel)
        if (sIdx >= 0) {
            val y = topPx + sIdx * spacingPx
            var lineStart = sustainedStartX[sLabel] ?: cursorX
            if (showReminder) {
                val reminder = textMeasurer.measure(
                    text = "($fretText)",
                    style = TextStyle(
                        color = BoardPmColors.AccentOrange,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
                val pillW = reminder.size.width + 4.dp.toPx()
                val pillH = reminder.size.height + 2.dp.toPx()
                val rx = cursorX + 10.dp.toPx()
                drawRect(
                    color = BoardPmColors.Panel,
                    topLeft = Offset(rx - pillW / 2f, y - pillH / 2f),
                    size = Size(pillW, pillH)
                )
                drawText(reminder, topLeft = Offset(rx - reminder.size.width / 2f, y - reminder.size.height / 2f))
                lineStart = rx + pillW / 2f
            }
            if (slotEndX > lineStart) {
                drawLine(
                    color = BoardPmColors.AccentOrange,
                    start = Offset(lineStart, y),
                    end = Offset(slotEndX, y),
                    strokeWidth = 2.dp.toPx(),
                    pathEffect = dash
                )
            }
            sustainedStartX[sLabel] = slotEndX
        }
    }
}

private fun beatSlotWidthDpFloat(beat: TabBeat): Float {
    val timingWidth = (beat.beatUnits * 36.0).roundToInt().coerceIn(28, 120)
    if (beat !is TabBeat.Notes) return timingWidth.toFloat()

    val techWidth = beat.chord.plucks.maxOfOrNull { pluck ->
        var units = pluck.steps.size * 30
        if (pluck.leadingTech != null) units += 16
        if (pluck.vibrato) units += 18
        if (pluck.letRing) units += 12
        units + 12
    } ?: 36
    return maxOf(timingWidth, techWidth).toFloat()
}
