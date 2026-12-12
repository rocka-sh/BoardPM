package com.boardpm.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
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
import com.boardpm.app.tnb.tab.TabMeasure
import com.boardpm.app.tnb.tab.TabPluck
import com.boardpm.app.tnb.tab.TabTransition
import kotlin.math.roundToInt

@Composable
internal fun TabsBlockView(block: TnbBlock.TabsBlock) {
    val textMeasurer = rememberTextMeasurer()
    val strings = block.stringLabels
    val stringCount = strings.size

    val measurePad = 18.dp
    val leftHeaderWidth = 42.dp
    val stringSpacing = 24.dp
    val topPad = 24.dp
    val bottomPad = 20.dp
    val canvasHeight = topPad + stringSpacing * (stringCount - 1) + bottomPad

    val slotWidths: List<List<Dp>> = remember(block) {
        block.measures.map { measure ->
            measure.beats.map { beat -> beatSlotWidthDp(beat) }
        }
    }
    val totalSlotsWidth = slotWidths.flatten().fold(0.dp) { acc, w -> acc + w }
    val contentWidth = leftHeaderWidth + totalSlotsWidth + measurePad * block.measures.size + 16.dp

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

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
        ) {
            Canvas(
                modifier = Modifier
                    .width(contentWidth.coerceAtLeast(280.dp))
                    .height(canvasHeight)
            ) {
                val leftPx = leftHeaderWidth.toPx()
                val padMeasurePx = measurePad.toPx()
                val topPx = topPad.toPx()
                val spacingPx = stringSpacing.toPx()
                val bottomLineY = topPx + spacingPx * (stringCount - 1)

                strings.forEachIndexed { rowIdx, label ->
                    val y = topPx + rowIdx * spacingPx
                    drawLine(
                        color = BoardPmColors.StaffLine,
                        start = Offset(leftPx - 8.dp.toPx(), y),
                        end = Offset(size.width - 8.dp.toPx(), y),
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
                    drawText(
                        textLayoutResult = measured,
                        topLeft = Offset(4.dp.toPx(), y - measured.size.height / 2f)
                    )
                }

                drawLine(
                    color = BoardPmColors.TextPrimary,
                    start = Offset(leftPx - 8.dp.toPx(), topPx),
                    end = Offset(leftPx - 8.dp.toPx(), bottomLineY),
                    strokeWidth = 2.dp.toPx()
                )

                var cursorX = leftPx + 4.dp.toPx()
                val sustainedFrets = mutableMapOf<String, String>()
                val sustainedStartX = mutableMapOf<String, Float>()

                block.measures.forEachIndexed { mIdx, measure: TabMeasure ->
                    val measureWidths = slotWidths[mIdx]

                    measure.beats.forEachIndexed { bIdx, beat ->
                        val slotPx = measureWidths[bIdx].toPx()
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

                            is TabBeat.Sustain -> {
                                val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 5f), 0f)
                                sustainedFrets.forEach { (sLabel, fretText) ->
                                    val sIdx = strings.indexOf(sLabel)
                                    if (sIdx >= 0) {
                                        val y = topPx + sIdx * spacingPx
                                        var lineStart = sustainedStartX[sLabel] ?: cursorX
                                        if (bIdx == 0) {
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
                                            drawText(
                                                textLayoutResult = reminder,
                                                topLeft = Offset(rx - reminder.size.width / 2f, y - reminder.size.height / 2f)
                                            )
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
    }
}

private fun beatSlotWidthDp(beat: TabBeat): Dp {
    val timingWidth = (beat.beatUnits * 36.0).roundToInt().coerceIn(28, 120)
    if (beat !is TabBeat.Notes) return timingWidth.dp

    val techWidth = beat.chord.plucks.maxOfOrNull { pluck ->
        var units = pluck.steps.size * 30
        if (pluck.leadingTech != null) units += 16
        if (pluck.vibrato) units += 18
        if (pluck.letRing) units += 12
        units + 12
    } ?: 36
    return maxOf(timingWidth, techWidth).dp
}

private fun DrawScope.drawTabPluck(
    pluck: TabPluck,
    textMeasurer: TextMeasurer,
    slotStartX: Float,
    slotWidthPx: Float,
    y: Float
): Float {
    val steps = pluck.steps
    val stepSpacing = 28.dp.toPx()
    val leadOffset = if (pluck.leadingTech != null) 10.dp.toPx() else 0f
    val totalStepsSpan = (steps.size - 1) * stepSpacing
    val firstCenterX = slotStartX + (slotWidthPx - totalStepsSpan) / 2f + leadOffset * 0.4f

    if (pluck.leadingTech != null) {
        val lxStart = firstCenterX - 18.dp.toPx()
        val lxEnd = firstCenterX - 7.dp.toPx()
        when (pluck.leadingTech) {
            TabTransition.HAMMER, TabTransition.PULL -> {
                val arc = Path().apply {
                    moveTo(lxStart, y - 4.dp.toPx())
                    quadraticTo((lxStart + lxEnd) / 2f, y - 14.dp.toPx(), lxEnd, y - 6.dp.toPx())
                }
                drawPath(arc, color = BoardPmColors.AccentOrange, style = Stroke(width = 1.5.dp.toPx()))
                val badge = textMeasurer.measure(
                    text = if (pluck.leadingTech == TabTransition.HAMMER) "H" else "P",
                    style = TextStyle(color = BoardPmColors.AccentOrange, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                )
                drawText(badge, topLeft = Offset((lxStart + lxEnd) / 2f - badge.size.width / 2f, y - 21.dp.toPx()))
            }
            TabTransition.SLIDE_UP -> drawLine(
                color = BoardPmColors.AccentOrange,
                start = Offset(lxStart, y + 6.dp.toPx()),
                end = Offset(lxEnd, y - 4.dp.toPx()),
                strokeWidth = 1.8.dp.toPx(),
                cap = StrokeCap.Round
            )
            TabTransition.SLIDE_DOWN -> drawLine(
                color = BoardPmColors.AccentOrange,
                start = Offset(lxStart, y - 6.dp.toPx()),
                end = Offset(lxEnd, y + 4.dp.toPx()),
                strokeWidth = 1.8.dp.toPx(),
                cap = StrokeCap.Round
            )
            else -> Unit
        }
    }

    var lastRightX = firstCenterX
    steps.forEachIndexed { idx, step ->
        val cx = firstCenterX + idx * stepSpacing
        val label = if (idx == 0 && pluck.letRing) "(${step.fretDisplay})" else step.fretDisplay
        val color = when {
            step.isDead -> BoardPmColors.TextSecondary
            step.isHarmonic -> BoardPmColors.HarmonicBlue
            pluck.letRing -> BoardPmColors.AccentOrange
            else -> BoardPmColors.TextPrimary
        }

        val measured = textMeasurer.measure(
            text = label,
            style = TextStyle(
                color = color,
                fontFamily = FontFamily.Monospace,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
        )
        val pillW = measured.size.width + 6.dp.toPx()
        val pillH = measured.size.height + 2.dp.toPx()
        drawRect(
            color = BoardPmColors.Panel,
            topLeft = Offset(cx - pillW / 2f, y - pillH / 2f),
            size = Size(pillW, pillH)
        )
        drawText(measured, topLeft = Offset(cx - measured.size.width / 2f, y - measured.size.height / 2f))
        lastRightX = cx + pillW / 2f

        if (idx > 0 && step.incomingTransition != null) {
            drawStepTransition(step.incomingTransition, firstCenterX + (idx - 1) * stepSpacing, cx, y, textMeasurer)
        }
    }

    if (pluck.vibrato) {
        val vxStart = lastRightX + 2.dp.toPx()
        val vy = y - 10.dp.toPx()
        val wave = Path().apply {
            moveTo(vxStart, vy)
            for (k in 0 until 3) {
                val segStart = vxStart + k * 5.dp.toPx()
                quadraticTo(segStart + 1.25.dp.toPx(), vy - 3.dp.toPx(), segStart + 2.5.dp.toPx(), vy)
                quadraticTo(segStart + 3.75.dp.toPx(), vy + 3.dp.toPx(), segStart + 5.dp.toPx(), vy)
            }
        }
        drawPath(wave, color = BoardPmColors.AccentOrange, style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round))
        lastRightX = vxStart + 16.dp.toPx()
    }

    return lastRightX
}

private fun DrawScope.drawStepTransition(
    transition: TabTransition,
    prevX: Float,
    cx: Float,
    y: Float,
    textMeasurer: TextMeasurer
) {
    val midX = (prevX + cx) / 2f
    when (transition) {
        TabTransition.HAMMER, TabTransition.PULL -> {
            val arc = Path().apply {
                moveTo(prevX + 3.dp.toPx(), y - 7.dp.toPx())
                quadraticTo(midX, y - 17.dp.toPx(), cx - 3.dp.toPx(), y - 7.dp.toPx())
            }
            drawPath(arc, color = BoardPmColors.AccentOrange, style = Stroke(width = 1.5.dp.toPx()))
            val tag = textMeasurer.measure(
                text = if (transition == TabTransition.HAMMER) "H" else "P",
                style = TextStyle(color = BoardPmColors.AccentOrange, fontSize = 9.sp, fontWeight = FontWeight.Bold)
            )
            drawText(tag, topLeft = Offset(midX - tag.size.width / 2f, y - 22.dp.toPx()))
        }
        TabTransition.SLIDE_UP -> drawLine(
            color = BoardPmColors.AccentOrange,
            start = Offset(prevX + 6.dp.toPx(), y + 5.dp.toPx()),
            end = Offset(cx - 6.dp.toPx(), y - 5.dp.toPx()),
            strokeWidth = 1.8.dp.toPx(),
            cap = StrokeCap.Round
        )
        TabTransition.SLIDE_DOWN -> drawLine(
            color = BoardPmColors.AccentOrange,
            start = Offset(prevX + 6.dp.toPx(), y - 5.dp.toPx()),
            end = Offset(cx - 6.dp.toPx(), y + 5.dp.toPx()),
            strokeWidth = 1.8.dp.toPx(),
            cap = StrokeCap.Round
        )
        TabTransition.BEND -> {
            val bendPath = Path().apply {
                moveTo(prevX + 6.dp.toPx(), y - 2.dp.toPx())
                quadraticTo(midX, y - 3.dp.toPx(), cx - 5.dp.toPx(), y - 13.dp.toPx())
            }
            drawPath(bendPath, color = BoardPmColors.AccentOrange, style = Stroke(width = 1.7.dp.toPx()))
            drawLine(BoardPmColors.AccentOrange, Offset(cx - 5.dp.toPx(), y - 13.dp.toPx()), Offset(cx - 9.dp.toPx(), y - 9.dp.toPx()), 1.6.dp.toPx())
            drawLine(BoardPmColors.AccentOrange, Offset(cx - 5.dp.toPx(), y - 13.dp.toPx()), Offset(cx - 2.dp.toPx(), y - 9.dp.toPx()), 1.6.dp.toPx())
        }
        TabTransition.RELEASE -> {
            val relPath = Path().apply {
                moveTo(prevX + 5.dp.toPx(), y - 12.dp.toPx())
                quadraticTo(midX, y - 3.dp.toPx(), cx - 6.dp.toPx(), y - 2.dp.toPx())
            }
            drawPath(relPath, color = BoardPmColors.AccentOrange, style = Stroke(width = 1.7.dp.toPx()))
            drawLine(BoardPmColors.AccentOrange, Offset(cx - 6.dp.toPx(), y - 2.dp.toPx()), Offset(cx - 10.dp.toPx(), y - 6.dp.toPx()), 1.6.dp.toPx())
        }
    }
}
