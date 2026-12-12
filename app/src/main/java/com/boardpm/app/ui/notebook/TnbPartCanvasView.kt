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
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.boardpm.app.tnb.model.TnbBlock
import com.boardpm.app.tnb.model.TnbClef
import com.boardpm.app.tnb.score.ScoreEvent
import com.boardpm.app.ui.theme.BoardPmColors
import kotlin.math.roundToInt

private const val PART_MEASURE_PAD_DP = 18f
private const val PART_CLEF_AREA_DP = 54f
private const val PART_RIGHT_EDGE_DP = 8f
private const val PART_STEP_DP = 6
private const val PART_GRAND_GAP_STEPS = 10

@Composable
internal fun PartBlockView(block: TnbBlock.PartBlock) {
    val textMeasurer = rememberTextMeasurer()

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

    val staffTopOffset = (36 + extraStepsAbove * PART_STEP_DP).dp
    val staffBottomOffset = (36 + extraStepsBelow * PART_STEP_DP).dp
    val staffsSpan = if (block.useGrandStaff) {
        (PART_STEP_DP * (8 + PART_GRAND_GAP_STEPS + 8)).dp
    } else {
        (PART_STEP_DP * 8).dp
    }
    val rowHeight = staffTopOffset + staffsSpan + staffBottomOffset

    val slotWidthsDp = remember(block) {
        block.measures.map { measure -> measure.events.map { ev -> scoreEventWidthFloat(ev.beatUnits) } }
    }
    val measureWidthsDp = remember(slotWidthsDp) {
        slotWidthsDp.map { slots -> slots.sum() + PART_MEASURE_PAD_DP }
    }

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

        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val usableWidthDp = (maxWidth.value - PART_CLEF_AREA_DP - PART_RIGHT_EDGE_DP).coerceAtLeast(140f)
            val rows = remember(measureWidthsDp, usableWidthDp) {
                TnbMeasureRowLayout.packMeasuresIntoRows(measureWidthsDp, usableWidthDp)
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                rows.forEach { row ->
                    PartRowCanvas(
                        block = block,
                        row = row,
                        slotWidthsDp = slotWidthsDp,
                        textMeasurer = textMeasurer,
                        staffTopOffset = staffTopOffset,
                        rowHeight = rowHeight
                    )
                }
            }
        }
    }
}

@Composable
private fun PartRowCanvas(
    block: TnbBlock.PartBlock,
    row: WrappedMeasureRow,
    slotWidthsDp: List<List<Float>>,
    textMeasurer: TextMeasurer,
    staffTopOffset: Dp,
    rowHeight: Dp
) {
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(rowHeight)
    ) {
        val halfStep = PART_STEP_DP.dp.toPx()
        val leftStart = 6.dp.toPx()
        val clefRight = PART_CLEF_AREA_DP.dp.toPx()
        val rightEdge = size.width - 4.dp.toPx()

        val topStaffTopY = staffTopOffset.toPx()
        val topStaffBottomY = topStaffTopY + 8f * halfStep
        val bassStaffTopY = if (block.useGrandStaff) topStaffBottomY + PART_GRAND_GAP_STEPS * halfStep else topStaffTopY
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
                drawLine(BoardPmColors.StaffLine, Offset(leftStart, ty), Offset(rightEdge, ty), 1.2.dp.toPx())
                val by = bassStaffBottomY - (lineIndex * 2) * halfStep
                drawLine(BoardPmColors.StaffLine, Offset(leftStart, by), Offset(rightEdge, by), 1.2.dp.toPx())
            }
            drawClefGlyph(TnbClef.TREBLE, textMeasurer, leftStart + 8.dp.toPx(), topStaffTopY, topStaffBottomY, halfStep)
            drawClefGlyph(TnbClef.BASS, textMeasurer, leftStart + 8.dp.toPx(), bassStaffTopY, bassStaffBottomY, halfStep)
        } else {
            for (lineIndex in 0..4) {
                val y = topStaffBottomY - (lineIndex * 2) * halfStep
                drawLine(BoardPmColors.StaffLine, Offset(leftStart, y), Offset(rightEdge, y), 1.2.dp.toPx())
            }
            drawClefGlyph(block.clef, textMeasurer, leftStart + 8.dp.toPx(), topStaffTopY, topStaffBottomY, halfStep)
        }

        drawLine(BoardPmColors.TextPrimary, Offset(leftStart, systemTopY), Offset(leftStart, systemBottomY), 2.dp.toPx())

        var cursorX = clefRight + 6.dp.toPx()
        val padMeasurePx = (PART_MEASURE_PAD_DP * row.widthScale).dp.toPx()

        row.measureIndices.forEachIndexed { posInRow, mIdx ->
            val measure = block.measures[mIdx]
            val measureSlots = slotWidthsDp[mIdx]
            val isLastMeasureInRow = posInRow == row.measureIndices.lastIndex

            measure.events.forEachIndexed { evIdx, event ->
                val eventWidthPx = (measureSlots[evIdx] * row.widthScale).dp.toPx()
                val centerX = cursorX + minOf(eventWidthPx / 2f, 22.dp.toPx())
                val isLastEventInRow = isLastMeasureInRow && evIdx == measure.events.lastIndex
                val tieEndOffset = if (isLastEventInRow) padMeasurePx * 0.35f else padMeasurePx * 0.6f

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
                        tieEndOffsetPx = tieEndOffset,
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

private fun scoreEventWidthFloat(beatUnits: Double): Float {
    return (36.0 + (beatUnits - 1.0).coerceAtLeast(0.0) * 20.0).roundToInt().coerceIn(32, 110).toFloat()
}
