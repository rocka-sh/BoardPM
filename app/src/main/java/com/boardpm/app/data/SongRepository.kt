package com.boardpm.app.data

import com.boardpm.app.model.Song

interface SongRepository {
    val songsRootPath: String
    fun loadSongs(): List<Song>
}
