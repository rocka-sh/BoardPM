package com.boardpm.app

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.boardpm.app.audio.MetronomeEngine
import com.boardpm.app.data.FileSongRepository
import com.boardpm.app.ui.MetronomeScreen
import com.boardpm.app.viewmodel.MetronomeViewModel
import java.io.File

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        val songsDir = File(getExternalFilesDir(null) ?: filesDir, "songs")
        val repository = FileSongRepository(songsDir)
        val viewModel = ViewModelProvider(
            this,
            MetronomeViewModel.Factory(repository, MetronomeEngine())
        )[MetronomeViewModel::class.java]

        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            MetronomeScreen(
                state = state,
                onTogglePlay = viewModel::togglePlay,
                onPrevSong = viewModel::previousSong,
                onNextSong = viewModel::nextSong,
                onIncreaseBpm = { viewModel.adjustBpm(1) },
                onDecreaseBpm = { viewModel.adjustBpm(-1) },
                onMenuClick = { /* Menú vacío por ahora */ }
            )
        }
    }
}
