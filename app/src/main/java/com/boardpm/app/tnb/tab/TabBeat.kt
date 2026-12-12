package com.boardpm.app.tnb.tab

sealed interface TabBeat {
    val beatUnits: Double

    data class Rest(override val beatUnits: Double = 1.0) : TabBeat
    data class Sustain(override val beatUnits: Double = 1.0) : TabBeat
    data class Notes(
        val chord: TabChord,
        override val beatUnits: Double = 1.0
    ) : TabBeat
}
