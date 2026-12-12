package com.boardpm.app.ui.notebook

import com.boardpm.app.tnb.tab.TabBeat
import com.boardpm.app.tnb.tab.TabMeasure

internal data class WrappedMeasureRow(
    val measureIndices: List<Int>,
    val widthScale: Float
)

internal object TnbMeasureRowLayout {

    fun packMeasuresIntoRows(
        measureWidths: List<Float>,
        usableRowWidth: Float
    ): List<WrappedMeasureRow> {
        if (measureWidths.isEmpty()) return emptyList()

        val limit = usableRowWidth.coerceAtLeast(100f)
        val rows = mutableListOf<WrappedMeasureRow>()
        val currentIndices = mutableListOf<Int>()
        var currentWidth = 0f

        measureWidths.forEachIndexed { index, width ->
            if (currentIndices.isEmpty()) {
                currentIndices.add(index)
                currentWidth = width
            } else if (currentWidth + width <= limit) {
                currentIndices.add(index)
                currentWidth += width
            } else {
                rows.add(buildRow(currentIndices.toList(), currentWidth, limit))
                currentIndices.clear()
                currentIndices.add(index)
                currentWidth = width
            }
        }

        if (currentIndices.isNotEmpty()) {
            rows.add(buildRow(currentIndices.toList(), currentWidth, limit))
        }
        return rows
    }

    private fun buildRow(indices: List<Int>, totalWidth: Float, limit: Float): WrappedMeasureRow {
        val scale = if (indices.size == 1 && totalWidth > limit) {
            (limit / totalWidth).coerceIn(0.35f, 1f)
        } else {
            1f
        }
        return WrappedMeasureRow(measureIndices = indices, widthScale = scale)
    }

    fun computeIncomingSustains(measures: List<TabMeasure>): List<Map<String, String>> {
        val active = mutableMapOf<String, String>()
        return measures.map { measure ->
            val snapshot = active.toMap()
            measure.beats.forEach { beat ->
                when (beat) {
                    is TabBeat.Rest -> active.clear()
                    is TabBeat.Sustain -> Unit
                    is TabBeat.Notes -> {
                        active.clear()
                        beat.chord.plucks.forEach { pluck ->
                            active[pluck.stringLabel] = pluck.firstFretDisplay
                        }
                    }
                }
            }
            snapshot
        }
    }
}
