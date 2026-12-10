package com.boardpm.app.data

import com.boardpm.app.model.Song
import java.io.File
import java.io.InputStream

data class NewSongInput(
    val name: String,
    val artist: String,
    val album: String = "",
    val chords: String,
    val rhythm: String,
    val bpm: Int,
    val coverExtension: String? = null,
    val openCoverStream: (() -> InputStream?)? = null
)

interface SongRepository {
    val songsRootPath: String
    fun loadSongs(): List<Song>
    fun createSong(input: NewSongInput): Song
    fun saveSongNotes(song: Song, content: String): File
}
