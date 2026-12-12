package com.boardpm.app.ui.notebook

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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.boardpm.app.tnb.model.NoteDuration
import com.boardpm.app.tnb.model.TnbClef
import com.boardpm.app.tnb.score.ScoreEvent
import com.boardpm.app.ui.theme.BoardPmColors

internal const val TREBLE_BOTTOM_STEP = 4 * 7 + 2 // E4
internal const val TREBLE_TOP_STEP = 5 * 7 + 3    // F5
internal const val TREBLE_MIDDLE_STEP = 4 * 7 + 6 // B4
internal const val BASS_BOTTOM_STEP = 2 * 7 + 4   // G2
internal const val BASS_TOP_STEP = 3 * 7 + 5      // A3
internal const val BASS_MIDDLE_STEP = 3 * 7 + 1   // D3
private const val GRAND_STAFF_SPLIT_STEP = 4 * 7 + 0 // C4

internal fun DrawScope.drawScoreNotesEvent(
    event: ScoreEvent.Notes,
    useGrandStaff: Boolean,
    defaultClef: TnbClef,
    cursorX: Float,
    centerX: Float,
    eventWidthPx: Float,
    tieEndOffsetPx: Float,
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
                val startX = cursorX - 6.dp.toPx()
                val tieIn = Path().apply {
                    moveTo(startX, y + 5.dp.toPx())
                    quadraticTo((startX + centerX - rx) / 2f, y + 14.dp.toPx(), centerX - rx - 1.dp.toPx(), y + 5.dp.toPx())
                }
                drawPath(tieIn, color = BoardPmColors.AccentOrange, style = Stroke(width = 1.8.dp.toPx()))
            }

            if (event.tiedToNext) {
                val targetX = cursorX + eventWidthPx + tieEndOffsetPx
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

internal fun DrawScope.drawClefGlyph(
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
