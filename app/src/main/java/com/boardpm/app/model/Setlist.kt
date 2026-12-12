package com.boardpm.app.model

data class Setlist(
    val id: String,
    val name: String,
    val songIds: List<String>
) {
    fun resolveSongs(allSongs: List<Song>): List<Song> {
        if (songIds.isEmpty() || allSongs.isEmpty()) return emptyList()
        val byId = allSongs.associateBy { it.id }
        return songIds.mapNotNull { byId[it] }
    }
}
