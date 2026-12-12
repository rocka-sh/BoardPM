package com.boardpm.app.tnb.model

import com.boardpm.app.tnb.score.ScoreMeasure
import com.boardpm.app.tnb.tab.TabMeasure

sealed interface TnbBlock {
    data class TextBlock(val text: String) : TnbBlock

    data class TabsBlock(
        val variableName: String,
        val instrument: TnbInstrument,
        val stringLabels: List<String>,
        val rhythm: String,
        val measures: List<TabMeasure>
    ) : TnbBlock

    data class PartBlock(
        val variableName: String,
        val clef: TnbClef,
        val useGrandStaff: Boolean,
        val rhythm: String,
        val measures: List<ScoreMeasure>
    ) : TnbBlock

    data class AudioBlock(
        val variableName: String,
        val relativePath: String
    ) : TnbBlock

    data class ImageBlock(
        val variableName: String,
        val relativePath: String
    ) : TnbBlock

    data class ErrorBlock(
        val line: Int,
        val message: String,
        val rawSource: String
    ) : TnbBlock
}
