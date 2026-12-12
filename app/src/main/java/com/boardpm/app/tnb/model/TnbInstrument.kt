package com.boardpm.app.tnb.model

import java.util.Locale

enum class TnbInstrument(
    val displayName: String,
    val defaultStringCount: Int,
    val defaultClef: TnbClef
) {
    GUITAR("Guitarra", 6, TnbClef.TREBLE),
    BASS("Bajo", 4, TnbClef.BASS),
    BASS_5("Bajo 5c", 5, TnbClef.BASS);

    fun stringsForCount(count: Int?): List<String>? {
        val target = count ?: defaultStringCount
        return when (this) {
            GUITAR -> when (target) {
                6 -> listOf("e", "B", "G", "D", "A", "E")
                7 -> listOf("e", "B", "G", "D", "A", "E", "b")
                8 -> listOf("e", "B", "G", "D", "A", "E", "b", "f")
                else -> null
            }
            BASS, BASS_5 -> when (target) {
                4 -> listOf("G", "D", "A", "E")
                5 -> listOf("G", "D", "A", "E", "B")
                6 -> listOf("C", "G", "D", "A", "E", "B")
                else -> null
            }
        }
    }

    fun supportedCountsLabel(): String = when (this) {
        GUITAR -> "6, 7 u 8"
        BASS, BASS_5 -> "4, 5 o 6"
    }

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
