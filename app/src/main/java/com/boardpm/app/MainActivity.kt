package com.boardpm.app

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.boardpm.app.audio.MetronomeEngine
import com.boardpm.app.data.DeezerSongSearch
import com.boardpm.app.data.FileSongRepository
import com.boardpm.app.model.Setlist
import com.boardpm.app.model.Song
import com.boardpm.app.model.TrackSortMode
import com.boardpm.app.ui.AddSongDialog
import com.boardpm.app.ui.LineaViewerOverlay
import com.boardpm.app.ui.MetronomeScreen
import com.boardpm.app.ui.SetlistEditorOverlay
import com.boardpm.app.ui.SetlistListMode
import com.boardpm.app.ui.SetlistListOverlay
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
            val lifecycleOwner = LocalLifecycleOwner.current
            DisposableEffect(lifecycleOwner, viewModel) {
                val observer = LifecycleEventObserver { _, event ->
                    when (event) {
                        Lifecycle.Event.ON_START -> viewModel.setAudioStandby(true)
                        Lifecycle.Event.ON_STOP -> viewModel.setAudioStandby(false)
                        else -> Unit
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose {
                    lifecycleOwner.lifecycle.removeObserver(observer)
                }
            }

            var showAddDialog by remember { mutableStateOf(false) }
            var editingSong by remember { mutableStateOf<Song?>(null) }
            var showCreateSetlist by remember { mutableStateOf(false) }
            var editingSetlist by remember { mutableStateOf<Setlist?>(null) }
            var setlistListMode by remember { mutableStateOf<SetlistListMode?>(null) }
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
                    onCreateSetlistClick = { showCreateSetlist = true },
                    onViewSetlistsClick = { setlistListMode = SetlistListMode.VIEW },
                    onPlaySetlistClick = { setlistListMode = SetlistListMode.PLAY },
                    onExitSetlistClick = viewModel::exitSetlist,
                    onOpenLineaClick = { showLineaOverlay = true },
                    onOpenTracksClick = {
                        if (!state.isSetlistMode) {
                            showTracksOverlay = true
                        }
                    }
                )

                val activeSong = state.currentSong
                if (showLineaOverlay && activeSong != null) {
                    LineaViewerOverlay(
                        song = activeSong,
                        onSaveNotes = { text -> viewModel.saveSongNotes(activeSong.id, text) },
                        onClose = { showLineaOverlay = false }
                    )
                }

                if (showTracksOverlay && !state.isSetlistMode) {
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

                val currentListMode = setlistListMode
                if (currentListMode != null) {
                    SetlistListOverlay(
                        mode = currentListMode,
                        setlists = state.setlists,
                        allSongs = state.songs,
                        onStartSetlist = { setlistId ->
                            viewModel.startSetlist(setlistId).also { res ->
                                if (res.isSuccess) {
                                    setlistListMode = null
                                }
                            }
                        },
                        onEditSetlist = { setlist -> editingSetlist = setlist },
                        onDeleteSetlist = { setlistId -> viewModel.deleteSetlist(setlistId) },
                        onClose = { setlistListMode = null }
                    )
                }

                if (showCreateSetlist) {
                    SetlistEditorOverlay(
                        allSongs = state.songs,
                        onDismiss = { showCreateSetlist = false },
                        onSave = viewModel::createSetlist
                    )
                }

                val setlistBeingEdited = editingSetlist
                if (setlistBeingEdited != null) {
                    SetlistEditorOverlay(
                        allSongs = state.songs,
                        initialSetlist = setlistBeingEdited,
                        onDismiss = { editingSetlist = null },
                        onSave = { name, songIds ->
                            viewModel.updateSetlist(setlistBeingEdited.id, name, songIds)
                        }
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
