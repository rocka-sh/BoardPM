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
import com.boardpm.app.tnb.tab.TabPluck
import com.boardpm.app.tnb.tab.TabTransition
import com.boardpm.app.ui.theme.BoardPmColors

internal fun DrawScope.drawTabPluck(
    pluck: TabPluck,
    textMeasurer: TextMeasurer,
    slotStartX: Float,
    slotWidthPx: Float,
    y: Float
): Float {
    val steps = pluck.steps
    val stepSpacing = minOf(28.dp.toPx(), (slotWidthPx * 0.78f) / steps.size.coerceAtLeast(1))
    val leadOffset = if (pluck.leadingTech != null) 10.dp.toPx() else 0f
    val totalStepsSpan = (steps.size - 1) * stepSpacing
    val firstCenterX = slotStartX + (slotWidthPx - totalStepsSpan) / 2f + leadOffset * 0.4f

    if (pluck.leadingTech != null) {
        drawLeadingTech(pluck.leadingTech, firstCenterX, y, textMeasurer)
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

private fun DrawScope.drawLeadingTech(
    tech: TabTransition,
    firstCenterX: Float,
    y: Float,
    textMeasurer: TextMeasurer
) {
    val lxStart = firstCenterX - 18.dp.toPx()
    val lxEnd = firstCenterX - 7.dp.toPx()
    when (tech) {
        TabTransition.HAMMER, TabTransition.PULL -> {
            val arc = Path().apply {
                moveTo(lxStart, y - 4.dp.toPx())
                quadraticTo((lxStart + lxEnd) / 2f, y - 14.dp.toPx(), lxEnd, y - 6.dp.toPx())
            }
            drawPath(arc, color = BoardPmColors.AccentOrange, style = Stroke(width = 1.5.dp.toPx()))
            val badge = textMeasurer.measure(
                text = if (tech == TabTransition.HAMMER) "H" else "P",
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
