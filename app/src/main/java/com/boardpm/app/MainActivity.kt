package com.boardpm.app

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.boardpm.app.audio.MetronomeEngine
import com.boardpm.app.data.DeezerSongSearch
import com.boardpm.app.data.FileSongRepository
import com.boardpm.app.model.Song
import com.boardpm.app.model.TrackSortMode
import com.boardpm.app.ui.AddSongDialog
import com.boardpm.app.ui.LineaViewerOverlay
import com.boardpm.app.ui.MetronomeScreen
import com.boardpm.app.ui.TracksListOverlay
import com.boardpm.app.viewmodel.MetronomeViewModel
import java.io.File

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        val songsDir = File(getExternalFilesDir(null) ?: filesDir, "songs")
        val repository = FileSongRepository(songsDir)
        val searchService = DeezerSongSearch()
        val viewModel = ViewModelProvider(
            this,
            MetronomeViewModel.Factory(repository, MetronomeEngine())
        )[MetronomeViewModel::class.java]

        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            var showAddDialog by remember { mutableStateOf(false) }
            var editingSong by remember { mutableStateOf<Song?>(null) }
            var showLineaOverlay by remember { mutableStateOf(false) }
            var showTracksOverlay by remember { mutableStateOf(false) }
            var trackSortMode by remember { mutableStateOf(TrackSortMode.ARTIST_ALBUM_ALPHA) }

            Box(modifier = Modifier.fillMaxSize()) {
                MetronomeScreen(
                    state = state,
                    onTogglePlay = viewModel::togglePlay,
                    onPrevSong = viewModel::previousSong,
                    onNextSong = viewModel::nextSong,
                    onIncreaseBpm = { viewModel.adjustBpm(1) },
                    onDecreaseBpm = { viewModel.adjustBpm(-1) },
                    onAddSongClick = { showAddDialog = true },
                    onOpenLineaClick = { showLineaOverlay = true },
                    onOpenTracksClick = { showTracksOverlay = true }
                )

                val activeSong = state.currentSong
                if (showLineaOverlay && activeSong != null) {
                    LineaViewerOverlay(
                        song = activeSong,
                        onSaveNotes = { text -> viewModel.saveSongNotes(activeSong.id, text) },
                        onClose = { showLineaOverlay = false }
                    )
                }

                if (showTracksOverlay) {
                    TracksListOverlay(
                        songs = state.songs,
                        currentSongId = activeSong?.id,
                        sortMode = trackSortMode,
                        onCycleSortMode = { trackSortMode = trackSortMode.next() },
                        onSelectSong = { songId ->
                            viewModel.selectSong(songId)
                            showTracksOverlay = false
                        },
                        onEditSong = { song -> editingSong = song },
                        onDeleteSong = { song -> viewModel.deleteSong(song.id) },
                        onClose = { showTracksOverlay = false }
                    )
                }

                if (showAddDialog) {
                    AddSongDialog(
                        searchService = searchService,
                        onDismiss = { showAddDialog = false },
                        onSave = viewModel::addSong
                    )
                }

                val songBeingEdited = editingSong
                if (songBeingEdited != null) {
                    AddSongDialog(
                        initialSong = songBeingEdited,
                        searchService = searchService,
                        onDismiss = { editingSong = null },
                        onSave = { input -> viewModel.updateSong(songBeingEdited.id, input) }
                    )
                }
            }
        }
    }
}
