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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.boardpm.app.tnb.model.NoteDuration
import com.boardpm.app.tnb.model.TnbBlock
import com.boardpm.app.tnb.model.TnbClef
import com.boardpm.app.tnb.score.ScoreEvent
import com.boardpm.app.tnb.score.ScoreMeasure
import kotlin.math.roundToInt

private const val TREBLE_BOTTOM_STEP = 4 * 7 + 2 // E4
private const val TREBLE_TOP_STEP = 5 * 7 + 3    // F5
private const val TREBLE_MIDDLE_STEP = 4 * 7 + 6 // B4
private const val BASS_BOTTOM_STEP = 2 * 7 + 4   // G2
private const val BASS_TOP_STEP = 3 * 7 + 5      // A3
private const val BASS_MIDDLE_STEP = 3 * 7 + 1   // D3
private const val GRAND_STAFF_SPLIT_STEP = 4 * 7 + 0 // C4

@Composable
internal fun PartBlockView(block: TnbBlock.PartBlock) {
    val textMeasurer = rememberTextMeasurer()

    val measurePad = 18.dp
    val clefAreaWidth = 54.dp
    val stepPx = 6.dp
    val grandGapSteps = 10

    val allSteps = remember(block) {
        block.measures.flatMap { it.events }
            .filterIsInstance<ScoreEvent.Notes>()
            .flatMap { it.chord.pitches }
            .map { it.diatonicStep }
    }

    val topRefLineStep = if (block.useGrandStaff || block.clef == TnbClef.TREBLE) TREBLE_TOP_STEP else BASS_TOP_STEP
    val bottomRefLineStep = if (block.useGrandStaff || block.clef == TnbClef.BASS) BASS_BOTTOM_STEP else TREBLE_BOTTOM_STEP

    val extraStepsAbove = ((allSteps.maxOrNull() ?: topRefLineStep) - topRefLineStep).coerceAtLeast(0)
    val extraStepsBelow = (bottomRefLineStep - (allSteps.minOrNull() ?: bottomRefLineStep)).coerceAtLeast(0)

    val staffTopOffset = (36 + extraStepsAbove * 6).dp
    val staffBottomOffset = (36 + extraStepsBelow * 6).dp
    val staffsSpan = if (block.useGrandStaff) stepPx * (8 + grandGapSteps + 8) else stepPx * 8
    val canvasHeight = staffTopOffset + staffsSpan + staffBottomOffset

    val totalEventsWidth = block.measures.sumOf { measure ->
        measure.events.sumOf { ev -> scoreEventWidthInt(ev.beatUnits) }
    }.dp
    val contentWidth = clefAreaWidth + totalEventsWidth + measurePad * block.measures.size + 16.dp

    val headerMeta = if (block.useGrandStaff) {
        "Clave de Sol + Fa · ${block.rhythm}"
    } else {
        "${block.clef.label} · ${block.rhythm}"
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(BoardPmColors.Panel)
            .border(1.dp, BoardPmColors.Border)
            .padding(12.dp)
    ) {
        NotebookBlockHeader(title = "\$${block.variableName}", meta = headerMeta)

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
                val halfStep = stepPx.toPx()
                val leftStart = 6.dp.toPx()
                val clefRight = clefAreaWidth.toPx()

                val topStaffTopY = staffTopOffset.toPx()
                val topStaffBottomY = topStaffTopY + 8f * halfStep
                val bassStaffTopY = if (block.useGrandStaff) topStaffBottomY + grandGapSteps * halfStep else topStaffTopY
                val bassStaffBottomY = bassStaffTopY + 8f * halfStep
                val systemTopY = topStaffTopY
                val systemBottomY = if (block.useGrandStaff) bassStaffBottomY else topStaffBottomY

                fun stepToY(diatonicStep: Int, useTreble: Boolean): Float {
                    return if (useTreble) {
                        topStaffBottomY - (diatonicStep - TREBLE_BOTTOM_STEP) * halfStep
                    } else {
                        bassStaffBottomY - (diatonicStep - BASS_BOTTOM_STEP) * halfStep
                    }
                }

                if (block.useGrandStaff) {
                    for (lineIndex in 0..4) {
                        val ty = topStaffBottomY - (lineIndex * 2) * halfStep
                        drawLine(BoardPmColors.StaffLine, Offset(leftStart, ty), Offset(size.width - 8.dp.toPx(), ty), 1.2.dp.toPx())
                        val by = bassStaffBottomY - (lineIndex * 2) * halfStep
                        drawLine(BoardPmColors.StaffLine, Offset(leftStart, by), Offset(size.width - 8.dp.toPx(), by), 1.2.dp.toPx())
                    }
                    drawClefGlyph(TnbClef.TREBLE, textMeasurer, leftStart + 8.dp.toPx(), topStaffTopY, topStaffBottomY, halfStep)
                    drawClefGlyph(TnbClef.BASS, textMeasurer, leftStart + 8.dp.toPx(), bassStaffTopY, bassStaffBottomY, halfStep)
                } else {
                    for (lineIndex in 0..4) {
                        val y = topStaffBottomY - (lineIndex * 2) * halfStep
                        drawLine(BoardPmColors.StaffLine, Offset(leftStart, y), Offset(size.width - 8.dp.toPx(), y), 1.2.dp.toPx())
                    }
                    drawClefGlyph(block.clef, textMeasurer, leftStart + 8.dp.toPx(), topStaffTopY, topStaffBottomY, halfStep)
                }

                drawLine(BoardPmColors.TextPrimary, Offset(leftStart, systemTopY), Offset(leftStart, systemBottomY), 2.dp.toPx())

                var cursorX = clefRight + 6.dp.toPx()
                val padMeasurePx = measurePad.toPx()

                block.measures.forEach { measure: ScoreMeasure ->
                    measure.events.forEach { event ->
                        val eventWidthPx = scoreEventWidthInt(event.beatUnits).dp.toPx()
                        val centerX = cursorX + minOf(eventWidthPx / 2f, 22.dp.toPx())

                        when (event) {
                            is ScoreEvent.Rest -> {
                                val restY = if (block.useGrandStaff || block.clef == TnbClef.TREBLE) {
                                    stepToY(TREBLE_MIDDLE_STEP, useTreble = true)
                                } else {
                                    stepToY(BASS_MIDDLE_STEP, useTreble = false)
                                }
                                drawRect(
                                    color = BoardPmColors.TextSecondary,
                                    topLeft = Offset(centerX - 6.dp.toPx(), restY - 3.dp.toPx()),
                                    size = Size(12.dp.toPx(), 6.dp.toPx())
                                )
                            }

                            is ScoreEvent.Notes -> drawScoreNotesEvent(
                                event = event,
                                useGrandStaff = block.useGrandStaff,
                                defaultClef = block.clef,
                                cursorX = cursorX,
                                centerX = centerX,
                                eventWidthPx = eventWidthPx,
                                padMeasurePx = padMeasurePx,
                                textMeasurer = textMeasurer,
                                stepToY = ::stepToY
                            )
                        }
                        cursorX += eventWidthPx
                    }

                    val barX = cursorX + padMeasurePx * 0.4f
                    drawLine(BoardPmColors.StaffLine, Offset(barX, systemTopY), Offset(barX, systemBottomY), 1.6.dp.toPx())
                    cursorX += padMeasurePx
                }
            }
        }
    }
}

private fun scoreEventWidthInt(beatUnits: Double): Int {
    return (36.0 + (beatUnits - 1.0).coerceAtLeast(0.0) * 20.0).roundToInt().coerceIn(32, 110)
}

private fun DrawScope.drawScoreNotesEvent(
    event: ScoreEvent.Notes,
    useGrandStaff: Boolean,
    defaultClef: TnbClef,
    cursorX: Float,
    centerX: Float,
    eventWidthPx: Float,
    padMeasurePx: Float,
    textMeasurer: TextMeasurer,
    stepToY: (Int, Boolean) -> Float
) {
    val duration = event.duration
    val rx = 6.5.dp.toPx()
    val ry = 4.6.dp.toPx()
    val isHollow = duration == NoteDuration.WHOLE || duration == NoteDuration.DOTTED_HALF || duration == NoteDuration.HALF
    val isDotted = duration == NoteDuration.DOTTED_HALF || duration == NoteDuration.DOTTED_QUARTER || duration == NoteDuration.DOTTED_EIGHTH
    val hasStem = duration != NoteDuration.WHOLE

    val groupedByStaff = if (useGrandStaff) {
        event.chord.pitches.groupBy { it.diatonicStep >= GRAND_STAFF_SPLIT_STEP }
    } else {
        mapOf((defaultClef == TnbClef.TREBLE) to event.chord.pitches)
    }

    groupedByStaff.forEach { (isTrebleStaff, pitches) ->
        val staffBottomStep = if (isTrebleStaff) TREBLE_BOTTOM_STEP else BASS_BOTTOM_STEP
        val staffTopStep = if (isTrebleStaff) TREBLE_TOP_STEP else BASS_TOP_STEP
        val staffMidStep = if (isTrebleStaff) TREBLE_MIDDLE_STEP else BASS_MIDDLE_STEP

        val minStep = pitches.minOf { it.diatonicStep }
        val maxStep = pitches.maxOf { it.diatonicStep }

        if (minStep <= staffBottomStep - 2) {
            var s = staffBottomStep - 2
            while (s >= minStep) {
                val ly = stepToY(s, isTrebleStaff)
                drawLine(BoardPmColors.TextSecondary, Offset(centerX - rx - 4.dp.toPx(), ly), Offset(centerX + rx + 4.dp.toPx(), ly), 1.2.dp.toPx())
                s -= 2
            }
        }
        if (maxStep >= staffTopStep + 2) {
            var s = staffTopStep + 2
            while (s <= maxStep) {
                val ly = stepToY(s, isTrebleStaff)
                drawLine(BoardPmColors.TextSecondary, Offset(centerX - rx - 4.dp.toPx(), ly), Offset(centerX + rx + 4.dp.toPx(), ly), 1.2.dp.toPx())
                s += 2
            }
        }

        if (hasStem) {
            val stemDown = (minStep + maxStep) / 2f >= staffMidStep
            val stemLen = 28.dp.toPx()
            val stemX = if (stemDown) centerX - rx + 1.dp.toPx() else centerX + rx - 1.dp.toPx()
            val startY = stepToY(if (stemDown) maxStep else minStep, isTrebleStaff)
            val endY = stepToY(if (stemDown) minStep else maxStep, isTrebleStaff) + (if (stemDown) stemLen else -stemLen)
            drawLine(BoardPmColors.TextPrimary, Offset(stemX, startY), Offset(stemX, endY), 1.6.dp.toPx())
            drawFlagsIfNeeded(duration, stemX, endY, stemDown)
        }

        pitches.forEach { pitch ->
            val y = stepToY(pitch.diatonicStep, isTrebleStaff)
            val headColor = if (pitch.letRing || event.tiedFromPrev || event.tiedToNext) {
                BoardPmColors.AccentOrange
            } else {
                BoardPmColors.TextPrimary
            }

            if (isHollow) {
                drawOval(BoardPmColors.Panel, Offset(centerX - rx, y - ry), Size(rx * 2f, ry * 2f))
                drawOval(headColor, Offset(centerX - rx, y - ry), Size(rx * 2f, ry * 2f), style = Stroke(2.dp.toPx()))
            } else {
                drawOval(headColor, Offset(centerX - rx, y - ry), Size(rx * 2f, ry * 2f))
            }

            if (isDotted) {
                drawCircle(headColor, radius = 2.2.dp.toPx(), center = Offset(centerX + rx + 5.dp.toPx(), y))
            }

            if (pitch.accidental != null) {
                val accMeasured = textMeasurer.measure(
                    text = pitch.accidental.toString(),
                    style = TextStyle(color = BoardPmColors.AccentOrange, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                )
                drawText(accMeasured, topLeft = Offset(centerX - rx - accMeasured.size.width - 2.dp.toPx(), y - accMeasured.size.height / 2f))
            }

            if (event.tiedFromPrev) {
                val tieIn = Path().apply {
                    moveTo(cursorX - 6.dp.toPx(), y + 5.dp.toPx())
                    quadraticTo((cursorX - 6.dp.toPx() + centerX - rx) / 2f, y + 14.dp.toPx(), centerX - rx - 1.dp.toPx(), y + 5.dp.toPx())
                }
                drawPath(tieIn, color = BoardPmColors.AccentOrange, style = Stroke(width = 1.8.dp.toPx()))
            }

            if (event.tiedToNext) {
                val targetX = cursorX + eventWidthPx + padMeasurePx * 0.6f
                val tieOut = Path().apply {
                    moveTo(centerX + rx + 2.dp.toPx(), y + 5.dp.toPx())
                    quadraticTo((centerX + rx + targetX) / 2f, y + 14.dp.toPx(), targetX, y + 5.dp.toPx())
                }
                drawPath(tieOut, color = BoardPmColors.AccentOrange, style = Stroke(width = 1.8.dp.toPx()))
            } else if (pitch.letRing) {
                val tie = Path().apply {
                    moveTo(centerX + rx + 1.dp.toPx(), y + 2.dp.toPx())
                    quadraticTo(centerX + rx + 8.dp.toPx(), y + 9.dp.toPx(), centerX + rx + 15.dp.toPx(), y + 2.dp.toPx())
                }
                drawPath(tie, color = BoardPmColors.AccentOrange, style = Stroke(width = 1.6.dp.toPx()))
            }
        }
    }
}

private fun DrawScope.drawClefGlyph(
    clef: TnbClef,
    textMeasurer: TextMeasurer,
    x: Float,
    topLineY: Float,
    bottomLineY: Float,
    halfStep: Float
) {
    val label = if (clef == TnbClef.TREBLE) "G" else "F"
    val measured = textMeasurer.measure(
        text = label,
        style = TextStyle(color = BoardPmColors.AccentOrange, fontFamily = FontFamily.Serif, fontSize = 24.sp, fontWeight = FontWeight.Bold)
    )
    drawText(measured, topLeft = Offset(x, (topLineY + bottomLineY) / 2f - measured.size.height / 2f))
    if (clef == TnbClef.BASS) {
        val dotX = x + measured.size.width + 3.dp.toPx()
        drawCircle(BoardPmColors.AccentOrange, radius = 2.dp.toPx(), center = Offset(dotX, topLineY + halfStep))
        drawCircle(BoardPmColors.AccentOrange, radius = 2.dp.toPx(), center = Offset(dotX, topLineY + halfStep * 3f))
    }
}

private fun DrawScope.drawFlagsIfNeeded(
    duration: NoteDuration,
    stemX: Float,
    stemTipY: Float,
    stemDown: Boolean
) {
    val flagCount = when (duration) {
        NoteDuration.EIGHTH, NoteDuration.DOTTED_EIGHTH -> 1
        NoteDuration.SIXTEENTH -> 2
        else -> 0
    }
    if (flagCount == 0) return

    val dir = if (stemDown) -1f else 1f
    val flagLen = 8.dp.toPx()
    repeat(flagCount) { idx ->
        val y = stemTipY + dir * (idx * 5.dp.toPx())
        drawLine(BoardPmColors.TextPrimary, Offset(stemX, y), Offset(stemX + flagLen, y + dir * 6.dp.toPx()), 2.dp.toPx(), StrokeCap.Round)
    }
}
