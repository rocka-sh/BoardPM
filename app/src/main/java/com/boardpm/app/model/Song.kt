package com.boardpm.app.model

import java.io.File

data class Song(
    val id: String,
    val name: String,
    val artist: String,
    val album: String = "",
    val chords: String,
    val key: String = "",
    val instrument: String = "",
    val stringCount: Int? = null,
    val rhythm: String,
    val bpm: Int,
    val directory: File,
    val coverFile: File? = null,
    val notesFile: File? = null
) {
    val beatsPerBar: Int
        get() = parseBeatsPerBar(rhythm)

    companion object {
        const val MIN_BPM = 30
        const val MAX_BPM = 300

        fun parseBeatsPerBar(rhythm: String): Int {
            val numerator = rhythm.trim().substringBefore('/').toIntOrNull()
            return numerator?.coerceIn(1, 16) ?: 4
        }
    }
}
