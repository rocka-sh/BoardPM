package com.boardpm.app.tnb

import java.util.Locale

enum class TnbClef(val label: String) {
    TREBLE("Clave de Sol"),
    BASS("Clave de Fa");

    companion object {
        fun fromRaw(raw: String): TnbClef? {
            return when (raw.trim().lowercase(Locale.ROOT)) {
                "g", "sol", "treble" -> TREBLE
                "f", "fa", "bass" -> BASS
                else -> null
            }
        }
    }
}

enum class TnbInstrument(
    val displayName: String,
    val stringsTopToBottom: List<String>,
    val defaultClef: TnbClef
) {
    GUITAR("Guitarra", listOf("e", "B", "G", "D", "A", "E"), TnbClef.TREBLE),
    BASS("Bajo", listOf("G", "D", "A", "E"), TnbClef.BASS),
    BASS_5("Bajo 5c", listOf("G", "D", "A", "E", "B"), TnbClef.BASS);

    companion object {
        fun fromRaw(raw: String): TnbInstrument? {
            return when (raw.trim().lowercase(Locale.ROOT)) {
                "guitar", "guitarra", "gtr" -> GUITAR
                "bass", "bajo", "bass4", "bajo4" -> BASS
                "bass5", "bajo5", "bass_5", "bajo_5" -> BASS_5
                else -> null
            }
        }
    }
}

enum class NoteDuration {
    WHOLE,
    DOTTED_HALF,
    HALF,
    QUARTER,
    EIGHTH,
    SIXTEENTH,
    EVEN
}

data class TabPluck(
    val stringLabel: String,
    val fretDisplay: String,
    val isDead: Boolean = false,
    val letRing: Boolean = false
)

sealed interface TabBeat {
    data object Rest : TabBeat
    data class Notes(val plucks: List<TabPluck>) : TabBeat
}

data class TabMeasure(
    val beats: List<TabBeat>
)

data class ScorePitch(
    val step: Char,
    val accidental: Char? = null,
    val octave: Int,
    val diatonicStep: Int,
    val letRing: Boolean = false
)

sealed interface ScoreBeat {
    data object Rest : ScoreBeat
    data class Notes(val pitches: List<ScorePitch>) : ScoreBeat
}

data class ScoreMeasure(
    val beats: List<ScoreBeat>,
    val deducedDuration: NoteDuration
)

sealed interface TnbBlock {
    data class TextBlock(val text: String) : TnbBlock
    data class TabsBlock(
        val variableName: String,
        val instrument: TnbInstrument,
        val rhythm: String,
        val measures: List<TabMeasure>
    ) : TnbBlock
    data class PartBlock(
        val variableName: String,
        val clef: TnbClef,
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

data class TnbDocument(
    val shebangInstrument: TnbInstrument?,
    val shebangRhythm: String?,
    val blocks: List<TnbBlock>
)
