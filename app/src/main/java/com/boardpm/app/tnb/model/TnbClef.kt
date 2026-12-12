package com.boardpm.app.tnb.model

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
