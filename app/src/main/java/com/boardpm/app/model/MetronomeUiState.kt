package com.boardpm.app.model

data class MetronomeUiState(
    val songs: List<Song> = emptyList(),
    val currentIndex: Int = 0,
    val isPlaying: Boolean = false,
    /** 0-based active beat while playing, -1 when stopped. */
    val currentBeat: Int = -1,
    val songsDirPath: String = ""
) {
    val currentSong: Song?
        get() = songs.getOrNull(currentIndex)
}
