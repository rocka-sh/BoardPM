package com.boardpm.app.tnb.score

import com.boardpm.app.tnb.model.NoteDuration

sealed interface ScoreEvent {
    val beatUnits: Double

    data class Rest(
        override val beatUnits: Double,
        val duration: NoteDuration = NoteDuration.QUARTER
    ) : ScoreEvent

    data class Notes(
        val chord: ScoreChord,
        val duration: NoteDuration,
        override val beatUnits: Double,
        val tiedFromPrev: Boolean = false,
        val tiedToNext: Boolean = false
    ) : ScoreEvent
}
