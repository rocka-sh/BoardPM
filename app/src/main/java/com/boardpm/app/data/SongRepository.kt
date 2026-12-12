package com.boardpm.app.data

import com.boardpm.app.model.Setlist
import com.boardpm.app.model.Song
import java.io.File
import java.io.InputStream

data class NewSongInput(
    val name: String,
    val artist: String,
    val album: String = "",
    val chords: String,
    val key: String = "",
    val instrument: String = "",
    val stringCount: Int? = null,
    val rhythm: String,
    val bpm: Int,
    val coverExtension: String? = null,
    val openCoverStream: (() -> InputStream?)? = null
)

interface SongRepository {
    val songsRootPath: String
    fun loadSongs(): List<Song>
    fun createSong(input: NewSongInput): Song
    fun updateSong(song: Song, input: NewSongInput): Song
    fun deleteSong(song: Song)
    fun saveSongNotes(song: Song, content: String): File

    fun loadSetlists(): List<Setlist>
    fun createSetlist(name: String, songIds: List<String>): Setlist
    fun updateSetlist(setlist: Setlist, name: String, songIds: List<String>): Setlist
    fun deleteSetlist(setlist: Setlist)
}
