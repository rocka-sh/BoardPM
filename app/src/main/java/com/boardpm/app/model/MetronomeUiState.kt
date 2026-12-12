package com.boardpm.app.model

data class MetronomeUiState(
    val songs: List<Song> = emptyList(),
    val currentIndex: Int = 0,
    val setlists: List<Setlist> = emptyList(),
    val activeSetlist: Setlist? = null,
    val activeSetlistIndex: Int = 0,
    val isPlaying: Boolean = false,
    /** 0-based active beat while playing, -1 when stopped. */
    val currentBeat: Int = -1,
    val songsDirPath: String = ""
) {
    val isSetlistMode: Boolean
        get() = activeSetlist != null

    val activeSetlistSongs: List<Song>
        get() = activeSetlist?.resolveSongs(songs).orEmpty()

    val currentSong: Song?
        get() = if (activeSetlist != null) {
            activeSetlistSongs.getOrNull(activeSetlistIndex)
        } else {
            songs.getOrNull(currentIndex)
        }

    val canGoPrevious: Boolean
        get() = if (activeSetlist != null) {
            activeSetlistIndex > 0
        } else {
            songs.size > 1
        }

    val canGoNext: Boolean
        get() = if (activeSetlist != null) {
            activeSetlistIndex < activeSetlistSongs.lastIndex
        } else {
            songs.size > 1
        }
}
