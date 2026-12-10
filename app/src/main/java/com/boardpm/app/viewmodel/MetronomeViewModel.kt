package com.boardpm.app.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.boardpm.app.audio.MetronomeClock
import com.boardpm.app.data.NewSongInput
import com.boardpm.app.data.SongRepository
import com.boardpm.app.model.MetronomeUiState
import com.boardpm.app.model.Song
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class MetronomeViewModel(
    private val repository: SongRepository,
    private val clock: MetronomeClock
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        MetronomeUiState(
            songs = repository.loadSongs(),
            currentIndex = 0,
            isPlaying = false,
            currentBeat = -1,
            songsDirPath = repository.songsRootPath
        )
    )
    val uiState: StateFlow<MetronomeUiState> = _uiState.asStateFlow()

    fun togglePlay() {
        val state = _uiState.value
        val song = state.currentSong ?: return

        if (state.isPlaying) {
            stopMetronome()
        } else {
            _uiState.update { it.copy(isPlaying = true, currentBeat = 0) }
            clock.start(song.bpm, song.beatsPerBar) { beat ->
                _uiState.update { current ->
                    if (current.isPlaying) current.copy(currentBeat = beat) else current
                }
            }
        }
    }

    fun nextSong() {
        val songs = _uiState.value.songs
        if (songs.size <= 1) return
        stopMetronome()
        _uiState.update { it.copy(currentIndex = (it.currentIndex + 1) % songs.size) }
    }

    fun previousSong() {
        val songs = _uiState.value.songs
        if (songs.size <= 1) return
        stopMetronome()
        _uiState.update {
            it.copy(currentIndex = (it.currentIndex - 1 + songs.size) % songs.size)
        }
    }

    /** Updates BPM in RAM only; song.json on disk is left untouched. */
    fun adjustBpm(delta: Int) {
        val state = _uiState.value
        val song = state.currentSong ?: return
        val newBpm = (song.bpm + delta).coerceIn(Song.MIN_BPM, Song.MAX_BPM)
        if (newBpm == song.bpm) return

        val updatedSong = song.copy(bpm = newBpm)
        val updatedSongs = state.songs.toMutableList().apply {
            this[state.currentIndex] = updatedSong
        }

        _uiState.update { it.copy(songs = updatedSongs) }
        if (state.isPlaying) {
            clock.updateTempo(newBpm, updatedSong.beatsPerBar)
        }
    }

    fun addSong(input: NewSongInput): Result<Song> {
        return runCatching {
            stopMetronome()
            val created = repository.createSong(input)
            _uiState.update { current ->
                val updated = (current.songs + created).sortedBy { it.id.lowercase() }
                val newIndex = updated.indexOfFirst { it.id == created.id }.coerceAtLeast(0)
                current.copy(songs = updated, currentIndex = newIndex)
            }
            created
        }
    }

    fun updateSong(songId: String, input: NewSongInput): Result<Song> {
        val state = _uiState.value
        val existing = state.songs.firstOrNull { it.id == songId }
            ?: return Result.failure(IllegalArgumentException("Canción no encontrada"))

        return runCatching {
            val updatedSong = repository.updateSong(existing, input)
            var updatedActiveTempo = false
            _uiState.update { current ->
                val idx = current.songs.indexOfFirst { it.id == songId }
                if (idx < 0) return@update current
                val updatedSongs = current.songs.toMutableList().apply {
                    this[idx] = updatedSong
                }
                updatedActiveTempo = current.isPlaying && idx == current.currentIndex
                current.copy(songs = updatedSongs)
            }
            if (updatedActiveTempo) {
                clock.updateTempo(updatedSong.bpm, updatedSong.beatsPerBar)
            }
            updatedSong
        }
    }

    fun deleteSong(songId: String): Result<Unit> {
        val state = _uiState.value
        val target = state.songs.firstOrNull { it.id == songId }
            ?: return Result.failure(IllegalArgumentException("Canción no encontrada"))

        return runCatching {
            val activeId = state.currentSong?.id
            if (activeId == songId && state.isPlaying) {
                stopMetronome()
            }
            repository.deleteSong(target)
            _uiState.update { current ->
                val removedIndex = current.songs.indexOfFirst { it.id == songId }
                if (removedIndex < 0) return@update current
                val remaining = current.songs.filterNot { it.id == songId }
                val newIndex = when {
                    remaining.isEmpty() -> 0
                    current.currentIndex == removedIndex -> removedIndex.coerceAtMost(remaining.lastIndex)
                    current.currentIndex > removedIndex -> current.currentIndex - 1
                    else -> current.currentIndex
                }
                current.copy(songs = remaining, currentIndex = newIndex)
            }
        }
    }

    fun selectSong(songId: String) {
        val state = _uiState.value
        val targetIndex = state.songs.indexOfFirst { it.id == songId }
        if (targetIndex < 0 || targetIndex == state.currentIndex) return
        stopMetronome()
        _uiState.update { it.copy(currentIndex = targetIndex) }
    }

    /** Saves Linea .txt notes without pausing or interrupting the metronome. */
    fun saveSongNotes(songId: String, content: String): Result<Unit> {
        val state = _uiState.value
        val index = state.songs.indexOfFirst { it.id == songId }
        if (index < 0) return Result.failure(IllegalArgumentException("Canción no encontrada"))

        return runCatching {
            val savedFile = repository.saveSongNotes(state.songs[index], content)
            _uiState.update { current ->
                val currentIdx = current.songs.indexOfFirst { it.id == songId }
                if (currentIdx < 0) return@update current
                val updatedSongs = current.songs.toMutableList().apply {
                    this[currentIdx] = this[currentIdx].copy(notesFile = savedFile)
                }
                current.copy(songs = updatedSongs)
            }
        }
    }

    private fun stopMetronome() {
        clock.stop()
        _uiState.update { it.copy(isPlaying = false, currentBeat = -1) }
    }

    override fun onCleared() {
        clock.release()
        super.onCleared()
    }

    class Factory(
        private val repository: SongRepository,
        private val clock: MetronomeClock
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MetronomeViewModel(repository, clock) as T
        }
    }
}
